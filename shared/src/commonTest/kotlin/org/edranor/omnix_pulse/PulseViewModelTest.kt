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

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.edranor.omnix_pulse.data.HealthResponse
import org.edranor.omnix_pulse.data.InMemoryKeyValueStorage
import org.edranor.omnix_pulse.data.PulseConfigRepository
import org.edranor.omnix_pulse.data.PulseHealthClient
import org.edranor.omnix_pulse.data.StorefrontConnectionConfig
import org.edranor.omnix_pulse.ui.PulseViewModel
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
