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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.edranor.omnix_pulse.data.BackofficeSyncMetricsDto
import org.edranor.omnix_pulse.data.HealthResponse
import org.edranor.omnix_pulse.data.StorefrontConnectionConfig
import org.edranor.omnix_pulse.data.formatRelativeAge
import org.edranor.omnix_pulse.theme.PulseAmber
import org.edranor.omnix_pulse.theme.PulseBlue
import org.edranor.omnix_pulse.theme.PulseGreen
import org.edranor.omnix_pulse.theme.PulseNavy
import org.edranor.omnix_pulse.theme.PulseRed
import org.edranor.omnix_pulse.theme.pulseHeadingColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulseDashboardScreen(
    state: PulseUiState,
    onRefresh: () -> Unit,
    onOpenPairing: () -> Unit,
    onDismissAlert: (String) -> Unit,
    onDismissAllAlerts: () -> Unit = {},
    onResumeAutoPolling: () -> Unit = {},
) {
    val scrollState = rememberScrollState()
    var isBackofficeSyncExpanded by remember { mutableStateOf(false) }
    var isZeroSearchesExpanded by remember { mutableStateOf(false) }
    var isIntegrityExpanded by remember { mutableStateOf(false) }
    var showAllAlerts by remember { mutableStateOf(false) }

    val health = state.health
    val metrics = health?.metrics
    val backofficeSync = metrics?.backofficeSync
    val actionQueue = metrics?.actionQueue
    val shopFloor = metrics?.shopFloor
    val catalog = metrics?.catalog
    val integrity = metrics?.integrity

    val overallStatus = resolveOverallStatus(
        activeConfig = state.activeConfig,
        errorMessage = state.errorMessage,
        health = health,
    )

    val statusColor = when (overallStatus) {
        "ONLINE" -> PulseGreen
        "DEGRADED" -> PulseAmber
        "OFFLINE" -> PulseRed
        else -> Color.Gray
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Top App Bar
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
            colors = CardDefaults.cardColors(containerColor = PulseNavy),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(PulseIcons.Sensors, contentDescription = null, tint = Color(0xFF64B5F6), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "OMNIX PULSE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF90CAF9),
                                letterSpacing = 1.2.sp,
                            )
                        }
                        Text(
                            text = state.activeConfig?.name ?: "No Storefront Paired",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onRefresh,
                            enabled = !state.isRefreshing && state.activeConfig != null,
                            modifier = Modifier.size(36.dp),
                        ) {
                            if (state.isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(PulseIcons.Refresh, contentDescription = "Refresh", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }

                        IconButton(
                            onClick = onOpenPairing,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(PulseIcons.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Status & Telemetry Pill Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(statusColor.copy(alpha = 0.25f))
                                .border(1.dp, statusColor, RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(statusColor),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = overallStatus,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }

                        if (state.lastPingMs != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${state.lastPingMs}ms",
                                fontSize = 11.sp,
                                color = Color(0xFFB0BEC5),
                            )
                        }

                        if (backofficeSync != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            val syncVisuals = resolveSyncVisuals(backofficeSync)
                            Box(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(syncVisuals.color.copy(alpha = 0.22f))
                                    .border(1.dp, syncVisuals.color, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = syncVisuals.pillText,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!state.isAutoPolling) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(PulseAmber.copy(alpha = 0.25f))
                                    .border(1.dp, PulseAmber, RoundedCornerShape(10.dp))
                                    .clickable { onResumeAutoPolling() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "PAUSED",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = "Updated: ${state.lastUpdatedText ?: "Never"}",
                            fontSize = 11.sp,
                            color = Color(0xFF90A4AE),
                        )
                    }
                }
            }
        }

        // Main Scrollable Content with Pull-to-Refresh
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = {
                if (state.activeConfig != null) {
                    onRefresh()
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp)
                    .verticalScroll(scrollState),
            ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Error Banner (if offline or error)
            if (state.errorMessage != null) {
                val isAuthError = state.errorMessage.contains("Unauthorized", ignoreCase = true) ||
                    state.errorMessage.contains("Storefront API Key", ignoreCase = true)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(PulseRed.copy(alpha = 0.12f))
                        .border(1.dp, PulseRed.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(PulseIcons.Warning, contentDescription = null, tint = PulseRed, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAuthError) "Authentication Required" else "Connection Error",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = PulseRed,
                            )
                            Text(state.errorMessage, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                        if (isAuthError) {
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = onOpenPairing,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, PulseRed.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PulseRed),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Text("Re-Pair", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Notification / Event Alerts Banner
            if (state.alerts.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ALERTS (${state.alerts.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.alerts.size > 2) {
                            Text(
                                text = if (showAllAlerts) "Show less" else "+${state.alerts.size - 2} more",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PulseBlue,
                                modifier = Modifier.clickable { showAllAlerts = !showAllAlerts },
                            )
                        }
                        if (state.alerts.size > 1) {
                            Text(
                                text = "Dismiss all",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable {
                                    showAllAlerts = false
                                    onDismissAllAlerts()
                                },
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))

                val visibleAlerts = if (showAllAlerts) state.alerts else state.alerts.take(2)
                visibleAlerts.forEach { alert ->
                    val alertColor = when (alert.priority) {
                        org.edranor.omnix_pulse.domain.AlertPriority.CRITICAL -> PulseRed
                        org.edranor.omnix_pulse.domain.AlertPriority.HIGH -> PulseAmber
                        org.edranor.omnix_pulse.domain.AlertPriority.MEDIUM -> PulseBlue
                        org.edranor.omnix_pulse.domain.AlertPriority.LOW -> PulseGreen
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(alertColor.copy(alpha = 0.1f))
                            .border(1.dp, alertColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(alert.title, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = alertColor)
                                Text(alert.message, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                            IconButton(onClick = { onDismissAlert(alert.id) }, modifier = Modifier.size(20.dp)) {
                                Icon(PulseIcons.Close, contentDescription = "Dismiss", tint = alertColor, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            // MASTER BACKOFFICE SYNC (Single Source of Truth Parity)
            if (health != null && backofficeSync != null) {
                Text(
                    text = "MASTER BACKOFFICE SYNC",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                BackofficeSyncCard(
                    sync = backofficeSync,
                    expanded = isBackofficeSyncExpanded,
                    onToggleExpand = { isBackofficeSyncExpanded = !isBackofficeSyncExpanded },
                )
                Spacer(modifier = Modifier.height(14.dp))
            }

            // TIER 1: ACTION QUEUE (Dealer Hero Cards)
            Text(
                text = "ACTION QUEUE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val readyDispatch = actionQueue?.ordersReadyToDispatch ?: 0
                ActionHeroCard(
                    title = "Awaiting Dispatch",
                    count = readyDispatch,
                    subtitle = if (readyDispatch == 1) "1 order to ship" else "$readyDispatch orders to ship",
                    icon = PulseIcons.LocalShipping,
                    color = if (readyDispatch > 0) PulseGreen else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f),
                )

                val unreadInquiries = actionQueue?.unreadInquiries ?: 0
                ActionHeroCard(
                    title = "Unread Enquiries",
                    count = unreadInquiries,
                    subtitle = if (unreadInquiries == 1) "1 buyer awaiting reply" else "$unreadInquiries buyers awaiting",
                    icon = PulseIcons.MarkEmailUnread,
                    color = if (unreadInquiries > 0) PulseBlue else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val invoiceReqs = actionQueue?.pendingInvoiceRequests ?: 0
                ActionHeroCard(
                    title = "Invoice Requests",
                    count = invoiceReqs,
                    subtitle = if (invoiceReqs > 0) "Needs total/shipping" else "None pending",
                    icon = PulseIcons.ReceiptLong,
                    color = if (invoiceReqs > 0) PulseAmber else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f),
                )

                val awaitingPayment = actionQueue?.ordersAwaitingPayment ?: 0
                ActionHeroCard(
                    title = "Pending Payment",
                    count = awaitingPayment,
                    subtitle = if (awaitingPayment > 0) "Active holds" else "No unpaid orders",
                    icon = PulseIcons.Sell,
                    color = if (awaitingPayment > 0) pulseHeadingColor() else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f),
                )
            }

            // Email delivery warning banner if failures > 0 or lastError is reported
            val emailFailures = integrity?.email?.failedCount ?: 0
            val lastEmailError = integrity?.email?.lastError?.message?.trim().orEmpty()
            if (emailFailures > 0 || lastEmailError.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(PulseRed.copy(alpha = 0.1f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            PulseIcons.Email,
                            contentDescription = null,
                            tint = PulseRed,
                            modifier = Modifier.padding(top = 2.dp).size(14.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (emailFailures > 0) {
                                    "$emailFailures outbound email(s) bounced or failed in the last 24h"
                                } else {
                                    "Email relay reported a delivery error"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PulseRed,
                            )
                            if (lastEmailError.isNotEmpty()) {
                                Text(
                                    text = lastEmailError,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // TIER 2: LIVE SHOP & CATALOG PULSE
            Text(
                text = "LIVE SHOP",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val activeCheckout = shopFloor?.activeCheckoutLocks ?: 0
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (activeCheckout > 0) PulseAmber else Color.LightGray),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = checkoutLocksLabel(activeCheckout),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (activeCheckout > 0) PulseAmber else MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        if (activeCheckout > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(PulseAmber)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(PulseIcons.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("LOCKED", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }

                    val abandonedCheckouts = shopFloor?.abandonedCheckoutLocks ?: 0
                    if (abandonedCheckouts > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (abandonedCheckouts == 1) {
                                "1 abandoned checkout lock"
                            } else {
                                "$abandonedCheckouts abandoned checkout locks"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Active (30m)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${shopFloor?.activeCollectorSessions ?: 0}",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = pulseHeadingColor(),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Verified Users", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${shopFloor?.verifiedCollectors ?: 0}",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = pulseHeadingColor(),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sold (30d)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val ordersSold = shopFloor?.soldOrdersLast30Days ?: shopFloor?.soldLast30Days ?: 0
                            val itemsSold = shopFloor?.soldItemsLast30Days ?: 0
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("Orders", fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = PulseGreen)
                                    Text("Items", fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = PulseGreen)
                                }
                                Spacer(modifier = Modifier.width(2.dp))
                                Column {
                                    Text(":", fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = PulseGreen)
                                    Text(":", fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = PulseGreen)
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("$ordersSold", fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = PulseGreen)
                                    Text("$itemsSold", fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = PulseGreen)
                                }
                            }
                            val revenue = shopFloor?.soldRevenueLast30Days ?: 0.0
                            val currencySym = currencySymbol(catalog?.currency)
                            Text(
                                text = "Rev: ${formatAmount(revenue, currencySym)}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // CATALOG PULSE
            Text(
                text = "CATALOG PULSE",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Available Stock", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${catalog?.activeCount ?: 0} items",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = pulseHeadingColor(),
                            )
                            val currencySym = currencySymbol(catalog?.currency)
                            Text(
                                text = "${formatAmount(catalog?.activeCatalogValue ?: 0.0, currencySym)} value",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text("Total Listed", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${catalog?.totalListedCount ?: 0}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = pulseHeadingColor(),
                            )
                            Text(
                                text = "${catalog?.soldCount ?: 0} sold, ${catalog?.reservedCount ?: 0} on hold",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    val missingImagesCount = maxOf(
                        catalog?.listingsMissingImages ?: 0,
                        integrity?.listingsMissingImages ?: 0,
                    )
                    if (missingImagesCount > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                PulseIcons.Warning,
                                contentDescription = null,
                                tint = PulseAmber,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (missingImagesCount == 1) {
                                    "1 listing missing photos"
                                } else {
                                    "$missingImagesCount listings missing photos"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = PulseAmber,
                            )
                        }
                    }

                    // Zero Result Searches (Dealer Market Intelligence)
                    val zeroSearches = metrics?.topZeroSearches ?: emptyList()
                    if (zeroSearches.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isZeroSearchesExpanded = !isZeroSearchesExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(PulseIcons.SearchOff, contentDescription = null, tint = PulseAmber, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Zero-Result Buyer Searches (${zeroSearches.size})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = pulseHeadingColor(),
                                )
                            }
                            Icon(
                                if (isZeroSearchesExpanded) PulseIcons.ExpandLess else PulseIcons.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.outline,
                            )
                        }

                        AnimatedVisibility(isZeroSearchesExpanded) {
                            Column(modifier = Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Items collectors searched for that returned 0 results (ideal for buying at fairs):",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                zeroSearches.take(6).forEach { item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = item.query,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp,
                                            color = pulseHeadingColor(),
                                        )
                                        Text(
                                            text = "${item.count} searches",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // TIER 3: SYSTEM INTEGRITY (Collapsible Footer)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isIntegrityExpanded = !isIntegrityExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (overallStatus == "ONLINE") PulseIcons.CheckCircle else PulseIcons.Warning,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "System & Hardware Integrity",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = pulseHeadingColor(),
                            )
                        }
                        Icon(
                            if (isIntegrityExpanded) PulseIcons.ExpandLess else PulseIcons.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.outline,
                        )
                    }

                    AnimatedVisibility(isIntegrityExpanded) {
                        Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val storage = integrity?.storage
                            IntegrityRow(
                                label = "Photo Storage",
                                value = "${storage?.imageCount ?: 0} images (${formatMb(storage?.totalStorageMb ?: 0.0)} MB)",
                                icon = PulseIcons.Storage,
                            )
                            val storageBreakdown = formatStorageBreakdown(
                                databaseBytes = storage?.databaseBytes ?: 0L,
                                vaultBytes = storage?.vaultBytes ?: 0L,
                            )
                            if (storageBreakdown != null) {
                                IntegrityRow(
                                    label = "DB / Vault Storage",
                                    value = storageBreakdown,
                                    icon = PulseIcons.Storage,
                                )
                            }
                            val missingImages = maxOf(
                                catalog?.listingsMissingImages ?: 0,
                                integrity?.listingsMissingImages ?: 0,
                            )
                            if (missingImages > 0) {
                                IntegrityRow(
                                    label = "Missing Photos",
                                    value = if (missingImages == 1) "1 listing" else "$missingImages listings",
                                    icon = PulseIcons.Warning,
                                    isWarning = true,
                                )
                            }
                            val (emailText, emailIsWarning) = resolveEmailRelayDisplay(
                                emailStatus = integrity?.email?.status,
                                failedCount = integrity?.email?.failedCount ?: 0,
                            )
                            IntegrityRow(
                                label = "Email Relay",
                                value = emailText,
                                icon = PulseIcons.Email,
                                isWarning = emailIsWarning,
                            )
                            val integrityEmailError = integrity?.email?.lastError?.message?.trim().orEmpty()
                            if (integrityEmailError.isNotEmpty()) {
                                IntegrityRow(
                                    label = "Last Email Error",
                                    value = integrityEmailError,
                                    icon = PulseIcons.ErrorOutline,
                                    isWarning = true,
                                )
                            }
                            IntegrityRow(
                                label = "Payment Gateways",
                                value = buildString {
                                    val list = mutableListOf<String>()
                                    if (integrity?.payments?.stripeEnabled == true) list.add("Stripe")
                                    if (integrity?.payments?.paypalEnabled == true) list.add("PayPal")
                                    if (integrity?.payments?.invoiceEnabled == true) list.add("Invoice/Cheque")
                                    append(if (list.isEmpty()) "None active" else list.joinToString(", "))
                                },
                                icon = PulseIcons.Payment,
                            )
                            IntegrityRow(
                                label = "Storefront Version",
                                value = "v${health?.version ?: "1.0.0"}",
                                icon = PulseIcons.Inventory2,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
        }
    }
}

@Composable
private fun ActionHeroCard(
    title: String,
    count: Int,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (count > 0) color.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(color.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                }

                Text(
                    text = "$count",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (count > 0) color else MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun IntegrityRow(
    label: String,
    value: String,
    icon: ImageVector,
    isWarning: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isWarning) PulseRed else pulseHeadingColor(),
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(start = 12.dp),
        )
    }
}

private data class BackofficeSyncVisuals(
    val color: Color,
    val icon: ImageVector,
    val pillText: String,
    val title: String,
    val subtitle: String?,
)

private fun resolveSyncVisuals(sync: BackofficeSyncMetricsDto): BackofficeSyncVisuals {
    val ageText = formatRelativeAge(sync.ageSeconds)
    return when (sync.status.lowercase()) {
        "in_sync" -> BackofficeSyncVisuals(
            color = PulseGreen,
            icon = PulseIcons.CheckCircle,
            pillText = "BO SYNC · $ageText",
            title = "BackOffice Master In Sync",
            subtitle = null,
        )
        "pending_sync" -> {
            val parts = mutableListOf<String>()
            if (sync.unpulledOrdersCount > 0) {
                parts.add("${sync.unpulledOrdersCount} order(s) awaiting pull")
            }
            if (sync.unpulledCustomersCount > 0) {
                parts.add("${sync.unpulledCustomersCount} collector update(s)")
            }
            if (sync.unacknowledgedEvents > 0) {
                parts.add("${sync.unacknowledgedEvents} unacked event(s)")
            }
            if (sync.queuedListingsCount > 0) {
                parts.add("${sync.queuedListingsCount} queued item(s)")
            }
            if (sync.cmsDirty) {
                parts.add("CMS update pending push")
            }
            BackofficeSyncVisuals(
                color = PulseAmber,
                icon = PulseIcons.Sync,
                pillText = "BO PENDING · $ageText",
                title = "Sync Pending",
                subtitle = if (parts.isNotEmpty()) parts.joinToString(", ") else "Storefront updates waiting for next poll",
            )
        }
        "offline" -> {
            val unmirrored = sync.unpulledOrdersCount + sync.unpulledCustomersCount + sync.unacknowledgedEvents
            val lagNote = if (unmirrored > 0) " · $unmirrored unmirrored item(s) on VPS only" else ""
            BackofficeSyncVisuals(
                color = PulseRed,
                icon = PulseIcons.CloudOff,
                pillText = "BO OFFLINE · $ageText",
                title = "BackOffice Offline",
                subtitle = "No heartbeat within ${sync.pollIntervalSeconds}s poll window$lagNote",
            )
        }
        "drift_detected" -> BackofficeSyncVisuals(
            color = PulseRed,
            icon = PulseIcons.Warning,
            pillText = "BO DRIFT",
            title = "Parity Drift Detected",
            subtitle = sync.driftSummary ?: "Storefront and BackOffice catalog/order counts differ.",
        )
        "sync_error" -> BackofficeSyncVisuals(
            color = PulseRed,
            icon = PulseIcons.Warning,
            pillText = "BO ERROR",
            title = "BackOffice Sync Error",
            subtitle = sync.lastError ?: sync.lastSummary ?: "BackOffice reported a sync cycle error.",
        )
        else -> BackofficeSyncVisuals(
            color = PulseAmber,
            icon = PulseIcons.Warning,
            pillText = "BO UNSYNCED",
            title = "Awaiting First Sync",
            subtitle = "Start Omnix BackOffice to pull Storefront data and establish master parity.",
        )
    }
}

@Composable
private fun BackofficeSyncCard(
    sync: BackofficeSyncMetricsDto,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
) {
    val visuals = resolveSyncVisuals(sync)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (visuals.color != PulseGreen) BorderStroke(1.dp, visuals.color.copy(alpha = 0.35f)) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(visuals.color.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            visuals.icon,
                            contentDescription = null,
                            tint = visuals.color,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = visuals.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (visuals.color == PulseRed) PulseRed else pulseHeadingColor(),
                        )
                        if (!visuals.subtitle.isNullOrBlank()) {
                            Text(
                                text = visuals.subtitle,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatRelativeAge(sync.ageSeconds),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = visuals.color,
                    )
                    Icon(
                        if (expanded) PulseIcons.ExpandLess else PulseIcons.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.outline,
                    )
                }
            }

            val hasLocalBackup = sync.lastBackupAgeSeconds != null || !sync.localBackupStatus.isNullOrBlank()
            val hasOffPcBackup =
                sync.lastOffPcBackupAgeSeconds != null ||
                    !sync.offPcBackupStatus.isNullOrBlank() ||
                    sync.backupEncrypted != null

            if (hasLocalBackup) {
                Spacer(modifier = Modifier.height(8.dp))
                val localStatusNorm = sync.localBackupStatus?.uppercase()
                val backupStale = (sync.lastBackupAgeSeconds != null && sync.lastBackupAgeSeconds > 172_800L) ||
                    localStatusNorm == "WARNING" ||
                    localStatusNorm == "CRITICAL" ||
                    localStatusNorm == "NEVER"
                val backupColor = when {
                    localStatusNorm == "CRITICAL" || localStatusNorm == "NEVER" -> PulseRed
                    backupStale -> PulseAmber
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                val localAgePart = sync.lastBackupAgeSeconds?.let { formatRelativeAge(it) } ?: "Unknown"
                val localStatusPart = sync.localBackupStatus?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        PulseIcons.Storage,
                        contentDescription = null,
                        tint = backupColor,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Local snapshot: $localAgePart$localStatusPart",
                        fontSize = 11.sp,
                        fontWeight = if (backupStale) FontWeight.SemiBold else FontWeight.Normal,
                        color = backupColor,
                    )
                }
            }

            if (hasOffPcBackup) {
                Spacer(modifier = Modifier.height(4.dp))
                val offPcStatusNorm = sync.offPcBackupStatus?.uppercase()
                val offPcColor = when (offPcStatusNorm) {
                    "CRITICAL", "NEVER" -> PulseRed
                    "WARNING" -> PulseAmber
                    else -> if (sync.backupEncrypted == false) PulseAmber else MaterialTheme.colorScheme.onSurfaceVariant
                }
                val offPcWarn = offPcStatusNorm in setOf("WARNING", "CRITICAL", "NEVER") || sync.backupEncrypted == false
                val offPcStatusPart = sync.offPcBackupStatus?.takeIf { it.isNotBlank() }
                    ?: if (sync.lastOffPcBackupAgeSeconds != null) "OK" else "Unknown"
                val offPcAgePart = sync.lastOffPcBackupAgeSeconds?.let { " · ${formatRelativeAge(it)}" } ?: ""
                val encryptedPart = when (sync.backupEncrypted) {
                    true -> " · Encrypted"
                    false -> " · Unencrypted"
                    null -> ""
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (offPcWarn) PulseIcons.Warning else PulseIcons.Lock,
                        contentDescription = null,
                        tint = offPcColor,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Off-PC / Vault: $offPcStatusPart$offPcAgePart$encryptedPart",
                        fontSize = 11.sp,
                        fontWeight = if (offPcWarn) FontWeight.SemiBold else FontWeight.Normal,
                        color = offPcColor,
                    )
                }
            }

            AnimatedVisibility(expanded) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    val bo = sync.backofficeCounts
                    val sf = sync.storefrontCounts
                    IntegrityRow(
                        label = "Active Listings",
                        value = "SF ${sf.activeListings} / BO ${bo?.activeListings?.toString() ?: "—"}",
                        icon = PulseIcons.Inventory2,
                        isWarning = bo != null && sf.activeListings != bo.activeListings,
                    )
                    IntegrityRow(
                        label = "Reserved / Sold",
                        value = "SF ${sf.reservedListings}/${sf.soldListings} · BO ${bo?.reservedListings?.toString() ?: "—"}/${bo?.soldListings?.toString() ?: "—"}",
                        icon = PulseIcons.Sell,
                        isWarning = bo != null && (sf.reservedListings != bo.reservedListings || sf.soldListings != bo.soldListings),
                    )
                    IntegrityRow(
                        label = "Orders / Collectors",
                        value = "SF ${sf.ordersCount}/${sf.customersCount} · BO ${bo?.ordersCount?.toString() ?: "—"}/${bo?.customersCount?.toString() ?: "—"}",
                        icon = PulseIcons.ShoppingBag,
                        isWarning = bo != null && (sf.ordersCount != bo.ordersCount || sf.customersCount != bo.customersCount),
                    )
                    IntegrityRow(
                        label = "Edge Queue · Orders",
                        value = "${sync.unpulledOrdersCount}",
                        icon = PulseIcons.ReceiptLong,
                        isWarning = sync.unpulledOrdersCount > 0,
                    )
                    if (sync.unpulledCustomersCount > 0) {
                        IntegrityRow(
                            label = "Edge Queue · Collectors",
                            value = "${sync.unpulledCustomersCount}",
                            icon = PulseIcons.ShoppingBag,
                            isWarning = true,
                        )
                    }
                    IntegrityRow(
                        label = "Edge Queue · Events",
                        value = "${sync.unacknowledgedEvents}",
                        icon = PulseIcons.Sync,
                        isWarning = sync.unacknowledgedEvents > 0,
                    )
                    IntegrityRow(
                        label = "Edge Queue · Listings",
                        value = "${sync.queuedListingsCount}",
                        icon = PulseIcons.Inventory2,
                        isWarning = sync.queuedListingsCount > 0,
                    )
                    if (sync.cmsDirty) {
                        IntegrityRow(
                            label = "Edge Queue · CMS",
                            value = "Push pending",
                            icon = PulseIcons.Sync,
                            isWarning = true,
                        )
                    }
                    IntegrityRow(
                        label = "Poll Interval / Mode",
                        value = "${sync.pollIntervalSeconds}s · ${if (sync.daemonEnabled) "Auto-daemon" else "Manual"}",
                        icon = PulseIcons.Sensors,
                    )
                }
            }
        }
    }
}

internal fun resolveOverallStatus(
    activeConfig: StorefrontConnectionConfig?,
    errorMessage: String?,
    health: HealthResponse?,
): String = when {
    activeConfig == null -> "UNPAIRED"
    errorMessage != null -> "OFFLINE"
    health?.healthStatus?.equals("degraded", ignoreCase = true) == true -> "DEGRADED"
    health != null -> "ONLINE"
    else -> "CONNECTING"
}

internal fun resolveEmailRelayDisplay(
    emailStatus: String?,
    failedCount: Int,
): Pair<String, Boolean> = when (emailStatus?.lowercase()) {
    null, "" -> "Pending" to false
    "ok" -> "Operational" to false
    "unconfigured" -> "Unconfigured" to false
    else -> {
        val errorWord = if (failedCount == 1) "error" else "errors"
        "Degraded ($failedCount $errorWord)" to true
    }
}

internal fun currencySymbol(currency: String?): String = when (currency?.uppercase()) {
    "GBP" -> "£"
    "EUR" -> "€"
    else -> "$"
}

internal fun checkoutLocksLabel(activeCheckout: Int): String = when {
    activeCheckout <= 0 -> "No Active Checkout Locks"
    activeCheckout == 1 -> "1 Buyer in Checkout"
    else -> "$activeCheckout Buyers in Checkout"
}

internal fun formatAmount(amount: Double, symbol: String): String {
    if (!amount.isFinite()) return "${symbol}0.00"
    val rounded = kotlin.math.round(amount * 100.0).toLong()
    val sign = if (rounded < 0L) "-" else ""
    val absVal = kotlin.math.abs(rounded)
    val whole = absVal / 100L
    val frac = absVal % 100L
    val fracStr = if (frac < 10L) "0$frac" else "$frac"
    return "$sign$symbol$whole.$fracStr"
}

internal fun formatMb(mb: Double): String {
    if (!mb.isFinite()) return "0.0"
    val rounded = kotlin.math.round(mb * 10.0).toLong()
    val sign = if (rounded < 0L) "-" else ""
    val absVal = kotlin.math.abs(rounded)
    val whole = absVal / 10L
    val frac = absVal % 10L
    return "$sign$whole.$frac"
}

internal fun formatStorageBreakdown(databaseBytes: Long, vaultBytes: Long): String? {
    val parts = mutableListOf<String>()
    if (databaseBytes > 0L) {
        parts.add("DB ${formatMb(databaseBytes / (1024.0 * 1024.0))} MB")
    }
    if (vaultBytes > 0L) {
        parts.add("Vault ${formatMb(vaultBytes / (1024.0 * 1024.0))} MB")
    }
    return if (parts.isEmpty()) null else parts.joinToString(" · ")
}
