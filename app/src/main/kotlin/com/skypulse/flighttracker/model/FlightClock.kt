package com.skypulse.flighttracker.model

import com.skypulse.flighttracker.data.AirportDirectory
import kotlin.math.roundToInt

/**
 * Derives status / progress / timers for a [Flight] from the clock and fresh live ADS-B telemetry.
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
    const val KM_PER_NM = 1.852
    const val MIN_VALID_GROUND_SPEED_KTS = 60
    const val MAX_VALID_GROUND_SPEED_KTS = 750
    const val LANDING_PROXIMITY_KM = 35.0
    const val IMMINENT_SWITCH_WINDOW_MS = 3L * 3_600_000L

    /** Passport badge tag for a resolved [Flight]. */
    enum class PassportTagKind {
        UPCOMING,
        LIVE,
        LANDED,
        CANCELLED
    }

    data class PassportTag(
        val label: String,
        val kind: PassportTagKind
    )

    /**
     * Picks the default flight to display: the soonest upcoming or currently active non-cancelled
     * flight (by effective departure ascending). Falls back to the most recent past/landed flight.
     */
    fun pickDefaultUpcomingFlight(flights: List<Flight>, nowMs: Long): Flight? {
        if (flights.isEmpty()) return null
        val upcoming = flights
            .filter { !it.cancelled && !isLandedBeforeNow(it, nowMs) }
            .minByOrNull { effectiveDeparture(it) }
        if (upcoming != null) return upcoming
        return flights
            .filter { !it.cancelled }
            .maxByOrNull { effectiveArrival(it) }
            ?: flights.maxByOrNull { effectiveArrival(it) }
    }

    /**
     * Returns true when a flight is already before the current date & time (or confirmed landed
     * by live ADS-B telemetry).
     */
    fun isLandedBeforeNow(flight: Flight, nowMs: Long): Boolean {
        val live = freshLive(flight, nowMs)
        val airborneByLive = live != null && !live.onGround && live.altitudeFeet > 0
        if (airborneByLive) return false
        val landedByLive = live != null && live.onGround && isNearDestination(flight, live.lat, live.lon)
        return landedByLive || flight.status == FlightStatus.LANDED || effectiveArrival(flight) <= nowMs
    }

    /**
     * Returns true when a non-cancelled, non-landed flight is about to start (inside T-3h) or is
     * actively boarding/departed/in-flight/approaching.
     */
    fun isImminentOrActive(flight: Flight, nowMs: Long): Boolean {
        if (flight.cancelled || isLandedBeforeNow(flight, nowMs)) return false
        return when (flight.status) {
            FlightStatus.BOARDING,
            FlightStatus.DEPARTED,
            FlightStatus.IN_FLIGHT,
            FlightStatus.APPROACH -> true
            FlightStatus.LANDED,
            FlightStatus.CANCELLED -> false
            else -> nowMs >= effectiveDeparture(flight) - IMMINENT_SWITCH_WINDOW_MS
        }
    }

    /**
     * Orders flights for Passport and MY FLIGHTS:
     *  1. Active / upcoming flights first (soonest departure ascending).
     *  2. Past / landed (and cancelled past) flights after (most recent arrival descending).
     */
    fun sortForPassport(flights: List<Flight>, nowMs: Long): List<Flight> {
        val (upcoming, past) = flights.partition { !it.cancelled && !isLandedBeforeNow(it, nowMs) }
        val sortedUpcoming = upcoming.sortedBy { effectiveDeparture(it) }
        val sortedPast = past.sortedByDescending { effectiveArrival(it) }
        return sortedUpcoming + sortedPast
    }

    /**
     * Computes the Passport badge tag:
     *  - `CANCELLED` if cancelled.
     *  - `LANDED` as long as the flight is before the current date & time (or confirmed landed).
     *  - Live phase (`BOARDING`, `TAXI`, `IN FLIGHT`, `APPROACH`) when currently active today.
     *  - `UPCOMING` for future dates or flights departing today before boarding.
     */
    fun passportTagFor(flight: Flight, nowMs: Long): PassportTag = when {
        flight.cancelled -> PassportTag("CANCELLED", PassportTagKind.CANCELLED)
        isLandedBeforeNow(flight, nowMs) -> PassportTag("LANDED", PassportTagKind.LANDED)
        flight.status == FlightStatus.BOARDING -> PassportTag("BOARDING", PassportTagKind.LIVE)
        flight.status == FlightStatus.DEPARTED -> PassportTag("TAXI", PassportTagKind.LIVE)
        flight.status == FlightStatus.IN_FLIGHT -> PassportTag("IN FLIGHT", PassportTagKind.LIVE)
        flight.status == FlightStatus.APPROACH -> PassportTag("APPROACH", PassportTagKind.LIVE)
        else -> PassportTag("UPCOMING", PassportTagKind.UPCOMING)
    }

    /** Effective (delay-adjusted) departure. */
    fun effectiveDeparture(f: Flight): Long = f.departureEpochMs + f.delayMinutes * MINUTE

    /** Effective (delay-adjusted) arrival. */
    fun effectiveArrival(f: Flight): Long = f.arrivalEpochMs + f.delayMinutes * MINUTE

    fun freshLive(f: Flight, nowMs: Long): LiveFix? =
        f.live?.takeIf { nowMs - it.atEpochMs in 0..LIVE_FIX_MAX_AGE_MS }

    /**
     * Returns true when a coordinate is within [LANDING_PROXIMITY_KM] of the flight's destination
     * and strictly closer to the destination than the origin (preventing false landing detection
     * while taxiing at the departure airport).
     */
    fun isNearDestination(f: Flight, lat: Double, lon: Double): Boolean {
        val distToDestKm = AirportDirectory.distanceKm(lat, lon, f.destination.lat, f.destination.lon)
        val distToOriginKm = AirportDirectory.distanceKm(lat, lon, f.origin.lat, f.origin.lon)
        return distToDestKm <= LANDING_PROXIMITY_KM && distToDestKm < distToOriginKm
    }

    /**
     * Computes remaining flight minutes directly from live ADS-B position and ground speed
     * (`remainingDistanceNm / groundSpeedKnots`), adjusted for time elapsed since the fix.
     * Returns null when the aircraft is on ground or ground speed is outside realistic bounds.
     */
    fun computeLiveRemainingMinutes(f: Flight, fix: LiveFix, nowMs: Long): Int? {
        if (fix.onGround || fix.speedKnots !in MIN_VALID_GROUND_SPEED_KTS..MAX_VALID_GROUND_SPEED_KTS) {
            return null
        }
        val remainingKm = AirportDirectory.distanceKm(fix.lat, fix.lon, f.destination.lat, f.destination.lon)
        val remainingNm = remainingKm / KM_PER_NM
        val rawMinutes = (remainingNm / fix.speedKnots.toDouble()) * 60.0
        val elapsedSinceFixMin = ((nowMs - fix.atEpochMs).coerceAtLeast(0L)) / MINUTE.toDouble()
        return (rawMinutes - elapsedSinceFixMin).roundToInt().coerceAtLeast(1)
    }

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
        val liveAnchor = f.live?.takeIf { !it.onGround && it.altitudeFeet > 0 && nowMs >= it.atEpochMs }

        if (simProgress != null) return simulated(f, simProgress, nowMs)

        // Autonomous ADS-B phase detection:
        // - Fresh airborne report (alt_baro > 0 and !onGround) overrides schedule to IN_FLIGHT/APPROACH
        // - Fresh on-ground report near destination overrides schedule to LANDED
        val airborneByLive = live != null && !live.onGround && live.altitudeFeet > 0
        val landedByLive = live != null && live.onGround && isNearDestination(f, live.lat, live.lon)
        val landedByTime = !airborneByLive && nowMs >= arr
        val landed = landedByLive || landedByTime

        val liveRemainingMin = if (airborneByLive && live != null) {
            computeLiveRemainingMinutes(f, live, nowMs)
        } else null
        val liveEtaMs = liveRemainingMin?.let { nowMs + it * MINUTE }

        var advanceFraction = 0.0
        val progress = when {
            landed -> 100
            liveAnchor != null -> {
                val targetArrivalMs = liveEtaMs?.takeIf { it > liveAnchor.atEpochMs } ?: arr
                val elapsedSinceFix = (nowMs - liveAnchor.atEpochMs).coerceAtLeast(0L)
                val remainingAtFix = (targetArrivalMs - liveAnchor.atEpochMs).coerceAtLeast(MINUTE)
                advanceFraction = ((elapsedSinceFix.toDouble() / remainingAtFix.toDouble()) * CONSERVATIVE_TIME_PACE)
                    .coerceIn(0.0, 0.96)
                val basePct = liveAnchor.progressPercent.coerceIn(1, MAX_ESTIMATED_PROGRESS)
                (basePct + (100.0 - basePct) * advanceFraction).toInt().coerceIn(basePct, MAX_ESTIMATED_PROGRESS)
            }
            else -> timeProgress(f, nowMs)
        }

        val status = when {
            f.cancelled -> FlightStatus.CANCELLED
            landed -> FlightStatus.LANDED
            airborneByLive -> {
                val approachByEta = liveRemainingMin != null && liveRemainingMin <= APPROACH_MIN
                val approachBySchedule = liveRemainingMin == null && nowMs >= arr - APPROACH_MIN * MINUTE
                if (progress >= 85 || approachByEta || approachBySchedule) FlightStatus.APPROACH else FlightStatus.IN_FLIGHT
            }
            nowMs >= arr - APPROACH_MIN * MINUTE -> FlightStatus.APPROACH
            nowMs >= dep + TAXI_MIN * MINUTE -> FlightStatus.IN_FLIGHT
            nowMs >= dep -> FlightStatus.DEPARTED
            nowMs >= dep - BOARDING_WINDOW_MIN * MINUTE -> FlightStatus.BOARDING
            f.delayMinutes > 15 -> FlightStatus.DELAYED
            else -> FlightStatus.SCHEDULED
        }

        val inAir = status == FlightStatus.IN_FLIGHT || status == FlightStatus.APPROACH
        val resolvedMinutesToArrival = when {
            landed -> 0
            liveRemainingMin != null -> liveRemainingMin
            else -> ((arr - nowMs) / MINUTE).toInt().coerceAtLeast(0)
        }
        return f.copy(
            status = status,
            progressPercent = progress,
            isPast = landed || (f.cancelled && nowMs > dep),
            altitudeFeet = if (inAir) live?.altitudeFeet ?: 0 else 0,
            speedKnots = if (inAir) live?.speedKnots ?: 0 else 0,
            minutesToDeparture = if (airborneByLive || landed) 0 else ((dep - nowMs) / MINUTE).toInt().coerceAtLeast(0),
            minutesToArrival = resolvedMinutesToArrival,
            liveAdvanceFraction = if (landed) 0.0 else advanceFraction,
            liveEtaEpochMs = if (landed) null else liveEtaMs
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
            liveAdvanceFraction = 0.0,
            liveEtaEpochMs = null
        )
    }
}
