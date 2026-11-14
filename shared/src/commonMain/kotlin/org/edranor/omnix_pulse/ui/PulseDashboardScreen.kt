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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.Payment
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.edranor.omnix_pulse.theme.PulseAmber
import org.edranor.omnix_pulse.theme.PulseBlue
import org.edranor.omnix_pulse.theme.PulseGreen
import org.edranor.omnix_pulse.theme.PulseNavy
import org.edranor.omnix_pulse.theme.PulseRed

@Composable
fun PulseDashboardScreen(
    state: PulseUiState,
    onRefresh: () -> Unit,
    onOpenPairing: () -> Unit,
    onDismissAlert: (String) -> Unit,
) {
    val scrollState = rememberScrollState()
    var isZeroSearchesExpanded by remember { mutableStateOf(false) }
    var isIntegrityExpanded by remember { mutableStateOf(false) }

    val health = state.health
    val metrics = health?.metrics
    val actionQueue = metrics?.actionQueue
    val shopFloor = metrics?.shopFloor
    val catalog = metrics?.catalog
    val integrity = metrics?.integrity

    val overallStatus = when {
        state.errorMessage != null -> "OFFLINE"
        health?.healthStatus?.equals("degraded", ignoreCase = true) == true -> "DEGRADED"
        health != null -> "ONLINE"
        else -> "CONNECTING"
    }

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
                            Icon(Icons.Outlined.Sensors, contentDescription = null, tint = Color(0xFF64B5F6), modifier = Modifier.size(16.dp))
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
                        OutlinedButton(
                            onClick = onOpenPairing,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFF90CAF9).copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(30.dp),
                        ) {
                            Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pair", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Spacer(modifier = Modifier.width(4.dp))

                        IconButton(
                            onClick = onRefresh,
                            enabled = !state.isRefreshing && state.activeConfig != null,
                            modifier = Modifier.size(36.dp),
                        ) {
                            if (state.isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }

                        IconButton(
                            onClick = onOpenPairing,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = Color.White, modifier = Modifier.size(20.dp))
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${state.lastPingMs}ms",
                                fontSize = 11.sp,
                                color = Color(0xFFB0BEC5),
                            )
                        }
                    }

                    Text(
                        text = "Updated: ${state.lastUpdatedText ?: "Never"}",
                        fontSize = 11.sp,
                        color = Color(0xFF90A4AE),
                    )
                }
            }
        }

        // Main Scrollable Content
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
                        Icon(Icons.Outlined.Warning, contentDescription = null, tint = PulseRed, modifier = Modifier.size(18.dp))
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
                state.alerts.take(2).forEach { alert ->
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
                                Icon(Icons.Outlined.Close, contentDescription = "Dismiss", tint = alertColor, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Spacer(modifier = Modifier.height(4.dp))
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
                    icon = Icons.Outlined.LocalShipping,
                    color = if (readyDispatch > 0) PulseGreen else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f),
                )

                val unreadInquiries = actionQueue?.unreadInquiries ?: 0
                ActionHeroCard(
                    title = "Unread Enquiries",
                    count = unreadInquiries,
                    subtitle = if (unreadInquiries == 1) "1 buyer awaiting reply" else "$unreadInquiries buyers awaiting",
                    icon = Icons.Outlined.MarkEmailUnread,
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
                    icon = Icons.Outlined.ReceiptLong,
                    color = if (invoiceReqs > 0) PulseAmber else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f),
                )

                val awaitingPayment = actionQueue?.ordersAwaitingPayment ?: 0
                ActionHeroCard(
                    title = "Pending Payment",
                    count = awaitingPayment,
                    subtitle = if (awaitingPayment > 0) "Active holds" else "No unpaid orders",
                    icon = Icons.Outlined.Sell,
                    color = if (awaitingPayment > 0) PulseNavy else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.weight(1f),
                )
            }

            // Email delivery warning banner if failures > 0
            val emailFailures = integrity?.email?.failedCount ?: 0
            if (emailFailures > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(PulseRed.copy(alpha = 0.1f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Email, contentDescription = null, tint = PulseRed, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$emailFailures outbound email(s) bounced or failed in the last 24h",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PulseRed,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // TIER 2: LIVE SHOP FLOOR & CATALOG PULSE
            Text(
                text = "LIVE SHOP FLOOR",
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
                                text = if (activeCheckout > 0) "$activeCheckout Buyer in Checkout" else "No Active Checkout Locks",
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
                                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("LOCKED", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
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
                                color = PulseNavy,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Verified Users", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${shopFloor?.verifiedCollectors ?: 0}",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = PulseNavy,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sold (30d)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val ordersSold = shopFloor?.soldOrdersLast30Days?.takeIf { it > 0 }
                                ?: shopFloor?.soldLast30Days ?: 0
                            val itemsSold = shopFloor?.soldItemsLast30Days?.takeIf { it > 0 }
                                ?: catalog?.soldCount ?: 0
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
                            val currencySym = if (catalog?.currency == "GBP") "£" else if (catalog?.currency == "EUR") "€" else "$"
                            Text(
                                text = "Rev: ${formatAmount(revenue, currencySym)}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.outline,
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
                                color = PulseNavy,
                            )
                            val currencySym = if (catalog?.currency == "GBP") "£" else if (catalog?.currency == "EUR") "€" else "$"
                            Text(
                                text = "${formatAmount(catalog?.activeCatalogValue ?: 0.0, currencySym)} value",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text("Total Listed", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${catalog?.totalListedCount ?: 0}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = PulseNavy,
                            )
                            Text(
                                text = "${catalog?.soldCount ?: 0} sold, ${catalog?.reservedCount ?: 0} on hold",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.outline,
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
                                Icon(Icons.Outlined.SearchOff, contentDescription = null, tint = PulseAmber, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Zero-Result Buyer Searches (${zeroSearches.size})",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = PulseNavy,
                                )
                            }
                            Icon(
                                if (isZeroSearchesExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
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
                                            color = PulseNavy,
                                        )
                                        Text(
                                            text = "${item.count} searches",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.outline,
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
                                if (overallStatus == "ONLINE") Icons.Outlined.CheckCircle else Icons.Outlined.Warning,
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "System & Hardware Integrity",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = PulseNavy,
                            )
                        }
                        Icon(
                            if (isIntegrityExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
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
                                icon = Icons.Outlined.Storage,
                            )
                            IntegrityRow(
                                label = "Email Relay",
                                value = if (integrity?.email?.status == "ok") "Operational" else "Degraded (${integrity?.email?.failedCount ?: 0} errors)",
                                icon = Icons.Outlined.Email,
                                isWarning = integrity?.email?.status != "ok",
                            )
                            IntegrityRow(
                                label = "Payment Gateways",
                                value = buildString {
                                    val list = mutableListOf<String>()
                                    if (integrity?.payments?.stripeEnabled == true) list.add("Stripe")
                                    if (integrity?.payments?.paypalEnabled == true) list.add("PayPal")
                                    if (integrity?.payments?.invoiceEnabled == true) list.add("Invoice/Cheque")
                                    append(if (list.isEmpty()) "None active" else list.joinToString(", "))
                                },
                                icon = Icons.Outlined.Payment,
                            )
                            IntegrityRow(
                                label = "Storefront Version",
                                value = "v${health?.version ?: "1.0.0"}",
                                icon = Icons.Outlined.Inventory2,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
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
            Text(subtitle, fontSize = 10.sp, color = MaterialTheme.colorScheme.outline, maxLines = 1)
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
            color = if (isWarning) PulseRed else PulseNavy,
        )
    }
}

private fun formatAmount(amount: Double, symbol: String): String {
    val rounded = (amount * 100.0).toLong()
    val whole = rounded / 100
    val frac = kotlin.math.abs(rounded % 100)
    val fracStr = if (frac < 10) "0$frac" else "$frac"
    return "$symbol$whole.$fracStr"
}

private fun formatMb(mb: Double): String {
    val rounded = (mb * 10.0).toLong()
    val whole = rounded / 10
    val frac = kotlin.math.abs(rounded % 10)
    return "$whole.$frac"
}
