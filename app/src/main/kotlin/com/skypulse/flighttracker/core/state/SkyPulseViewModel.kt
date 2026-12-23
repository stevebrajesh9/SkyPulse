package com.skypulse.flighttracker.core.state

import android.app.Application
import android.content.Context
import android.os.PowerManager
import com.skypulse.flighttracker.core.config.PerformancePolicy
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.skypulse.flighttracker.BuildConfig
import com.skypulse.flighttracker.app.SkyPulseApplication
import com.skypulse.flighttracker.core.updater.AppUpdateManager
import com.skypulse.flighttracker.core.updater.AppUpdateState
import com.skypulse.flighttracker.feature.importexport.calendar.CalendarDetectedFlight
import com.skypulse.flighttracker.feature.importexport.calendar.CalendarFlightScanner
import com.skypulse.flighttracker.feature.importexport.csv.CsvFlightRow
import com.skypulse.flighttracker.feature.importexport.csv.FlightCsvExporter
import com.skypulse.flighttracker.feature.importexport.csv.FlightCsvImporter
import com.skypulse.flighttracker.feature.addflight.search.FlightFactory
import com.skypulse.flighttracker.core.storage.flights.FlightRepository
import com.skypulse.flighttracker.core.telemetry.providers.FlightSearchCandidate
import com.skypulse.flighttracker.feature.importexport.share.FlightShareCodec
import com.skypulse.flighttracker.feature.importexport.ticket.parser.MultiFlightTicketResult
import com.skypulse.flighttracker.feature.importexport.ticket.parser.ParsedFlightLeg
import com.skypulse.flighttracker.feature.importexport.share.SharedFlightPayload
import com.skypulse.flighttracker.core.updater.UpdateManifest
import com.skypulse.flighttracker.core.storage.flights.applyQuickFlightEdits
import com.skypulse.flighttracker.core.storage.flights.describeMergedFlightChanges
import com.skypulse.flighttracker.feature.widget.receivers.SkyPulseFlightWidget
import com.skypulse.flighttracker.feature.importexport.ticket.parser.TicketTextExtractor
import com.skypulse.flighttracker.feature.live.scheduler.FlightLiveScheduler
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.feature.live.service.LiveFlightService
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.DataProviderMode
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.core.model.flight.ParsedTicketResult
import com.skypulse.flighttracker.core.model.flight.PassportStats
import com.skypulse.flighttracker.core.model.flight.RouteMetadata
import com.skypulse.flighttracker.feature.importexport.ticket.scanner.TicketScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Collections
import java.util.concurrent.atomic.AtomicLong
import com.skypulse.flighttracker.app.MainActivity
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory

data class StatusBanner(
    val id: Long,
    val message: String,
    val canUndoDelete: Boolean = false,
    val actionLabel: String? = null,
    val opensSettings: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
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
    private val autoFocusedImminentIds = Collections.synchronizedSet(mutableSetOf<String>())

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

    private val _parsedMultiTicket = MutableStateFlow<MultiFlightTicketResult?>(null)
    val parsedMultiTicket: StateFlow<MultiFlightTicketResult?> = _parsedMultiTicket.asStateFlow()

    private val _pendingSharedFlight = MutableStateFlow<SharedFlightPayload?>(null)
    val pendingSharedFlight: StateFlow<SharedFlightPayload?> = _pendingSharedFlight.asStateFlow()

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

    private val _isAppInForeground = MutableStateFlow(true)

    /** Signals foreground/background state from MainActivity so the 15s clockTicker pauses when idle in background. */
    fun setAppInForeground(inForeground: Boolean) {
        _isAppInForeground.value = inForeground
    }

    private val clockTicker = combine(
        _isAppInForeground,
        LiveFlightService.session
    ) { inForeground, session ->
        inForeground || session != null
    }
        .distinctUntilChanged()
        .flatMapLatest { active ->
            if (active) {
                flow {
                    while (true) {
                        emit(System.currentTimeMillis())
                        delay(PerformancePolicy.clockTickIntervalMs(isBatterySaverActive()))
                    }
                }
            } else {
                flowOf(System.currentTimeMillis())
            }
        }

    /** User Battery Saver toggle OR Android's own power-save mode, re-read on every tick. */
    private fun isBatterySaverActive(): Boolean {
        val powerManager = app.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return PerformancePolicy.isBatterySaverActive(
            userSetting = settings.value.batterySaver,
            systemPowerSave = powerManager?.isPowerSaveMode == true
        )
    }

    /** Shared live clock (15s, or 60s under Battery Saver) driving airport local times without extra timers. */
    val clockNowMs: StateFlow<Long> = clockTicker
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), System.currentTimeMillis())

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
        val nowMs = System.currentTimeMillis()
        list.firstOrNull { it.id == selectedId }
            ?: FlightClock.pickDefaultUpcomingFlight(list, nowMs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val passportStats: StateFlow<PassportStats> = flights.map { list ->
        val nowMs = System.currentTimeMillis()
        val (completed, upcoming) = list.partition {
            it.isPast || FlightClock.isLandedBeforeNow(it, nowMs)
        }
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
        // Automatically switch back once when a flight enters its configured pre-departure / live window
        viewModelScope.launch {
            combine(flights, settings) { list, curSettings ->
                list to curSettings.effectiveAutoLiveLeadHours
            }.collect { (list, leadHours) ->
                val nowMs = System.currentTimeMillis()
                val validIds = list.mapTo(mutableSetOf()) { it.id }
                autoFocusedImminentIds.retainAll(validIds)
                val imminent = list
                    .filter { FlightClock.isImminentOrActive(it, nowMs, leadHours) }
                    .minByOrNull { FlightClock.effectiveDeparture(it) }
                if (imminent != null && autoFocusedImminentIds.add(imminent.id)) {
                    _selectedFlightId.value = imminent.id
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
        if (settings.value.selectedFlightId != flightId) {
            viewModelScope.launch {
                val updated = settings.value.copy(selectedFlightId = flightId)
                repository.updateSettings(updated)
                runCatching { SkyPulseFlightWidget.updateAllWidgets(app) }
            }
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    /** Shows a non-blocking status toast after copying a booking reference (PNR) from the boarding card. */
    fun notifyBookingRefCopied(bookingRef: String) {
        val clean = bookingRef.trim()
        if (clean.isNotEmpty()) {
            postBanner("Copied booking ref $clean")
        }
    }

    fun clearParsedTicket() {
        _parsedTicket.value = null
        _parsedMultiTicket.value = null
        _ticketError.value = null
    }

    fun dismissPendingSharedFlight() {
        _pendingSharedFlight.value = null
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
            val res = telemetryService.searchByFlightNumber(
                rawFlightNumber = rawFlightNumber,
                date = date,
                apiKey = settings.value.apiKey,
                oagApiKey = settings.value.oagApiKey
            )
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
            val res = telemetryService.searchByRoute(
                origin = origin,
                destination = destination,
                date = date,
                apiKey = settings.value.apiKey,
                oagApiKey = settings.value.oagApiKey
            )
            res.onSuccess { list ->
                _searchResults.value = list
                if (list.isEmpty()) _searchError.value = "No direct flights found for ${origin.iata} → ${destination.iata}."
            }.onFailure { err ->
                _searchError.value = err.message ?: "Unable to search route."
            }
            _isSearchingFlights.value = false
        }
    }

    fun searchByAirline(airlineIata: String, date: LocalDate, airportFilterIata: String? = null) {
        viewModelScope.launch {
            _isSearchingFlights.value = true
            _searchError.value = null
            _searchResults.value = emptyList()
            app.awaitReady()
            val res = telemetryService.searchByAirline(
                airlineIata = airlineIata,
                date = date,
                apiKey = settings.value.apiKey,
                oagApiKey = settings.value.oagApiKey,
                airportFilterIata = airportFilterIata
            )
            res.onSuccess { list ->
                _searchResults.value = list
                if (list.isEmpty()) {
                    val label = if (!airportFilterIata.isNullOrBlank()) "$airlineIata from $airportFilterIata" else airlineIata
                    _searchError.value = "No flights found for $label on $date."
                }
            }.onFailure { err ->
                _searchError.value = err.message ?: "Unable to search airline flights."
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
            _parsedMultiTicket.value = null
            app.awaitReady()
            val result = withContext(Dispatchers.IO) {
                ticketScanner.scanTicketAllLegs(uri)
            }
            result.onSuccess { multi ->
                if (multi.isMultiFlight) {
                    _parsedMultiTicket.value = multi
                } else {
                    val primary = multi.primaryLeg?.toParsedTicketResult()
                    if (primary != null) {
                        _parsedTicket.value = primary
                    } else {
                        _ticketError.value = "Could not detect flight details in that file."
                    }
                }
            }.onFailure { err ->
                _ticketError.value = err.message ?: "Unable to parse uploaded ticket."
            }
            _isScanningTicket.value = false
        }
    }

    /** Atomically imports selected legs from a multi-flight PDF/BCBP boarding pass checklist. */
    fun importMultiTicketLegs(legs: List<ParsedFlightLeg>, sourceNote: String = "Multi-Leg Ticket Scan") {
        val importable = legs.filter { it.canImport }
        if (importable.isEmpty()) return
        viewModelScope.launch {
            app.awaitReady()
            val createdList = withContext(Dispatchers.Default) {
                importable.mapNotNull { leg ->
                    val orig = leg.originIata?.let(com.skypulse.flighttracker.core.directory.airports.AirportDirectory::findByIata) ?: return@mapNotNull null
                    val dest = leg.destinationIata?.let(com.skypulse.flighttracker.core.directory.airports.AirportDirectory::findByIata) ?: return@mapNotNull null
                    val date = leg.flightDate ?: LocalDate.now()
                    val dep = leg.departureTime ?: LocalTime.of(9, 0)
                    FlightFactory.create(
                        flightNumber = leg.flightNumber ?: "${orig.iata} ${dest.iata}",
                        origin = orig,
                        destination = dest,
                        date = date,
                        departureLocal = dep,
                        arrivalLocal = leg.arrivalTime,
                        terminal = leg.terminal.orEmpty(),
                        gate = leg.gate.orEmpty(),
                        seat = leg.seat.orEmpty(),
                        bookingRef = leg.bookingRef.orEmpty(),
                        passengerName = leg.passengerName.orEmpty(),
                        sourceNote = if (leg.parsedFromBarcode) "Boarding Pass Barcode" else sourceNote,
                        arrivalTerminal = leg.arrivalTerminal.orEmpty(),
                        boardingTimeOverride = leg.boardingTime.orEmpty(),
                        aircraftType = leg.aircraftType.orEmpty()
                    )
                }
            }
            if (createdList.isEmpty()) {
                postBanner("No valid routes found in selected legs.")
                return@launch
            }
            val upsert = repository.upsertFlights(createdList)
            upsert.primaryFlightId?.let { _selectedFlightId.value = it }
            _parsedMultiTicket.value = null
            val bannerMsg = when {
                upsert.added.isEmpty() && upsert.updated.size == 1 -> {
                    val (before, after) = upsert.updated.first()
                    val diff = describeMergedFlightChanges(before, after)
                    if (diff.isNotBlank()) "Updated ${after.flightNumber} ($diff)"
                    else "Updated ${after.flightNumber}"
                }
                upsert.added.isEmpty() -> "Updated ${upsert.updated.size} flights from ticket"
                upsert.updated.isEmpty() && upsert.added.size == 1 -> "Added 1 flight from ticket"
                upsert.updated.isEmpty() -> "Added ${upsert.added.size} flights from ticket"
                else -> "Added ${upsert.added.size}, updated ${upsert.updated.size} flights from ticket"
            }
            postBanner(bannerMsg)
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
        aircraftType: String = "",
        allowSmartMerge: Boolean = false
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
            if (allowSmartMerge) {
                val upsert = repository.upsertFlights(listOf(created))
                val updatedPair = upsert.updated.firstOrNull()
                if (updatedPair != null) {
                    val (before, after) = updatedPair
                    _selectedFlightId.value = after.id
                    val diff = describeMergedFlightChanges(before, after)
                    postBanner(
                        if (diff.isNotBlank()) "Updated ${after.flightNumber} ($diff)"
                        else "Updated ${after.flightNumber}"
                    )
                    if (autoPinNowBar) {
                        startLiveNowBar(after.id, after.flightNumber, simulate = false)
                    }
                    return@launch
                }
            } else {
                repository.addFlight(created)
            }
            _selectedFlightId.value = created.id
            postBanner("Added ${created.flightNumber} (${created.origin.iata} → ${created.destination.iata})")
            if (autoPinNowBar) {
                startLiveNowBar(created.id, created.flightNumber, simulate = false)
            }
        }
    }

    /** Persists inline edits made via Passport's long-press Trip Actions menu and re-syncs scheduler & widgets. */
    fun saveEditedFlight(
        flightId: String,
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
    ) {
        viewModelScope.launch {
            app.awaitReady()
            val raw = repository.flights.value.firstOrNull { it.id == flightId } ?: return@launch
            val updated = applyQuickFlightEdits(
                existing = raw,
                departureDate = departureDate,
                departureLocal = departureLocal,
                arrivalLocal = arrivalLocal,
                terminal = terminal,
                gate = gate,
                arrivalTerminal = arrivalTerminal,
                arrivalGate = arrivalGate,
                baggageBelt = baggageBelt,
                seat = seat,
                bookingRef = bookingRef,
                aircraftType = aircraftType
            )
            repository.updateFlight(updated)
            val curSettings = repository.settings.value
            FlightLiveScheduler.syncSchedule(
                context = app,
                flights = repository.flights.value,
                enabled = curSettings.autoSyncLiveNotification,
                leadHours = curSettings.effectiveAutoLiveLeadHours
            )
            runCatching { SkyPulseFlightWidget.updateAllWidgets(app) }
            postBanner("Saved changes to ${updated.flightNumber}")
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
            val hasKey = settings.value.apiKey.isNotBlank()
            val result = if (hasKey) {
                telemetryService.syncFlight(raw, settings.value)
            } else {
                telemetryService.syncAirbornePositionFree(raw, leadHours = settings.value.effectiveAutoLiveLeadHours)
            }
            if (result.liveMatchFound) {
                repository.updateFlight(result.updatedFlight)
                enrichAircraftMetadataIfNeeded(result.updatedFlight)
                runCatching { SkyPulseFlightWidget.updateAllWidgets(app) }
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
            val normalized = newSettings.copy(
                autoLiveLeadHours = AppSettings.coerceLeadHours(newSettings.autoLiveLeadHours)
            )
            repository.updateSettings(normalized)
            FlightLiveScheduler.syncSchedule(
                context = app,
                flights = repository.flights.value,
                enabled = normalized.autoSyncLiveNotification,
                leadHours = normalized.effectiveAutoLiveLeadHours
            )
            postBanner("Settings saved")
        }
    }

    fun setReducedBlur(enabled: Boolean) = updatePerformanceSetting { it.copy(reducedBlur = enabled) }

    fun setSimplerAnimations(enabled: Boolean) = updatePerformanceSetting { it.copy(simplerAnimations = enabled) }

    fun setBatterySaver(enabled: Boolean) = updatePerformanceSetting { it.copy(batterySaver = enabled) }

    /** Quiet (no banner) persistence for the Appearance & Performance toggles; skips no-op writes. */
    private fun updatePerformanceSetting(change: (AppSettings) -> AppSettings) {
        val current = settings.value
        val updated = change(current)
        if (updated == current) return
        viewModelScope.launch { repository.updateSettings(updated) }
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
            resyncFlightsOnKeyConnect()
        }
        return result
    }

    /** Quietly resyncs stale keyless flights or flights departing within 48h after connecting an AirLabs key. */
    private fun resyncFlightsOnKeyConnect() {
        viewModelScope.launch {
            val nowMs = System.currentTimeMillis()
            val targets = repository.flights.value.filter { f ->
                f.hasEstimatedTimes ||
                    f.dataSource == com.skypulse.flighttracker.core.telemetry.FlightTelemetryMerger.SOURCE_KEYLESS_ROUTE ||
                    (!f.cancelled && f.departureEpochMs in nowMs..(nowMs + 48L * 3_600_000L))
            }
            var updatedAny = false
            for (flight in targets) {
                val res = telemetryService.syncFlight(flight, settings.value)
                if (res.liveMatchFound) {
                    repository.updateFlight(res.updatedFlight)
                    updatedAny = true
                }
            }
            if (updatedAny) {
                runCatching { SkyPulseFlightWidget.updateAllWidgets(app) }
            }
        }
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
            val createdList = withContext(Dispatchers.Default) {
                valid.mapNotNull { item ->
                    val orig = item.origin ?: return@mapNotNull null
                    val dest = item.destination ?: return@mapNotNull null
                    val depZdt = Instant.ofEpochMilli(item.departureEpochMs).atZone(orig.zone)
                    val arrZdt = Instant.ofEpochMilli(item.arrivalEpochMs).atZone(dest.zone)
                    FlightFactory.create(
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
                }
            }
            if (createdList.isEmpty()) return@launch
            repository.addFlights(createdList)
            _selectedFlightId.value = createdList.first().id
            postBanner(
                if (createdList.size == 1) "Imported 1 flight from Calendar"
                else "Imported ${createdList.size} flights from Calendar"
            )
        }
    }

    /** Imports parsed CSV flight rows into the repository. */
    fun importCsvFlights(rows: List<CsvFlightRow>) {
        if (rows.isEmpty()) return
        viewModelScope.launch {
            app.awaitReady()
            val createdList = withContext(Dispatchers.Default) {
                rows.map { row ->
                    FlightFactory.create(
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
                }
            }
            repository.addFlights(createdList)
            _selectedFlightId.value = createdList.first().id
            postBanner(
                if (createdList.size == 1) "Imported 1 flight from CSV"
                else "Imported ${createdList.size} flights from CSV"
            )
        }
    }

    /** Keyless Layer 2 fallback enrichment for Calendar flights missing origin/destination codes. */
    suspend fun enrichCalendarFlights(items: List<CalendarDetectedFlight>): List<CalendarDetectedFlight> {
        if (items.none { it.needsRouteEnrichment }) return items
        return CalendarFlightScanner.enrichMissingRoutes(items)
    }

    /** Exports all saved flights to a user-selected document URI via RFC-4180 CSV on Dispatchers.IO. */
    fun exportAllFlightsToUri(uri: Uri) {
        val snapshot = flights.value
        if (snapshot.isEmpty()) {
            postBanner("No flights to export.")
            return
        }
        viewModelScope.launch {
            FlightCsvExporter.writeToUri(app, uri, snapshot)
                .onSuccess { count ->
                    postBanner(
                        if (count == 1) "Exported 1 flight to .CSV"
                        else "Exported $count flights to .CSV"
                    )
                }
                .onFailure { err ->
                    postBanner(err.message ?: "Failed to export .CSV backup.")
                }
        }
    }

    /** Writes all flights to a temp CSV in cacheDir/exports/ for FileProvider sharing. */
    suspend fun createCsvBackupShareFile(): Result<File> {
        val snapshot = flights.value
        if (snapshot.isEmpty()) return Result.failure(IllegalStateException("No flights to share."))
        return FlightCsvExporter.writeTempShareCsv(app, snapshot, FlightCsvExporter.defaultFileName(snapshot))
    }

    /** Writes a single flight to a temp CSV in cacheDir/exports/ for FileProvider sharing. */
    suspend fun createSingleFlightShareCsv(flight: Flight): Result<File> {
        return FlightCsvExporter.writeTempShareCsv(
            context = app,
            flights = listOf(flight),
            fileName = FlightCsvExporter.defaultFileName(listOf(flight))
        )
    }

    /** Decodes a `skypulse://import?v=1&d=...` URI and opens the Import Shared Flight preview sheet. */
    fun inspectSharedDeepLink(uriString: String): Boolean {
        val payload = FlightShareCodec.decodeUri(uriString) ?: return false
        _pendingSharedFlight.value = payload
        return true
    }

    /**
     * Checks shared/pasted plain text for a `skypulse://import?...` link first; if present, opens
     * the Import Shared Flight preview sheet. Returns true when a shared link was handled.
     */
    fun inspectSharedLinkInText(rawText: String): Boolean {
        val payload = FlightShareCodec.extractFromText(rawText) ?: return false
        _pendingSharedFlight.value = payload
        return true
    }

    /** Reads a shared CSV stream URI off the main thread and opens preview (single) or batch import (multi). */
    fun inspectSharedCsvUri(uri: Uri) {
        viewModelScope.launch {
            app.awaitReady()
            val csvText = withContext(Dispatchers.IO) {
                runCatching {
                    app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
            }
            if (csvText.isBlank()) {
                postBanner("Shared CSV file was empty.")
                return@launch
            }
            handleSharedCsvText(csvText)
        }
    }

    /** Handles raw CSV text shared directly via ACTION_SEND. */
    fun handleSharedCsvText(csvText: String): Boolean {
        val rows = FlightCsvImporter.parseCsv(csvText)
        if (rows.isEmpty()) return false
        if (rows.size == 1) {
            val row = rows.first()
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
                sourceNote = "Shared CSV",
                aircraftType = row.aircraftType
            )
            _pendingSharedFlight.value = FlightShareCodec.toPayload(created, includePrivate = true)
        } else {
            importCsvFlights(rows)
        }
        return true
    }

    /** Confirms importing a decoded shared flight payload from the preview sheet. */
    fun confirmImportSharedFlight(payload: SharedFlightPayload) {
        viewModelScope.launch {
            app.awaitReady()
            val flight = payload.toFlight(sourceNote = "Shared Link")
            if (flight == null) {
                postBanner("Could not import shared flight — unknown airport code.")
                _pendingSharedFlight.value = null
                return@launch
            }
            val upsert = repository.upsertFlights(listOf(flight))
            val updatedPair = upsert.updated.firstOrNull()
            if (updatedPair != null) {
                val (before, after) = updatedPair
                _selectedFlightId.value = after.id
                _pendingSharedFlight.value = null
                val diff = describeMergedFlightChanges(before, after)
                postBanner(
                    if (diff.isNotBlank()) "Updated ${after.flightNumber} ($diff)"
                    else "Updated ${after.flightNumber}"
                )
            } else {
                _selectedFlightId.value = flight.id
                _pendingSharedFlight.value = null
                postBanner("Added ${flight.flightNumber} (${flight.origin.iata} → ${flight.destination.iata})")
            }
        }
    }

    /**
     * Parses pasted text in Import & Sync: checks `skypulse://import?...` share links FIRST,
     * otherwise falls back to 100% on-device booking confirmation email extraction.
     */
    fun parseBookingEmailText(rawText: String): Boolean {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            _ticketError.value = "Paste booking confirmation text or a skypulse://import link first."
            return false
        }
        val shared = FlightShareCodec.extractFromText(trimmed)
        if (shared != null) {
            _ticketError.value = null
            _pendingSharedFlight.value = shared
            return true
        }
        val parsed = TicketTextExtractor.extractFromOcrText(trimmed)
        if (parsed.flightNumber == null && (parsed.originIata == null || parsed.destinationIata == null)) {
            _ticketError.value = "Could not detect a flight number, airport pair, or share link in that text."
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
            postBanner("Sample flights loaded (your own flights were kept)")
        }
    }

    /** Deletes ONLY sample/demo flights (`isDemo == true`) without touching real user flights. */
    fun deleteDemoFlights() {
        viewModelScope.launch {
            val removed = repository.deleteDemoFlights()
            if (removed > 0) {
                LiveFlightService.stopLiveNowBar(getApplication())
                _selectedFlightId.value = null
                postBanner("Removed $removed sample flight${if (removed == 1) "" else "s"}")
            } else {
                postBanner("No sample flights to remove")
            }
        }
    }

    /** Saves the encrypted secondary AirLabs backup key for automatic quota/429 failover. */
    fun saveSecondaryAirLabsKey(rawKey: String) {
        val trimmed = rawKey.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(current.copy(secondaryAirLabsApiKey = trimmed))
            postBanner("Backup AirLabs key saved (auto-failover active)")
        }
    }

    /** Clears the secondary AirLabs backup key from Android Keystore. */
    fun clearSecondaryAirLabsKey() {
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(current.copy(secondaryAirLabsApiKey = ""))
            postBanner("Backup AirLabs key removed")
        }
    }

    /** Clears cached route/schedule metadata and in-memory METAR weather without touching flights or keys. */
    fun clearTelemetryCaches() {
        telemetryService.clearTelemetryCaches()
        _airportWeather.value = emptyMap()
        postBanner("Route & weather cache cleared")
    }
}
