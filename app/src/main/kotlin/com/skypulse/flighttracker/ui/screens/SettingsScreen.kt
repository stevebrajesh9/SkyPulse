package com.skypulse.flighttracker.ui.screens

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
import com.skypulse.flighttracker.config.AppConfig
import com.skypulse.flighttracker.data.AppUpdateState
import com.skypulse.flighttracker.data.PlayStoreUpdateState
import com.skypulse.flighttracker.data.UpdateManifest
import com.skypulse.flighttracker.live.LiveFlightNotificationManager
import com.skypulse.flighttracker.model.AppSettings
import com.skypulse.flighttracker.model.DataProviderMode
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.ThemeMode
import com.skypulse.flighttracker.ui.components.LocalDisplayCornerRadii
import com.skypulse.flighttracker.ui.components.SegmentedPillSelector
import com.skypulse.flighttracker.ui.components.SheetHeader
import com.skypulse.flighttracker.ui.components.skyPulseTextFieldColors
import com.skypulse.flighttracker.ui.theme.LocalReducedMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.theme.bouncyPress
import com.skypulse.flighttracker.ui.theme.rememberShouldUseReducedBlur
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * Calm, unified Settings sheet organized around a single Toggle + Disclosure row grammar:
 * 1. Appearance (Theme, Metric Units, 24-Hour Clock, Reduced Blur)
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
    onExportCsvToUri: (Uri) -> Unit = {},
    onShareCsvBackup: () -> Unit = {},
    onOpenImportSync: () -> Unit = {},
    onPinNowBar: (Flight) -> Unit = {},
    onSimulateLive: (Flight) -> Unit = {},
    onStopLive: () -> Unit = {},
    onResetDemo: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAirLabsAuth: () -> Unit = {},
    onOpenAttributions: () -> Unit = {},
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
    var exportExpanded by remember { mutableStateOf(false) }
    var closedTestingExpanded by remember { mutableStateOf(false) }

    var apiKeyDraft by remember(settings.apiKey) { mutableStateOf(settings.apiKey) }
    var showApiKey by remember { mutableStateOf(false) }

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
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val deviceModel = Build.MODEL.ifBlank { "Android Device" }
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.sheetBackground)
            .imePadding()
            .navigationBarsPadding()
    ) {
        SheetHeader(
            title = "Settings",
            subtitle = "$deviceModel • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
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
                // ── 1. APPEARANCE ────────────────────────────────────────────────
                SettingsSectionBlock("APPEARANCE") {
                    SettingsCard {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Theme",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            SegmentedPillSelector(
                                items = ThemeMode.entries,
                                selected = settings.themeMode,
                                labelFor = { it.label },
                                onSelect = { mode ->
                                    if (mode != settings.themeMode) {
                                        onUpdateSettings(settings.copy(themeMode = mode))
                                    }
                                },
                                height = 34.dp
                            )
                        }

                        SettingsRowDivider()

                        SettingsToggleRow(
                            title = "Metric Units (km)",
                            subtitle = "Switch off for imperial miles",
                            checked = settings.useMetricUnits,
                            onCheckedChange = { onUpdateSettings(settings.copy(useMetricUnits = it)) }
                        )

                        SettingsRowDivider()

                        SettingsToggleRow(
                            title = "24-Hour Clock",
                            subtitle = "Airline standard 24h time (switch off for 12h AM/PM)",
                            checked = settings.use24HourClock,
                            onCheckedChange = { onUpdateSettings(settings.copy(use24HourClock = it)) }
                        )

                        SettingsRowDivider()

                        val effectiveReducedBlur = rememberShouldUseReducedBlur(settings.reducedBlur)
                        val systemForcedBlurReduction = effectiveReducedBlur && !settings.reducedBlur
                        SettingsToggleRow(
                            title = "Reduced Blur (Faster Performance)",
                            subtitle = if (systemForcedBlurReduction) {
                                "Active automatically (Battery Saver or low-RAM device)"
                            } else {
                                "On = faster UI & better battery (replaces live blur with lightweight frosted scrims)"
                            },
                            checked = settings.reducedBlur,
                            onCheckedChange = onSetReducedBlur
                        )
                    }
                }

                // ── 2. LIVE TRACKING & NOTIFICATIONS ─────────────────────────────
                SettingsSectionBlock("LIVE TRACKING & NOTIFICATIONS") {
                    val leadHours = settings.effectiveAutoLiveLeadHours
                    SettingsCard {
                        SettingsToggleRow(
                            title = "Auto Live Updates (${leadHours}h Before)",
                            subtitle = "Automatically pin & sync upcoming flights",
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
                                        "Quota-safe early checks: every 2h before T−6h, hourly T−6h to T−3h."
                                    } else {
                                        "Starts 3h before departure for early gate & delay alerts."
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
                                title = "Permissions & Setup",
                                subtitle = "Notifications, live updates & battery ready",
                                trailingText = "Ready",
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
                                    title = "Notifications",
                                    subtitle = "Gate changes, delays, and live flight status alerts",
                                    checked = false,
                                    onCheckedChange = { onRequestNotificationPermission() }
                                )
                            }
                            if (missingPromoted) {
                                if (!firstMissing) SettingsRowDivider()
                                firstMissing = false
                                SettingsToggleRow(
                                    title = "Promoted Live Updates",
                                    subtitle = "Live flight chip on the lock screen and status bar",
                                    checked = false,
                                    onCheckedChange = { LiveFlightNotificationManager.openLiveNotificationSettings(context) }
                                )
                            }
                            if (missingExactAlarm && !backgroundStartReady) {
                                if (!firstMissing) SettingsRowDivider()
                                firstMissing = false
                                SettingsToggleRow(
                                    title = "Exact Alarms",
                                    subtitle = "Starts automatic live tracking precisely on time",
                                    checked = false,
                                    onCheckedChange = { LiveFlightNotificationManager.openExactAlarmSettings(context) }
                                )
                            }
                            if (missingOneUi) {
                                if (!firstMissing) SettingsRowDivider()
                                firstMissing = false
                                SettingsToggleRow(
                                    title = "Samsung One UI Now Bar",
                                    subtitle = "Shows the live flight pill in Samsung Now Bar",
                                    checked = false,
                                    onCheckedChange = { LiveFlightNotificationManager.openLiveNotificationSettings(context) }
                                )
                            }
                            if (missingBattery && !backgroundStartReady) {
                                if (!firstMissing) SettingsRowDivider()
                                firstMissing = false
                                SettingsToggleRow(
                                    title = "Battery Unrestricted",
                                    subtitle = "Prevents Doze pauses during background flight sync",
                                    checked = false,
                                    onCheckedChange = { LiveFlightNotificationManager.openBatterySettings(context) }
                                )
                            }
                            if (!backgroundStartReady) {
                                Text(
                                    text = "Without either, SkyPulse sends a 1-tap \"Start Live Tracking\" alert instead.",
                                    fontSize = 11.sp,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
                                )
                            }

                            SettingsRowDivider()

                            SettingsDisclosureRow(
                                title = "Permissions & Diagnostics",
                                trailingText = "Details",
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
                                    label = "Notifications",
                                    subtitle = "Gate changes, delays, and live flight status alerts.",
                                    ok = notificationsAllowed
                                ) {
                                    if (!notificationsAllowed) onRequestNotificationPermission()
                                    else LiveFlightNotificationManager.openAppNotificationSettings(context)
                                }
                                if (supportsPromoted) {
                                    DiagnosticLine(
                                        label = "Promoted Live Updates",
                                        subtitle = "Live flight chip on the lock screen and status bar.",
                                        ok = promotedAllowed
                                    ) {
                                        LiveFlightNotificationManager.openLiveNotificationSettings(context)
                                    }
                                }
                                DiagnosticLine(
                                    label = "Exact Alarms",
                                    subtitle = "Starts automatic live tracking precisely on time.",
                                    ok = exactAlarmAllowed
                                ) {
                                    LiveFlightNotificationManager.openExactAlarmSettings(context)
                                }
                                DiagnosticLine(
                                    label = "Battery Unrestricted",
                                    subtitle = "Prevents Doze pauses during background flight sync.",
                                    ok = batteryUnrestricted
                                ) {
                                    LiveFlightNotificationManager.openBatterySettings(context)
                                }
                                if (isSamsung) {
                                    DiagnosticLine(
                                        label = "Samsung One UI Now Bar",
                                        subtitle = "Shows the live flight pill in Samsung Now Bar.",
                                        ok = if (supportsPromoted) oneUiNowBarOk else notificationsAllowed
                                    ) {
                                        LiveFlightNotificationManager.openLiveNotificationSettings(context)
                                    }
                                    Text(
                                        text = "One UI tip: enable \"Live notifications for all apps\" in Developer Options and keep Battery Unrestricted.",
                                        fontSize = 11.sp,
                                        color = colors.textMuted,
                                        lineHeight = 15.sp
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CompactSettingsPillButton(
                                            label = "One UI Live Settings",
                                            onClick = { LiveFlightNotificationManager.openLiveNotificationSettings(context) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (supportsPromoted) {
                                            CompactSettingsPillButton(
                                                label = "Developer Options",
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
                SettingsSectionBlock("AIRLABS LIVE FEED") {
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
                                title = "AirLabs Live Feed",
                                subtitle = "Encrypted in Android Keystore • OpenSky fallback active",
                                trailingText = "Connected · $remaining left",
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
                                                contentDescription = "Refresh AirLabs quota",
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
                                title = "Connect Free AirLabs Key",
                                subtitle = "1,000 req/mo for search, gates & delays (\$0)",
                                trailingText = "Set up",
                                trailingColor = colors.cyan,
                                onClick = onOpenAirLabsAuth
                            )

                            SettingsRowDivider()

                            SettingsDisclosureRow(
                                title = "Enter API Key Manually",
                                subtitle = "Already have an AirLabs UUID key?",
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
                                        text = if (hasKey) "Login / Register (Switch Account)" else "Login / Register",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                OutlinedTextField(
                                    value = apiKeyDraft,
                                    onValueChange = { apiKeyDraft = it },
                                    placeholder = { Text("Paste AirLabs free API key", fontSize = 12.sp, color = colors.textMuted) },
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
                                                contentDescription = if (showApiKey) "Hide key" else "Show key",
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
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.emerald, contentColor = Color.White),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text("Save Key", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
                                            Text("Clear", fontSize = 11.sp, color = colors.textSecondary, maxLines = 1, softWrap = false)
                                        }
                                    }

                                    Spacer(Modifier.weight(1f))

                                    TextButton(
                                        onClick = { openExternalUrl("https://airlabs.co") },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Text("airlabs.co", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.cyan, maxLines = 1, softWrap = false)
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
                                            text = "Monthly Quota ($currentMonth)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "$usedThisMonth / $limit • $remaining left",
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
                SettingsSectionBlock("DATA, BACKUP & SYNC") {
                    SettingsCard {
                        SettingsDisclosureRow(
                            title = "Export Flights (.CSV)",
                            subtitle = if (flightCount > 0) {
                                "RFC-4180 backup compatible with Flighty & myFlightradar24"
                            } else {
                                "Add a flight first to export a portable CSV backup"
                            },
                            trailingText = if (flightCount > 0) "$flightCount ${if (flightCount == 1) "flight" else "flights"}" else "Empty",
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
                                    Text("Save .CSV", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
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
                                    Text("Share .CSV", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1)
                                }
                            }
                        }

                        SettingsRowDivider()

                        SettingsDisclosureRow(
                            title = "Import & Sync",
                            subtitle = "Calendar scan, booking email, share link & CSV import",
                            onClick = onOpenImportSync
                        )
                    }
                }

                // ── 5. PREVIEW & DEMO TOOLS (COLLAPSED BY DEFAULT) ───────────────
                SettingsSectionBlock("PREVIEW & DEMO TOOLS") {
                    val isLive = activeLiveFlight != null
                    SettingsCard {
                        SettingsDisclosureRow(
                            title = "Preview & Demo Tools",
                            subtitle = "Test Now Bar, simulate a live flight, or load sample trips",
                            trailingText = when {
                                isSimulating -> "Simulating"
                                isLive -> "Live"
                                else -> null
                            },
                            trailingColor = colors.emerald,
                            statusDotColor = if (isLive || isSimulating) colors.emerald else null,
                            expanded = previewToolsExpanded,
                            onClick = { previewToolsExpanded = !previewToolsExpanded }
                        )

                        AnimatedVisibility(
                            visible = previewToolsExpanded,
                            enter = expandEnter,
                            exit = expandExit
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.cardElevated.copy(alpha = 0.45f))
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                    color = if (isLive && !isSimulating) colors.inverseSurface else colors.cardSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, colors.cardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .bouncyPress(pinInteraction, pressedScale = 0.95f)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (isLive && !isSimulating) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
                                            contentDescription = null,
                                            tint = if (isLive && !isSimulating) colors.inverseOnSurface else colors.textPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = when {
                                                isLive && !isSimulating -> "End Live"
                                                isSamsung && supportsPromoted -> "Now Bar"
                                                else -> "Live Test"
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
                                    color = if (isSimulating) colors.inverseSurface else colors.cardSurface,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, colors.cardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .bouncyPress(simInteraction, pressedScale = 0.95f)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (isSimulating) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = if (isSimulating) colors.inverseOnSurface else colors.textPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = if (isSimulating) "Stop Sim" else "Sim Live",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSimulating) colors.inverseOnSurface else colors.textPrimary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                val samplesInteraction = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = onResetDemo,
                                    interactionSource = samplesInteraction,
                                    color = Color.Transparent,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, colors.cardBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .bouncyPress(samplesInteraction, pressedScale = 0.95f)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Restore,
                                            contentDescription = null,
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Samples",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── 6. ABOUT, LICENSE & FUTURE PROJECTS (INCLUDES APP UPDATES) ───
                SettingsSectionBlock("ABOUT, LICENSE & FUTURE PROJECTS") {
                    SettingsCard {
                        // Unified Check for Updates row (GitHub OTA on github flavor; Play In-App Updates on play flavor)
                        val updateStatusText = if (updaterEnabled) {
                            when (val st = updateState) {
                                AppUpdateState.Idle -> "v${BuildConfig.VERSION_NAME}"
                                AppUpdateState.Checking -> "Checking…"
                                is AppUpdateState.UpToDate -> "Up to date"
                                is AppUpdateState.Available -> "v${st.manifest.versionName} ready"
                                is AppUpdateState.Downloading -> "${st.progressPercent}%"
                                is AppUpdateState.ReadyToInstall -> "Install ready"
                                is AppUpdateState.Error -> "Retry"
                            }
                        } else {
                            when (val pst = playUpdateState) {
                                PlayStoreUpdateState.Idle -> "v${BuildConfig.VERSION_NAME}"
                                PlayStoreUpdateState.Checking -> "Checking…"
                                PlayStoreUpdateState.UpToDate -> "Up to date"
                                PlayStoreUpdateState.Available -> "Update ready"
                                is PlayStoreUpdateState.Downloading -> "${pst.progressPercent}%"
                                PlayStoreUpdateState.ReadyToRestart -> "Restart"
                                is PlayStoreUpdateState.Unavailable -> "Retry"
                            }
                        }
                        val updateHighlight = if (updaterEnabled) {
                            updateState is AppUpdateState.Available || updateState is AppUpdateState.ReadyToInstall || updateState is AppUpdateState.UpToDate
                        } else {
                            playUpdateState is PlayStoreUpdateState.Available || playUpdateState is PlayStoreUpdateState.ReadyToRestart || playUpdateState is PlayStoreUpdateState.UpToDate
                        }
                        val updateSubtitle = if (updaterEnabled) {
                            "Build ${BuildConfig.VERSION_CODE} • GitHub Releases OTA"
                        } else {
                            "Build ${BuildConfig.VERSION_CODE} • Google Play In-App Updates"
                        }

                        SettingsDisclosureRow(
                            title = "Check for Updates",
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
                                            Text("Checking GitHub Releases…", fontSize = 11.sp, color = colors.textSecondary)
                                            LinearProgressIndicator(
                                                modifier = Modifier.fillMaxWidth(),
                                                color = colors.cyan,
                                                trackColor = colors.cardSurface
                                            )
                                        }
                                        is AppUpdateState.Available -> {
                                            Text(
                                                text = "v${st.manifest.versionName} available" +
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
                                                Text("Download & Install v${st.manifest.versionName}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        is AppUpdateState.Downloading -> {
                                            Text("Downloading v${st.manifest.versionName}… ${st.progressPercent}%", fontSize = 11.sp, color = colors.textPrimary)
                                            LinearProgressIndicator(
                                                progress = { st.progressPercent / 100f },
                                                modifier = Modifier.fillMaxWidth(),
                                                color = colors.emerald,
                                                trackColor = colors.cardSurface
                                            )
                                        }
                                        is AppUpdateState.ReadyToInstall -> {
                                            Text(
                                                "v${st.manifest.versionName} SHA-256 verified and ready to install.",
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
                                                Text("Install Update", fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
                                            Text("Checking Google Play…", fontSize = 11.sp, color = colors.textSecondary)
                                            LinearProgressIndicator(
                                                modifier = Modifier.fillMaxWidth(),
                                                color = colors.cyan,
                                                trackColor = colors.cardSurface
                                            )
                                        }
                                        PlayStoreUpdateState.Available -> {
                                            Text("A newer version is ready on Google Play.", fontSize = 11.sp, color = colors.emerald, fontWeight = FontWeight.Medium)
                                            Button(
                                                onClick = onStartPlayUpdate,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                                modifier = Modifier.fillMaxWidth().height(36.dp)
                                            ) {
                                                Text("Download Update", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        is PlayStoreUpdateState.Downloading -> {
                                            Text("Downloading from Google Play… ${pst.progressPercent}%", fontSize = 11.sp, color = colors.textPrimary)
                                            LinearProgressIndicator(
                                                progress = { pst.progressPercent / 100f },
                                                modifier = Modifier.fillMaxWidth(),
                                                color = colors.emerald,
                                                trackColor = colors.cardSurface
                                            )
                                        }
                                        PlayStoreUpdateState.ReadyToRestart -> {
                                            Text("Update downloaded and ready to install.", fontSize = 11.sp, color = colors.emerald, fontWeight = FontWeight.Medium)
                                            Button(
                                                onClick = onCompletePlayUpdate,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                                modifier = Modifier.fillMaxWidth().height(36.dp)
                                            ) {
                                                Text("Restart to Install", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        is PlayStoreUpdateState.Unavailable -> {
                                            Text(pst.message, fontSize = 11.sp, color = colors.amber, lineHeight = 15.sp)
                                            ExternalLinkPill(
                                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                                label = "Open on Play Store",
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
                            title = "Google Play Closed Testing",
                            subtitle = "Join the tester group & opt in for Play updates",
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
                                    label = "Google Group",
                                    onClick = { openExternalUrl(AppConfig.PLAY_CLOSED_TEST_GROUP_URL) },
                                    modifier = Modifier.weight(1f)
                                )
                                ExternalLinkPill(
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    label = "Opt In / Play",
                                    onClick = { openExternalUrl(AppConfig.PLAY_CLOSED_TEST_OPT_IN_URL) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        SettingsRowDivider()

                        SettingsDisclosureRow(
                            title = "Data Sources & Map Attributions",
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
                                    Text("SkyPulse v${BuildConfig.VERSION_NAME}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                    Text("Source-Available • ${AppConfig.LICENSE_NAME}", fontSize = 11.sp, color = colors.textSecondary)
                                }
                                Surface(
                                    color = colors.cardElevated,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, colors.cardBorder)
                                ) {
                                    Text(
                                        text = "PolyForm NC 1.0.0",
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
                                    label = "GitHub Profile",
                                    onClick = { openExternalUrl(AppConfig.APP_GITHUB_PROFILE_URL) },
                                    modifier = Modifier.weight(1f)
                                )
                                ExternalLinkPill(
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    label = "SkyPulse Repo",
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
                                    label = "Privacy Policy",
                                    onClick = { openExternalUrl(AppConfig.PRIVACY_POLICY_URL) },
                                    modifier = Modifier.weight(1f)
                                )
                                ExternalLinkPill(
                                    icon = Icons.Rounded.Info,
                                    label = "License",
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
                                text = "FUTURE RELEASES & PROJECTS",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = colors.textMuted
                            )

                            RoadmapRow(
                                icon = Icons.Rounded.Watch,
                                title = "Wear OS Companion App",
                                subtitle = "\$0/month offline watch boarding pass, Tile & Complication",
                                badge = "PLANNED",
                                onClick = null
                            )

                            HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f))

                            RoadmapRow(
                                icon = Icons.Rounded.Speed,
                                title = "Clean Speedtest Alternative",
                                subtitle = "Minimal, ad-free, \"it just works\" alternative to speedtest.com with clean design",
                                badge = "GITHUB",
                                onClick = { openExternalUrl(AppConfig.APP_GITHUB_PROFILE_URL) }
                            )
                        }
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
}

@Composable
private fun SettingsSectionBlock(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        SectionHeader(title)
        content()
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
        color = SkyPulseTheme.colors.textMuted,
        modifier = Modifier.padding(start = 6.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = SkyPulseTheme.colors
    val cornerRadius = LocalDisplayCornerRadii.current.compactCardCornerRadius
    Surface(
        color = colors.cardSurface,
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 14.dp),
        thickness = 1.dp,
        color = SkyPulseTheme.colors.cardBorder.copy(alpha = 0.65f)
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = colors.textSecondary,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.emerald
            )
        )
    }
}

@Composable
private fun SettingsDisclosureRow(
    title: String,
    subtitle: String? = null,
    trailingText: String? = null,
    trailingColor: Color = SkyPulseTheme.colors.textSecondary,
    statusDotColor: Color? = null,
    expanded: Boolean? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded == true) 90f else 0f,
        animationSpec = if (reducedMotion) snap() else SkyPulseMotion.utilitySpring(),
        label = "settings_chevron"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingAction != null) {
            trailingAction()
            Spacer(Modifier.width(2.dp))
        }
        if (statusDotColor != null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(statusDotColor)
            )
            Spacer(Modifier.width(5.dp))
        }
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = trailingColor,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.width(3.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.textMuted,
            modifier = Modifier
                .size(18.dp)
                .graphicsLayer { rotationZ = chevronRotation }
        )
    }
}

@Composable
private fun DiagnosticLine(
    label: String,
    ok: Boolean,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick)
                else Modifier
            )
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = colors.textMuted,
                    lineHeight = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (ok) colors.emerald else colors.amber)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = if (ok) "Ready" else "Setup",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (ok) colors.emerald else colors.amber
            )
        }
    }
}

@Composable
private fun CompactSettingsPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Surface(
        onClick = onClick,
        color = colors.cardSurface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier.height(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ExternalLinkPill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Surface(
        onClick = onClick,
        color = colors.cardElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RoadmapRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
    onClick: (() -> Unit)?
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick) else Modifier)
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(colors.cardElevated)
        ) {
            Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                Surface(
                    color = colors.cardElevated,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(0.5.dp, colors.cardBorder)
                ) {
                    Text(
                        text = badge,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Text(subtitle, fontSize = 11.sp, color = colors.textSecondary, lineHeight = 15.sp)
        }
        if (onClick != null) {
            Spacer(Modifier.width(6.dp))
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open link", tint = colors.textMuted, modifier = Modifier.size(15.dp))
        }
    }
}
