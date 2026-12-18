package com.skypulse.flighttracker.model

/**
 * Derives status / progress / timers for a [Flight] from the clock (and fresh live telemetry).
 * This is the single place where "what is this flight doing right now" is decided, so the UI,
 * the map and the Now Bar notification can never disagree.
 */
object FlightClock {
    private const val MINUTE = 60_000L
    private const val LIVE_FIX_MAX_AGE_MS = 15 * MINUTE
    const val BOARDING_WINDOW_MIN = 45
    private const val TAXI_MIN = 10
    private const val APPROACH_MIN = 20
    const val CONSERVATIVE_TIME_PACE = 0.92
    const val MAX_ESTIMATED_PROGRESS = 98

    /** Effective (delay-adjusted) departure. */
    fun effectiveDeparture(f: Flight): Long = f.departureEpochMs + f.delayMinutes * MINUTE

    /** Effective (delay-adjusted) arrival. */
    fun effectiveArrival(f: Flight): Long = f.arrivalEpochMs + f.delayMinutes * MINUTE

    fun freshLive(f: Flight, nowMs: Long): LiveFix? =
        f.live?.takeIf { nowMs - it.atEpochMs in 0..LIVE_FIX_MAX_AGE_MS }

    /**
     * Conservative time-only progress 0..98 (or 100 on arrival) paced at 92% of real elapsed
     * schedule so that when a real GPS fix arrives, the aircraft advances forward rather than
     * snapping backward.
     */
    fun timeProgress(f: Flight, nowMs: Long): Int {
        val dep = effectiveDeparture(f)
        val arr = effectiveArrival(f)
        if (nowMs <= dep) return 0
        if (nowMs >= arr) return 100
        val total = (arr - dep).coerceAtLeast(1L)
        val raw = ((nowMs - dep).toDouble() / total.toDouble()).coerceIn(0.0, 1.0)
        return (raw * CONSERVATIVE_TIME_PACE * 100.0).toInt().coerceIn(0, MAX_ESTIMATED_PROGRESS)
    }

    /**
     * @param simProgress when non-null the flight is being simulated in the Live Update and this
     * progress (0..100) overrides everything else.
     */
    fun resolve(f: Flight, nowMs: Long, simProgress: Int? = null): Flight {
        val dep = effectiveDeparture(f)
        val arr = effectiveArrival(f)
        val live = freshLive(f, nowMs)
        val liveAnchor = f.live?.takeIf { !it.onGround && it.altitudeFeet > 1_500 && nowMs >= it.atEpochMs }

        if (simProgress != null) return simulated(f, simProgress, nowMs)

        val airborneByLive = live != null && !live.onGround && live.altitudeFeet > 1_500
        val landedByTime = nowMs >= arr

        var advanceFraction = 0.0
        val progress = when {
            landedByTime -> 100
            liveAnchor != null -> {
                val elapsedSinceFix = (nowMs - liveAnchor.atEpochMs).coerceAtLeast(0L)
                val remainingAtFix = (arr - liveAnchor.atEpochMs).coerceAtLeast(MINUTE)
                advanceFraction = ((elapsedSinceFix.toDouble() / remainingAtFix.toDouble()) * CONSERVATIVE_TIME_PACE)
                    .coerceIn(0.0, 0.96)
                val basePct = liveAnchor.progressPercent.coerceIn(1, MAX_ESTIMATED_PROGRESS)
                (basePct + (100.0 - basePct) * advanceFraction).toInt().coerceIn(basePct, MAX_ESTIMATED_PROGRESS)
            }
            else -> timeProgress(f, nowMs)
        }

        val status = when {
            f.cancelled -> FlightStatus.CANCELLED
            landedByTime -> FlightStatus.LANDED
            airborneByLive -> if (progress >= 85 || nowMs >= arr - APPROACH_MIN * MINUTE) FlightStatus.APPROACH else FlightStatus.IN_FLIGHT
            nowMs >= arr - APPROACH_MIN * MINUTE -> FlightStatus.APPROACH
            nowMs >= dep + TAXI_MIN * MINUTE -> FlightStatus.IN_FLIGHT
            nowMs >= dep -> FlightStatus.DEPARTED
            nowMs >= dep - BOARDING_WINDOW_MIN * MINUTE -> FlightStatus.BOARDING
            f.delayMinutes > 15 -> FlightStatus.DELAYED
            else -> FlightStatus.SCHEDULED
        }

        val inAir = status == FlightStatus.IN_FLIGHT || status == FlightStatus.APPROACH
        return f.copy(
            status = status,
            progressPercent = progress,
            isPast = landedByTime || f.cancelled && nowMs > dep,
            altitudeFeet = if (inAir) live?.altitudeFeet ?: 0 else 0,
            speedKnots = if (inAir) live?.speedKnots ?: 0 else 0,
            minutesToDeparture = ((dep - nowMs) / MINUTE).toInt().coerceAtLeast(0),
            minutesToArrival = ((arr - nowMs) / MINUTE).toInt().coerceAtLeast(0),
            liveAdvanceFraction = if (landedByTime) 0.0 else advanceFraction
        )
    }

    private fun simulated(f: Flight, progress: Int, nowMs: Long): Flight {
        val p = progress.coerceIn(0, 100)
        val status = when {
            p < 15 -> FlightStatus.BOARDING
            p < 22 -> FlightStatus.DEPARTED
            p < 85 -> FlightStatus.IN_FLIGHT
            p < 100 -> FlightStatus.APPROACH
            else -> FlightStatus.LANDED
        }
        val total = f.durationMinutes
        return f.copy(
            status = status,
            progressPercent = p,
            isPast = false,
            live = null,
            altitudeFeet = when (status) {
                FlightStatus.DEPARTED -> 12_500
                FlightStatus.IN_FLIGHT -> 37_000
                FlightStatus.APPROACH -> 6_200
                else -> 0
            },
            speedKnots = when (status) {
                FlightStatus.DEPARTED -> 310
                FlightStatus.IN_FLIGHT -> 492
                FlightStatus.APPROACH -> 215
                else -> 0
            },
            minutesToDeparture = 0,
            minutesToArrival = ((100 - p) * total) / 100,
            liveAdvanceFraction = 0.0
        )
    }
}
