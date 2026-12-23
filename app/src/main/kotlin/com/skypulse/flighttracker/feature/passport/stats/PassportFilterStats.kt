package com.skypulse.flighttracker.feature.passport.stats

import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.PassportStats
import java.time.Instant
import kotlin.math.roundToInt

/** Active filter state for the Passport logbook and stats view. */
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

data class AirportStatRow(val iata: String, val city: String, val visits: Int)
data class AirlineStatRow(val code: String, val name: String, val flights: Int, val distanceKm: Double)
data class AircraftStatRow(val label: String, val flights: Int)

data class PassportBreakdown(
    val topAirports: List<AirportStatRow> = emptyList(),
    val topAirlines: List<AirlineStatRow> = emptyList(),
    val topAircraft: List<AircraftStatRow> = emptyList(),
    val longestFlightLabel: String = "—",
    val shortestFlightLabel: String = "—",
    val mostFlownRouteLabel: String = "—"
)

/**
 * Pure-Kotlin Passport filter and App in the Air–style breakdown calculations.
 * Zero Android dependencies so every formula is deterministically unit-testable.
 */
object PassportFilterStats {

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
            earthOrbits = totalDistance / 40_075.0,
            longestRouteLabel = longestLabel
        )
    }

    fun computeBreakdown(completedFlights: List<Flight>): PassportBreakdown {
        if (completedFlights.isEmpty()) return PassportBreakdown()

        val airportCounts = mutableMapOf<String, Pair<String, Int>>()
        val airlineMap = mutableMapOf<String, Triple<String, Int, Double>>()
        val aircraftCounts = mutableMapOf<String, Int>()
        val routeCounts = mutableMapOf<String, Int>()

        var longestFlight: Pair<String, Double>? = null
        var shortestFlight: Pair<String, Double>? = null

        for (f in completedFlights) {
            val km = AirportDirectory.distanceKm(f.origin.lat, f.origin.lon, f.destination.lat, f.destination.lon)
            val routeKey = "${f.origin.iata} → ${f.destination.iata}"
            routeCounts[routeKey] = (routeCounts[routeKey] ?: 0) + 1

            if (longestFlight == null || km > longestFlight.second) {
                longestFlight = routeKey to km
            }
            if (shortestFlight == null || km < shortestFlight.second) {
                shortestFlight = routeKey to km
            }

            listOf(f.origin, f.destination).forEach { ap ->
                val cur = airportCounts[ap.iata]
                airportCounts[ap.iata] = (cur?.first ?: ap.city.ifBlank { ap.iata }) to ((cur?.second ?: 0) + 1)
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
            .sortedWith(compareByDescending<Map.Entry<String, Pair<String, Int>>> { it.value.second }.thenBy { it.key })
            .take(5)
            .map { AirportStatRow(iata = it.key, city = it.value.first, visits = it.value.second) }

        val topAirlines = airlineMap.entries
            .sortedWith(compareByDescending<Map.Entry<String, Triple<String, Int, Double>>> { it.value.second }.thenByDescending { it.value.third })
            .take(5)
            .map { AirlineStatRow(code = it.value.first, name = it.key, flights = it.value.second, distanceKm = it.value.third) }

        val topAircraft = aircraftCounts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(5)
            .map { AircraftStatRow(label = it.key, flights = it.value) }

        val mostFlown = routeCounts.entries.maxByOrNull { it.value }
            ?.let { "${it.key} (${it.value}x)" } ?: "—"

        return PassportBreakdown(
            topAirports = topAirports,
            topAirlines = topAirlines,
            topAircraft = topAircraft,
            longestFlightLabel = longestFlight?.let { "${it.first} (${it.second.roundToInt()} km)" } ?: "—",
            shortestFlightLabel = shortestFlight?.let { "${it.first} (${it.second.roundToInt()} km)" } ?: "—",
            mostFlownRouteLabel = mostFlown
        )
    }
}
