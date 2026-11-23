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
