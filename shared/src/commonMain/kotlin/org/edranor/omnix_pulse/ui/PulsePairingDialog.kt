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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Sensors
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
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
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
) {
    var rawJsonInput by remember { mutableStateOf("") }
    var nameInput by remember(state.activeConfig) { mutableStateOf(state.activeConfig?.name ?: "Omnix Storefront") }
    var urlInput by remember(state.activeConfig) { mutableStateOf(state.activeConfig?.url ?: "") }
    var tokenInput by remember(state.activeConfig) { mutableStateOf(state.activeConfig?.token ?: "") }
    var parseError by remember(state.pairingError) { mutableStateOf(state.pairingError) }
    var isQrScannerOpen by remember { mutableStateOf(false) }
    var showPasteBox by remember { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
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
                            Icon(Icons.Outlined.Sensors, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Storefront Pairing", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = pulseHeadingColor())
                            Text("Connect Omnix Pulse to your shop", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    if (state.activeConfig != null) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, tint = pulseHeadingColor(), modifier = Modifier.size(16.dp))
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
                                Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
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
                                Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(14.dp))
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
                                if (state.testIsSuccess) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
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
                            Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(14.dp))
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
                        Icon(Icons.Outlined.CloudDone, contentDescription = null, modifier = Modifier.size(14.dp))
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
                                    onClick = { onDeleteStorefront(config.id) },
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // Section 4: Polling Interval Preference
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(10.dp))
                Text("Foreground Refresh Interval", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(10 to "10s", 15 to "15s", 30 to "30s", 60 to "1m").forEach { (sec, label) ->
                        val isSelected = state.pollingIntervalSeconds == sec
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (isSelected) PulseNavy else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { onSetPollingInterval(sec) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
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
