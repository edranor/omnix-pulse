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
