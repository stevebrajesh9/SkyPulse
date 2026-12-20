package com.skypulse.flighttracker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.skypulse.flighttracker.data.AirLabsOnboardingLogic
import com.skypulse.flighttracker.data.AppUpdateState
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.ui.ColdStartAnimationGuard
import com.skypulse.flighttracker.ui.ColdStartLaunchOverlay
import com.skypulse.flighttracker.ui.SkyPulseViewModel
import com.skypulse.flighttracker.ui.StatusBanner
import com.skypulse.flighttracker.ui.components.AddFlightBottomSheet
import com.skypulse.flighttracker.ui.components.AirLabsOnboardingSheet
import com.skypulse.flighttracker.ui.components.AppleSheetOverlay
import com.skypulse.flighttracker.ui.components.AttributionsSheet
import com.skypulse.flighttracker.ui.components.LiquidGlassCircleButton
import com.skypulse.flighttracker.ui.components.LiquidGlassSurface
import com.skypulse.flighttracker.ui.components.LocalDisplayCornerRadii
import com.skypulse.flighttracker.ui.components.MapTileSource
import com.skypulse.flighttracker.ui.components.ProvideDisplayCornerRadii
import com.skypulse.flighttracker.ui.components.SkyPulseMapView
import com.skypulse.flighttracker.ui.screens.FlightsScreen
import com.skypulse.flighttracker.ui.screens.MapScreen
import com.skypulse.flighttracker.ui.screens.PassportScreen
import com.skypulse.flighttracker.ui.screens.SettingsScreen
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.theme.bouncyPress
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** 3 main tabs in the iOS 26 slide-to-select Liquid Glass pill (Settings opens via top-right Gear). */
enum class SkyPulseTab(val label: String, val icon: ImageVector) {
    FLIGHTS("Flights", Icons.Rounded.Flight),
    MAP("Map", Icons.Rounded.Map),
    PASSPORT("Passport", Icons.Rounded.Public)
}

class MainActivity : ComponentActivity() {

    private val vm: SkyPulseViewModel by viewModels()

    private val pendingSharedSheetOpen = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        val app = application as SkyPulseApplication
        splashScreen.setKeepOnScreenCondition { !app.ready.value }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        handleIncomingIntent(intent)
        setContent {
            val settings by vm.settings.collectAsState()
            SkyPulseTheme(themeMode = settings.themeMode) {
                val isDark = SkyPulseTheme.colors.isDark
                val view = LocalView.current
                SideEffect {
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !isDark
                    controller.isAppearanceLightNavigationBars = !isDark
                }
                ProvideDisplayCornerRadii {
                    SkyPulseApp(
                        vm = vm,
                        openSharedSheetRequest = pendingSharedSheetOpen.value,
                        onConsumeSharedSheetRequest = { pendingSharedSheetOpen.value = false }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_SEND) {
            val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            when {
                streamUri != null -> {
                    vm.scanUploadedTicket(streamUri)
                    pendingSharedSheetOpen.value = true
                }
                !sharedText.isNullOrBlank() -> {
                    vm.parseBookingEmailText(sharedText)
                    pendingSharedSheetOpen.value = true
                }
            }
            return
        }
        val flightId = intent.getStringExtra(EXTRA_FLIGHT_ID) ?: return
        vm.selectFlight(flightId)
    }

    companion object {
        const val EXTRA_FLIGHT_ID = "flight_id"
    }
}

@Composable
fun SkyPulseApp(
    vm: SkyPulseViewModel,
    openSharedSheetRequest: Boolean = false,
    onConsumeSharedSheetRequest: () -> Unit = {}
) {
    val colors = SkyPulseTheme.colors
    val cornerRadii = LocalDisplayCornerRadii.current
    val context = LocalContext.current
    val mapHazeState = rememberHazeState()
    val appReady by vm.appReady.collectAsState()
    val flights by vm.flights.collectAsState()
    val selectedFlight by vm.selectedFlight.collectAsState()
    val activeLiveFlight by vm.activeLiveFlight.collectAsState()
    val isSimulating by vm.isSimulatingLive.collectAsState()
    val isSyncingRadar by vm.isSyncingRadar.collectAsState()
    val isRefreshingQuota by vm.isRefreshingQuota.collectAsState()
    val settings by vm.settings.collectAsState()
    val passportStats by vm.passportStats.collectAsState()
    val statusBanner by vm.statusBanner.collectAsState()
    val updateState by vm.updateState.collectAsState()

    val isScanningTicket by vm.isScanningTicket.collectAsState()
    val parsedTicket by vm.parsedTicket.collectAsState()
    val ticketError by vm.ticketError.collectAsState()
    val isSearchingFlights by vm.isSearchingFlights.collectAsState()
    val searchResults by vm.searchResults.collectAsState()
    val searchError by vm.searchError.collectAsState()
    val airportWeather by vm.airportWeather.collectAsState()
    val isLookingUpRoute by vm.isLookingUpRoute.collectAsState()
    val keylessRouteResult by vm.keylessRouteResult.collectAsState()
    val keylessRouteError by vm.keylessRouteError.collectAsState()

    var currentTabName by rememberSaveable { mutableStateOf(SkyPulseTab.FLIGHTS.name) }
    val currentTab = runCatching { SkyPulseTab.valueOf(currentTabName) }.getOrDefault(SkyPulseTab.FLIGHTS)
    var showSearchSheet by rememberSaveable { mutableStateOf(false) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showOnboardingSheet by rememberSaveable { mutableStateOf(false) }
    var showAttributionsSheet by rememberSaveable { mutableStateOf(false) }
    var reopenSettingsAfterAuth by rememberSaveable { mutableStateOf(false) }
    var onboardingAutoChecked by rememberSaveable { mutableStateOf(false) }
    var mapShowAllRoutes by rememberSaveable { mutableStateOf(true) }
    var activeMapTileSource by remember { mutableStateOf(MapTileSource.CARTO) }
    var mapCameraResetKey by remember { mutableIntStateOf(0) }
    var pendingLiveAction by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }

    // Cold-start takeoff opening animation (plays strictly once per process cold launch;
    // automatically skipped when system reduced-motion ANIMATOR_DURATION_SCALE == 0f)
    var showColdStartOverlay by remember {
        val animatorScale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        mutableStateOf(ColdStartAnimationGuard.consumeShouldPlay(animatorScale))
    }
    var coldStartFinished by remember { mutableStateOf(!showColdStartOverlay) }

    LaunchedEffect(coldStartFinished, appReady, settings.apiKey, settings.onboardingDismissed) {
        if (coldStartFinished && appReady && !onboardingAutoChecked) {
            onboardingAutoChecked = true
            if (AirLabsOnboardingLogic.shouldAutoShowOnboarding(settings.apiKey, settings.onboardingDismissed)) {
                showOnboardingSheet = true
            }
        }
    }

    LaunchedEffect(openSharedSheetRequest) {
        if (openSharedSheetRequest) {
            showSearchSheet = true
            onConsumeSharedSheetRequest()
        }
    }

    // Apple iOS sheet depth: scale underlying app subtly down to 0.948f when any sheet rises
    var searchSheetFraction by remember { mutableFloatStateOf(0f) }
    var settingsSheetFraction by remember { mutableFloatStateOf(0f) }
    var onboardingSheetFraction by remember { mutableFloatStateOf(0f) }
    var attributionsSheetFraction by remember { mutableFloatStateOf(0f) }
    val activeSheetFraction = maxOf(
        searchSheetFraction,
        settingsSheetFraction,
        onboardingSheetFraction,
        attributionsSheetFraction
    )

    BackHandler(
        enabled = currentTab != SkyPulseTab.FLIGHTS &&
            !showSearchSheet &&
            !showSettingsSheet &&
            !showOnboardingSheet &&
            !showAttributionsSheet
    ) {
        currentTabName = SkyPulseTab.FLIGHTS.name
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingLiveAction
        pendingLiveAction = null
        if (granted && pending != null) {
            vm.startLiveNowBar(pending.first, pending.second, simulate = pending.third)
        }
    }

    fun triggerLiveNotification(flight: Flight, simulate: Boolean) {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPerm) {
            pendingLiveAction = Triple(flight.id, flight.flightNumber, simulate)
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        vm.startLiveNowBar(flight.id, flight.flightNumber, simulate = simulate)
    }

    LaunchedEffect(statusBanner?.id) {
        val current = statusBanner ?: return@LaunchedEffect
        val duration = if (current.canUndoDelete || current.actionLabel != null) 6_000L else 4_000L
        delay(duration)
        vm.dismissBanner()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        // Underlying app content with subtle iOS scale-down & hardware-adaptive rounded clip when a sheet opens
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1f - 0.052f * activeSheetFraction
                    scaleX = s
                    scaleY = s
                    clip = activeSheetFraction > 0.01f
                    shape = RoundedCornerShape((cornerRadii.backgroundCornerRadius.value * activeSheetFraction).dp)
                }
        ) {
            // Persistent vector MapLibre map (TextureView mode) tagged as Haze backdrop source.
            SkyPulseMapView(
                flights = flights,
                focusedFlight = selectedFlight,
                showAllRoutes = currentTab == SkyPulseTab.MAP && mapShowAllRoutes,
                interactive = currentTab == SkyPulseTab.MAP,
                isDarkTheme = colors.isDark,
                topPadding = if (currentTab == SkyPulseTab.MAP) 104.dp else 88.dp,
                bottomPadding = if (currentTab == SkyPulseTab.MAP) 176.dp else 430.dp,
                cameraResetKey = mapCameraResetKey,
                onMapTap = if (currentTab == SkyPulseTab.FLIGHTS) {
                    { currentTabName = SkyPulseTab.MAP.name }
                } else null,
                onActiveTileSourceChanged = { activeMapTileSource = it },
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = mapHazeState)
            )

            // Tab 1: Flights foreground card & carousel (glides smoothly down when switching to Map)
            AnimatedVisibility(
                visible = currentTab == SkyPulseTab.FLIGHTS,
                enter = slideInVertically(SkyPulseMotion.spatialSpring()) { it / 5 } +
                    fadeIn(SkyPulseMotion.effectSpring()),
                exit = slideOutVertically(SkyPulseMotion.gentleSpring()) { it / 4 } +
                    fadeOut(SkyPulseMotion.effectSpring())
            ) {
                FlightsScreen(
                    flights = flights,
                    selectedFlight = selectedFlight,
                    activeLiveFlight = activeLiveFlight,
                    isSyncingRadar = isSyncingRadar,
                    hasAvailableUpdate = BuildConfig.ENABLE_IN_APP_UPDATER && (
                        updateState is AppUpdateState.Available ||
                            updateState is AppUpdateState.ReadyToInstall
                        ),
                    hasApiKey = settings.apiKey.isNotBlank(),
                    useMetricUnits = settings.useMetricUnits,
                    airportWeather = airportWeather,
                    hazeState = mapHazeState,
                    onSelectFlight = vm::selectFlight,
                    onExpandMap = { currentTabName = SkyPulseTab.MAP.name },
                    onOpenSettings = { showSettingsSheet = true },
                    onSyncRadar = vm::syncSelectedFlightRadar
                )
            }

            // Tab 2: Map HUD overlay (floats cleanly above persistent MapLibre map)
            AnimatedVisibility(
                visible = currentTab == SkyPulseTab.MAP,
                enter = fadeIn(SkyPulseMotion.effectSpring()) +
                    scaleIn(initialScale = 0.98f, animationSpec = SkyPulseMotion.gentleSpring()),
                exit = fadeOut(SkyPulseMotion.effectSpring()) +
                    scaleOut(targetScale = 0.98f, animationSpec = SkyPulseMotion.gentleSpring())
            ) {
                MapScreen(
                    flights = flights,
                    selectedFlight = selectedFlight,
                    showAllRoutes = mapShowAllRoutes,
                    activeTileSource = activeMapTileSource,
                    hazeState = mapHazeState,
                    onToggleShowAllRoutes = {
                        mapShowAllRoutes = !mapShowAllRoutes
                        mapCameraResetKey++
                    },
                    onRecenter = { mapCameraResetKey++ },
                    onSelectFlight = { id ->
                        mapShowAllRoutes = false
                        vm.selectFlight(id)
                        mapCameraResetKey++
                    },
                    onOpenAttributions = { showAttributionsSheet = true }
                )
            }

            // Tab 3: Flight Passport (slides in cleanly over obsidian canvas)
            AnimatedVisibility(
                visible = currentTab == SkyPulseTab.PASSPORT,
                enter = slideInVertically(SkyPulseMotion.spatialSpring()) { it / 10 } +
                    fadeIn(SkyPulseMotion.effectSpring()),
                exit = slideOutVertically(SkyPulseMotion.gentleSpring()) { it / 12 } +
                    fadeOut(SkyPulseMotion.effectSpring())
            ) {
                PassportScreen(
                    flights = flights,
                    stats = passportStats,
                    useMetricUnits = settings.useMetricUnits,
                    onSelectFlight = { id ->
                        vm.selectFlight(id)
                        currentTabName = SkyPulseTab.FLIGHTS.name
                    },
                    onDeleteFlight = vm::deleteFlight
                )
            }

            // Clean Bottom Vertical Canvas Fade Gradient behind the Floating Liquid Glass Pills
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.42f to colors.canvas.copy(alpha = 0.72f),
                            0.78f to colors.canvas.copy(alpha = 0.94f),
                            1.0f to colors.canvas
                        )
                    )
            )

            // iOS 26 / 27 Slide-to-Select Liquid Glass Pill + Separate Circular Search Pill
            // Respects extra clearance on high-radius displays so curved bezels never crowd pills
            AppleLiquidGlassBottomBar(
                currentTab = currentTab,
                hazeState = mapHazeState,
                onSelectTab = { currentTabName = it.name },
                onOpenSearch = {
                    vm.clearParsedTicket()
                    vm.clearKeylessRouteLookup()
                    showSearchSheet = true
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = 18.dp + cornerRadii.bottomBarExtraHorizontalPadding,
                        end = 18.dp + cornerRadii.bottomBarExtraHorizontalPadding,
                        top = 12.dp,
                        bottom = 12.dp + cornerRadii.bottomBarExtraBottomPadding
                    )
                    .fillMaxWidth()
            )
        }

        // Top Floating Liquid Glass Status Banner
        FloatingStatusBanner(
            statusBanner = statusBanner,
            hazeState = mapHazeState,
            onUndoDelete = vm::undoDeleteFlight,
            onOpenSettings = {
                vm.dismissBanner()
                showSettingsSheet = true
            },
            onDismiss = vm::dismissBanner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp, start = 20.dp, end = 20.dp)
        )

        // Apple-style Flight Search / Add Flight / Boarding Pass Sheet (zero bounce glitch!)
        AddFlightBottomSheet(
            visible = showSearchSheet,
            latestUpcomingFlight = flights.firstOrNull { !it.isPast },
            isScanningTicket = isScanningTicket,
            parsedTicket = parsedTicket,
            ticketError = ticketError,
            isSearchingFlights = isSearchingFlights,
            searchResults = searchResults,
            searchError = searchError,
            hasAirLabsKey = settings.apiKey.isNotBlank(),
            isLookingUpRoute = isLookingUpRoute,
            keylessRouteResult = keylessRouteResult,
            keylessRouteError = keylessRouteError,
            onSearchFlightNumber = vm::searchByFlightNumber,
            onSearchRoute = vm::searchByRoute,
            onClearSearch = vm::clearFlightSearch,
            onLookupRouteKeyless = vm::lookupRouteKeyless,
            onClearKeylessRoute = vm::clearKeylessRouteLookup,
            onSelectSearchCandidate = { cand ->
                vm.addFromSearchCandidate(cand)
                currentTabName = SkyPulseTab.FLIGHTS.name
            },
            onUploadTicketUri = vm::scanUploadedTicket,
            onImportCalendarFlights = { items ->
                vm.importCalendarFlights(items)
                currentTabName = SkyPulseTab.FLIGHTS.name
            },
            onImportCsvFlights = { rows ->
                vm.importCsvFlights(rows)
                currentTabName = SkyPulseTab.FLIGHTS.name
            },
            onParseBookingEmailText = vm::parseBookingEmailText,
            onOpenFractionChanged = { searchSheetFraction = it },
            onDismiss = { showSearchSheet = false },
            onAddManualFlight = { num, orig, dest, date, dep, arr, term, gate, seat, pnr, pax, src, pin, boarding ->
                vm.addFlight(num, orig, dest, date, dep, arr, term, gate, seat, pnr, pax, src, pin, boardingTimeOverride = boarding)
                currentTabName = SkyPulseTab.FLIGHTS.name
            }
        )

        // Apple-style Settings Sheet (opened via top-right Gear icon)
        AppleSheetOverlay(
            visible = showSettingsSheet,
            onDismiss = { showSettingsSheet = false },
            onOpenFractionChanged = { settingsSheetFraction = it }
        ) { requestClose ->
            SettingsScreen(
                settings = settings,
                selectedFlight = selectedFlight ?: flights.firstOrNull(),
                activeLiveFlight = activeLiveFlight,
                isSimulating = isSimulating,
                updateState = updateState,
                updaterEnabled = BuildConfig.ENABLE_IN_APP_UPDATER,
                onCheckForUpdates = {
                    if (BuildConfig.ENABLE_IN_APP_UPDATER) vm.checkForUpdates(quiet = false)
                },
                onDownloadUpdate = { manifest ->
                    if (BuildConfig.ENABLE_IN_APP_UPDATER) vm.downloadUpdate(manifest)
                },
                onInstallApk = { apkFile ->
                    if (!BuildConfig.ENABLE_IN_APP_UPDATER) return@SettingsScreen
                    if (vm.updateManager.canRequestPackageInstalls(context)) {
                        context.startActivity(vm.updateManager.buildInstallIntent(context, apkFile))
                    } else {
                        vm.notifyInstallPermissionNeeded()
                        vm.updateManager.openUnknownSourcesSettings(context)
                    }
                },
                onUpdateSettings = vm::updateSettings,
                onPinNowBar = { flight -> triggerLiveNotification(flight, simulate = false) },
                onSimulateLive = { flight -> triggerLiveNotification(flight, simulate = true) },
                onStopLive = vm::stopLiveNowBar,
                onResetDemo = vm::resetDemoFlights,
                onRequestNotificationPermission = {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                onOpenAirLabsAuth = {
                    // Unmount SettingsScreen completely while AirLabs auth is active so Android
                    // Autofill can never target Settings' API key field instead of the password input.
                    reopenSettingsAfterAuth = true
                    showSettingsSheet = false
                    showOnboardingSheet = true
                },
                onOpenAttributions = { showAttributionsSheet = true },
                isRefreshingQuota = isRefreshingQuota,
                onRefreshQuota = vm::refreshAirLabsQuota,
                onClose = requestClose
            )
        }

        // Visible Map & Data Source Attributions Sheet (from Map chip or Settings)
        AttributionsSheet(
            visible = showAttributionsSheet,
            onDismiss = { showAttributionsSheet = false },
            onOpenFractionChanged = { attributionsSheetFraction = it }
        )

        // Custom In-App AirLabs Onboarding / Registration & Login Sheet
        AirLabsOnboardingSheet(
            visible = showOnboardingSheet,
            onVerifyAndSaveKey = vm::verifyAndSaveAirLabsKey,
            onSkip = vm::dismissOnboarding,
            onDismiss = {
                showOnboardingSheet = false
                if (reopenSettingsAfterAuth) {
                    reopenSettingsAfterAuth = false
                    showSettingsSheet = true
                }
            },
            onOpenFractionChanged = { onboardingSheetFraction = it }
        )

        // One-shot cold-start takeoff transition overlay (removed from composition once finished)
        if (showColdStartOverlay) {
            ColdStartLaunchOverlay(
                isDark = colors.isDark,
                onFinished = {
                    showColdStartOverlay = false
                    coldStartFinished = true
                }
            )
        }
    }
}

/**
 * Apple iOS 26 / 27 Liquid Glass Bottom Bar:
 *  - Left translucent capsule holds the 3 tabs with **slide-to-select** scrubbing + lens expansion + haptics.
 *  - Right standalone circular Liquid Glass Search pill opens Add / Search Flight.
 *  - Icons and labels use `includeFontPadding = false` to sit optically dead-center inside the pill.
 */
@Composable
private fun AppleLiquidGlassBottomBar(
    currentTab: SkyPulseTab,
    hazeState: HazeState,
    onSelectTab: (SkyPulseTab) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val tabs = SkyPulseTab.entries
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val compactLabelStyle = remember {
        TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: 3-Tab Slide-to-Select Liquid Glass Pill (real Haze blur, zero shadow artifacts)
        LiquidGlassSurface(
            shape = RoundedCornerShape(50),
            hazeState = hazeState,
            modifier = Modifier
                .weight(1f)
                .height(62.dp)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 5.dp, vertical = 5.dp)
            ) {
                val slotWidthDp = maxWidth / tabs.size
                val slotWidthPx = with(density) { slotWidthDp.toPx() }
                val maxOffsetPx = slotWidthPx * (tabs.size - 1)

                var isDragging by remember { mutableStateOf(false) }
                var dragOffsetPx by remember { mutableFloatStateOf(currentTab.ordinal * slotWidthPx) }
                val latestTab by rememberUpdatedState(currentTab)
                val latestOnSelectTab by rememberUpdatedState(onSelectTab)

                val animatedOffsetDp by animateDpAsState(
                    targetValue = slotWidthDp * currentTab.ordinal,
                    animationSpec = SkyPulseMotion.snappySpring(),
                    label = "liquid_lens_slide"
                )
                val lensScaleX by animateFloatAsState(
                    targetValue = if (isDragging) 1.07f else 1.0f,
                    animationSpec = SkyPulseMotion.snappySpring(),
                    label = "lens_scale_x"
                )
                val lensScaleY by animateFloatAsState(
                    targetValue = if (isDragging) 1.04f else 1.0f,
                    animationSpec = SkyPulseMotion.snappySpring(),
                    label = "lens_scale_y"
                )

                val currentOffsetPx = if (isDragging) {
                    dragOffsetPx.coerceIn(0f, maxOffsetPx)
                } else {
                    with(density) { animatedOffsetDp.toPx() }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(slotWidthPx) {
                            detectHorizontalDragGestures(
                                onDragStart = { startOffset ->
                                    isDragging = true
                                    dragOffsetPx = (startOffset.x - slotWidthPx * 0.5f).coerceIn(0f, maxOffsetPx)
                                    val idx = (dragOffsetPx / slotWidthPx).roundToInt().coerceIn(0, tabs.lastIndex)
                                    if (tabs[idx] != latestTab) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnSelectTab(tabs[idx])
                                    }
                                },
                                onHorizontalDrag = { _, dragAmount ->
                                    dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(0f, maxOffsetPx)
                                    val idx = (dragOffsetPx / slotWidthPx).roundToInt().coerceIn(0, tabs.lastIndex)
                                    if (tabs[idx] != latestTab) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnSelectTab(tabs[idx])
                                    }
                                },
                                onDragEnd = { isDragging = false },
                                onDragCancel = { isDragging = false }
                            )
                        }
                ) {
                    // Gliding Liquid Glass Active Lens Capsule with subtle top rim
                    Surface(
                        color = colors.glassPillActiveLens,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.6.dp, colors.glassPillLensBorder),
                        modifier = Modifier
                            .offset { IntOffset(currentOffsetPx.roundToInt(), 0) }
                            .width(slotWidthDp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = lensScaleX
                                scaleY = lensScaleY
                            }
                    ) {}

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEach { tab ->
                            val selected = tab == currentTab
                            val interaction = remember { MutableInteractionSource() }
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.10f else 1.0f,
                                animationSpec = SkyPulseMotion.snappySpring(),
                                label = "tab_icon_scale_${tab.name}"
                            )
                            val tint by animateColorAsState(
                                targetValue = if (selected) colors.cyan else colors.textPrimary.copy(alpha = 0.80f),
                                animationSpec = SkyPulseMotion.effectSpring(),
                                label = "tab_tint_${tab.name}"
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .bouncyPress(interaction, pressedScale = 0.93f)
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = null,
                                        role = Role.Tab
                                    ) {
                                        if (!selected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(tab)
                                        }
                                    }
                                    .padding(top = 2.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier
                                        .size(21.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = tab.label,
                                    style = compactLabelStyle,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = tint,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right: Separated Circular Liquid Glass Search Pill (real Haze blur, zero shadow artifacts)
        LiquidGlassCircleButton(
            icon = Icons.Rounded.Search,
            contentDescription = "Search or add flight",
            size = 62.dp,
            iconSize = 25.dp,
            hazeState = hazeState,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenSearch()
            }
        )
    }
}

/**
 * Semi-translucent Liquid Glass floating status banner matching the bottom nav pill & Settings
 * gear button. Caches the last non-null [StatusBanner] so the pill keeps its full text & width
 * throughout the entire exit animation, and supports tap or swipe-up to dismiss early.
 */
@Composable
private fun FloatingStatusBanner(
    statusBanner: StatusBanner?,
    hazeState: HazeState,
    onUndoDelete: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    var lastNonNullBanner by remember { mutableStateOf<StatusBanner?>(null) }
    SideEffect {
        if (statusBanner != null) lastNonNullBanner = statusBanner
    }
    val displayBanner = statusBanner ?: lastNonNullBanner
    val bannerShape = RoundedCornerShape(26.dp)

    AnimatedVisibility(
        visible = statusBanner != null,
        enter = slideInVertically(SkyPulseMotion.bannerEnterSpring()) { -it / 2 } +
            scaleIn(initialScale = 0.94f, animationSpec = SkyPulseMotion.bannerEnterSpring()) +
            fadeIn(SkyPulseMotion.bannerFadeTween()),
        exit = slideOutVertically(SkyPulseMotion.bannerExitTween()) { -it / 2 } +
            scaleOut(targetScale = 0.95f, animationSpec = SkyPulseMotion.bannerExitTween()) +
            fadeOut(SkyPulseMotion.bannerFadeTween()),
        modifier = modifier
    ) {
        LiquidGlassSurface(
            shape = bannerShape,
            hazeState = hazeState,
            modifier = Modifier
                .animateContentSize(animationSpec = SkyPulseMotion.gentleSpring())
                .pointerInput(Unit) {
                    var cumulativeDragY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { cumulativeDragY = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            cumulativeDragY += dragAmount
                            if (cumulativeDragY < -28f) onDismiss()
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                AnimatedContent(
                    targetState = displayBanner,
                    contentKey = { it?.id },
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    },
                    label = "status_banner_content"
                ) { banner ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.emerald)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = banner?.message.orEmpty(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        val actionText = when {
                            banner?.canUndoDelete == true -> "UNDO"
                            !banner?.actionLabel.isNullOrBlank() -> banner.actionLabel
                            else -> null
                        }
                        if (actionText != null) {
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = {
                                    when {
                                        banner?.canUndoDelete == true -> onUndoDelete()
                                        banner?.opensSettings == true -> onOpenSettings()
                                        else -> onDismiss()
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = actionText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.emerald
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
