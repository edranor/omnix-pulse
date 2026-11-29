/*
 * Copyright (C) 2026 Robert Scott
 *
 * SPDX-License-Identifier: MPL-2.0
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package org.edranor.omnix_pulse

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.serialization.json.Json
import org.edranor.omnix_pulse.data.HealthResponse
import org.edranor.omnix_pulse.data.InMemoryKeyValueStorage
import org.edranor.omnix_pulse.data.PulseConfigRepository
import org.edranor.omnix_pulse.data.StorefrontConnectionConfig
import org.edranor.omnix_pulse.data.formatRelativeAge
import org.edranor.omnix_pulse.ui.PulseViewModel
import org.edranor.omnix_pulse.ui.checkoutLocksLabel
import org.edranor.omnix_pulse.ui.currencySymbol
import org.edranor.omnix_pulse.ui.formatAmount
import org.edranor.omnix_pulse.ui.formatMb
import org.edranor.omnix_pulse.ui.formatStorageBreakdown
import org.edranor.omnix_pulse.ui.resolveEmailRelayDisplay
import org.edranor.omnix_pulse.ui.resolveOverallStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PulseModelsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    @Test
    fun testDeserializeFullHealthResponse() {
        val sampleJson = """
            {
              "status": "ok",
              "healthStatus": "ok",
              "service": "omnix-storefront",
              "version": "1.0.0",
              "timestamp": "2026-11-12T14:00:00Z",
              "listingCount": 7962,
              "metrics": {
                "actionQueue": {
                  "ordersReadyToDispatch": 3,
                  "ordersAwaitingPayment": 2,
                  "unreadInquiries": 1,
                  "unacknowledgedEvents": 0,
                  "pendingInvoiceRequests": 1,
                  "totalActionRequired": 7
                },
                "shopFloor": {
                  "activeCheckoutLocks": 1,
                  "activeCollectorSessions": 14,
                  "verifiedCollectors": 8,
                  "soldLast30Days": 19,
                  "soldOrdersLast30Days": 19,
                  "soldItemsLast30Days": 42,
                  "soldRevenueLast30Days": 1420.50,
                  "abandonedCheckoutLocks": 2
                },
                "catalog": {
                  "activeCount": 7962,
                  "reservedCount": 5,
                  "soldCount": 42,
                  "endedCount": 1,
                  "totalListedCount": 8010,
                  "activeCatalogValue": 248950.0,
                  "currency": "GBP",
                  "listingsMissingImages": 0
                },
                "integrity": {
                  "overallStatus": "ok",
                  "email": {
                    "status": "ok",
                    "smtpConfigured": true,
                    "failedCount": 0
                  },
                  "payments": {
                    "stripeEnabled": true,
                    "paypalEnabled": true,
                    "invoiceEnabled": true,
                    "anyMethodEnabled": true
                  },
                  "storage": {
                    "imageCount": 7962,
                    "imageBytes": 1250000000,
                    "databaseBytes": 50000000,
                    "totalStorageBytes": 1300000000,
                    "totalStorageMb": 1239.7
                  }
                },
                "topZeroSearches": [
                  {
                    "query": "1839 Una and the Lion 5 Sovereign",
                    "count": 12,
                    "lastSearchedAt": "2026-11-12T13:45:00Z"
                  },
                  {
                    "query": "1933 Penny",
                    "count": 8,
                    "lastSearchedAt": "2026-11-12T12:30:00Z"
                  }
                ],
                "cachedAt": "2026-11-12T13:59:50Z"
              }
            }
        """.trimIndent()

        val response = json.decodeFromString(HealthResponse.serializer(), sampleJson)
        assertEquals("ok", response.status)
        assertEquals("ok", response.healthStatus)
        assertEquals(7962, response.listingCount)

        val metrics = response.metrics
        assertNotNull(metrics)
        assertEquals(3, metrics.actionQueue.ordersReadyToDispatch)
        assertEquals(1, metrics.actionQueue.unreadInquiries)
        assertEquals(1, metrics.actionQueue.pendingInvoiceRequests)
        assertEquals(1, metrics.shopFloor.activeCheckoutLocks)
        assertEquals(14, metrics.shopFloor.activeCollectorSessions)
        assertEquals(19, metrics.shopFloor.soldOrdersLast30Days)
        assertEquals(42, metrics.shopFloor.soldItemsLast30Days)
        assertEquals(1420.50, metrics.shopFloor.soldRevenueLast30Days)
        assertEquals(248950.0, metrics.catalog.activeCatalogValue)
        assertEquals(2, metrics.topZeroSearches.size)
        assertEquals("1839 Una and the Lion 5 Sovereign", metrics.topZeroSearches[0].query)
        assertEquals(12, metrics.topZeroSearches[0].count)
        assertNull(metrics.backofficeSync)
    }

    @Test
    fun testDeserializeHealthResponseWithBackofficeSyncAndFormatRelativeAge() {
        val sampleJson = """
            {
              "status": "ok",
              "healthStatus": "ok",
              "metrics": {
                "backofficeSync": {
                  "status": "in_sync",
                  "daemonOnline": true,
                  "daemonEnabled": true,
                  "lastSyncedAt": "2026-11-15T11:30:00Z",
                  "ageSeconds": 18,
                  "pollIntervalSeconds": 15,
                  "lastSummary": "Up to date",
                  "unacknowledgedEvents": 0,
                  "unpulledOrdersCount": 0,
                  "unpulledCustomersCount": 0,
                  "queuedListingsCount": 0,
                  "cmsDirty": false,
                  "parityOk": true,
                  "storefrontCounts": {
                    "activeListings": 120,
                    "reservedListings": 2,
                    "soldListings": 14,
                    "customersCount": 35,
                    "ordersCount": 14
                  },
                  "backofficeCounts": {
                    "activeListings": 120,
                    "reservedListings": 2,
                    "soldListings": 14,
                    "customersCount": 35,
                    "ordersCount": 14
                  },
                  "lastBackupAt": "2026-11-15T06:00:00Z",
                  "lastBackupAgeSeconds": 19800,
                  "localBackupStatus": "GREEN",
                  "offPcBackupStatus": "WARNING",
                  "lastOffPcBackupAt": "2026-11-14T12:00:00Z",
                  "lastOffPcBackupAgeSeconds": 84600,
                  "backupEncrypted": true
                },
                "integrity": {
                  "storage": {
                    "imageCount": 10,
                    "imageBytes": 1000,
                    "databaseBytes": 2000,
                    "vaultBytes": 4096,
                    "totalStorageBytes": 7096,
                    "totalStorageMb": 0.01
                  }
                }
              }
            }
        """.trimIndent()

        val response = json.decodeFromString(HealthResponse.serializer(), sampleJson)
        val sync = response.metrics?.backofficeSync
        assertNotNull(sync)
        assertEquals("in_sync", sync.status)
        assertTrue(sync.daemonOnline)
        assertTrue(sync.parityOk)
        assertEquals(120, sync.storefrontCounts.activeListings)
        assertEquals(14, sync.backofficeCounts?.ordersCount)
        assertEquals(19800L, sync.lastBackupAgeSeconds)
        assertEquals("GREEN", sync.localBackupStatus)
        assertEquals("WARNING", sync.offPcBackupStatus)
        assertEquals("2026-11-14T12:00:00Z", sync.lastOffPcBackupAt)
        assertEquals(84600L, sync.lastOffPcBackupAgeSeconds)
        assertEquals(true, sync.backupEncrypted)
        assertEquals(4096L, response.metrics.integrity.storage.vaultBytes)

        assertEquals("Never", formatRelativeAge(null))
        assertEquals("Just now", formatRelativeAge(3L))
        assertEquals("42s ago", formatRelativeAge(42L))
        assertEquals("3m 15s ago", formatRelativeAge(195L))
        assertEquals("14m ago", formatRelativeAge(840L))
        assertEquals("5h 30m ago", formatRelativeAge(19800L))
        assertEquals("2d 3h ago", formatRelativeAge(2 * 86400L + 3 * 3600L))
    }

    @Test
    fun testClockTimeFormatAndViewModelForegroundLifecycle() {
        val clock = formatCurrentClockTime()
        assertTrue(
            Regex("^\\d{2}:\\d{2}:\\d{2}$").matches(clock),
            "Expected HH:mm:ss clock string, got '$clock'",
        )

        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(
                repository = PulseConfigRepository(InMemoryKeyValueStorage()),
                scopeOverride = testScope,
            )
            assertTrue(vm.isInForeground())
            vm.setAppForeground(false)
            assertFalse(vm.isInForeground())
            vm.setAppForeground(true)
            assertTrue(vm.isInForeground())
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testFormatAmountAndFormatMbRoundProperlyAndPreserveNegativeSign() {
        assertEquals("£19.99", formatAmount(19.99, "£"))
        assertEquals("£20.00", formatAmount(19.995, "£"))
        assertEquals("-£0.50", formatAmount(-0.50, "£"))
        assertEquals("£0.00", formatAmount(0.0, "£"))
        assertEquals("£0.00", formatAmount(Double.NaN, "£"))

        assertEquals("1239.8", formatMb(1239.75))
        assertEquals("-0.4", formatMb(-0.36))
        assertEquals("0.0", formatMb(Double.POSITIVE_INFINITY))

        assertNull(formatStorageBreakdown(0L, 0L))
        assertEquals("DB 5.0 MB", formatStorageBreakdown(5L * 1024L * 1024L, 0L))
        assertEquals("Vault 2.5 MB", formatStorageBreakdown(0L, (2.5 * 1024 * 1024).toLong()))
        assertEquals("DB 10.0 MB · Vault 1.5 MB", formatStorageBreakdown(10L * 1024L * 1024L, (1.5 * 1024 * 1024).toLong()))

        assertEquals("£", currencySymbol("GBP"))
        assertEquals("€", currencySymbol("eur"))
        assertEquals("$", currencySymbol("USD"))
        assertEquals("$", currencySymbol(null))

        assertEquals("No Active Checkout Locks", checkoutLocksLabel(0))
        assertEquals("1 Buyer in Checkout", checkoutLocksLabel(1))
        assertEquals("3 Buyers in Checkout", checkoutLocksLabel(3))
    }

    @Test
    fun testDashboardInitialStatusAndEmailRelayDisplay() {
        val sampleConfig = StorefrontConnectionConfig(
            id = "store_1",
            name = "Shop",
            url = "https://shop.example.com",
            token = "omnix_pk_1",
        )

        assertEquals("UNPAIRED", resolveOverallStatus(activeConfig = null, errorMessage = null, health = null))
        assertEquals("UNPAIRED", resolveOverallStatus(activeConfig = null, errorMessage = "err", health = null))
        assertEquals("CONNECTING", resolveOverallStatus(activeConfig = sampleConfig, errorMessage = null, health = null))
        assertEquals("OFFLINE", resolveOverallStatus(activeConfig = sampleConfig, errorMessage = "Timeout", health = HealthResponse()))
        assertEquals("DEGRADED", resolveOverallStatus(activeConfig = sampleConfig, errorMessage = null, health = HealthResponse(healthStatus = "degraded")))
        assertEquals("ONLINE", resolveOverallStatus(activeConfig = sampleConfig, errorMessage = null, health = HealthResponse(healthStatus = "ok")))

        assertEquals("Pending" to false, resolveEmailRelayDisplay(null, 0))
        assertEquals("Pending" to false, resolveEmailRelayDisplay("", 0))
        assertEquals("Operational" to false, resolveEmailRelayDisplay("ok", 0))
        assertEquals("Unconfigured" to false, resolveEmailRelayDisplay("unconfigured", 0))
        assertEquals("Degraded (1 error)" to true, resolveEmailRelayDisplay("error", 1))
        assertEquals("Degraded (3 errors)" to true, resolveEmailRelayDisplay("degraded", 3))
    }
}
