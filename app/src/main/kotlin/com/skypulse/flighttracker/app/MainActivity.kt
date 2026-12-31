package com.skypulse.flighttracker.app

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.R
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateController
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateControllerFactory
import com.skypulse.flighttracker.feature.live.scheduler.FlightLiveScheduler
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.state.SkyPulseViewModel
import com.skypulse.flighttracker.ui.design.surface.ProvideDisplayCornerRadii
import com.skypulse.flighttracker.ui.animation.specs.ProvideReducedBlur
import com.skypulse.flighttracker.ui.animation.specs.ProvideBatterySaver
import com.skypulse.flighttracker.ui.animation.specs.ProvideReducedMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.design.theme.applySkyPulseSystemBarAppearance
import com.skypulse.flighttracker.ui.design.theme.enableSkyPulseEdgeToEdge
import java.util.Locale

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

@Immutable
private data class RootChromeSettings(
    val themeMode: com.skypulse.flighttracker.core.model.flight.ThemeMode = com.skypulse.flighttracker.core.model.flight.ThemeMode.SYSTEM,
    val extraContrast: Boolean = false,
    val hapticFeedback: Boolean = true,
    val simplerAnimations: Boolean = false,
    val batterySaver: Boolean = false,
    val reducedBlur: Boolean = false
)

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
        val initialChrome = vm.settings.value.let {
            RootChromeSettings(
                themeMode = it.themeMode,
                extraContrast = it.extraContrast,
                hapticFeedback = it.hapticFeedback,
                simplerAnimations = it.simplerAnimations,
                batterySaver = it.batterySaver,
                reducedBlur = it.reducedBlur
            )
        }
        setContent {
            val chromeFlow = remember(vm) {
                vm.settings.map {
                    RootChromeSettings(
                        themeMode = it.themeMode,
                        extraContrast = it.extraContrast,
                        hapticFeedback = it.hapticFeedback,
                        simplerAnimations = it.simplerAnimations,
                        batterySaver = it.batterySaver,
                        reducedBlur = it.reducedBlur
                    )
                }.distinctUntilChanged()
            }
            val chrome by chromeFlow.collectAsStateWithLifecycle(initialValue = initialChrome)
            SkyPulseTheme(themeMode = chrome.themeMode, extraContrast = chrome.extraContrast) {
                val isDark = SkyPulseTheme.colors.isDark
                SideEffect {
                    applySkyPulseSystemBarAppearance(this@MainActivity, isDark)
                }
                val systemHaptic = LocalHapticFeedback.current
                val effectiveHaptic = remember(chrome.hapticFeedback, systemHaptic) {
                    if (chrome.hapticFeedback) systemHaptic else object : HapticFeedback {
                        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
                    }
                }
                CompositionLocalProvider(LocalHapticFeedback provides effectiveHaptic) {
                ProvideDisplayCornerRadii {
                    ProvideReducedMotion(simplerAnimations = chrome.simplerAnimations) {
                        ProvideBatterySaver(batterySaver = chrome.batterySaver) {
                        ProvideReducedBlur(reducedBlur = chrome.reducedBlur) {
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
