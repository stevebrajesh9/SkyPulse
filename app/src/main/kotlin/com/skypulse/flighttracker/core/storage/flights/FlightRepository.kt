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
import java.time.YearMonth
import java.time.ZoneOffset
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.storage.secrets.InMemorySecretStore
import com.skypulse.flighttracker.core.storage.secrets.SecretStore
import com.skypulse.flighttracker.core.telemetry.providers.AirLabsQuotaSnapshot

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
    private val secondaryAirLabsSecrets: SecretStore = InMemorySecretStore(),
    private val oagSecrets: SecretStore = InMemorySecretStore(),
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
            _settings.value = resolvedSettings.copy(
                apiKey = secretKey,
                secondaryAirLabsApiKey = secondaryAirLabsSecrets.read(),
                oagApiKey = oagSecrets.read()
            )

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

    /** Removes ONLY sample/demo flights (`isDemo == true`), preserving 100% of real user flights. */
    suspend fun deleteDemoFlights(): Int {
        var removedCount = 0
        mutex.withLock {
            val current = _flights.value
            val remaining = current.filterNot { it.isDemo || it.id.startsWith("demo-") }
            removedCount = current.size - remaining.size
            _flights.value = remaining
            val updatedSettings = _settings.value.copy(demoFlightsOptIn = false)
            _settings.value = updatedSettings
            withContext(Dispatchers.IO) {
                writeAtomically(flightsFile, json.encodeToString(remaining))
                writeAtomically(settingsFile, json.encodeToString(updatedSettings))
            }
        }
        return removedCount
    }

    suspend fun updateSettings(newSettings: AppSettings) {
        mutex.withLock {
            val prev = _settings.value
            if (prev == newSettings) return
            _settings.value = newSettings
            val apiKeyChanged = newSettings.apiKey != prev.apiKey
            val secondaryChanged = newSettings.secondaryAirLabsApiKey != prev.secondaryAirLabsApiKey
            val oagChanged = newSettings.oagApiKey != prev.oagApiKey
            withContext(Dispatchers.IO) {
                if (apiKeyChanged) secrets.write(newSettings.apiKey)
                if (secondaryChanged) secondaryAirLabsSecrets.write(newSettings.secondaryAirLabsApiKey)
                if (oagChanged) oagSecrets.write(newSettings.oagApiKey)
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
