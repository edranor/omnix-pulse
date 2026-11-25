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

import org.edranor.omnix_pulse.platform.DeepLinkBridge
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DeepLinkBridgeTest {

    @AfterTest
    fun tearDown() {
        DeepLinkBridge.pendingPayload.value?.let { DeepLinkBridge.consume(it) }
    }

    @Test
    fun testConsumeOnlyClearsMatchingPayloadAtomically() {
        DeepLinkBridge.emit("omnixpulse://pair?v=1&url=https://a.example.com&token=omnix_pk_1")
        val first = DeepLinkBridge.pendingPayload.value!!

        // A newer payload arrives before the first is consumed
        DeepLinkBridge.emit("omnixpulse://pair?v=1&url=https://b.example.com&token=omnix_pk_2")
        val second = DeepLinkBridge.pendingPayload.value!!

        // Consuming the stale first payload must fail and leave the newer payload intact
        assertFalse(DeepLinkBridge.consume(first))
        assertEquals(second, DeepLinkBridge.pendingPayload.value)

        // Consuming the matching payload succeeds once and clears the bridge
        assertTrue(DeepLinkBridge.consume(second))
        assertNull(DeepLinkBridge.pendingPayload.value)
        assertFalse(DeepLinkBridge.consume(second))
    }

    @Test
    fun testEmitTrimsAndIgnoresBlankPayloads() {
        DeepLinkBridge.emit("   ")
        assertNull(DeepLinkBridge.pendingPayload.value)

        DeepLinkBridge.emit("  omnixpulse://pair?v=1&url=https://a.example.com&token=omnix_pk_1  ")
        assertEquals(
            "omnixpulse://pair?v=1&url=https://a.example.com&token=omnix_pk_1",
            DeepLinkBridge.pendingPayload.value,
        )
    }
}
