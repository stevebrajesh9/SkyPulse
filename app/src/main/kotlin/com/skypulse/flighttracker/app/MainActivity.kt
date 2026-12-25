package com.skypulse.flighttracker.app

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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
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
import com.skypulse.flighttracker.R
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
import com.skypulse.flighttracker.feature.map.hud.MapScreen
import com.skypulse.flighttracker.feature.passport.screen.PassportScreen
import com.skypulse.flighttracker.feature.settings.screen.SettingsScreen
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.ProvideReducedBlur
import com.skypulse.flighttracker.ui.animation.specs.ProvideBatterySaver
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

/** 3 main tabs in the iOS 26 slide-to-select Liquid Glass pill (Settings opens via top-right Gear). */
enum class SkyPulseTab(val label: String, val icon: ImageVector) {
    FLIGHTS("Flights", Icons.Rounded.Flight),
    MAP("Map", Icons.Rounded.Map),
    PASSPORT("Passport", Icons.Rounded.Public);

    fun labelRes(): Int = when (this) {
        FLIGHTS -> R.string.tab_flights
        MAP -> R.string.tab_map
        PASSPORT -> R.string.tab_passport
    }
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
            val settings by vm.settings.collectAsStateWithLifecycle()
            SkyPulseTheme(themeMode = settings.themeMode, extraContrast = settings.extraContrast) {
                val isDark = SkyPulseTheme.colors.isDark
                SideEffect {
                    applySkyPulseSystemBarAppearance(this@MainActivity, isDark)
                }
                val systemHaptic = LocalHapticFeedback.current
                val effectiveHaptic = remember(settings.hapticFeedback, systemHaptic) {
                    if (settings.hapticFeedback) systemHaptic else object : HapticFeedback {
                        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
                    }
                }
                CompositionLocalProvider(LocalHapticFeedback provides effectiveHaptic) {
                ProvideDisplayCornerRadii {
                    ProvideReducedMotion(simplerAnimations = settings.simplerAnimations) {
                        ProvideBatterySaver(batterySaver = settings.batterySaver) {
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
