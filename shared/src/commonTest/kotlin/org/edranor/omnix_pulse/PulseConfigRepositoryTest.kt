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

import org.edranor.omnix_pulse.data.InMemoryKeyValueStorage
import org.edranor.omnix_pulse.data.PulseApiClient
import org.edranor.omnix_pulse.data.PulseConfigRepository
import org.edranor.omnix_pulse.data.StorefrontConnectionConfig
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PulseConfigRepositoryTest {

    private lateinit var storage: InMemoryKeyValueStorage
    private lateinit var repository: PulseConfigRepository

    @BeforeTest
    fun setUp() {
        storage = InMemoryKeyValueStorage()
        repository = PulseConfigRepository(storage)
    }

    @Test
    fun testSaveAndRetrieveStorefrontConfigs() {
        val config1 = StorefrontConnectionConfig(
            id = "store_1",
            name = "Numismatic Shop",
            url = "https://coins.example.com",
            token = "token_abc_123",
            isDefault = true,
        )
        val config2 = StorefrontConnectionConfig(
            id = "store_2",
            name = "Stamps Shop",
            url = "https://stamps.example.com",
            token = "token_xyz_789",
            isDefault = false,
        )

        repository.saveConfig(config1)
        repository.saveConfig(config2)

        val all = repository.getConfigs()
        assertEquals(2, all.size)

        val active = repository.getActiveConfig()
        assertNotNull(active)
        assertEquals("store_1", active.id)

        repository.setActiveConfigId("store_2")
        assertEquals("store_2", repository.getActiveConfig()?.id)

        repository.removeConfig("store_1")
        assertEquals(1, repository.getConfigs().size)
        assertEquals("store_2", repository.getActiveConfig()?.id)
    }

    @Test
    fun testParseAndImportPairingJson() {
        val jsonText = """
            {
              "v": 1,
              "name": "Coins on a Budget",
              "url": "https://omnix.rwscott.co.uk",
              "token": "omnix_pk_live_test_token"
            }
        """.trimIndent()

        val payload = repository.parsePairingPayload(jsonText)
        assertNotNull(payload)
        assertEquals(1, payload.v)
        assertEquals("Coins on a Budget", payload.name)
        assertEquals("https://omnix.rwscott.co.uk", payload.url)
        assertEquals("omnix_pk_live_test_token", payload.token)

        assertNull(repository.parsePairingPayload("""{"v":1,"name":"Shop","url":"","token":"omnix_pk_123"}"""))
        assertNull(repository.parsePairingPayload("""{"v":1,"name":"Shop","url":"https://omnix.rwscott.co.uk","token":"   "}"""))

        val config = repository.importFromPairingPayload(payload)
        assertEquals("Coins on a Budget", config.name)
        assertEquals("https://omnix.rwscott.co.uk", config.url)

        val active = repository.getActiveConfig()
        assertNotNull(active)
        assertEquals(config.id, active.id)
    }

    @Test
    fun testRejectsStorefrontAdminKeyInPulse() {
        assertTrue(PulseApiClient.isStorefrontAdminToken("omnix_sk_abc123"))
        assertTrue(PulseApiClient.isStorefrontAdminToken("  OMNIX_SK_ABC123  "))
        assertFalse(PulseApiClient.isStorefrontAdminToken("omnix_pk_abc123"))

        val adminQr = """
            {
              "v": 1,
              "name": "Coins on a Budget",
              "url": "https://omnix.rwscott.co.uk",
              "token": "omnix_sk_admin_secret_key"
            }
        """.trimIndent()
        val rejected = repository.validatePairingPayload(adminQr)
        assertTrue(rejected.isFailure)
        assertTrue(rejected.exceptionOrNull()?.message?.contains("Storefront admin key") == true)

        val pulseQr = """
            {
              "v": 1,
              "name": "Coins on a Budget",
              "url": "https://omnix.rwscott.co.uk",
              "token": "omnix_pk_read_only_key"
            }
        """.trimIndent()
        val accepted = repository.validatePairingPayload(pulseQr)
        assertTrue(accepted.isSuccess)
        assertEquals("omnix_pk_read_only_key", accepted.getOrNull()?.token)
    }

    @Test
    fun testPollingIntervalPreferences() {
        assertEquals(15, repository.getPollingIntervalSeconds())

        repository.setPollingIntervalSeconds(30)
        assertEquals(30, repository.getPollingIntervalSeconds())

        // Out of bounds defaults to 15
        repository.setPollingIntervalSeconds(1000)
        assertEquals(15, repository.getPollingIntervalSeconds())
    }

    @Test
    fun testParseAndValidateOmnixPulseDeepLinkUri() {
        val uri =
            "omnixpulse://pair?v=1&name=Coins+on+a+Budget&url=https%3A%2F%2Fomnix.rwscott.co.uk&token=omnix_pk_live_12345"
        val parsed = repository.parsePairingPayload(uri)
        assertNotNull(parsed)
        assertEquals(1, parsed.v)
        assertEquals("Coins on a Budget", parsed.name)
        assertEquals("https://omnix.rwscott.co.uk", parsed.url)
        assertEquals("omnix_pk_live_12345", parsed.token)

        val validated = repository.validatePairingPayload(uri)
        assertTrue(validated.isSuccess)

        val utf8Uri =
            "omnixpulse://pair?v=1&name=Coins+%26+Medals+%C2%A3&url=https%3A%2F%2Fomnix.rwscott.co.uk&token=omnix_pk_utf8"
        val utf8Parsed = repository.parsePairingPayload(utf8Uri)
        assertNotNull(utf8Parsed)
        assertEquals("Coins & Medals £", utf8Parsed.name)

        val adminUri =
            "omnixpulse://pair?v=1&name=Coins+on+a+Budget&url=https%3A%2F%2Fomnix.rwscott.co.uk&token=omnix_sk_admin_123"
        val rejected = repository.validatePairingPayload(adminUri)
        assertTrue(rejected.isFailure)
        assertTrue(rejected.exceptionOrNull()?.message?.contains("Storefront admin key") == true)
    }
}
