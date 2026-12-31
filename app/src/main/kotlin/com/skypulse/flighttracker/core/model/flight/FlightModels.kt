package com.skypulse.flighttracker.core.model.flight

import androidx.compose.runtime.Immutable
import com.skypulse.flighttracker.R
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import com.skypulse.flighttracker.core.model.clock.FlightClock

private val ZONE_ID_CACHE = ConcurrentHashMap<String, ZoneId>()
private val TERMINAL_PREFIX_REGEX = Regex("""^(?:terminal|term\.?)\s*[-:]?\s*""", RegexOption.IGNORE_CASE)
private val TERMINAL_T_NUM_REGEX = Regex("""^[tT]\d+[a-zA-Z]?$""")
private val TERMINAL_NUM_REGEX = Regex("""^\d+[a-zA-Z]?$""")

@Immutable
@Serializable
data class Airport(
    val iata: String,
    val icao: String,
    val name: String,
    val city: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    /** IANA time-zone id (e.g. "Asia/Kolkata"). Used for all local-time display and parsing. */
    val zoneId: String = "UTC"
) {
    val zone: ZoneId
        get() = ZONE_ID_CACHE.getOrPut(zoneId) {
            runCatching { ZoneId.of(zoneId) }.getOrDefault(ZoneOffset.UTC)
        }
}

@Serializable
enum class FlightStatus(val label: String) {
    SCHEDULED("SCHEDULED"),
    BOARDING("BOARDING"),
    DEPARTED("TAXI / DEPARTED"),
    IN_FLIGHT("IN FLIGHT"),
    APPROACH("APPROACH"),
    LANDED("LANDED"),
    DELAYED("DELAYED"),
    CANCELLED("CANCELLED");

    fun labelRes(): Int = when (this) {
        SCHEDULED -> R.string.status_scheduled
        BOARDING -> R.string.status_boarding
        DEPARTED -> R.string.status_departed
        IN_FLIGHT -> R.string.status_in_flight
        APPROACH -> R.string.status_approach
        LANDED -> R.string.status_landed
        DELAYED -> R.string.status_delayed
        CANCELLED -> R.string.status_cancelled
    }
}

/** Free data sources only. No paid provider is supported. */
@Serializable
enum class DataProviderMode(val displayName: String) {
    OPENSKY("OpenSky ADS-B (free, no key)"),
    AIRLABS("AirLabs (free key, 1,000 requests / month)")
}

/** App appearance preference; follows Android system theme by default. */
@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    RED_DOT("REDdOt");

    fun labelRes(): Int = when (this) {
        SYSTEM -> R.string.theme_system
        LIGHT -> R.string.theme_light
        DARK -> R.string.theme_dark
        RED_DOT -> R.string.theme_red_dot
    }
}

/** Launcher app icon variants switched via `<activity-alias>` entries. */
@Serializable
enum class AppIconStyle(val label: String) {
    WHITE("White"),
    BLACK("Black"),
    RED_DOT("REDdOt")
}

/** Last known real-world position/telemetry for a flight, from Layer 1 ADS-B or AirLabs. */
@Immutable
@Serializable
data class LiveFix(
    val lat: Double,
    val lon: Double,
    val altitudeFeet: Int,
    val speedKnots: Int,
    val onGround: Boolean,
    /** Route progress 0..100 computed from the real position. */
    val progressPercent: Int,
    val atEpochMs: Long,
    val trackDeg: Double? = null,
    val providerName: String? = null
)

/** Optional aircraft identity & airframe metadata resolved via Layer 1/2 keyless APIs. */
@Immutable
@Serializable
data class AircraftMetadata(
    val icao24Hex: String? = null,
    val aircraftRegistration: String? = null,
    val aircraftType: String? = null,
    val aircraftManufacturer: String? = null,
    val aircraftOperator: String? = null,
    val aircraftPhotoUrl: String? = null,
    val source: String = ""
)

/** Keyless Layer 2 route lookup result from ADSBdb, adsb.lol routeset, or HexDB.io. */
@Immutable
@Serializable
data class RouteMetadata(
    val callsign: String,
    val flightNumber: String,
    val airlineCode: String,
    val airlineName: String,
    val originIata: String,
    val destinationIata: String,
    val originIcao: String? = null,
    val destinationIcao: String? = null,
    val source: String = "",
    val hasScheduleTimes: Boolean = false
)

/** Keyless Layer 3 airport METAR weather snapshot from NOAA/FAA AviationWeather.gov. */
@Immutable
@Serializable
data class AirportWeather(
    val iata: String,
    val icao: String,
    val tempCelsius: Double? = null,
    val windSpeedKnots: Int? = null,
    val windDirDegrees: Int? = null,
    val windGustKnots: Int? = null,
    val conditionSummary: String = "",
    val flightCategory: String? = null,
    val rawMetar: String? = null,
    val observedAtEpochMs: Long? = null,
    val fetchedAtEpochMs: Long = 0L
) {
    /** Formatted temperature respecting the user's metric/imperial preference. */
    fun formatTemperature(useMetricUnits: Boolean): String {
        val c = tempCelsius ?: return "—"
        return if (useMetricUnits) {
            "${c.roundToInt()}°C"
        } else {
            val f = c * 9.0 / 5.0 + 32.0
            "${f.roundToInt()}°F"
        }
    }

    /** Formatted wind speed in km/h (metric) or mph (imperial). */
    fun formatWind(useMetricUnits: Boolean): String {
        val kt = windSpeedKnots ?: return ""
        if (kt <= 0) return "Calm"
        return if (useMetricUnits) {
            "${(kt * 1.852).roundToInt()} km/h"
        } else {
            "${(kt * 1.15078).roundToInt()} mph"
        }
    }

    /** Formatted wind speed in aviation knots. */
    fun formatWindKnots(): String {
        val kt = windSpeedKnots ?: return ""
        return if (kt <= 0) "Calm" else "$kt kt"
    }

    /** Compact single-line badge label, e.g. "28°C · Clear" or "82°F · Light Rain". */
    fun compactBadgeText(useMetricUnits: Boolean): String {
        val temp = formatTemperature(useMetricUnits)
        return if (conditionSummary.isNotBlank()) "$temp · $conditionSummary" else temp
    }
}

/** A single recorded airborne ADS-B breadcrumb coordinate for the actual flown track. */
@Immutable
@Serializable
data class TrackPoint(
    val lat: Double,
    val lon: Double,
    val altFt: Int? = null,
    val atEpochMs: Long
)

/**
 * A tracked flight. Only schedule/identity/telemetry facts are persisted.
 * Everything marked [Transient] is derived from the clock by [resolve] and is never stored.
 */
@Immutable
@Serializable
data class Flight(
    val id: String,
    val flightNumber: String,
    val airlineName: String,
    val airlineCode: String,
    val origin: Airport,
    val destination: Airport,
    /** Scheduled departure / arrival as UTC instants (epoch millis). */
    val departureEpochMs: Long,
    val arrivalEpochMs: Long,
    val terminal: String = "",
    val gate: String = "",
    val arrivalTerminal: String = "",
    val arrivalGate: String = "",
    val baggageBelt: String = "",
    val seat: String = "",
    val boardingTimeOverride: String = "",
    val bookingRef: String = "",
    val passengerName: String = "",
    val aircraftType: String = "",
    val tailNumber: String = "",
    val aircraftRegistration: String? = null,
    val aircraftManufacturer: String? = null,
    val aircraftOperator: String? = null,
    val aircraftPhotoUrl: String? = null,
    val icao24Hex: String? = null,
    val delayMinutes: Int = 0,
    val cancelled: Boolean = false,
    val live: LiveFix? = null,
    val inboundAircraftNote: String = "",
    val sourceNote: String = "Manual",
    val isDemo: Boolean = false,
    val hasEstimatedTimes: Boolean = false,
    val dataSource: String? = null,
    val lastUpdatedEpochMs: Long? = null,
    val inboundDelayMinutes: Int? = null,
    val inboundOriginIata: String? = null,
    val bcbpRaw: String? = null,
    val bcbpFormat: String? = null,
    val flownTrack: List<TrackPoint> = emptyList(),

    // ---- Derived by Flight.resolve(now); never persisted ----
    @Transient val status: FlightStatus = FlightStatus.SCHEDULED,
    @Transient val progressPercent: Int = 0,
    @Transient val isPast: Boolean = false,
    @Transient val altitudeFeet: Int = 0,
    @Transient val speedKnots: Int = 0,
    @Transient val minutesToDeparture: Int = 0,
    @Transient val minutesToArrival: Int = 0,
    @Transient val liveAdvanceFraction: Double = 0.0,
    @Transient val liveEtaEpochMs: Long? = null
) {
    /** Best available aircraft registration (prefers enriched registration, falls back to legacy tailNumber). */
    val displayRegistration: String
        get() = aircraftRegistration?.takeIf { it.isNotBlank() } ?: tailNumber

    /** Concise single-line aircraft summary for cards, e.g. "Boeing 787-10 · 9V-SCA" or "B78X · 9V-SCA". */
    val displayAircraftLabel: String
        get() {
            val typePart = buildString {
                val mfr = aircraftManufacturer?.trim().orEmpty()
                val typ = aircraftType.trim()
                when {
                    mfr.isNotBlank() && typ.isNotBlank() && !typ.startsWith(mfr, ignoreCase = true) -> {
                        append(mfr).append(' ').append(typ)
                    }
                    typ.isNotBlank() -> append(typ)
                    mfr.isNotBlank() -> append(mfr)
                }
            }
            val regPart = displayRegistration.trim()
            return listOf(typePart, regPart).filter { it.isNotBlank() }.joinToString(" · ")
        }

    /** Safely merges optional Layer 1/2 aircraft metadata without clobbering existing richer data. */
    fun mergeAircraftMetadata(meta: AircraftMetadata): Flight {
        val incomingType = meta.aircraftType?.trim().orEmpty()
        val resolvedType = when {
            aircraftType.isBlank() -> incomingType
            incomingType.length > aircraftType.length && aircraftType.length <= 4 -> incomingType
            else -> aircraftType
        }
        val incomingReg = meta.aircraftRegistration?.trim()?.takeIf { it.isNotBlank() }
        val resolvedReg = aircraftRegistration?.takeIf { it.isNotBlank() }
            ?: incomingReg
            ?: tailNumber.takeIf { it.isNotBlank() }
        return copy(
            aircraftType = resolvedType,
            tailNumber = tailNumber.ifBlank { resolvedReg.orEmpty() },
            aircraftRegistration = resolvedReg,
            aircraftManufacturer = aircraftManufacturer?.takeIf { it.isNotBlank() }
                ?: meta.aircraftManufacturer?.trim()?.takeIf { it.isNotBlank() },
            aircraftOperator = aircraftOperator?.takeIf { it.isNotBlank() }
                ?: meta.aircraftOperator?.trim()?.takeIf { it.isNotBlank() },
            aircraftPhotoUrl = aircraftPhotoUrl?.takeIf { it.isNotBlank() }
                ?: meta.aircraftPhotoUrl?.trim()?.takeIf { it.isNotBlank() },
            icao24Hex = icao24Hex?.takeIf { it.isNotBlank() }
                ?: meta.icao24Hex?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }
        )
    }
    val durationMinutes: Int
        get() = ((arrivalEpochMs - departureEpochMs) / 60_000L).toInt().coerceAtLeast(1)

    val formattedDuration: String
        get() = formatDuration(durationMinutes)

    val shortTerminal: String
        get() = formatTerminalShort(terminal)

    val shortArrivalTerminal: String
        get() = formatTerminalShort(arrivalTerminal)

    val hasExplicitBoardingTime: Boolean
        get() = boardingTimeOverride.isNotBlank()

    /**
     * Boarding time in "HH:mm" at origin local time. Uses [boardingTimeOverride] if provided
     * (e.g. from a scanned boarding pass), otherwise derives `effectiveDeparture - 45m`.
     */
    val boardingTime: String
        get() = boardingTimeOverride.ifBlank {
            val boardingMs = FlightClock.effectiveDeparture(this) - FlightClock.BOARDING_WINDOW_MIN * 60_000L
            TIME_FMT.format(Instant.ofEpochMilli(boardingMs).atZone(origin.zone))
        }

    val liveLat: Double? get() = live?.lat
    val liveLon: Double? get() = live?.lon

    val isOnTime: Boolean
        get() = delayMinutes <= 0 && status != FlightStatus.DELAYED && status != FlightStatus.CANCELLED

    /** Local departure date at the origin airport, e.g. "17 Dec 2026". */
    val flightDate: String
        get() = DATE_FMT.format(Instant.ofEpochMilli(departureEpochMs).atZone(origin.zone))

    /** Local departure time at origin (including delay), 24h "HH:mm". */
    val departureTime: String
        get() = formatDepartureTime(use24HourClock = true)

    /** Local arrival time at destination (including delay), 24h "HH:mm". */
    val arrivalTime: String
        get() = formatArrivalTime(use24HourClock = true)

    /** Formatted departure time at origin respecting [use24HourClock]. */
    fun formatDepartureTime(use24HourClock: Boolean = true): String =
        FlightClock.formatTime(FlightClock.effectiveDeparture(this), origin.zone, use24HourClock)

    /** Formatted arrival time at destination respecting [use24HourClock]. */
    fun formatArrivalTime(use24HourClock: Boolean = true): String =
        FlightClock.formatTime(FlightClock.effectiveArrival(this), destination.zone, use24HourClock)

    /** Formatted boarding time at origin respecting [use24HourClock]. */
    fun formatBoardingTime(use24HourClock: Boolean = true): String {
        if (boardingTimeOverride.isNotBlank()) {
            return FlightClock.formatClockString(boardingTimeOverride, use24HourClock)
        }
        val boardingMs = FlightClock.effectiveDeparture(this) - FlightClock.BOARDING_WINDOW_MIN * 60_000L
        return FlightClock.formatTime(boardingMs, origin.zone, use24HourClock)
    }

    val remainingMinutes: Int get() = minutesToArrival.coerceAtLeast(0)

    val formattedTimeRemaining: String
        get() = when (status) {
            FlightStatus.LANDED -> "Landed"
            FlightStatus.CANCELLED -> "Cancelled"
            FlightStatus.SCHEDULED, FlightStatus.DELAYED -> "Departs in ${formatDuration(minutesToDeparture)}"
            FlightStatus.BOARDING -> "Boarding"
            else -> "${formatDuration(remainingMinutes.coerceAtLeast(1))} left"
        }

    /** True during the standard online check-in window (T−24h to T−3h) before departure. */
    val isCheckInOpen: Boolean
        get() = status == FlightStatus.SCHEDULED && !isPast && minutesToDeparture in 181..1440

    /**
     * Very short text for the Now Bar chip. Android/Samsung truncate it to ~7 characters,
     * so keep it compact.
     */
    val compactNowBarText: String
        get() = when (status) {
            FlightStatus.BOARDING -> gate.ifBlank { "Boarding" }.take(7)
            FlightStatus.DEPARTED, FlightStatus.IN_FLIGHT, FlightStatus.APPROACH -> compactDuration(remainingMinutes.coerceAtLeast(1))
            FlightStatus.DELAYED -> "+${delayMinutes}m"
            FlightStatus.LANDED -> baggageBelt.takeIf { it.isNotBlank() }
                ?.let { "Belt ${it.filter(Char::isLetterOrDigit)}".take(7) } ?: "Landed"
            FlightStatus.CANCELLED -> "Cancel"
            FlightStatus.SCHEDULED -> compactDuration(minutesToDeparture.coerceAtLeast(1))
        }

    companion object {
        private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)
        private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

        fun formatDuration(totalMinutes: Int): String {
            val mins = totalMinutes.coerceAtLeast(0)
            val d = mins / (24 * 60)
            val h = (mins % (24 * 60)) / 60
            val m = mins % 60
            return when {
                d > 0 -> "${d}d ${h}h"
                h > 0 -> "${h}h ${m}m"
                else -> "${m}m"
            }
        }

        fun compactDuration(totalMinutes: Int): String {
            val d = totalMinutes / (24 * 60)
            val h = (totalMinutes % (24 * 60)) / 60
            val m = totalMinutes % 60
            return when {
                d > 0 -> "${d}d${h}h"
                h > 0 -> "${h}h${m.toString().padStart(2, '0')}"
                else -> "${m}m"
            }
        }
    }
}

/**
 * Formats verbose terminal strings into compact boarding-card labels:
 * e.g. "Terminal 5" -> "T5", "Term. 2A" -> "T2A", "8" -> "T8", "T3" -> "T3", "" -> "—".
 */
fun formatTerminalShort(raw: String): String {
    val cleaned = raw.trim()
    if (cleaned.isEmpty()) return "—"
    val stripped = cleaned
        .replace(TERMINAL_PREFIX_REGEX, "")
        .trim()
    if (stripped.isEmpty()) return cleaned
    return when {
        TERMINAL_T_NUM_REGEX.matches(stripped) -> stripped.uppercase(Locale.ROOT)
        TERMINAL_NUM_REGEX.matches(stripped) -> "T${stripped.uppercase(Locale.ROOT)}"
        else -> stripped
    }
}

@Immutable
@Serializable
data class AppSettings(
    val providerMode: DataProviderMode = DataProviderMode.OPENSKY,
    /** Held in the Android Keystore-encrypted store, never written to the settings JSON. */
    @Transient val apiKey: String = "",
    /** Optional secondary AirLabs backup key for automatic HTTP 429 / quota failover (`skypulse_key_airlabs_secondary_v1.bin`). */
    @Transient val secondaryAirLabsApiKey: String = "",
    /** Optional OAG Flight Info API key held in Android Keystore (`skypulse_key_oag_v1.bin`). */
    @Transient val oagApiKey: String = "",
    /** Hidden power-user flag unlocked by tapping Version 5x in Settings -> About. */
    val powerUserMode: Boolean = false,
    val useMetricUnits: Boolean = true,
    /** While a flight is pinned, refresh telemetry from the free provider at a safe interval. */
    val autoSyncLiveNotification: Boolean = true,
    /** Tracks whether a build-provided default key was already seeded so user edits/clears are respected. */
    val defaultKeySeeded: Boolean = false,
    /** UTC year-month ("YYYY-MM") for monthly AirLabs quota tracking. */
    val airLabsQuotaMonth: String = "",
    val airLabsRequestsUsed: Int = 0,
    val airLabsMonthlyLimit: Int = 1000,
    val airLabsRemainingFromApi: Int? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Selected home-screen launcher icon variant (White / Black / REDdOt). Defaults to White for old JSON. */
    val appIconStyle: AppIconStyle = AppIconStyle.WHITE,
    val onboardingDismissed: Boolean = false,
    /** Explicit user opt-in via "Load Sample Flights" so Release never leaks Debug demo flights. */
    val demoFlightsOptIn: Boolean = false,
    /** Swaps heavy backdrop blur for lightweight translucent frosted scrims to save battery/GPU. */
    val reducedBlur: Boolean = false,
    /** Skips the launch animation and snaps transitions (ORed with the system animation scale). Defaults off for old JSON. */
    val simplerAnimations: Boolean = false,
    /** Slows live map motion and foreground refreshes to save battery (ORed with Android power-save mode). Defaults off for old JSON. */
    val batterySaver: Boolean = false,
    /** Airline-standard 24-hour clock by default; switch off for 12-hour AM/PM display. */
    val use24HourClock: Boolean = true,
    /** Opt-in stronger card edges and brighter/deeper secondary labels. Defaults off for old JSON. */
    val extraContrast: Boolean = false,
    /** Enables subtle haptic ticks on pill scrubbing, PNR copy, and actions. Defaults on for old JSON. */
    val hapticFeedback: Boolean = true,
    /** Hours before departure when Auto Live Updates & telemetry tracking begin (`3`, `6`, `12`, or `24`). */
    val autoLiveLeadHours: Int = DEFAULT_AUTO_LIVE_LEAD_HOURS,
    /** Currently selected flight id synced from FlightsScreen so home-screen widgets match the user's focus. */
    val selectedFlightId: String? = null
) {
    /** Clamped lead time guaranteed to be one of [AUTO_LIVE_LEAD_HOUR_OPTIONS]. */
    val effectiveAutoLiveLeadHours: Int
        get() = coerceLeadHours(autoLiveLeadHours)

    companion object {
        const val DEFAULT_AUTO_LIVE_LEAD_HOURS: Int = 3
        val AUTO_LIVE_LEAD_HOUR_OPTIONS: List<Int> = listOf(3, 6, 12, 24)

        /** Safely clamps any persisted or external lead-hour value onto [AUTO_LIVE_LEAD_HOUR_OPTIONS]. */
        fun coerceLeadHours(hours: Int): Int {
            if (hours in AUTO_LIVE_LEAD_HOUR_OPTIONS) return hours
            val clamped = hours.coerceIn(AUTO_LIVE_LEAD_HOUR_OPTIONS.first(), AUTO_LIVE_LEAD_HOUR_OPTIONS.last())
            return AUTO_LIVE_LEAD_HOUR_OPTIONS.minBy { kotlin.math.abs(it - clamped) }
        }
    }
}

@Immutable
data class PassportStats(
    val totalFlights: Int,
    val upcomingFlights: Int,
    val totalDistanceKm: Double,
    val totalHours: Double,
    val uniqueAirports: Int,
    val uniqueAirlines: Int,
    val uniqueCountries: Int,
    val earthOrbits: Double,
    val longestRouteLabel: String
) {
    companion object {
        val EMPTY = PassportStats(0, 0, 0.0, 0.0, 0, 0, 0, 0.0, "—")
    }
}

@Immutable
data class ParsedTicketResult(
    val flightNumber: String?,
    val originIata: String?,
    val destinationIata: String?,
    val flightDate: LocalDate?,
    val seat: String?,
    val boardingTime: String? = null,
    val bookingRef: String?,
    val passengerName: String?,
    val rawSummary: String,
    val parsedFromBarcode: Boolean
)
