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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import org.edranor.omnix_pulse.theme.PulseTheme
import org.edranor.omnix_pulse.ui.PulseDashboardScreen
import org.edranor.omnix_pulse.ui.PulsePairingDialog
import org.edranor.omnix_pulse.ui.PulseViewModel

@Composable
fun App(
    viewModel: PulseViewModel = viewModel { PulseViewModel() },
) {
    val state by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setAppForeground(true)
                Lifecycle.Event.ON_STOP -> viewModel.setAppForeground(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    PulseTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeContentPadding(),
        ) {
            PulseDashboardScreen(
                state = state,
                onRefresh = { viewModel.refresh(forceRefresh = true) },
                onOpenPairing = { viewModel.openPairingDialog() },
                onDismissAlert = { viewModel.dismissAlert(it) },
            )

            if (state.isPairingDialogOpen) {
                PulsePairingDialog(
                    state = state,
                    onDismiss = { viewModel.closePairingDialog() },
                    onSaveStorefront = { name, url, token -> viewModel.saveStorefront(name, url, token) },
                    onImportPayload = { viewModel.validateAndImportQrPayload(it) },
                    onSelectStorefront = { viewModel.selectStorefront(it) },
                    onDeleteStorefront = { viewModel.deleteStorefront(it) },
                    onTestConnection = { url, token -> viewModel.testConnection(url, token) },
                    onSetPollingInterval = { viewModel.setPollingInterval(it) },
                )
            }

            state.pendingDeepLinkPairing?.let { pending ->
                AlertDialog(
                    onDismissRequest = { viewModel.dismissPendingDeepLinkPairing() },
                    title = { Text("Confirm Storefront Pairing") },
                    text = {
                        Column {
                            Text("Do you want to pair Omnix Pulse with this storefront?")
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(pending.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                pending.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    confirmButton = {
                        Button(onClick = { viewModel.confirmPendingDeepLinkPairing() }) {
                            Text("Pair Storefront")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { viewModel.dismissPendingDeepLinkPairing() }) {
                            Text("Cancel")
                        }
                    },
                )
            }
        }
    }
}
