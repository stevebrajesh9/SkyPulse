package com.skypulse.flighttracker.feature.live.service

import com.skypulse.flighttracker.core.config.PerformancePolicy

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.skypulse.flighttracker.app.SkyPulseApplication
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.util.Locale
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.feature.live.scheduler.FlightLiveScheduler

/** What the Now Bar is currently showing. The flight itself is always read from the repository. */
data class LiveSession(val flightId: String, val simulating: Boolean, val simProgress: Int?)

/**
 * Quota-smart tiered polling plan for an active live flight:
 * keeps an entire 10-hour flight to ~8–12 AirLabs calls (~80–120 flights/month on the free 1,000 tier)
 * while still refreshing airborne GPS/altitude/speed every 10 min via free OpenSky ADS-B.
 */
data class TelemetryPollCadence(
    val airLabsIntervalMs: Long,
    val freeRadarIntervalMs: Long?
)

object TelemetryPollPolicy {
    private const val MIN = 60_000L
    private const val HOUR = 60 * MIN

    fun cadenceFor(
        flight: Flight,
        nowMs: Long,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): TelemetryPollCadence? {
        if (flight.cancelled) return null
        val dep = FlightClock.effectiveDeparture(flight)
        val arr = FlightClock.effectiveArrival(flight)
        val safeLeadHours = AppSettings.coerceLeadHours(leadHours)
        if (nowMs < dep - safeLeadHours * HOUR || nowMs > arr + 30 * MIN) return null

        return when {
            // T-24h to T-6h: quota-safe early delay/schedule check every 2h
            nowMs < dep - 6 * HOUR -> TelemetryPollCadence(airLabsIntervalMs = 120 * MIN, freeRadarIntervalMs = null)
            // T-6h to T-3h: early gate/delay check every 60m
            nowMs < dep - 3 * HOUR -> TelemetryPollCadence(airLabsIntervalMs = 60 * MIN, freeRadarIntervalMs = null)
            // T-3h to T-1h: gate/terminal/delay check every 30m
            nowMs < dep - 1 * HOUR -> TelemetryPollCadence(airLabsIntervalMs = 30 * MIN, freeRadarIntervalMs = null)
            // T-1h to T+15m: boarding & departure window every 15m
            nowMs <= dep + 15 * MIN -> TelemetryPollCadence(airLabsIntervalMs = 15 * MIN, freeRadarIntervalMs = 10 * MIN)
            // Final approach & baggage belt window (Arr-45m to Arr+30m): every 15m
            nowMs >= arr - 45 * MIN -> TelemetryPollCadence(airLabsIntervalMs = 15 * MIN, freeRadarIntervalMs = 10 * MIN)
            // Mid-flight cruise: free OpenSky GPS every 10m + AirLabs ETA check once per hour
            else -> TelemetryPollCadence(airLabsIntervalMs = 60 * MIN, freeRadarIntervalMs = 10 * MIN)
        }
    }
}

/**
 * Foreground service keeping the active flight pinned in the Samsung Now Bar & Lock Screen.
 * Starts automatically at T-3h via [FlightLiveScheduler] and stops cleanly 30 min after landing.
 */
class LiveFlightService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null

    private val app get() = application as SkyPulseApplication

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTracking()
            return START_NOT_STICKY
        }

        val flightId = intent?.getStringExtra(EXTRA_FLIGHT_ID) ?: _session.value?.flightId
        val isRefresh = intent?.action == ACTION_REFRESH
        val simulate = intent?.action == ACTION_START_SIMULATION

        val known = flightId?.let { id -> app.repository.flights.value.firstOrNull { it.id == id } }
        val resolvedKnown = known?.let { FlightClock.resolve(it, System.currentTimeMillis()) }
        val currentSettings = app.repository.settings.value
        val useMetric = currentSettings.useMetricUnits
        val use24h = currentSettings.use24HourClock
        val leadHours = currentSettings.effectiveAutoLiveLeadHours
        val first = if (resolvedKnown != null) {
            LiveFlightNotificationManager.buildLiveNotification(
                this,
                resolvedKnown,
                useMetricUnits = useMetric,
                use24HourClock = use24h,
                leadHours = leadHours
            )
        } else {
            LiveFlightNotificationManager.buildPlaceholder(this)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                LiveFlightNotificationManager.NOTIFICATION_ID,
                first,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(LiveFlightNotificationManager.NOTIFICATION_ID, first)
        }
        LiveFlightNotificationManager.cancelTapToStartPrompt(this)

        if (flightId == null) {
            stopTracking()
            return START_NOT_STICKY
        }
        if (isRefresh) {
            triggerImmediateRefresh(flightId)
            if (job?.isActive != true) {
                begin(flightId, simulate = false, initialSignature = resolvedKnown?.let {
                    LiveFlightNotificationManager.signature(
                        it,
                        useMetricUnits = useMetric,
                        use24HourClock = use24h,
                        leadHours = leadHours
                    )
                })
            }
            return START_REDELIVER_INTENT
        }
        begin(
            flightId = flightId,
            simulate = simulate,
            initialSignature = resolvedKnown?.let {
                LiveFlightNotificationManager.signature(
                    it,
                    useMetricUnits = useMetric,
                    use24HourClock = use24h,
                    leadHours = leadHours
                )
            }
        )
        return START_REDELIVER_INTENT
    }

    private fun triggerImmediateRefresh(flightId: String) {
        scope.launch {
            try {
                app.awaitReady()
                val repo = app.repository
                val raw = repo.flights.value.firstOrNull { it.id == flightId } ?: return@launch
                val settings = repo.settings.value
                val resolved = FlightClock.resolve(raw, System.currentTimeMillis())
                val isAirborne = resolved.status == FlightStatus.IN_FLIGHT || resolved.status == FlightStatus.APPROACH
                val result = if (isAirborne || settings.apiKey.isBlank()) {
                    app.telemetry.syncAirbornePositionFree(raw, leadHours = settings.effectiveAutoLiveLeadHours)
                } else {
                    app.telemetry.syncFlight(raw, settings)
                }
                if (result.liveMatchFound) {
                    repo.updateFlight(result.updatedFlight)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep existing notification state on transient refresh errors.
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopTracking()
    }

    private fun begin(flightId: String, simulate: Boolean, initialSignature: String?) {
        job?.cancel()
        job = scope.launch {
            try {
                app.awaitReady()
                if (simulate) runSimulation(flightId, initialSignature) else runPinned(flightId, initialSignature)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                stopTracking()
            }
        }
    }

    private suspend fun runPinned(flightId: String, initialSignature: String?) {
        val repo = app.repository
        _session.value = LiveSession(flightId, simulating = false, simProgress = null)

        val ticker = flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(TICK_MS)
            }
        }
        val sigLock = Any()
        var lastSignature: String? = initialSignature
        var lastAirLabsSync = 0L
        var lastFreeRadarSync = 0L
        var lastWeatherSync = 0L
        var cachedDestWeather: AirportWeather? = null
        var postLandingAirLabsChecked = false

        fun notifyIfChanged(
            flight: Flight,
            wx: AirportWeather?,
            useMetric: Boolean,
            use24h: Boolean,
            leadHours: Int,
            atMs: Long
        ) {
            val sig = LiveFlightNotificationManager.signature(
                flight = flight,
                destWeather = wx,
                useMetricUnits = useMetric,
                nowMs = atMs,
                use24HourClock = use24h,
                leadHours = leadHours
            )
            val shouldPost = synchronized(sigLock) {
                if (LiveFlightNotificationManager.shouldNotify(lastSignature, sig)) {
                    lastSignature = sig
                    true
                } else {
                    false
                }
            }
            if (shouldPost) {
                LiveFlightNotificationManager.post(
                    context = this@LiveFlightService,
                    flight = flight,
                    destWeather = wx,
                    useMetricUnits = useMetric,
                    nowMs = atMs,
                    use24HourClock = use24h,
                    leadHours = leadHours
                )
            }
        }

        combine(repo.flights, repo.settings, ticker) { list, curSettings, now ->
            Triple(list.firstOrNull { it.id == flightId }, curSettings, now)
        }
            .collect { (raw, settings, now) ->
                if (raw == null) {
                    stopTracking()
                    return@collect
                }
                val resolved = FlightClock.resolve(raw, now)
                val leadHours = settings.effectiveAutoLiveLeadHours

                // Keyless NOAA/FAA destination METAR cache refresh (25-min TTL, zero AirLabs quota)
                val needsDestWeather = resolved.status == FlightStatus.IN_FLIGHT ||
                    resolved.status == FlightStatus.APPROACH ||
                    resolved.status == FlightStatus.LANDED
                if (needsDestWeather && now - lastWeatherSync >= AppConfig.WEATHER_CACHE_TTL_MS) {
                    lastWeatherSync = now
                    scope.launch {
                        val wxMap = app.telemetry.fetchAirportWeather(listOf(raw.destination))
                        val wx = wxMap[raw.destination.iata.uppercase(Locale.ROOT)]
                        if (wx != null) {
                            synchronized(sigLock) { cachedDestWeather = wx }
                            val current = repo.flights.value.firstOrNull { it.id == flightId } ?: return@launch
                            val curNow = System.currentTimeMillis()
                            val curResolved = FlightClock.resolve(current, curNow)
                            val curSettings = repo.settings.value
                            notifyIfChanged(
                                curResolved,
                                wx,
                                curSettings.useMetricUnits,
                                curSettings.use24HourClock,
                                curSettings.effectiveAutoLiveLeadHours,
                                curNow
                            )
                        }
                    }
                }

                val activeWx = synchronized(sigLock) { cachedDestWeather }
                notifyIfChanged(resolved, activeWx, settings.useMetricUnits, settings.use24HourClock, leadHours, now)

                if (resolved.status == FlightStatus.LANDED && now > FlightClock.effectiveArrival(raw) + AUTO_STOP_AFTER_LANDING_MS) {
                    stopTracking()
                    return@collect
                }

                val cadence = TelemetryPollPolicy.cadenceFor(raw, now, leadHours = leadHours)
                if (settings.autoSyncLiveNotification && cadence != null) {
                    val isAirborne = resolved.status == FlightStatus.IN_FLIGHT || resolved.status == FlightStatus.APPROACH
                    val isPreDeparture = resolved.status == FlightStatus.SCHEDULED ||
                        resolved.status == FlightStatus.BOARDING ||
                        resolved.status == FlightStatus.DELAYED ||
                        resolved.status == FlightStatus.DEPARTED
                    val needsArrivalBeltCheck = resolved.status == FlightStatus.LANDED &&
                        !postLandingAirLabsChecked &&
                        raw.baggageBelt.isBlank() &&
                        settings.apiKey.isNotBlank()

                    when {
                        // Airborne tracking uses Layer 1 keyless ADS-B exclusively to preserve AirLabs quota
                        isAirborne -> {
                            val batterySaver = PerformancePolicy.isBatterySaverActive(
                                userSetting = settings.batterySaver,
                                systemPowerSave = (getSystemService(POWER_SERVICE) as? android.os.PowerManager)?.isPowerSaveMode == true
                            )
                            val radarInterval = PerformancePolicy.airborneRefreshIntervalMs(
                                baseIntervalMs = cadence.freeRadarIntervalMs ?: 10 * 60_000L,
                                batterySaver = batterySaver
                            )
                            if (now - lastFreeRadarSync >= radarInterval) {
                                lastFreeRadarSync = now
                                scope.launch {
                                    val result = app.telemetry.syncAirbornePositionFree(raw, leadHours = leadHours)
                                    if (result.liveMatchFound) {
                                        repo.updateFlight(result.updatedFlight)
                                        val updated = result.updatedFlight
                                        if (updated.aircraftManufacturer == null &&
                                            (!updated.icao24Hex.isNullOrBlank() || updated.displayRegistration.isNotBlank())
                                        ) {
                                            val meta = app.telemetry.fetchAircraftMetadata(
                                                updated.icao24Hex,
                                                updated.displayRegistration.takeIf { it.isNotBlank() }
                                            )
                                            if (meta != null) repo.mergeAircraftMetadata(updated.id, meta)
                                        }
                                    }
                                }
                            }
                        }
                        // Pre-departure: use AirLabs (when configured) for gates/terminals/delays + Layer 1 for early takeoff
                        isPreDeparture && settings.apiKey.isNotBlank() && now - lastAirLabsSync >= cadence.airLabsIntervalMs -> {
                            lastAirLabsSync = now
                            lastFreeRadarSync = now
                            scope.launch {
                                val result = app.telemetry.syncFlight(raw, settings)
                                if (result.liveMatchFound) repo.updateFlight(result.updatedFlight)
                            }
                        }
                        // One-shot post-landing arrival gate/baggage belt check if AirLabs key is configured
                        needsArrivalBeltCheck -> {
                            postLandingAirLabsChecked = true
                            lastAirLabsSync = now
                            scope.launch {
                                val result = app.telemetry.syncFlight(raw, settings)
                                if (result.liveMatchFound) repo.updateFlight(result.updatedFlight)
                            }
                        }
                        // Keyless pre-departure or fallback ADS-B check
                        cadence.freeRadarIntervalMs != null && now - lastFreeRadarSync >= cadence.freeRadarIntervalMs -> {
                            lastFreeRadarSync = now
                            scope.launch {
                                val result = app.telemetry.syncAirbornePositionFree(raw, leadHours = leadHours)
                                if (result.liveMatchFound) repo.updateFlight(result.updatedFlight)
                            }
                        }
                    }
                }
            }
    }

    private suspend fun runSimulation(flightId: String, initialSignature: String?) {
        val repo = app.repository
        val start = repo.flights.value.firstOrNull { it.id == flightId } ?: run { stopTracking(); return }
        val startProgress = FlightClock.resolve(start, System.currentTimeMillis()).progressPercent
        var progress = if (startProgress in 1..94) startProgress else 8
        var lastSignature: String? = initialSignature

        while (true) {
            val raw = repo.flights.value.firstOrNull { it.id == flightId } ?: run { stopTracking(); return }
            val curSettings = repo.settings.value
            val useMetric = curSettings.useMetricUnits
            val use24h = curSettings.use24HourClock
            val simNow = System.currentTimeMillis()
            _session.value = LiveSession(flightId, simulating = true, simProgress = progress)
            val resolved = FlightClock.resolve(raw, simNow, simProgress = progress)
            val sig = LiveFlightNotificationManager.signature(resolved, useMetricUnits = useMetric, nowMs = simNow, use24HourClock = use24h)
            if (LiveFlightNotificationManager.shouldNotify(lastSignature, sig)) {
                lastSignature = sig
                LiveFlightNotificationManager.post(this, resolved, useMetricUnits = useMetric, nowMs = simNow, use24HourClock = use24h)
            }
            if (progress >= 100) {
                delay(8_000L)
                stopTracking()
                return
            }
            delay(SIM_TICK_MS)
            progress = (progress + 3).coerceAtMost(100)
        }
    }

    private fun stopTracking() {
        job?.cancel()
        _session.value = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        LiveFlightNotificationManager.cancel(this)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        _session.value = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_PINNED = "com.skypulse.flighttracker.ACTION_START_PINNED"
        const val ACTION_START_SIMULATION = "com.skypulse.flighttracker.ACTION_START_SIMULATION"
        const val ACTION_REFRESH = "com.skypulse.flighttracker.ACTION_REFRESH"
        const val ACTION_STOP = "com.skypulse.flighttracker.ACTION_STOP"
        const val EXTRA_FLIGHT_ID = "extra_flight_id"

        private const val TICK_MS = 30_000L
        private const val SIM_TICK_MS = 2_000L
        private const val AUTO_STOP_AFTER_LANDING_MS = 30 * 60_000L

        private val _session = MutableStateFlow<LiveSession?>(null)
        val session: StateFlow<LiveSession?> = _session.asStateFlow()

        fun startLiveNowBar(context: Context, flightId: String, simulate: Boolean = false) {
            val intent = Intent(context, LiveFlightService::class.java).apply {
                action = if (simulate) ACTION_START_SIMULATION else ACTION_START_PINNED
                putExtra(EXTRA_FLIGHT_ID, flightId)
            }
            context.startForegroundService(intent)
        }

        fun stopLiveNowBar(context: Context) {
            context.stopService(Intent(context, LiveFlightService::class.java))
            LiveFlightNotificationManager.cancel(context)
            _session.value = null
        }
    }
}
