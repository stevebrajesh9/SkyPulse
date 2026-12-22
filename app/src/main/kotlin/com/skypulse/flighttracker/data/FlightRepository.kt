package com.skypulse.flighttracker.data

import com.skypulse.flighttracker.model.AircraftMetadata
import com.skypulse.flighttracker.model.AppSettings
import com.skypulse.flighttracker.model.DataProviderMode
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.PassportStats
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

/** Result of an atomic smart-merge upsert batch (newly added flights + `(before, after)` updated pairs). */
data class FlightUpsertResult(
    val added: List<Flight>,
    val updated: List<Pair<Flight, Flight>>
) {
    val primaryFlightId: String?
        get() = added.firstOrNull()?.id ?: updated.firstOrNull()?.second?.id
}

private fun normalizeFlightIdentityKey(raw: String?): String {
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

/**
 * Single source of truth for saved flights and settings.
 *
 * Safety guarantees:
 *  - Writes are atomic (temp file + move) and serialised by a [Mutex].
 *  - A corrupt flights file is moved aside (`*.corrupt-<time>`) and never silently replaced by demo data.
 *  - Demo flights are seeded only on the very first launch (or when the user asks to restore them).
 *  - The API key lives in a [SecretStore] (Android Keystore), never in the settings JSON.
 */
class FlightRepository(
    private val dir: File,
    private val secrets: SecretStore,
    private val defaultApiKey: String = "",
    private val seedDemoOnFirstLaunch: Boolean = false,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    private val flightsFile = File(dir, "skypulse_flights_v2.json")
    private val settingsFile = File(dir, "skypulse_settings_v2.json")
    private val mutex = Mutex()

    private val _flights = MutableStateFlow<List<Flight>>(emptyList())
    val flights: StateFlow<List<Flight>> = _flights.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    /** One-shot startup message (e.g. "unreadable flights file was backed up"). */
    val notice: StateFlow<String?> = _notice.asStateFlow()

    fun consumeNotice() {
        _notice.value = null
    }

    suspend fun initialize() = withContext(Dispatchers.IO) {
        mutex.withLock {
            dir.mkdirs()
            val stored: AppSettings? = if (settingsFile.exists()) {
                runCatching { json.decodeFromString<AppSettings>(settingsFile.readText()) }.getOrNull()
            } else {
                val legacy = LegacyMigration.migrateSettings(dir)
                if (legacy != null) {
                    if (legacy.apiKey.isNotBlank()) secrets.write(legacy.apiKey)
                    writeAtomically(settingsFile, json.encodeToString(legacy))
                }
                legacy
            }
            var resolvedSettings = stored ?: AppSettings()
            var secretKey = secrets.read()
            // One-time auto-seed from local.properties BuildConfig so the user never has to type it on-device.
            if (secretKey.isBlank() && defaultApiKey.isNotBlank() && !resolvedSettings.defaultKeySeeded) {
                secrets.write(defaultApiKey)
                secretKey = defaultApiKey
                resolvedSettings = resolvedSettings.copy(
                    providerMode = DataProviderMode.AIRLABS,
                    defaultKeySeeded = true
                )
                writeAtomically(settingsFile, json.encodeToString(resolvedSettings))
            }
            _settings.value = resolvedSettings.copy(apiKey = secretKey)

            when (val result = readFlightsFile()) {
                is ReadResult.Ok -> {
                    val loaded = result.flights
                    if (!seedDemoOnFirstLaunch && !resolvedSettings.demoFlightsOptIn) {
                        val cleaned = loaded.filterNot { it.isDemo || it.id.startsWith("demo-") }
                        if (cleaned.size != loaded.size) {
                            _flights.value = cleaned
                            writeAtomically(flightsFile, json.encodeToString(cleaned))
                        } else {
                            _flights.value = loaded
                        }
                    } else {
                        _flights.value = loaded
                    }
                }
                is ReadResult.Corrupt -> {
                    val backup = File(dir, "${flightsFile.name}.corrupt-${nowMs()}")
                    runCatching { Files.move(flightsFile.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING) }
                    _flights.value = emptyList()
                    _notice.value = "Your flights file was unreadable. A copy was saved as ${backup.name}."
                }
                ReadResult.Missing -> {
                    val migrated = LegacyMigration.migrateFlights(dir)
                    val initial = when {
                        migrated.isNotEmpty() -> migrated
                        seedDemoOnFirstLaunch -> DemoFlights.build(nowMs())
                        else -> emptyList()
                    }
                    _flights.value = initial
                    writeAtomically(flightsFile, json.encodeToString(initial))
                }
            }
        }
    }

    suspend fun addFlight(flight: Flight) = mutate { listOf(flight) + it }

    /** Atomically prepends multiple flights in a single disk write (e.g., multi-leg PDF, CSV, or calendar batch import). */
    suspend fun addFlights(flights: List<Flight>) {
        if (flights.isEmpty()) return
        mutate { existing -> flights + existing }
    }

    /**
     * Atomically upserts incoming flights: matching saved flights are non-destructively enriched
     * via [mergeScannedFlightIntoExisting], while unmatched flights are prepended as new entries.
     */
    suspend fun upsertFlights(incomingFlights: List<Flight>): FlightUpsertResult {
        if (incomingFlights.isEmpty()) return FlightUpsertResult(emptyList(), emptyList())
        val added = mutableListOf<Flight>()
        val updated = mutableListOf<Pair<Flight, Flight>>()
        mutate { existing ->
            val mutable = existing.toMutableList()
            for (incoming in incomingFlights) {
                val match = findMatchingSavedFlight(mutable, incoming)
                if (match != null) {
                    val idx = mutable.indexOfFirst { it.id == match.id }
                    if (idx >= 0) {
                        val merged = mergeScannedFlightIntoExisting(match, incoming)
                        mutable[idx] = merged
                        updated.add(match to merged)
                    }
                } else {
                    added.add(incoming)
                }
            }
            added + mutable
        }
        return FlightUpsertResult(added = added, updated = updated)
    }

    /** Replaces the flight with the same id. No-op when it no longer exists. */
    suspend fun updateFlight(flight: Flight) = mutate { list -> list.map { if (it.id == flight.id) flight else it } }

    /**
     * Safely merges optional Layer 1/2 aircraft metadata onto an existing flight without
     * clobbering concurrent live fixes, gates, or user edits.
     */
    suspend fun mergeAircraftMetadata(flightId: String, metadata: AircraftMetadata) = mutate { list ->
        list.map { flight ->
            if (flight.id != flightId) flight
            else flight.mergeAircraftMetadata(metadata)
        }
    }

    /** Deletes a flight and returns it (with its index) so the caller can offer "Undo". */
    suspend fun deleteFlight(flightId: String): Pair<Int, Flight>? {
        var removed: Pair<Int, Flight>? = null
        mutex.withLock {
            val list = _flights.value
            val idx = list.indexOfFirst { it.id == flightId }
            if (idx >= 0) removed = idx to list[idx]
            val updatedFlights = list.filterNot { it.id == flightId }
            _flights.value = updatedFlights
            val clearOptIn = removed != null &&
                _settings.value.demoFlightsOptIn &&
                updatedFlights.none { it.isDemo || it.id.startsWith("demo-") }
            val updatedSettings = if (clearOptIn) {
                _settings.value.copy(demoFlightsOptIn = false).also { _settings.value = it }
            } else {
                null
            }
            withContext(Dispatchers.IO) {
                writeAtomically(flightsFile, json.encodeToString(updatedFlights))
                if (updatedSettings != null) {
                    writeAtomically(settingsFile, json.encodeToString(updatedSettings))
                }
            }
        }
        return removed
    }

    suspend fun restoreFlight(index: Int, flight: Flight) = mutate { list ->
        if (list.any { it.id == flight.id }) list
        else list.toMutableList().apply { add(index.coerceIn(0, size), flight) }
    }

    suspend fun resetToDemoFlights() {
        mutex.withLock {
            val updatedFlights = DemoFlights.build(nowMs()) +
                _flights.value.filterNot { it.isDemo || it.id.startsWith("demo-") }
            _flights.value = updatedFlights
            val updatedSettings = _settings.value.copy(demoFlightsOptIn = true)
            _settings.value = updatedSettings
            withContext(Dispatchers.IO) {
                writeAtomically(flightsFile, json.encodeToString(updatedFlights))
                writeAtomically(settingsFile, json.encodeToString(updatedSettings))
            }
        }
    }

    suspend fun updateSettings(newSettings: AppSettings) {
        mutex.withLock {
            _settings.value = newSettings
            withContext(Dispatchers.IO) {
                secrets.write(newSettings.apiKey)
                writeAtomically(settingsFile, json.encodeToString(newSettings))
            }
        }
    }

    /**
     * Tracks monthly AirLabs API usage. Automatically resets on UTC month rollover and reconciles
     * with `request.key.limits_by_month` / remaining count when provided by AirLabs.
     */
    suspend fun recordAirLabsUsage(snapshot: AirLabsQuotaSnapshot) {
        mutex.withLock {
            val currentMonth = YearMonth.from(Instant.ofEpochMilli(nowMs()).atZone(ZoneOffset.UTC)).toString()
            val cur = _settings.value
            val baseUsed = if (cur.airLabsQuotaMonth == currentMonth) cur.airLabsRequestsUsed else 0
            val limit = snapshot.monthlyLimit?.takeIf { it > 0 } ?: cur.airLabsMonthlyLimit
            val remaining = snapshot.remaining
            val nextUsed = if (remaining != null) {
                (limit - remaining).coerceIn(0, limit)
            } else {
                (baseUsed + 1).coerceAtMost(limit)
            }
            val updated = cur.copy(
                airLabsQuotaMonth = currentMonth,
                airLabsRequestsUsed = nextUsed,
                airLabsMonthlyLimit = limit,
                airLabsRemainingFromApi = remaining
            )
            _settings.value = updated
            withContext(Dispatchers.IO) {
                writeAtomically(settingsFile, json.encodeToString(updated))
            }
        }
    }

    private suspend fun mutate(transform: (List<Flight>) -> List<Flight>) {
        mutex.withLock {
            val updated = transform(_flights.value)
            _flights.value = updated
            withContext(Dispatchers.IO) { writeAtomically(flightsFile, json.encodeToString(updated)) }
        }
    }

    private sealed interface ReadResult {
        data object Missing : ReadResult
        data object Corrupt : ReadResult
        data class Ok(val flights: List<Flight>) : ReadResult
    }

    private fun readFlightsFile(): ReadResult {
        if (!flightsFile.exists()) return ReadResult.Missing
        return runCatching { json.decodeFromString<List<Flight>>(flightsFile.readText()) }
            .fold(onSuccess = { ReadResult.Ok(it) }, onFailure = { ReadResult.Corrupt })
    }

    private fun writeAtomically(target: File, content: String) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.writeText(content)
        try {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    companion object {
        /** Lifetime stats from **completed** flights only; upcoming ones are counted separately. */
        fun computePassportStats(completed: List<Flight>, upcomingCount: Int = 0): PassportStats {
            if (completed.isEmpty()) return PassportStats.EMPTY.copy(upcomingFlights = upcomingCount)
            val distances = completed.map { AirportDirectory.distanceKm(it.origin, it.destination) }
            val totalKm = distances.sum()
            val totalHours = completed.sumOf { it.durationMinutes } / 60.0
            val airports = completed.flatMap { listOf(it.origin.iata, it.destination.iata) }.toSet()
            val airlines = completed.map { it.airlineCode }.toSet()
            val countries = completed.flatMap { listOf(it.origin.country, it.destination.country) }
                .filter { it.isNotBlank() }
                .toSet()
            val longestIdx = distances.indices.maxByOrNull { distances[it] } ?: 0
            val longest = completed[longestIdx]
            return PassportStats(
                totalFlights = completed.size,
                upcomingFlights = upcomingCount,
                totalDistanceKm = totalKm,
                totalHours = totalHours,
                uniqueAirports = airports.size,
                uniqueAirlines = airlines.size,
                uniqueCountries = countries.size,
                earthOrbits = totalKm / 40_075.0,
                longestRouteLabel = "${longest.origin.iata} → ${longest.destination.iata} (${distances[longestIdx].toInt()} km)"
            )
        }
    }
}
