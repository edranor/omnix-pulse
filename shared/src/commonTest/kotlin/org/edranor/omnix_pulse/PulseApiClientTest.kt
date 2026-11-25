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

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineBase
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpProtocolVersion
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.util.date.GMTDate
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.InternalAPI
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.edranor.omnix_pulse.data.PulseApiClient
import org.edranor.omnix_pulse.data.PulseHttpException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PulseApiClientTest {

    private data class ScriptedResponse(
        val status: HttpStatusCode,
        val body: String = "",
        val headers: Headers = Headers.Empty,
    )

    @OptIn(InternalAPI::class)
    private class StubHttpEngine(
        private val responder: (HttpRequestData) -> ScriptedResponse,
    ) : HttpClientEngineBase("stub") {
        override val config: HttpClientEngineConfig = HttpClientEngineConfig()
        override val dispatcher: CoroutineDispatcher = Dispatchers.Default
        val recordedRequests = mutableListOf<HttpRequestData>()

        override suspend fun execute(data: HttpRequestData): HttpResponseData {
            recordedRequests.add(data)
            val resp = responder(data)
            val bodyChannel = if (resp.body.isEmpty()) {
                ByteReadChannel.Empty
            } else {
                ByteReadChannel(resp.body.encodeToByteArray())
            }
            return HttpResponseData(
                statusCode = resp.status,
                requestTime = GMTDate(),
                headers = resp.headers,
                version = HttpProtocolVersion.HTTP_1_1,
                body = bodyChannel,
                callContext = Job(data.executionContext),
            )
        }
    }

    private fun createClient(responder: (HttpRequestData) -> ScriptedResponse): Pair<PulseApiClient, StubHttpEngine> {
        val engine = StubHttpEngine(responder)
        val httpClient = HttpClient(engine) {
            followRedirects = false
        }
        return PulseApiClient(httpClient, retryDelayMs = 0L) to engine
    }

    @Test
    fun testBlocksRedirectToDifferentPortOnSameHost() = runBlocking {
        val (api, engine) = createClient {
            ScriptedResponse(
                status = HttpStatusCode.Found,
                headers = headersOf(HttpHeaders.Location, "https://shop.example.com:9999/api/v1/pulse/health"),
            )
        }
        try {
            val result = api.checkHealth("https://shop.example.com:8443", "omnix_pk_secret")
            assertTrue(result.isFailure)
            val err = result.exceptionOrNull()
            assertTrue(
                err?.message?.contains("Blocked unsafe redirect") == true,
                "Unexpected error: ${err?.stackTraceToString()}",
            )
            assertEquals(1, engine.recordedRequests.size, "Must not follow redirect to a different port or retry")
        } finally {
            api.close()
        }
    }

    @Test
    fun testAllowsRedirectToSameHostAndEquivalentDefaultPort() = runBlocking {
        var calls = 0
        val (api, engine) = createClient {
            calls++
            if (calls == 1) {
                ScriptedResponse(
                    status = HttpStatusCode.PermanentRedirect,
                    headers = headersOf(HttpHeaders.Location, "https://shop.example.com:443/api/v1/pulse/health"),
                )
            } else {
                ScriptedResponse(
                    status = HttpStatusCode.OK,
                    body = """{"status":"ok","healthStatus":"ok","listingCount":7}""",
                )
            }
        }
        try {
            val result = api.checkHealth("https://shop.example.com", "omnix_pk_secret")
            assertTrue(result.isSuccess, "Expected success but got: ${result.exceptionOrNull()?.stackTraceToString()}")
            assertEquals(7, result.getOrNull()?.first?.listingCount)
            assertEquals(2, engine.recordedRequests.size)
        } finally {
            api.close()
        }
    }

    @Test
    fun testRejectsUserInfoInBaseUrlAndRedirectLocation() = runBlocking {
        val (api1, engine1) = createClient {
            ScriptedResponse(status = HttpStatusCode.OK, body = """{"status":"ok"}""")
        }
        try {
            val result = api1.checkHealth("https://attacker.com@shop.example.com", "omnix_pk_secret")
            assertTrue(result.isFailure)
            assertEquals(0, engine1.recordedRequests.size, "Base URL with @ userinfo must be rejected before sending")
        } finally {
            api1.close()
        }

        val (api2, engine2) = createClient {
            ScriptedResponse(
                status = HttpStatusCode.Found,
                headers = headersOf(HttpHeaders.Location, "https://user:pass@shop.example.com/api/v1/pulse/health"),
            )
        }
        try {
            val result = api2.checkHealth("https://shop.example.com", "omnix_pk_secret")
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("Blocked unsafe redirect") == true)
            assertEquals(1, engine2.recordedRequests.size)
        } finally {
            api2.close()
        }
    }

    @Test
    fun testBlocksCrossHostAndHttpDowngradeRedirects() = runBlocking {
        val (apiCross, engineCross) = createClient {
            ScriptedResponse(
                status = HttpStatusCode.Found,
                headers = headersOf(HttpHeaders.Location, "https://evil.example.com/api/v1/pulse/health"),
            )
        }
        try {
            val result = apiCross.checkHealth("https://shop.example.com", "omnix_pk_secret")
            assertTrue(result.isFailure)
            assertEquals(1, engineCross.recordedRequests.size)
        } finally {
            apiCross.close()
        }

        val (apiDowngrade, engineDowngrade) = createClient {
            ScriptedResponse(
                status = HttpStatusCode.Found,
                headers = headersOf(HttpHeaders.Location, "http://shop.example.com/api/v1/pulse/health"),
            )
        }
        try {
            val result = apiDowngrade.checkHealth("https://shop.example.com", "omnix_pk_secret")
            assertTrue(result.isFailure)
            assertEquals(1, engineDowngrade.recordedRequests.size)
        } finally {
            apiDowngrade.close()
        }
    }

    @Test
    fun testRejectsCleartextHttpForNonLoopbackAndAllowsLoopbackHttp() = runBlocking {
        val (apiCleartext, engineCleartext) = createClient {
            ScriptedResponse(status = HttpStatusCode.OK, body = """{"status":"ok"}""")
        }
        try {
            val result = apiCleartext.checkHealth("http://shop.example.com", "omnix_pk_secret")
            assertTrue(result.isFailure)
            assertTrue(result.exceptionOrNull()?.message?.contains("HTTPS") == true)
            assertEquals(0, engineCleartext.recordedRequests.size, "Non-loopback http:// must be rejected before sending")
        } finally {
            apiCleartext.close()
        }

        val (apiLoopback, engineLoopback) = createClient {
            ScriptedResponse(status = HttpStatusCode.OK, body = """{"status":"ok","healthStatus":"ok","listingCount":3}""")
        }
        try {
            val result = apiLoopback.checkHealth("http://127.0.0.1:3000", "omnix_pk_secret")
            assertTrue(result.isSuccess)
            assertEquals(3, result.getOrNull()?.first?.listingCount)
            assertEquals(1, engineLoopback.recordedRequests.size)
        } finally {
            apiLoopback.close()
        }
    }

    @Test
    fun testRejectsQueryStringsAndFragmentsInBaseUrl() = runBlocking {
        val (api, engine) = createClient {
            ScriptedResponse(status = HttpStatusCode.OK, body = """{"status":"ok"}""")
        }
        try {
            val queryResult = api.checkHealth("https://shop.example.com?foo=bar", "omnix_pk_secret")
            assertTrue(queryResult.isFailure)
            assertTrue(queryResult.exceptionOrNull() is IllegalArgumentException)

            val fragmentResult = api.checkHealth("https://shop.example.com#frag", "omnix_pk_secret")
            assertTrue(fragmentResult.isFailure)
            assertTrue(fragmentResult.exceptionOrNull() is IllegalArgumentException)

            assertEquals(0, engine.recordedRequests.size, "Malformed base URLs with ? or # must be rejected before sending")
        } finally {
            api.close()
        }
    }

    @Test
    fun testDoesNotRetryClient4xxOr503Responses() = runBlocking {
        val nonRetryableStatuses = listOf(
            HttpStatusCode.BadRequest,
            HttpStatusCode.Unauthorized,
            HttpStatusCode.Forbidden,
            HttpStatusCode.NotFound,
            HttpStatusCode.TooManyRequests,
            HttpStatusCode.ServiceUnavailable,
        )
        for (status in nonRetryableStatuses) {
            val (api, engine) = createClient {
                ScriptedResponse(status = status)
            }
            try {
                val result = api.checkHealth("https://shop.example.com", "omnix_pk_secret")
                assertTrue(result.isFailure, "Expected failure for HTTP ${status.value}")
                val ex = assertIs<PulseHttpException>(result.exceptionOrNull())
                assertEquals(status.value, ex.statusCode)
                assertFalse(ex.retryable, "HTTP ${status.value} must not be marked retryable")
                assertEquals(1, engine.recordedRequests.size, "HTTP ${status.value} must not be retried")
            } finally {
                api.close()
            }
        }
    }

    @Test
    fun testRetriesTransient5xxOnceAndSucceeds() = runBlocking {
        var calls = 0
        val (api, engine) = createClient {
            calls++
            if (calls == 1) {
                ScriptedResponse(status = HttpStatusCode.BadGateway)
            } else {
                ScriptedResponse(
                    status = HttpStatusCode.OK,
                    body = """{"status":"ok","healthStatus":"ok","listingCount":19}""",
                )
            }
        }
        try {
            val result = api.checkHealth("https://shop.example.com", "omnix_pk_secret")
            assertTrue(result.isSuccess)
            assertEquals(19, result.getOrNull()?.first?.listingCount)
            assertEquals(2, engine.recordedRequests.size, "Transient HTTP 502 should be retried once")
        } finally {
            api.close()
        }
    }
}
