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

package org.edranor.omnix_pulse

import org.edranor.omnix_pulse.data.ActionQueueMetricsDto
import org.edranor.omnix_pulse.data.EmailHealthDto
import org.edranor.omnix_pulse.data.HealthResponse
import org.edranor.omnix_pulse.data.ShopFloorMetricsDto
import org.edranor.omnix_pulse.data.StorefrontHealthMetricsDto
import org.edranor.omnix_pulse.data.SystemIntegrityMetricsDto
import org.edranor.omnix_pulse.domain.AlertPriority
import org.edranor.omnix_pulse.domain.PulseDiffEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PulseDiffEngineTest {

    @Test
    fun testDetectsNewOrdersAwaitingDispatch() {
        val prev = HealthResponse(
            metrics = StorefrontHealthMetricsDto(
                actionQueue = ActionQueueMetricsDto(ordersReadyToDispatch = 1),
            ),
        )
        val current = HealthResponse(
            metrics = StorefrontHealthMetricsDto(
                actionQueue = ActionQueueMetricsDto(ordersReadyToDispatch = 3),
            ),
        )

        val alerts = PulseDiffEngine.computeAlerts(prev, current)
        assertEquals(1, alerts.size)
        assertEquals("New Sale Ready", alerts[0].title)
        assertTrue(alerts[0].message.contains("2 new orders"))
        assertEquals(AlertPriority.HIGH, alerts[0].priority)
    }

    @Test
    fun testDetectsNewEnquiryAndInvoiceRequest() {
        val prev = HealthResponse(
            metrics = StorefrontHealthMetricsDto(
                actionQueue = ActionQueueMetricsDto(unreadInquiries = 0, pendingInvoiceRequests = 0),
            ),
        )
        val current = HealthResponse(
            metrics = StorefrontHealthMetricsDto(
                actionQueue = ActionQueueMetricsDto(unreadInquiries = 1, pendingInvoiceRequests = 1),
            ),
        )

        val alerts = PulseDiffEngine.computeAlerts(prev, current)
        assertEquals(2, alerts.size)
        assertTrue(alerts.any { it.title == "New Buyer Enquiry" })
        assertTrue(alerts.any { it.title == "Invoice Requested" })
    }

    @Test
    fun testDetectsShopperEnteringCheckout() {
        val prev = HealthResponse(
            metrics = StorefrontHealthMetricsDto(
                shopFloor = ShopFloorMetricsDto(activeCheckoutLocks = 0),
            ),
        )
        val current = HealthResponse(
            metrics = StorefrontHealthMetricsDto(
                shopFloor = ShopFloorMetricsDto(activeCheckoutLocks = 1),
            ),
        )

        val alerts = PulseDiffEngine.computeAlerts(prev, current)
        assertEquals(1, alerts.size)
        assertEquals("Buyer In Checkout", alerts[0].title)
    }

    @Test
    fun testDetectsFailedEmailIncrease() {
        val prev = HealthResponse(
            metrics = StorefrontHealthMetricsDto(
                integrity = SystemIntegrityMetricsDto(
                    email = EmailHealthDto(failedCount = 0),
                ),
            ),
        )
        val current = HealthResponse(
            metrics = StorefrontHealthMetricsDto(
                integrity = SystemIntegrityMetricsDto(
                    email = EmailHealthDto(failedCount = 2),
                ),
            ),
        )

        val alerts = PulseDiffEngine.computeAlerts(prev, current)
        assertEquals(1, alerts.size)
        assertEquals("Email Delivery Failure", alerts[0].title)
    }

    @Test
    fun testDetectsDegradedHealth() {
        val prev = HealthResponse(healthStatus = "ok")
        val current = HealthResponse(healthStatus = "degraded")

        val alerts = PulseDiffEngine.computeAlerts(prev, current)
        assertEquals(1, alerts.size)
        assertEquals("Storefront Health Degraded", alerts[0].title)
        assertEquals(AlertPriority.CRITICAL, alerts[0].priority)
    }
}
