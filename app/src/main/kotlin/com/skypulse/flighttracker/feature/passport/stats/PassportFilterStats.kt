package com.skypulse.flighttracker.feature.passport.stats

import androidx.compose.runtime.Immutable
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.PassportStats
import java.time.Instant
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Active filter state for the Passport logbook and stats view. */
@Immutable
data class PassportFilter(
    val year: Int? = null,
    val airline: String? = null,
    val aircraft: String? = null,
    val airportIata: String? = null
) {
    val isActive: Boolean
        get() = year != null || airline != null || aircraft != null || airportIata != null

    fun matches(flight: Flight): Boolean {
        if (year != null) {
            val flightYear = Instant.ofEpochMilli(flight.departureEpochMs).atZone(flight.origin.zone).year
            if (flightYear != year) return false
        }
        if (airline != null && !flight.airlineName.equals(airline, ignoreCase = true) &&
            !flight.airlineCode.equals(airline, ignoreCase = true)
        ) return false
        if (aircraft != null && !flight.aircraftType.trim().equals(aircraft, ignoreCase = true)) return false
        if (airportIata != null &&
            !flight.origin.iata.equals(airportIata, ignoreCase = true) &&
            !flight.destination.iata.equals(airportIata, ignoreCase = true)
        ) return false
        return true
    }
}

@Immutable
data class AirportStatRow(
    val iata: String,
    val city: String,
    val visits: Int,
    val country: String = ""
)

@Immutable
data class AirlineStatRow(
    val code: String,
    val name: String,
    val flights: Int,
    val distanceKm: Double
)

@Immutable
data class AircraftStatRow(val label: String, val flights: Int)

@Immutable
data class FlightRecordHighlight(
    val originIata: String,
    val destinationIata: String,
    val distanceKm: Double? = null,
    val durationMinutes: Int? = null,
    val count: Int? = null
)

@Immutable
data class PassportBreakdown(
    val topAirports: List<AirportStatRow> = emptyList(),
    val topAirlines: List<AirlineStatRow> = emptyList(),
    val topAircraft: List<AircraftStatRow> = emptyList(),
    val longestFlightLabel: String = "—",
    val shortestFlightLabel: String = "—",
    val mostFlownRouteLabel: String = "—",
    val longestFlightRecord: FlightRecordHighlight? = null,
    val shortestFlightRecord: FlightRecordHighlight? = null,
    val mostFlownRouteRecord: FlightRecordHighlight? = null
)

/**
 * Pure-Kotlin Passport filter and App in the Air–style breakdown calculations.
 * Zero Android dependencies so every formula is deterministically unit-testable.
 */
object PassportFilterStats {

    const val EARTH_CIRCUMFERENCE_KM = 40_075.0
    const val EARTH_TO_MOON_KM = 384_400.0
    private val WHITESPACE_REGEX = Regex("\\s+")

    /** Proportional bar fill fraction (`0f..1f`) scaled cleanly against the #1 leader value. */
    fun proportionalRatio(value: Int, maxValue: Int): Float {
        if (maxValue <= 0 || value <= 0) return 0f
        return (value.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
    }

    /** Number of full Earth equatorial circumferences flown. */
    fun earthOrbits(distanceKm: Double): Double =
        (distanceKm.coerceAtLeast(0.0)) / EARTH_CIRCUMFERENCE_KM

    /** Percentage of the mean Earth-to-Moon distance (`384,400 km`) flown. */
    fun percentToMoon(distanceKm: Double): Double =
        ((distanceKm.coerceAtLeast(0.0)) / EARTH_TO_MOON_KM) * 100.0

    /** Compact deterministic distance comparison label for the Passport Stats hero pill. */
    fun distanceComparisonLabel(distanceKm: Double): String {
        val safeKm = distanceKm.coerceAtLeast(0.0)
        if (safeKm <= 0.0) return "Ready for takeoff"
        val orbits = earthOrbits(safeKm)
        val moonPct = percentToMoon(safeKm)
        return String.format(Locale.US, "%.2fx around Earth · %.1f%% to the Moon", orbits, moonPct)
    }

    /** 2-letter uppercase monogram for airline badges. */
    fun airlineMonogram(code: String, name: String): String {
        val cleanCode = code.trim().uppercase(Locale.US).filter { it.isLetterOrDigit() }
        if (cleanCode.length >= 2) return cleanCode.take(2)
        val words = name.trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
        return when {
            words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase(Locale.US)
            words.size == 1 -> words[0].take(2).uppercase(Locale.US)
            else -> "FL"
        }
    }

    /** Deterministic 0..4 color bucket index for airline monograms. */
    fun airlineAccentBucket(key: String): Int =
        abs(key.uppercase(Locale.US).hashCode()) % 5

    /** Maps common country names or 2-letter ISO codes to flag emojis (falls back cleanly to globe). */
    fun countryFlagEmoji(country: String): String {
        val trimmed = country.trim()
        if (trimmed.isEmpty()) return "✈️"
        val iso2 = if (trimmed.length == 2 && trimmed.all { it.isLetter() }) {
            trimmed.uppercase(Locale.US)
        } else {
            COUNTRY_TO_ISO2[trimmed.lowercase(Locale.US)]
        }
        if (iso2 == null || iso2.length != 2) return "🌍"
        val first = Character.toChars(0x1F1E6 + (iso2[0] - 'A'))
        val second = Character.toChars(0x1F1E6 + (iso2[1] - 'A'))
        return String(first) + String(second)
    }

    private val COUNTRY_TO_ISO2: Map<String, String> = mapOf(
        "india" to "IN",
        "singapore" to "SG",
        "united arab emirates" to "AE",
        "uae" to "AE",
        "australia" to "AU",
        "united states" to "US",
        "usa" to "US",
        "united states of america" to "US",
        "united kingdom" to "GB",
        "uk" to "GB",
        "great britain" to "GB",
        "germany" to "DE",
        "france" to "FR",
        "japan" to "JP",
        "china" to "CN",
        "qatar" to "QA",
        "netherlands" to "NL",
        "thailand" to "TH",
        "malaysia" to "MY",
        "south korea" to "KR",
        "korea" to "KR",
        "hong kong" to "HK",
        "canada" to "CA",
        "switzerland" to "CH",
        "italy" to "IT",
        "spain" to "ES",
        "brazil" to "BR",
        "turkey" to "TR",
        "türkiye" to "TR",
        "new zealand" to "NZ",
        "indonesia" to "ID",
        "vietnam" to "VN",
        "philippines" to "PH",
        "sri lanka" to "LK",
        "maldives" to "MV",
        "oman" to "OM",
        "saudi arabia" to "SA",
        "bahrain" to "BH",
        "kuwait" to "KW",
        "ireland" to "IE",
        "portugal" to "PT",
        "austria" to "AT",
        "belgium" to "BE",
        "sweden" to "SE",
        "norway" to "NO",
        "denmark" to "DK",
        "finland" to "FI",
        "poland" to "PL",
        "greece" to "GR",
        "mexico" to "MX",
        "south africa" to "ZA",
        "egypt" to "EG",
        "taiwan" to "TW"
    )

    fun availableYears(flights: List<Flight>): List<Int> =
        flights.map { Instant.ofEpochMilli(it.departureEpochMs).atZone(it.origin.zone).year }
            .distinct()
            .sortedDescending()

    fun availableAirlines(flights: List<Flight>): List<String> =
        flights.map { it.airlineName.ifBlank { it.airlineCode } }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    fun availableAircraft(flights: List<Flight>): List<String> =
        flights.map { it.aircraftType.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    fun availableAirports(flights: List<Flight>): List<String> =
        flights.flatMap { listOf(it.origin.iata, it.destination.iata) }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

    fun filterFlights(flights: List<Flight>, filter: PassportFilter): List<Flight> =
        if (!filter.isActive) flights else flights.filter(filter::matches)

    fun computeStats(completedFlights: List<Flight>, upcomingFlights: Int): PassportStats {
        if (completedFlights.isEmpty()) {
            return PassportStats.EMPTY.copy(upcomingFlights = upcomingFlights)
        }
        var totalDistance = 0.0
        var totalMinutes = 0L
        var longestKm = -1.0
        var longestLabel = "—"
        val airports = mutableSetOf<String>()
        val airlines = mutableSetOf<String>()
        val countries = mutableSetOf<String>()

        for (f in completedFlights) {
            val km = AirportDirectory.distanceKm(f.origin.lat, f.origin.lon, f.destination.lat, f.destination.lon)
            totalDistance += km
            totalMinutes += f.durationMinutes.coerceAtLeast(1)
            if (km > longestKm) {
                longestKm = km
                longestLabel = "${f.origin.iata} → ${f.destination.iata} (${km.roundToInt()} km)"
            }
            airports.add(f.origin.iata)
            airports.add(f.destination.iata)
            if (f.airlineCode.isNotBlank()) airlines.add(f.airlineCode)
            else if (f.airlineName.isNotBlank()) airlines.add(f.airlineName)
            if (f.origin.country.isNotBlank()) countries.add(f.origin.country)
            if (f.destination.country.isNotBlank()) countries.add(f.destination.country)
        }

        return PassportStats(
            totalFlights = completedFlights.size,
            upcomingFlights = upcomingFlights,
            totalDistanceKm = totalDistance,
            totalHours = totalMinutes / 60.0,
            uniqueAirports = airports.size,
            uniqueAirlines = airlines.size,
            uniqueCountries = countries.size,
            earthOrbits = earthOrbits(totalDistance),
            longestRouteLabel = longestLabel
        )
    }

    fun computeBreakdown(completedFlights: List<Flight>): PassportBreakdown {
        if (completedFlights.isEmpty()) return PassportBreakdown()

        val airportCounts = mutableMapOf<String, Triple<String, String, Int>>()
        val airlineMap = mutableMapOf<String, Triple<String, Int, Double>>()
        val aircraftCounts = mutableMapOf<String, Int>()
        val routeCounts = mutableMapOf<Pair<String, String>, Int>()

        var longestFlight: Pair<Flight, Double>? = null
        var shortestFlight: Pair<Flight, Double>? = null

        for (f in completedFlights) {
            val km = AirportDirectory.distanceKm(f.origin.lat, f.origin.lon, f.destination.lat, f.destination.lon)
            val routePair = f.origin.iata to f.destination.iata
            routeCounts[routePair] = (routeCounts[routePair] ?: 0) + 1

            if (longestFlight == null || km > longestFlight.second) {
                longestFlight = f to km
            }
            if (shortestFlight == null || km < shortestFlight.second) {
                shortestFlight = f to km
            }

            listOf(f.origin, f.destination).forEach { ap ->
                val cur = airportCounts[ap.iata]
                val city = cur?.first?.ifBlank { ap.city } ?: ap.city.ifBlank { ap.iata }
                val country = cur?.second?.ifBlank { ap.country } ?: ap.country
                airportCounts[ap.iata] = Triple(city, country, (cur?.third ?: 0) + 1)
            }

            val alKey = f.airlineName.ifBlank { f.airlineCode }.ifBlank { "Unknown" }
            val alCur = airlineMap[alKey]
            airlineMap[alKey] = Triple(
                f.airlineCode.ifBlank { alCur?.first.orEmpty() },
                (alCur?.second ?: 0) + 1,
                (alCur?.third ?: 0.0) + km
            )

            val ac = f.aircraftType.trim()
            if (ac.isNotBlank() && !ac.equals("unknown", ignoreCase = true)) {
                aircraftCounts[ac] = (aircraftCounts[ac] ?: 0) + 1
            }
        }

        val topAirports = airportCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Triple<String, String, Int>>> { it.value.third }.thenBy { it.key })
            .take(5)
            .map {
                AirportStatRow(
                    iata = it.key,
                    city = it.value.first,
                    visits = it.value.third,
                    country = it.value.second
                )
            }

        val topAirlines = airlineMap.entries
            .sortedWith(compareByDescending<Map.Entry<String, Triple<String, Int, Double>>> { it.value.second }.thenByDescending { it.value.third })
            .take(5)
            .map { AirlineStatRow(code = it.value.first, name = it.key, flights = it.value.second, distanceKm = it.value.third) }

        val topAircraft = aircraftCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(5)
            .map { AircraftStatRow(label = it.key, flights = it.value) }

        val topRoute = routeCounts.entries.maxByOrNull { it.value }
        val mostFlownLabel = topRoute?.let { "${it.key.first} → ${it.key.second} (${it.value}x)" } ?: "—"

        val longestRecord = longestFlight?.let { (f, km) ->
            FlightRecordHighlight(
                originIata = f.origin.iata,
                destinationIata = f.destination.iata,
                distanceKm = km,
                durationMinutes = f.durationMinutes.takeIf { it > 0 }
            )
        }
        val shortestRecord = shortestFlight?.let { (f, km) ->
            FlightRecordHighlight(
                originIata = f.origin.iata,
                destinationIata = f.destination.iata,
                distanceKm = km,
                durationMinutes = f.durationMinutes.takeIf { it > 0 }
            )
        }
        val mostFlownRecord = topRoute?.let { (pair, count) ->
            FlightRecordHighlight(
                originIata = pair.first,
                destinationIata = pair.second,
                count = count
            )
        }

        return PassportBreakdown(
            topAirports = topAirports,
            topAirlines = topAirlines,
            topAircraft = topAircraft,
            longestFlightLabel = longestFlight?.let { "${it.first.origin.iata} → ${it.first.destination.iata} (${it.second.roundToInt()} km)" } ?: "—",
            shortestFlightLabel = shortestFlight?.let { "${it.first.origin.iata} → ${it.first.destination.iata} (${it.second.roundToInt()} km)" } ?: "—",
            mostFlownRouteLabel = mostFlownLabel,
            longestFlightRecord = longestRecord,
            shortestFlightRecord = shortestRecord,
            mostFlownRouteRecord = mostFlownRecord
        )
    }
}
