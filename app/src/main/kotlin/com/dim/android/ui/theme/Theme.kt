package com.dim.android.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.dim.android.data.AppThemeMode

@Immutable
data class DimSemanticColors(
  val themeMode: AppThemeMode,
  val isGlass: Boolean,
  val isLight: Boolean,
  val isAmoled: Boolean,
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

private val AmoledDarkSemanticColors =
  DimSemanticColors(
    themeMode = AppThemeMode.AMOLED_DARK,
    isGlass = false,
    isLight = false,
    isAmoled = true,
    accentGold = AmoledPrimary,
    accentGoldBright = GoldenEggBright,
    readyGreen = EmeraldReadyDark,
    readyContainer = Color(0x1F34D399),
    readyBorder = Color(0x4734D399),
    warningAmber = GoldenEggBright,
    warningContainer = Color(0x1FF5B731),
    warningBorder = Color(0x47F5B731),
    cardBorderSubtle = Color(0xFF1F242F),
  )

private val LightSemanticColors =
  DimSemanticColors(
    themeMode = AppThemeMode.LIGHT,
    isGlass = false,
    isLight = true,
    isAmoled = false,
    accentGold = LightGoldPrimary,
    accentGoldBright = LightGoldAccent,
    readyGreen = EmeraldReadyLight,
    readyContainer = Color(0xFFE4F6EE),
    readyBorder = Color(0xFFA2DFC6),
    warningAmber = LightGoldAccent,
    warningContainer = Color(0xFFFFF3D6),
    warningBorder = Color(0xFFEFCF86),
    cardBorderSubtle = Color(0xFFE3E7EF),
  )

private val ClassicGlassSemanticColors =
  DimSemanticColors(
    themeMode = AppThemeMode.CLASSIC_GLASS,
    isGlass = true,
    isLight = false,
    isAmoled = false,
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

val LocalDimColors = staticCompositionLocalOf { AmoledDarkSemanticColors }

val MaterialTheme.dimColors: DimSemanticColors
  @Composable
  @ReadOnlyComposable
  get() = LocalDimColors.current

private val AmoledDarkColorScheme =
  darkColorScheme(
    primary = AmoledPrimary,
    onPrimary = AmoledOnPrimary,
    primaryContainer = AmoledPrimaryContainer,
    onPrimaryContainer = AmoledOnPrimaryContainer,
    secondary = AmoledSecondary,
    onSecondary = Color(0xFF0A1930),
    secondaryContainer = AmoledSecondaryContainer,
    onSecondaryContainer = AmoledOnSecondaryContainer,
    tertiary = AmoledTertiary,
    onTertiary = Color(0xFF042622),
    tertiaryContainer = AmoledTertiaryContainer,
    onTertiaryContainer = AmoledOnTertiaryContainer,
    background = AmoledBlack,
    onBackground = AmoledOnSurface,
    surface = AmoledSurface,
    onSurface = AmoledOnSurface,
    surfaceVariant = AmoledSurfaceVariant,
    onSurfaceVariant = AmoledOnSurfaceVariant,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = AmoledSurfaceLow,
    surfaceContainer = AmoledSurfaceContainer,
    surfaceContainerHigh = AmoledSurfaceHigh,
    surfaceContainerHighest = AmoledSurfaceHighest,
    outline = AmoledOutline,
    outlineVariant = AmoledOutlineVariant,
    error = CoralErrorDark,
    onError = Color(0xFF2E040B),
    errorContainer = CoralErrorContainerDark,
    onErrorContainer = CoralOnErrorContainerDark,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = LightGoldPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    background = LightCanvas,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceLowest,
    surfaceContainerLow = LightSurfaceLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceHigh,
    surfaceContainerHighest = LightSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = CoralErrorLight,
    onError = Color.White,
    errorContainer = CoralErrorContainerLight,
    onErrorContainer = CoralOnErrorContainerLight,
  )

private val ClassicGlassColorScheme =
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
  themeMode: AppThemeMode = AppThemeMode.AMOLED_DARK,
  content: @Composable () -> Unit,
) {
  val semanticColors =
    when (themeMode) {
      AppThemeMode.AMOLED_DARK -> AmoledDarkSemanticColors
      AppThemeMode.LIGHT -> LightSemanticColors
      AppThemeMode.CLASSIC_GLASS -> ClassicGlassSemanticColors
    }
  val colorScheme =
    when (themeMode) {
      AppThemeMode.AMOLED_DARK -> AmoledDarkColorScheme
      AppThemeMode.LIGHT -> LightColorScheme
      AppThemeMode.CLASSIC_GLASS -> ClassicGlassColorScheme
    }

  CompositionLocalProvider(
    LocalDimColors provides semanticColors,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      shapes = DimShapes,
      content = content,
    )
  }
}
