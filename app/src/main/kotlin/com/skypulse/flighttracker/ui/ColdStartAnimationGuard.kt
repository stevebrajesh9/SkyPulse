package com.skypulse.flighttracker.ui

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-scoped guard ensuring the cold-start takeoff transition plays exactly once per
 * fresh process launch (never on warm resume, tab switch, or theme/config recreation).
 */
object ColdStartAnimationGuard {
    private val played = AtomicBoolean(false)

    /** Returns `true` only on the very first call in a process lifetime. */
    fun consumeShouldPlay(): Boolean = played.compareAndSet(false, true)

    fun hasPlayed(): Boolean = played.get()

    internal fun resetForTest() {
        played.set(false)
    }
}
