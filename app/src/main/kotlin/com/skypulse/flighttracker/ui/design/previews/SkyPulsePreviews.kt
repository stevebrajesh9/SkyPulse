package com.skypulse.flighttracker.ui.design.previews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.skypulse.flighttracker.feature.settings.airlabs.ui.AirLabsClipboardDetectedBanner
import com.skypulse.flighttracker.feature.settings.airlabs.ui.AirLabsOnboardingSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.storage.flights.DemoFlights
import com.skypulse.flighttracker.core.storage.flights.FlightRepository
import com.skypulse.flighttracker.core.directory.world.WorldLandDirectory
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.DataProviderMode
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.ThemeMode
import com.skypulse.flighttracker.feature.settings.attributions.AttributionsSheetContent
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii
import com.skypulse.flighttracker.feature.map.renderer.MapTileSource
import com.skypulse.flighttracker.feature.map.renderer.SkyPulseMapView
import com.skypulse.flighttracker.ui.design.surface.computeAdaptiveDisplayCornerRadii
import com.skypulse.flighttracker.feature.flights.screen.FlightsScreen
import com.skypulse.flighttracker.feature.map.hud.MapScreen
import com.skypulse.flighttracker.feature.passport.screen.PassportScreen
import com.skypulse.flighttracker.feature.settings.screen.SettingsScreen
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme

@Composable
private fun rememberPreviewFlights(): List<Flight> {
    val context = LocalContext.current
    return remember {
        runCatching { AirportDirectory.loadFromAssets(context) }
        runCatching { WorldLandDirectory.loadFromAssets(context) }
        val now = System.currentTimeMillis()
        val demo = DemoFlights.build(now).map { FlightClock.resolve(it, now) }
        if (demo.isNotEmpty()) demo else fallbackPreviewFlights(now)
    }
}

private fun fallbackPreviewFlights(now: Long): List<Flight> {
    val lhr = Airport("LHR", "EGLL", "London Heathrow", "London", "United Kingdom", 51.47, -0.4543, "Europe/London")
    val jfk = Airport("JFK", "KJFK", "John F. Kennedy Intl", "New York", "United States", 40.6413, -73.7781, "America/New_York")
    val sin = Airport("SIN", "WSSS", "Singapore Changi", "Singapore", "Singapore", 1.3644, 103.9915, "Asia/Singapore")
    val dep = now - 4 * 3_600_000L
    return listOf(
        FlightClock.resolve(
            Flight(
                id = "prev-ba117",
                flightNumber = "BA 117",
                airlineName = "British Airways",
                airlineCode = "BA",
                origin = lhr,
                destination = jfk,
                departureEpochMs = dep,
                arrivalEpochMs = dep + 475 * 60_000L,
                terminal = "T5",
                gate = "B36",
                baggageBelt = "4",
                seat = "14A",
                bookingRef = "SKYP9X",
                aircraftType = "Boeing 777-300ER",
                inboundAircraftNote = "Inbound G-STBN landed 14m early at LHR"
            ),
            now
        ),
        FlightClock.resolve(
            Flight(
                id = "prev-sq322",
                flightNumber = "SQ 322",
                airlineName = "Singapore Airlines",
                airlineCode = "SQ",
                origin = sin,
                destination = lhr,
                departureEpochMs = now + 24 * 3_600_000L,
                arrivalEpochMs = now + (24 * 60 + 850) * 60_000L,
                terminal = "T3",
                gate = "A14",
                seat = "19K",
                bookingRef = "SGP26U",
                aircraftType = "Airbus A380-800"
            ),
            now
        )
    )
}

private fun samplePreviewWeather(): Map<String, AirportWeather> = mapOf(
    "LHR" to AirportWeather(
        iata = "LHR",
        icao = "EGLL",
        tempCelsius = 14.0,
        windSpeedKnots = 12,
        conditionSummary = "Partly Cloudy"
    ),
    "JFK" to AirportWeather(
        iata = "JFK",
        icao = "KJFK",
        tempCelsius = 9.0,
        windSpeedKnots = 8,
        conditionSummary = "Clear"
    )
)

@Preview(name = "Flights Dark (Galaxy Ultra)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun FlightsScreenDarkPreview() {
    val flights = rememberPreviewFlights()
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        Box(Modifier.fillMaxSize()) {
            SkyPulseMapView(
                flights = flights,
                focusedFlight = flights.firstOrNull(),
                showAllRoutes = false,
                interactive = false
            )
            FlightsScreen(
                flights = flights,
                selectedFlight = flights.firstOrNull(),
                activeLiveFlight = flights.firstOrNull(),
                isSyncingRadar = false,
                airportWeather = samplePreviewWeather(),
                onSelectFlight = {},
                onExpandMap = {},
                onOpenSettings = {},
                onSyncRadar = {}
            )
        }
    }
}

@Preview(name = "Flights Light (Galaxy Ultra)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun FlightsScreenLightPreview() {
    val flights = rememberPreviewFlights()
    SkyPulseTheme(themeMode = ThemeMode.LIGHT) {
        Box(Modifier.fillMaxSize()) {
            SkyPulseMapView(
                flights = flights,
                focusedFlight = flights.firstOrNull(),
                showAllRoutes = false,
                interactive = false
            )
            FlightsScreen(
                flights = flights,
                selectedFlight = flights.firstOrNull(),
                activeLiveFlight = flights.firstOrNull(),
                isSyncingRadar = false,
                onSelectFlight = {},
                onExpandMap = {},
                onOpenSettings = {},
                onSyncRadar = {}
            )
        }
    }
}

@Preview(name = "Global Map Dark (Galaxy Ultra)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun MapScreenPreview() {
    val flights = rememberPreviewFlights()
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        Box(Modifier.fillMaxSize()) {
            SkyPulseMapView(
                flights = flights,
                focusedFlight = flights.firstOrNull(),
                showAllRoutes = true,
                interactive = true
            )
            MapScreen(
                flights = flights,
                selectedFlight = flights.firstOrNull(),
                showAllRoutes = true,
                onToggleShowAllRoutes = {},
                onRecenter = {},
                onSelectFlight = {}
            )
        }
    }
}

@Preview(name = "Global Map Light (Galaxy Ultra)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun MapScreenLightPreview() {
    val flights = rememberPreviewFlights()
    SkyPulseTheme(themeMode = ThemeMode.LIGHT) {
        Box(Modifier.fillMaxSize()) {
            SkyPulseMapView(
                flights = flights,
                focusedFlight = flights.firstOrNull(),
                showAllRoutes = true,
                interactive = true
            )
            MapScreen(
                flights = flights,
                selectedFlight = flights.firstOrNull(),
                showAllRoutes = true,
                onToggleShowAllRoutes = {},
                onRecenter = {},
                onSelectFlight = {}
            )
        }
    }
}

@Preview(name = "Passport Dark (Galaxy Ultra)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PassportScreenPreview() {
    val flights = rememberPreviewFlights()
    val (completed, upcoming) = flights.partition { it.isPast }
    val stats = FlightRepository.computePassportStats(completed, upcomingCount = upcoming.size)
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        PassportScreen(
            flights = flights,
            stats = stats,
            useMetricUnits = true,
            onSelectFlight = {},
            onDeleteFlight = {}
        )
    }
}

@Preview(name = "Settings Dark (Galaxy Ultra)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun SettingsScreenPreview() {
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        SettingsScreen(
            settings = AppSettings(providerMode = DataProviderMode.AIRLABS, apiKey = "preview-key-hidden", themeMode = ThemeMode.DARK),
            selectedFlight = rememberPreviewFlights().firstOrNull(),
            onUpdateSettings = {},
            onResetDemo = {},
            onRequestNotificationPermission = {},
            onClose = {}
        )
    }
}

@Preview(name = "Settings Light (Galaxy Ultra)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun SettingsScreenLightPreview() {
    SkyPulseTheme(themeMode = ThemeMode.LIGHT) {
        SettingsScreen(
            settings = AppSettings(providerMode = DataProviderMode.AIRLABS, apiKey = "preview-key-hidden", themeMode = ThemeMode.LIGHT),
            selectedFlight = rememberPreviewFlights().firstOrNull(),
            onUpdateSettings = {},
            onResetDemo = {},
            onRequestNotificationPermission = {},
            onClose = {}
        )
    }
}

@Preview(name = "Settings Play Flavor (No Updater)", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun SettingsScreenPlayFlavorPreview() {
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        SettingsScreen(
            settings = AppSettings(providerMode = DataProviderMode.OPENSKY, apiKey = "", themeMode = ThemeMode.DARK),
            selectedFlight = rememberPreviewFlights().firstOrNull(),
            updaterEnabled = false,
            onUpdateSettings = {},
            onResetDemo = {},
            onRequestNotificationPermission = {},
            onClose = {}
        )
    }
}

@Preview(name = "Flights Compact Rounded (360dp Pixel)", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
fun FlightsScreenCompactRoundedPreview() {
    val flights = rememberPreviewFlights()
    val pixelCorners = remember {
        computeAdaptiveDisplayCornerRadii(
            topLeftPx = 126f,
            topRightPx = 126f,
            bottomLeftPx = 126f,
            bottomRightPx = 126f,
            density = 3f,
            hasHardwareCorners = true
        )
    }
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        CompositionLocalProvider(LocalDisplayCornerRadii provides pixelCorners) {
            Box(Modifier.fillMaxSize()) {
                SkyPulseMapView(
                    flights = flights,
                    focusedFlight = flights.firstOrNull(),
                    showAllRoutes = false,
                    interactive = false
                )
                FlightsScreen(
                    flights = flights,
                    selectedFlight = flights.firstOrNull(),
                    activeLiveFlight = flights.firstOrNull(),
                    isSyncingRadar = false,
                    onSelectFlight = {},
                    onExpandMap = {},
                    onOpenSettings = {},
                    onSyncRadar = {}
                )
            }
        }
    }
}

@Preview(name = "Map OpenFreeMap Fallback", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun MapScreenOpenFreeMapPreview() {
    val flights = rememberPreviewFlights()
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        Box(Modifier.fillMaxSize()) {
            SkyPulseMapView(
                flights = flights,
                focusedFlight = flights.firstOrNull(),
                showAllRoutes = true,
                interactive = true
            )
            MapScreen(
                flights = flights,
                selectedFlight = flights.firstOrNull(),
                showAllRoutes = true,
                activeTileSource = MapTileSource.OPENFREEMAP,
                onToggleShowAllRoutes = {},
                onRecenter = {},
                onSelectFlight = {}
            )
        }
    }
}

@Preview(name = "Data Attributions Sheet", widthDp = 412, heightDp = 840, showBackground = true)
@Composable
fun AttributionsSheetPreview() {
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        AttributionsSheetContent(onClose = {})
    }
}

@Preview(name = "AirLabs Onboarding Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun AirLabsOnboardingDarkPreview() {
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        Box(
            Modifier
                .fillMaxSize()
                .background(SkyPulseTheme.colors.canvas)
        ) {
            AirLabsOnboardingSheet(
                visible = true,
                onVerifyAndSaveKey = { Result.success(Unit) },
                onSkip = {},
                onDismiss = {}
            )
        }
    }
}

@Preview(name = "AirLabs Onboarding Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun AirLabsOnboardingLightPreview() {
    SkyPulseTheme(themeMode = ThemeMode.LIGHT) {
        Box(
            Modifier
                .fillMaxSize()
                .background(SkyPulseTheme.colors.canvas)
        ) {
            AirLabsOnboardingSheet(
                visible = true,
                onVerifyAndSaveKey = { Result.success(Unit) },
                onSkip = {},
                onDismiss = {}
            )
        }
    }
}

@Preview(name = "AirLabs Clipboard Key Banner", widthDp = 412, heightDp = 200, showBackground = true)
@Composable
fun AirLabsClipboardBannerPreview() {
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SkyPulseTheme.colors.sheetBackground)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AirLabsClipboardDetectedBanner(
                candidateKey = "12345678-90ab-cdef-1234-567890abcdef",
                onConnect = {}
            )
            SkyPulseTheme(themeMode = ThemeMode.LIGHT) {
                AirLabsClipboardDetectedBanner(
                    candidateKey = "12345678-90ab-cdef-1234-567890abcdef",
                    onConnect = {}
                )
            }
        }
    }
}

@Preview(name = "Flights Tablet Landscape Dark (1280x800)", widthDp = 1280, heightDp = 800, showBackground = true)
@Composable
fun FlightsTabletLandscapeDarkPreview() {
    val flights = rememberPreviewFlights()
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        Box(Modifier.fillMaxSize()) {
            SkyPulseMapView(
                flights = flights,
                focusedFlight = flights.firstOrNull(),
                showAllRoutes = false,
                interactive = false,
                endPadding = 532.dp
            )
            FlightsScreen(
                flights = flights,
                selectedFlight = flights.firstOrNull(),
                activeLiveFlight = flights.firstOrNull(),
                isSyncingRadar = false,
                airportWeather = samplePreviewWeather(),
                onSelectFlight = {},
                onExpandMap = {},
                onOpenSettings = {},
                onSyncRadar = {}
            )
        }
    }
}

@Preview(name = "Flights Tablet Landscape Light (1280x800)", widthDp = 1280, heightDp = 800, showBackground = true)
@Composable
fun FlightsTabletLandscapeLightPreview() {
    val flights = rememberPreviewFlights()
    SkyPulseTheme(themeMode = ThemeMode.LIGHT) {
        Box(Modifier.fillMaxSize()) {
            SkyPulseMapView(
                flights = flights,
                focusedFlight = flights.firstOrNull(),
                showAllRoutes = false,
                interactive = false,
                endPadding = 532.dp
            )
            FlightsScreen(
                flights = flights,
                selectedFlight = flights.firstOrNull(),
                activeLiveFlight = flights.firstOrNull(),
                isSyncingRadar = false,
                airportWeather = samplePreviewWeather(),
                onSelectFlight = {},
                onExpandMap = {},
                onOpenSettings = {},
                onSyncRadar = {}
            )
        }
    }
}

@Preview(name = "Passport Tablet Landscape Dark (1280x800)", widthDp = 1280, heightDp = 800, showBackground = true)
@Composable
fun PassportTabletLandscapePreview() {
    val flights = rememberPreviewFlights()
    val (completed, upcoming) = flights.partition { it.isPast }
    val stats = FlightRepository.computePassportStats(completed, upcomingCount = upcoming.size)
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        PassportScreen(
            flights = flights,
            stats = stats,
            useMetricUnits = true,
            onSelectFlight = {},
            onDeleteFlight = {}
        )
    }
}

@Preview(name = "Passport Tablet Portrait Light (800x1280)", widthDp = 800, heightDp = 1280, showBackground = true)
@Composable
fun PassportTabletPortraitLightPreview() {
    val flights = rememberPreviewFlights()
    val (completed, upcoming) = flights.partition { it.isPast }
    val stats = FlightRepository.computePassportStats(completed, upcomingCount = upcoming.size)
    SkyPulseTheme(themeMode = ThemeMode.LIGHT) {
        PassportScreen(
            flights = flights,
            stats = stats,
            useMetricUnits = true,
            onSelectFlight = {},
            onDeleteFlight = {}
        )
    }
}
