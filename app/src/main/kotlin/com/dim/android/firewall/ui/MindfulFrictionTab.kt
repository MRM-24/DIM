package com.dim.android.firewall.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dim.android.data.AppFrictionStats
import com.dim.android.data.DictationSettings
import com.dim.android.data.FocusScheduleHelper
import java.util.Calendar
import com.dim.android.data.FrictionResetCycle
import com.dim.android.data.FrictionWellbeingState
import com.dim.android.firewall.model.InstalledApp
import com.dim.android.ui.theme.CoralErrorDark
import com.dim.android.ui.theme.EmeraldReadyDark
import com.dim.android.ui.theme.GlassCard
import com.dim.android.ui.theme.GlassDialogSurface
import com.dim.android.ui.theme.GlassOnSurface
import com.dim.android.ui.theme.GlassOnSurfaceVariant
import com.dim.android.ui.theme.GlassRowContainer
import com.dim.android.ui.theme.GlassSurfaceHigh
import com.dim.android.ui.theme.GlassSurfaceHighest
import com.dim.android.ui.theme.GoldenEggAmber
import com.dim.android.ui.theme.GoldenEggBright
import com.dim.android.ui.theme.StatusPill
import com.dim.android.ui.theme.dimColors

private enum class FrictionAppFilter(val label: String) {
    ALL("All Apps"),
    SELECTED("Selected Only"),
    USER("User Apps")
}

private val WAIT_DELAY_OPTIONS = listOf(3, 5, 10, 15)
private val COOLDOWN_MINUTE_OPTIONS = listOf(2, 5, 15, 30)
private val DAILY_LIMIT_PRESET_MINUTES = listOf(0, 15, 30, 45, 60, 90, 120)
private const val ACTION_DIGITAL_WELLBEING_SETTINGS = "com.android.settings.action.DIGITAL_WELLBEING_SETTINGS"
private const val PACKAGE_GOOGLE_WELLBEING = "com.google.android.apps.wellbeing"

@Composable
fun MindfulFrictionTab(
    uiState: FirewallUiState,
    settings: DictationSettings,
    wellbeingState: FrictionWellbeingState,
    accessibilityReady: Boolean,
    usageAccessGranted: Boolean,
    dailyAppUsageMs: Map<String, Long>,
    frictionBlockedCount: Int,
    frictionProceededCount: Int,
    isRefreshingPrompts: Boolean,
    contentPadding: PaddingValues,
    onToggleFrictionEnabled: (Boolean) -> Unit,
    onToggleFrictionApp: (String) -> Unit,
    onSelectCommonDistractingApps: (Set<String>) -> Unit,
    onClearFrictionApps: () -> Unit,
    onSetFrictionWaitSeconds: (Int) -> Unit,
    onSetFocusSchedule: (Boolean, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onSetFrictionCooldownMinutes: (Int) -> Unit,
    onAddFrictionPrompt: (String) -> Unit,
    onRemoveFrictionPrompt: (String) -> Unit,
    onResetFrictionPrompts: () -> Unit,
    onRefreshFrictionPromptsAi: () -> Unit,
    onSetFrictionResetCycle: (FrictionResetCycle) -> Unit,
    onResetFrictionWellbeingStats: () -> Unit,
    onSetFrictionAppDailyLimit: (String, Int) -> Unit,
    onSetBulkFrictionDailyLimit: (Set<String>, Int) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val listState = rememberLazyListState()
    val bodySmallStyle = MaterialTheme.typography.bodySmall
    val packageTextStyle = remember(bodySmallStyle) {
        bodySmallStyle.copy(fontFamily = FontFamily.Monospace)
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var appFilter by rememberSaveable { mutableStateOf(FrictionAppFilter.ALL) }
    var showResetWellbeingDialog by remember { mutableStateOf(false) }
    var editingLimitApp by remember { mutableStateOf<InstalledApp?>(null) }
    var showBulkLimitDialog by remember { mutableStateOf(false) }

    val filteredApps = remember(
        uiState.allApps,
        settings.frictionTargetApps,
        searchQuery,
        appFilter
    ) {
        val normalized = searchQuery.trim().lowercase()
        uiState.allApps.filter { app ->
            val filterPass = when (appFilter) {
                FrictionAppFilter.ALL -> true
                FrictionAppFilter.SELECTED -> app.packageName in settings.frictionTargetApps
                FrictionAppFilter.USER -> !app.isSystemApp
            }
            if (!filterPass) return@filter false
            if (normalized.isEmpty()) return@filter true
            app.searchLabelLower.contains(normalized) || app.searchPackageLower.contains(normalized)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "friction_hero", contentType = "friction_hero") {
            FrictionHeroCard(
                settings = settings,
                usageAccessGranted = usageAccessGranted,
                frictionBlockedCount = frictionBlockedCount,
                frictionProceededCount = frictionProceededCount,
                onToggleFrictionEnabled = onToggleFrictionEnabled
            )
        }

        item(key = "friction_wellbeing_streak", contentType = "friction_wellbeing_streak") {
            DigitalWellbeingStreakCard(
                wellbeingState = wellbeingState,
                dailyAppUsageMs = dailyAppUsageMs,
                dailyLimitsMinutes = settings.frictionAppDailyLimitsMinutes,
                onSetResetCycle = onSetFrictionResetCycle,
                onRequestReset = { showResetWellbeingDialog = true },
                onShowMessage = onShowMessage
            )
        }

        if (!accessibilityReady) {
            item(key = "friction_a11y_banner", contentType = "friction_a11y_banner") {
                FrictionAccessibilityCard(
                    onOpenAccessibilitySettings = onOpenAccessibilitySettings
                )
            }
        }

        if (!usageAccessGranted) {
            item(key = "friction_usage_access_banner", contentType = "friction_usage_access_banner") {
                UsageAccessTimingCard(
                    onOpenUsageAccessSettings = onOpenUsageAccessSettings
                )
            }
        }

        item(key = "friction_timing", contentType = "friction_timing") {
            FrictionTimingCard(
                waitSeconds = settings.frictionWaitSeconds,
                cooldownMinutes = settings.frictionCooldownMinutes,
                onSetWaitSeconds = onSetFrictionWaitSeconds,
                onSetCooldownMinutes = onSetFrictionCooldownMinutes
            )
        }

        item(key = "friction_focus_schedule", contentType = "friction_focus_schedule") {
            FocusScheduleCard(
                settings = settings,
                onSetFocusSchedule = onSetFocusSchedule,
            )
        }

        item(key = "friction_prompts", contentType = "friction_prompts") {
            FrictionPromptDeckCard(
                prompts = settings.frictionPrompts,
                isRefreshingPrompts = isRefreshingPrompts,
                onAddPrompt = { prompt ->
                    onAddFrictionPrompt(prompt)
                    onShowMessage("Custom reflection prompt added")
                },
                onRemovePrompt = onRemoveFrictionPrompt,
                onResetPrompts = {
                    onResetFrictionPrompts()
                    onShowMessage("Default sarcastic deck restored")
                },
                onRefreshPromptsAi = onRefreshFrictionPromptsAi
            )
        }

        item(key = "friction_app_controls", contentType = "friction_app_controls") {
            FrictionAppControlsSection(
                searchQuery = searchQuery,
                selectedFilter = appFilter,
                visibleCount = filteredApps.size,
                selectedCount = settings.frictionTargetApps.size,
                hasInstalledApps = uiState.allApps.isNotEmpty(),
                onSearchQueryChanged = { searchQuery = it },
                onFilterSelected = { appFilter = it },
                onSelectSocialVideo = {
                    val installedPackages = uiState.allApps.mapTo(HashSet(uiState.allApps.size)) { it.packageName }
                    onSelectCommonDistractingApps(installedPackages)
                    onShowMessage("Applied social & video app preset")
                },
                onOpenBulkLimitDialog = { showBulkLimitDialog = true },
                onClearAll = {
                    onClearFrictionApps()
                    onShowMessage("Cleared all guarded apps")
                }
            )
        }

        if (uiState.isLoading && uiState.allApps.isEmpty()) {
            item(key = "friction_loading", contentType = "friction_loading") {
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
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "Scanning installed apps...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else if (filteredApps.isEmpty()) {
            item(key = "friction_empty", contentType = "friction_empty") {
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
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (appFilter == FrictionAppFilter.SELECTED && settings.frictionTargetApps.isEmpty()) {
                                "Toggle apps below or tap Select Social/Video to add mindful launch friction."
                            } else {
                                "Adjust your search query or filter selection."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(
                items = filteredApps,
                key = { it.packageName },
                contentType = { "friction_app_row" }
            ) { app ->
                val isSelected = app.packageName in settings.frictionTargetApps
                val limitMin = settings.frictionAppDailyLimitsMinutes[app.packageName] ?: 0
                val usedMs = dailyAppUsageMs[app.packageName] ?: 0L
                FrictionAppRow(
                    app = app,
                    selected = isSelected,
                    limitMinutes = limitMin,
                    usedMs = usedMs,
                    packageTextStyle = packageTextStyle,
                    onToggle = { onToggleFrictionApp(app.packageName) },
                    onOpenLimitPicker = { editingLimitApp = app }
                )
            }
        }
    }

    if (showResetWellbeingDialog) {
        ResetWellbeingStatsGlassDialog(
            cycleLabel = wellbeingState.resetCycle.label.lowercase(),
            onDismiss = { showResetWellbeingDialog = false },
            onConfirmReset = {
                showResetWellbeingDialog = false
                onResetFrictionWellbeingStats()
                onShowMessage("Digital Wellbeing streak stats reset")
            }
        )
    }

    val currentLimitApp = editingLimitApp
    if (currentLimitApp != null) {
        val currentLimit = settings.frictionAppDailyLimitsMinutes[currentLimitApp.packageName] ?: 0
        DailyLimitPickerDialog(
            title = "Daily limit for ${currentLimitApp.label}",
            subtitle = "Choose how long this app stays unrestricted each day before mindful friction triggers.",
            initialLimitMinutes = currentLimit,
            onDismiss = { editingLimitApp = null },
            onApply = { minutes ->
                editingLimitApp = null
                onSetFrictionAppDailyLimit(currentLimitApp.packageName, minutes)
                onShowMessage(
                    if (minutes <= 0) {
                        "${currentLimitApp.label}: Always ask on launch"
                    } else {
                        "${currentLimitApp.label}: ${formatLimitLabel(minutes)}/day limit set"
                    }
                )
            }
        )
    }

    if (showBulkLimitDialog) {
        val targetApps = settings.frictionTargetApps
        DailyLimitPickerDialog(
            title = "Set daily limit (${targetApps.size} apps)",
            subtitle = "Apply a daily allowance across all selected guarded apps in one tap.",
            initialLimitMinutes = 30,
            onDismiss = { showBulkLimitDialog = false },
            onApply = { minutes ->
                showBulkLimitDialog = false
                onSetBulkFrictionDailyLimit(targetApps, minutes)
                onShowMessage(
                    if (minutes <= 0) {
                        "Set ${targetApps.size} apps to always ask on launch"
                    } else {
                        "Set ${formatLimitLabel(minutes)}/day limit for ${targetApps.size} apps"
                    }
                )
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FrictionHeroCard(
    settings: DictationSettings,
    usageAccessGranted: Boolean,
    frictionBlockedCount: Int,
    frictionProceededCount: Int,
    onToggleFrictionEnabled: (Boolean) -> Unit
) {
    val dim = MaterialTheme.dimColors
    val enabled = settings.frictionEnabled
    val highlightColor = if (enabled) dim.readyGreen else dim.accentGold

    GlassCard(
        highlighted = enabled,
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
                    .background(if (enabled) dim.readyContainer else dim.warningContainer)
                    .border(
                        width = 1.dp,
                        color = if (enabled) dim.readyBorder else dim.warningBorder,
                        shape = RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.HourglassTop,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.dimColors.readyGreen else MaterialTheme.dimColors.accentGoldBright,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "App Launch Friction",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (enabled) {
                        "Guarding ${settings.frictionTargetApps.size} apps · Offline local"
                    } else {
                        "Paused · ${settings.frictionTargetApps.size} apps selected"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.dimColors.readyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Switch(
                checked = enabled,
                onCheckedChange = onToggleFrictionEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF042218),
                    checkedTrackColor = MaterialTheme.dimColors.readyGreen,
                    checkedBorderColor = MaterialTheme.dimColors.readyGreen,
                    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    uncheckedBorderColor = Color.White.copy(alpha = 0.20f)
                ),
                modifier = Modifier.semantics {
                    contentDescription = "Master mindful friction switch"
                }
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.09f))
        Spacer(modifier = Modifier.height(12.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusPill(
                text = "$frictionBlockedCount paused",
                accentColor = if (enabled) MaterialTheme.dimColors.readyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                containerColor = if (enabled) dim.readyContainer else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                borderColor = if (enabled) dim.readyBorder else dim.cardBorderSubtle,
                showDot = enabled
            )
            StatusPill(
                text = "$frictionProceededCount proceeded",
                accentColor = MaterialTheme.dimColors.accentGoldBright,
                containerColor = dim.warningContainer,
                borderColor = dim.warningBorder
            )
            StatusPill(
                text = "${settings.frictionWaitSeconds}s wait · ${settings.frictionCooldownMinutes}m pass",
                accentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                borderColor = dim.cardBorderSubtle
            )
            if (usageAccessGranted) {
                StatusPill(
                    text = "Exact System Usage Active",
                    accentColor = MaterialTheme.dimColors.readyGreen,
                    containerColor = dim.readyContainer,
                    borderColor = dim.readyBorder,
                    icon = Icons.Rounded.VerifiedUser
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.dimColors.readyGreen.copy(alpha = 0.10f))
                .border(1.dp, MaterialTheme.dimColors.readyGreen.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.dimColors.readyGreen,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "100% on-device: checks foreground package only; zero background network calls",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DigitalWellbeingStreakCard(
    wellbeingState: FrictionWellbeingState,
    dailyAppUsageMs: Map<String, Long>,
    dailyLimitsMinutes: Map<String, Int>,
    onSetResetCycle: (FrictionResetCycle) -> Unit,
    onRequestReset: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val dim = MaterialTheme.dimColors
    val context = LocalContext.current
    val phoneWellbeingIntent = remember(context) { resolveDigitalWellbeingIntent(context) }
    val hasStreak = wellbeingState.currentStreak > 0
    val highlightColor = if (hasStreak) dim.readyGreen else dim.accentGold
    val cycleUnit = if (wellbeingState.resetCycle == FrictionResetCycle.WEEKLY) "week" else "month"
    val resetScheduleText = if (wellbeingState.resetCycle == FrictionResetCycle.WEEKLY) {
        "Resets automatically every Monday"
    } else {
        "Resets automatically on the 1st of each month"
    }

    val sortedAppStats = remember(wellbeingState.appStats) {
        wellbeingState.appStats.values.sortedWith(
            compareByDescending<AppFrictionStats> { it.attempts }
                .thenByDescending { it.resisted }
                .thenBy { it.appLabel.lowercase() }
        )
    }
    var showAllAppStats by rememberSaveable { mutableStateOf(false) }
    val displayedAppStats = if (showAllAppStats || sortedAppStats.size <= 5) {
        sortedAppStats
    } else {
        sortedAppStats.take(5)
    }

    val progressFraction = if (wellbeingState.totalAttempts <= 0) {
        0f
    } else {
        (wellbeingState.totalResisted.toFloat() / wellbeingState.totalAttempts.toFloat()).coerceIn(0f, 1f)
    }
    val encouragingCopy = when {
        wellbeingState.totalAttempts == 0 ->
            "Turn on Friction below and select apps to start your resist streak!"
        wellbeingState.totalResisted == 0 ->
            "Every pause builds awareness — tap Stay Focused next time to kick off your streak!"
        wellbeingState.focusRatePercent >= 75 ->
            "Strong discipline! You walked away ${wellbeingState.totalResisted} times."
        wellbeingState.focusRatePercent >= 40 ->
            "Solid momentum — you chose focus ${wellbeingState.totalResisted} times so far."
        else ->
            "Good start — you resisted ${wellbeingState.totalResisted} times. Every pause counts!"
    }

    GlassCard(
        cornerRadius = 22.dp,
        highlighted = hasStreak,
        highlightColor = highlightColor
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Digital Wellbeing & Streaks",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.align(Alignment.CenterVertically)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f))
                        .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(50))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    FrictionResetCycle.entries.forEach { cycle ->
                        val selected = wellbeingState.resetCycle == cycle
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f) else Color.Transparent
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) MaterialTheme.dimColors.accentGoldBright.copy(alpha = 0.55f) else Color.Transparent,
                                    shape = RoundedCornerShape(50)
                                )
                                .clickable(role = Role.Tab) { onSetResetCycle(cycle) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cycle.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
                        .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = onRequestReset)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (hasStreak) dim.readyContainer else dim.warningContainer
                )
                .border(
                    width = 1.dp,
                    color = if (hasStreak) dim.readyBorder else dim.warningBorder,
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = "Resist streak",
                    tint = if (hasStreak) MaterialTheme.dimColors.readyGreen else MaterialTheme.dimColors.accentGoldBright,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${wellbeingState.currentStreak} Resist Streak",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (hasStreak) MaterialTheme.dimColors.readyGreen else MaterialTheme.dimColors.accentGoldBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusPill(
                    text = "Best: ${wellbeingState.bestStreak}",
                    accentColor = MaterialTheme.dimColors.accentGoldBright,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                    borderColor = dim.warningBorder
                )
                StatusPill(
                    text = "Focus Rate: ${wellbeingState.focusRatePercent}%",
                    accentColor = if (wellbeingState.focusRatePercent >= 50) MaterialTheme.dimColors.readyGreen else MaterialTheme.dimColors.accentGoldBright,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                    borderColor = if (wellbeingState.focusRatePercent >= 50) dim.readyBorder else dim.warningBorder
                )
                StatusPill(
                    text = "~${formatMinutesSaved(wellbeingState.estimatedMinutesSaved)} reclaimed",
                    accentColor = MaterialTheme.colorScheme.onSurface,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                    borderColor = dim.cardBorderSubtle
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LinearProgressIndicator(
            progress = { progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50)),
            color = if (wellbeingState.focusRatePercent >= 50) MaterialTheme.dimColors.readyGreen else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Resisted ${wellbeingState.totalResisted} of ${wellbeingState.totalAttempts} tracked app opens this $cycleUnit",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = encouragingCopy,
            style = MaterialTheme.typography.bodySmall,
            color = if (wellbeingState.totalResisted > 0) MaterialTheme.dimColors.readyGreen else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = resetScheduleText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (sortedAppStats.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Per-App Breakdown",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (sortedAppStats.size > 5) {
                    Text(
                        text = if (showAllAppStats) "Show top 5" else "Show all (${sortedAppStats.size})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.dimColors.accentGoldBright,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showAllAppStats = !showAllAppStats }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                displayedAppStats.forEach { stat ->
                    WellbeingAppStatRow(
                        stat = stat,
                        usedMs = dailyAppUsageMs[stat.packageName] ?: 0L,
                        limitMinutes = dailyLimitsMinutes[stat.packageName] ?: 0
                    )
                }
            }
        }

        if (phoneWellbeingIntent != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f))
                        .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(50))
                        .clickable(role = Role.Button) {
                            runCatching { context.startActivity(phoneWellbeingIntent) }
                                .onFailure { onShowMessage("Phone Digital Wellbeing is unavailable on this device") }
                        }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Open Phone Wellbeing",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.dimColors.accentGoldBright,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.dimColors.accentGoldBright,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WellbeingAppStatRow(
    stat: AppFrictionStats,
    usedMs: Long,
    limitMinutes: Int
) {
    val dim = MaterialTheme.dimColors
    val rateFraction = (stat.resistRatePercent / 100f).coerceIn(0f, 1f)
    val highResist = stat.resistRatePercent >= 50

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconImage(
            packageName = stat.packageName,
            contentDescription = stat.appLabel,
            size = 34.dp
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stat.appLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Tried ${stat.attempts} · Resisted ${stat.resisted} · ${stat.currentStreak} streak",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (usedMs > 0L || limitMinutes > 0) {
                Spacer(modifier = Modifier.height(2.dp))
                val todayText = if (limitMinutes > 0) {
                    "Today: ${formatDurationShort(usedMs)} / ${formatLimitLabel(limitMinutes)}"
                } else {
                    "Today: ${formatDurationShort(usedMs)}"
                }
                Text(
                    text = todayText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (limitMinutes > 0 && usedMs >= limitMinutes * 60_000L) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.dimColors.accentGoldBright.copy(alpha = 0.9f)
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { rateFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (highResist) MaterialTheme.dimColors.readyGreen else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                strokeCap = StrokeCap.Round,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        StatusPill(
            text = "${stat.resistRatePercent}%",
            accentColor = if (highResist) MaterialTheme.dimColors.readyGreen else MaterialTheme.dimColors.accentGoldBright,
            containerColor = if (highResist) dim.readyContainer else dim.warningContainer,
            borderColor = if (highResist) dim.readyBorder else dim.warningBorder
        )
    }
}

@Composable
private fun UsageAccessTimingCard(
    onOpenUsageAccessSettings: () -> Unit
) {
    GlassCard(cornerRadius = 20.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                tint = MaterialTheme.dimColors.accentGoldBright,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Daily App Timing Mode",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Using local timer while screen is on. Grant Usage Access for exact system-wide daily app time (optional).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenUsageAccessSettings,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.50f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.dimColors.accentGoldBright)
        ) {
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Usage Access",
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyLimitPickerDialog(
    title: String,
    subtitle: String,
    initialLimitMinutes: Int,
    onDismiss: () -> Unit,
    onApply: (Int) -> Unit
) {
    val dim = MaterialTheme.dimColors
    val isPresetInitial = initialLimitMinutes in DAILY_LIMIT_PRESET_MINUTES
    var selectedPreset by remember { mutableStateOf(if (isPresetInitial) initialLimitMinutes else null) }
    var customInput by remember {
        mutableStateOf(if (!isPresetInitial && initialLimitMinutes > 0) initialLimitMinutes.toString() else "")
    }

    val parsedCustom = customInput.toIntOrNull()
    val customValid = customInput.isEmpty() || (parsedCustom != null && parsedCustom in 1..720)
    val resolvedMinutes = selectedPreset ?: parsedCustom?.takeIf { it in 1..720 }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassDialogSurface(
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              item {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                            .border(1.dp, MaterialTheme.dimColors.accentGoldBright.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.dimColors.accentGoldBright,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DAILY_LIMIT_PRESET_MINUTES.forEach { preset ->
                        val pillLabel = if (preset == 0) "Always 0m" else formatLimitLabel(preset)
                        GoldSelectPill(
                            text = pillLabel,
                            selected = selectedPreset == preset,
                            onClick = {
                                selectedPreset = preset
                                customInput = ""
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = customInput,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(3)
                        customInput = digits
                        if (digits.isNotEmpty()) {
                            selectedPreset = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    placeholder = {
                        Text(
                            text = "Custom minutes (1–720)",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    isError = !customValid,
                    supportingText = if (!customValid) {
                        {
                            Text(
                                text = "Enter 1 to 720 minutes, or choose Always 0m",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    } else {
                        null
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.50f),
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = dim.cardBorderSubtle,
                        cursorColor = MaterialTheme.dimColors.accentGoldBright,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Cancel",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            resolvedMinutes?.let { onApply(it.coerceIn(0, 720)) }
                        },
                        enabled = resolvedMinutes != null,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color(0xFF1D1300)
                        )
                    ) {
                        Text("Apply", fontWeight = FontWeight.SemiBold)
                    }
                }
                            }
              }
            }
        }
    }
}

private fun formatLimitLabel(limitMinutes: Int): String {
    if (limitMinutes <= 0) return "0m"
    if (limitMinutes < 60) return "${limitMinutes}m"
    val hours = limitMinutes / 60
    val rem = limitMinutes % 60
    return when {
        rem == 0 -> "${hours}h"
        rem == 30 -> "$hours.5h"
        else -> "${hours}h ${rem}m"
    }
}

private fun formatDurationShort(durationMs: Long): String {
    if (durationMs <= 0L) return "0m"
    val totalSeconds = durationMs / 1000L
    if (totalSeconds < 60L) return "${totalSeconds}s"
    val totalMinutes = totalSeconds / 60L
    if (totalMinutes < 60L) return "${totalMinutes}m"
    val hours = totalMinutes / 60L
    val remMinutes = totalMinutes % 60L
    return if (remMinutes == 0L) "${hours}h" else "${hours}h ${remMinutes}m"
}

@Composable
private fun ResetWellbeingStatsGlassDialog(
    cycleLabel: String,
    onDismiss: () -> Unit,
    onConfirmReset: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        GlassDialogSurface(
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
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
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                            .border(1.dp, MaterialTheme.dimColors.accentGoldBright.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            tint = MaterialTheme.dimColors.accentGoldBright,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "Reset wellbeing streak?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "This clears your current $cycleLabel resist streak, focus rate, and per-app attempt counts on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(
                            text = "Cancel",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onConfirmReset,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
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

private fun formatMinutesSaved(minutes: Int): String {
    if (minutes <= 0) return "0m"
    if (minutes < 60) return "${minutes}m"
    val hours = minutes / 60
    val rem = minutes % 60
    return if (rem == 0) "${hours}h" else "${hours}h ${rem}m"
}

private fun resolveDigitalWellbeingIntent(context: Context): Intent? {
    val pm = runCatching { context.packageManager }.getOrNull() ?: return null
    val settingsIntent = Intent(ACTION_DIGITAL_WELLBEING_SETTINGS)
    if (canResolveWellbeingActivity(pm, settingsIntent)) {
        return settingsIntent
    }
    return runCatching { pm.getLaunchIntentForPackage(PACKAGE_GOOGLE_WELLBEING) }.getOrNull()
}

private fun canResolveWellbeingActivity(pm: PackageManager, intent: Intent): Boolean {
    return runCatching {
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        resolved != null
    }.getOrDefault(false)
}

@Composable
private fun FrictionAccessibilityCard(
    onOpenAccessibilitySettings: () -> Unit
) {
    GlassCard(
        cornerRadius = 20.dp,
        highlighted = true,
        highlightColor = MaterialTheme.colorScheme.primary
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AccessibilityNew,
                contentDescription = null,
                tint = MaterialTheme.dimColors.accentGoldBright,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Accessibility Service Required",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Enable DIM Accessibility so Mindful Friction can detect when you open one of your selected distracting apps.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onOpenAccessibilitySettings,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color(0xFF1D1300)
            )
        ) {
            Text(
                text = "Enable Accessibility",
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FrictionTimingCard(
    waitSeconds: Int,
    cooldownMinutes: Int,
    onSetWaitSeconds: (Int) -> Unit,
    onSetCooldownMinutes: (Int) -> Unit
) {
    GlassCard(cornerRadius = 20.dp) {
        Text(
            text = "Wait Delay",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WAIT_DELAY_OPTIONS.forEach { sec ->
                GoldSelectPill(
                    text = "${sec}s",
                    selected = waitSeconds == sec,
                    onClick = { onSetWaitSeconds(sec) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Pass Duration",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            COOLDOWN_MINUTE_OPTIONS.forEach { min ->
                GoldSelectPill(
                    text = "${min}m",
                    selected = cooldownMinutes == min,
                    onClick = { onSetCooldownMinutes(min) }
                )
            }
        }
    }
}

@Composable
private fun FrictionPromptDeckCard(
    prompts: List<String>,
    isRefreshingPrompts: Boolean,
    onAddPrompt: (String) -> Unit,
    onRemovePrompt: (String) -> Unit,
    onResetPrompts: () -> Unit,
    onRefreshPromptsAi: () -> Unit
) {
    val dim = MaterialTheme.dimColors
    var expanded by rememberSaveable { mutableStateOf(false) }
    var draftPrompt by rememberSaveable { mutableStateOf("") }

    GlassCard(cornerRadius = 20.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Sarcastic Prompt Deck",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${prompts.size} active local prompts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f))
                    .border(1.dp, dim.cardBorderSubtle, RoundedCornerShape(50))
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (expanded) "Hide" else "Preview",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.dimColors.accentGoldBright,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.dimColors.accentGoldBright,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (expanded) {
            Spacer(modifier = Modifier.height(10.dp))
            if (prompts.isEmpty()) {
                Text(
                    text = "No custom prompts left: built-in fallback reminder will be used.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    prompts.forEachIndexed { idx, prompt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                                .padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}. $prompt",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onRemovePrompt(prompt) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove prompt",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = draftPrompt,
            onValueChange = { draftPrompt = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            placeholder = {
                Text(
                    text = "Add your own biting reminder...",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.50f),
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                cursorColor = MaterialTheme.dimColors.accentGoldBright,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            )
        )

        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = {
                val trimmed = draftPrompt.trim()
                if (trimmed.isNotEmpty()) {
                    onAddPrompt(trimmed)
                    draftPrompt = ""
                }
            },
            enabled = draftPrompt.trim().isNotEmpty(),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.dimColors.accentGoldBright
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Add Custom Prompt", fontWeight = FontWeight.SemiBold)
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onResetPrompts,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, dim.cardBorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text("Reset", maxLines = 1)
            }
            Button(
                onClick = onRefreshPromptsAi,
                enabled = !isRefreshingPrompts,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color(0xFF1D1300)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (isRefreshingPrompts) {
                    CircularProgressIndicator(
                        color = Color(0xFF1D1300),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Refreshing...",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Refresh Sarcastic Deck (BYOK)",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FrictionAppControlsSection(
    searchQuery: String,
    selectedFilter: FrictionAppFilter,
    visibleCount: Int,
    selectedCount: Int,
    hasInstalledApps: Boolean,
    onSearchQueryChanged: (String) -> Unit,
    onFilterSelected: (FrictionAppFilter) -> Unit,
    onSelectSocialVideo: () -> Unit,
    onOpenBulkLimitDialog: () -> Unit,
    onClearAll: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChanged,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
            placeholder = {
                Text(
                    text = "Search apps to guard",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChanged("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.50f),
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                cursorColor = MaterialTheme.dimColors.accentGoldBright,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface
            )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FrictionAppFilter.entries.forEach { filter ->
                GoldSelectPill(
                    text = filter.label,
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) }
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onSelectSocialVideo,
                enabled = hasInstalledApps,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.dimColors.accentGoldBright),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Select Social/Video",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }

            if (selectedCount > 0) {
                OutlinedButton(
                    onClick = onOpenBulkLimitDialog,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.dimColors.accentGoldBright),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Set Limit ($selectedCount)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            OutlinedButton(
                onClick = onClearAll,
                enabled = selectedCount > 0,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (selectedCount > 0) MaterialTheme.colorScheme.error.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (selectedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Clear All",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$visibleCount apps",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$selectedCount selected",
                style = MaterialTheme.typography.labelMedium,
                color = if (selectedCount > 0) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FrictionAppRow(
    app: InstalledApp,
    selected: Boolean,
    limitMinutes: Int,
    usedMs: Long,
    packageTextStyle: TextStyle,
    onToggle: () -> Unit,
    onOpenLimitPicker: () -> Unit
) {
    val dim = MaterialTheme.dimColors

    GlassRowContainer(
        selected = selected,
        cornerRadius = 18.dp,
        onClick = onToggle
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIconImage(
                    packageName = app.packageName,
                    contentDescription = app.label,
                    size = 42.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (app.isSystemApp) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "· System",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.dimColors.accentGoldBright.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = app.packageName,
                        style = packageTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Switch(
                    checked = selected,
                    onCheckedChange = { onToggle() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color(0xFF1D1300),
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        checkedBorderColor = MaterialTheme.dimColors.accentGoldBright,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        uncheckedBorderColor = Color.White.copy(alpha = 0.20f)
                    ),
                    modifier = Modifier.semantics {
                        contentDescription = if (selected) {
                            "Friction enabled for ${app.label}"
                        } else {
                            "Friction disabled for ${app.label}"
                        }
                    }
                )
            }

            if (selected) {
                val limitReached = limitMinutes > 0 && usedMs >= limitMinutes * 60_000L
                val progressFraction = if (limitMinutes > 0) {
                    (usedMs.toFloat() / (limitMinutes * 60_000f)).coerceIn(0f, 1f)
                } else {
                    0f
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = if (limitMinutes > 0) {
                                "Used today: ${formatDurationShort(usedMs)} / ${formatLimitLabel(limitMinutes)}"
                            } else {
                                "Always ask on launch (0m limit)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (limitReached) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (limitMinutes > 0) {
                            LinearProgressIndicator(
                                progress = { progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = when {
                                    progressFraction >= 1f -> MaterialTheme.colorScheme.error
                                    progressFraction >= 0.75f -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.dimColors.readyGreen
                                },
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                strokeCap = StrokeCap.Round,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (limitReached) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                                } else if (limitMinutes > 0) {
                                    dim.warningContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
                                }
                            )
                            .border(
                                width = 1.dp,
                                color = if (limitReached) {
                                    MaterialTheme.colorScheme.error.copy(alpha = 0.50f)
                                } else if (limitMinutes > 0) {
                                    dim.warningBorder
                                } else {
                                    dim.cardBorderSubtle
                                },
                                shape = RoundedCornerShape(50)
                            )
                            .clickable(role = Role.Button, onClick = onOpenLimitPicker)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = if (limitReached) MaterialTheme.colorScheme.error else MaterialTheme.dimColors.accentGoldBright,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (limitMinutes > 0) "${formatLimitLabel(limitMinutes)}/day" else "Set Limit",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (limitReached) MaterialTheme.colorScheme.error else MaterialTheme.dimColors.accentGoldBright,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GoldSelectPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
    }
    val borderColor = if (selected) {
        MaterialTheme.dimColors.accentGoldBright.copy(alpha = 0.65f)
    } else {
        Color.White.copy(alpha = 0.14f)
    }
    val contentColor = if (selected) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = Modifier
            .clip(shape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.dimColors.accentGoldBright,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1
        )
    }
}


@Composable
private fun FocusScheduleCard(
    settings: DictationSettings,
    onSetFocusSchedule: (Boolean, Int, Int, Int) -> Unit,
) {
    val dim = MaterialTheme.dimColors
    val nowHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val activeNow =
        settings.focusScheduleEnabled &&
            FocusScheduleHelper.isWithinWindow(
                nowHour,
                settings.focusScheduleStartHour,
                settings.focusScheduleEndHour,
            )
    val effectiveWait = FocusScheduleHelper.effectiveWaitSeconds(settings, nowHour)
    val presets =
        listOf(
            Triple("Sleep (10 PM–7 AM)", 22, 7),
            Triple("Study (9 AM–1 PM)", 9, 13),
            Triple("Evening (6 PM–10 PM)", 18, 22),
        )
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        highlighted = activeNow,
        highlightColor = dim.accentGold,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Scheduled Focus Hours",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (activeNow) {
                            StatusPill(
                                text = "ACTIVE · ${effectiveWait}s",
                                accentColor = dim.accentGoldBright,
                                containerColor = dim.accentGold.copy(alpha = 0.16f),
                                borderColor = dim.accentGold.copy(alpha = 0.5f),
                            )
                        }
                    }
                    Text(
                        text =
                            if (settings.focusScheduleEnabled) {
                                "${FocusScheduleHelper.formatHour(settings.focusScheduleStartHour)} – ${FocusScheduleHelper.formatHour(settings.focusScheduleEndHour)} · +${settings.focusScheduleExtraWaitSeconds}s extra pause"
                            } else {
                                "Automatically add extra pause seconds during Study or Sleep hours"
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.focusScheduleEnabled,
                    onCheckedChange = { enabled ->
                        onSetFocusSchedule(
                            enabled,
                            settings.focusScheduleStartHour,
                            settings.focusScheduleEndHour,
                            settings.focusScheduleExtraWaitSeconds,
                        )
                    },
                )
            }

            if (settings.focusScheduleEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { (label, startH, endH) ->
                        val selected =
                            settings.focusScheduleStartHour == startH &&
                                settings.focusScheduleEndHour == endH
                        Box(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) dim.accentGold.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) dim.accentGold else dim.cardBorderSubtle,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .clickable {
                                        onSetFocusSchedule(
                                            true,
                                            startH,
                                            endH,
                                            settings.focusScheduleExtraWaitSeconds,
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) dim.accentGoldBright else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Extra pause:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    listOf(5, 10, 15, 20).forEach { extra ->
                        val selected = settings.focusScheduleExtraWaitSeconds == extra
                        Box(
                            modifier =
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) dim.accentGold.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) dim.accentGold else dim.cardBorderSubtle,
                                        RoundedCornerShape(10.dp),
                                    )
                                    .clickable {
                                        onSetFocusSchedule(
                                            true,
                                            settings.focusScheduleStartHour,
                                            settings.focusScheduleEndHour,
                                            extra,
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "+${extra}s",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) dim.accentGoldBright else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}
