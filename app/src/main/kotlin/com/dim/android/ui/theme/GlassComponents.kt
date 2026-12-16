package com.dim.android.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dim.android.R

// Pre-allocated brushes for buttery 60/120fps scrolling inside LazyColumn
private val GlassCardNormalBg =
  Brush.verticalGradient(
    colors = listOf(Color(0xC2181E2E), Color(0xA6111522)),
  )
private val GlassCardBorderNormal =
  Brush.linearGradient(
    colors = listOf(Color(0x38FFFFFF), Color(0x14FFFFFF), Color(0x2293B4E8)),
  )

private val GlassRowNormalBg =
  Brush.verticalGradient(
    colors = listOf(Color(0xA6151B29), Color(0x90101420)),
  )
private val GlassRowSelectedBg =
  Brush.verticalGradient(
    colors = listOf(Color(0x2EE5A92A), Color(0x1CF7B731)),
  )
private val GlassRowNormalBorder =
  Brush.linearGradient(
    colors = listOf(Color(0x28FFFFFF), Color(0x0DFFFFFF), Color(0x1893B4E8)),
  )
private val GlassRowSelectedBorder =
  Brush.linearGradient(
    colors = listOf(Color(0x88FFD166), Color(0x3DF7B731), Color(0x55FFD166)),
  )

private val GlassTopBarBg =
  Brush.verticalGradient(
    colors = listOf(Color(0xE8090A0F), Color(0xD20C0F18)),
  )
private val GlassNavBg =
  Brush.verticalGradient(
    colors = listOf(Color(0xED192031), Color(0xF5101420)),
  )
private val GlassNavBorder =
  Brush.linearGradient(
    colors = listOf(Color(0x42FFFFFF), Color(0x36F7B731), Color(0x1E93B4E8)),
  )
private val GlassDialogBg =
  Brush.verticalGradient(
    colors = listOf(Color(0xFA141927), Color(0xFA0E121D)),
  )

/**
 * Full-screen edge-to-edge Modern Glass backdrop.
 * Uses cached Canvas/Brush gradients (zero heavy blur lag) for 60/120fps scrolling.
 */
@Composable
fun DimBackdrop(
  modifier: Modifier = Modifier,
  content: @Composable BoxScope.() -> Unit,
) {
  val isGlass = MaterialTheme.dimColors.isGlass
  val classicBg = MaterialTheme.colorScheme.background

  val bgModifier =
    if (isGlass) {
      Modifier.drawWithCache {
        val baseVertical =
          Brush.verticalGradient(
            colors = listOf(ObsidianTop, ObsidianMid, ObsidianBottom),
          )
        val goldTopGlow =
          Brush.radialGradient(
            colors = listOf(Color(0x2CF7B731), Color(0x10FFD166), Color.Transparent),
            center = Offset(size.width * 0.86f, size.height * 0.08f),
            radius = size.minDimension * 0.92f,
          )
        onDrawBehind {
          drawRect(brush = baseVertical)
          drawRect(brush = goldTopGlow)
        }
      }
    } else {
      Modifier.background(classicBg)
    }

  Box(modifier = modifier.fillMaxSize().then(bgModifier), content = content)
}

/**
 * Flagship Modern Glass card container with translucent surface and luminous 1.dp gradient hairline border.
 */
@Composable
fun GlassCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 16.dp,
  highlighted: Boolean = false,
  highlightColor: Color = MaterialTheme.dimColors.accentGold,
  contentPadding: PaddingValues = PaddingValues(16.dp),
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val isGlass = MaterialTheme.dimColors.isGlass
  val shape = RoundedCornerShape(cornerRadius)

  if (isGlass) {
    val bgBrush =
      remember(highlighted, highlightColor) {
        if (!highlighted) {
          GlassCardNormalBg
        } else {
          Brush.verticalGradient(
            colors =
              listOf(
                Color(0xCC161C2B),
                highlightColor.copy(alpha = 0.14f),
              ),
          )
        }
      }
    val borderBrush =
      remember(highlighted, highlightColor) {
        if (!highlighted) {
          GlassCardBorderNormal
        } else {
          Brush.linearGradient(
            colors =
              listOf(
                highlightColor.copy(alpha = 0.65f),
                Color.White.copy(alpha = 0.20f),
                highlightColor.copy(alpha = 0.28f),
              ),
          )
        }
      }
    val clickModifier =
      if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Column(
      modifier =
        modifier
          .fillMaxWidth()
          .clip(shape)
          .background(brush = bgBrush, shape = shape)
          .border(width = 1.dp, brush = borderBrush, shape = shape)
          .then(clickModifier)
          .padding(contentPadding),
      content = content,
    )
  } else {
    val dim = MaterialTheme.dimColors
    val containerColor =
      when {
        highlighted && dim.isLight -> highlightColor.copy(alpha = 0.08f)
        highlighted -> MaterialTheme.colorScheme.surfaceContainerLow
        dim.isLight -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surfaceContainerLow
      }
    val borderStroke =
      if (highlighted) {
        BorderStroke(1.dp, highlightColor.copy(alpha = if (dim.isLight) 0.42f else 0.48f))
      } else {
        null
      }
    val clickModifier =
      if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Surface(
      modifier = modifier.fillMaxWidth().clip(shape).then(clickModifier),
      shape = shape,
      color = containerColor,
      border = borderStroke,
      shadowElevation = 0.dp,
      tonalElevation = 0.dp,
    ) {
      Column(modifier = Modifier.padding(contentPadding), content = content)
    }
  }
}

/**
 * Lightweight glass/classic row card specifically optimized for long LazyColumns
 * using pre-allocated brushes so scrolling remains 60/120fps smooth.
 */
@Composable
fun GlassRowContainer(
  modifier: Modifier = Modifier,
  selected: Boolean = false,
  cornerRadius: Dp = 16.dp,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val isGlass = MaterialTheme.dimColors.isGlass
  val shape = RoundedCornerShape(cornerRadius)
  val clickModifier =
    if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

  if (isGlass) {
    val bgBrush = if (selected) GlassRowSelectedBg else GlassRowNormalBg
    val borderBrush = if (selected) GlassRowSelectedBorder else GlassRowNormalBorder
    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .clip(shape)
          .background(brush = bgBrush, shape = shape)
          .border(width = 1.dp, brush = borderBrush, shape = shape)
          .then(clickModifier),
      content = content,
    )
  } else {
    val dim = MaterialTheme.dimColors
    val containerColor =
      when {
        selected && dim.isLight -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.40f)
        dim.isLight -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.surfaceContainerLow
      }
    val rowBorder =
      if (selected) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (dim.isLight) 0.50f else 0.55f))
      } else {
        null
      }
    Surface(
      modifier = modifier.fillMaxWidth().clip(shape).then(clickModifier),
      shape = shape,
      color = containerColor,
      border = rowBorder,
      shadowElevation = 0.dp,
      tonalElevation = 0.dp,
    ) {
      Box(content = content)
    }
  }
}

/**
 * Shared container for modal dialogs (AppFilterDialog, API Key Dialog, Rules Confirmation).
 */
@Composable
fun GlassDialogSurface(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 24.dp,
  content: @Composable () -> Unit,
) {
  val isGlass = MaterialTheme.dimColors.isGlass
  val shape = RoundedCornerShape(cornerRadius)
  if (isGlass) {
    Box(
      modifier =
        modifier
          .shadow(elevation = 24.dp, shape = shape, clip = false)
          .clip(shape)
          .background(brush = GlassDialogBg, shape = shape)
          .border(width = 1.dp, brush = GlassCardBorderNormal, shape = shape),
    ) {
      content()
    }
  } else {
    Surface(
      modifier = modifier,
      shape = shape,
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      tonalElevation = 2.dp,
      shadowElevation = 10.dp,
      content = content,
    )
  }
}

/**
 * Branded flagship header displaying the golden-egg R.drawable.brand_logo and live Guard + Dictation pills.
 */
@Composable
fun BrandedTopBar(
  providerShortLabel: String,
  isDictationReady: Boolean,
  isFirewallActive: Boolean,
  activeBlockedCount: Int,
  onDictationStatusClick: () -> Unit,
  onGuardStatusClick: () -> Unit,
  modifier: Modifier = Modifier,
  onHelpClick: (() -> Unit)? = null,
  isSettingsOpen: Boolean = false,
  onSettingsClick: (() -> Unit)? = null,
) {
  val dim = MaterialTheme.dimColors
  val barModifier =
    if (dim.isGlass) {
      Modifier.background(GlassTopBarBg)
    } else {
      Modifier.background(MaterialTheme.colorScheme.background)
    }

  Column(modifier = modifier.fillMaxWidth().then(barModifier).statusBarsPadding()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f).padding(end = 6.dp),
      ) {
        Image(
          painter = painterResource(id = R.drawable.brand_logo),
          contentDescription = "DIM logo",
          contentScale = ContentScale.Fit,
          modifier = Modifier.size(34.dp),
        )
        Text(
          text = "DIM",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        if (onHelpClick != null) {
          Box(
            modifier =
              Modifier
                .size(38.dp)
                .clip(CircleShape)
                .clickable(
                  role = Role.Button,
                  onClick = onHelpClick,
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
              contentDescription = "Help and FAQ",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        if (onSettingsClick != null) {
          Box(
            modifier =
              Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                  if (isSettingsOpen) MaterialTheme.colorScheme.primaryContainer
                  else Color.Transparent,
                )
                .clickable(
                  role = Role.Button,
                  onClick = onSettingsClick,
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = "Settings",
              tint =
                if (isSettingsOpen) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        StatusPill(
          text =
            if (isFirewallActive && activeBlockedCount > 0) "Guard · $activeBlockedCount"
            else "Guard",
          accentColor =
            if (isFirewallActive) dim.readyGreen
            else MaterialTheme.colorScheme.onSurfaceVariant,
          containerColor =
            if (isFirewallActive) dim.readyContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
          borderColor = if (isFirewallActive) dim.readyBorder else dim.cardBorderSubtle,
          icon = Icons.Rounded.Shield,
          onClick = onGuardStatusClick,
        )
        StatusPill(
          text = providerShortLabel,
          accentColor = if (isDictationReady) dim.readyGreen else dim.warningAmber,
          containerColor = if (isDictationReady) dim.readyContainer else dim.warningContainer,
          borderColor = if (isDictationReady) dim.readyBorder else dim.warningBorder,
          icon = Icons.Rounded.GraphicEq,
          onClick = onDictationStatusClick,
        )
      }
    }

    if (dim.isGlass) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(0.75.dp)
            .background(Color.White.copy(alpha = 0.08f)),
      )
    }
  }
}

private data class NavTabItem(
  val index: Int,
  val label: String,
  val icon: ImageVector,
)

private val NavTabs =
  listOf(
    NavTabItem(0, "Voice", Icons.Rounded.Mic),
    NavTabItem(1, "Guard", Icons.Rounded.Shield),
    NavTabItem(2, "Market", Icons.Rounded.Storefront),
    NavTabItem(3, "News", Icons.Rounded.Newspaper),
    NavTabItem(4, "Radar", Icons.Rounded.Explore),
  )

/**
 * Floating frosted pill NavigationBar for Modern Glass 6-tab navigation.
 */
@Composable
fun FloatingGlassNavigationBar(
  selectedTab: Int,
  onSelectTab: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val dim = MaterialTheme.dimColors

  if (dim.isGlass) {
    val pillShape = RoundedCornerShape(28.dp)
    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 12.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .shadow(elevation = 18.dp, shape = pillShape, clip = false)
            .clip(pillShape)
            .background(brush = GlassNavBg, shape = pillShape)
            .border(width = 1.dp, brush = GlassNavBorder, shape = pillShape)
            .padding(horizontal = 5.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        NavTabs.forEach { tab ->
          val selected = selectedTab == tab.index
          val indicatorColor by
            animateColorAsState(
              targetValue = if (selected) GoldenEggAmber.copy(alpha = 0.20f) else Color.Transparent,
              animationSpec = tween(durationMillis = 180),
              label = "nav_indicator_${tab.index}",
            )
          val contentColor by
            animateColorAsState(
              targetValue = if (selected) GoldenEggBright else MaterialTheme.colorScheme.onSurfaceVariant,
              animationSpec = tween(durationMillis = 180),
              label = "nav_content_${tab.index}",
            )
          val indicatorBorderColor =
            if (selected) GoldenEggAmber.copy(alpha = 0.45f) else Color.Transparent

          Box(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(22.dp))
                .background(indicatorColor)
                .border(width = 1.dp, color = indicatorBorderColor, shape = RoundedCornerShape(22.dp))
                .clickable(
                  role = Role.Tab,
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { onSelectTab(tab.index) },
                )
                .padding(vertical = 7.dp, horizontal = 1.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = contentColor,
                modifier = Modifier.size(19.dp),
              )
              Text(
                text = tab.label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    }
  } else {
    // Native Material 3 Docked Bottom Navigation Bar (AMOLED Dark & Light)
    val barBg =
      if (dim.isLight) MaterialTheme.colorScheme.surface
      else Color(0xFF0A0C10)
    Column(
      modifier = modifier.fillMaxWidth().background(barBg).navigationBarsPadding(),
    ) {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(0.6.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)),
      )
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        NavTabs.forEach { tab ->
          val selected = selectedTab == tab.index
          val pillColor by
            animateColorAsState(
              targetValue =
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else Color.Transparent,
              animationSpec = tween(durationMillis = 160),
              label = "m3_nav_pill_${tab.index}",
            )
          val iconTint by
            animateColorAsState(
              targetValue =
                if (selected) {
                  if (dim.isLight) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              animationSpec = tween(durationMillis = 160),
              label = "m3_nav_icon_${tab.index}",
            )
          val labelColor by
            animateColorAsState(
              targetValue =
                if (selected) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
              animationSpec = tween(durationMillis = 160),
              label = "m3_nav_label_${tab.index}",
            )

          Column(
            modifier =
              Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                  role = Role.Tab,
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                  onClick = { onSelectTab(tab.index) },
                )
                .padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .width(44.dp)
                  .height(28.dp)
                  .clip(CircleShape)
                  .background(pillColor),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = tab.icon,
                contentDescription = tab.label,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
              )
            }
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelSmall,
              fontSize = 10.sp,
              lineHeight = 13.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              color = labelColor,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
fun StatusPill(
  text: String,
  accentColor: Color,
  containerColor: Color,
  borderColor: Color,
  modifier: Modifier = Modifier,
  showDot: Boolean = false,
  icon: ImageVector? = null,
  onClick: (() -> Unit)? = null,
) {
  val shape = RoundedCornerShape(50)
  val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
  Row(
    modifier =
      modifier
        .clip(shape)
        .background(containerColor)
        .border(width = 1.dp, color = borderColor, shape = shape)
        .then(clickMod)
        .padding(horizontal = 8.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    if (showDot && icon == null) {
      Icon(
        imageVector = Icons.Rounded.Check,
        contentDescription = null,
        tint = accentColor,
        modifier = Modifier.size(12.dp),
      )
    }
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accentColor,
        modifier = Modifier.size(13.dp),
      )
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.SemiBold,
      color = accentColor,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun SetupStatusChip(
  label: String,
  ready: Boolean,
  onClick: () -> Unit,
) {
  val dim = MaterialTheme.dimColors
  val shape = RoundedCornerShape(14.dp)
  val containerColor =
    if (ready) dim.readyContainer
    else if (dim.isGlass) Color(0x881F2638) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
  val borderColor =
    if (ready) dim.readyBorder
    else if (dim.isGlass) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outlineVariant
  val contentColor =
    if (ready) dim.readyGreen else MaterialTheme.colorScheme.onSurface

  Row(
    modifier =
      Modifier
        .clip(shape)
        .background(containerColor)
        .border(width = 1.dp, color = borderColor, shape = shape)
        .clickable(onClick = onClick)
        .padding(horizontal = 11.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Icon(
      imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
      contentDescription = null,
      tint = if (ready) dim.readyGreen else dim.warningAmber,
      modifier = Modifier.size(15.dp),
    )
    Text(
      text = if (ready) label else "Set $label",
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (ready) FontWeight.SemiBold else FontWeight.Medium,
      color = contentColor,
    )
  }
}

/**
 * Primary Quick Mic Test CTA with a live pulsing glow ring while recording/muted.
 * Infinite animation only runs when [isActive] is true to preserve idle battery & 120fps.
 */
@Composable
fun PulsingMicTestButton(
  isActive: Boolean,
  isMuted: Boolean,
  isFinalizing: Boolean,
  audioLevel: Float,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val dim = MaterialTheme.dimColors
  val ringColor =
    when {
      isMuted -> dim.warningAmber
      dim.isGlass -> GoldenEggBright
      else -> MaterialTheme.colorScheme.tertiary
    }

  val smoothedLevel by
    animateFloatAsState(
      targetValue = if (isActive && !isMuted) audioLevel.coerceIn(0f, 1f) else 0f,
      animationSpec = tween(durationMillis = 120),
      label = "mic_audio_level",
    )

  val pulseProgress =
    if (isActive) {
      val transition = rememberInfiniteTransition(label = "mic_pulse")
      val anim by
        transition.animateFloat(
          initialValue = 0f,
          targetValue = 1f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = 1350, easing = FastOutSlowInEasing),
              repeatMode = RepeatMode.Restart,
            ),
          label = "mic_pulse_ring",
        )
      anim
    } else {
      0f
    }

  val ringModifier =
    if (isActive) {
      Modifier.drawBehind {
        val baseRadius = size.minDimension * 0.5f
        val maxExpand = 14.dp.toPx() + (smoothedLevel * 10.dp.toPx())
        val r1 = baseRadius + (pulseProgress * maxExpand)
        val a1 = (1f - pulseProgress) * (if (isMuted) 0.28f else 0.45f)
        drawRoundRect(
          color = ringColor.copy(alpha = a1),
          topLeft = Offset(-(r1 - baseRadius), -(r1 - baseRadius)),
          size =
            Size(
              size.width + (r1 - baseRadius) * 2f,
              size.height + (r1 - baseRadius) * 2f,
            ),
          cornerRadius = CornerRadius(32.dp.toPx(), 32.dp.toPx()),
        )
        val innerPad = 4.dp.toPx() + (smoothedLevel * 4.dp.toPx())
        drawRoundRect(
          color = ringColor.copy(alpha = if (isMuted) 0.16f else 0.24f),
          topLeft = Offset(-innerPad, -innerPad),
          size =
            Size(
              size.width + innerPad * 2f,
              size.height + innerPad * 2f,
            ),
          cornerRadius = CornerRadius(26.dp.toPx(), 26.dp.toPx()),
        )
      }
    } else {
      Modifier
    }

  val containerColor =
    when {
      isActive && !isMuted && dim.isGlass -> dim.readyGreen
      isActive && isMuted -> dim.warningAmber
      isActive -> MaterialTheme.colorScheme.tertiary
      else -> MaterialTheme.colorScheme.primary
    }
  val contentColor =
    when {
      isActive && !isMuted && dim.isGlass -> Color(0xFF042218)
      isActive && isMuted -> Color(0xFF1E1400)
      isActive -> MaterialTheme.colorScheme.onTertiary
      else -> MaterialTheme.colorScheme.onPrimary
    }

  Box(
    modifier = modifier.then(ringModifier),
    contentAlignment = Alignment.Center,
  ) {
    Button(
      onClick = onClick,
      enabled = !isFinalizing,
      shape = RoundedCornerShape(22.dp),
      contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = containerColor,
          contentColor = contentColor,
        ),
    ) {
      if (isFinalizing) {
        CircularProgressIndicator(
          modifier = Modifier.size(16.dp),
          strokeWidth = 2.dp,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(8.dp))
        Text("Finalizing...", fontWeight = FontWeight.SemiBold)
      } else {
        Icon(
          imageVector = if (isActive) Icons.Rounded.Check else Icons.Rounded.Mic,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(7.dp))
        Text(
          text = if (isActive) "Done" else "Test Mic",
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}
