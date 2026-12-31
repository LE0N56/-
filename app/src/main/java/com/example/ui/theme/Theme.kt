package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class MidadExtendedColors(
    val isDark: Boolean,
    val aiAccent: Color,
    val aiContainer: Color,
    val onAiContainer: Color,
    val paperIvory: Color,
    val paperSand: Color,
    val paperSage: Color,
    val paperMist: Color,
    val paperRose: Color,
    val paperLavender: Color,
    val cardBorder: Color,
    val accentTeal: Color,
    val accentAmber: Color,
    val accentSage: Color,
    val accentSlate: Color,
    val accentRose: Color,
    val accentIndigo: Color,
) {
    fun notePaperColor(key: String): Color = when (key) {
        "sand" -> paperSand
        "sage" -> paperSage
        "mist" -> paperMist
        "rose" -> paperRose
        "lavender" -> paperLavender
        else -> paperIvory
    }

    fun notebookAccentColor(key: String): Color = when (key) {
        "amber" -> accentAmber
        "sage" -> accentSage
        "slate" -> accentSlate
        "rose" -> accentRose
        "indigo" -> accentIndigo
        else -> accentTeal
    }
}

private val LightExtendedColors = MidadExtendedColors(
    isDark = false,
    aiAccent = AmberGold,
    aiContainer = AmberGoldSoft,
    onAiContainer = OnAmberGoldSoft,
    paperIvory = PaperIvoryLight,
    paperSand = PaperSandLight,
    paperSage = PaperSageLight,
    paperMist = PaperMistLight,
    paperRose = PaperRoseLight,
    paperLavender = PaperLavenderLight,
    cardBorder = WarmBorder,
    accentTeal = AccentTeal,
    accentAmber = AccentAmber,
    accentSage = AccentSage,
    accentSlate = AccentSlate,
    accentRose = AccentRose,
    accentIndigo = AccentIndigo,
)

private val DarkExtendedColors = MidadExtendedColors(
    isDark = true,
    aiAccent = DarkAmberGold,
    aiContainer = DarkAmberContainer,
    onAiContainer = DarkOnAmberContainer,
    paperIvory = PaperIvoryDark,
    paperSand = PaperSandDark,
    paperSage = PaperSageDark,
    paperMist = PaperMistDark,
    paperRose = PaperRoseDark,
    paperLavender = PaperLavenderDark,
    cardBorder = ObsidianBorder,
    accentTeal = DarkTealPrimary,
    accentAmber = DarkAmberGold,
    accentSage = DarkSageSecondary,
    accentSlate = Color(0xFF8AA8C4),
    accentRose = Color(0xFFE08C93),
    accentIndigo = Color(0xFF9EA1E0),
)

val LocalMidadColors = staticCompositionLocalOf { LightExtendedColors }

object MidadTheme {
    val extendedColors: MidadExtendedColors
        @Composable
        get() = LocalMidadColors.current
}

private val LightColorScheme = lightColorScheme(
    primary = InkTeal,
    onPrimary = Color.White,
    primaryContainer = SoftSageContainer,
    onPrimaryContainer = OnSoftSageContainer,
    secondary = MutedSage,
    onSecondary = Color.White,
    secondaryContainer = SageContainer,
    onSecondaryContainer = OnSageContainer,
    tertiary = AmberGold,
    onTertiary = Color.White,
    tertiaryContainer = AmberGoldSoft,
    onTertiaryContainer = OnAmberGoldSoft,
    background = AlabasterCanvas,
    onBackground = InkCharcoal,
    surface = AlabasterCanvas,
    onSurface = InkCharcoal,
    surfaceVariant = PaperWarmMid,
    onSurfaceVariant = InkSlate,
    surfaceContainerLowest = PaperWhite,
    surfaceContainerLow = PaperWarmLow,
    surfaceContainer = PaperWarmMid,
    surfaceContainerHigh = PaperWarmHigh,
    surfaceContainerHighest = WarmBorder,
    outline = WarmBorderStrong,
    outlineVariant = WarmBorder,
    error = ErrorTerracotta,
    onError = Color.White,
    errorContainer = ErrorTerracottaContainer,
    onErrorContainer = ErrorTerracotta,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkTealPrimary,
    onPrimary = DarkOnTealPrimary,
    primaryContainer = DarkTealContainer,
    onPrimaryContainer = DarkOnTealContainer,
    secondary = DarkSageSecondary,
    onSecondary = DarkOnTealPrimary,
    secondaryContainer = DarkSageContainer,
    onSecondaryContainer = DarkOnSageContainer,
    tertiary = DarkAmberGold,
    onTertiary = Color(0xFF2E1B02),
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = DarkOnAmberContainer,
    background = ObsidianCanvas,
    onBackground = CreamInk,
    surface = ObsidianCanvas,
    onSurface = CreamInk,
    surfaceVariant = ObsidianSurfaceMid,
    onSurfaceVariant = MutedCreamInk,
    surfaceContainerLowest = Color(0xFF0C1010),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceMid,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianBorder,
    outline = ObsidianBorderStrong,
    outlineVariant = ObsidianBorder,
    error = DarkError,
    onError = Color(0xFF3E0A06),
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkError,
)

val MidadShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MidadTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalMidadColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MidadTypography,
            shapes = MidadShapes,
            content = content
        )
    }
}
