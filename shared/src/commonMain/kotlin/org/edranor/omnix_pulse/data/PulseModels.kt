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

package org.edranor.omnix_pulse.data

import kotlinx.serialization.Serializable

@Serializable
data class ActionQueueMetricsDto(
    val ordersReadyToDispatch: Int = 0,
    val ordersAwaitingPayment: Int = 0,
    val unreadInquiries: Int = 0,
    val unacknowledgedEvents: Int = 0,
    val pendingInvoiceRequests: Int = 0,
    val totalActionRequired: Int = 0,
)

@Serializable
data class ShopFloorMetricsDto(
    val activeCheckoutLocks: Int = 0,
    val activeCollectorSessions: Int = 0,
    val verifiedCollectors: Int = 0,
    val soldLast30Days: Int = 0,
    val soldOrdersLast30Days: Int? = null,
    val soldItemsLast30Days: Int? = null,
    val soldRevenueLast30Days: Double = 0.0,
    val abandonedCheckoutLocks: Int = 0,
)

@Serializable
data class CatalogPulseMetricsDto(
    val activeCount: Int = 0,
    val reservedCount: Int = 0,
    val soldCount: Int = 0,
    val endedCount: Int = 0,
    val totalListedCount: Int = 0,
    val activeCatalogValue: Double = 0.0,
    val currency: String = "GBP",
    val listingsMissingImages: Int = 0,
)

@Serializable
data class EmailErrorDto(
    val message: String = "",
    val timestamp: String = "",
)

@Serializable
data class EmailHealthDto(
    val status: String = "ok",
    val smtpConfigured: Boolean = false,
    val webhookConfigured: Boolean = false,
    val devPreviewEnabled: Boolean = false,
    val lastSentAt: String? = null,
    val lastError: EmailErrorDto? = null,
    val failedCount: Int = 0,
)

@Serializable
data class PaymentMethodsHealthDto(
    val stripeEnabled: Boolean = false,
    val paypalEnabled: Boolean = true,
    val invoiceEnabled: Boolean = true,
    val anyMethodEnabled: Boolean = true,
)

@Serializable
data class StorageMetricsDto(
    val imageCount: Int = 0,
    val imageBytes: Long = 0L,
    val databaseBytes: Long = 0L,
    val vaultBytes: Long = 0L,
    val totalStorageBytes: Long = 0L,
    val totalStorageMb: Double = 0.0,
)

@Serializable
data class SystemIntegrityMetricsDto(
    val overallStatus: String = "ok",
    val email: EmailHealthDto = EmailHealthDto(),
    val payments: PaymentMethodsHealthDto = PaymentMethodsHealthDto(),
    val listingsMissingImages: Int = 0,
    val storage: StorageMetricsDto = StorageMetricsDto(),
)

@Serializable
data class ZeroResultSearchDto(
    val query: String,
    val count: Int = 1,
    val lastSearchedAt: String = "",
)

@Serializable
data class SyncEntityCountsDto(
    val activeListings: Int = 0,
    val reservedListings: Int = 0,
    val soldListings: Int = 0,
    val customersCount: Int = 0,
    val ordersCount: Int = 0,
)

@Serializable
data class BackofficeSyncMetricsDto(
    val status: String = "never_synced",
    val daemonOnline: Boolean = false,
    val daemonEnabled: Boolean = false,
    val lastSyncedAt: String? = null,
    val ageSeconds: Long? = null,
    val pollIntervalSeconds: Int = 15,
    val lastSummary: String? = null,
    val lastError: String? = null,
    val unacknowledgedEvents: Int = 0,
    val unpulledOrdersCount: Int = 0,
    val unpulledCustomersCount: Int = 0,
    val queuedListingsCount: Int = 0,
    val cmsDirty: Boolean = false,
    val parityOk: Boolean = true,
    val driftSummary: String? = null,
    val storefrontCounts: SyncEntityCountsDto = SyncEntityCountsDto(),
    val backofficeCounts: SyncEntityCountsDto? = null,
    val lastBackupAt: String? = null,
    val lastBackupAgeSeconds: Long? = null,
    val localBackupStatus: String? = null,
    val offPcBackupStatus: String? = null,
    val lastOffPcBackupAt: String? = null,
    val lastOffPcBackupAgeSeconds: Long? = null,
    val backupEncrypted: Boolean? = null,
)

@Serializable
data class StorefrontHealthMetricsDto(
    val actionQueue: ActionQueueMetricsDto = ActionQueueMetricsDto(),
    val shopFloor: ShopFloorMetricsDto = ShopFloorMetricsDto(),
    val catalog: CatalogPulseMetricsDto = CatalogPulseMetricsDto(),
    val integrity: SystemIntegrityMetricsDto = SystemIntegrityMetricsDto(),
    val topZeroSearches: List<ZeroResultSearchDto> = emptyList(),
    val cachedAt: String? = null,
    val backofficeSync: BackofficeSyncMetricsDto? = null,
)

@Serializable
data class HealthResponse(
    val status: String = "ok",
    val healthStatus: String = "ok",
    val service: String? = "omnix-storefront",
    val version: String? = "1.0.0",
    val timestamp: String? = null,
    val listingCount: Int = 0,
    val metrics: StorefrontHealthMetricsDto? = null,
)

@Serializable
data class PulsePairingPayload(
    val v: Int = 1,
    val name: String = "Omnix Storefront",
    val url: String,
    val token: String,
)

@Serializable
data class StorefrontConnectionConfig(
    val id: String,
    val name: String,
    val url: String,
    val token: String,
    val isDefault: Boolean = false,
    val createdAt: Long = 0L,
)

fun formatRelativeAge(ageSeconds: Long?): String {
    if (ageSeconds == null) return "Never"
    val safe = ageSeconds.coerceAtLeast(0L)
    if (safe < 5L) return "Just now"
    if (safe < 60L) return "${safe}s ago"
    if (safe < 3600L) {
        val m = safe / 60L
        val s = safe % 60L
        return if (m < 10L && s > 0L) "${m}m ${s}s ago" else "${m}m ago"
    }
    if (safe < 86_400L) {
        val h = safe / 3600L
        val m = (safe % 3600L) / 60L
        return if (m > 0L) "${h}h ${m}m ago" else "${h}h ago"
    }
    val d = safe / 86_400L
    val h = (safe % 86_400L) / 3600L
    return if (h > 0L) "${d}d ${h}h ago" else "${d}d ago"
}
