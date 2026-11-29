/*
 * Copyright (C) 2026 Robert Scott
 *
 * SPDX-License-Identifier: MPL-2.0
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package org.edranor.omnix_pulse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import org.edranor.omnix_pulse.data.StorefrontConnectionConfig
import org.edranor.omnix_pulse.platform.PlatformQrScannerDialog
import org.edranor.omnix_pulse.platform.isInAppQrScannerSupported
import org.edranor.omnix_pulse.platform.readPlainText
import org.edranor.omnix_pulse.theme.PulseBlue
import org.edranor.omnix_pulse.theme.PulseGreen
import org.edranor.omnix_pulse.theme.PulseNavy
import org.edranor.omnix_pulse.theme.PulseRed
import org.edranor.omnix_pulse.theme.pulseHeadingColor

@Composable
fun PulsePairingDialog(
    state: PulseUiState,
    onDismiss: () -> Unit,
    onSaveStorefront: (name: String, url: String, token: String) -> Unit,
    onImportPayload: (jsonText: String) -> String?,
    onSelectStorefront: (id: String) -> Unit,
    onDeleteStorefront: (id: String) -> Unit,
    onTestConnection: (url: String, token: String) -> Unit,
    onSetPollingInterval: (seconds: Int) -> Unit,
    onSetAutoPolling: (enabled: Boolean) -> Unit = {},
) {
    var rawJsonInput by remember { mutableStateOf("") }
    var nameInput by remember(state.activeConfig) { mutableStateOf(state.activeConfig?.name ?: "Omnix Storefront") }
    var urlInput by remember(state.activeConfig) { mutableStateOf(state.activeConfig?.url ?: "") }
    var tokenInput by remember(state.activeConfig) { mutableStateOf(state.activeConfig?.token ?: "") }
    var parseError by remember(state.pairingError) { mutableStateOf(state.pairingError) }
    var isQrScannerOpen by remember { mutableStateOf(false) }
    var showPasteBox by remember { mutableStateOf(false) }
    var pendingDeleteConfig by remember { mutableStateOf<StorefrontConnectionConfig?>(null) }
    val clipboard = LocalClipboard.current
    val uriHandler = LocalUriHandler.current
    val coroutineScope = rememberCoroutineScope()

    val canDismiss = state.activeConfig != null

    Dialog(
        onDismissRequest = { if (canDismiss) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = canDismiss,
            dismissOnClickOutside = canDismiss,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(PulseNavy),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(PulseIcons.Sensors, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Storefront Pairing", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = pulseHeadingColor())
                            Text("Connect Omnix Pulse to your shop", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    if (state.activeConfig != null) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(PulseIcons.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Section 1: Quick Pair with BackOffice
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(PulseIcons.QrCodeScanner, contentDescription = null, tint = pulseHeadingColor(), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Quick Pair with BackOffice", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = pulseHeadingColor())
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isInAppQrScannerSupported) {
                                "1. In BackOffice, open Settings -> Connectivity -> Pair Omnix Pulse App.\n2. Tap Scan QR Code below and point your camera at the screen:"
                            } else {
                                "1. In BackOffice, open Settings -> Connectivity -> Pair Omnix Pulse App.\n2. Scan the QR code with the iPhone Camera app and tap 'Open in Omnix Pulse', or paste the pairing link below:"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        if (isInAppQrScannerSupported) {
                            Button(
                                onClick = {
                                    parseError = null
                                    isQrScannerOpen = true
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PulseNavy),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(PulseIcons.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scan QR Code", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = {
                                    coroutineScope.launch {
                                        val clipText = clipboard.readPlainText()?.trim().orEmpty()
                                        if (clipText.isBlank()) {
                                            parseError = "Clipboard is empty. Copy the pairing link or QR text first."
                                        } else {
                                            parseError = onImportPayload(clipText)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(PulseIcons.ContentPaste, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Paste from Clipboard", fontSize = 11.sp)
                            }

                            OutlinedButton(
                                onClick = { showPasteBox = !showPasteBox },
                                shape = RoundedCornerShape(6.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(if (showPasteBox) "Hide text box" else "Paste text...", fontSize = 11.sp)
                            }
                        }

                        if (showPasteBox || !isInAppQrScannerSupported) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = rawJsonInput,
                                onValueChange = {
                                    rawJsonInput = it
                                    parseError = null
                                },
                                placeholder = { Text("""omnixpulse://pair?... or {"v":1,...}""", fontSize = 11.sp) },
                                modifier = Modifier.fillMaxWidth().height(64.dp),
                                shape = RoundedCornerShape(8.dp),
                                singleLine = true,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    if (rawJsonInput.isNotBlank()) {
                                        parseError = onImportPayload(rawJsonInput)
                                    }
                                },
                                enabled = rawJsonInput.isNotBlank(),
                                shape = RoundedCornerShape(6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PulseNavy),
                                modifier = Modifier.align(Alignment.End),
                            ) {
                                Text("Import & Connect", fontSize = 12.sp)
                            }
                        }

                        if (parseError != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(parseError ?: "", color = PulseRed, fontSize = 11.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(14.dp))

                // Section 2: Manual Credentials Configuration
                Text("Manual Configuration", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = pulseHeadingColor())
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Storefront Name", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Storefront Base URL (HTTPS)", fontSize = 12.sp) },
                    placeholder = { Text("https://shop.example.com", fontSize = 12.sp) },
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("Omnix Pulse API Key", fontSize = 12.sp) },
                    placeholder = { Text("omnix_pk_...", fontSize = 12.sp) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password,
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                )

                // Test Connection Feedback
                if (state.testFeedback != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (state.testIsSuccess) PulseGreen.copy(alpha = 0.1f) else PulseRed.copy(alpha = 0.1f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (state.testIsSuccess) PulseIcons.CheckCircle else PulseIcons.ErrorOutline,
                                contentDescription = null,
                                tint = if (state.testIsSuccess) PulseGreen else PulseRed,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = state.testFeedback,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (state.testIsSuccess) PulseGreen else PulseRed,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Actions: Test & Save
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { onTestConnection(urlInput, tokenInput) },
                        enabled = urlInput.isNotBlank() && tokenInput.isNotBlank() && !state.isTestingConnection,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        if (state.isTestingConnection) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Testing...", fontSize = 12.sp)
                        } else {
                            Icon(PulseIcons.CloudSync, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Test Ping", fontSize = 12.sp)
                        }
                    }

                    Button(
                        onClick = { onSaveStorefront(nameInput, urlInput, tokenInput) },
                        enabled = urlInput.isNotBlank() && tokenInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = PulseNavy),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Icon(PulseIcons.CloudDone, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save & Connect", fontSize = 12.sp)
                    }
                }

                // Section 3: Saved Storefronts List (Multi-Store Dealer Support)
                if (state.configs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Configured Storefronts (${state.configs.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = pulseHeadingColor())
                    if (state.storefrontActionError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.storefrontActionError,
                            color = PulseRed,
                            fontSize = 11.sp,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.configs.forEach { config ->
                            val isCurrent = state.activeConfig?.id == config.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isCurrent) PulseBlue.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                    .clickable { onSelectStorefront(config.id) }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(config.name, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        if (isCurrent) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(PulseBlue)
                                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                                            ) {
                                                Text("ACTIVE", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                    Text(config.url, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }

                                IconButton(
                                    onClick = { pendingDeleteConfig = config },
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    Icon(PulseIcons.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // Section 4: Polling Interval & Auto-Poll Preference
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Foreground Auto-Polling", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        Text(
                            text = if (state.isAutoPolling) {
                                "Automatically refresh metrics while app is open"
                            } else {
                                "Paused — use pull-to-refresh or Refresh button"
                            },
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.isAutoPolling,
                        onCheckedChange = { onSetAutoPolling(it) },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Refresh Interval", fontWeight = FontWeight.SemiBold, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10 to "10s", 15 to "15s", 30 to "30s", 60 to "1m").forEach { (sec, label) ->
                        val isSelected = state.pollingIntervalSeconds == sec
                        val alpha = if (state.isAutoPolling) 1f else 0.45f
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isSelected) {
                                        PulseNavy.copy(alpha = alpha)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha)
                                    },
                                )
                                .clickable(enabled = state.isAutoPolling) { onSetPollingInterval(sec) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                            )
                        }
                    }
                }

                // Section 5: Copyright & Open Source Notice
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Copyright © 2026 Robert Scott · MPL-2.0",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Source code on GitHub",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = PulseBlue,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable {
                            runCatching {
                                uriHandler.openUri("https://github.com/edranor/omnix-pulse")
                            }
                        },
                    )
                }
            }
        }
    }

    pendingDeleteConfig?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteConfig = null },
            title = { Text("Remove Storefront?") },
            text = {
                Column {
                    Text("This will remove the saved storefront and its Pulse API key from this device.")
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(target.name, fontWeight = FontWeight.SemiBold)
                    Text(
                        target.url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteConfig = null
                        onDeleteStorefront(target.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PulseRed),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteConfig = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (isQrScannerOpen) {
        PlatformQrScannerDialog(
            onQrCodeScanned = { scanned ->
                isQrScannerOpen = false
                parseError = onImportPayload(scanned)
            },
            onDismiss = { isQrScannerOpen = false },
        )
    }
}
