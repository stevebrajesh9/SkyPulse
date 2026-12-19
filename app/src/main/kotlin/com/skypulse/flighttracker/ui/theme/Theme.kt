package com.skypulse.flighttracker.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.model.ThemeMode

val LocalSkyPulseColors = staticCompositionLocalOf { DarkSkyPulseColors }

object SkyPulseTheme {
    val colors: SkyPulseColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSkyPulseColors.current
}

private val SkyPulseDarkColorScheme = darkColorScheme(
    primary = DarkSkyPulseColors.emerald,
    onPrimary = DarkSkyPulseColors.canvas,
    primaryContainer = DarkSkyPulseColors.emeraldDim,
    onPrimaryContainer = DarkSkyPulseColors.emerald,
    secondary = DarkSkyPulseColors.cyan,
    onSecondary = DarkSkyPulseColors.canvas,
    secondaryContainer = DarkSkyPulseColors.cyanDim,
    onSecondaryContainer = DarkSkyPulseColors.cyan,
    tertiary = DarkSkyPulseColors.violet,
    background = DarkSkyPulseColors.canvas,
    onBackground = DarkSkyPulseColors.textPrimary,
    surface = DarkSkyPulseColors.sheetBackground,
    onSurface = DarkSkyPulseColors.textPrimary,
    surfaceVariant = DarkSkyPulseColors.cardSurface,
    onSurfaceVariant = DarkSkyPulseColors.textSecondary,
    outline = DarkSkyPulseColors.cardBorder,
    error = DarkSkyPulseColors.rose
)

private val SkyPulseLightColorScheme = lightColorScheme(
    primary = LightSkyPulseColors.emerald,
    onPrimary = LightSkyPulseColors.inverseOnSurface,
    primaryContainer = LightSkyPulseColors.emeraldDim,
    onPrimaryContainer = LightSkyPulseColors.emerald,
    secondary = LightSkyPulseColors.cyan,
    onSecondary = LightSkyPulseColors.inverseOnSurface,
    secondaryContainer = LightSkyPulseColors.cyanDim,
    onSecondaryContainer = LightSkyPulseColors.cyan,
    tertiary = LightSkyPulseColors.violet,
    background = LightSkyPulseColors.canvas,
    onBackground = LightSkyPulseColors.textPrimary,
    surface = LightSkyPulseColors.sheetBackground,
    onSurface = LightSkyPulseColors.textPrimary,
    surfaceVariant = LightSkyPulseColors.cardSurface,
    onSurfaceVariant = LightSkyPulseColors.textSecondary,
    outline = LightSkyPulseColors.cardBorder,
    error = LightSkyPulseColors.rose
)

private val SkyPulseTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        letterSpacing = (-0.8).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.5.sp
    )
)

@Composable
fun resolveIsDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
}

@Composable
fun SkyPulseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = resolveIsDarkTheme(themeMode)
    val palette = if (isDark) DarkSkyPulseColors else LightSkyPulseColors
    val colorScheme = if (isDark) SkyPulseDarkColorScheme else SkyPulseLightColorScheme

    CompositionLocalProvider(LocalSkyPulseColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SkyPulseTypography,
            content = content
        )
    }
}
