package com.dim.android.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class DimSemanticColors(
  val isGlass: Boolean,
  val accentGold: Color,
  val accentGoldBright: Color,
  val readyGreen: Color,
  val readyContainer: Color,
  val readyBorder: Color,
  val warningAmber: Color,
  val warningContainer: Color,
  val warningBorder: Color,
  val cardBorderSubtle: Color,
)

private val ModernGlassSemanticColors =
  DimSemanticColors(
    isGlass = true,
    accentGold = GoldenEggAmber,
    accentGoldBright = GoldenEggBright,
    readyGreen = EmeraldReadyDark,
    readyContainer = Color(0x2434D399),
    readyBorder = Color(0x5534D399),
    warningAmber = GoldenEggBright,
    warningContainer = Color(0x22F7B731),
    warningBorder = Color(0x52F7B731),
    cardBorderSubtle = Color(0x24FFFFFF),
  )

val LocalDimColors = staticCompositionLocalOf { ModernGlassSemanticColors }

val MaterialTheme.dimColors: DimSemanticColors
  @Composable
  @ReadOnlyComposable
  get() = LocalDimColors.current

private val ModernGlassColorScheme =
  darkColorScheme(
    primary = GoldenEggAmber,
    onPrimary = Color(0xFF1D1300),
    primaryContainer = Color(0xFF3C2B0A),
    onPrimaryContainer = Color(0xFFFFE5A3),
    secondary = GlassSecondary,
    onSecondary = Color(0xFF0A1930),
    secondaryContainer = GlassSecondaryContainer,
    onSecondaryContainer = GlassOnSecondaryContainer,
    tertiary = GlassTertiary,
    onTertiary = Color(0xFF042622),
    tertiaryContainer = GlassTertiaryContainer,
    onTertiaryContainer = GlassOnTertiaryContainer,
    background = ObsidianTop,
    onBackground = GlassOnSurface,
    surface = GlassSurface,
    onSurface = GlassOnSurface,
    surfaceVariant = GlassSurfaceVariant,
    onSurfaceVariant = GlassOnSurfaceVariant,
    surfaceContainerLowest = GlassSurfaceLowest,
    surfaceContainerLow = GlassSurfaceLow,
    surfaceContainer = GlassSurfaceContainer,
    surfaceContainerHigh = GlassSurfaceHigh,
    surfaceContainerHighest = GlassSurfaceHighest,
    outline = GlassOutline,
    outlineVariant = GlassOutlineVariant,
    error = CoralErrorDark,
    onError = Color(0xFF2E040B),
    errorContainer = CoralErrorContainerDark,
    onErrorContainer = CoralOnErrorContainerDark,
  )

private val DimShapes =
  Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
  )

@Composable
fun DimTheme(
  content: @Composable () -> Unit,
) {
  CompositionLocalProvider(
    LocalDimColors provides ModernGlassSemanticColors,
  ) {
    MaterialTheme(
      colorScheme = ModernGlassColorScheme,
      typography = Typography,
      shapes = DimShapes,
      content = content,
    )
  }
}
