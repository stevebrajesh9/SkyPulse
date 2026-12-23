package com.skypulse.flighttracker.ui.design.haptics

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Native Android 14+ tactile haptics wrapper (0 KB dependencies, minSdk 34 safe).
 *
 * Uses framework [HapticFeedbackConstants] tuned for modern flagship linear resonant actuators
 * (Galaxy S25/S26 Ultra, Pixel, etc.) and automatically honors the user's system haptics toggle.
 */
@Immutable
class SkyPulseHaptics(private val view: View) {

    /** Subtle tick for tab switches, filter chip taps, and sheet detents. */
    fun tick() {
        view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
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
        val constant = if (checked) {
            HapticFeedbackConstants.TOGGLE_ON
        } else {
            HapticFeedbackConstants.TOGGLE_OFF
        }
        view.performHapticFeedback(constant)
    }
}

/** Remembers a [SkyPulseHaptics] instance bound to the current Compose [LocalView]. */
@Composable
fun rememberSkyPulseHaptics(): SkyPulseHaptics {
    val view = LocalView.current
    return remember(view) { SkyPulseHaptics(view) }
}
