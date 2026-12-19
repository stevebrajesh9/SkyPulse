package com.skypulse.flighttracker.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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
        get() = runCatching { ZoneId.of(zoneId) }.getOrDefault(ZoneId.of("UTC"))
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
    CANCELLED("CANCELLED")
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
    DARK("Dark")
}

/** Last known real-world position/telemetry for a flight, from OpenSky or AirLabs. */
@Serializable
data class LiveFix(
    val lat: Double,
    val lon: Double,
    val altitudeFeet: Int,
    val speedKnots: Int,
    val onGround: Boolean,
    /** Route progress 0..100 computed from the real position. */
    val progressPercent: Int,
    val atEpochMs: Long
)

/**
 * A tracked flight. Only schedule/identity/telemetry facts are persisted.
 * Everything marked [Transient] is derived from the clock by [resolve] and is never stored.
 */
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
    val delayMinutes: Int = 0,
    val cancelled: Boolean = false,
    val live: LiveFix? = null,
    val inboundAircraftNote: String = "",
    val sourceNote: String = "Manual",
    val isDemo: Boolean = false,

    // ---- Derived by Flight.resolve(now); never persisted ----
    @Transient val status: FlightStatus = FlightStatus.SCHEDULED,
    @Transient val progressPercent: Int = 0,
    @Transient val isPast: Boolean = false,
    @Transient val altitudeFeet: Int = 0,
    @Transient val speedKnots: Int = 0,
    @Transient val minutesToDeparture: Int = 0,
    @Transient val minutesToArrival: Int = 0,
    @Transient val liveAdvanceFraction: Double = 0.0
) {
    val durationMinutes: Int
        get() = ((arrivalEpochMs - departureEpochMs) / 60_000L).toInt().coerceAtLeast(1)

    val formattedDuration: String
        get() = formatDuration(durationMinutes)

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
        get() = TIME_FMT.format(Instant.ofEpochMilli(departureEpochMs + delayMinutes * 60_000L).atZone(origin.zone))

    /** Local arrival time at destination (including delay), 24h "HH:mm". */
    val arrivalTime: String
        get() = TIME_FMT.format(Instant.ofEpochMilli(arrivalEpochMs + delayMinutes * 60_000L).atZone(destination.zone))

    val remainingMinutes: Int get() = minutesToArrival.coerceAtLeast(0)

    val formattedTimeRemaining: String
        get() = when (status) {
            FlightStatus.LANDED -> "Landed"
            FlightStatus.CANCELLED -> "Cancelled"
            FlightStatus.SCHEDULED, FlightStatus.DELAYED -> "Departs in ${formatDuration(minutesToDeparture)}"
            FlightStatus.BOARDING -> "Boarding"
            else -> "${formatDuration(remainingMinutes.coerceAtLeast(1))} left"
        }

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

@Serializable
data class AppSettings(
    val providerMode: DataProviderMode = DataProviderMode.OPENSKY,
    /** Held in the Android Keystore-encrypted store, never written to the settings JSON. */
    @Transient val apiKey: String = "",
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
    val onboardingDismissed: Boolean = false,
    /** Explicit user opt-in via "Load Sample Flights" so Release never leaks Debug demo flights. */
    val demoFlightsOptIn: Boolean = false
)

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
