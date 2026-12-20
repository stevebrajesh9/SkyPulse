package com.skypulse.flighttracker.ui

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skypulse.flighttracker.BuildConfig
import com.skypulse.flighttracker.SkyPulseApplication
import com.skypulse.flighttracker.data.AppUpdateManager
import com.skypulse.flighttracker.data.AppUpdateState
import com.skypulse.flighttracker.data.CalendarDetectedFlight
import com.skypulse.flighttracker.data.CsvFlightRow
import com.skypulse.flighttracker.data.FlightFactory
import com.skypulse.flighttracker.ticket.TicketTextExtractor
import com.skypulse.flighttracker.data.FlightRepository
import com.skypulse.flighttracker.data.FlightSearchCandidate
import com.skypulse.flighttracker.data.UpdateManifest
import com.skypulse.flighttracker.live.LiveFlightNotificationManager
import com.skypulse.flighttracker.live.LiveFlightService
import com.skypulse.flighttracker.model.Airport
import com.skypulse.flighttracker.model.AirportWeather
import com.skypulse.flighttracker.model.AppSettings
import com.skypulse.flighttracker.model.DataProviderMode
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import com.skypulse.flighttracker.model.FlightStatus
import com.skypulse.flighttracker.model.ParsedTicketResult
import com.skypulse.flighttracker.model.PassportStats
import com.skypulse.flighttracker.model.RouteMetadata
import com.skypulse.flighttracker.ticket.TicketScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong

data class StatusBanner(
    val id: Long,
    val message: String,
    val canUndoDelete: Boolean = false,
    val actionLabel: String? = null,
    val opensSettings: Boolean = false
)

class SkyPulseViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as SkyPulseApplication
    private val repository = app.repository
    private val telemetryService = app.telemetry
    private val ticketScanner = TicketScanner(application)
    val updateManager = AppUpdateManager()

    private val bannerSeq = AtomicLong(0L)
    private var lastDeleted: Pair<Int, Flight>? = null

    private val _selectedFlightId = MutableStateFlow<String?>(null)
    val selectedFlightId: StateFlow<String?> = _selectedFlightId.asStateFlow()

    private val _statusBanner = MutableStateFlow<StatusBanner?>(null)
    val statusBanner: StateFlow<StatusBanner?> = _statusBanner.asStateFlow()

    private val _isSyncingRadar = MutableStateFlow(false)
    val isSyncingRadar: StateFlow<Boolean> = _isSyncingRadar.asStateFlow()

    private val _isRefreshingQuota = MutableStateFlow(false)
    val isRefreshingQuota: StateFlow<Boolean> = _isRefreshingQuota.asStateFlow()

    private val _isScanningTicket = MutableStateFlow(false)
    val isScanningTicket: StateFlow<Boolean> = _isScanningTicket.asStateFlow()

    private val _parsedTicket = MutableStateFlow<ParsedTicketResult?>(null)
    val parsedTicket: StateFlow<ParsedTicketResult?> = _parsedTicket.asStateFlow()

    private val _ticketError = MutableStateFlow<String?>(null)
    val ticketError: StateFlow<String?> = _ticketError.asStateFlow()

    private val _isSearchingFlights = MutableStateFlow(false)
    val isSearchingFlights: StateFlow<Boolean> = _isSearchingFlights.asStateFlow()

    private val _searchResults = MutableStateFlow<List<FlightSearchCandidate>>(emptyList())
    val searchResults: StateFlow<List<FlightSearchCandidate>> = _searchResults.asStateFlow()

    private val _searchError = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError.asStateFlow()

    private val _isLookingUpRoute = MutableStateFlow(false)
    val isLookingUpRoute: StateFlow<Boolean> = _isLookingUpRoute.asStateFlow()

    private val _keylessRouteResult = MutableStateFlow<RouteMetadata?>(null)
    val keylessRouteResult: StateFlow<RouteMetadata?> = _keylessRouteResult.asStateFlow()

    private val _keylessRouteError = MutableStateFlow<String?>(null)
    val keylessRouteError: StateFlow<String?> = _keylessRouteError.asStateFlow()

    private val _airportWeather = MutableStateFlow<Map<String, AirportWeather>>(emptyMap())
    /** Layer 3 NOAA/FAA METAR weather keyed by uppercase airport IATA code (e.g. "BLR", "SIN"). */
    val airportWeather: StateFlow<Map<String, AirportWeather>> = _airportWeather.asStateFlow()

    private val enrichedMetadataKeys: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    val settings: StateFlow<AppSettings> = repository.settings
    val appReady: StateFlow<Boolean> = app.ready

    private val clockTicker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(15_000L)
        }
    }

    /**
     * Single source of truth: repository flights resolved against the current clock and any active
     * Now Bar simulation tick. Radar syncs update repository.flights and flow straight through here.
     */
    val flights: StateFlow<List<Flight>> = combine(
        repository.flights,
        LiveFlightService.session,
        clockTicker
    ) { saved, session, now ->
        saved.map { raw ->
            val simProgress = if (session != null && session.simulating && session.flightId == raw.id) {
                session.simProgress
            } else null
            FlightClock.resolve(raw, now, simProgress = simProgress)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val activeLiveFlight: StateFlow<Flight?> = combine(
        flights,
        LiveFlightService.session
    ) { list, session ->
        session?.let { s -> list.firstOrNull { it.id == s.flightId } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isSimulatingLive: StateFlow<Boolean> = LiveFlightService.session
        .map { it?.simulating == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val selectedFlight: StateFlow<Flight?> = combine(
        flights,
        _selectedFlightId
    ) { list, selectedId ->
        list.firstOrNull { it.id == selectedId }
            ?: list.firstOrNull { !it.isPast }
            ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val passportStats: StateFlow<PassportStats> = flights.map { list ->
        val (completed, upcoming) = list.partition { it.isPast }
        FlightRepository.computePassportStats(completed, upcomingCount = upcoming.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PassportStats.EMPTY)

    init {
        viewModelScope.launch {
            repository.notice.collect { msg ->
                if (msg != null) {
                    postBanner(msg)
                    repository.consumeNotice()
                }
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            updateManager.cleanupOldApks(app.cacheDir)
        }
        if (updateManager.isConfigured) {
            checkForUpdates(quiet = true)
        }
        // Layer 3: Auto-fetch keyless airport METAR weather for the active flight's origin & destination
        viewModelScope.launch {
            selectedFlight
                .distinctUntilChangedBy { f -> f?.let { "${it.id}|${it.origin.iata}|${it.destination.iata}" } }
                .collect { flight ->
                    if (flight == null) return@collect
                    fetchWeatherForAirports(listOf(flight.origin, flight.destination))
                    enrichAircraftMetadataIfNeeded(flight)
                }
        }
    }

    private fun fetchWeatherForAirports(airports: List<Airport>) {
        if (airports.isEmpty()) return
        viewModelScope.launch {
            val fetched = telemetryService.fetchAirportWeather(airports)
            if (fetched.isNotEmpty()) {
                _airportWeather.value = _airportWeather.value + fetched
            }
        }
    }

    /** Refreshes Layer 3 METAR weather for the currently selected flight's origin & destination. */
    fun refreshSelectedFlightWeather() {
        val current = selectedFlight.value ?: return
        fetchWeatherForAirports(listOf(current.origin, current.destination))
    }

    /** Enriches a flight with Layer 2 keyless aircraft metadata (ADSBdb / HexDB) when hex or reg is known. */
    fun enrichAircraftMetadataIfNeeded(flight: Flight) {
        if (flight.aircraftManufacturer != null && flight.aircraftOperator != null) return
        val hex = flight.icao24Hex?.takeIf { it.isNotBlank() }
        val reg = flight.displayRegistration.takeIf { it.isNotBlank() }
        if (hex == null && reg == null) return
        val cacheKey = "${flight.id}|${hex.orEmpty()}|${reg.orEmpty()}"
        if (!enrichedMetadataKeys.add(cacheKey)) return
        viewModelScope.launch {
            val meta = telemetryService.fetchAircraftMetadata(hex, reg)
            if (meta != null) {
                repository.mergeAircraftMetadata(flight.id, meta)
            }
        }
    }

    private fun postBanner(
        message: String,
        canUndoDelete: Boolean = false,
        actionLabel: String? = null,
        opensSettings: Boolean = false
    ) {
        if (!canUndoDelete) lastDeleted = null
        _statusBanner.value = StatusBanner(
            id = bannerSeq.incrementAndGet(),
            message = message,
            canUndoDelete = canUndoDelete,
            actionLabel = actionLabel,
            opensSettings = opensSettings
        )
    }

    fun checkForUpdates(quiet: Boolean = false) {
        if (!updateManager.isConfigured) {
            if (!quiet) _updateState.value = AppUpdateState.Error("Update repository is not configured.")
            return
        }
        if (_updateState.value is AppUpdateState.Checking || _updateState.value is AppUpdateState.Downloading) return
        viewModelScope.launch {
            if (!quiet) _updateState.value = AppUpdateState.Checking
            val res = updateManager.checkForUpdate()
            res.onSuccess { manifest ->
                if (manifest != null) {
                    _updateState.value = AppUpdateState.Available(manifest)
                    if (quiet) {
                        postBanner(
                            message = "SkyPulse v${manifest.versionName} available",
                            actionLabel = "UPDATE",
                            opensSettings = true
                        )
                    }
                } else if (!quiet) {
                    _updateState.value = AppUpdateState.UpToDate(BuildConfig.VERSION_NAME)
                }
            }.onFailure {
                if (!quiet) {
                    _updateState.value = AppUpdateState.Error("Could not reach GitHub Releases. Check your connection.")
                }
            }
        }
    }

    fun downloadUpdate(manifest: UpdateManifest) {
        if (_updateState.value is AppUpdateState.Downloading) return
        viewModelScope.launch {
            _updateState.value = AppUpdateState.Downloading(manifest, 0)
            val res = updateManager.downloadAndVerifyApk(app.cacheDir, manifest) { pct ->
                _updateState.value = AppUpdateState.Downloading(manifest, pct)
            }
            res.onSuccess { file ->
                val compat = withContext(Dispatchers.IO) {
                    updateManager.verifyApkSigningCompatibility(app, file)
                }
                compat.onSuccess {
                    _updateState.value = AppUpdateState.ReadyToInstall(manifest, file)
                }.onFailure { err ->
                    _updateState.value = AppUpdateState.Error(
                        err.message ?: "Downloaded APK signature does not match the installed app."
                    )
                }
            }.onFailure { err ->
                _updateState.value = AppUpdateState.Error(err.message ?: "Download failed.")
            }
        }
    }

    fun notifyInstallPermissionNeeded() {
        postBanner("Allow \"Install unknown apps\" for SkyPulse, then tap Install Update.")
    }

    fun selectFlight(flightId: String) {
        _selectedFlightId.value = flightId
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun clearParsedTicket() {
        _parsedTicket.value = null
        _ticketError.value = null
    }

    fun clearFlightSearch() {
        _searchResults.value = emptyList()
        _searchError.value = null
        _isSearchingFlights.value = false
        clearKeylessRouteLookup()
    }

    fun clearKeylessRouteLookup() {
        _keylessRouteResult.value = null
        _keylessRouteError.value = null
        _isLookingUpRoute.value = false
    }

    /**
     * Layer 2 keyless route auto-fill (`ADSBdb` → `adsb.lol` routeset → `HexDB.io`).
     * Works with zero API keys to pre-fill origin/destination from a flight number.
     */
    fun lookupRouteKeyless(rawFlightNumber: String) {
        viewModelScope.launch {
            _isLookingUpRoute.value = true
            _keylessRouteError.value = null
            _keylessRouteResult.value = null
            app.awaitReady()
            val res = telemetryService.lookupRouteKeyless(rawFlightNumber)
            res.onSuccess { route ->
                if (route != null) {
                    _keylessRouteResult.value = route
                } else {
                    _keylessRouteError.value = "No route found for '$rawFlightNumber'. Enter airports manually."
                }
            }.onFailure { err ->
                _keylessRouteError.value = err.message ?: "Unable to look up route."
            }
            _isLookingUpRoute.value = false
        }
    }

    fun searchByFlightNumber(rawFlightNumber: String, date: LocalDate) {
        viewModelScope.launch {
            _isSearchingFlights.value = true
            _searchError.value = null
            _searchResults.value = emptyList()
            app.awaitReady()
            val res = telemetryService.searchByFlightNumber(rawFlightNumber, date, settings.value.apiKey)
            res.onSuccess { list ->
                _searchResults.value = list
                if (list.isEmpty()) _searchError.value = "No matching scheduled flight found for '$rawFlightNumber'."
            }.onFailure { err ->
                _searchError.value = err.message ?: "Unable to search flights."
            }
            _isSearchingFlights.value = false
        }
    }

    fun searchByRoute(origin: Airport, destination: Airport, date: LocalDate) {
        viewModelScope.launch {
            _isSearchingFlights.value = true
            _searchError.value = null
            _searchResults.value = emptyList()
            app.awaitReady()
            val res = telemetryService.searchByRoute(origin, destination, date, settings.value.apiKey)
            res.onSuccess { list ->
                _searchResults.value = list
                if (list.isEmpty()) _searchError.value = "No direct flights found for ${origin.iata} → ${destination.iata}."
            }.onFailure { err ->
                _searchError.value = err.message ?: "Unable to search route."
            }
            _isSearchingFlights.value = false
        }
    }

    fun addFromSearchCandidate(candidate: FlightSearchCandidate, autoPinNowBar: Boolean = false) {
        addFlight(
            flightNumber = candidate.flightNumber,
            origin = candidate.origin,
            destination = candidate.destination,
            date = candidate.date,
            departureLocal = candidate.departureLocal,
            arrivalLocal = candidate.arrivalLocal,
            terminal = candidate.terminal,
            gate = candidate.gate,
            seat = "",
            bookingRef = "",
            passengerName = "",
            sourceNote = "Flight Search",
            autoPinNowBar = autoPinNowBar,
            arrivalTerminal = candidate.arrivalTerminal,
            arrivalGate = candidate.arrivalGate,
            baggageBelt = candidate.baggageBelt,
            aircraftType = candidate.aircraftType
        )
    }

    fun scanUploadedTicket(uri: Uri) {
        viewModelScope.launch {
            _isScanningTicket.value = true
            _ticketError.value = null
            _parsedTicket.value = null
            app.awaitReady()
            val result = ticketScanner.scanTicketUri(uri)
            result.onSuccess { parsed ->
                _parsedTicket.value = parsed
            }.onFailure { err ->
                _ticketError.value = err.message ?: "Unable to parse uploaded ticket."
            }
            _isScanningTicket.value = false
        }
    }

    fun addFlight(
        flightNumber: String,
        origin: Airport,
        destination: Airport,
        date: LocalDate,
        departureLocal: LocalTime,
        arrivalLocal: LocalTime?,
        terminal: String,
        gate: String,
        seat: String,
        bookingRef: String,
        passengerName: String,
        sourceNote: String,
        autoPinNowBar: Boolean,
        boardingTimeOverride: String = "",
        arrivalTerminal: String = "",
        arrivalGate: String = "",
        baggageBelt: String = "",
        aircraftType: String = ""
    ) {
        viewModelScope.launch {
            app.awaitReady()
            val created = FlightFactory.create(
                flightNumber = flightNumber,
                origin = origin,
                destination = destination,
                date = date,
                departureLocal = departureLocal,
                arrivalLocal = arrivalLocal,
                terminal = terminal,
                gate = gate,
                seat = seat,
                bookingRef = bookingRef,
                passengerName = passengerName,
                sourceNote = sourceNote,
                arrivalTerminal = arrivalTerminal,
                arrivalGate = arrivalGate,
                baggageBelt = baggageBelt,
                boardingTimeOverride = boardingTimeOverride,
                aircraftType = aircraftType
            )
            repository.addFlight(created)
            _selectedFlightId.value = created.id
            postBanner("Added ${created.flightNumber} (${created.origin.iata} → ${created.destination.iata})")
            if (autoPinNowBar) {
                startLiveNowBar(created.id, created.flightNumber, simulate = false)
            }
        }
    }

    fun deleteFlight(flightId: String) {
        viewModelScope.launch {
            if (LiveFlightService.session.value?.flightId == flightId) {
                LiveFlightService.stopLiveNowBar(getApplication())
            }
            val removed = repository.deleteFlight(flightId)
            if (removed != null) {
                lastDeleted = removed
                postBanner("Removed ${removed.second.flightNumber}", canUndoDelete = true)
            }
        }
    }

    fun undoDeleteFlight() {
        val pending = lastDeleted ?: return
        lastDeleted = null
        viewModelScope.launch {
            repository.restoreFlight(pending.first, pending.second)
            _selectedFlightId.value = pending.second.id
            postBanner("Restored ${pending.second.flightNumber}")
        }
    }

    fun syncSelectedFlightRadar() {
        val current = selectedFlight.value ?: return
        val raw = repository.flights.value.firstOrNull { it.id == current.id } ?: current
        viewModelScope.launch {
            _isSyncingRadar.value = true
            val resolved = FlightClock.resolve(raw, System.currentTimeMillis())
            val isAirborne = resolved.status == FlightStatus.IN_FLIGHT || resolved.status == FlightStatus.APPROACH
            val result = if (isAirborne || settings.value.apiKey.isBlank()) {
                // Route airborne refreshes strictly through Layer 1 keyless ADS-B to preserve AirLabs quota
                telemetryService.syncAirbornePositionFree(raw)
            } else {
                telemetryService.syncFlight(raw, settings.value)
            }
            if (result.liveMatchFound) {
                repository.updateFlight(result.updatedFlight)
                enrichAircraftMetadataIfNeeded(result.updatedFlight)
            }
            postBanner(result.message)
            _isSyncingRadar.value = false
        }
    }

    fun startLiveNowBar(flightId: String, flightNumber: String, simulate: Boolean) {
        val ctx = getApplication<Application>()
        if (!LiveFlightNotificationManager.areNotificationsEnabled(ctx)) {
            val surfaceName = if (LiveFlightNotificationManager.isSamsungDevice() &&
                LiveFlightNotificationManager.supportsPromotedLiveUpdates()
            ) "Samsung Now Bar" else "Live Flight notifications"
            postBanner("Enable Notifications in Settings to show SkyPulse in $surfaceName.")
            return
        }
        LiveFlightService.startLiveNowBar(ctx, flightId, simulate = simulate)
        val device = Build.MODEL.ifBlank { "your device" }
        val isSamsung = LiveFlightNotificationManager.isSamsungDevice()
        val supportsPromoted = LiveFlightNotificationManager.supportsPromotedLiveUpdates()
        val promoHint = if (supportsPromoted && !LiveFlightNotificationManager.canPostPromoted(ctx)) {
            " (Allow Live Updates in Settings for the Lock Screen pill.)"
        } else ""
        postBanner(
            when {
                simulate && isSamsung && supportsPromoted ->
                    "Simulating $flightNumber in Now Bar — lock $device to preview!$promoHint"
                simulate ->
                    "Simulating $flightNumber live progress notification$promoHint"
                isSamsung && supportsPromoted ->
                    "Pinned $flightNumber to Samsung Now Bar & Lock Screen$promoHint"
                else ->
                    "Started live tracking notification for $flightNumber$promoHint"
            }
        )
    }

    fun stopLiveNowBar() {
        LiveFlightService.stopLiveNowBar(getApplication())
        postBanner("Stopped Live Flight notification")
    }

    fun updateSettings(newSettings: AppSettings) {
        viewModelScope.launch {
            repository.updateSettings(newSettings)
            postBanner("Settings saved")
        }
    }

    /** Manually syncs the AirLabs monthly quota via `/api/v9/ping` without losing track of key validity. */
    fun refreshAirLabsQuota() {
        if (_isRefreshingQuota.value) return
        val key = settings.value.apiKey.trim()
        if (key.isBlank()) {
            postBanner("Add an AirLabs API key first to refresh quota.")
            return
        }
        viewModelScope.launch {
            _isRefreshingQuota.value = true
            try {
                app.awaitReady()
                telemetryService.refreshAirLabsQuota(key)
                    .onSuccess { snapshot ->
                        repository.recordAirLabsUsage(snapshot)
                        val updated = settings.value
                        val used = updated.airLabsRequestsUsed
                        val limit = updated.airLabsMonthlyLimit.coerceAtLeast(1)
                        val remaining = updated.airLabsRemainingFromApi ?: (limit - used).coerceAtLeast(0)
                        if (snapshot.remaining != null) {
                            postBanner("AirLabs quota synced: $remaining / $limit left")
                        } else {
                            postBanner("AirLabs key valid • $used / $limit used this month")
                        }
                    }
                    .onFailure { err ->
                        postBanner(err.message ?: "Unable to refresh AirLabs quota.")
                    }
            } finally {
                _isRefreshingQuota.value = false
            }
        }
    }

    /** Validates an AirLabs key via `/api/v9/ping` and saves it encrypted ONLY if valid. */
    suspend fun verifyAndSaveAirLabsKey(rawKey: String): Result<Unit> {
        val trimmed = rawKey.trim()
        val result = telemetryService.verifyAirLabsApiKey(trimmed)
        if (result.isSuccess) {
            app.awaitReady()
            repository.updateSettings(
                settings.value.copy(
                    apiKey = trimmed,
                    providerMode = DataProviderMode.AIRLABS,
                    onboardingDismissed = true
                )
            )
            postBanner("AirLabs connected & encrypted")
        }
        return result
    }

    /** Dismisses first-launch AirLabs onboarding while keeping existing flights untouched. */
    fun dismissOnboarding() {
        viewModelScope.launch {
            app.awaitReady()
            if (!settings.value.onboardingDismissed) {
                repository.updateSettings(settings.value.copy(onboardingDismissed = true))
            }
        }
    }

    /** Imports flights detected from the on-device calendar scanner into the repository. */
    fun importCalendarFlights(items: List<CalendarDetectedFlight>) {
        val valid = items.filter { it.origin != null && it.destination != null }
        if (valid.isEmpty()) return
        viewModelScope.launch {
            app.awaitReady()
            var firstId: String? = null
            for (item in valid) {
                val orig = item.origin ?: continue
                val dest = item.destination ?: continue
                val depZdt = Instant.ofEpochMilli(item.departureEpochMs).atZone(orig.zone)
                val arrZdt = Instant.ofEpochMilli(item.arrivalEpochMs).atZone(dest.zone)
                val flight = FlightFactory.create(
                    flightNumber = item.flightNumber ?: "${orig.iata} ${dest.iata}",
                    origin = orig,
                    destination = dest,
                    date = depZdt.toLocalDate(),
                    departureLocal = depZdt.toLocalTime(),
                    arrivalLocal = arrZdt.toLocalTime(),
                    terminal = "",
                    gate = "",
                    seat = "",
                    bookingRef = item.bookingRef,
                    passengerName = "",
                    sourceNote = "Calendar Sync"
                )
                repository.addFlight(flight)
                if (firstId == null) firstId = flight.id
            }
            firstId?.let { _selectedFlightId.value = it }
            postBanner(
                if (valid.size == 1) "Imported 1 flight from Calendar"
                else "Imported ${valid.size} flights from Calendar"
            )
        }
    }

    /** Imports parsed CSV flight rows into the repository. */
    fun importCsvFlights(rows: List<CsvFlightRow>) {
        if (rows.isEmpty()) return
        viewModelScope.launch {
            app.awaitReady()
            var firstId: String? = null
            for (row in rows) {
                val created = FlightFactory.create(
                    flightNumber = row.flightNumber,
                    origin = row.origin,
                    destination = row.destination,
                    date = row.date,
                    departureLocal = row.departureLocal,
                    arrivalLocal = row.arrivalLocal,
                    terminal = row.terminal,
                    gate = row.gate,
                    seat = row.seat,
                    bookingRef = row.bookingRef,
                    passengerName = "",
                    sourceNote = row.sourceFormat,
                    aircraftType = row.aircraftType
                )
                repository.addFlight(created)
                if (firstId == null) firstId = created.id
            }
            firstId?.let { _selectedFlightId.value = it }
            postBanner(
                if (rows.size == 1) "Imported 1 flight from CSV"
                else "Imported ${rows.size} flights from CSV"
            )
        }
    }

    /** Parses shared or pasted confirmation email text 100% on-device into ticket review mode. */
    fun parseBookingEmailText(rawText: String): Boolean {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            _ticketError.value = "Paste booking confirmation email text first."
            return false
        }
        val parsed = TicketTextExtractor.extractFromOcrText(trimmed)
        if (parsed.flightNumber == null && (parsed.originIata == null || parsed.destinationIata == null)) {
            _ticketError.value = "Could not detect a flight number or airport pair in that text."
            return false
        }
        _ticketError.value = null
        _parsedTicket.value = parsed.copy(parsedFromBarcode = false)
        return true
    }

    fun resetDemoFlights() {
        viewModelScope.launch {
            LiveFlightService.stopLiveNowBar(getApplication())
            repository.resetToDemoFlights()
            _selectedFlightId.value = null
            postBanner("Sample flights restored (your own flights were kept)")
        }
    }
}
