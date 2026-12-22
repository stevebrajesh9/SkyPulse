package com.skypulse.flighttracker.ui.animation.launch

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-scoped guard ensuring the cold-start takeoff transition plays exactly once per
 * fresh process launch (never on warm resume, tab switch, or theme/config recreation),
 * and skips automatically when system reduced-motion (`ANIMATOR_DURATION_SCALE == 0f`) is active.
 */
object ColdStartAnimationGuard {
    private val played = AtomicBoolean(false)

    /** Returns `true` when system animator scale disables motion (reduced-motion accessibility). */
    fun isReducedMotion(animatorDurationScale: Float): Boolean =
        !animatorDurationScale.isFinite() || animatorDurationScale <= 0f

    /** Returns `true` only on the very first call in a process lifetime. */
    fun consumeShouldPlay(): Boolean = played.compareAndSet(false, true)

    /**
     * Evaluates whether the cold-start animation should run given the current system animator
     * scale. When reduced motion is enabled, marks the guard as played and returns `false`.
     */
    fun consumeShouldPlay(animatorDurationScale: Float): Boolean {
        if (isReducedMotion(animatorDurationScale)) {
            played.set(true)
            return false
        }
        return consumeShouldPlay()
    }

    fun hasPlayed(): Boolean = played.get()

    internal fun resetForTest() {
        played.set(false)
    }
}
