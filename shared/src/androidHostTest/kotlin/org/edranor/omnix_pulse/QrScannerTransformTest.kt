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

import android.view.Surface
import org.edranor.omnix_pulse.platform.computePreviewTransform
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class QrScannerTransformTest {

    @Test
    fun testPortraitDisplayWith90SensorCenterCropsWithoutDistortion() {
        // 1280x720 landscape sensor buffer with 90-degree sensor orientation -> natural 720x1280
        // Rendered inside 1000x900 TextureView at Surface.ROTATION_0
        val spec = computePreviewTransform(
            viewWidth = 1000,
            viewHeight = 900,
            bufferWidth = 1280,
            bufferHeight = 720,
            sensorOrientation = 90,
            displayRotation = Surface.ROTATION_0,
        )

        assertEquals(0f, spec.rotationDegrees)
        assertClose(1.0f, spec.scaleX)
        assertClose(1777.7778f / 900f, spec.scaleY)
        // Resulting rendered aspect ratio matches 720 / 1280 = 0.5625
        val renderedAspect = (1000f * spec.scaleX) / (900f * spec.scaleY)
        assertClose(720f / 1280f, renderedAspect)
    }

    @Test
    fun testLandscape90DisplayWith90SensorRotates270AndPreservesAspect() {
        // Device rotated to Surface.ROTATION_90 in 1600x900 view
        val spec = computePreviewTransform(
            viewWidth = 1600,
            viewHeight = 900,
            bufferWidth = 1280,
            bufferHeight = 720,
            sensorOrientation = 90,
            displayRotation = Surface.ROTATION_90,
        )

        assertEquals(270f, spec.rotationDegrees)
        // After 270-degree rotation, scaled X becomes rendered height and scaled Y becomes rendered width
        val renderedWidth = 900f * spec.scaleY
        val renderedHeight = 1600f * spec.scaleX
        assertClose(1600f, renderedWidth)
        assertClose(900f, renderedHeight)
    }

    @Test
    fun testLandscape270DisplayRotates90And180DisplayRotates180() {
        val rot270 = computePreviewTransform(
            viewWidth = 1280,
            viewHeight = 720,
            bufferWidth = 1280,
            bufferHeight = 720,
            sensorOrientation = 90,
            displayRotation = Surface.ROTATION_270,
        )
        assertEquals(90f, rot270.rotationDegrees)

        val rot180 = computePreviewTransform(
            viewWidth = 720,
            viewHeight = 1280,
            bufferWidth = 1280,
            bufferHeight = 720,
            sensorOrientation = 90,
            displayRotation = Surface.ROTATION_180,
        )
        assertEquals(180f, rot180.rotationDegrees)
        assertClose(1f, rot180.scaleX)
        assertClose(1f, rot180.scaleY)

        // Same view dimensions at ROTATION_0 vs ROTATION_180 must still differ by 180 degrees
        val rot0SameSize = computePreviewTransform(
            viewWidth = 720,
            viewHeight = 1280,
            bufferWidth = 1280,
            bufferHeight = 720,
            sensorOrientation = 90,
            displayRotation = Surface.ROTATION_0,
        )
        assertEquals(0f, rot0SameSize.rotationDegrees)
        assertClose(rot0SameSize.scaleX, rot180.scaleX)
        assertClose(rot0SameSize.scaleY, rot180.scaleY)
    }

    @Test
    fun testSensorOrientation0DoesNotSwapNaturalAxes() {
        val spec = computePreviewTransform(
            viewWidth = 1280,
            viewHeight = 720,
            bufferWidth = 1280,
            bufferHeight = 720,
            sensorOrientation = 0,
            displayRotation = Surface.ROTATION_0,
        )

        assertEquals(0f, spec.rotationDegrees)
        assertClose(1f, spec.scaleX)
        assertClose(1f, spec.scaleY)
    }

    @Test
    fun testZeroOrNegativeDimensionsReturnIdentity() {
        val spec = computePreviewTransform(
            viewWidth = 0,
            viewHeight = 900,
            bufferWidth = 1280,
            bufferHeight = 720,
            sensorOrientation = 90,
            displayRotation = Surface.ROTATION_0,
        )

        assertEquals(1f, spec.scaleX)
        assertEquals(1f, spec.scaleY)
        assertEquals(0f, spec.rotationDegrees)
    }

    private fun assertClose(expected: Float, actual: Float, tolerance: Float = 0.001f) {
        assertTrue(
            abs(expected - actual) <= tolerance,
            "Expected $expected (±$tolerance) but was $actual",
        )
    }
}
