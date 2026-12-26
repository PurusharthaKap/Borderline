package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class ThresholdExtendedColors(
    val passAccent: Color,
    val passContainer: Color,
    val onPassContainer: Color,
    val waitAccent: Color,
    val waitContainer: Color,
    val onWaitContainer: Color,
    val holdAccent: Color,
    val holdContainer: Color,
    val onHoldContainer: Color,
    val elevatedCard: Color,
    val subtleOutline: Color,
    val mutedText: Color,
)

private val LightExtendedColors = ThresholdExtendedColors(
    passAccent = SoftSage,
    passContainer = SoftSageContainer,
    onPassContainer = OnSoftSageContainer,
    waitAccent = WarmAmber,
    waitContainer = WarmAmberContainer,
    onWaitContainer = OnWarmAmberContainer,
    holdAccent = TerracottaHold,
    holdContainer = TerracottaHoldContainer,
    onHoldContainer = OnTerracottaHoldContainer,
    elevatedCard = LinenSurfaceElevated,
    subtleOutline = LinenOutlineSubtle,
    mutedText = InkTertiary,
)

private val DarkExtendedColors = ThresholdExtendedColors(
    passAccent = MistSage,
    passContainer = MistSageContainer,
    onPassContainer = OnMistSageContainer,
    waitAccent = GoldAmber,
    waitContainer = GoldAmberContainer,
    onWaitContainer = OnGoldAmberContainer,
    holdAccent = SoftCoral,
    holdContainer = SoftCoralContainer,
    onHoldContainer = OnSoftCoralContainer,
    elevatedCard = ObsidianSurfaceElevated,
    subtleOutline = ObsidianOutlineSubtle,
    mutedText = IvoryTertiary,
)

val LocalThresholdColors = staticCompositionLocalOf { LightExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = SeafoamTeal,
    onPrimary = Color(0xFF07221F),
    primaryContainer = SeafoamTealContainer,
    onPrimaryContainer = OnSeafoamTealContainer,
    secondary = GoldAmber,
    onSecondary = Color(0xFF281702),
    secondaryContainer = GoldAmberContainer,
    onSecondaryContainer = OnGoldAmberContainer,
    tertiary = MistSage,
    onTertiary = Color(0xFF072318),
    tertiaryContainer = MistSageContainer,
    onTertiaryContainer = OnMistSageContainer,
    background = ObsidianBackground,
    onBackground = IvoryPrimary,
    surface = ObsidianSurface,
    onSurface = IvoryPrimary,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = IvorySecondary,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = SoftCoral,
    onError = Color(0xFF330C07),
    errorContainer = SoftCoralContainer,
    onErrorContainer = OnSoftCoralContainer,
)

private val LightColorScheme = lightColorScheme(
    primary = ForestTeal,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = ForestTealContainer,
    onPrimaryContainer = OnForestTealContainer,
    secondary = WarmAmber,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = WarmAmberContainer,
    onSecondaryContainer = OnWarmAmberContainer,
    tertiary = SoftSage,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = SoftSageContainer,
    onTertiaryContainer = OnSoftSageContainer,
    background = LinenBackground,
    onBackground = InkPrimary,
    surface = LinenSurface,
    onSurface = InkPrimary,
    surfaceVariant = LinenSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = LinenOutline,
    outlineVariant = LinenOutlineSubtle,
    error = TerracottaHold,
    onError = Color(0xFFFFFFFF),
    errorContainer = TerracottaHoldContainer,
    onErrorContainer = OnTerracottaHoldContainer,
)

val ThresholdShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun ThresholdTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalThresholdColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ThresholdTypography,
            shapes = ThresholdShapes,
            content = content,
        )
    }
}

object ThresholdThemeTokens {
    val colors: ThresholdExtendedColors
        @Composable
        get() = LocalThresholdColors.current
}
