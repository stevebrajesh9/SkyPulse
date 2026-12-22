package com.skypulse.flighttracker.ui.theme

import android.app.Activity
import android.content.res.Configuration
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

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
