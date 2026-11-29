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

import org.edranor.omnix_pulse.ui.PulseIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PulseIconsTest {

    @Test
    fun testAllPulseIconsParseValid24x24Vectors() {
        val allIcons = listOf(
            PulseIcons.CameraAlt,
            PulseIcons.CheckCircle,
            PulseIcons.Close,
            PulseIcons.CloudDone,
            PulseIcons.CloudOff,
            PulseIcons.CloudSync,
            PulseIcons.ContentPaste,
            PulseIcons.Delete,
            PulseIcons.Email,
            PulseIcons.ErrorOutline,
            PulseIcons.ExpandLess,
            PulseIcons.ExpandMore,
            PulseIcons.Inventory2,
            PulseIcons.LocalShipping,
            PulseIcons.Lock,
            PulseIcons.MarkEmailUnread,
            PulseIcons.Payment,
            PulseIcons.QrCodeScanner,
            PulseIcons.ReceiptLong,
            PulseIcons.Refresh,
            PulseIcons.SearchOff,
            PulseIcons.Sell,
            PulseIcons.Sensors,
            PulseIcons.Settings,
            PulseIcons.ShoppingBag,
            PulseIcons.Storage,
            PulseIcons.Sync,
            PulseIcons.Warning,
        )

        assertEquals(28, allIcons.size)
        for (icon in allIcons) {
            assertEquals(24f, icon.viewportWidth, "Expected 24f viewportWidth for ${icon.name}")
            assertEquals(24f, icon.viewportHeight, "Expected 24f viewportHeight for ${icon.name}")
            assertTrue(icon.root.size > 0, "Expected non-empty vector path for ${icon.name}")
        }
    }
}
