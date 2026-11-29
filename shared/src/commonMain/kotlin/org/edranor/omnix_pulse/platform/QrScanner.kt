/*
 * Copyright (C) 2026 Robert Scott
 *
 * SPDX-License-Identifier: MPL-2.0
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package org.edranor.omnix_pulse.platform

import androidx.compose.runtime.Composable

expect val isInAppQrScannerSupported: Boolean

@Composable
expect fun PlatformQrScannerDialog(
    onQrCodeScanned: (String) -> Unit,
    onDismiss: () -> Unit,
)
