package com.skypulse.flighttracker.feature.settings.screen

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.skypulse.flighttracker.BuildConfig
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.core.config.AppLanguageManager
import com.skypulse.flighttracker.core.updater.AppUpdateState
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateState
import com.skypulse.flighttracker.core.updater.UpdateManifest
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.DataProviderMode
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.ThemeMode
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii
import com.skypulse.flighttracker.ui.design.controls.SegmentedPillSelector
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.controls.skyPulseTextFieldColors
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.animation.specs.rememberShouldUseReducedBlur
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import com.skypulse.flighttracker.feature.settings.sections.AppearanceSettingsSection
import com.skypulse.flighttracker.feature.settings.sections.CompactSettingsPillButton
import com.skypulse.flighttracker.feature.settings.sections.DiagnosticLine
import com.skypulse.flighttracker.feature.settings.sections.ExternalLinkPill
import com.skypulse.flighttracker.feature.settings.sections.LanguagePickerSheet
import com.skypulse.flighttracker.feature.settings.sections.RoadmapRow
import com.skypulse.flighttracker.feature.settings.sections.SettingsCard
import com.skypulse.flighttracker.feature.settings.sections.SettingsDisclosureRow
import com.skypulse.flighttracker.feature.settings.sections.SettingsRowDivider
import com.skypulse.flighttracker.feature.settings.sections.SettingsSectionBlock
import com.skypulse.flighttracker.feature.settings.sections.SettingsToggleRow

/**
 * Calm, unified Settings sheet organized around a single Toggle + Disclosure row grammar:
 * 1. Appearance & Performance (Theme, Metric Units, 24-Hour Clock, Reduce Glass Blur, Simpler Animations, Battery Saver)
 * 2. Live Tracking & Notifications (Auto Live Updates, missing actionable permission toggles or collapsed Ready diagnostics)
 * 3. AirLabs Live Feed (Compact connected disclosure row with 1-tap quota refresh, or Connect CTA)
 * 4. Data, Backup & Sync (Export .CSV — exclusive to Settings, Import & Sync, local data summary)
 * 5. Preview & Demo Tools (Collapsed disclosure row for Now Bar, Sim Live, Samples)
 * 6. About, License & Future Projects (App Updates + Closed Testing + Version/License/Links/Attributions/Roadmap)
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
    val supportsPromoted = remember { LiveFlightNotificationManager.supportsPromotedLiveUpdates() }

    var notificationsAllowed by remember {
        mutableStateOf(LiveFlightNotificationManager.areNotificationsEnabled(context))
    }
    var promotedAllowed by remember {
        mutableStateOf(LiveFlightNotificationManager.canPostPromoted(context))
    }
    val exactAlarmDeclared = remember {
        LiveFlightNotificationManager.hasExactAlarmPermissionDeclared(context)
    }
    var exactAlarmAllowed by remember {
        mutableStateOf(LiveFlightNotificationManager.canScheduleExactAlarms(context))
    }
    var oneUiAllAppsEnabled by remember {
        mutableStateOf(LiveFlightNotificationManager.isOneUiThirdPartyNowBarEnabled(context))
    }
    var batteryUnrestricted by remember {
        mutableStateOf(LiveFlightNotificationManager.isIgnoringBatteryOptimizations(context))
    }

    var permissionsExpanded by remember { mutableStateOf(false) }
    var airLabsExpanded by remember { mutableStateOf(false) }
    var previewToolsExpanded by remember { mutableStateOf(false) }
    var powerUserExpanded by remember { mutableStateOf(false) }
    var exportExpanded by remember { mutableStateOf(false) }
    var closedTestingExpanded by remember { mutableStateOf(false) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    var selectedLanguageTag by remember {
        mutableStateOf(AppLanguageManager.getSelectedLanguageTag(context))
    }

    var apiKeyDraft by remember(settings.apiKey) { mutableStateOf(settings.apiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var secondaryAirLabsKeyDraft by remember(settings.secondaryAirLabsApiKey) { mutableStateOf(settings.secondaryAirLabsApiKey) }
    var showSecondaryAirLabsKey by remember { mutableStateOf(false) }
    var oagKeyDraft by remember(settings.oagApiKey) { mutableStateOf(settings.oagApiKey) }
    var showOagKey by remember { mutableStateOf(false) }
    var versionTapCount by remember { mutableStateOf(0) }
    var versionFirstTapMs by remember { mutableStateOf(0L) }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsvToUri(uri)
    }

    fun openExternalUrl(url: String) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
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
    val missingNotifications = !notificationsAllowed
    val missingPromoted = supportsPromoted && !promotedAllowed
    val missingExactAlarm = exactAlarmDeclared && !exactAlarmAllowed
    val missingOneUi = isSamsung && supportsPromoted && !oneUiNowBarOk && !missingPromoted
    val missingBattery = !batteryUnrestricted
    // Hands-free background start works with EITHER Exact Alarms OR Battery Unrestricted.
    val backgroundStartReady = (exactAlarmDeclared && exactAlarmAllowed) || batteryUnrestricted
    val allPermissionsReady = !missingNotifications && !missingPromoted && !missingOneUi && backgroundStartReady

    val expandEnter = remember(reducedMotion) {
        if (reducedMotion) fadeIn() else expandVertically(SkyPulseMotion.utilitySpring()) + fadeIn(SkyPulseMotion.utilityFadeTween())
    }
    val expandExit = remember(reducedMotion) {
        if (reducedMotion) fadeOut() else shrinkVertically(SkyPulseMotion.utilitySpring()) + fadeOut(SkyPulseMotion.tabExitTween())
    }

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

                // ── 2. LIVE TRACKING & NOTIFICATIONS ─────────────────────────────
                SettingsSectionBlock(stringResource(R.string.settings_section_live)) {
                    val leadHours = settings.effectiveAutoLiveLeadHours
                    SettingsCard {
                        SettingsToggleRow(
                            title = stringResource(R.string.settings_auto_live_title, leadHours),
                            subtitle = stringResource(R.string.settings_auto_live_subtitle),
                            checked = settings.autoSyncLiveNotification,
                            onCheckedChange = { onUpdateSettings(settings.copy(autoSyncLiveNotification = it)) }
                        )

                        AnimatedVisibility(
                            visible = settings.autoSyncLiveNotification,
                            enter = expandEnter,
                            exit = expandExit
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SegmentedPillSelector(
                                    items = AppSettings.AUTO_LIVE_LEAD_HOUR_OPTIONS,
                                    selected = leadHours,
                                    labelFor = { "${it}h" },
                                    onSelect = { hours ->
                                        if (hours != leadHours) {
                                            onUpdateSettings(settings.copy(autoLiveLeadHours = hours))
                                        }
                                    },
                                    height = 32.dp
                                )
                                Text(
                                    text = if (leadHours > 3) {
                                        stringResource(R.string.settings_auto_live_hint_long)
                                    } else {
                                        stringResource(R.string.settings_auto_live_hint_short)
                                    },
                                    fontSize = 11.sp,
                                    color = colors.textMuted,
                                    lineHeight = 14.sp
                                )
                            }
                        }

                        SettingsRowDivider()

                        if (allPermissionsReady) {
                            SettingsDisclosureRow(
                                title = stringResource(R.string.settings_perm_setup_title),
                                subtitle = stringResource(R.string.settings_perm_ready_subtitle),
                                trailingText = stringResource(R.string.status_ready),
                                trailingColor = colors.emerald,
                                statusDotColor = colors.emerald,
                                expanded = permissionsExpanded,
                                onClick = { permissionsExpanded = !permissionsExpanded }
                            )
                        } else {
                            // Show ONLY missing actionable permissions directly as unified Toggle Rows
                            var firstMissing = true
                            if (missingNotifications) {
                                if (!firstMissing) SettingsRowDivider()
                                firstMissing = false
                                SettingsToggleRow(
                                    title = stringResource(R.string.perm_notif_title),
                                    subtitle = stringResource(R.string.perm_notif_sub),
                                    checked = false,
                                    onCheckedChange = { onRequestNotificationPermission() }
                                )
                            }
                            if (missingPromoted) {
                                if (!firstMissing) SettingsRowDivider()
                                firstMissing = false
                                SettingsToggleRow(
                                    title = stringResource(R.string.perm_promoted_title),
                                    subtitle = stringResource(R.string.perm_promoted_sub),
                                    checked = false,
                                    onCheckedChange = { LiveFlightNotificationManager.openLiveNotificationSettings(context) }
                                )
                            }
                            if (missingExactAlarm && !backgroundStartReady) {
                                if (!firstMissing) SettingsRowDivider()
                                firstMissing = false
                                SettingsToggleRow(
                                    title = stringResource(R.string.perm_exact_title),
                                    subtitle = stringResource(R.string.perm_exact_sub),
                                    checked = false,
                                    onCheckedChange = { LiveFlightNotificationManager.openExactAlarmSettings(context) }
                                )
                            }
                            if (missingOneUi) {
                                if (!firstMissing) SettingsRowDivider()
                                firstMissing = false
                                SettingsToggleRow(
                                    title = stringResource(R.string.perm_oneui_title),
                                    subtitle = stringResource(R.string.perm_oneui_sub),
                                    checked = false,
                                    onCheckedChange = { LiveFlightNotificationManager.openLiveNotificationSettings(context) }
                                )
                            }
                            if (missingBattery && !backgroundStartReady) {
                                if (!firstMissing) SettingsRowDivider()
                                firstMissing = false
                                SettingsToggleRow(
                                    title = stringResource(R.string.perm_battery_title),
                                    subtitle = stringResource(R.string.perm_battery_sub),
                                    checked = false,
                                    onCheckedChange = { LiveFlightNotificationManager.openBatterySettings(context) }
                                )
                            }
                            if (!backgroundStartReady) {
                                Text(
                                    text = stringResource(R.string.perm_fallback_hint),
                                    fontSize = 11.sp,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                                )
                            }

                            SettingsRowDivider()

                            SettingsDisclosureRow(
                                title = stringResource(R.string.settings_perm_diag_title),
                                trailingText = stringResource(R.string.action_details),
                                expanded = permissionsExpanded,
                                onClick = { permissionsExpanded = !permissionsExpanded }
                            )
                        }

                        AnimatedVisibility(
                            visible = permissionsExpanded,
                            enter = expandEnter,
                            exit = expandExit
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.cardElevated.copy(alpha = 0.55f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DiagnosticLine(
                                    label = stringResource(R.string.perm_notif_title),
                                    subtitle = stringResource(R.string.perm_notif_sub),
                                    ok = notificationsAllowed
                                ) {
                                    if (!notificationsAllowed) onRequestNotificationPermission()
                                    else LiveFlightNotificationManager.openAppNotificationSettings(context)
                                }
                                if (supportsPromoted) {
                                    DiagnosticLine(
                                        label = stringResource(R.string.perm_promoted_title),
                                        subtitle = stringResource(R.string.perm_promoted_sub),
                                        ok = promotedAllowed
                                    ) {
                                        LiveFlightNotificationManager.openLiveNotificationSettings(context)
                                    }
                                }
                                DiagnosticLine(
                                    label = stringResource(R.string.perm_exact_title),
                                    subtitle = stringResource(R.string.perm_exact_sub),
                                    ok = exactAlarmAllowed
                                ) {
                                    LiveFlightNotificationManager.openExactAlarmSettings(context)
                                }
                                DiagnosticLine(
                                    label = stringResource(R.string.perm_battery_title),
                                    subtitle = stringResource(R.string.perm_battery_sub),
                                    ok = batteryUnrestricted
                                ) {
                                    LiveFlightNotificationManager.openBatterySettings(context)
                                }
                                if (isSamsung) {
                                    DiagnosticLine(
                                        label = stringResource(R.string.perm_oneui_title),
                                        subtitle = stringResource(R.string.perm_oneui_sub),
                                        ok = if (supportsPromoted) oneUiNowBarOk else notificationsAllowed
                                    ) {
                                        LiveFlightNotificationManager.openLiveNotificationSettings(context)
                                    }
                                    Text(
                                        text = stringResource(R.string.perm_oneui_tip),
                                        fontSize = 11.sp,
                                        color = colors.textMuted,
                                        lineHeight = 15.sp
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CompactSettingsPillButton(
                                            label = stringResource(R.string.perm_oneui_settings_btn),
                                            onClick = { LiveFlightNotificationManager.openLiveNotificationSettings(context) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (supportsPromoted) {
                                            CompactSettingsPillButton(
                                                label = stringResource(R.string.perm_dev_options_btn),
                                                onClick = { LiveFlightNotificationManager.openDeveloperOptions(context) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 3. AIRLABS LIVE FEED ─────────────────────────────────────────
                SettingsSectionBlock(stringResource(R.string.settings_section_airlabs)) {
                    val hasKey = settings.apiKey.isNotBlank()
                    val currentMonth = remember {
                        YearMonth.from(Instant.now().atZone(ZoneOffset.UTC)).toString()
                    }
                    val usedThisMonth = if (settings.airLabsQuotaMonth == currentMonth) settings.airLabsRequestsUsed else 0
                    val limit = settings.airLabsMonthlyLimit.coerceAtLeast(1)
                    val remaining = settings.airLabsRemainingFromApi?.takeIf { settings.airLabsQuotaMonth == currentMonth }
                        ?: (limit - usedThisMonth).coerceAtLeast(0)
                    val usageFraction = (usedThisMonth.toFloat() / limit.toFloat()).coerceIn(0f, 1f)

                    SettingsCard {
                        if (hasKey) {
                            SettingsDisclosureRow(
                                title = stringResource(R.string.airlabs_title),
                                subtitle = stringResource(R.string.airlabs_connected_sub),
                                trailingText = stringResource(R.string.airlabs_connected_trailing, remaining),
                                trailingColor = if (usageFraction > 0.85f) colors.amber else colors.emerald,
                                statusDotColor = if (usageFraction > 0.85f) colors.amber else colors.emerald,
                                expanded = airLabsExpanded,
                                trailingAction = {
                                    IconButton(
                                        onClick = onRefreshQuota,
                                        enabled = !isRefreshingQuota,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        if (isRefreshingQuota) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 1.8.dp,
                                                color = colors.textPrimary
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = stringResource(R.string.cd_refresh_quota),
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                },
                                onClick = { airLabsExpanded = !airLabsExpanded }
                            )
                        } else {
                            SettingsDisclosureRow(
                                title = stringResource(R.string.airlabs_connect_title),
                                subtitle = stringResource(R.string.airlabs_connect_sub),
                                trailingText = stringResource(R.string.status_setup_short),
                                trailingColor = colors.cyan,
                                onClick = onOpenAirLabsAuth
                            )

                            SettingsRowDivider()

                            SettingsDisclosureRow(
                                title = stringResource(R.string.airlabs_manual_title),
                                subtitle = stringResource(R.string.airlabs_manual_sub),
                                expanded = airLabsExpanded,
                                onClick = { airLabsExpanded = !airLabsExpanded }
                            )
                        }

                        AnimatedVisibility(
                            visible = airLabsExpanded,
                            enter = expandEnter,
                            exit = expandExit
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.cardElevated.copy(alpha = 0.45f))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onOpenAirLabsAuth,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.inverseSurface,
                                        contentColor = colors.inverseOnSurface
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (hasKey) stringResource(R.string.airlabs_login_switch) else stringResource(R.string.airlabs_login),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                OutlinedTextField(
                                    value = apiKeyDraft,
                                    onValueChange = { apiKeyDraft = it },
                                    placeholder = { Text(stringResource(R.string.airlabs_key_placeholder), fontSize = 12.sp, color = colors.textMuted) },
                                    singleLine = true,
                                    textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Ascii,
                                        autoCorrectEnabled = false
                                    ),
                                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        IconButton(onClick = { showApiKey = !showApiKey }) {
                                            Icon(
                                                imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                contentDescription = if (showApiKey) stringResource(R.string.cd_hide_key) else stringResource(R.string.cd_show_key),
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = skyPulseTextFieldColors(focusedAccent = colors.cyan),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = {
                                            val trimmed = apiKeyDraft.trim()
                                            onUpdateSettings(
                                                settings.copy(
                                                    apiKey = trimmed,
                                                    providerMode = if (trimmed.isNotEmpty()) DataProviderMode.AIRLABS else DataProviderMode.OPENSKY
                                                )
                                            )
                                        },
                                        enabled = apiKeyDraft.trim() != settings.apiKey,
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald, contentColor = colors.inverseOnSurface),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text(stringResource(R.string.airlabs_save_key), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }

                                    if (hasKey) {
                                        OutlinedButton(
                                            onClick = {
                                                apiKeyDraft = ""
                                                onUpdateSettings(
                                                    settings.copy(
                                                        apiKey = "",
                                                        providerMode = DataProviderMode.OPENSKY
                                                    )
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, colors.cardBorder),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Text(stringResource(R.string.action_clear), fontSize = 11.sp, color = colors.textSecondary, maxLines = 1, softWrap = false)
                                        }
                                    }

                                    Spacer(Modifier.weight(1f))

                                    TextButton(
                                        onClick = { openExternalUrl("https://airlabs.co") },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Text(stringResource(R.string.brand_airlabs_url), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.cyan, maxLines = 1, softWrap = false)
                                        Spacer(Modifier.width(3.dp))
                                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(13.dp))
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(colors.cardSurface, RoundedCornerShape(10.dp))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = stringResource(R.string.airlabs_quota_month, currentMonth),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = stringResource(R.string.airlabs_quota_usage, usedThisMonth, limit, remaining),
                                            style = TextStyle(fontFeatureSettings = "tnum"),
                                            fontSize = 11.sp,
                                            color = if (usageFraction > 0.85f) colors.amber else colors.textSecondary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { usageFraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = if (usageFraction > 0.85f) colors.amber else colors.cyan,
                                        trackColor = colors.cardElevated
                                    )
                                }
                            }
                        }
                    }
                }

                // ── 4. DATA, BACKUP & SYNC ───────────────────────────────────────
                SettingsSectionBlock(stringResource(R.string.settings_section_data)) {
                    SettingsCard {
                        SettingsDisclosureRow(
                            title = stringResource(R.string.settings_export_csv_title),
                            subtitle = if (flightCount > 0) {
                                stringResource(R.string.settings_export_csv_sub_ready)
                            } else {
                                stringResource(R.string.settings_export_csv_sub_empty)
                            },
                            trailingText = when (flightCount) {
                                0 -> stringResource(R.string.status_empty)
                                1 -> stringResource(R.string.settings_flight_count_one, flightCount)
                                else -> stringResource(R.string.settings_flight_count_many, flightCount)
                            },
                            expanded = exportExpanded,
                            onClick = { if (flightCount > 0) exportExpanded = !exportExpanded }
                        )

                        AnimatedVisibility(
                            visible = exportExpanded && flightCount > 0,
                            enter = expandEnter,
                            exit = expandExit
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.cardElevated.copy(alpha = 0.45f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val fileName = "skypulse-flights-${LocalDate.now()}.csv"
                                        exportCsvLauncher.launch(fileName)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.inverseSurface,
                                        contentColor = colors.inverseOnSurface
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f).height(36.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(stringResource(R.string.action_save_csv), fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = onShareCsvBackup,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, colors.cardBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f).height(36.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text(stringResource(R.string.action_share_csv), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1)
                                }
                            }
                        }

                        SettingsRowDivider()

                        SettingsDisclosureRow(
                            title = stringResource(R.string.settings_import_sync_title),
                            subtitle = stringResource(R.string.settings_import_sync_sub),
                            onClick = onOpenImportSync
                        )
                    }
                }

                // ── 5. COLLAPSIBLE POWER-USER TOOLS (5x Version Tap Unlock) ──────
                if (settings.powerUserMode) {
                    SettingsSectionBlock("POWER-USER TOOLS") {
                        val hasSecondaryKey = settings.secondaryAirLabsApiKey.isNotBlank()
                        val hasOagKey = settings.oagApiKey.isNotBlank()
                        val isLive = activeLiveFlight != null
                        SettingsCard {
                            SettingsDisclosureRow(
                                title = "Power-User Tools",
                                subtitle = "OAG · Backup Key · Demo Tools",
                                trailingText = if (hasOagKey || hasSecondaryKey) "Active" else null,
                                trailingColor = colors.emerald,
                                statusDotColor = if (hasOagKey || hasSecondaryKey) colors.emerald else null,
                                expanded = powerUserExpanded,
                                onClick = { powerUserExpanded = !powerUserExpanded }
                            )

                            AnimatedVisibility(
                                visible = powerUserExpanded,
                                enter = expandEnter,
                                exit = expandExit
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    SettingsRowDivider()

                                    // 1. Secondary AirLabs Key (Auto-Failover)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Secondary AirLabs Key (Auto-Failover)",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.textPrimary
                                                )
                                                Text(
                                                    text = "Backup free AirLabs key (+1,000 req/mo) used automatically if your primary key hits quota.",
                                                    fontSize = 11.sp,
                                                    color = colors.textSecondary,
                                                    lineHeight = 14.sp
                                                )
                                            }
                                            if (hasSecondaryKey) {
                                                Surface(
                                                    color = colors.emerald.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(999.dp)
                                                ) {
                                                    Text(
                                                        text = "Connected",
                                                        color = colors.emerald,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = secondaryAirLabsKeyDraft,
                                            onValueChange = { secondaryAirLabsKeyDraft = it },
                                            placeholder = {
                                                Text("Backup AirLabs API Key", fontSize = 12.sp, color = colors.textMuted)
                                            },
                                            singleLine = true,
                                            textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Ascii,
                                                autoCorrectEnabled = false
                                            ),
                                            visualTransformation = if (showSecondaryAirLabsKey) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                IconButton(onClick = { showSecondaryAirLabsKey = !showSecondaryAirLabsKey }) {
                                                    Icon(
                                                        imageVector = if (showSecondaryAirLabsKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = null,
                                                        tint = colors.textSecondary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            },
                                            colors = skyPulseTextFieldColors(),
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            CompactSettingsPillButton(
                                                label = if (hasSecondaryKey) "Update" else "Save",
                                                onClick = { onSaveSecondaryAirLabsKey(secondaryAirLabsKeyDraft.trim()) },
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (hasSecondaryKey) {
                                                CompactSettingsPillButton(
                                                    label = "Clear",
                                                    onClick = {
                                                        secondaryAirLabsKeyDraft = ""
                                                        onClearSecondaryAirLabsKey()
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }

                                    SettingsRowDivider()

                                    // 2. OAG Flight Info API (Future Dates Primary)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "OAG Flight Info API",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.textPrimary
                                                )
                                                Text(
                                                    text = "1,000 free calls/mo · Used first for tomorrow & future dates, then falls back to AirLabs.",
                                                    fontSize = 11.sp,
                                                    color = colors.textSecondary,
                                                    lineHeight = 14.sp
                                                )
                                            }
                                            if (hasOagKey) {
                                                Surface(
                                                    color = colors.emerald.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(999.dp)
                                                ) {
                                                    Text(
                                                        text = "Connected",
                                                        color = colors.emerald,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Button(
                                            onClick = { openExternalUrl("https://developers.oag.com/") },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = colors.cyan.copy(alpha = 0.16f),
                                                contentColor = colors.cyan
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(36.dp)
                                        ) {
                                            Text(
                                                text = "Sign Up / Login on OAG Portal",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(Modifier.width(5.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }

                                        OutlinedTextField(
                                            value = oagKeyDraft,
                                            onValueChange = { oagKeyDraft = it },
                                            placeholder = {
                                                Text("OAG Subscription-Key", fontSize = 12.sp, color = colors.textMuted)
                                            },
                                            singleLine = true,
                                            textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Ascii,
                                                autoCorrectEnabled = false
                                            ),
                                            visualTransformation = if (showOagKey) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                IconButton(onClick = { showOagKey = !showOagKey }) {
                                                    Icon(
                                                        imageVector = if (showOagKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                                        contentDescription = null,
                                                        tint = colors.textSecondary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            },
                                            colors = skyPulseTextFieldColors(),
                                            modifier = Modifier.fillMaxWidth()
                                        )

                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            CompactSettingsPillButton(
                                                label = if (hasOagKey) "Update Key" else "Save Key",
                                                onClick = {
                                                    onUpdateSettings(settings.copy(oagApiKey = oagKeyDraft.trim()))
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (hasOagKey) {
                                                CompactSettingsPillButton(
                                                    label = "Clear",
                                                    onClick = {
                                                        oagKeyDraft = ""
                                                        onUpdateSettings(settings.copy(oagApiKey = ""))
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }

                                    SettingsRowDivider()

                                    // 3. Preview & Demo Tools (Moved inside Power-User Tools)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Preview & Demo Tools",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "Adds upcoming + 2024–2026 history to preview Passport & live tracking",
                                            fontSize = 11.sp,
                                            color = colors.textSecondary,
                                            lineHeight = 14.sp
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val pinInteraction = remember { MutableInteractionSource() }
                                            Surface(
                                                onClick = {
                                                    if (isLive && !isSimulating) onStopLive()
                                                    else selectedFlight?.let(onPinNowBar)
                                                },
                                                enabled = isLive || selectedFlight != null,
                                                interactionSource = pinInteraction,
                                                color = if (isLive && !isSimulating) colors.inverseSurface else colors.cardElevated,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, colors.cardBorder),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(36.dp)
                                                    .bouncyPress(pinInteraction, pressedScale = 0.95f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = if (isLive && !isSimulating) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
                                                        contentDescription = null,
                                                        tint = if (isLive && !isSimulating) colors.inverseOnSurface else colors.textPrimary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = when {
                                                            isLive && !isSimulating -> stringResource(R.string.btn_end_live)
                                                            isSamsung && supportsPromoted -> stringResource(R.string.btn_now_bar)
                                                            else -> stringResource(R.string.btn_live_test)
                                                        },
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isLive && !isSimulating) colors.inverseOnSurface else colors.textPrimary,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }

                                            val simInteraction = remember { MutableInteractionSource() }
                                            Surface(
                                                onClick = {
                                                    if (isSimulating) onStopLive()
                                                    else selectedFlight?.let(onSimulateLive)
                                                },
                                                enabled = isSimulating || selectedFlight != null,
                                                interactionSource = simInteraction,
                                                color = if (isSimulating) colors.inverseSurface else colors.cardElevated,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, colors.cardBorder),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(36.dp)
                                                    .bouncyPress(simInteraction, pressedScale = 0.95f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = if (isSimulating) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                                        contentDescription = null,
                                                        tint = if (isSimulating) colors.inverseOnSurface else colors.textPrimary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = if (isSimulating) stringResource(R.string.btn_stop_sim) else stringResource(R.string.btn_sim_live),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isSimulating) colors.inverseOnSurface else colors.textPrimary,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CompactSettingsPillButton(
                                                label = "Load Sample Flights",
                                                onClick = onResetDemo,
                                                modifier = Modifier.weight(1f)
                                            )
                                            CompactSettingsPillButton(
                                                label = if (demoFlightCount > 0) "Delete Samples ($demoFlightCount)" else "Delete Samples",
                                                onClick = onDeleteDemo,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (demoFlightCount > 0) {
                                            Text(
                                                text = "Remove $demoFlightCount sample flight${if (demoFlightCount == 1) "" else "s"} · Keeps your real flights safe",
                                                fontSize = 10.sp,
                                                color = colors.textMuted
                                            )
                                        }
                                    }

                                    SettingsRowDivider()

                                    // 4. Cache & Visibility Utilities
                                    SettingsDisclosureRow(
                                        title = "Clear Route & Weather Cache",
                                        subtitle = "Force fresh schedule & METAR lookups without deleting flights",
                                        onClick = onClearTelemetryCaches
                                    )

                                    SettingsRowDivider()

                                    SettingsDisclosureRow(
                                        title = "Hide Power-User Tools",
                                        subtitle = "Keeps any saved keys intact until cleared",
                                        onClick = {
                                            onUpdateSettings(settings.copy(powerUserMode = false))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // ── 6. ABOUT, LICENSE & FUTURE PROJECTS (INCLUDES APP UPDATES) ───
                SettingsSectionBlock(stringResource(R.string.settings_section_about)) {
                    SettingsCard {
                        // Hidden 5x-tap Version row unlocks Power-User Tools (OAG, Backup Key, Demo Tools)
                        SettingsDisclosureRow(
                            title = "Version",
                            subtitle = if (settings.powerUserMode) {
                                "Build ${BuildConfig.VERSION_CODE} · Power-User Tools unlocked"
                            } else {
                                "Build ${BuildConfig.VERSION_CODE} · Tap 5 times to unlock Power-User Tools"
                            },
                            trailingText = "v${BuildConfig.VERSION_NAME}",
                            trailingColor = colors.textSecondary,
                            onClick = {
                                val now = System.currentTimeMillis()
                                if (now - versionFirstTapMs > 3_000L) {
                                    versionFirstTapMs = now
                                    versionTapCount = 1
                                } else {
                                    versionTapCount += 1
                                }
                                if (versionTapCount >= 5) {
                                    versionTapCount = 0
                                    if (!settings.powerUserMode) {
                                        onUpdateSettings(settings.copy(powerUserMode = true))
                                        android.widget.Toast.makeText(
                                            context,
                                            "Power-user tools unlocked",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        )

                        SettingsRowDivider()
                        // Unified Check for Updates row (GitHub OTA on github flavor; Play In-App Updates on play flavor)
                        val updateStatusText = if (updaterEnabled) {
                            when (val st = updateState) {
                                AppUpdateState.Idle -> "v${BuildConfig.VERSION_NAME}"
                                AppUpdateState.Checking -> stringResource(R.string.update_checking)
                                is AppUpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
                                is AppUpdateState.Available -> stringResource(R.string.update_ready_ver, st.manifest.versionName)
                                is AppUpdateState.Downloading -> "${st.progressPercent}%"
                                is AppUpdateState.ReadyToInstall -> stringResource(R.string.update_install_ready)
                                is AppUpdateState.Error -> stringResource(R.string.update_retry)
                            }
                        } else {
                            when (val pst = playUpdateState) {
                                PlayStoreUpdateState.Idle -> "v${BuildConfig.VERSION_NAME}"
                                PlayStoreUpdateState.Checking -> stringResource(R.string.update_checking)
                                PlayStoreUpdateState.UpToDate -> stringResource(R.string.update_up_to_date)
                                PlayStoreUpdateState.Available -> stringResource(R.string.update_ready)
                                is PlayStoreUpdateState.Downloading -> "${pst.progressPercent}%"
                                PlayStoreUpdateState.ReadyToRestart -> stringResource(R.string.update_restart)
                                is PlayStoreUpdateState.Unavailable -> stringResource(R.string.update_retry)
                            }
                        }
                        val updateHighlight = if (updaterEnabled) {
                            updateState is AppUpdateState.Available || updateState is AppUpdateState.ReadyToInstall || updateState is AppUpdateState.UpToDate
                        } else {
                            playUpdateState is PlayStoreUpdateState.Available || playUpdateState is PlayStoreUpdateState.ReadyToRestart || playUpdateState is PlayStoreUpdateState.UpToDate
                        }
                        val updateSubtitle = if (updaterEnabled) {
                            stringResource(R.string.update_build_github, BuildConfig.VERSION_CODE)
                        } else {
                            stringResource(R.string.update_build_play, BuildConfig.VERSION_CODE)
                        }

                        SettingsDisclosureRow(
                            title = stringResource(R.string.settings_check_updates),
                            subtitle = updateSubtitle,
                            trailingText = updateStatusText,
                            trailingColor = if (updateHighlight) colors.emerald else colors.textSecondary,
                            statusDotColor = if (
                                (updaterEnabled && (updateState is AppUpdateState.Available || updateState is AppUpdateState.ReadyToInstall)) ||
                                (!updaterEnabled && (playUpdateState is PlayStoreUpdateState.Available || playUpdateState is PlayStoreUpdateState.ReadyToRestart))
                            ) colors.emerald else null,
                            onClick = {
                                if (updaterEnabled) {
                                    when (val st = updateState) {
                                        is AppUpdateState.Available -> onDownloadUpdate(st.manifest)
                                        is AppUpdateState.ReadyToInstall -> onInstallApk(st.apkFile)
                                        AppUpdateState.Checking, is AppUpdateState.Downloading -> Unit
                                        else -> onCheckForUpdates()
                                    }
                                } else {
                                    when (playUpdateState) {
                                        PlayStoreUpdateState.Available -> onStartPlayUpdate()
                                        PlayStoreUpdateState.ReadyToRestart -> onCompletePlayUpdate()
                                        PlayStoreUpdateState.Checking, is PlayStoreUpdateState.Downloading -> Unit
                                        else -> onCheckPlayUpdates()
                                    }
                                }
                            }
                        )

                        // Inline update progress / CTA panel only when actively checking, downloading, available, or error
                        val showUpdateDetail = if (updaterEnabled) {
                            updateState !is AppUpdateState.Idle && updateState !is AppUpdateState.UpToDate
                        } else {
                            playUpdateState !is PlayStoreUpdateState.Idle && playUpdateState !is PlayStoreUpdateState.UpToDate
                        }
                        AnimatedVisibility(
                            visible = showUpdateDetail,
                            enter = expandEnter,
                            exit = expandExit
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.cardElevated.copy(alpha = 0.45f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (updaterEnabled) {
                                    when (val st = updateState) {
                                        AppUpdateState.Checking -> {
                                            Text(stringResource(R.string.update_checking_github), fontSize = 11.sp, color = colors.textSecondary)
                                            LinearProgressIndicator(
                                                modifier = Modifier.fillMaxWidth(),
                                                color = colors.cyan,
                                                trackColor = colors.cardSurface
                                            )
                                        }
                                        is AppUpdateState.Available -> {
                                            Text(
                                                text = stringResource(R.string.update_ver_available, st.manifest.versionName) +
                                                    if (st.manifest.notes.isNotBlank()) " — ${st.manifest.notes}" else "",
                                                fontSize = 11.sp,
                                                color = colors.emerald,
                                                fontWeight = FontWeight.Medium,
                                                lineHeight = 15.sp
                                            )
                                            Button(
                                                onClick = { onDownloadUpdate(st.manifest) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                                modifier = Modifier.fillMaxWidth().height(36.dp)
                                            ) {
                                                Text(stringResource(R.string.update_download_install, st.manifest.versionName), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        is AppUpdateState.Downloading -> {
                                            Text(stringResource(R.string.update_downloading_ver, st.manifest.versionName, st.progressPercent), fontSize = 11.sp, color = colors.textPrimary)
                                            LinearProgressIndicator(
                                                progress = { st.progressPercent / 100f },
                                                modifier = Modifier.fillMaxWidth(),
                                                color = colors.emerald,
                                                trackColor = colors.cardSurface
                                            )
                                        }
                                        is AppUpdateState.ReadyToInstall -> {
                                            Text(
                                                stringResource(R.string.update_sha_verified, st.manifest.versionName),
                                                fontSize = 11.sp,
                                                color = colors.emerald,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Button(
                                                onClick = { onInstallApk(st.apkFile) },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                                modifier = Modifier.fillMaxWidth().height(36.dp)
                                            ) {
                                                Text(stringResource(R.string.update_install_btn), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        is AppUpdateState.Error -> {
                                            Text(st.message, fontSize = 11.sp, color = colors.amber)
                                        }
                                        else -> Unit
                                    }
                                } else {
                                    when (val pst = playUpdateState) {
                                        PlayStoreUpdateState.Checking -> {
                                            Text(stringResource(R.string.update_checking_play), fontSize = 11.sp, color = colors.textSecondary)
                                            LinearProgressIndicator(
                                                modifier = Modifier.fillMaxWidth(),
                                                color = colors.cyan,
                                                trackColor = colors.cardSurface
                                            )
                                        }
                                        PlayStoreUpdateState.Available -> {
                                            Text(stringResource(R.string.update_play_available), fontSize = 11.sp, color = colors.emerald, fontWeight = FontWeight.Medium)
                                            Button(
                                                onClick = onStartPlayUpdate,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                                modifier = Modifier.fillMaxWidth().height(36.dp)
                                            ) {
                                                Text(stringResource(R.string.update_download_btn), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        is PlayStoreUpdateState.Downloading -> {
                                            Text(stringResource(R.string.update_downloading_play, pst.progressPercent), fontSize = 11.sp, color = colors.textPrimary)
                                            LinearProgressIndicator(
                                                progress = { pst.progressPercent / 100f },
                                                modifier = Modifier.fillMaxWidth(),
                                                color = colors.emerald,
                                                trackColor = colors.cardSurface
                                            )
                                        }
                                        PlayStoreUpdateState.ReadyToRestart -> {
                                            Text(stringResource(R.string.update_play_ready), fontSize = 11.sp, color = colors.emerald, fontWeight = FontWeight.Medium)
                                            Button(
                                                onClick = onCompletePlayUpdate,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                                modifier = Modifier.fillMaxWidth().height(36.dp)
                                            ) {
                                                Text(stringResource(R.string.update_restart_install), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        is PlayStoreUpdateState.Unavailable -> {
                                            Text(pst.message, fontSize = 11.sp, color = colors.amber, lineHeight = 15.sp)
                                            ExternalLinkPill(
                                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                                label = stringResource(R.string.update_open_play),
                                                onClick = { openExternalUrl(AppConfig.PLAY_STORE_LISTING_URL) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        else -> Unit
                                    }
                                }
                            }
                        }

                        SettingsRowDivider()

                        SettingsDisclosureRow(
                            title = stringResource(R.string.settings_play_testing_title),
                            subtitle = stringResource(R.string.settings_play_testing_sub),
                            expanded = closedTestingExpanded,
                            onClick = { closedTestingExpanded = !closedTestingExpanded }
                        )

                        AnimatedVisibility(
                            visible = closedTestingExpanded,
                            enter = expandEnter,
                            exit = expandExit
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.cardElevated.copy(alpha = 0.45f))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExternalLinkPill(
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    label = stringResource(R.string.link_google_group),
                                    onClick = { openExternalUrl(AppConfig.PLAY_CLOSED_TEST_GROUP_URL) },
                                    modifier = Modifier.weight(1f)
                                )
                                ExternalLinkPill(
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    label = stringResource(R.string.link_opt_in_play),
                                    onClick = { openExternalUrl(AppConfig.PLAY_CLOSED_TEST_OPT_IN_URL) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        SettingsRowDivider()

                        SettingsDisclosureRow(
                            title = stringResource(R.string.settings_attr_title),
                            subtitle = "OSM, CARTO, ADSB.lol, adsb.fi, OpenSky, NOAA METAR",
                            onClick = onOpenAttributions
                        )

                        SettingsRowDivider()

                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${stringResource(R.string.app_name)} v${BuildConfig.VERSION_NAME}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                    Text(stringResource(R.string.settings_source_available, AppConfig.LICENSE_NAME), fontSize = 11.sp, color = colors.textSecondary)
                                }
                                Surface(
                                    color = colors.cardElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, colors.cardBorder)
                                ) {
                                    Text(
                                        text = stringResource(R.string.brand_polyform),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExternalLinkPill(
                                    icon = Icons.Rounded.Code,
                                    label = stringResource(R.string.link_github_profile),
                                    onClick = { openExternalUrl(AppConfig.APP_GITHUB_PROFILE_URL) },
                                    modifier = Modifier.weight(1f)
                                )
                                ExternalLinkPill(
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    label = stringResource(R.string.link_github_repo),
                                    onClick = { openExternalUrl(AppConfig.APP_REPO_URL) },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ExternalLinkPill(
                                    icon = Icons.Rounded.PrivacyTip,
                                    label = stringResource(R.string.link_privacy),
                                    onClick = { openExternalUrl(AppConfig.PRIVACY_POLICY_URL) },
                                    modifier = Modifier.weight(1f)
                                )
                                ExternalLinkPill(
                                    icon = Icons.Rounded.Info,
                                    label = stringResource(R.string.link_license),
                                    onClick = { openExternalUrl(AppConfig.LICENSE_URL) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Future Releases & Projects
                    SettingsCard {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_future_projects),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = colors.textMuted
                            )

                            RoadmapRow(
                                icon = Icons.Rounded.Watch,
                                title = stringResource(R.string.roadmap_wear_title),
                                subtitle = stringResource(R.string.roadmap_wear_sub),
                                badge = stringResource(R.string.badge_planned),
                                onClick = null
                            )

                            HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f))

                            RoadmapRow(
                                icon = Icons.Rounded.Speed,
                                title = stringResource(R.string.roadmap_speedtest_title),
                                subtitle = stringResource(R.string.roadmap_speedtest_sub),
                                badge = stringResource(R.string.badge_github),
                                onClick = { openExternalUrl(AppConfig.APP_GITHUB_PROFILE_URL) }
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    // Help & FAQ
                    SettingsCard {
                        SettingsDisclosureRow(
                            title = stringResource(R.string.settings_faq_title),
                            subtitle = stringResource(R.string.settings_faq_sub),
                            onClick = onOpenFaq
                        )
                    }
                }
            }

            // Smooth top & bottom scroll fade gradients
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(colors.sheetBackground.copy(alpha = 0.92f), Color.Transparent)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, colors.sheetBackground.copy(alpha = 0.85f), colors.sheetBackground)
                        )
                    )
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
