package com.skypulse.flighttracker.core.storage.flights

import com.skypulse.flighttracker.core.model.flight.AircraftMetadata
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.DataProviderMode
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.PassportStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Locale
import com.skypulse.flighttracker.feature.addflight.search.FlightFactory

/** Result of an atomic smart-merge upsert batch (newly added flights + `(before, after)` updated pairs). */
data class FlightUpsertResult(
    val added: List<Flight>,
    val updated: List<Pair<Flight, Flight>>
) {
    val primaryFlightId: String?
        get() = added.firstOrNull()?.id ?: updated.firstOrNull()?.second?.id
}

internal fun normalizeFlightIdentityKey(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    val canonical = FlightFactory.normalizeFlightNumber(trimmed) ?: trimmed.uppercase(Locale.ROOT)
    return canonical.replace(Regex("[^A-Z0-9]"), "")
}

/**
 * Finds an already-saved flight matching normalized `(flightNumber, departureDate, origin, destination)`
 * (or matching flightNumber + local calendar departure date if one side lacks route codes).
 */
fun findMatchingSavedFlight(
    existingFlights: List<Flight>,
    flightNumber: String?,
    departureDate: LocalDate?,
    originIata: String?,
    destinationIata: String?
): Flight? {
    val candKey = normalizeFlightIdentityKey(flightNumber)
    if (candKey.isEmpty() || departureDate == null) return null
    val candOrg = originIata?.trim()?.uppercase(Locale.ROOT).orEmpty()
    val candDst = destinationIata?.trim()?.uppercase(Locale.ROOT).orEmpty()

    return existingFlights.firstOrNull { existing ->
        if (normalizeFlightIdentityKey(existing.flightNumber) != candKey) return@firstOrNull false
        val existingDate = Instant.ofEpochMilli(existing.departureEpochMs)
            .atZone(existing.origin.zone)
            .toLocalDate()
        if (existingDate != departureDate) return@firstOrNull false
        val existingOrg = existing.origin.iata.uppercase(Locale.ROOT)
        val existingDst = existing.destination.iata.uppercase(Locale.ROOT)
        if (candOrg.length == 3 && candDst.length == 3 && existingOrg.length == 3 && existingDst.length == 3) {
            existingOrg == candOrg && existingDst == candDst
        } else {
            true
        }
    }
}

/** Convenience overload matching an incoming [Flight] against [existingFlights]. */
fun findMatchingSavedFlight(existingFlights: List<Flight>, incoming: Flight): Flight? {
    val depDate = Instant.ofEpochMilli(incoming.departureEpochMs)
        .atZone(incoming.origin.zone)
        .toLocalDate()
    return findMatchingSavedFlight(
        existingFlights = existingFlights,
        flightNumber = incoming.flightNumber,
        departureDate = depDate,
        originIata = incoming.origin.iata,
        destinationIata = incoming.destination.iata
    )
}

/**
 * Pure, non-destructive enrichment when re-scanning a boarding pass or re-importing a flight
 * that already exists in the user's logbook:
 *  - Preserves [existing]'s `id`, live ADS-B telemetry (`live`), delay/cancel flags, and any field
 *    left blank on [incoming].
 *  - Updates operational boarding-pass fields (`seat`, `gate`, `terminal`, `boardingTimeOverride`)
 *    whenever [incoming] supplies a fresh non-blank value.
 *  - Fills blank enrichment fields (`arrivalTerminal`, `arrivalGate`, `baggageBelt`, `bookingRef`,
 *    `passengerName`, `aircraftType`, `tailNumber`, `aircraftRegistration`) from [incoming].
 */
fun mergeScannedFlightIntoExisting(existing: Flight, incoming: Flight): Flight {
    fun preferIncoming(oldVal: String, newVal: String): String =
        newVal.trim().ifBlank { oldVal }

    fun fillIfBlank(oldVal: String, newVal: String): String =
        oldVal.trim().ifBlank { newVal.trim() }

    val mergedAircraftReg = existing.aircraftRegistration?.takeIf { it.isNotBlank() }
        ?: incoming.aircraftRegistration?.takeIf { it.isNotBlank() }
        ?: incoming.tailNumber.takeIf { it.isNotBlank() }

    return existing.copy(
        terminal = preferIncoming(existing.terminal, incoming.terminal),
        gate = preferIncoming(existing.gate, incoming.gate),
        seat = preferIncoming(existing.seat, incoming.seat),
        boardingTimeOverride = preferIncoming(existing.boardingTimeOverride, incoming.boardingTimeOverride),
        arrivalTerminal = fillIfBlank(existing.arrivalTerminal, incoming.arrivalTerminal),
        arrivalGate = fillIfBlank(existing.arrivalGate, incoming.arrivalGate),
        baggageBelt = fillIfBlank(existing.baggageBelt, incoming.baggageBelt),
        bookingRef = fillIfBlank(existing.bookingRef, incoming.bookingRef),
        passengerName = fillIfBlank(existing.passengerName, incoming.passengerName),
        aircraftType = fillIfBlank(existing.aircraftType, incoming.aircraftType),
        tailNumber = fillIfBlank(existing.tailNumber, incoming.tailNumber),
        aircraftRegistration = mergedAircraftReg,
        aircraftManufacturer = existing.aircraftManufacturer?.takeIf { it.isNotBlank() } ?: incoming.aircraftManufacturer,
        aircraftOperator = existing.aircraftOperator?.takeIf { it.isNotBlank() } ?: incoming.aircraftOperator,
        aircraftPhotoUrl = existing.aircraftPhotoUrl?.takeIf { it.isNotBlank() } ?: incoming.aircraftPhotoUrl,
        icao24Hex = existing.icao24Hex?.takeIf { it.isNotBlank() } ?: incoming.icao24Hex
    )
}

/** Summarizes the fields newly added/updated by [mergeScannedFlightIntoExisting] for status toasts. */
fun describeMergedFlightChanges(before: Flight, after: Flight): String {
    val changes = buildList {
        if (after.seat != before.seat && after.seat.isNotBlank()) add("Seat ${after.seat}")
        if (after.gate != before.gate && after.gate.isNotBlank()) add("Gate ${after.gate}")
        if (after.terminal != before.terminal && after.terminal.isNotBlank()) add(after.shortTerminal)
        if (after.boardingTimeOverride != before.boardingTimeOverride && after.boardingTimeOverride.isNotBlank()) {
            add("Boards ${after.boardingTimeOverride}")
        }
        if (after.arrivalTerminal != before.arrivalTerminal && after.arrivalTerminal.isNotBlank()) {
            add("Arr ${after.shortArrivalTerminal}")
        }
        if (after.arrivalGate != before.arrivalGate && after.arrivalGate.isNotBlank()) {
            add("Arr Gate ${after.arrivalGate}")
        }
        if (after.baggageBelt != before.baggageBelt && after.baggageBelt.isNotBlank()) {
            add("Belt ${after.baggageBelt}")
        }
        if (after.bookingRef != before.bookingRef && after.bookingRef.isNotBlank()) {
            add("PNR ${after.bookingRef}")
        }
        if (after.aircraftType != before.aircraftType && after.aircraftType.isNotBlank()) {
            add(after.aircraftType)
        }
    }
    return changes.joinToString(", ")
}

/**
 * Pure helper applying user-edited operational details from Passport's quick-edit sheet onto an
 * existing [Flight] while preserving its identity (`id`), live ADS-B telemetry (`live`), and route.
 */
fun applyQuickFlightEdits(
    existing: Flight,
    departureDate: LocalDate,
    departureLocal: LocalTime,
    arrivalLocal: LocalTime?,
    terminal: String,
    gate: String,
    arrivalTerminal: String,
    arrivalGate: String,
    baggageBelt: String,
    seat: String,
    bookingRef: String,
    aircraftType: String
): Flight {
    val newDepMs = departureDate.atTime(departureLocal).atZone(existing.origin.zone).toInstant().toEpochMilli()
    val originalDurationMs = (existing.arrivalEpochMs - existing.departureEpochMs).coerceAtLeast(30 * 60_000L)
    val newArrMs = if (arrivalLocal != null) {
        var candidate = departureDate.atTime(arrivalLocal).atZone(existing.destination.zone).toInstant().toEpochMilli()
        var safety = 0
        while (candidate <= newDepMs && safety < 3) {
            candidate = departureDate.plusDays((safety + 1).toLong())
                .atTime(arrivalLocal)
                .atZone(existing.destination.zone)
                .toInstant()
                .toEpochMilli()
            safety++
        }
        if (candidate > newDepMs) candidate else newDepMs + originalDurationMs
    } else {
        newDepMs + originalDurationMs
    }

    return existing.copy(
        departureEpochMs = newDepMs,
        arrivalEpochMs = newArrMs,
        terminal = terminal.trim(),
        gate = gate.trim().uppercase(Locale.ROOT),
        arrivalTerminal = arrivalTerminal.trim(),
        arrivalGate = arrivalGate.trim().uppercase(Locale.ROOT),
        baggageBelt = baggageBelt.trim().uppercase(Locale.ROOT),
        seat = seat.trim().uppercase(Locale.ROOT),
        bookingRef = bookingRef.trim().uppercase(Locale.ROOT),
        aircraftType = aircraftType.trim()
    )
}
