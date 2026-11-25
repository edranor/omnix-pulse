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

package org.edranor.omnix_pulse.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Lightweight subset of Material Outlined 24x24 vector icons used by Omnix Pulse.
 * Replaces the monolithic compose.materialIconsExtended artifact to keep builds fast and binaries small.
 */
object PulseIcons {

    private fun outlined(name: String, vararg pathData: String): ImageVector =
        ImageVector.Builder(
            name = "PulseIcons.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            val fill = SolidColor(Color.Black)
            for (d in pathData) {
                addPath(
                    pathData = PathParser().parsePathString(d).toNodes(),
                    fill = fill,
                )
            }
        }.build()

    val CameraAlt: ImageVector by lazy {
        outlined(
            "CameraAlt",
            "M20,4h-3.17L15,2H9L7.17,4H4C2.9,4 2,4.9 2,6v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6C22,4.9 21.1,4 20,4zM20,18H4V6h4.05l1.83,-2h4.24l1.83,2H20V18zM12,7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5s5,-2.24 5,-5S14.76,7 12,7zM12,15c-1.65,0 -3,-1.35 -3,-3s1.35,-3 3,-3s3,1.35 3,3S13.65,15 12,15z",
        )
    }

    val CheckCircle: ImageVector by lazy {
        outlined(
            "CheckCircle",
            "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10s10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8s8,3.59 8,8S16.41,20 12,20zM16.59,7.58L10,14.17l-2.59,-2.58L6,13l4,4l8,-8L16.59,7.58z",
        )
    }

    val Close: ImageVector by lazy {
        outlined(
            "Close",
            "M19,6.41L17.59,5L12,10.59L6.41,5L5,6.41L10.59,12L5,17.59L6.41,19L12,13.41L17.59,19L19,17.59L13.41,12L19,6.41z",
        )
    }

    val CloudDone: ImageVector by lazy {
        outlined(
            "CloudDone",
            "M19.35,10.04C18.67,6.59 15.64,4 12,4C9.11,4 6.6,5.64 5.35,8.04C2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5C24,12.36 21.95,10.22 19.35,10.04zM19,18H6c-2.21,0 -4,-1.79 -4,-4c0,-2.05 1.53,-3.76 3.56,-3.97l1.07,-0.11l0.5,-0.95C8.08,7.14 9.94,6 12,6c2.62,0 4.88,1.86 5.39,4.43l0.3,1.5l1.53,0.11C20.78,12.14 22,13.45 22,15C22,16.65 20.65,18 19,18zM10,14.18l-2.09,-2.09L6.5,13.5L10,17l6.01,-6.01l-1.41,-1.41L10,14.18z",
        )
    }

    val CloudOff: ImageVector by lazy {
        outlined(
            "CloudOff",
            "M24,15c0,-2.64 -2.05,-4.78 -4.65,-4.96C18.67,6.59 15.64,4 12,4c-1.33,0 -2.57,0.36 -3.65,0.97l1.49,1.49C10.51,6.17 11.23,6 12,6c3.04,0 5.5,2.46 5.5,5.5v0.5H19c1.66,0 3,1.34 3,3c0,0.99 -0.48,1.85 -1.21,2.4l1.41,1.41C23.3,17.9 24,16.53 24,15zM3,5.27l2.77,2.77h-0.42C2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h11.73l2,2L21,20.73L4.27,4L3,5.27zM7.73,10l8,8H6c-2.21,0 -4,-1.79 -4,-4s1.79,-4 4,-4H7.73z",
        )
    }

    val CloudSync: ImageVector by lazy {
        outlined(
            "CloudSync",
            "M21.5,14.98c-0.02,0 -0.03,0 -0.05,0.01C21.2,13.3 19.76,12 18,12c-1.4,0 -2.6,0.83 -3.16,2.02C14.73,14.01 14.62,14 14.5,14c-1.38,0 -2.5,1.12 -2.5,2.5S13.12,19 14.5,19h7c1.38,0 2.5,-1.12 2.5,-2.5S22.88,14.98 21.5,14.98zM12,4V1L8,5l4,4V6c3.31,0 6,2.69 6,6c0,1.01 -0.25,1.97 -0.7,2.8l1.46,1.46C19.54,15.03 20,13.57 20,12C20,7.58 16.42,4 12,4zM6,12c0,-1.01 0.25,-1.97 0.7,-2.8L5.24,7.74C4.46,8.97 4,10.43 4,12c0,4.42 3.58,8 8,8v3l4,-4l-4,-4v3C8.69,18 6,15.31 6,12z",
        )
    }

    val ContentPaste: ImageVector by lazy {
        outlined(
            "ContentPaste",
            "M19,2h-4.18C14.4,0.84 13.3,0 12,0S9.6,0.84 9.18,2H5C3.9,2 3,2.9 3,4v16c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V4C21,2.9 20.1,2 19,2zM12,2c0.55,0 1,0.45 1,1s-0.45,1 -1,1s-1,-0.45 -1,-1S11.45,2 12,2zM19,20H5V4h2v3h10V4h2V20z",
        )
    }

    val Delete: ImageVector by lazy {
        outlined(
            "Delete",
            "M16,9v10H8V9H16M14.5,3h-5l-1,1H5v2h14V4h-3.5L14.5,3zM18,7H6v12c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7z",
        )
    }

    val Email: ImageVector by lazy {
        outlined(
            "Email",
            "M22,6c0,-1.1 -0.9,-2 -2,-2H4C2.9,4 2,4.9 2,6v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6zM20,6l-8,5L4,6H20zM20,18H4V8l8,5l8,-5V18z",
        )
    }

    val ErrorOutline: ImageVector by lazy {
        outlined(
            "ErrorOutline",
            "M11,15h2v2h-2V15zM11,7h2v6h-2V7zM11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8s8,3.58 8,8S16.42,20 12,20z",
        )
    }

    val ExpandLess: ImageVector by lazy {
        outlined(
            "ExpandLess",
            "M12,8l-6,6l1.41,1.41L12,10.83l4.59,4.58L18,14L12,8z",
        )
    }

    val ExpandMore: ImageVector by lazy {
        outlined(
            "ExpandMore",
            "M16.59,8.59L12,13.17L7.41,8.59L6,10l6,6l6,-6L16.59,8.59z",
        )
    }

    val Inventory2: ImageVector by lazy {
        outlined(
            "Inventory2",
            "M20,2H4C3,2 2,2.9 2,4v3.01C2,7.73 2.43,8.35 3,8.7V20c0,1.1 1.1,2 2,2h14c0.9,0 2,-0.9 2,-2V8.7c0.57,-0.35 1,-0.97 1,-1.69V4C22,2.9 21,2 20,2zM19,20H5V9h14V20zM20,7H4V4h16V7zM9,12h6v2H9V12z",
        )
    }

    val LocalShipping: ImageVector by lazy {
        outlined(
            "LocalShipping",
            "M20,8h-3V4H3C1.9,4 1,4.9 1,6v11h2c0,1.66 1.34,3 3,3s3,-1.34 3,-3h6c0,1.66 1.34,3 3,3s3,-1.34 3,-3h2v-5L20,8zM19.5,9.5l1.96,2.5H17V9.5H19.5zM6,18c-0.55,0 -1,-0.45 -1,-1s0.45,-1 1,-1s1,0.45 1,1S6.55,18 6,18zM8.22,15c-0.55,-0.61 -1.33,-1 -2.22,-1s-1.67,0.39 -2.22,1H3V6h12v9H8.22zM18,18c-0.55,0 -1,-0.45 -1,-1s0.45,-1 1,-1s1,0.45 1,1S18.55,18 18,18z",
        )
    }

    val Lock: ImageVector by lazy {
        outlined(
            "Lock",
            "M18,8h-1V6c0,-2.76 -2.24,-5 -5,-5S7,3.24 7,6v2H6C4.9,8 4,8.9 4,10v10c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V10C20,8.9 19.1,8 18,8zM9,6c0,-1.66 1.34,-3 3,-3s3,1.34 3,3v2H9V6zM18,20H6V10h12V20zM12,17c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2s-2,0.9 -2,2S10.9,17 12,17z",
        )
    }

    val MarkEmailUnread: ImageVector by lazy {
        outlined(
            "MarkEmailUnread",
            "M22,8.98V18c0,1.1 -0.9,2 -2,2H4c-1.1,0 -2,-0.9 -2,-2V6c0,-1.1 0.9,-2 2,-2h10.1C14.04,4.32 14,4.66 14,5s0.04,0.68 0.1,1H4l8,5l3.67,-2.29c0.47,0.43 1.02,0.76 1.63,0.98L12,13L4,8v10h16V9.9C20.74,9.75 21.42,9.42 22,8.98zM16,5c0,1.66 1.34,3 3,3s3,-1.34 3,-3s-1.34,-3 -3,-3S16,3.34 16,5z",
        )
    }

    val Payment: ImageVector by lazy {
        outlined(
            "Payment",
            "M20,4H4C2.89,4 2.01,4.89 2.01,6L2,18c0,1.11 0.89,2 2,2h16c1.11,0 2,-0.89 2,-2V6C22,4.89 21.11,4 20,4zM20,18H4v-6h16V18zM20,8H4V6h16V8z",
        )
    }

    val QrCodeScanner: ImageVector by lazy {
        outlined(
            "QrCodeScanner",
            "M9.5,6.5v3h-3v-3H9.5M11,5H5v6h6V5L11,5zM9.5,14.5v3h-3v-3H9.5M11,13H5v6h6V13L11,13zM17.5,6.5v3h-3v-3H17.5M19,5h-6v6h6V5L19,5zM13,13h1.5v1.5H13V13zM14.5,14.5H16V16h-1.5V14.5zM16,13h1.5v1.5H16V13zM13,16h1.5v1.5H13V16zM14.5,17.5H16V19h-1.5V17.5zM16,16h1.5v1.5H16V16zM17.5,14.5H19V16h-1.5V14.5zM17.5,17.5H19V19h-1.5V17.5zM22,7h-2V4h-3V2h5V7zM22,22v-5h-2v3h-3v2H22zM2,22h5v-2H4v-3H2V22zM2,2v5h2V4h3V2H2z",
        )
    }

    val ReceiptLong: ImageVector by lazy {
        outlined(
            "ReceiptLong",
            "M19.5,3.5L18,2l-1.5,1.5L15,2l-1.5,1.5L12,2l-1.5,1.5L9,2L7.5,3.5L6,2v14H3v3c0,1.66 1.34,3 3,3h12c1.66,0 3,-1.34 3,-3V2L19.5,3.5zM15,20H6c-0.55,0 -1,-0.45 -1,-1v-1h10V20zM19,19c0,0.55 -0.45,1 -1,1s-1,-0.45 -1,-1v-3H8V5h11V19zM9,7h6v2H9V7zM16,7h2v2h-2V7zM9,10h6v2H9V10zM16,10h2v2h-2V10z",
        )
    }

    val Refresh: ImageVector by lazy {
        outlined(
            "Refresh",
            "M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -7.99,3.58 -7.99,8s3.57,8 7.99,8c3.73,0 6.84,-2.55 7.73,-6h-2.08c-0.82,2.33 -3.04,4 -5.65,4c-3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4L17.65,6.35z",
        )
    }

    val SearchOff: ImageVector by lazy {
        outlined(
            "SearchOff",
            "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5C16,5.91 13.09,3 9.5,3C6.08,3 3.28,5.64 3.03,9h2.02C5.3,6.75 7.18,5 9.5,5C11.99,5 14,7.01 14,9.5S11.99,14 9.5,14c-0.17,0 -0.33,-0.03 -0.5,-0.05v2.02C9.17,15.99 9.33,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57L14,14.71v0.79l5,4.99L20.49,19L15.5,14zM6.47,10.82L4,13.29l-2.47,-2.47l-0.71,0.71L3.29,14l-2.47,2.47l0.71,0.71L4,14.71l2.47,2.47l0.71,-0.71L4.71,14l2.47,-2.47L6.47,10.82z",
        )
    }

    val Sell: ImageVector by lazy {
        outlined(
            "Sell",
            "M21.41,11.41l-8.83,-8.83C12.21,2.21 11.7,2 11.17,2H4C2.9,2 2,2.9 2,4v7.17c0,0.53 0.21,1.04 0.59,1.41l8.83,8.83c0.78,0.78 2.05,0.78 2.83,0l7.17,-7.17C22.2,13.46 22.2,12.2 21.41,11.41zM12.83,20L4,11.17V4h7.17L20,12.83L12.83,20zM6.5,5C5.67,5 5,5.67 5,6.5S5.67,8 6.5,8S8,7.33 8,6.5S7.33,5 6.5,5z",
        )
    }

    val Sensors: ImageVector by lazy {
        outlined(
            "Sensors",
            "M7.76,16.24l-1.41,1.41C4.78,16.1 4,14.05 4,12c0,-2.05 0.78,-4.1 2.34,-5.66l1.41,1.41C6.59,8.93 6,10.46 6,12S6.59,15.07 7.76,16.24zM12,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2s2,-0.9 2,-2S13.1,10 12,10zM20,12c0,2.05 -0.78,4.1 -2.34,5.66l-1.41,-1.41C17.41,15.07 18,13.54 18,12s-0.59,-3.07 -1.76,-4.24l1.41,-1.41C19.22,7.9 20,9.95 20,12zM4.93,4.93C3.12,6.74 2,9.24 2,12s1.12,5.26 2.93,7.07l1.41,-1.41C4.89,16.21 4,14.21 4,12s0.89,-4.21 2.34,-5.66L4.93,4.93zM19.07,4.93l-1.41,1.41C19.11,7.79 20,9.79 20,12s-0.89,4.21 -2.34,5.66l1.41,1.41C20.88,17.26 22,14.76 22,12S20.88,6.74 19.07,4.93z",
        )
    }

    val Settings: ImageVector by lazy {
        outlined(
            "Settings",
            "M19.43,12.98c0.04,-0.32 0.07,-0.64 0.07,-0.98c0,-0.34 -0.03,-0.66 -0.07,-0.98l2.11,-1.65c0.19,-0.15 0.24,-0.42 0.12,-0.64l-2,-3.46c-0.09,-0.16 -0.26,-0.25 -0.44,-0.25c-0.06,0 -0.12,0.01 -0.17,0.03l-2.49,1c-0.52,-0.4 -1.08,-0.73 -1.69,-0.98l-0.38,-2.65C14.46,2.18 14.25,2 14,2h-4C9.75,2 9.54,2.18 9.51,2.42L9.13,5.07C8.52,5.32 7.96,5.66 7.44,6.05l-2.49,-1c-0.06,-0.02 -0.12,-0.03 -0.18,-0.03c-0.17,0 -0.34,0.09 -0.43,0.25l-2,3.46C2.21,8.95 2.27,9.22 2.46,9.37l2.11,1.65C4.53,11.34 4.5,11.67 4.5,12c0,0.33 0.03,0.66 0.07,0.98l-2.11,1.65c-0.19,0.15 -0.24,0.42 -0.12,0.64l2,3.46c0.09,0.16 0.26,0.25 0.44,0.25c0.06,0 0.12,-0.01 0.17,-0.03l2.49,-1c0.52,0.4 1.08,0.73 1.69,0.98l0.38,2.65C9.54,21.82 9.75,22 10,22h4c0.25,0 0.46,-0.18 0.49,-0.42l0.38,-2.65c0.61,-0.25 1.17,-0.59 1.69,-0.98l2.49,1c0.06,0.02 0.12,0.03 0.18,0.03c0.17,0 0.34,-0.09 0.43,-0.25l2,-3.46c0.12,-0.22 0.07,-0.49 -0.12,-0.64L19.43,12.98zM17.45,11.27c0.04,0.31 0.05,0.52 0.05,0.73c0,0.21 -0.02,0.43 -0.05,0.73l-0.14,1.13l0.89,0.7l1.08,0.84l-0.7,1.21l-1.27,-0.51l-1.04,-0.42l-0.9,0.68c-0.43,0.32 -0.84,0.56 -1.25,0.73l-1.06,0.43l-0.16,1.13L12.7,20h-1.4l-0.19,-1.35l-0.16,-1.13l-1.06,-0.43c-0.43,-0.18 -0.83,-0.41 -1.23,-0.71l-0.91,-0.7l-1.06,0.43l-1.27,0.51l-0.7,-1.21l1.08,-0.84l0.89,-0.7l-0.14,-1.13C6.52,12.43 6.5,12.2 6.5,12s0.02,-0.43 0.05,-0.73l0.14,-1.13l-0.89,-0.7L4.72,8.6l0.7,-1.21l1.27,0.51l1.04,0.42l0.9,-0.68c0.43,-0.32 0.84,-0.56 1.25,-0.73l1.06,-0.43l0.16,-1.13L11.3,4h1.4l0.19,1.35l0.16,1.13l1.06,0.43c0.43,0.18 0.83,0.41 1.23,0.71l0.91,0.7l1.06,-0.43l1.27,-0.51l0.7,1.21l-1.07,0.85l-0.89,0.7L17.45,11.27zM12,8c-2.21,0 -4,1.79 -4,4s1.79,4 4,4s4,-1.79 4,-4S14.21,8 12,8zM12,14c-1.1,0 -2,-0.9 -2,-2s0.9,-2 2,-2s2,0.9 2,2S13.1,14 12,14z",
        )
    }

    val ShoppingBag: ImageVector by lazy {
        outlined(
            "ShoppingBag",
            "M18,6h-2c0,-2.21 -1.79,-4 -4,-4S8,3.79 8,6H6C4.9,6 4,6.9 4,8v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V8C20,6.9 19.1,6 18,6zM12,4c1.1,0 2,0.9 2,2h-4C10,4.9 10.9,4 12,4zM18,20H6V8h2v2c0,0.55 0.45,1 1,1s1,-0.45 1,-1V8h4v2c0,0.55 0.45,1 1,1s1,-0.45 1,-1V8h2V20z",
        )
    }

    val Storage: ImageVector by lazy {
        outlined(
            "Storage",
            "M2,20h20v-4H2V20zM4,17h2v2H4V17zM2,4v4h20V4H2zM6,7H4V5h2V7zM2,14h20v-4H2V14zM4,11h2v2H4V11z",
        )
    }

    val Sync: ImageVector by lazy {
        outlined(
            "Sync",
            "M12,4V1L8,5l4,4V6c3.31,0 6,2.69 6,6c0,1.01 -0.25,1.97 -0.7,2.8l1.46,1.46C19.54,15.03 20,13.57 20,12C20,7.58 16.42,4 12,4zM12,18c-3.31,0 -6,-2.69 -6,-6c0,-1.01 0.25,-1.97 0.7,-2.8L5.24,7.74C4.46,8.97 4,10.43 4,12c0,4.42 3.58,8 8,8v3l4,-4l-4,-4V18z",
        )
    }

    val Warning: ImageVector by lazy {
        outlined(
            "Warning",
            "M12,5.99L19.53,19H4.47L12,5.99M12,2L1,21h22L12,2L12,2zM13,16h-2v2h2v-2zM13,10h-2v4h2v-4z",
        )
    }
}
