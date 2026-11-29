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
