package com.skypulse.flighttracker.ui.design.haptics

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Native tactile haptics wrapper (0 KB dependencies, `minSdk = 31` safe).
 *
 * Uses Android 14+ (API 34+) [HapticFeedbackConstants] (`SEGMENT_TICK`, `TOGGLE_ON`, `TOGGLE_OFF`,
 * `SEGMENT_FREQUENT_TICK`) when available, falling back cleanly to universal API 31+ constants
 * (`CLOCK_TICK`, `VIRTUAL_KEY`, `TEXT_HANDLE_MOVE`, `CONFIRM`, `REJECT`) on Android 12–13.
 */
@Immutable
class SkyPulseHaptics(private val view: View) {

    /** Subtle tick for tab switches, filter chip taps, and sheet detents. */
    fun tick() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.SEGMENT_TICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    }

    /** Crisp confirmation pulse for refresh success, flight added, import confirmed, or PNR copy. */
    fun confirm() {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    }

    /** Soft double-thud for validation errors or failed imports/scans. */
    fun reject() {
        view.performHapticFeedback(HapticFeedbackConstants.REJECT)
    }

    /** Distinct on/off detent for Settings switches. */
    fun toggle(checked: Boolean) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (checked) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        } else {
            if (checked) HapticFeedbackConstants.VIRTUAL_KEY else HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    }

    /** Subtle gesture release detent (API 30+ `GESTURE_END`). */
    fun gestureEnd() {
        view.performHapticFeedback(HapticFeedbackConstants.GESTURE_END)
    }
}

/** Remembers a [SkyPulseHaptics] instance bound to the current Compose [LocalView]. */
@Composable
fun rememberSkyPulseHaptics(): SkyPulseHaptics {
    val view = LocalView.current
    return remember(view) { SkyPulseHaptics(view) }
}
