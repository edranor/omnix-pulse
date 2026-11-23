/*
 * Copyright (C) 2026 Robert Scott
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package org.edranor.omnix_pulse.domain

import org.edranor.omnix_pulse.data.HealthResponse
import org.edranor.omnix_pulse.data.formatRelativeAge

enum class AlertPriority {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL,
}

data class PulseAlert(
    val id: String,
    val title: String,
    val message: String,
    val priority: AlertPriority,
    val timestamp: Long = 0L,
)

object PulseDiffEngine {

    fun computeAlerts(previous: HealthResponse?, current: HealthResponse, now: Long = 0L): List<PulseAlert> {
        if (previous == null) return emptyList()
        val alerts = mutableListOf<PulseAlert>()
        val currQueue = current.metrics?.actionQueue
        val prevQueue = previous.metrics?.actionQueue

        // 1. Orders Ready To Dispatch (New Sale)
        if (currQueue != null) {
            val prevDispatch = prevQueue?.ordersReadyToDispatch ?: 0
            if (currQueue.ordersReadyToDispatch > prevDispatch) {
                val diff = currQueue.ordersReadyToDispatch - prevDispatch
                alerts.add(
                    PulseAlert(
                        id = "dispatch_${currQueue.ordersReadyToDispatch}_$now",
                        title = "New Sale Ready",
                        message = if (diff == 1) "1 order is now awaiting dispatch" else "$diff new orders are awaiting dispatch",
                        priority = AlertPriority.HIGH,
                        timestamp = now,
                    ),
                )
            }

            // 2. Unread Inquiries
            val prevInq = prevQueue?.unreadInquiries ?: 0
            if (currQueue.unreadInquiries > prevInq) {
                val diff = currQueue.unreadInquiries - prevInq
                alerts.add(
                    PulseAlert(
                        id = "inquiry_${currQueue.unreadInquiries}_$now",
                        title = "New Buyer Enquiry",
                        message = if (diff == 1) "1 unread question on your storefront" else "$diff unread questions on your storefront",
                        priority = AlertPriority.MEDIUM,
                        timestamp = now,
                    ),
                )
            }

            // 3. Invoice Requests
            val prevInv = prevQueue?.pendingInvoiceRequests ?: 0
            if (currQueue.pendingInvoiceRequests > prevInv) {
                alerts.add(
                    PulseAlert(
                        id = "invoice_${currQueue.pendingInvoiceRequests}_$now",
                        title = "Invoice Requested",
                        message = "A buyer is awaiting invoice total & shipping confirmation",
                        priority = AlertPriority.HIGH,
                        timestamp = now,
                    ),
                )
            }
        }

        // 4. Live Shopper in Checkout
        val currLocks = current.metrics?.shopFloor?.activeCheckoutLocks ?: 0
        val prevLocks = previous.metrics?.shopFloor?.activeCheckoutLocks ?: 0
        if (currLocks > 0 && prevLocks == 0) {
            alerts.add(
                PulseAlert(
                    id = "checkout_${currLocks}_$now",
                    title = "Buyer In Checkout",
                    message = "A collector has reserved an item in active checkout",
                    priority = AlertPriority.LOW,
                    timestamp = now,
                ),
            )
        }

        // 5. Failed Emails
        val currFailedEmails = current.metrics?.integrity?.email?.failedCount ?: 0
        val prevFailedEmails = previous.metrics?.integrity?.email?.failedCount ?: 0
        if (currFailedEmails > prevFailedEmails && currFailedEmails > 0) {
            alerts.add(
                PulseAlert(
                    id = "email_failed_${currFailedEmails}_$now",
                    title = "Email Delivery Failure",
                    message = "One or more transactional emails failed to deliver",
                    priority = AlertPriority.HIGH,
                    timestamp = now,
                ),
            )
        }

        // 6. Degraded Integrity
        val currOverall = current.metrics?.integrity?.overallStatus ?: current.healthStatus
        val prevOverall = previous.metrics?.integrity?.overallStatus ?: previous.healthStatus
        if (currOverall.equals("degraded", ignoreCase = true) && !prevOverall.equals("degraded", ignoreCase = true)) {
            alerts.add(
                PulseAlert(
                    id = "degraded_${currOverall}_$now",
                    title = "Storefront Health Degraded",
                    message = "Catalog cache or storage integrity requires dealer attention",
                    priority = AlertPriority.CRITICAL,
                    timestamp = now,
                ),
            )
        }

        // 7. BackOffice Sync State Transitions
        val currSync = current.metrics?.backofficeSync
        val prevSync = previous.metrics?.backofficeSync
        if (currSync != null) {
            val currSyncStatus = currSync.status.lowercase()
            val prevSyncStatus = prevSync?.status?.lowercase()
            when {
                currSyncStatus == "offline" && prevSyncStatus != null && prevSyncStatus != "offline" -> {
                    val unmirrored = currSync.unpulledOrdersCount + currSync.unacknowledgedEvents
                    val pendingNote = if (unmirrored > 0) " $unmirrored storefront change(s) waiting on VPS." else ""
                    alerts.add(
                        PulseAlert(
                            id = "bo_offline_${currSync.lastSyncedAt ?: currSync.ageSeconds ?: 0L}",
                            title = "BackOffice Sync Offline",
                            message = "Last synced ${formatRelativeAge(currSync.ageSeconds)}.$pendingNote",
                            priority = AlertPriority.HIGH,
                            timestamp = now,
                        ),
                    )
                }
                currSyncStatus == "drift_detected" && prevSyncStatus != "drift_detected" -> {
                    alerts.add(
                        PulseAlert(
                            id = "bo_drift_${currSync.driftSummary?.hashCode() ?: 0}",
                            title = "BackOffice Parity Drift",
                            message = currSync.driftSummary ?: "Storefront and BackOffice catalog/order counts differ.",
                            priority = AlertPriority.HIGH,
                            timestamp = now,
                        ),
                    )
                }
                currSyncStatus == "sync_error" && prevSyncStatus != "sync_error" -> {
                    alerts.add(
                        PulseAlert(
                            id = "bo_error_${currSync.lastError?.hashCode() ?: 0}",
                            title = "BackOffice Sync Error",
                            message = currSync.lastError ?: currSync.lastSummary ?: "BackOffice reported a sync error.",
                            priority = AlertPriority.HIGH,
                            timestamp = now,
                        ),
                    )
                }
                (currSyncStatus == "in_sync" || currSyncStatus == "pending_sync") && prevSyncStatus == "offline" -> {
                    alerts.add(
                        PulseAlert(
                            id = "bo_online_${currSync.lastSyncedAt ?: now}",
                            title = "BackOffice Back Online",
                            message = if (currSyncStatus == "in_sync") {
                                "BackOffice reconnected and mirrored all Storefront data."
                            } else {
                                "BackOffice reconnected and is catching up with pending updates."
                            },
                            priority = AlertPriority.LOW,
                            timestamp = now,
                        ),
                    )
                }
            }
        }

        return alerts
    }
}
