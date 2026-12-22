package com.skypulse.flighttracker.ui.design.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Adaptive window layout classification for SkyPulse.
 *
 * - Phones and tablet portrait keep the standard vertical Android layout.
 * - Tablet landscape (`widthDp >= 720 && widthDp > heightDp`) activates the
 *   compact bottom-right Liquid Glass pill, split-pane Flights view, side-by-side
 *   card grids, and centered max-width sheets.
 */
@Immutable
data class SkyPulseLayoutMetrics(
    val widthDp: Int,
    val heightDp: Int,
    val isTabletLandscape: Boolean,
    val isTabletPortrait: Boolean,
    val isWideTablet: Boolean
) {
    /** Recommended width of the right boarding-card pane in tablet landscape split view. */
    val flightsRightPaneWidth: Dp
        get() = when {
            !isTabletLandscape -> 0.dp
            isWideTablet -> 500.dp
            else -> 430.dp
        }

    /** Number of columns for side-by-side Passport logbook cards. */
    val passportColumns: Int
        get() = when {
            isWideTablet -> 3
            isTabletLandscape -> 2
            else -> 1
        }
}

/** Pure, unit-testable layout classifier. */
fun computeSkyPulseLayoutMetrics(widthDp: Int, heightDp: Int): SkyPulseLayoutMetrics {
    val safeW = widthDp.coerceAtLeast(0)
    val safeH = heightDp.coerceAtLeast(0)
    val isLandscape = safeW > safeH
    val smallest = minOf(safeW, safeH)
    return SkyPulseLayoutMetrics(
        widthDp = safeW,
        heightDp = safeH,
        isTabletLandscape = isLandscape && safeW >= 720,
        isTabletPortrait = !isLandscape && smallest >= 600,
        isWideTablet = isLandscape && safeW >= 1100
    )
}

@Composable
fun rememberSkyPulseLayoutMetrics(): SkyPulseLayoutMetrics {
    val config = LocalConfiguration.current
    return remember(config.screenWidthDp, config.screenHeightDp) {
        computeSkyPulseLayoutMetrics(config.screenWidthDp, config.screenHeightDp)
    }
}
