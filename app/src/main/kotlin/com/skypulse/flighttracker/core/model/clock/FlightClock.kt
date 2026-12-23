package com.skypulse.flighttracker.core.model.clock

import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import androidx.compose.runtime.Immutable
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.core.model.flight.formatTerminalShort
import com.skypulse.flighttracker.core.model.flight.LiveFix

/** Severity of a connection between two consecutive legs at the same transfer airport. */
enum class LayoverSeverity { NORMAL, TIGHT, MISSED }

/** Connection summary rendered as a slim chip between consecutive connecting legs. */
@Immutable
data class LayoverInfo(
    val airportIata: String,
    val durationMinutes: Long,
    val severity: LayoverSeverity,
    val fromTerminal: String?,
    val toTerminal: String?
) {
    /** Compact single-line label, e.g. `DXB layover · 2h 50m`, `DXB tight · 55m · T3 → T1`. */
    val label: String
        get() {
            val terminals = if (fromTerminal != null && toTerminal != null) " · $fromTerminal → $toTerminal" else ""
            return when (severity) {
                LayoverSeverity.MISSED -> "$airportIata missed connection"
                LayoverSeverity.TIGHT -> "$airportIata tight · ${Flight.formatDuration(durationMinutes.toInt())}$terminals"
                LayoverSeverity.NORMAL -> "$airportIata layover · ${Flight.formatDuration(durationMinutes.toInt())}$terminals"
            }
        }
}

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
    const val TIGHT_INTERNATIONAL_LAYOVER_MIN = 120L
    const val TIGHT_DOMESTIC_LAYOVER_MIN = 75L
    private const val MAX_LAYOVER_MIN = 24L * 60L
    private const val MIN_LAYOVER_MIN = -6L * 60L

    /**
     * Computes the connection between [prev] and [next] when [next] departs from the airport where
     * [prev] arrives. Returns null for cancelled legs, non-connecting legs, or gaps outside `[-6h, 24h]`.
     * `MISSED` when the delay-adjusted gap is `<= 0m`; `TIGHT` below 120m (international) or
     * 75m (domestic); otherwise `NORMAL`. Terminals are included only when both exist and differ.
     */
    fun computeLayoverInfo(prev: Flight, next: Flight): LayoverInfo? {
        if (prev.cancelled || next.cancelled) return null
        if (prev.status == FlightStatus.CANCELLED || next.status == FlightStatus.CANCELLED) return null
        if (!prev.destination.iata.equals(next.origin.iata, ignoreCase = true)) return null
        val gapMin = (effectiveDeparture(next) - effectiveArrival(prev)) / MINUTE
        if (gapMin > MAX_LAYOVER_MIN || gapMin < MIN_LAYOVER_MIN) return null

        val countries = listOf(prev.origin.country, prev.destination.country, next.destination.country)
            .map { it.trim().lowercase(Locale.ROOT) }
        val isDomestic = countries.all { it.isNotEmpty() } && countries.distinct().size == 1
        val tightThreshold = if (isDomestic) TIGHT_DOMESTIC_LAYOVER_MIN else TIGHT_INTERNATIONAL_LAYOVER_MIN
        val severity = when {
            gapMin <= 0L -> LayoverSeverity.MISSED
            gapMin < tightThreshold -> LayoverSeverity.TIGHT
            else -> LayoverSeverity.NORMAL
        }
        val fromT = prev.arrivalTerminal.takeIf { it.isNotBlank() }?.let(::formatTerminalShort)?.takeIf { it != "—" }
        val toT = next.terminal.takeIf { it.isNotBlank() }?.let(::formatTerminalShort)?.takeIf { it != "—" }
        val showTerminals = fromT != null && toT != null && !fromT.equals(toT, ignoreCase = true)
        return LayoverInfo(
            airportIata = next.origin.iata.uppercase(Locale.ROOT),
            durationMinutes = gapMin.coerceAtLeast(0L),
            severity = severity,
            fromTerminal = if (showTerminals) fromT else null,
            toTerminal = if (showTerminals) toT else null
        )
    }

    /** Order-agnostic helper for adjacent list items (works for ascending or descending lists). */
    fun layoverBetweenAdjacent(a: Flight, b: Flight): LayoverInfo? =
        if (effectiveDeparture(a) <= effectiveDeparture(b)) computeLayoverInfo(a, b) else computeLayoverInfo(b, a)

    private val TIME_24H_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
    private val TIME_12H_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    private val HHMM_REGEX = Regex("""^(\d{1,2}):(\d{2})$""")

    /** Formats an epoch instant in [zone] using 24-hour (`14:30`) or 12-hour (`2:30 PM`) style. */
    fun formatTime(epochMs: Long, zone: ZoneId, use24HourClock: Boolean = true): String {
        val formatter = if (use24HourClock) TIME_24H_FMT else TIME_12H_FMT
        return formatter.format(Instant.ofEpochMilli(epochMs).atZone(zone))
    }

    /** Formats a [LocalTime] using 24-hour (`14:30`) or 12-hour (`2:30 PM`) style. */
    fun formatLocalTime(time: LocalTime, use24HourClock: Boolean = true): String =
        (if (use24HourClock) TIME_24H_FMT else TIME_12H_FMT).format(time)

    /** Formats a stored `"HH:mm"` clock string (e.g. boarding time override) for 24h or 12h display. */
    fun formatClockString(hhmm: String, use24HourClock: Boolean = true): String {
        val trimmed = hhmm.trim()
        val m = HHMM_REGEX.matchEntire(trimmed) ?: return trimmed
        val h = m.groupValues[1].toIntOrNull() ?: return trimmed
        val min = m.groupValues[2].toIntOrNull() ?: return trimmed
        val parsed = runCatching { LocalTime.of(h, min) }.getOrNull() ?: return trimmed
        return formatLocalTime(parsed, use24HourClock)
    }

    /**
     * Timezone-aware calendar day difference between departure local date (at origin IANA zone)
     * and arrival local date (at destination IANA zone), using delay-adjusted effective instants.
     */
    fun computeArrivalDayOffset(
        flight: Flight,
        arrEpochMs: Long = effectiveArrival(flight)
    ): Int {
        val depDate = Instant.ofEpochMilli(effectiveDeparture(flight)).atZone(flight.origin.zone).toLocalDate()
        val arrDate = Instant.ofEpochMilli(arrEpochMs).atZone(flight.destination.zone).toLocalDate()
        return ChronoUnit.DAYS.between(depDate, arrDate).toInt()
    }

    /** Formats a day offset as Unicode superscript (`""` for 0, `"⁺¹"` / `"⁺²"`, or `"⁻¹"`). */
    fun formatArrivalDayOffsetSuperscript(dayOffset: Int): String =
        com.skypulse.flighttracker.core.model.format.FlightFormatters.arrivalDayOffsetSuperscript(dayOffset)

    /** Formats arrival local time with timezone-aware day-offset superscript (e.g., `"02:40⁺¹"`). */
    fun formatArrivalTimeWithDayOffset(
        flight: Flight,
        use24HourClock: Boolean = true,
        arrEpochMs: Long = effectiveArrival(flight)
    ): String {
        val base = formatTime(arrEpochMs, flight.destination.zone, use24HourClock)
        val suffix = formatArrivalDayOffsetSuperscript(computeArrivalDayOffset(flight, arrEpochMs))
        return "$base$suffix"
    }

    /** Formats an airport's current local clock strictly from its bundled IANA [ZoneId] (100% offline). */
    fun formatAirportLocalTime(
        airport: Airport,
        nowMs: Long = System.currentTimeMillis(),
        use24HourClock: Boolean = true
    ): String = formatTime(nowMs, airport.zone, use24HourClock)

    /**
     * Compact single-line label merging destination METAR temperature (when available) with the
     * destination's live local clock: e.g. `"26°C · 12:39"` online or `"12:39 local"` offline.
     */
    fun formatDestinationWeatherTimeLabel(
        airport: Airport,
        weather: AirportWeather?,
        nowMs: Long,
        useMetricUnits: Boolean = true,
        use24HourClock: Boolean = true
    ): String {
        val localClock = formatAirportLocalTime(airport, nowMs, use24HourClock)
        val temp = weather?.formatTemperature(useMetricUnits)?.takeIf { it.isNotBlank() && it != "—" }
        return if (temp != null) "$temp · $localClock" else "$localClock local"
    }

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
     * True when [flight] is currently in an active/live phase (boarding, taxiing, airborne, or
     * on approach) and not cancelled or landed before [nowMs].
     */
    fun isActivePhase(flight: Flight, nowMs: Long): Boolean {
        if (flight.cancelled || isLandedBeforeNow(flight, nowMs)) return false
        return flight.status == FlightStatus.BOARDING ||
            flight.status == FlightStatus.DEPARTED ||
            flight.status == FlightStatus.IN_FLIGHT ||
            flight.status == FlightStatus.APPROACH
    }

    /**
     * Canonical SkyPulse flight ordering shared across Map, Flights, Passport, and default selection:
     *  1. Active / Live / In-Flight flights first (soonest arrival, tie-broken by departure).
     *  2. Upcoming non-cancelled flights next (closest departure ascending).
     *  3. Completed / Past / Cancelled flights last (most recently completed descending).
     */
    fun sortCanonical(flights: List<Flight>, nowMs: Long): List<Flight> {
        if (flights.size <= 1) return flights
        val active = ArrayList<Flight>()
        val upcoming = ArrayList<Flight>()
        val past = ArrayList<Flight>()
        for (flight in flights) {
            when {
                flight.cancelled || isLandedBeforeNow(flight, nowMs) -> past.add(flight)
                isActivePhase(flight, nowMs) -> active.add(flight)
                else -> upcoming.add(flight)
            }
        }
        active.sortWith(compareBy({ effectiveArrival(it) }, { effectiveDeparture(it) }))
        upcoming.sortBy { effectiveDeparture(it) }
        past.sortByDescending { effectiveArrival(it) }
        return ArrayList<Flight>(flights.size).apply {
            addAll(active)
            addAll(upcoming)
            addAll(past)
        }
    }

    /**
     * Picks the default flight to display: index 0 of [sortCanonical] (active first, then soonest
     * upcoming non-cancelled flight; falls back to the most recent non-cancelled past flight).
     */
    fun pickDefaultUpcomingFlight(flights: List<Flight>, nowMs: Long): Flight? {
        if (flights.isEmpty()) return null
        val ordered = sortCanonical(flights, nowMs)
        val firstNonCancelled = ordered.firstOrNull { !it.cancelled }
        return firstNonCancelled ?: ordered.first()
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
     * Returns true when a non-cancelled, non-landed flight is about to start (inside `T - leadHours`)
     * or is actively boarding/departed/in-flight/approaching.
     */
    fun isImminentOrActive(
        flight: Flight,
        nowMs: Long,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): Boolean {
        if (flight.cancelled || isLandedBeforeNow(flight, nowMs)) return false
        val windowMs = AppSettings.coerceLeadHours(leadHours) * 3_600_000L
        return when (flight.status) {
            FlightStatus.BOARDING,
            FlightStatus.DEPARTED,
            FlightStatus.IN_FLIGHT,
            FlightStatus.APPROACH -> true
            FlightStatus.LANDED,
            FlightStatus.CANCELLED -> false
            else -> nowMs >= effectiveDeparture(flight) - windowMs
        }
    }

    /**
     * Orders flights for Passport and MY FLIGHTS (delegates to [sortCanonical]):
     *  1. Active / Live / In-Flight flights first.
     *  2. Upcoming flights next (closest departure ascending).
     *  3. Past / landed (and cancelled) flights after (most recent arrival descending).
     */
    fun sortForPassport(flights: List<Flight>, nowMs: Long): List<Flight> =
        sortCanonical(flights, nowMs)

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

    /**
     * Pure-Kotlin Haversine great-circle ETA math from a fresh airborne [LiveFix].
     * Returns `null` if the fix is stale, on ground, or below 100 kts.
     */
    fun computeLiveGreatCircleEtaMs(
        live: LiveFix?,
        destination: Airport,
        nowMs: Long,
        maxStaleMs: Long = 2L * 3_600_000L
    ): Long? {
        if (live == null || live.onGround || live.speedKnots < 100) return null
        if (nowMs - live.atEpochMs > maxStaleMs || live.atEpochMs > nowMs + 5 * MINUTE) return null
        val remainingKm = greatCircleKm(live.lat, live.lon, destination.lat, destination.lon)
        val remainingNm = remainingKm / KM_PER_NM
        val approachBufferMin = when {
            remainingNm <= 30.0 -> 0.0
            remainingNm >= 180.0 -> 12.0
            else -> ((remainingNm - 30.0) / 150.0) * 12.0
        }
        val remainingMinutes = ((remainingNm / live.speedKnots.toDouble()) * 60.0 + approachBufferMin)
            .coerceIn(1.0, 24.0 * 60.0)
        return live.atEpochMs + (remainingMinutes * MINUTE).toLong()
    }

    private fun greatCircleKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
            kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
            kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        return r * 2.0 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1.0 - a))
    }
}
