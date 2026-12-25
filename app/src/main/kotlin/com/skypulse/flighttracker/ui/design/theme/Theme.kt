package com.skypulse.flighttracker.ui.design.theme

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
import com.skypulse.flighttracker.core.model.flight.ThemeMode
import android.app.Activity
import android.content.res.Configuration
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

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

private val SkyPulseRedDotColorScheme = darkColorScheme(
    primary = RedDotSkyPulseColors.emerald,
    onPrimary = RedDotSkyPulseColors.canvas,
    primaryContainer = RedDotSkyPulseColors.emeraldDim,
    onPrimaryContainer = RedDotSkyPulseColors.emerald,
    secondary = RedDotSkyPulseColors.cyan,
    onSecondary = RedDotSkyPulseColors.textPrimary,
    secondaryContainer = RedDotSkyPulseColors.cyanDim,
    onSecondaryContainer = RedDotSkyPulseColors.cyan,
    tertiary = RedDotSkyPulseColors.violet,
    background = RedDotSkyPulseColors.canvas,
    onBackground = RedDotSkyPulseColors.textPrimary,
    surface = RedDotSkyPulseColors.sheetBackground,
    onSurface = RedDotSkyPulseColors.textPrimary,
    surfaceVariant = RedDotSkyPulseColors.cardSurface,
    onSurfaceVariant = RedDotSkyPulseColors.textSecondary,
    outline = RedDotSkyPulseColors.cardBorder,
    error = RedDotSkyPulseColors.rose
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
    ThemeMode.DARK, ThemeMode.RED_DOT -> true
    ThemeMode.LIGHT -> false
}

@Composable
fun SkyPulseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    extraContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = resolveIsDarkTheme(themeMode)
    val palette = when {
        themeMode == ThemeMode.RED_DOT && extraContrast -> RedDotExtraContrastSkyPulseColors
        themeMode == ThemeMode.RED_DOT -> RedDotSkyPulseColors
        isDark && extraContrast -> DarkExtraContrastSkyPulseColors
        isDark -> DarkSkyPulseColors
        extraContrast -> LightExtraContrastSkyPulseColors
        else -> LightSkyPulseColors
    }
    val colorScheme = when {
        themeMode == ThemeMode.RED_DOT -> SkyPulseRedDotColorScheme
        isDark -> SkyPulseDarkColorScheme
        else -> SkyPulseLightColorScheme
    }

    CompositionLocalProvider(LocalSkyPulseColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SkyPulseTypography,
            content = content
        )
    }
}

/**
 * Clean `minSdk = 34` edge-to-edge setup that replaces `androidx.activity.enableEdgeToEdge()`.
 *
 * Play Console flags `enableEdgeToEdge()` because its internal `EdgeToEdgeApi26/28/29/35` helpers call
 * the deprecated `Window.setStatusBarColor`, `Window.setNavigationBarColor`, and
 * `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES`. This helper never touches any of those APIs:
 *  - Draws behind system bars via `WindowCompat.setDecorFitsSystemWindows(window, false)`.
 *  - Uses `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` (native since API 30, not deprecated on API 35/36).
 *  - Disables system-imposed scrims so the transparent bars stay fully transparent.
 *  - Sets light/dark status & navigation bar icon appearance.
 */
fun enableSkyPulseEdgeToEdge(activity: Activity, isDarkTheme: Boolean = activity.isSystemNightMode()) {
    val window = activity.window
    WindowCompat.setDecorFitsSystemWindows(window, false)
    window.attributes = window.attributes.apply {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    }
    window.isNavigationBarContrastEnforced = false
    applySkyPulseSystemBarAppearance(activity, isDarkTheme)
}

/** Updates status & navigation bar icon contrast (light icons on dark themes and vice versa). */
fun applySkyPulseSystemBarAppearance(activity: Activity, isDarkTheme: Boolean) {
    val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
    controller.isAppearanceLightStatusBars = !isDarkTheme
    controller.isAppearanceLightNavigationBars = !isDarkTheme
}

private fun Activity.isSystemNightMode(): Boolean =
    (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
