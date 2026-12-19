package com.skypulse.flighttracker.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import com.skypulse.flighttracker.data.AirportDirectory
import com.skypulse.flighttracker.data.DemoFlights
import com.skypulse.flighttracker.data.FlightRepository
import com.skypulse.flighttracker.data.WorldLandDirectory
import com.skypulse.flighttracker.model.Airport
import com.skypulse.flighttracker.model.AppSettings
import com.skypulse.flighttracker.model.DataProviderMode
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import com.skypulse.flighttracker.model.ThemeMode
import com.skypulse.flighttracker.ui.components.SkyPulseMapView
import com.skypulse.flighttracker.ui.screens.FlightsScreen
import com.skypulse.flighttracker.ui.screens.MapScreen
import com.skypulse.flighttracker.ui.screens.PassportScreen
import com.skypulse.flighttracker.ui.screens.SettingsScreen
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme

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
