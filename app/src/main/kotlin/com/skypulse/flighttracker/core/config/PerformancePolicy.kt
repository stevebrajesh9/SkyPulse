package com.skypulse.flighttracker.core.config

/**
 * Pure, Android-free resolver for every battery / smoothness pacing decision so the rules are
 * deterministic and JVM unit-testable. "Battery saver" here means the user toggle OR Android's
 * own power-save mode.
 */
object PerformancePolicy {
    const val MAP_FPS_NORMAL = 120
    const val MAP_FPS_REDUCED_BLUR = 60
    const val MAP_FPS_BATTERY_SAVER = 30

    const val MAP_FRAME_INTERVAL_NORMAL_NS = 8_000_000L
    const val MAP_FRAME_INTERVAL_REDUCED_BLUR_NS = 16_000_000L
    const val MAP_FRAME_INTERVAL_BATTERY_SAVER_NS = 33_000_000L

    const val CLOCK_TICK_NORMAL_MS = 15_000L
    const val CLOCK_TICK_BATTERY_SAVER_MS = 60_000L

    private const val BATTERY_SAVER_REFRESH_MULTIPLIER = 2L

    fun isBatterySaverActive(userSetting: Boolean, systemPowerSave: Boolean): Boolean =
        userSetting || systemPowerSave

    fun mapMaxFps(batterySaver: Boolean, reducedBlur: Boolean): Int = when {
        batterySaver -> MAP_FPS_BATTERY_SAVER
        reducedBlur -> MAP_FPS_REDUCED_BLUR
        else -> MAP_FPS_NORMAL
    }

    fun mapFrameIntervalNs(batterySaver: Boolean, reducedBlur: Boolean): Long = when {
        batterySaver -> MAP_FRAME_INTERVAL_BATTERY_SAVER_NS
        reducedBlur -> MAP_FRAME_INTERVAL_REDUCED_BLUR_NS
        else -> MAP_FRAME_INTERVAL_NORMAL_NS
    }

    fun clockTickIntervalMs(batterySaver: Boolean): Long =
        if (batterySaver) CLOCK_TICK_BATTERY_SAVER_MS else CLOCK_TICK_NORMAL_MS

    /** Foreground airborne auto-refresh doubles under battery saver; manual refresh is unaffected. */
    fun airborneRefreshIntervalMs(baseIntervalMs: Long, batterySaver: Boolean): Long =
        if (batterySaver) baseIntervalMs * BATTERY_SAVER_REFRESH_MULTIPLIER else baseIntervalMs

    /** True from the very first frame of a Pull-to-Map drag. */
    fun isPullToMapActive(pullToMapOffsetDp: Float): Boolean = pullToMapOffsetDp > 0f

    /** The map is "live" on the Map tab or from the very first frame of a Pull-to-Map drag. */
    fun isMapLive(isMapTabActive: Boolean, pullToMapOffsetDp: Float): Boolean =
        isMapTabActive || isPullToMapActive(pullToMapOffsetDp)

    /** Aircraft glide runs only while the map is live, something is actually moving, and motion is allowed. */
    fun shouldRunMapGlide(
        isMapTabActive: Boolean,
        pullToMapOffsetDp: Float,
        hasMovingAirborneFlights: Boolean,
        reducedMotion: Boolean
    ): Boolean = isMapLive(isMapTabActive, pullToMapOffsetDp) &&
        hasMovingAirborneFlights &&
        !reducedMotion
}
