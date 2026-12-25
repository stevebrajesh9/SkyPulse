package com.skypulse.flighttracker.app

import com.skypulse.flighttracker.BuildConfig

import android.app.Application
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.core.telemetry.providers.AdsbDbMetadataProvider
import com.skypulse.flighttracker.core.telemetry.providers.AdsbFiProvider
import com.skypulse.flighttracker.core.telemetry.providers.AdsbLolProvider
import com.skypulse.flighttracker.core.telemetry.providers.AdsbLolRoutesetProvider
import com.skypulse.flighttracker.core.directory.aircraft.AircraftSpecsDirectory
import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.telemetry.providers.AviationWeatherProvider
import com.skypulse.flighttracker.core.storage.flights.FlightRepository
import com.skypulse.flighttracker.core.telemetry.FlightTelemetryService
import com.skypulse.flighttracker.core.telemetry.providers.HexDbMetadataProvider
import com.skypulse.flighttracker.core.storage.secrets.KeystoreSecretStore
import com.skypulse.flighttracker.core.telemetry.providers.OkHttpFetcher
import com.skypulse.flighttracker.core.telemetry.providers.OpenSkyAdsBProvider
import com.skypulse.flighttracker.core.directory.world.WorldLandDirectory
import com.skypulse.flighttracker.feature.live.scheduler.FlightLiveScheduler
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.feature.widget.receivers.SkyPulseFlightWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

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
            secondaryAirLabsSecrets = KeystoreSecretStore(
                file = File(filesDir, "skypulse_key_airlabs_secondary_v1.bin"),
                alias = "skypulse_airlabs_secondary_key_v1"
            ),
            defaultApiKey = BuildConfig.DEFAULT_AIRLABS_API_KEY,
            seedDemoOnFirstLaunch = BuildConfig.DEBUG,
            oagSecrets = KeystoreSecretStore(
                file = File(filesDir, "skypulse_key_oag_v1.bin"),
                alias = "skypulse_oag_key_v1"
            )
        )
        val httpClient = OkHttpClient.Builder()
            .connectTimeout(AppConfig.HTTP_CONNECT_TIMEOUT_SEC, TimeUnit.SECONDS)
            .readTimeout(AppConfig.HTTP_READ_TIMEOUT_SEC, TimeUnit.SECONDS)
            .callTimeout(AppConfig.HTTP_CALL_TIMEOUT_SEC, TimeUnit.SECONDS)
            .build()
        val fetcher = OkHttpFetcher(httpClient)
        telemetry = FlightTelemetryService(
            client = httpClient,
            httpFetcher = fetcher,
            adsbProviders = listOf(
                AdsbLolProvider(fetcher),
                AdsbFiProvider(fetcher),
                OpenSkyAdsBProvider(fetcher)
            ),
            metadataProviders = listOf(
                AdsbDbMetadataProvider(fetcher),
                AdsbLolRoutesetProvider(fetcher),
                HexDbMetadataProvider(fetcher)
            ),
            weatherProvider = AviationWeatherProvider(fetcher),
            onAirLabsCall = { snapshot ->
                appScope.launch { repository.recordAirLabsUsage(snapshot) }
            }
        )
        LiveFlightNotificationManager.ensureChannel(this)
        LauncherShortcuts.register(this)
        appScope.launch {
            try {
                AirportDirectory.loadFromAssets(this@SkyPulseApplication)
                AirlineDirectory.loadFromAssets(this@SkyPulseApplication)
                AirlineDirectory.loadAirportIcaoFromAssets(this@SkyPulseApplication)
                WorldLandDirectory.loadFromAssets(this@SkyPulseApplication)
                AircraftSpecsDirectory.loadFromAssets(this@SkyPulseApplication)
                repository.initialize()
                LauncherIconSwitcher.apply(this@SkyPulseApplication, repository.settings.value.appIconStyle)
            } finally {
                _ready.value = true
            }

            // Keep the T-3h automatic Live Notification alarm & Glance widget in sync with saved flights
            combine(repository.flights, repository.settings) { flights, settings -> flights to settings }
                .collect { (flights, settings) ->
                    FlightLiveScheduler.syncSchedule(
                        context = this@SkyPulseApplication,
                        flights = flights,
                        enabled = settings.autoSyncLiveNotification,
                        leadHours = settings.effectiveAutoLiveLeadHours
                    )
                    runCatching { SkyPulseFlightWidget.updateAllWidgets(this@SkyPulseApplication) }
                }
        }
    }

    suspend fun awaitReady() {
        ready.first { it }
    }
}
