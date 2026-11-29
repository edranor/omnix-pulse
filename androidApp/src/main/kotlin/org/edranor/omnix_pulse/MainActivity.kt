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

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import org.edranor.omnix_pulse.data.AndroidStorageContext
import org.edranor.omnix_pulse.platform.DeepLinkBridge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AndroidStorageContext.init(this)
        if (savedInstanceState == null) {
            intent?.dataString?.let { DeepLinkBridge.emit(it) }
        }

        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.dataString?.let { DeepLinkBridge.emit(it) }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}