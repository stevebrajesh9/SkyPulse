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
import androidx.compose.runtime.collectAsState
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
import com.skypulse.flighttracker.config.AppConfig
import com.skypulse.flighttracker.data.AirLabsOnboardingLogic
import com.skypulse.flighttracker.data.AppUpdateState
import com.skypulse.flighttracker.data.FlightShareCodec
import com.skypulse.flighttracker.data.PlayStoreUpdateController
import com.skypulse.flighttracker.data.PlayStoreUpdateControllerFactory
import com.skypulse.flighttracker.data.PlayStoreUpdateState
import com.skypulse.flighttracker.data.SharedFlightPayload
import com.skypulse.flighttracker.live.FlightLiveScheduler
import com.skypulse.flighttracker.live.LiveFlightNotificationManager
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.ui.ColdStartAnimationGuard
import com.skypulse.flighttracker.ui.ColdStartLaunchOverlay
import com.skypulse.flighttracker.ui.SkyPulseViewModel
import com.skypulse.flighttracker.ui.StatusBanner
import com.skypulse.flighttracker.ui.components.AddFlightBottomSheet
import com.skypulse.flighttracker.shortcuts.LauncherShortcuts
import com.skypulse.flighttracker.shortcuts.ShortcutDestination
import com.skypulse.flighttracker.ui.components.AddFlightInitialMode
import com.skypulse.flighttracker.ui.components.AirLabsOnboardingSheet
import com.skypulse.flighttracker.ui.components.AppleSheetOverlay
import com.skypulse.flighttracker.ui.components.AttributionsSheet
import com.skypulse.flighttracker.ui.components.FlightDateSelector
import com.skypulse.flighttracker.ui.components.LiquidGlassCircleButton
import com.skypulse.flighttracker.ui.components.LiquidGlassSurface
import com.skypulse.flighttracker.ui.components.LocalDisplayCornerRadii
import com.skypulse.flighttracker.ui.components.MapTileSource
import com.skypulse.flighttracker.ui.components.ProvideDisplayCornerRadii
import com.skypulse.flighttracker.ui.components.SheetHeader
import com.skypulse.flighttracker.ui.components.SkyPulseMapView
import com.skypulse.flighttracker.ui.components.skyPulseTextFieldColors
import com.skypulse.flighttracker.ui.screens.FlightsScreen
import com.skypulse.flighttracker.ui.screens.MapScreen
import com.skypulse.flighttracker.ui.screens.PassportScreen
import com.skypulse.flighttracker.ui.screens.SettingsScreen
import com.skypulse.flighttracker.ui.theme.LocalReducedMotion
import com.skypulse.flighttracker.ui.theme.ProvideReducedBlur
import com.skypulse.flighttracker.ui.theme.ProvideReducedMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.theme.applySkyPulseSystemBarAppearance
import com.skypulse.flighttracker.ui.theme.enableSkyPulseEdgeToEdge
import com.skypulse.flighttracker.ui.theme.bouncyPress
import com.skypulse.flighttracker.ui.theme.rememberSkyPulseLayoutMetrics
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

/** 3 main tabs in the iOS 26 slide-to-select Liquid Glass pill (Settings opens via top-right Gear). */
enum class SkyPulseTab(val label: String, val icon: ImageVector) {
    FLIGHTS("Flights", Icons.Rounded.Flight),
    MAP("Map", Icons.Rounded.Map),
    PASSPORT("Passport", Icons.Rounded.Public)
}

class MainActivity : ComponentActivity() {

    private val vm: SkyPulseViewModel by viewModels()
    private lateinit var playUpdateController: PlayStoreUpdateController

    private val pendingSharedSheetOpen = mutableStateOf(false)
    private val pendingOpenMapRequest = mutableStateOf(false)
    private val pendingShortcutDestination = mutableStateOf<ShortcutDestination?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        val app = application as SkyPulseApplication
        playUpdateController = PlayStoreUpdateControllerFactory.create(this)
        if (playUpdateController.isSupported) {
            playUpdateController.checkForUpdate(quiet = true)
        }
        splashScreen.setKeepOnScreenCondition { !app.ready.value }
        enableSkyPulseEdgeToEdge(this)
        handleIncomingIntent(intent)
        setContent {
            val settings by vm.settings.collectAsState()
            SkyPulseTheme(themeMode = settings.themeMode) {
                val isDark = SkyPulseTheme.colors.isDark
                SideEffect {
                    applySkyPulseSystemBarAppearance(this@MainActivity, isDark)
                }
                ProvideDisplayCornerRadii {
                    ProvideReducedMotion {
                        ProvideReducedBlur(reducedBlur = settings.reducedBlur) {
                            SkyPulseApp(
                                vm = vm,
                                playUpdateController = playUpdateController,
                                openSharedSheetRequest = pendingSharedSheetOpen.value,
                                onConsumeSharedSheetRequest = { pendingSharedSheetOpen.value = false },
                                openMapRequest = pendingOpenMapRequest.value,
                                onConsumeOpenMapRequest = { pendingOpenMapRequest.value = false },
                                shortcutDestination = pendingShortcutDestination.value,
                                onConsumeShortcutDestination = { pendingShortcutDestination.value = null }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.setAppInForeground(true)
        // Play-safe catch-up: if the device deferred an inexact alarm inside T-3h, pin immediately on open.
        val app = application as SkyPulseApplication
        if (app.ready.value) {
            val curSettings = app.repository.settings.value
            FlightLiveScheduler.syncSchedule(
                context = this,
                flights = app.repository.flights.value,
                enabled = curSettings.autoSyncLiveNotification,
                leadHours = curSettings.effectiveAutoLiveLeadHours
            )
        }
        if (::playUpdateController.isInitialized && playUpdateController.isSupported) {
            playUpdateController.onResume()
        }
    }

    override fun onStop() {
        vm.setAppInForeground(false)
        super.onStop()
    }

    override fun onDestroy() {
        if (::playUpdateController.isInitialized) {
            playUpdateController.dispose()
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        // Path 0: App icon long-press dynamic shortcuts (Search Flight, Scan Ticket, Live Map)
        val shortcutDest = LauncherShortcuts.resolveDestination(intent)
        if (shortcutDest != null) {
            intent.removeExtra(LauncherShortcuts.EXTRA_SHORTCUT_ID)
            if (intent.action == LauncherShortcuts.ACTION_SHORTCUT) {
                intent.action = Intent.ACTION_MAIN
            }
            pendingShortcutDestination.value = shortcutDest
            return
        }
        // Path 1: ACTION_VIEW deep link (skypulse://import?v=1&d=...)
        if (intent.action == Intent.ACTION_VIEW) {
            val dataUri = intent.data?.toString()
            if (!dataUri.isNullOrBlank() && dataUri.startsWith(AppConfig.DEEP_LINK_PREFIX, ignoreCase = true)) {
                vm.inspectSharedDeepLink(dataUri)
                return
            }
        }
        // Path 2: ACTION_SEND (share link text, CSV file/text, booking email, or boarding pass PDF/image)
        if (intent.action == Intent.ACTION_SEND) {
            val mime = intent.type.orEmpty().lowercase(Locale.ROOT)
            val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            val isCsvMime = mime == "text/csv" || mime == "text/comma-separated-values" || mime == "application/csv"
            val isCsvUri = streamUri?.lastPathSegment?.endsWith(".csv", ignoreCase = true) == true
            when {
                streamUri != null && (isCsvMime || isCsvUri) -> {
                    vm.inspectSharedCsvUri(streamUri)
                }
                streamUri != null -> {
                    vm.scanUploadedTicket(streamUri)
                    pendingSharedSheetOpen.value = true
                }
                !sharedText.isNullOrBlank() -> {
                    when {
                        vm.inspectSharedLinkInText(sharedText) -> Unit
                        sharedText.lineSequence().firstOrNull()?.contains(",") == true &&
                            sharedText.contains("flight", ignoreCase = true) &&
                            vm.handleSharedCsvText(sharedText) -> Unit
                        else -> {
                            vm.parseBookingEmailText(sharedText)
                            pendingSharedSheetOpen.value = true
                        }
                    }
                }
            }
            return
        }
        val flightId = intent.getStringExtra(EXTRA_FLIGHT_ID)
        if (!flightId.isNullOrBlank()) {
            vm.selectFlight(flightId)
        }
        if (intent.getBooleanExtra(LiveFlightNotificationManager.EXTRA_OPEN_MAP, false)) {
            pendingOpenMapRequest.value = true
        }
    }

    companion object {
        const val EXTRA_FLIGHT_ID = "flight_id"
    }
}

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
    val playUpdateState = playUpdateController?.state?.collectAsState()?.value ?: PlayStoreUpdateState.Idle

    val isScanningTicket by vm.isScanningTicket.collectAsState()
    val parsedTicket by vm.parsedTicket.collectAsState()
    val parsedMultiTicket by vm.parsedMultiTicket.collectAsState()
    val pendingSharedFlight by vm.pendingSharedFlight.collectAsState()
    val ticketError by vm.ticketError.collectAsState()
    val scope = rememberCoroutineScope()
    var shareTargetFlight by remember { mutableStateOf<Flight?>(null) }
    val isSearchingFlights by vm.isSearchingFlights.collectAsState()
    val searchResults by vm.searchResults.collectAsState()
    val searchError by vm.searchError.collectAsState()
    val airportWeather by vm.airportWeather.collectAsState()
    val clockNowMs by vm.clockNowMs.collectAsState()
    val isLookingUpRoute by vm.isLookingUpRoute.collectAsState()
    val keylessRouteResult by vm.keylessRouteResult.collectAsState()
    val keylessRouteError by vm.keylessRouteError.collectAsState()

    var currentTabName by rememberSaveable { mutableStateOf(SkyPulseTab.FLIGHTS.name) }
    val currentTab = runCatching { SkyPulseTab.valueOf(currentTabName) }.getOrDefault(SkyPulseTab.FLIGHTS)
    var showSearchSheet by rememberSaveable { mutableStateOf(false) }
    var searchSheetInitialModeName by rememberSaveable { mutableStateOf(AddFlightInitialMode.SEARCH.name) }
    val searchSheetInitialMode = runCatching { AddFlightInitialMode.valueOf(searchSheetInitialModeName) }
        .getOrDefault(AddFlightInitialMode.SEARCH)
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }
    var showOnboardingSheet by rememberSaveable { mutableStateOf(false) }
    var showAttributionsSheet by rememberSaveable { mutableStateOf(false) }
    var reopenSettingsAfterAuth by rememberSaveable { mutableStateOf(false) }
    var onboardingAutoChecked by rememberSaveable { mutableStateOf(false) }
    var mapShowAllRoutes by rememberSaveable { mutableStateOf(true) }
    var activeMapTileSource by remember { mutableStateOf(MapTileSource.CARTO) }
    var mapCameraResetKey by remember { mutableIntStateOf(0) }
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
    var shareSheetFraction by remember { mutableFloatStateOf(0f) }
    var importSheetFraction by remember { mutableFloatStateOf(0f) }
    val activeSheetFraction = maxOf(
        searchSheetFraction,
        settingsSheetFraction,
        onboardingSheetFraction,
        attributionsSheetFraction,
        shareSheetFraction,
        importSheetFraction
    )

    BackHandler(
        enabled = currentTab != SkyPulseTab.FLIGHTS &&
            !showSearchSheet &&
            !showSettingsSheet &&
            !showOnboardingSheet &&
            !showAttributionsSheet &&
            shareTargetFlight == null &&
            pendingSharedFlight == null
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
                isDarkTheme = colors.isDark,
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
                    onBookingRefCopied = vm::notifyBookingRefCopied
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
    modifier: Modifier = Modifier,
    compactRightAligned: Boolean = false
) {
    val colors = SkyPulseTheme.colors
    val tabs = SkyPulseTab.entries
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val compactLabelStyle = remember {
        TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    }
    val pillHeight = if (compactRightAligned) 56.dp else 62.dp
    val searchSize = if (compactRightAligned) 56.dp else 62.dp

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compactRightAligned) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: 3-Tab Slide-to-Select Liquid Glass Pill (real Haze blur, zero shadow artifacts)
        LiquidGlassSurface(
            shape = RoundedCornerShape(50),
            hazeState = hazeState,
            modifier = Modifier
                .then(if (compactRightAligned) Modifier.width(292.dp) else Modifier.weight(1f))
                .height(pillHeight)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 5.dp, vertical = 5.dp)
            ) {
                val slotWidthDp = maxWidth / tabs.size
                val slotWidthPx = with(density) { slotWidthDp.toPx() }
                val maxOffsetPx = (slotWidthPx * (tabs.size - 1)).coerceAtLeast(0f)
                val reducedMotion = LocalReducedMotion.current
                val barScope = rememberCoroutineScope()

                var isDragging by remember { mutableStateOf(false) }
                val lensOffsetPx = remember { Animatable(currentTab.ordinal * slotWidthPx) }
                val latestTab by rememberUpdatedState(currentTab)
                val latestOnSelectTab by rememberUpdatedState(onSelectTab)

                // Re-sync pill position whenever tab changes externally or bar width changes
                LaunchedEffect(currentTab, slotWidthPx, isDragging, reducedMotion) {
                    if (!isDragging) {
                        val targetPx = (currentTab.ordinal * slotWidthPx).coerceIn(0f, maxOffsetPx)
                        if (reducedMotion || slotWidthPx <= 0f) {
                            lensOffsetPx.snapTo(targetPx)
                        } else {
                            lensOffsetPx.animateTo(
                                targetValue = targetPx,
                                animationSpec = SkyPulseMotion.snappySpring()
                            )
                        }
                    }
                }
                val lensScaleX by animateFloatAsState(
                    targetValue = if (isDragging) 1.07f else 1.0f,
                    animationSpec = if (reducedMotion) snap() else SkyPulseMotion.snappySpring(),
                    label = "lens_scale_x"
                )
                val lensScaleY by animateFloatAsState(
                    targetValue = if (isDragging) 1.04f else 1.0f,
                    animationSpec = if (reducedMotion) snap() else SkyPulseMotion.snappySpring(),
                    label = "lens_scale_y"
                )

                val currentOffsetPx = lensOffsetPx.value.coerceIn(0f, maxOffsetPx)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(slotWidthPx, maxOffsetPx, reducedMotion) {
                            val tracker = VelocityTracker()
                            detectHorizontalDragGestures(
                                onDragStart = { startOffset ->
                                    isDragging = true
                                    tracker.resetTracking()
                                    val snappedStart = (startOffset.x - slotWidthPx * 0.5f).coerceIn(0f, maxOffsetPx)
                                    barScope.launch { lensOffsetPx.snapTo(snappedStart) }
                                    val idx = (snappedStart / slotWidthPx.coerceAtLeast(1f)).roundToInt().coerceIn(0, tabs.lastIndex)
                                    if (tabs[idx] != latestTab) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnSelectTab(tabs[idx])
                                    }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    val next = (lensOffsetPx.value + dragAmount).coerceIn(0f, maxOffsetPx)
                                    barScope.launch { lensOffsetPx.snapTo(next) }
                                    val idx = (next / slotWidthPx.coerceAtLeast(1f)).roundToInt().coerceIn(0, tabs.lastIndex)
                                    if (tabs[idx] != latestTab) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnSelectTab(tabs[idx])
                                    }
                                },
                                onDragEnd = {
                                    val velocityX = tracker.calculateVelocity().x
                                    val targetPx = (latestTab.ordinal * slotWidthPx).coerceIn(0f, maxOffsetPx)
                                    isDragging = false
                                    barScope.launch {
                                        if (reducedMotion) {
                                            lensOffsetPx.snapTo(targetPx)
                                        } else {
                                            lensOffsetPx.animateTo(
                                                targetValue = targetPx,
                                                animationSpec = SkyPulseMotion.snappySpring(),
                                                initialVelocity = velocityX.coerceIn(-4500f, 4500f)
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    val targetPx = (latestTab.ordinal * slotWidthPx).coerceIn(0f, maxOffsetPx)
                                    isDragging = false
                                    barScope.launch {
                                        if (reducedMotion) lensOffsetPx.snapTo(targetPx)
                                        else lensOffsetPx.animateTo(targetPx, SkyPulseMotion.snappySpring())
                                    }
                                }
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
            size = searchSize,
            iconSize = if (compactRightAligned) 22.dp else 25.dp,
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
    val reducedMotion = LocalReducedMotion.current
    var lastNonNullBanner by remember { mutableStateOf<StatusBanner?>(null) }
    SideEffect {
        if (statusBanner != null) lastNonNullBanner = statusBanner
    }
    val displayBanner = statusBanner ?: lastNonNullBanner
    val bannerShape = RoundedCornerShape(26.dp)

    AnimatedVisibility(
        visible = statusBanner != null,
        enter = if (reducedMotion) {
            fadeIn(tween(0))
        } else {
            slideInVertically(SkyPulseMotion.bannerEnterSpring()) { -it / 2 } +
                scaleIn(initialScale = 0.94f, animationSpec = SkyPulseMotion.bannerEnterSpring()) +
                fadeIn(SkyPulseMotion.bannerFadeTween())
        },
        exit = if (reducedMotion) {
            fadeOut(tween(0))
        } else {
            slideOutVertically(SkyPulseMotion.bannerExitTween()) { -it / 2 } +
                scaleOut(targetScale = 0.96f, animationSpec = SkyPulseMotion.bannerExitTween()) +
                fadeOut(SkyPulseMotion.bannerFadeTween())
        },
        modifier = modifier
    ) {
        LiquidGlassSurface(
            shape = bannerShape,
            hazeState = hazeState,
            modifier = Modifier
                .animateContentSize(animationSpec = if (reducedMotion) snap() else SkyPulseMotion.utilitySpring())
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

private enum class TripActionSheetMode { MENU, EDIT, SHARE }

private fun parseEditClockTime(input: String): LocalTime? {
    val s = input.trim()
    val m = Regex("^(\\d{1,2}):(\\d{2})$").find(s) ?: return null
    val h = m.groupValues[1].toIntOrNull() ?: return null
    val min = m.groupValues[2].toIntOrNull() ?: return null
    return runCatching { LocalTime.of(h, min) }.getOrNull()
}

@Composable
private fun PassportTripActionsSheet(
    flight: Flight?,
    use24HourClock: Boolean = true,
    onSaveEdits: (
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
    ) -> Unit,
    onShareLink: (Flight, Boolean) -> Unit,
    onShareCsv: (Flight) -> Unit,
    onDeleteFlight: (String) -> Unit,
    onOpenFractionChanged: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    var lastFlight by remember { mutableStateOf<Flight?>(null) }
    SideEffect { if (flight != null) lastFlight = flight }
    val target = flight ?: lastFlight

    var mode by remember(flight?.id) { mutableStateOf(TripActionSheetMode.MENU) }
    var includePrivate by remember(flight?.id) { mutableStateOf(false) }
    var confirmDelete by remember(flight?.id) { mutableStateOf(false) }

    val time24Fmt = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH) }
    val initialDepZdt = remember(target?.id, target?.departureEpochMs) {
        target?.let { Instant.ofEpochMilli(it.departureEpochMs).atZone(it.origin.zone) }
    }
    val initialArrZdt = remember(target?.id, target?.arrivalEpochMs) {
        target?.let { Instant.ofEpochMilli(it.arrivalEpochMs).atZone(it.destination.zone) }
    }

    var editDate by remember(target?.id) { mutableStateOf(initialDepZdt?.toLocalDate() ?: LocalDate.now()) }
    var editDepTime by remember(target?.id) { mutableStateOf(initialDepZdt?.toLocalTime()?.format(time24Fmt) ?: "09:00") }
    var editArrTime by remember(target?.id) { mutableStateOf(initialArrZdt?.toLocalTime()?.format(time24Fmt).orEmpty()) }
    var editTerminal by remember(target?.id) { mutableStateOf(target?.terminal.orEmpty()) }
    var editGate by remember(target?.id) { mutableStateOf(target?.gate.orEmpty()) }
    var editArrTerminal by remember(target?.id) { mutableStateOf(target?.arrivalTerminal.orEmpty()) }
    var editArrGate by remember(target?.id) { mutableStateOf(target?.arrivalGate.orEmpty()) }
    var editBelt by remember(target?.id) { mutableStateOf(target?.baggageBelt.orEmpty()) }
    var editSeat by remember(target?.id) { mutableStateOf(target?.seat.orEmpty()) }
    var editPnr by remember(target?.id) { mutableStateOf(target?.bookingRef.orEmpty()) }
    var editAircraft by remember(target?.id) { mutableStateOf(target?.aircraftType.orEmpty()) }
    var editError by remember(target?.id) { mutableStateOf<String?>(null) }

    AppleSheetOverlay(
        visible = flight != null,
        onDismiss = onDismiss,
        onOpenFractionChanged = onOpenFractionChanged,
        heightFraction = if (mode == TripActionSheetMode.EDIT) 0.88f else 0.54f
    ) { requestClose ->
        BackHandler(enabled = flight != null && mode != TripActionSheetMode.MENU) {
            mode = TripActionSheetMode.MENU
            editError = null
        }

        SheetHeader(
            title = when (mode) {
                TripActionSheetMode.MENU -> "Trip Actions"
                TripActionSheetMode.EDIT -> "Edit Flight"
                TripActionSheetMode.SHARE -> "Share Flight"
            },
            subtitle = target?.let { "${it.flightNumber} • ${it.origin.iata} → ${it.destination.iata}" },
            onBack = if (mode != TripActionSheetMode.MENU) {
                {
                    mode = TripActionSheetMode.MENU
                    editError = null
                }
            } else null,
            onClose = requestClose
        )

        if (target != null) {
            when (mode) {
                TripActionSheetMode.MENU -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = colors.cardSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${target.origin.iata} → ${target.destination.iata}",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "${target.flightNumber} • ${target.airlineName}",
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = "${target.flightDate} • Dep ${target.formatDepartureTime(use24HourClock)} → Arr ${target.formatArrivalTime(use24HourClock)}",
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        Surface(
                            color = colors.cardSurface,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                TripActionRow(
                                    icon = Icons.Rounded.Edit,
                                    title = "Edit Flight",
                                    subtitle = "Update times, terminal, gate, belt, seat, PNR or aircraft",
                                    tint = colors.textPrimary,
                                    onClick = { mode = TripActionSheetMode.EDIT }
                                )
                                androidx.compose.material3.HorizontalDivider(
                                    modifier = Modifier.padding(start = 52.dp),
                                    color = colors.cardBorder.copy(alpha = 0.65f)
                                )
                                TripActionRow(
                                    icon = Icons.Rounded.Share,
                                    title = "Share Flight",
                                    subtitle = "Offline skypulse://import link or single-flight .CSV",
                                    tint = colors.textPrimary,
                                    onClick = { mode = TripActionSheetMode.SHARE }
                                )
                                androidx.compose.material3.HorizontalDivider(
                                    modifier = Modifier.padding(start = 52.dp),
                                    color = colors.cardBorder.copy(alpha = 0.65f)
                                )
                                TripActionRow(
                                    icon = Icons.Rounded.DeleteOutline,
                                    title = "Delete Flight",
                                    subtitle = "Remove from logbook (with Undo)",
                                    tint = colors.rose,
                                    onClick = { confirmDelete = true }
                                )
                            }
                        }
                    }
                }

                TripActionSheetMode.EDIT -> {
                    val fieldColors = skyPulseTextFieldColors(focusedAccent = colors.textPrimary)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        FlightDateSelector(
                            selectedDate = editDate,
                            onDateSelected = {
                                editDate = it
                                editError = null
                            },
                            label = "DEPARTURE DATE"
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editDepTime,
                                onValueChange = { editDepTime = it; editError = null },
                                label = { Text("Dep (HH:mm)") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editArrTime,
                                onValueChange = { editArrTime = it; editError = null },
                                label = { Text("Arr (HH:mm)") },
                                placeholder = { Text("Auto") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editTerminal,
                                onValueChange = { editTerminal = it },
                                label = { Text("Terminal") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editGate,
                                onValueChange = { editGate = it.uppercase() },
                                label = { Text("Gate") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editArrTerminal,
                                onValueChange = { editArrTerminal = it },
                                label = { Text("Arr Terminal") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editArrGate,
                                onValueChange = { editArrGate = it.uppercase() },
                                label = { Text("Arr Gate") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editBelt,
                                onValueChange = { editBelt = it.uppercase() },
                                label = { Text("Baggage Belt") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editSeat,
                                onValueChange = { editSeat = it.uppercase() },
                                label = { Text("Seat") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = editPnr,
                                onValueChange = { editPnr = it.uppercase() },
                                label = { Text("Booking Ref (PNR)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = editAircraft,
                                onValueChange = { editAircraft = it },
                                label = { Text("Aircraft") },
                                singleLine = true,
                                colors = fieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (editError != null) {
                            Text(editError.orEmpty(), fontSize = 12.sp, color = colors.rose, fontWeight = FontWeight.Medium)
                        }

                        Button(
                            onClick = {
                                val parsedDep = parseEditClockTime(editDepTime)
                                val parsedArr = if (editArrTime.isBlank()) null else parseEditClockTime(editArrTime)
                                when {
                                    parsedDep == null -> editError = "Enter departure time in 24h HH:mm format."
                                    editArrTime.isNotBlank() && parsedArr == null -> editError = "Enter arrival time as HH:mm or leave blank."
                                    else -> {
                                        onSaveEdits(
                                            target.id,
                                            editDate,
                                            parsedDep,
                                            parsedArr,
                                            editTerminal,
                                            editGate,
                                            editArrTerminal,
                                            editArrGate,
                                            editBelt,
                                            editSeat,
                                            editPnr,
                                            editAircraft
                                        )
                                    }
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.inverseSurface,
                                contentColor = colors.inverseOnSurface
                            ),
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Text("Save Changes", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                TripActionSheetMode.SHARE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.cardElevated, RoundedCornerShape(14.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Include seat & booking ref",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Off by default to keep private booking details hidden",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary
                                )
                            }
                            Switch(
                                checked = includePrivate,
                                onCheckedChange = { includePrivate = it },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.emerald)
                            )
                        }

                        Button(
                            onClick = { onShareLink(target, includePrivate) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.inverseSurface,
                                contentColor = colors.inverseOnSurface
                            ),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Share Flight (Link + Summary)", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { onShareCsv(target) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Icon(Icons.Rounded.TableChart, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Share as .CSV", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete && target != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.sheetBackground,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("Remove ${target.flightNumber}?") },
            text = {
                Text("Remove ${target.origin.iata} → ${target.destination.iata} (${target.flightDate}) from your logbook? You can undo right after.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDeleteFlight(target.id)
                    }
                ) {
                    Text("Remove", color = colors.rose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun TripActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.cardElevated)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = tint)
            Text(subtitle, fontSize = 11.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ImportSharedFlightSheet(
    payload: SharedFlightPayload?,
    isDuplicate: Boolean,
    use24HourClock: Boolean = true,
    onConfirmAdd: (SharedFlightPayload) -> Unit,
    onOpenFractionChanged: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    var lastPayload by remember { mutableStateOf<SharedFlightPayload?>(null) }
    SideEffect { if (payload != null) lastPayload = payload }
    val target = payload ?: lastPayload
    val dateFmt = remember { DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH) }
    val timeFmt = remember(use24HourClock) {
        DateTimeFormatter.ofPattern(if (use24HourClock) "HH:mm" else "h:mm a", Locale.ENGLISH)
    }

    AppleSheetOverlay(
        visible = payload != null,
        onDismiss = onDismiss,
        onOpenFractionChanged = onOpenFractionChanged,
        heightFraction = 0.56f
    ) { requestClose ->
        SheetHeader(
            title = "Import Shared Flight",
            subtitle = "Zero-server offline link preview",
            onClose = requestClose
        )
        if (target != null) {
            val depZone = remember(target.orgTz) {
                runCatching { ZoneId.of(target.orgTz) }.getOrDefault(ZoneId.systemDefault())
            }
            val arrZone = remember(target.dstTz) {
                runCatching { ZoneId.of(target.dstTz) }.getOrDefault(depZone)
            }
            val depZdt = remember(target.departureEpochMs, depZone) {
                Instant.ofEpochMilli(target.departureEpochMs).atZone(depZone)
            }
            val arrZdt = remember(target.arrivalEpochMs, arrZone) {
                Instant.ofEpochMilli(target.arrivalEpochMs).atZone(arrZone)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isDuplicate) {
                    Surface(
                        color = colors.cyanDim,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Matches saved flight · Will update",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.cyan
                            )
                        }
                    }
                }

                Surface(
                    color = colors.cardSurface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = target.flightNumber,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = target.airlineName,
                                fontSize = 12.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${target.originIata} → ${target.destinationIata}",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary
                        )
                        if (target.orgCity.isNotBlank() || target.dstCity.isNotBlank()) {
                            Text(
                                text = "${target.orgCity.ifBlank { target.originIata }} to ${target.dstCity.ifBlank { target.destinationIata }}",
                                fontSize = 12.sp,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = "${depZdt.format(dateFmt)} • ${depZdt.format(timeFmt)} → ${arrZdt.format(timeFmt)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary
                        )
                        val extras = buildList {
                            if (target.terminal.isNotBlank()) add("Term ${target.terminal}")
                            if (target.gate.isNotBlank()) add("Gate ${target.gate}")
                            if (target.aircraftType.isNotBlank()) add(target.aircraftType)
                            if (target.seat.isNotBlank()) add("Seat ${target.seat}")
                            if (target.bookingRef.isNotBlank()) add("PNR ${target.bookingRef}")
                        }.joinToString(" • ")
                        if (extras.isNotBlank()) {
                            Text(extras, fontSize = 11.sp, color = colors.textMuted)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = requestClose,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.weight(0.9f).height(48.dp)
                    ) {
                        Text("Cancel", fontSize = 14.sp, color = colors.textSecondary)
                    }
                    Button(
                        onClick = { onConfirmAdd(target) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.inverseSurface,
                            contentColor = colors.inverseOnSurface
                        ),
                        modifier = Modifier.weight(1.3f).height(48.dp)
                    ) {
                        Text(
                            text = if (isDuplicate) "Update Existing" else "Add to My Flights",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
