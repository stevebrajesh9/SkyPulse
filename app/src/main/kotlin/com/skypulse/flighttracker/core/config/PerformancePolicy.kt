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

    /**
     * Unified adaptive polling schedule protecting AirLabs' 1,000 req/month quota and device battery.
     * Returns `null` when polling should stop (e.g. landed/cancelled, or keyless ADS-B days out).
     */
    fun resolveAdaptivePollIntervalMs(
        phase: String,
        msUntilDeparture: Long,
        isBatterySaver: Boolean,
        isAirLabs: Boolean
    ): Long? {
        val minute = 60_000L
        val hour = 60L * minute
        val scale = if (isBatterySaver) BATTERY_SAVER_REFRESH_MULTIPLIER else 1L

        return when (phase.uppercase()) {
            "LANDED", "CANCELLED" -> null
            "APPROACH" -> if (isAirLabs) null else 2L * minute * scale
            "IN_FLIGHT", "DEPARTED" -> if (isAirLabs) null else 3L * minute * scale
            else -> when {
                msUntilDeparture > 24L * hour -> if (isAirLabs) 6L * hour * scale else null
                msUntilDeparture > 6L * hour -> if (isAirLabs) 2L * hour * scale else null
                msUntilDeparture > 3L * hour -> if (isAirLabs) 60L * minute * scale else null
                msUntilDeparture > 1L * hour -> if (isAirLabs) 30L * minute * scale else 15L * minute * scale
                else -> if (isAirLabs) 15L * minute * scale else 5L * minute * scale
            }
        }
    }
}
