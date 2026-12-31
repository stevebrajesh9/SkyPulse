package com.skypulse.flighttracker.feature.settings.screen

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.skypulse.flighttracker.BuildConfig
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.AppLanguageManager
import com.skypulse.flighttracker.core.config.OemLiveSurfacePolicy
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.updater.AppUpdateState
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateState
import com.skypulse.flighttracker.core.updater.UpdateManifest
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.feature.settings.sections.AboutSettingsSection
import com.skypulse.flighttracker.feature.settings.sections.AirLabsSettingsSection
import com.skypulse.flighttracker.feature.settings.sections.AppearanceSettingsSection
import com.skypulse.flighttracker.feature.settings.sections.DataBackupSettingsSection
import com.skypulse.flighttracker.feature.settings.sections.LanguagePickerSheet
import com.skypulse.flighttracker.feature.settings.sections.LiveTrackingSettingsSection
import com.skypulse.flighttracker.feature.settings.sections.PowerUserSettingsSection
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import java.io.File
import java.time.LocalDate

/**
 * Orchestrates the modular Settings sheet sections under `feature/settings/sections/`:
 * Appearance & Performance, Live Tracking & Permissions, AirLabs Live Feed,
 * Data/Backup/Sync, Power-User Tools (5x Version tap), and About/Updates/FAQ.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    flightCount: Int = 0,
    selectedFlight: Flight? = null,
    activeLiveFlight: Flight? = null,
    isSimulating: Boolean = false,
    updateState: AppUpdateState = AppUpdateState.Idle,
    playUpdateState: PlayStoreUpdateState = PlayStoreUpdateState.Idle,
    updaterEnabled: Boolean = BuildConfig.ENABLE_IN_APP_UPDATER,
    onCheckForUpdates: () -> Unit = {},
    onDownloadUpdate: (UpdateManifest) -> Unit = {},
    onInstallApk: (File) -> Unit = {},
    onCheckPlayUpdates: () -> Unit = {},
    onStartPlayUpdate: () -> Unit = {},
    onCompletePlayUpdate: () -> Unit = {},
    onUpdateSettings: (AppSettings) -> Unit,
    onSetReducedBlur: (Boolean) -> Unit = { enabled -> onUpdateSettings(settings.copy(reducedBlur = enabled)) },
    onSetSimplerAnimations: (Boolean) -> Unit = { enabled -> onUpdateSettings(settings.copy(simplerAnimations = enabled)) },
    onSetBatterySaver: (Boolean) -> Unit = { enabled -> onUpdateSettings(settings.copy(batterySaver = enabled)) },
    onExportCsvToUri: (Uri) -> Unit = {},
    onShareCsvBackup: () -> Unit = {},
    onOpenImportSync: () -> Unit = {},
    onPinNowBar: (Flight) -> Unit = {},
    onSimulateLive: (Flight) -> Unit = {},
    onStopLive: () -> Unit = {},
    onResetDemo: () -> Unit,
    demoFlightCount: Int = 0,
    onDeleteDemo: () -> Unit = {},
    onSaveSecondaryAirLabsKey: (String) -> Unit = {},
    onClearSecondaryAirLabsKey: () -> Unit = {},
    onClearTelemetryCaches: () -> Unit = {},
    onRequestNotificationPermission: () -> Unit,
    onOpenAirLabsAuth: () -> Unit = {},
    onOpenAttributions: () -> Unit = {},
    onOpenFaq: () -> Unit = {},
    isRefreshingQuota: Boolean = false,
    onRefreshQuota: () -> Unit = {},
    onClose: (() -> Unit)? = null
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scrollState = rememberScrollState()
    val isSamsung = remember { LiveFlightNotificationManager.isSamsungDevice() }
    val isDynamicPillOem = remember { OemLiveSurfacePolicy.isKnownDynamicPillOem(Build.MANUFACTURER) }
    val supportsPromoted = remember { LiveFlightNotificationManager.supportsPromotedLiveUpdates() }

    var notificationsAllowed by remember { mutableStateOf(LiveFlightNotificationManager.areNotificationsEnabled(context)) }
    var promotedAllowed by remember { mutableStateOf(LiveFlightNotificationManager.canPostPromoted(context)) }
    val exactAlarmDeclared = remember { LiveFlightNotificationManager.hasExactAlarmPermissionDeclared(context) }
    var exactAlarmAllowed by remember { mutableStateOf(LiveFlightNotificationManager.canScheduleExactAlarms(context)) }
    var oneUiAllAppsEnabled by remember { mutableStateOf(LiveFlightNotificationManager.isOneUiThirdPartyNowBarEnabled(context)) }
    var batteryUnrestricted by remember { mutableStateOf(LiveFlightNotificationManager.isIgnoringBatteryOptimizations(context)) }

    var permissionsExpanded by remember { mutableStateOf(false) }
    var airLabsExpanded by remember { mutableStateOf(false) }
    var powerUserExpanded by remember { mutableStateOf(false) }
    var exportExpanded by remember { mutableStateOf(false) }
    var closedTestingExpanded by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var selectedLanguageTag by remember { mutableStateOf(AppLanguageManager.getSelectedLanguageTag(context)) }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsvToUri(uri)
    }

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsAllowed = LiveFlightNotificationManager.areNotificationsEnabled(context)
                promotedAllowed = LiveFlightNotificationManager.canPostPromoted(context)
                exactAlarmAllowed = LiveFlightNotificationManager.canScheduleExactAlarms(context)
                oneUiAllAppsEnabled = LiveFlightNotificationManager.isOneUiThirdPartyNowBarEnabled(context)
                batteryUnrestricted = LiveFlightNotificationManager.isIgnoringBatteryOptimizations(context)
                selectedLanguageTag = AppLanguageManager.getSelectedLanguageTag(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val deviceModel = Build.MODEL.ifBlank { stringResource(R.string.settings_device_fallback) }
    val oneUiNowBarOk = !isSamsung || !supportsPromoted || (oneUiAllAppsEnabled ?: promotedAllowed)
    val expandEnter = remember(reducedMotion) { SkyPulseMotion.menuEnterTransition(reducedMotion) }
    val expandExit = remember(reducedMotion) { SkyPulseMotion.menuExitTransition(reducedMotion) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.sheetBackground)
                .imePadding()
                .navigationBarsPadding()
        ) {
            SheetHeader(
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.settings_device_subtitle, deviceModel, Build.VERSION.RELEASE, Build.VERSION.SDK_INT),
                onClose = onClose
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .widthIn(max = 580.dp)
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .padding(bottom = 44.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AppearanceSettingsSection(
                        settings = settings,
                        selectedLanguageTag = selectedLanguageTag,
                        onOpenLanguagePicker = { showLanguagePicker = true },
                        onUpdateSettings = onUpdateSettings,
                        onSetReducedBlur = onSetReducedBlur,
                        onSetSimplerAnimations = onSetSimplerAnimations,
                        onSetBatterySaver = onSetBatterySaver
                    )

                    LiveTrackingSettingsSection(
                        settings = settings,
                        isSamsung = isSamsung,
                        isDynamicPillOem = isDynamicPillOem,
                        supportsPromoted = supportsPromoted,
                        notificationsAllowed = notificationsAllowed,
                        promotedAllowed = promotedAllowed,
                        exactAlarmDeclared = exactAlarmDeclared,
                        exactAlarmAllowed = exactAlarmAllowed,
                        oneUiNowBarOk = oneUiNowBarOk,
                        batteryUnrestricted = batteryUnrestricted,
                        permissionsExpanded = permissionsExpanded,
                        expandEnter = expandEnter,
                        expandExit = expandExit,
                        onTogglePermissionsExpanded = { permissionsExpanded = !permissionsExpanded },
                        onUpdateSettings = onUpdateSettings,
                        onRequestNotificationPermission = onRequestNotificationPermission
                    )

                    AirLabsSettingsSection(
                        settings = settings,
                        airLabsExpanded = airLabsExpanded,
                        isRefreshingQuota = isRefreshingQuota,
                        expandEnter = expandEnter,
                        expandExit = expandExit,
                        onToggleExpanded = { airLabsExpanded = !airLabsExpanded },
                        onUpdateSettings = onUpdateSettings,
                        onOpenAirLabsAuth = onOpenAirLabsAuth,
                        onRefreshQuota = onRefreshQuota,
                        onOpenExternalUrl = ::openExternalUrl
                    )

                    DataBackupSettingsSection(
                        flightCount = flightCount,
                        exportExpanded = exportExpanded,
                        expandEnter = expandEnter,
                        expandExit = expandExit,
                        onToggleExportExpanded = { exportExpanded = !exportExpanded },
                        onLaunchSaveCsv = { exportCsvLauncher.launch("skypulse-flights-${LocalDate.now()}.csv") },
                        onShareCsvBackup = onShareCsvBackup,
                        onOpenImportSync = onOpenImportSync
                    )

                    if (settings.powerUserMode) {
                        PowerUserSettingsSection(
                            settings = settings,
                            selectedFlight = selectedFlight,
                            activeLiveFlight = activeLiveFlight,
                            isSimulating = isSimulating,
                            isSamsung = isSamsung,
                            supportsPromoted = supportsPromoted,
                            demoFlightCount = demoFlightCount,
                            powerUserExpanded = powerUserExpanded,
                            expandEnter = expandEnter,
                            expandExit = expandExit,
                            onToggleExpanded = { powerUserExpanded = !powerUserExpanded },
                            onUpdateSettings = onUpdateSettings,
                            onSaveSecondaryAirLabsKey = onSaveSecondaryAirLabsKey,
                            onClearSecondaryAirLabsKey = onClearSecondaryAirLabsKey,
                            onPinNowBar = onPinNowBar,
                            onSimulateLive = onSimulateLive,
                            onStopLive = onStopLive,
                            onResetDemo = onResetDemo,
                            onDeleteDemo = onDeleteDemo,
                            onClearTelemetryCaches = onClearTelemetryCaches,
                            onOpenExternalUrl = ::openExternalUrl
                        )
                    }

                    AboutSettingsSection(
                        settings = settings,
                        updateState = updateState,
                        playUpdateState = playUpdateState,
                        updaterEnabled = updaterEnabled,
                        closedTestingExpanded = closedTestingExpanded,
                        expandEnter = expandEnter,
                        expandExit = expandExit,
                        onToggleClosedTesting = { closedTestingExpanded = !closedTestingExpanded },
                        onUpdateSettings = onUpdateSettings,
                        onCheckForUpdates = onCheckForUpdates,
                        onDownloadUpdate = onDownloadUpdate,
                        onInstallApk = onInstallApk,
                        onCheckPlayUpdates = onCheckPlayUpdates,
                        onStartPlayUpdate = onStartPlayUpdate,
                        onCompletePlayUpdate = onCompletePlayUpdate,
                        onOpenAttributions = onOpenAttributions,
                        onOpenFaq = onOpenFaq,
                        onOpenExternalUrl = ::openExternalUrl
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(colors.sheetBackground.copy(alpha = 0.85f), Color.Transparent)))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, colors.sheetBackground.copy(alpha = 0.85f), colors.sheetBackground)))
                )
            }
        }

        LanguagePickerSheet(
            visible = showLanguagePicker,
            selectedTag = selectedLanguageTag,
            onDismiss = { showLanguagePicker = false },
            onSelectLanguage = { tag ->
                selectedLanguageTag = tag
                AppLanguageManager.setAppLanguage(context, tag)
            }
        )
    }
}
