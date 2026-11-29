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

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.edranor.omnix_pulse.data.ActionQueueMetricsDto
import org.edranor.omnix_pulse.data.BackofficeSyncMetricsDto
import org.edranor.omnix_pulse.data.HealthResponse
import org.edranor.omnix_pulse.data.InMemoryKeyValueStorage
import org.edranor.omnix_pulse.data.KeyValueStorage
import org.edranor.omnix_pulse.data.PulseConfigRepository
import org.edranor.omnix_pulse.data.PulseHealthClient
import org.edranor.omnix_pulse.data.PulseHttpException
import org.edranor.omnix_pulse.data.StorefrontConnectionConfig
import org.edranor.omnix_pulse.data.StorefrontHealthMetricsDto
import org.edranor.omnix_pulse.ui.PulseViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PulseViewModelTest {

    private class ScriptedHealthClient(
        private val handler: suspend (callIndex: Int, baseUrl: String, token: String, forceRefresh: Boolean) -> Result<Pair<HealthResponse, Long>>,
    ) : PulseHealthClient {
        var callCount: Int = 0
            private set

        override suspend fun checkHealth(
            baseUrl: String,
            token: String,
            forceRefresh: Boolean,
        ): Result<Pair<HealthResponse, Long>> {
            val index = ++callCount
            return handler(index, baseUrl, token, forceRefresh)
        }

        override fun close() = Unit
    }

    private suspend fun awaitCondition(timeoutMs: Long = 2_000L, predicate: () -> Boolean) {
        val step = 10L
        var elapsed = 0L
        while (!predicate() && elapsed < timeoutMs) {
            delay(step)
            elapsed += step
        }
    }

    @Test
    fun testBackgroundRefreshSkipsWhilePreviousRefreshIsInFlight() = runBlocking {
        val firstRequestStarted = CompletableDeferred<Unit>()
        val releaseFirstRequest = CompletableDeferred<Unit>()
        val client = ScriptedHealthClient { callIndex, _, _, _ ->
            if (callIndex == 1) {
                firstRequestStarted.complete(Unit)
                releaseFirstRequest.await()
            }
            Result.success(HealthResponse(listingCount = 100) to 40L)
        }

        val repo = PulseConfigRepository(InMemoryKeyValueStorage()).apply {
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_a",
                    name = "Store A",
                    url = "https://store-a.example.com",
                    token = "omnix_pk_a",
                    isDefault = true,
                ),
            )
        }

        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            firstRequestStarted.await()

            // Trigger an overlapping background poll while initial refresh is still in-flight
            vm.refresh(forceRefresh = false, isBackground = true)
            delay(50L)
            assertEquals(1, client.callCount, "Background poll should be skipped while another refresh is active")

            releaseFirstRequest.complete(Unit)
            awaitCondition { vm.uiState.value.health?.listingCount == 100 }
            assertEquals(100, vm.uiState.value.health?.listingCount)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testManualRefreshSupersedesSlowInFlightRequestAndPreventsStaleOverwrite() = runBlocking {
        val firstStarted = CompletableDeferred<Unit>()
        val secondCompleted = CompletableDeferred<Unit>()
        val client = ScriptedHealthClient { callIndex, _, _, _ ->
            if (callIndex == 1) {
                firstStarted.complete(Unit)
                // Simulate a non-cancellable / slow response arriving after the second refresh finishes
                try {
                    secondCompleted.await()
                } catch (_: Throwable) {
                    // Intentionally ignore cancellation to verify generation guard also protects state
                }
                Result.success(HealthResponse(listingCount = 10) to 999L)
            } else {
                Result.success(HealthResponse(listingCount = 42) to 25L)
            }
        }

        val repo = PulseConfigRepository(InMemoryKeyValueStorage()).apply {
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_a",
                    name = "Store A",
                    url = "https://store-a.example.com",
                    token = "omnix_pk_a",
                    isDefault = true,
                ),
            )
        }

        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            firstStarted.await()

            vm.refresh(forceRefresh = true, isBackground = false)
            awaitCondition { vm.uiState.value.health?.listingCount == 42 }
            assertEquals(42, vm.uiState.value.health?.listingCount)
            assertEquals(25L, vm.uiState.value.lastPingMs)

            secondCompleted.complete(Unit)
            delay(50L)

            // Stale first response must never overwrite newer manual refresh state
            assertEquals(42, vm.uiState.value.health?.listingCount)
            assertEquals(25L, vm.uiState.value.lastPingMs)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testDeleteActiveStorefrontResetsStateAndDoesNotDiffAgainstPreviousStore() = runBlocking {
        val storeAInitial = HealthResponse(
            listingCount = 50,
            metrics = StorefrontHealthMetricsDto(
                actionQueue = ActionQueueMetricsDto(ordersReadyToDispatch = 0),
                backofficeSync = BackofficeSyncMetricsDto(status = "in_sync", daemonOnline = true),
            ),
        )
        val storeAWithSale = HealthResponse(
            listingCount = 50,
            metrics = StorefrontHealthMetricsDto(
                actionQueue = ActionQueueMetricsDto(ordersReadyToDispatch = 2),
                backofficeSync = BackofficeSyncMetricsDto(status = "in_sync", daemonOnline = true),
            ),
        )
        val storeBHealth = HealthResponse(
            listingCount = 12,
            metrics = StorefrontHealthMetricsDto(
                actionQueue = ActionQueueMetricsDto(ordersReadyToDispatch = 0),
                backofficeSync = BackofficeSyncMetricsDto(status = "offline", daemonOnline = false, ageSeconds = 3600L),
            ),
        )

        var storeACalls = 0
        val client = ScriptedHealthClient { _, baseUrl, _, _ ->
            if (baseUrl.contains("store-a")) {
                storeACalls++
                Result.success((if (storeACalls == 1) storeAInitial else storeAWithSale) to 30L)
            } else {
                Result.success(storeBHealth to 45L)
            }
        }

        val repo = PulseConfigRepository(InMemoryKeyValueStorage()).apply {
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_a",
                    name = "Store A",
                    url = "https://store-a.example.com",
                    token = "omnix_pk_a",
                    isDefault = true,
                ),
            )
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_b",
                    name = "Store B",
                    url = "https://store-b.example.com",
                    token = "omnix_pk_b",
                    isDefault = false,
                ),
            )
        }

        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            awaitCondition { vm.uiState.value.health?.listingCount == 50 }
            vm.refresh(forceRefresh = true)
            awaitCondition { vm.uiState.value.alerts.any { it.title == "New Sale Ready" } }
            assertTrue(vm.uiState.value.alerts.any { it.title == "New Sale Ready" })

            // Deleting active Store A switches to Store B; Store A's alerts and previousHealth must be cleared
            vm.deleteStorefront("store_a")
            awaitCondition { vm.uiState.value.health?.listingCount == 12 }

            assertEquals("store_b", vm.uiState.value.activeConfig?.id)
            assertEquals(12, vm.uiState.value.health?.listingCount)
            assertTrue(
                vm.uiState.value.alerts.none { it.title == "New Sale Ready" },
                "Alerts from deleted Store A should be cleared",
            )
            assertTrue(
                vm.uiState.value.alerts.none { it.title == "BackOffice Sync Offline" },
                "Store B's initial offline state must not be diffed against Store A's previous in_sync state",
            )
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testDeleteInactiveStorefrontPreservesActiveStoreState() = runBlocking {
        val storeAInitial = HealthResponse(
            listingCount = 75,
            metrics = StorefrontHealthMetricsDto(
                actionQueue = ActionQueueMetricsDto(ordersReadyToDispatch = 0),
            ),
        )
        val storeAWithSale = HealthResponse(
            listingCount = 75,
            metrics = StorefrontHealthMetricsDto(
                actionQueue = ActionQueueMetricsDto(ordersReadyToDispatch = 1),
            ),
        )
        var calls = 0
        val client = ScriptedHealthClient { _, _, _, _ ->
            calls++
            Result.success((if (calls == 1) storeAInitial else storeAWithSale) to 20L)
        }

        val repo = PulseConfigRepository(InMemoryKeyValueStorage()).apply {
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_a",
                    name = "Store A",
                    url = "https://store-a.example.com",
                    token = "omnix_pk_a",
                    isDefault = true,
                ),
            )
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_b",
                    name = "Store B",
                    url = "https://store-b.example.com",
                    token = "omnix_pk_b",
                    isDefault = false,
                ),
            )
        }

        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            awaitCondition { vm.uiState.value.health?.listingCount == 75 }
            vm.refresh(forceRefresh = true)
            awaitCondition { vm.uiState.value.alerts.any { it.title == "New Sale Ready" } }
            val callsBefore = client.callCount

            vm.deleteStorefront("store_b")
            delay(50L)

            assertEquals("store_a", vm.uiState.value.activeConfig?.id)
            assertEquals(75, vm.uiState.value.health?.listingCount)
            assertTrue(vm.uiState.value.alerts.any { it.title == "New Sale Ready" })
            assertEquals(callsBefore, client.callCount, "Deleting an inactive storefront should not force a refresh")
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testRepeatedQueueTransitionsEmitDistinctAlerts() = runBlocking {
        val counts = listOf(0, 1, 0, 1)
        var idx = 0
        val client = ScriptedHealthClient { _, _, _, _ ->
            val dispatchCount = counts.getOrElse(idx++) { 1 }
            Result.success(
                HealthResponse(
                    metrics = StorefrontHealthMetricsDto(
                        actionQueue = ActionQueueMetricsDto(ordersReadyToDispatch = dispatchCount),
                    ),
                ) to 15L,
            )
        }
        val repo = PulseConfigRepository(InMemoryKeyValueStorage()).apply {
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_a",
                    name = "Store A",
                    url = "https://store-a.example.com",
                    token = "omnix_pk_a",
                    isDefault = true,
                ),
            )
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            awaitCondition { client.callCount == 1 }
            assertEquals(0, vm.uiState.value.alerts.size)

            vm.refresh(forceRefresh = true)
            awaitCondition { client.callCount == 2 && vm.uiState.value.alerts.size == 1 }

            vm.refresh(forceRefresh = true)
            awaitCondition { client.callCount == 3 }

            vm.refresh(forceRefresh = true)
            awaitCondition { client.callCount == 4 && vm.uiState.value.alerts.size == 2 }

            assertEquals(2, vm.uiState.value.alerts.count { it.title == "New Sale Ready" })
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testSecureStorageWriteFailureSurfacesErrorInsteadOfCrashing() = runBlocking {
        val failingStorage = object : KeyValueStorage by InMemoryKeyValueStorage() {
            override fun putString(key: String, value: String) {
                throw IllegalStateException("Keystore unavailable")
            }
        }
        val repo = PulseConfigRepository(failingStorage)
        val client = ScriptedHealthClient { _, _, _, _ ->
            Result.success(HealthResponse() to 10L)
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)

            vm.saveStorefront("Shop", "https://shop.example.com", "omnix_pk_live_1")
            assertFalse(vm.uiState.value.testIsSuccess)
            assertTrue(vm.uiState.value.testFeedback?.contains("Keystore unavailable") == true)

            val qrError = vm.validateAndImportQrPayload(
                """{"v":1,"name":"Shop","url":"https://shop.example.com","token":"omnix_pk_live_1"}""",
            )
            assertNotNull(qrError)
            assertTrue(qrError.contains("Keystore unavailable"))
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testBackgroundingCancelsPollingJobAndForegroundingRestartsIt() = runBlocking {
        val client = ScriptedHealthClient { _, _, _, _ ->
            Result.success(HealthResponse() to 10L)
        }
        val repo = PulseConfigRepository(InMemoryKeyValueStorage()).apply {
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_a",
                    name = "Store A",
                    url = "https://store-a.example.com",
                    token = "omnix_pk_a",
                    isDefault = true,
                ),
            )
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            assertTrue(vm.isPollingLoopActive())

            vm.setAppForeground(false)
            assertFalse(vm.isPollingLoopActive(), "Polling loop should be cancelled while app is backgrounded")

            vm.setAppForeground(true)
            assertTrue(vm.isPollingLoopActive(), "Polling loop should restart when app returns to foreground")
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testClosingPairingDialogPreventsStaleTestConnectionResult() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val client = ScriptedHealthClient { _, _, _, _ ->
            started.complete(Unit)
            try {
                release.await()
            } catch (_: Throwable) {
                // Ignore cancellation to also exercise generation guard
            }
            Result.success(HealthResponse(healthStatus = "ok") to 15L)
        }
        val repo = PulseConfigRepository(InMemoryKeyValueStorage())
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            vm.openPairingDialog()
            vm.testConnection("https://store.example.com", "omnix_pk_1")
            started.await()
            assertTrue(vm.uiState.value.isTestingConnection)

            vm.closePairingDialog()
            assertFalse(vm.uiState.value.isTestingConnection)
            assertEquals(null, vm.uiState.value.testFeedback)

            release.complete(Unit)
            delay(50L)

            assertFalse(vm.uiState.value.isTestingConnection)
            assertEquals(null, vm.uiState.value.testFeedback)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testSecondTestConnectionSupersedesFirstAndSelectStorefrontCancelsInFlightTest() = runBlocking {
        val firstStarted = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()
        val thirdStarted = CompletableDeferred<Unit>()
        val releaseThird = CompletableDeferred<Unit>()
        val client = ScriptedHealthClient { _, baseUrl, _, _ ->
            if (baseUrl.contains("test-1")) {
                firstStarted.complete(Unit)
                try {
                    releaseFirst.await()
                } catch (_: Throwable) {
                }
                Result.failure(RuntimeException("stale error"))
            } else if (baseUrl.contains("test-2")) {
                Result.success(HealthResponse(healthStatus = "ok") to 22L)
            } else if (baseUrl.contains("test-3")) {
                thirdStarted.complete(Unit)
                try {
                    releaseThird.await()
                } catch (_: Throwable) {
                }
                Result.success(HealthResponse(healthStatus = "ok") to 99L)
            } else {
                Result.success(HealthResponse(healthStatus = "ok") to 10L)
            }
        }
        val repo = PulseConfigRepository(InMemoryKeyValueStorage()).apply {
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_a",
                    name = "Store A",
                    url = "https://store-a.example.com",
                    token = "omnix_pk_a",
                    isDefault = true,
                ),
            )
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_b",
                    name = "Store B",
                    url = "https://store-b.example.com",
                    token = "omnix_pk_b",
                    isDefault = false,
                ),
            )
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            vm.openPairingDialog()

            vm.testConnection("https://test-1.example.com", "omnix_pk_1")
            firstStarted.await()
            vm.testConnection("https://test-2.example.com", "omnix_pk_2")
            awaitCondition { vm.uiState.value.testFeedback?.contains("22ms") == true }
            assertTrue(vm.uiState.value.testIsSuccess)

            releaseFirst.complete(Unit)
            delay(50L)
            assertTrue(vm.uiState.value.testIsSuccess)
            assertTrue(vm.uiState.value.testFeedback?.contains("22ms") == true)

            vm.testConnection("https://test-3.example.com", "omnix_pk_3")
            thirdStarted.await()
            vm.selectStorefront("store_b")
            assertFalse(vm.uiState.value.isTestingConnection)
            assertEquals(null, vm.uiState.value.testFeedback)

            releaseThird.complete(Unit)
            delay(50L)
            assertFalse(vm.uiState.value.isTestingConnection)
            assertEquals(null, vm.uiState.value.testFeedback)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testSetPollingIntervalClampsBoundsInViewModelAndRepository() = runBlocking {
        val client = ScriptedHealthClient { _, _, _, _ ->
            Result.success(HealthResponse() to 10L)
        }
        val repo = PulseConfigRepository(InMemoryKeyValueStorage())
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)

            vm.setPollingInterval(0)
            assertEquals(5, vm.uiState.value.pollingIntervalSeconds)
            assertEquals(5, repo.getPollingIntervalSeconds())

            vm.setPollingInterval(-10)
            assertEquals(5, vm.uiState.value.pollingIntervalSeconds)

            vm.setPollingInterval(999)
            assertEquals(300, vm.uiState.value.pollingIntervalSeconds)
            assertEquals(300, repo.getPollingIntervalSeconds())

            vm.setPollingInterval(30)
            assertEquals(30, vm.uiState.value.pollingIntervalSeconds)
            assertEquals(30, repo.getPollingIntervalSeconds())
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testSelectAndDeleteStorefrontErrorsReportToStorefrontActionError() = runBlocking {
        val backing = InMemoryKeyValueStorage()
        var failWrites = false
        val flakeyStorage = object : KeyValueStorage by backing {
            override fun putString(key: String, value: String) {
                if (failWrites) throw IllegalStateException("Disk full")
                backing.putString(key, value)
            }
        }
        val repo = PulseConfigRepository(flakeyStorage).apply {
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_a",
                    name = "Store A",
                    url = "https://store-a.example.com",
                    token = "omnix_pk_a",
                    isDefault = true,
                ),
            )
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_b",
                    name = "Store B",
                    url = "https://store-b.example.com",
                    token = "omnix_pk_b",
                    isDefault = false,
                ),
            )
        }
        val client = ScriptedHealthClient { _, _, _, _ ->
            Result.success(HealthResponse() to 10L)
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            failWrites = true

            vm.selectStorefront("store_b")
            assertEquals(null, vm.uiState.value.pairingError)
            assertTrue(vm.uiState.value.storefrontActionError?.contains("Disk full") == true)

            vm.deleteStorefront("store_b")
            assertEquals(null, vm.uiState.value.pairingError)
            assertTrue(vm.uiState.value.storefrontActionError?.contains("Unable to delete storefront") == true)

            failWrites = false
            vm.selectStorefront("store_b")
            assertEquals(null, vm.uiState.value.storefrontActionError)
            assertEquals("store_b", vm.uiState.value.activeConfig?.id)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testSaveStorefrontEarlyValidationFailureCancelsInFlightTestConnection() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val client = ScriptedHealthClient { _, _, _, _ ->
            started.complete(Unit)
            try {
                release.await()
            } catch (_: Throwable) {
            }
            Result.success(HealthResponse(healthStatus = "ok") to 12L)
        }
        val repo = PulseConfigRepository(InMemoryKeyValueStorage())
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            vm.openPairingDialog()
            vm.testConnection("https://shop.example.com", "omnix_pk_1")
            started.await()
            assertTrue(vm.uiState.value.isTestingConnection)

            // Trigger early validation failure while testConnection is in flight
            vm.saveStorefront("Shop", "https://shop.example.com?bad=1", "omnix_pk_1")
            assertFalse(vm.uiState.value.isTestingConnection)
            assertFalse(vm.uiState.value.testIsSuccess)
            val feedback = vm.uiState.value.testFeedback
            assertNotNull(feedback)

            // Stale testConnection completing must NOT overwrite saveStorefront's validation error
            release.complete(Unit)
            delay(50L)
            assertFalse(vm.uiState.value.isTestingConnection)
            assertFalse(vm.uiState.value.testIsSuccess)
            assertEquals(feedback, vm.uiState.value.testFeedback)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testBackgroundRefreshSurfacesTyped401HttpExceptionImmediately() = runBlocking {
        var calls = 0
        val client = ScriptedHealthClient { _, _, _, _ ->
            calls++
            if (calls == 1) {
                Result.success(HealthResponse(healthStatus = "ok", listingCount = 5) to 15L)
            } else {
                Result.failure(PulseHttpException(statusCode = 401, message = "Token rejected", retryable = false))
            }
        }
        val repo = PulseConfigRepository(InMemoryKeyValueStorage()).apply {
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_a",
                    name = "Store A",
                    url = "https://store-a.example.com",
                    token = "omnix_pk_a",
                    isDefault = true,
                ),
            )
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            awaitCondition { vm.uiState.value.health?.listingCount == 5 }

            vm.refresh(forceRefresh = false, isBackground = true)
            awaitCondition { vm.uiState.value.errorMessage != null }
            assertEquals("Token rejected", vm.uiState.value.errorMessage)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testSaveStorefrontRejectsBlankTokenAndExplainsInvalidQueryUrl() = runBlocking {
        val client = ScriptedHealthClient { _, _, _, _ ->
            Result.success(HealthResponse() to 10L)
        }
        val repo = PulseConfigRepository(InMemoryKeyValueStorage())
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)

            vm.saveStorefront("Shop", "https://shop.example.com", "   ")
            assertFalse(vm.uiState.value.testIsSuccess)
            assertTrue(vm.uiState.value.testFeedback?.contains("API Key is required") == true)
            assertTrue(repo.getConfigs().isEmpty())

            vm.saveStorefront("Shop", "https://shop.example.com?foo=bar", "omnix_pk_1")
            assertFalse(vm.uiState.value.testIsSuccess)
            assertTrue(vm.uiState.value.testFeedback?.contains("query strings") == true)
            assertTrue(repo.getConfigs().isEmpty())
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testSetAutoPollingPersistsAndControlsPollingLoop() = runBlocking {
        val client = ScriptedHealthClient { _, _, _, _ ->
            Result.success(HealthResponse() to 10L)
        }
        val storage = InMemoryKeyValueStorage()
        val repo = PulseConfigRepository(storage).apply {
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_a",
                    name = "Store A",
                    url = "https://store-a.example.com",
                    token = "omnix_pk_a",
                    isDefault = true,
                ),
            )
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            assertTrue(vm.uiState.value.isAutoPolling)
            assertTrue(vm.isPollingLoopActive())

            vm.setAutoPolling(false)
            assertFalse(vm.uiState.value.isAutoPolling)
            assertFalse(repo.isAutoPollingEnabled())
            assertFalse(vm.isPollingLoopActive(), "Disabling auto-polling should cancel the polling loop")

            // Returning to foreground while paused must not restart the polling loop
            vm.setAppForeground(false)
            vm.setAppForeground(true)
            assertFalse(vm.isPollingLoopActive())

            // Re-enabling auto-polling restarts the loop
            vm.setAutoPolling(true)
            assertTrue(vm.uiState.value.isAutoPolling)
            assertTrue(repo.isAutoPollingEnabled())
            assertTrue(vm.isPollingLoopActive())
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun testDismissAllAlertsClearsAllQueuedAlerts() = runBlocking {
        val counts = listOf(0, 1, 0, 1)
        var idx = 0
        val client = ScriptedHealthClient { _, _, _, _ ->
            val dispatchCount = counts.getOrElse(idx++) { 1 }
            Result.success(
                HealthResponse(
                    metrics = StorefrontHealthMetricsDto(
                        actionQueue = ActionQueueMetricsDto(ordersReadyToDispatch = dispatchCount),
                    ),
                ) to 15L,
            )
        }
        val repo = PulseConfigRepository(InMemoryKeyValueStorage()).apply {
            saveConfig(
                StorefrontConnectionConfig(
                    id = "store_a",
                    name = "Store A",
                    url = "https://store-a.example.com",
                    token = "omnix_pk_a",
                    isDefault = true,
                ),
            )
        }
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val vm = PulseViewModel(repository = repo, apiClient = client, scopeOverride = testScope)
            awaitCondition { client.callCount == 1 }
            vm.refresh(forceRefresh = true)
            awaitCondition { client.callCount == 2 && vm.uiState.value.alerts.size == 1 }
            vm.refresh(forceRefresh = true)
            awaitCondition { client.callCount == 3 }
            vm.refresh(forceRefresh = true)
            awaitCondition { client.callCount == 4 && vm.uiState.value.alerts.size == 2 }

            vm.dismissAllAlerts()
            assertTrue(vm.uiState.value.alerts.isEmpty())
        } finally {
            testScope.cancel()
        }
    }
}
