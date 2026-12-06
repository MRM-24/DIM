package com.dim.android.firewall.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SignalCellularOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.dim.android.firewall.model.ActiveNetworkType
import com.dim.android.firewall.model.AppFilter
import com.dim.android.ui.theme.CoralErrorDark
import com.dim.android.ui.theme.EmeraldReadyDark
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.GlassOnSurface
import com.dim.android.ui.theme.GlassOnSurfaceVariant
import com.dim.android.ui.theme.GlassRowContainer
import com.dim.android.ui.theme.GlassSurfaceHighest
import com.dim.android.ui.theme.GoldenEggAmber
import com.dim.android.ui.theme.GoldenEggBright
import com.dim.android.ui.theme.StatusPill
import com.dim.android.ui.theme.dimColors

private val ToggleButtonShape = RoundedCornerShape(14.dp)
private val ToggleButtonSizeModifier = Modifier.size(48.dp)
private val ToggleIconSizeModifier = Modifier.size(21.dp)

@Composable
fun GuardTab(
    uiState: FirewallUiState,
    contentPadding: PaddingValues,
    onToggleMasterFirewall: (Boolean) -> Unit,
    onToggleWifiRule: (String) -> Unit,
    onToggleMobileRule: (String) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onFilterSelected: (AppFilter) -> Unit,
    onToggleShowSystemApps: (Boolean) -> Unit,
    onToggleAutoStartOnBoot: (Boolean) -> Unit,
    onAllowAll: () -> Unit,
    onResetRules: () -> Unit,
    onRefreshApps: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    onOpenBackgroundSettings: () -> Unit,
    onDismissBackgroundCard: () -> Unit,
    onShowBackgroundCard: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val bodySmallStyle = MaterialTheme.typography.bodySmall
    val packageTextStyle = remember(bodySmallStyle) {
        bodySmallStyle.copy(fontFamily = FontFamily.Monospace)
    }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "firewall_hero", contentType = "firewall_hero") {
            FirewallHeroCard(
                uiState = uiState,
                onToggleMaster = onToggleMasterFirewall,
                onRefreshApps = onRefreshApps,
                onAllowAll = {
                    onAllowAll()
                    onShowMessage("All apps are now allowed")
                },
                onRequestReset = { showResetConfirmDialog = true },
                onToggleShowSystemApps = onToggleShowSystemApps,
                onToggleAutoStartOnBoot = onToggleAutoStartOnBoot,
                onOpenBackgroundSettings = {
                    onShowBackgroundCard()
                    onOpenBackgroundSettings()
                },
                onShowBackgroundCard = onShowBackgroundCard
            )
        }

        if (uiState.showBackgroundHelperCard) {
            item(key = "background_helper", contentType = "background_helper") {
                BackgroundProtectionGlassCard(
                    onExemptBattery = onRequestBatteryExemption,
                    onOpenBackgroundSettings = onOpenBackgroundSettings,
                    onDismiss = onDismissBackgroundCard
                )
            }
        }

        item(key = "search_and_filters", contentType = "search_and_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassSearchField(
                    query = uiState.searchQuery,
                    onQueryChanged = onSearchQueryChanged
                )
                GlassFilterChipsRow(
                    selectedFilter = uiState.selectedFilter,
                    showSystemApps = uiState.showSystemApps,
                    onFilterSelected = onFilterSelected
                )
            }
        }

        item(key = "column_headers", contentType = "column_headers") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.visibleApps.size} apps",
                    style = MaterialTheme.typography.labelMedium,
                    color = GlassOnSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Wi-Fi",
                    style = MaterialTheme.typography.labelMedium,
                    color = GlassOnSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(48.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Mobile",
                    style = MaterialTheme.typography.labelMedium,
                    color = GlassOnSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(48.dp)
                )
            }
        }

        if (uiState.isLoading) {
            item(key = "loading_state", contentType = "loading_state") {
                GlassCard {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = GoldenEggAmber,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "Scanning installed apps...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = GlassOnSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else if (uiState.visibleApps.isEmpty()) {
            item(key = "empty_state", contentType = "empty_state") {
                GlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No matching apps",
                            style = MaterialTheme.typography.titleMedium,
                            color = GlassOnSurface
                        )
                        Text(
                            text = "Adjust your search query or filter selection.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GlassOnSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(
                items = uiState.visibleApps,
                key = { it.app.packageName },
                contentType = { "app_rule_row" }
            ) { row ->
                GlassAppRuleRow(
                    item = row,
                    packageTextStyle = packageTextStyle,
                    onToggleWifi = onToggleWifiRule,
                    onToggleMobile = onToggleMobileRule
                )
            }
        }
    }

    if (showResetConfirmDialog) {
        ResetRulesGlassDialog(
            onDismiss = { showResetConfirmDialog = false },
            onConfirmReset = {
                showResetConfirmDialog = false
                onResetRules()
                onShowMessage("All firewall rules reset")
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FirewallHeroCard(
    uiState: FirewallUiState,
    onToggleMaster: (Boolean) -> Unit,
    onRefreshApps: () -> Unit,
    onAllowAll: () -> Unit,
    onRequestReset: () -> Unit,
    onToggleShowSystemApps: (Boolean) -> Unit,
    onToggleAutoStartOnBoot: (Boolean) -> Unit,
    onOpenBackgroundSettings: () -> Unit,
    onShowBackgroundCard: () -> Unit
) {
    val dim = MaterialTheme.dimColors
    val active = uiState.isFirewallActive
    val highlightColor = if (active) dim.readyGreen else dim.accentGold
    var overflowExpanded by remember { mutableStateOf(false) }

    GlassCard(
        highlighted = active,
        highlightColor = highlightColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (active) dim.readyContainer else dim.warningContainer
                    )
                    .border(
                        width = 1.dp,
                        color = if (active) dim.readyBorder else dim.warningBorder,
                        shape = RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = if (active) EmeraldReadyDark else GoldenEggBright,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Net Guard Firewall",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = GlassOnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (active) {
                        "${uiState.activeNetwork.displayLabel} · ${uiState.activeNetworkBlockedCount} blocked"
                    } else {
                        "Paused · Tap switch to enable"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (active) EmeraldReadyDark else GlassOnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Switch(
                checked = uiState.firewallEnabled,
                onCheckedChange = onToggleMaster,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF042218),
                    checkedTrackColor = EmeraldReadyDark,
                    checkedBorderColor = EmeraldReadyDark,
                    uncheckedThumbColor = GlassOnSurfaceVariant,
                    uncheckedTrackColor = GlassSurfaceHighest,
                    uncheckedBorderColor = Color.White.copy(alpha = 0.20f)
                ),
                modifier = Modifier.semantics {
                    contentDescription = "Master firewall switch"
                }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.09f))
        Spacer(modifier = Modifier.height(12.dp))

        val networkIcon = when (uiState.activeNetwork) {
            ActiveNetworkType.WIFI -> Icons.Rounded.Wifi
            ActiveNetworkType.MOBILE -> Icons.Rounded.SignalCellularAlt
            ActiveNetworkType.NONE -> Icons.Rounded.WifiOff
        }
        val activeColor = if (uiState.activeNetworkBlockedCount > 0 && active) {
            CoralErrorDark
        } else if (active) {
            EmeraldReadyDark
        } else {
            GlassOnSurfaceVariant
        }
        val activeContainer = if (uiState.activeNetworkBlockedCount > 0 && active) {
            CoralErrorDark.copy(alpha = 0.16f)
        } else if (active) {
            dim.readyContainer
        } else {
            GlassSurfaceHighest.copy(alpha = 0.72f)
        }
        val activeBorder = if (uiState.activeNetworkBlockedCount > 0 && active) {
            CoralErrorDark.copy(alpha = 0.45f)
        } else if (active) {
            dim.readyBorder
        } else {
            dim.cardBorderSubtle
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(
                    text = uiState.activeNetwork.displayLabel,
                    accentColor = if (uiState.activeNetwork == ActiveNetworkType.NONE) GlassOnSurfaceVariant else GoldenEggBright,
                    containerColor = if (uiState.activeNetwork == ActiveNetworkType.NONE) {
                        GlassSurfaceHighest.copy(alpha = 0.72f)
                    } else {
                        dim.warningContainer
                    },
                    borderColor = if (uiState.activeNetwork == ActiveNetworkType.NONE) {
                        dim.cardBorderSubtle
                    } else {
                        dim.warningBorder
                    },
                    icon = networkIcon
                )

                StatusPill(
                    text = "${uiState.activeNetworkBlockedCount} active",
                    accentColor = activeColor,
                    containerColor = activeContainer,
                    borderColor = activeBorder,
                    showDot = active
                )

                StatusPill(
                    text = "${uiState.totalAppsWithRulesCount} rules",
                    accentColor = GlassOnSurfaceVariant,
                    containerColor = GlassSurfaceHighest.copy(alpha = 0.72f),
                    borderColor = dim.cardBorderSubtle
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onRefreshApps,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh installed apps",
                        tint = GlassOnSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { overflowExpanded = true },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Firewall actions",
                            tint = GlassOnSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = overflowExpanded,
                        onDismissRequest = { overflowExpanded = false },
                        containerColor = GlassSurfaceHighest,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, dim.cardBorderSubtle)
                    ) {
                        val itemColors = MenuDefaults.itemColors(
                            textColor = GlassOnSurface,
                            leadingIconColor = GlassOnSurfaceVariant,
                            trailingIconColor = GoldenEggBright
                        )
                        DropdownMenuItem(
                            text = { Text("Allow All Apps") },
                            colors = itemColors,
                            onClick = {
                                overflowExpanded = false
                                onAllowAll()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Reset Rules") },
                            colors = itemColors,
                            onClick = {
                                overflowExpanded = false
                                onRequestReset()
                            }
                        )
                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.08f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        DropdownMenuItem(
                            text = { Text("Show System Apps") },
                            colors = itemColors,
                            trailingIcon = {
                                Checkbox(
                                    checked = uiState.showSystemApps,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = GoldenEggAmber,
                                        checkmarkColor = Color(0xFF1D1300),
                                        uncheckedColor = GlassOnSurfaceVariant
                                    )
                                )
                            },
                            onClick = {
                                onToggleShowSystemApps(!uiState.showSystemApps)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Auto-Start on Boot") },
                            colors = itemColors,
                            trailingIcon = {
                                Checkbox(
                                    checked = uiState.autoStartOnBoot,
                                    onCheckedChange = null,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = GoldenEggAmber,
                                        checkmarkColor = Color(0xFF1D1300),
                                        uncheckedColor = GlassOnSurfaceVariant
                                    )
                                )
                            },
                            onClick = {
                                onToggleAutoStartOnBoot(!uiState.autoStartOnBoot)
                            }
                        )
                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.08f),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        DropdownMenuItem(
                            text = { Text("Background & Battery Settings") },
                            colors = itemColors,
                            onClick = {
                                overflowExpanded = false
                                onOpenBackgroundSettings()
                            }
                        )
                        if (uiState.backgroundCardDismissed && !uiState.isBatteryExempt) {
                            DropdownMenuItem(
                                text = { Text("Re-show Battery Tip") },
                                colors = itemColors,
                                onClick = {
                                    overflowExpanded = false
                                    onShowBackgroundCard()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackgroundProtectionGlassCard(
    onExemptBattery: () -> Unit,
    onOpenBackgroundSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val dim = MaterialTheme.dimColors
    GlassCard(
        cornerRadius = 20.dp,
        highlighted = true,
        highlightColor = GoldenEggAmber,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.BatteryChargingFull,
                contentDescription = null,
                tint = GoldenEggBright,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Keep Guard Active in Background",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = GlassOnSurface,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss battery recommendation",
                    tint = GlassOnSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Exempt DIM from battery optimization and allow manual background/auto-start launch so the OS does not pause Net Guard while the screen is off.",
            style = MaterialTheme.typography.bodySmall,
            color = GlassOnSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onExemptBattery,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldenEggAmber,
                    contentColor = Color(0xFF1D1300)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "Allow Unrestricted",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onOpenBackgroundSettings,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, dim.cardBorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = GlassOnSurface),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "App Launch",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GlassSearchField(
    query: String,
    onQueryChanged: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChanged,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = GlassOnSurface),
        placeholder = {
            Text(
                text = "Search apps or package ID",
                color = GlassOnSurfaceVariant
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = GlassOnSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChanged("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = GlassOnSurfaceVariant
                    )
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = GlassSurfaceHighest.copy(alpha = 0.72f),
            unfocusedContainerColor = GlassSurfaceHighest.copy(alpha = 0.50f),
            focusedBorderColor = GoldenEggAmber,
            unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
            cursorColor = GoldenEggBright,
            focusedTextColor = GlassOnSurface,
            unfocusedTextColor = GlassOnSurface
        )
    )
}

@Composable
private fun GlassFilterChipsRow(
    selectedFilter: AppFilter,
    showSystemApps: Boolean,
    onFilterSelected: (AppFilter) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppFilter.entries.forEach { filter ->
            val selected = selectedFilter == filter
            val labelText = if (filter == AppFilter.SYSTEM && !showSystemApps) {
                "System Apps (Hidden)"
            } else {
                filter.label
            }
            val shape = RoundedCornerShape(50)
            val bgColor = if (selected) {
                GoldenEggAmber.copy(alpha = 0.22f)
            } else {
                GlassSurfaceHighest.copy(alpha = 0.55f)
            }
            val borderColor = if (selected) {
                GoldenEggBright.copy(alpha = 0.65f)
            } else {
                Color.White.copy(alpha = 0.14f)
            }
            val contentColor = if (selected) GoldenEggBright else GlassOnSurfaceVariant

            Row(
                modifier = Modifier
                    .clip(shape)
                    .background(bgColor)
                    .border(width = 1.dp, color = borderColor, shape = shape)
                    .clickable(role = Role.Tab, onClick = { onFilterSelected(filter) })
                    .padding(horizontal = 13.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = GoldenEggBright,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun GlassAppRuleRow(
    item: AppRuleRowItem,
    packageTextStyle: TextStyle,
    onToggleWifi: (String) -> Unit,
    onToggleMobile: (String) -> Unit
) {
    GlassRowContainer(
        selected = item.isAnyBlocked,
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconImage(
                packageName = item.app.packageName,
                contentDescription = item.app.label,
                size = 42.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.app.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = GlassOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.app.isSystemApp) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "· System",
                            style = MaterialTheme.typography.labelSmall,
                            color = GoldenEggBright.copy(alpha = 0.85f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.app.packageName,
                    style = packageTextStyle,
                    color = GlassOnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            NetworkRuleToggleButton(
                packageName = item.app.packageName,
                blocked = item.blockWifi,
                allowedIcon = Icons.Rounded.Wifi,
                blockedIcon = Icons.Rounded.WifiOff,
                description = if (item.blockWifi) {
                    "Wi-Fi blocked for ${item.app.label}"
                } else {
                    "Wi-Fi allowed for ${item.app.label}"
                },
                onToggle = onToggleWifi
            )

            Spacer(modifier = Modifier.width(8.dp))

            NetworkRuleToggleButton(
                packageName = item.app.packageName,
                blocked = item.blockMobile,
                allowedIcon = Icons.Rounded.SignalCellularAlt,
                blockedIcon = Icons.Rounded.SignalCellularOff,
                description = if (item.blockMobile) {
                    "Mobile Data blocked for ${item.app.label}"
                } else {
                    "Mobile Data allowed for ${item.app.label}"
                },
                onToggle = onToggleMobile
            )
        }
    }
}

@Composable
private fun NetworkRuleToggleButton(
    packageName: String,
    blocked: Boolean,
    allowedIcon: ImageVector,
    blockedIcon: ImageVector,
    description: String,
    onToggle: (String) -> Unit
) {
    val containerColor = if (blocked) {
        CoralErrorDark.copy(alpha = 0.22f)
    } else {
        GlassSurfaceHighest.copy(alpha = 0.72f)
    }
    val borderColor = if (blocked) {
        CoralErrorDark.copy(alpha = 0.62f)
    } else {
        EmeraldReadyDark.copy(alpha = 0.30f)
    }
    val iconTint = if (blocked) CoralErrorDark else EmeraldReadyDark

    Box(
        modifier = ToggleButtonSizeModifier
            .clip(ToggleButtonShape)
            .background(containerColor)
            .border(width = 1.dp, color = borderColor, shape = ToggleButtonShape)
            .clickable(
                role = Role.Switch,
                onClickLabel = description,
                onClick = { onToggle(packageName) }
            )
            .semantics {
                contentDescription = description
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (blocked) blockedIcon else allowedIcon,
            contentDescription = null,
            tint = iconTint,
            modifier = ToggleIconSizeModifier
        )
    }
}

@Composable
private fun ResetRulesGlassDialog(
    onDismiss: () -> Unit,
    onConfirmReset: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        GlassDialogSurface {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(CoralErrorDark.copy(alpha = 0.18f))
                            .border(1.dp, CoralErrorDark.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = CoralErrorDark,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "Reset all firewall rules?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = GlassOnSurface
                    )
                }

                Text(
                    text = "This clears every Wi-Fi and Mobile Data block rule and restores default Net Guard preferences.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = GlassOnSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Cancel",
                            color = GlassOnSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onConfirmReset,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CoralErrorDark,
                            contentColor = Color(0xFF2E040B)
                        )
                    ) {
                        Text("Reset", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
