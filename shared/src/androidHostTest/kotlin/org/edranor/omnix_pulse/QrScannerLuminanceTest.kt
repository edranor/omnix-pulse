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

import org.edranor.omnix_pulse.platform.copyYPlaneLuminance
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertSame

class QrScannerLuminanceTest {

    @Test
    fun testCopyYPlaneLuminanceReusesMatchingBufferAndHandlesRowStride() {
        // 3x2 image with rowStride=5, pixelStride=1 (2 bytes of padding per row)
        val raw = byteArrayOf(
            10, 11, 12, 99, 99,
            20, 21, 22, 99, 99,
        )
        val buffer = ByteBuffer.wrap(raw)
        val reusable = ByteArray(6)

        val out = copyYPlaneLuminance(
            buffer = buffer,
            width = 3,
            height = 2,
            rowStride = 5,
            pixelStride = 1,
            reuseBuffer = reusable,
        )

        assertSame(reusable, out, "Expected matching-size buffer to be reused without allocation")
        assertContentEquals(byteArrayOf(10, 11, 12, 20, 21, 22), out)
    }

    @Test
    fun testCopyYPlaneLuminanceHandlesPixelStrideGreaterThanOne() {
        // 2x2 image with pixelStride=2, rowStride=4
        val raw = byteArrayOf(
            1, 0, 2, 0,
            3, 0, 4, 0,
        )
        val out = copyYPlaneLuminance(
            buffer = ByteBuffer.wrap(raw),
            width = 2,
            height = 2,
            rowStride = 4,
            pixelStride = 2,
            reuseBuffer = ByteArray(2), // mismatched size -> allocates new
        )

        assertContentEquals(byteArrayOf(1, 2, 3, 4), out)
    }
}
