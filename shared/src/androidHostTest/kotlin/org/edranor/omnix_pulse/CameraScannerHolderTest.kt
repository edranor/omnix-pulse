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

import org.edranor.omnix_pulse.platform.CameraScannerHolder
import org.edranor.omnix_pulse.platform.isCameraPermissionPermanentlyDenied
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CameraScannerHolderTest {

    @Test
    fun testStopSessionInvalidatesPreviousGenerationCallbacks() {
        val holder = CameraScannerHolder()
        val gen1 = holder.sessionGeneration
        assertTrue(holder.isSessionActive(gen1))

        var dispatched = 0
        assertTrue(holder.dispatchIfSessionActive(gen1) { dispatched++ })
        assertEquals(1, dispatched)

        holder.stopSession()
        assertFalse(holder.isSessionActive(gen1), "Previous session generation must be inactive after stopSession()")
        assertFalse(holder.dispatchIfSessionActive(gen1) { dispatched++ })
        assertEquals(1, dispatched)

        val gen2 = holder.sessionGeneration
        assertTrue(holder.isSessionActive(gen2), "New session generation should be active after stopSession()")
        assertTrue(holder.dispatchIfSessionActive(gen2) { dispatched++ })
        assertEquals(2, dispatched)
    }

    @Test
    fun testDisposeBlocksAllCallbacksEvenForCurrentGeneration() {
        val holder = CameraScannerHolder()
        val gen = holder.sessionGeneration
        holder.dispose()

        assertFalse(holder.isSessionActive(gen))
        assertFalse(holder.isSessionActive(holder.sessionGeneration))

        var invoked = false
        assertFalse(holder.dispatchIfSessionActive(holder.sessionGeneration) { invoked = true })
        assertFalse(invoked)
    }

    @Test
    fun testStopSessionIfActivePreventsStaleCallbackFromStoppingNewerSessionOrClobberingError() {
        val holder = CameraScannerHolder()
        val gen1 = holder.sessionGeneration

        // Session 1 encounters an error and atomically stops itself
        val stoppedGen = holder.stopSessionIfActive(gen1)
        assertEquals(gen1 + 1, stoppedGen)
        assertEquals(null, holder.stopSessionIfActive(gen1), "Second stale stop for gen1 must be a no-op")

        // Before the queued main-thread error runs, a fresh session starts
        val gen2 = holder.stopSession()
        assertEquals(stoppedGen!! + 1, gen2)

        // Queued error callback from gen1 (keyed on stoppedGen) must not clobber gen2
        var errorDelivered = false
        assertFalse(holder.dispatchIfSessionActive(stoppedGen) { errorDelivered = true })
        assertFalse(errorDelivered)
        assertTrue(holder.isSessionActive(gen2), "Newer session gen2 must remain active")

        // Dispose blocks stopSessionIfActive too
        holder.dispose()
        assertEquals(null, holder.stopSessionIfActive(gen2))
    }

    @Test
    fun testCameraPermissionPermanentlyDeniedDetection() {
        assertFalse(isCameraPermissionPermanentlyDenied(hasPermission = true, hasRequested = true, shouldShowRationale = false))
        assertFalse(isCameraPermissionPermanentlyDenied(hasPermission = false, hasRequested = false, shouldShowRationale = false))
        assertFalse(isCameraPermissionPermanentlyDenied(hasPermission = false, hasRequested = true, shouldShowRationale = true))
        assertTrue(isCameraPermissionPermanentlyDenied(hasPermission = false, hasRequested = true, shouldShowRationale = false))
    }
}
