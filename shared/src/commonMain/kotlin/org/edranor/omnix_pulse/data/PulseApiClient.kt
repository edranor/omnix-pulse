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

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlin.time.TimeSource

class PulseApiClient(
    private val client: HttpClient = createDefaultHttpClient(),
) {
    companion object {
        fun isStorefrontAdminToken(token: String): Boolean =
            token.trim().startsWith("omnix_sk_", ignoreCase = true)

        fun createDefaultHttpClient(): HttpClient = HttpClient {
            install(ContentNegotiation) {
                json(Json {
                    ignoreUnknownKeys = true
                    coerceInputValues = true
                    isLenient = true
                })
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 10_000L
                connectTimeoutMillis = 8_000L
                socketTimeoutMillis = 8_000L
            }
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
    }

    suspend fun checkHealth(
        baseUrl: String,
        token: String,
        forceRefresh: Boolean = false,
    ): Result<Pair<HealthResponse, Long>> {
        if (isStorefrontAdminToken(token)) {
            return Result.failure(
                IllegalArgumentException(
                    "Storefront API Key (omnix_sk_...) cannot be used in Omnix Pulse. Use the read-only Omnix Pulse API Key (omnix_pk_...) or re-pair via BackOffice QR code.",
                ),
            )
        }
        var lastError: Exception? = null
        for (attempt in 0..1) {
            val result = executeCheckHealth(baseUrl, token, forceRefresh)
            if (result.isSuccess) return result
            val ex = result.exceptionOrNull() as? Exception ?: Exception("Unknown error")
            val msg = ex.message.orEmpty()
            if (msg.contains("Unauthorized") ||
                msg.contains("Storefront API Key") ||
                msg.contains("HTTP 404") ||
                msg.contains("HTTP 503")
            ) {
                return result
            }
            lastError = ex
            if (attempt == 0) {
                delay(1200L)
            }
        }
        return Result.failure(lastError ?: Exception("Connection failed"))
    }

    private suspend fun executeCheckHealth(
        baseUrl: String,
        token: String,
        forceRefresh: Boolean = false,
    ): Result<Pair<HealthResponse, Long>> {
        val cleanUrl = baseUrl.trim().removeSuffix("/")
        val healthUrl = "$cleanUrl/api/v1/pulse/health"

        val timeSource = TimeSource.Monotonic
        val mark = timeSource.markNow()

        return try {
            val response = client.get(healthUrl) {
                header("Authorization", "Bearer ${token.trim()}")
                if (forceRefresh) {
                    parameter("refresh", "true")
                }
            }

            val elapsedMs = mark.elapsedNow().inWholeMilliseconds

            when (response.status) {
                HttpStatusCode.OK -> {
                    val bodyText = response.bodyAsText()
                    val health = json.decodeFromString(HealthResponse.serializer(), bodyText)
                    Result.success(Pair(health, elapsedMs))
                }
                HttpStatusCode.Unauthorized -> Result.failure(
                    Exception("Unauthorized (401): Invalid or rotated Omnix Pulse API Key. Tap Settings to re-pair with BackOffice."),
                )
                HttpStatusCode.NotFound -> Result.failure(
                    Exception("HTTP 404: Pulse telemetry endpoint (/api/v1/pulse/health) not found — please update Omnix Storefront."),
                )
                HttpStatusCode.ServiceUnavailable -> Result.failure(
                    Exception("HTTP 503: Omnix Pulse API Key is not provisioned on Storefront yet. Open BackOffice Settings to generate one."),
                )
                else -> Result.failure(Exception("HTTP ${response.status.value}: ${response.status.description}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
