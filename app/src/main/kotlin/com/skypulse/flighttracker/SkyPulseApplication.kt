package com.skypulse.flighttracker

import android.app.Application
import androidx.glance.appwidget.updateAll
import com.skypulse.flighttracker.data.AirportDirectory
import com.skypulse.flighttracker.data.FlightRepository
import com.skypulse.flighttracker.data.FlightTelemetryService
import com.skypulse.flighttracker.data.KeystoreSecretStore
import com.skypulse.flighttracker.data.WorldLandDirectory
import com.skypulse.flighttracker.live.FlightLiveScheduler
import com.skypulse.flighttracker.live.LiveFlightNotificationManager
import com.skypulse.flighttracker.ui.widget.SkyPulseFlightWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

/**
 * Process-wide singletons shared by the UI, the T-3h scheduler, and the Now Bar service.
 * Release builds start cleanly with zero pre-added flights; Debug seeds demo flights for local dev.
 */
class SkyPulseApplication : Application() {

    lateinit var repository: FlightRepository
        private set
    lateinit var telemetry: FlightTelemetryService
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        repository = FlightRepository(
            dir = filesDir,
            secrets = KeystoreSecretStore(File(filesDir, "skypulse_key_v1.bin")),
            defaultApiKey = BuildConfig.DEFAULT_AIRLABS_API_KEY,
            seedDemoOnFirstLaunch = BuildConfig.DEBUG
        )
        telemetry = FlightTelemetryService(
            onAirLabsCall = { snapshot ->
                appScope.launch { repository.recordAirLabsUsage(snapshot) }
            }
        )
        LiveFlightNotificationManager.ensureChannel(this)
        appScope.launch {
            try {
                AirportDirectory.loadFromAssets(this@SkyPulseApplication)
                WorldLandDirectory.loadFromAssets(this@SkyPulseApplication)
                repository.initialize()
            } finally {
                _ready.value = true
            }

            // Keep the T-3h automatic Live Notification alarm & Glance widget in sync with saved flights
            combine(repository.flights, repository.settings) { flights, settings -> flights to settings }
                .collect { (flights, settings) ->
                    FlightLiveScheduler.syncSchedule(
                        context = this@SkyPulseApplication,
                        flights = flights,
                        enabled = settings.autoSyncLiveNotification
                    )
                    runCatching { SkyPulseFlightWidget().updateAll(this@SkyPulseApplication) }
                }
        }
    }

    suspend fun awaitReady() {
        ready.first { it }
    }
}
