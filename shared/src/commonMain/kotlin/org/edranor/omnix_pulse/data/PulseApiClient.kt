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
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlin.time.TimeSource

interface PulseHealthClient {
    suspend fun checkHealth(
        baseUrl: String,
        token: String,
        forceRefresh: Boolean = false,
    ): Result<Pair<HealthResponse, Long>>

    fun close()
}

class PulseApiClient(
    private val client: HttpClient = createDefaultHttpClient(),
) : PulseHealthClient {
    companion object {
        fun isStorefrontAdminToken(token: String): Boolean =
            token.trim().startsWith("omnix_sk_", ignoreCase = true)

        fun createDefaultHttpClient(): HttpClient = HttpClient {
            followRedirects = false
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

    override suspend fun checkHealth(
        baseUrl: String,
        token: String,
        forceRefresh: Boolean,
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

    override fun close() {
        client.close()
    }

    private fun extractScheme(url: String): String? {
        val trimmed = url.trim()
        val idx = trimmed.indexOf("://")
        return if (idx > 0) trimmed.substring(0, idx).lowercase() else null
    }

    private fun extractHost(url: String): String? {
        val trimmed = url.trim()
        val idx = trimmed.indexOf("://")
        if (idx <= 0) return null
        val authority = trimmed.substring(idx + 3).substringBefore('/').substringBefore('?').substringBefore('#')
        val hostPart = authority.substringAfterLast('@')
        return if (hostPart.startsWith("[")) {
            hostPart.substringAfter('[').substringBefore(']').lowercase().takeIf { it.isNotBlank() }
        } else {
            hostPart.substringBefore(':').lowercase().takeIf { it.isNotBlank() }
        }
    }

    private fun isLoopbackHost(host: String?): Boolean =
        host in setOf("localhost", "127.0.0.1", "::1", "10.0.2.2")

    private fun normalizeRequestBaseUrl(baseUrl: String): String {
        val trimmed = baseUrl.trim().removeSuffix("/")
        val scheme = extractScheme(trimmed)
        val host = extractHost(trimmed)
        if (scheme == "http" && host != null && !isLoopbackHost(host)) {
            return "https://" + trimmed.substring(7)
        }
        return trimmed
    }

    private suspend fun executeCheckHealth(
        baseUrl: String,
        token: String,
        forceRefresh: Boolean = false,
    ): Result<Pair<HealthResponse, Long>> {
        val cleanUrl = normalizeRequestBaseUrl(baseUrl)
        val scheme = extractScheme(cleanUrl)
        if (scheme != "https" && !(scheme == "http" && isLoopbackHost(extractHost(cleanUrl)))) {
            return Result.failure(
                IllegalArgumentException("Storefront URL must use HTTPS (http:// is allowed only for local loopback hosts)."),
            )
        }
        val healthUrl = "$cleanUrl/api/v1/pulse/health"

        val timeSource = TimeSource.Monotonic
        val mark = timeSource.markNow()

        return try {
            var response = client.get(healthUrl) {
                header("Authorization", "Bearer ${token.trim()}")
                if (forceRefresh) {
                    parameter("refresh", "true")
                }
            }
            if (response.status.value in listOf(301, 302, 307, 308)) {
                val loc = response.headers[HttpHeaders.Location]?.trim().orEmpty()
                val reqHost = extractHost(cleanUrl)
                val locHost = extractHost(loc)
                if (loc.startsWith("https://", ignoreCase = true) &&
                    reqHost != null &&
                    locHost != null &&
                    reqHost.equals(locHost, ignoreCase = true)
                ) {
                    val schemeEnd = loc.indexOf("://")
                    val pathPart = loc.substring(schemeEnd + 3).substringAfter('/', "")
                    val redirectUrl = if (pathPart.isBlank()) {
                        "${loc.removeSuffix("/")}/api/v1/pulse/health"
                    } else {
                        loc
                    }
                    response = client.get(redirectUrl) {
                        header("Authorization", "Bearer ${token.trim()}")
                        if (forceRefresh && !redirectUrl.contains("refresh=")) {
                            parameter("refresh", "true")
                        }
                    }
                } else {
                    return Result.failure(
                        Exception("Blocked unsafe redirect (${response.status.value}) from storefront."),
                    )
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
