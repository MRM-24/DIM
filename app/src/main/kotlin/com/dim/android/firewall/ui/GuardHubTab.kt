package com.dim.android.firewall.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dim.android.data.DictationSettings
import com.dim.android.data.FrictionResetCycle
import com.dim.android.data.FrictionWellbeingState
import com.dim.android.firewall.model.AppFilter
import com.dim.android.ui.theme.EmeraldReadyDark
import com.dim.android.ui.theme.GlassOnSurface
import com.dim.android.ui.theme.GlassOnSurfaceVariant
import com.dim.android.ui.theme.GlassSurfaceHigh
import com.dim.android.ui.theme.GlassSurfaceHighest
import com.dim.android.ui.theme.GoldenEggAmber
import com.dim.android.ui.theme.GoldenEggBright
import com.dim.android.ui.theme.dimColors

internal const val SEGMENT_NET_FIREWALL = 0
internal const val SEGMENT_APP_FRICTION = 1

@Composable
fun GuardHubTab(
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
    onSetTimedBlock: (String, Boolean, Boolean, Int) -> Unit,
    onSetBulkTimedUnlock: (Int) -> Unit,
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
    initialSegment: Int = SEGMENT_NET_FIREWALL,
) {
    var selectedSegment by rememberSaveable(initialSegment) { mutableIntStateOf(initialSegment) }
    val layoutDirection = LocalLayoutDirection.current
    val startPad = contentPadding.calculateStartPadding(layoutDirection)
    val endPad = contentPadding.calculateEndPadding(layoutDirection)
    val topPad = contentPadding.calculateTopPadding()
    val bottomPad = contentPadding.calculateBottomPadding()

    val childContentPadding = remember(startPad, endPad, bottomPad) {
        PaddingValues(
            start = startPad,
            end = endPad,
            top = 2.dp,
            bottom = bottomPad
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        GuardHubSegmentedBar(
            selectedSegment = selectedSegment,
            firewallActive = uiState.isFirewallActive,
            firewallCount = uiState.activeNetworkBlockedCount,
            frictionActive = settings.frictionEnabled,
            frictionCount = settings.frictionTargetApps.size,
            onSelectSegment = { selectedSegment = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPad, end = endPad, top = topPad, bottom = 10.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Crossfade(
                targetState = selectedSegment,
                animationSpec = tween(durationMillis = 160),
                label = "guard_hub_segment"
            ) { segment ->
                if (segment == SEGMENT_NET_FIREWALL) {
                    GuardTab(
                        uiState = uiState,
                        contentPadding = childContentPadding,
                        onToggleMasterFirewall = onToggleMasterFirewall,
                        onToggleWifiRule = onToggleWifiRule,
                        onToggleMobileRule = onToggleMobileRule,
                        onSearchQueryChanged = onSearchQueryChanged,
                        onFilterSelected = onFilterSelected,
                        onToggleShowSystemApps = onToggleShowSystemApps,
                        onToggleAutoStartOnBoot = onToggleAutoStartOnBoot,
                        onAllowAll = onAllowAll,
                        onResetRules = onResetRules,
                        onRefreshApps = onRefreshApps,
                        onRequestBatteryExemption = onRequestBatteryExemption,
                        onOpenBackgroundSettings = onOpenBackgroundSettings,
                        onDismissBackgroundCard = onDismissBackgroundCard,
                        onShowBackgroundCard = onShowBackgroundCard,
                        onSetTimedBlock = onSetTimedBlock,
                        onSetBulkTimedUnlock = onSetBulkTimedUnlock,
                        onShowMessage = onShowMessage,
                    )
                } else {
                    MindfulFrictionTab(
                        uiState = uiState,
                        settings = settings,
                        wellbeingState = wellbeingState,
                        accessibilityReady = accessibilityReady,
                        usageAccessGranted = usageAccessGranted,
                        dailyAppUsageMs = dailyAppUsageMs,
                        frictionBlockedCount = frictionBlockedCount,
                        frictionProceededCount = frictionProceededCount,
                        isRefreshingPrompts = isRefreshingPrompts,
                        contentPadding = childContentPadding,
                        onToggleFrictionEnabled = onToggleFrictionEnabled,
                        onToggleFrictionApp = onToggleFrictionApp,
                        onSelectCommonDistractingApps = onSelectCommonDistractingApps,
                        onClearFrictionApps = onClearFrictionApps,
                        onSetFrictionWaitSeconds = onSetFrictionWaitSeconds,
                        onSetFocusSchedule = onSetFocusSchedule,
                        onSetFrictionCooldownMinutes = onSetFrictionCooldownMinutes,
                        onAddFrictionPrompt = onAddFrictionPrompt,
                        onRemoveFrictionPrompt = onRemoveFrictionPrompt,
                        onResetFrictionPrompts = onResetFrictionPrompts,
                        onRefreshFrictionPromptsAi = onRefreshFrictionPromptsAi,
                        onSetFrictionResetCycle = onSetFrictionResetCycle,
                        onResetFrictionWellbeingStats = onResetFrictionWellbeingStats,
                        onSetFrictionAppDailyLimit = onSetFrictionAppDailyLimit,
                        onSetBulkFrictionDailyLimit = onSetBulkFrictionDailyLimit,
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onOpenUsageAccessSettings = onOpenUsageAccessSettings,
                        onShowMessage = onShowMessage,
                    )
                }
            }
        }
    }
}

@Composable
private fun GuardHubSegmentedBar(
    selectedSegment: Int,
    firewallActive: Boolean,
    firewallCount: Int,
    frictionActive: Boolean,
    frictionCount: Int,
    onSelectSegment: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val dim = MaterialTheme.dimColors
    val barShape = RoundedCornerShape(20.dp)

    Row(
        modifier = modifier
            .clip(barShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f))
            .border(width = 1.dp, color = dim.cardBorderSubtle, shape = barShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GuardSegmentPill(
            label = "Net Firewall",
            icon = Icons.Rounded.Shield,
            selected = selectedSegment == SEGMENT_NET_FIREWALL,
            badgeCount = firewallCount,
            isActive = firewallActive,
            onClick = { onSelectSegment(SEGMENT_NET_FIREWALL) },
            modifier = Modifier.weight(1f)
        )
        GuardSegmentPill(
            label = "App Friction",
            icon = Icons.Rounded.HourglassTop,
            selected = selectedSegment == SEGMENT_APP_FRICTION,
            badgeCount = frictionCount,
            isActive = frictionActive,
            onClick = { onSelectSegment(SEGMENT_APP_FRICTION) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun GuardSegmentPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(16.dp)
    val bgColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent,
        animationSpec = tween(durationMillis = 160),
        label = "guard_seg_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.dimColors.accentGoldBright.copy(alpha = 0.55f) else Color.Transparent,
        animationSpec = tween(durationMillis = 160),
        label = "guard_seg_border"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.dimColors.accentGoldBright else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(durationMillis = 160),
        label = "guard_seg_fg"
    )

    Row(
        modifier = modifier
            .clip(pillShape)
            .background(bgColor)
            .border(width = 1.dp, color = borderColor, shape = pillShape)
            .clickable(
                role = Role.Tab,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        if (badgeCount > 0 || isActive) {
            val badgeBg = when {
                isActive -> MaterialTheme.dimColors.readyGreen.copy(alpha = 0.20f)
                selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.85f)
            }
            val badgeFg = when {
                isActive -> MaterialTheme.dimColors.readyGreen
                selected -> MaterialTheme.dimColors.accentGoldBright
                else -> MaterialTheme.colorScheme.onSurface
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(badgeBg)
                    .padding(horizontal = 6.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (badgeCount > 0) "$badgeCount" else "ON",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
