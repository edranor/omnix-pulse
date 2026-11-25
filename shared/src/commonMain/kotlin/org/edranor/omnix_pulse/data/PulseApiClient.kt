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

class PulseHttpException(
    val statusCode: Int,
    message: String,
    val retryable: Boolean = statusCode in 500..599 && statusCode != HttpStatusCode.ServiceUnavailable.value,
) : Exception(message)

class PulseApiClient(
    private val client: HttpClient = createDefaultHttpClient(),
    private val retryDelayMs: Long = 1200L,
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
            val shouldRetry = when (ex) {
                is IllegalArgumentException -> false
                is PulseHttpException -> ex.retryable
                else -> true
            }
            if (!shouldRetry) {
                return result
            }
            lastError = ex
            if (attempt == 0 && retryDelayMs > 0L) {
                delay(retryDelayMs)
            }
        }
        return Result.failure(lastError ?: Exception("Connection failed"))
    }

    override fun close() {
        client.close()
    }

    private data class ParsedOrigin(
        val scheme: String,
        val host: String,
        val port: Int,
    )

    private fun parseOrigin(url: String, allowQueryOrFragment: Boolean = false): ParsedOrigin? {
        val trimmed = url.trim()
        if (trimmed.isBlank() || trimmed.any { it.isWhitespace() }) return null
        if (!allowQueryOrFragment && (trimmed.contains('?') || trimmed.contains('#'))) return null
        val schemeIdx = trimmed.indexOf("://")
        if (schemeIdx <= 0) return null
        val scheme = trimmed.substring(0, schemeIdx).lowercase()
        val defaultPort = when (scheme) {
            "https" -> 443
            "http" -> 80
            else -> return null
        }
        val authority = trimmed.substring(schemeIdx + 3)
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        if (authority.isBlank() || authority.contains('@')) return null

        val host: String
        val port: Int
        if (authority.startsWith("[")) {
            val close = authority.indexOf(']')
            if (close <= 1) return null
            host = authority.substring(1, close).lowercase()
            val remainder = authority.substring(close + 1)
            port = when {
                remainder.isEmpty() -> defaultPort
                remainder.startsWith(":") -> remainder.substring(1).toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
                else -> return null
            }
        } else {
            val colonCount = authority.count { it == ':' }
            if (colonCount > 1) return null
            if (colonCount == 1) {
                host = authority.substringBefore(':').lowercase()
                port = authority.substringAfter(':').toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            } else {
                host = authority.lowercase()
                port = defaultPort
            }
        }
        if (host.isBlank()) return null
        return ParsedOrigin(scheme = scheme, host = host, port = port)
    }

    private fun isLoopbackHost(host: String?): Boolean =
        host in setOf("localhost", "127.0.0.1", "::1", "10.0.2.2")

    private suspend fun executeCheckHealth(
        baseUrl: String,
        token: String,
        forceRefresh: Boolean = false,
    ): Result<Pair<HealthResponse, Long>> {
        val cleanUrl = baseUrl.trim().removeSuffix("/")
        val origin = parseOrigin(cleanUrl, allowQueryOrFragment = false)
            ?: return Result.failure(
                IllegalArgumentException("Invalid storefront URL. Use https://host[:port] without query strings, fragments, or embedded credentials."),
            )
        if (origin.scheme != "https" && !(origin.scheme == "http" && isLoopbackHost(origin.host))) {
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
                val locOrigin = parseOrigin(loc, allowQueryOrFragment = true)
                if (locOrigin != null &&
                    locOrigin.scheme == "https" &&
                    locOrigin.host == origin.host &&
                    locOrigin.port == origin.port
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
                        IllegalArgumentException("Blocked unsafe redirect (${response.status.value}) from storefront."),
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
                    PulseHttpException(
                        statusCode = HttpStatusCode.Unauthorized.value,
                        message = "Unauthorized (401): Invalid or rotated Omnix Pulse API Key. Tap Settings to re-pair with BackOffice.",
                        retryable = false,
                    ),
                )
                HttpStatusCode.NotFound -> Result.failure(
                    PulseHttpException(
                        statusCode = HttpStatusCode.NotFound.value,
                        message = "HTTP 404: Pulse telemetry endpoint (/api/v1/pulse/health) not found — please update Omnix Storefront.",
                        retryable = false,
                    ),
                )
                HttpStatusCode.ServiceUnavailable -> Result.failure(
                    PulseHttpException(
                        statusCode = HttpStatusCode.ServiceUnavailable.value,
                        message = "HTTP 503: Omnix Pulse API Key is not provisioned on Storefront yet. Open BackOffice Settings to generate one.",
                        retryable = false,
                    ),
                )
                else -> Result.failure(
                    PulseHttpException(
                        statusCode = response.status.value,
                        message = "HTTP ${response.status.value}: ${response.status.description}",
                    ),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
