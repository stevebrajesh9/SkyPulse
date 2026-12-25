package com.skypulse.flighttracker.app

import com.skypulse.flighttracker.BuildConfig

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.feature.settings.airlabs.logic.AirLabsOnboardingLogic
import com.skypulse.flighttracker.core.updater.AppUpdateState
import com.skypulse.flighttracker.feature.importexport.share.FlightShareCodec
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateController
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateControllerFactory
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateState
import com.skypulse.flighttracker.feature.importexport.share.SharedFlightPayload
import com.skypulse.flighttracker.feature.live.scheduler.FlightLiveScheduler
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.ui.animation.launch.ColdStartAnimationGuard
import com.skypulse.flighttracker.ui.animation.launch.ColdStartLaunchOverlay
import com.skypulse.flighttracker.core.state.SkyPulseViewModel
import com.skypulse.flighttracker.core.state.StatusBanner
import com.skypulse.flighttracker.feature.addflight.sheet.AddFlightBottomSheet
import com.skypulse.flighttracker.feature.addflight.sheet.AddFlightInitialMode
import com.skypulse.flighttracker.feature.settings.airlabs.ui.AirLabsOnboardingSheet
import com.skypulse.flighttracker.ui.design.sheets.AppleSheetOverlay
import com.skypulse.flighttracker.feature.settings.attributions.AttributionsSheet
import com.skypulse.flighttracker.feature.settings.faq.FaqSheet
import com.skypulse.flighttracker.ui.design.controls.FlightDateSelector
import com.skypulse.flighttracker.ui.design.surface.LiquidGlassCircleButton
import com.skypulse.flighttracker.ui.design.surface.LiquidGlassSurface
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii
import com.skypulse.flighttracker.feature.map.renderer.MapTileSource
import com.skypulse.flighttracker.ui.design.surface.ProvideDisplayCornerRadii
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.feature.map.renderer.SkyPulseMapView
import com.skypulse.flighttracker.ui.design.controls.skyPulseTextFieldColors
import com.skypulse.flighttracker.feature.flights.screen.FlightsScreen
import com.skypulse.flighttracker.feature.flights.sheets.GatePassBarcodeSheet
import com.skypulse.flighttracker.feature.flights.sheets.WeatherDetailSheet
import com.skypulse.flighttracker.feature.flights.sheets.YourPlaneSheet
import com.skypulse.flighttracker.feature.map.hud.MapScreen
import com.skypulse.flighttracker.feature.passport.screen.PassportScreen
import com.skypulse.flighttracker.feature.settings.screen.SettingsScreen
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.ProvideReducedBlur
import com.skypulse.flighttracker.ui.animation.specs.ProvideReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.design.theme.applySkyPulseSystemBarAppearance
import com.skypulse.flighttracker.ui.design.theme.enableSkyPulseEdgeToEdge
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.design.theme.rememberSkyPulseLayoutMetrics
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import com.skypulse.flighttracker.feature.importexport.share.ImportSharedFlightSheet
import com.skypulse.flighttracker.feature.passport.actions.PassportTripActionsSheet
import com.skypulse.flighttracker.ui.design.controls.AppleLiquidGlassBottomBar
import com.skypulse.flighttracker.ui.design.controls.FloatingStatusBanner


@Composable
fun SkyPulseApp(
    vm: SkyPulseViewModel,
    playUpdateController: PlayStoreUpdateController? = null,
    openSharedSheetRequest: Boolean = false,
    onConsumeSharedSheetRequest: () -> Unit = {},
    openMapRequest: Boolean = false,
    onConsumeOpenMapRequest: () -> Unit = {},
    shortcutDestination: ShortcutDestination? = null,
    onConsumeShortcutDestination: () -> Unit = {}
) {
    val colors = SkyPulseTheme.colors
    val cornerRadii = LocalDisplayCornerRadii.current
    val layout = rememberSkyPulseLayoutMetrics()
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current
    val mapHazeState = rememberHazeState()
    val appReady by vm.appReady.collectAsStateWithLifecycle()
    val flights by vm.flights.collectAsStateWithLifecycle()
    val selectedFlight by vm.selectedFlight.collectAsStateWithLifecycle()
    val activeLiveFlight by vm.activeLiveFlight.collectAsStateWithLifecycle()
    val isSimulating by vm.isSimulatingLive.collectAsStateWithLifecycle()
    val isSyncingRadar by vm.isSyncingRadar.collectAsStateWithLifecycle()
    val isRefreshingQuota by vm.isRefreshingQuota.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val passportStats by vm.passportStats.collectAsStateWithLifecycle()
    val statusBanner by vm.statusBanner.collectAsStateWithLifecycle()
    val updateState by vm.updateState.collectAsStateWithLifecycle()
    val playUpdateState = playUpdateController?.state?.collectAsStateWithLifecycle()?.value ?: PlayStoreUpdateState.Idle

    val isScanningTicket by vm.isScanningTicket.collectAsStateWithLifecycle()
    val parsedTicket by vm.parsedTicket.collectAsStateWithLifecycle()
    val parsedMultiTicket by vm.parsedMultiTicket.collectAsStateWithLifecycle()
    val pendingSharedFlight by vm.pendingSharedFlight.collectAsStateWithLifecycle()
    val ticketError by vm.ticketError.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var shareTargetFlight by remember { mutableStateOf<Flight?>(null) }
    var yourPlaneTargetFlight by remember { mutableStateOf<Flight?>(null) }
    var gatePassTargetFlight by remember { mutableStateOf<Flight?>(null) }
    var weatherDetailTarget by remember { mutableStateOf<Pair<com.skypulse.flighttracker.core.model.flight.Airport, com.skypulse.flighttracker.core.model.flight.AirportWeather?>?>(null) }
    val isSearchingFlights by vm.isSearchingFlights.collectAsStateWithLifecycle()
    val searchResults by vm.searchResults.collectAsStateWithLifecycle()
    val searchError by vm.searchError.collectAsStateWithLifecycle()
    val airportWeather by vm.airportWeather.collectAsStateWithLifecycle()
    val clockNowMs by vm.clockNowMs.collectAsStateWithLifecycle()
    val isLookingUpRoute by vm.isLookingUpRoute.collectAsStateWithLifecycle()
    val keylessRouteResult by vm.keylessRouteResult.collectAsStateWithLifecycle()
    val keylessRouteError by vm.keylessRouteError.collectAsStateWithLifecycle()

    var currentTabName by rememberSaveable { mutableStateOf(SkyPulseTab.FLIGHTS.name) }
    val currentTab = runCatching { SkyPulseTab.valueOf(currentTabName) }.getOrDefault(SkyPulseTab.FLIGHTS)
    var showSearchSheet by rememberSaveable { mutableStateOf(false) }
    var searchSheetInitialModeName by rememberSaveable { mutableStateOf(AddFlightInitialMode.SEARCH.name) }
    val searchSheetInitialMode = runCatching { AddFlightInitialMode.valueOf(searchSheetInitialModeName) }
        .getOrDefault(AddFlightInitialMode.SEARCH)
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showOnboardingSheet by rememberSaveable { mutableStateOf(false) }
    var showAttributionsSheet by rememberSaveable { mutableStateOf(false) }
    var showFaqSheet by rememberSaveable { mutableStateOf(false) }
    var reopenSettingsAfterAuth by rememberSaveable { mutableStateOf(false) }
    var onboardingAutoChecked by rememberSaveable { mutableStateOf(false) }
    var mapShowAllRoutes by rememberSaveable { mutableStateOf(true) }
    var activeMapTileSource by remember { mutableStateOf(MapTileSource.CARTO) }
    var mapCameraResetKey by remember { mutableIntStateOf(0) }
    var pullToMapOffsetDp by remember { mutableFloatStateOf(0f) }
    var pendingLiveAction by remember { mutableStateOf<Triple<String, String, Boolean>?>(null) }
    var notifPromptTriggeredFromSettings by remember { mutableStateOf(false) }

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

    // "Simpler Animations" is loaded asynchronously with settings: skip the launch animation as soon as it is known.
    LaunchedEffect(appReady, settings.simplerAnimations) {
        if (appReady && settings.simplerAnimations && showColdStartOverlay) {
            showColdStartOverlay = false
            coldStartFinished = true
        }
    }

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

    LaunchedEffect(openMapRequest) {
        if (openMapRequest) {
            mapShowAllRoutes = false
            currentTabName = SkyPulseTab.MAP.name
            mapCameraResetKey++
            onConsumeOpenMapRequest()
        }
    }

    LaunchedEffect(shortcutDestination) {
        val dest = shortcutDestination ?: return@LaunchedEffect
        when (dest) {
            ShortcutDestination.SEARCH -> {
                showSettingsSheet = false
                vm.clearParsedTicket()
                vm.clearKeylessRouteLookup()
                searchSheetInitialModeName = AddFlightInitialMode.SEARCH.name
                showSearchSheet = true
            }
            ShortcutDestination.SCAN -> {
                showSettingsSheet = false
                vm.clearParsedTicket()
                vm.clearKeylessRouteLookup()
                searchSheetInitialModeName = AddFlightInitialMode.SCAN.name
                showSearchSheet = true
            }
            ShortcutDestination.MAP -> {
                showSearchSheet = false
                showSettingsSheet = false
                currentTabName = SkyPulseTab.MAP.name
            }
        }
        onConsumeShortcutDestination()
    }

    // Apple iOS sheet depth: scale underlying app subtly down to 0.948f when any sheet rises
    var searchSheetFraction by remember { mutableFloatStateOf(0f) }
    var settingsSheetFraction by remember { mutableFloatStateOf(0f) }
    var onboardingSheetFraction by remember { mutableFloatStateOf(0f) }
    var attributionsSheetFraction by remember { mutableFloatStateOf(0f) }
    var faqSheetFraction by remember { mutableFloatStateOf(0f) }
    var shareSheetFraction by remember { mutableFloatStateOf(0f) }
    var importSheetFraction by remember { mutableFloatStateOf(0f) }
    var yourPlaneSheetFraction by remember { mutableFloatStateOf(0f) }
    var gatePassSheetFraction by remember { mutableFloatStateOf(0f) }
    var weatherDetailSheetFraction by remember { mutableFloatStateOf(0f) }
    val activeSheetFraction = maxOf(
        searchSheetFraction,
        settingsSheetFraction,
        onboardingSheetFraction,
        attributionsSheetFraction,
        faqSheetFraction,
        shareSheetFraction,
        importSheetFraction,
        yourPlaneSheetFraction,
        gatePassSheetFraction,
        weatherDetailSheetFraction
    )

    BackHandler(
        enabled = currentTab != SkyPulseTab.FLIGHTS &&
            !showSearchSheet &&
            !showSettingsSheet &&
            !showOnboardingSheet &&
            !showAttributionsSheet &&
            !showFaqSheet &&
            shareTargetFlight == null &&
            pendingSharedFlight == null &&
            yourPlaneTargetFlight == null &&
            gatePassTargetFlight == null &&
            weatherDetailTarget == null
    ) {
        currentTabName = SkyPulseTab.FLIGHTS.name
    }

    fun launchCsvShare(file: File, chooserTitle: String) {
        runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, chooserTitle))
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingLiveAction
        val fromSettings = notifPromptTriggeredFromSettings
        pendingLiveAction = null
        notifPromptTriggeredFromSettings = false
        if (granted && pending != null) {
            vm.startLiveNowBar(pending.first, pending.second, simulate = pending.third)
        } else if (!granted && fromSettings) {
            val activity = context as? ComponentActivity
            val canAskAgain = activity != null && ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.POST_NOTIFICATIONS
            )
            if (!canAskAgain) {
                LiveFlightNotificationManager.openAppNotificationSettings(context)
            }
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
            val isTabLandFlights = layout.isTabletLandscape && currentTab == SkyPulseTab.FLIGHTS
            val isTabLandMap = layout.isTabletLandscape && currentTab == SkyPulseTab.MAP
            SkyPulseMapView(
                flights = flights,
                focusedFlight = selectedFlight,
                showAllRoutes = currentTab == SkyPulseTab.MAP && mapShowAllRoutes,
                interactive = currentTab == SkyPulseTab.MAP,
                isMapTabActive = currentTab == SkyPulseTab.MAP || isTabLandFlights,
                pullToMapOffsetDp = pullToMapOffsetDp,
                isDarkTheme = colors.isDark,
                isRedDot = colors.isRedDot,
                topPadding = when {
                    isTabLandFlights -> 96.dp
                    isTabLandMap -> 108.dp
                    currentTab == SkyPulseTab.MAP -> 104.dp
                    else -> 88.dp
                },
                bottomPadding = when {
                    isTabLandFlights -> 56.dp
                    isTabLandMap -> 112.dp
                    currentTab == SkyPulseTab.MAP -> 176.dp
                    else -> 490.dp
                },
                endPadding = if (isTabLandFlights) layout.flightsRightPaneWidth + 32.dp else 52.dp,
                cameraResetKey = mapCameraResetKey,
                onMapTap = if (currentTab == SkyPulseTab.FLIGHTS) {
                    { currentTabName = SkyPulseTab.MAP.name }
                } else null,
                onActiveTileSourceChanged = { activeMapTileSource = it },
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = mapHazeState)
            )

            // Tab 1: Flights foreground card & carousel (crisp ease-out exit, tight spatial enter)
            AnimatedVisibility(
                visible = currentTab == SkyPulseTab.FLIGHTS,
                enter = if (reducedMotion) fadeIn(tween(0)) else slideInVertically(SkyPulseMotion.utilitySpring()) { it / 7 } +
                    fadeIn(SkyPulseMotion.utilityFadeTween()),
                exit = if (reducedMotion) fadeOut(tween(0)) else slideOutVertically(SkyPulseMotion.tabExitTween()) { it / 6 } +
                    fadeOut(SkyPulseMotion.tabExitTween())
            ) {
                FlightsScreen(
                    flights = flights,
                    selectedFlight = selectedFlight,
                    activeLiveFlight = activeLiveFlight,
                    isSyncingRadar = isSyncingRadar,
                    hasAvailableUpdate = (BuildConfig.ENABLE_IN_APP_UPDATER && (
                        updateState is AppUpdateState.Available ||
                            updateState is AppUpdateState.ReadyToInstall
                        )) || (playUpdateState is PlayStoreUpdateState.Available ||
                        playUpdateState is PlayStoreUpdateState.ReadyToRestart),
                    hasApiKey = settings.apiKey.isNotBlank(),
                    useMetricUnits = settings.useMetricUnits,
                    use24HourClock = settings.use24HourClock,
                    autoLiveLeadHours = settings.effectiveAutoLiveLeadHours,
                    clockNowMs = clockNowMs,
                    airportWeather = airportWeather,
                    hazeState = mapHazeState,
                    onSelectFlight = vm::selectFlight,
                    onExpandMap = { currentTabName = SkyPulseTab.MAP.name },
                    onOpenSettings = { showSettingsSheet = true },
                    onSyncRadar = vm::syncSelectedFlightRadar,
                    onBookingRefCopied = vm::notifyBookingRefCopied,
                    onOpenYourPlane = { target ->
                        gatePassTargetFlight = null
                        weatherDetailTarget = null
                        yourPlaneTargetFlight = target
                    },
                    onOpenGatePass = { target ->
                        yourPlaneTargetFlight = null
                        weatherDetailTarget = null
                        gatePassTargetFlight = target
                    },
                    onOpenWeatherDetail = { airport, weather ->
                        yourPlaneTargetFlight = null
                        gatePassTargetFlight = null
                        weatherDetailTarget = airport to weather
                    },
                    onPullToMapOffsetChange = { pullToMapOffsetDp = it }
                )
            }

            // Tab 2: Map HUD overlay (floats cleanly above persistent MapLibre map)
            AnimatedVisibility(
                visible = currentTab == SkyPulseTab.MAP,
                enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(SkyPulseMotion.utilityFadeTween()) +
                    scaleIn(initialScale = 0.985f, animationSpec = SkyPulseMotion.utilitySpring()),
                exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(SkyPulseMotion.tabExitTween()) +
                    scaleOut(targetScale = 0.985f, animationSpec = SkyPulseMotion.tabExitTween())
            ) {
                MapScreen(
                    flights = flights,
                    selectedFlight = selectedFlight,
                    showAllRoutes = mapShowAllRoutes,
                    clockNowMs = clockNowMs,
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
                enter = if (reducedMotion) fadeIn(tween(0)) else slideInVertically(SkyPulseMotion.utilitySpring()) { it / 14 } +
                    fadeIn(SkyPulseMotion.utilityFadeTween()),
                exit = if (reducedMotion) fadeOut(tween(0)) else slideOutVertically(SkyPulseMotion.tabExitTween()) { it / 16 } +
                    fadeOut(SkyPulseMotion.tabExitTween())
            ) {
                PassportScreen(
                    flights = flights,
                    stats = passportStats,
                    useMetricUnits = settings.useMetricUnits,
                    use24HourClock = settings.use24HourClock,
                    onSelectFlight = { id ->
                        vm.selectFlight(id)
                        currentTabName = SkyPulseTab.FLIGHTS.name
                    },
                    onDeleteFlight = vm::deleteFlight,
                    onShareFlight = { target -> shareTargetFlight = target }
                )
            }

            // Clean Bottom Vertical Canvas Fade Gradient behind the Floating Liquid Glass Pills
            if (!layout.isTabletLandscape) {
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
            }

            // iOS 26 / 27 Slide-to-Select Liquid Glass Pill + Separate Circular Search Pill
            // Portrait: full-width capsule. Tablet landscape: compact pill anchored BottomEnd for thumb access.
            AppleLiquidGlassBottomBar(
                currentTab = currentTab,
                hazeState = mapHazeState,
                compactRightAligned = layout.isTabletLandscape,
                onSelectTab = { currentTabName = it.name },
                onOpenSearch = {
                    vm.clearParsedTicket()
                    vm.clearKeylessRouteLookup()
                    searchSheetInitialModeName = AddFlightInitialMode.SEARCH.name
                    showSearchSheet = true
                },
                modifier = Modifier
                    .align(if (layout.isTabletLandscape) Alignment.BottomEnd else Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = if (layout.isTabletLandscape) 0.dp else 18.dp + cornerRadii.bottomBarExtraHorizontalPadding,
                        end = (if (layout.isTabletLandscape) 20.dp else 18.dp) + cornerRadii.bottomBarExtraHorizontalPadding,
                        top = 12.dp,
                        bottom = 12.dp + cornerRadii.bottomBarExtraBottomPadding
                    )
                    .then(if (layout.isTabletLandscape) Modifier else Modifier.fillMaxWidth())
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
            initialMode = searchSheetInitialMode,
            latestUpcomingFlight = flights.firstOrNull { !it.isPast },
            savedFlights = flights,
            isScanningTicket = isScanningTicket,
            parsedTicket = parsedTicket,
            parsedMultiTicket = parsedMultiTicket,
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
            onImportMultiTicketLegs = { legs ->
                vm.importMultiTicketLegs(legs)
                currentTabName = SkyPulseTab.FLIGHTS.name
            },
            onParseBookingEmailText = vm::parseBookingEmailText,
            onDidParseSharedLink = { showSearchSheet = false },
            onScanShortcutLaunched = {
                searchSheetInitialModeName = AddFlightInitialMode.IMPORT_SYNC.name
            },
            onOpenFractionChanged = { searchSheetFraction = it },
            onDismiss = { showSearchSheet = false },
            onAddManualFlight = { num, orig, dest, date, dep, arr, term, gate, seat, pnr, pax, src, pin, boarding ->
                vm.addFlight(
                    num, orig, dest, date, dep, arr, term, gate, seat, pnr, pax, src, pin,
                    boardingTimeOverride = boarding,
                    allowSmartMerge = true
                )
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
                flightCount = flights.size,
                selectedFlight = selectedFlight ?: flights.firstOrNull(),
                activeLiveFlight = activeLiveFlight,
                isSimulating = isSimulating,
                updateState = updateState,
                playUpdateState = playUpdateState,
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
                onCheckPlayUpdates = { playUpdateController?.checkForUpdate(quiet = false) },
                onStartPlayUpdate = {
                    val act = context as? ComponentActivity
                    if (act != null) playUpdateController?.startFlexibleUpdate(act)
                },
                onCompletePlayUpdate = { playUpdateController?.completeUpdate() },
                onUpdateSettings = vm::updateSettings,
                onSetReducedBlur = vm::setReducedBlur,
                onSetSimplerAnimations = vm::setSimplerAnimations,
                onSetBatterySaver = vm::setBatterySaver,
                onExportCsvToUri = vm::exportAllFlightsToUri,
                onShareCsvBackup = {
                    scope.launch {
                        vm.createCsvBackupShareFile().onSuccess { file ->
                            launchCsvShare(file, "Share SkyPulse CSV Backup")
                        }
                    }
                },
                onOpenImportSync = {
                    showSettingsSheet = false
                    vm.clearParsedTicket()
                    vm.clearKeylessRouteLookup()
                    searchSheetInitialModeName = AddFlightInitialMode.IMPORT_SYNC.name
                    showSearchSheet = true
                },
                onPinNowBar = { flight -> triggerLiveNotification(flight, simulate = false) },
                onSimulateLive = { flight -> triggerLiveNotification(flight, simulate = true) },
                onStopLive = vm::stopLiveNowBar,
                onResetDemo = vm::resetDemoFlights,
                demoFlightCount = flights.count { it.isDemo || it.id.startsWith("demo-") },
                onDeleteDemo = vm::deleteDemoFlights,
                onSaveSecondaryAirLabsKey = vm::saveSecondaryAirLabsKey,
                onClearSecondaryAirLabsKey = vm::clearSecondaryAirLabsKey,
                onClearTelemetryCaches = vm::clearTelemetryCaches,
                onRequestNotificationPermission = {
                    notifPromptTriggeredFromSettings = true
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
                onOpenFaq = { showFaqSheet = true },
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

        // Help & FAQ Sheet (opened from the bottom of Settings -> About)
        FaqSheet(
            visible = showFaqSheet,
            onDismiss = { showFaqSheet = false },
            onOpenFractionChanged = { faqSheetFraction = it }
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

        // Trip Actions Sheet (opened exclusively by long-pressing any flight in Passport)
        PassportTripActionsSheet(
            flight = shareTargetFlight,
            use24HourClock = settings.use24HourClock,
            onSaveEdits = { id, date, dep, arr, term, gate, arrTerm, arrGate, belt, seat, pnr, aircraft ->
                vm.saveEditedFlight(
                    flightId = id,
                    departureDate = date,
                    departureLocal = dep,
                    arrivalLocal = arr,
                    terminal = term,
                    gate = gate,
                    arrivalTerminal = arrTerm,
                    arrivalGate = arrGate,
                    baggageBelt = belt,
                    seat = seat,
                    bookingRef = pnr,
                    aircraftType = aircraft
                )
                shareTargetFlight = null
            },
            onShareLink = { flight, includePrivate ->
                val text = FlightShareCodec.buildShareText(flight, includePrivate = includePrivate)
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                runCatching {
                    context.startActivity(Intent.createChooser(sendIntent, "Share ${flight.flightNumber}"))
                }
                shareTargetFlight = null
            },
            onShareCsv = { flight ->
                scope.launch {
                    vm.createSingleFlightShareCsv(flight).onSuccess { file ->
                        launchCsvShare(file, "Share ${flight.flightNumber} as CSV")
                    }
                    shareTargetFlight = null
                }
            },
            onDeleteFlight = { id ->
                vm.deleteFlight(id)
                shareTargetFlight = null
            },
            onOpenFractionChanged = { shareSheetFraction = it },
            onDismiss = { shareTargetFlight = null }
        )

        // Import Shared Flight Preview Sheet (all 3 zero-server intake paths converge here)
        ImportSharedFlightSheet(
            payload = pendingSharedFlight,
            isDuplicate = pendingSharedFlight?.let { FlightShareCodec.isDuplicate(it, flights) } == true,
            use24HourClock = settings.use24HourClock,
            onConfirmAdd = { payload ->
                vm.confirmImportSharedFlight(payload)
                currentTabName = SkyPulseTab.FLIGHTS.name
            },
            onOpenFractionChanged = { importSheetFraction = it },
            onDismiss = vm::dismissPendingSharedFlight
        )

        // Flagship Sheet 1: Your Plane (Coil 3 ADSBdb photo + offline aircraft specs)
        AppleSheetOverlay(
            visible = yourPlaneTargetFlight != null,
            onDismiss = { yourPlaneTargetFlight = null },
            onOpenFractionChanged = { yourPlaneSheetFraction = it }
        ) { requestClose ->
            yourPlaneTargetFlight?.let { target ->
                YourPlaneSheet(
                    flight = target,
                    useMetricUnits = settings.useMetricUnits,
                    onClose = requestClose
                )
            }
        }

        // Flagship Sheet 2: Gate Mode Barcode Vault (offline ZXing Aztec/QR/PDF417)
        AppleSheetOverlay(
            visible = gatePassTargetFlight != null,
            onDismiss = { gatePassTargetFlight = null },
            onOpenFractionChanged = { gatePassSheetFraction = it }
        ) { requestClose ->
            gatePassTargetFlight?.let { target ->
                GatePassBarcodeSheet(
                    flight = target,
                    use24HourClock = settings.use24HourClock,
                    onClose = requestClose
                )
            }
        }

        // Flagship Sheet 3: Airport Weather Detail (NOAA/FAA AviationWeather.gov METAR)
        AppleSheetOverlay(
            visible = weatherDetailTarget != null,
            onDismiss = { weatherDetailTarget = null },
            onOpenFractionChanged = { weatherDetailSheetFraction = it }
        ) { requestClose ->
            weatherDetailTarget?.let { (airport, weather) ->
                WeatherDetailSheet(
                    airport = airport,
                    weather = weather,
                    useMetricUnits = settings.useMetricUnits,
                    use24HourClock = settings.use24HourClock,
                    nowMs = clockNowMs,
                    onClose = requestClose
                )
            }
        }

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
