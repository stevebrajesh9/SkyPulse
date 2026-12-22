package com.skypulse.flighttracker.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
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
 * Grouped Settings sheet:
 * 1. Appearance & Performance (Theme Mode, Units, Adaptive/Reduced Blur)
 * 2. Live Tracking & Notifications (Auto Live Updates, diagnostics, conditional Samsung Now Bar, Battery)
 * 3. Data, Backup & Sync (Export Flights .CSV — exclusive location in app, Import & Sync shortcut, Local Data)
 * 4. AirLabs Live Feed (Status, Login/Register, API Key, Quota meter + Refresh)
 * 5. App Updates (`github` flavor only)
 * 6. Preview & Testing (compact: Sim Live, Now Bar test, Sample Flights)
 * 7. About, License & Future Projects (v4.3.0, PolyForm Noncommercial 1.0.0, links, attributions, roadmap)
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
    val structureValid = remember(selectedFlight) {
        LiveFlightNotificationManager.hasValidPromotableStructure(context, selectedFlight)
    }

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
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val deviceModel = Build.MODEL.ifBlank { "Android Device" }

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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ── 1. APPEARANCE & PERFORMANCE ──────────────────────────────────
                SectionHeader("APPEARANCE & PERFORMANCE")

                SettingsCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Theme", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Metric Units (km)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text("Switch off for imperial miles", fontSize = 11.sp, color = colors.textSecondary)
                        }
                        Switch(
                            checked = settings.useMetricUnits,
                            onCheckedChange = { onUpdateSettings(settings.copy(useMetricUnits = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.emerald)
                        )
                    }
                    val effectiveReducedBlur = rememberShouldUseReducedBlur(settings.reducedBlur)
                    val systemForcedBlurReduction = effectiveReducedBlur && !settings.reducedBlur
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reduced Blur (Performance)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text(
                                text = if (systemForcedBlurReduction) {
                                    "Active automatically (Battery Saver or low-RAM device)"
                                } else {
                                    "Use crisp frosted scrims instead of live backdrop blur"
                                },
                                fontSize = 11.sp,
                                color = colors.textSecondary
                            )
                        }
                        Switch(
                            checked = settings.reducedBlur,
                            onCheckedChange = onSetReducedBlur,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.emerald)
                        )
                    }
                }

                // ── 2. LIVE TRACKING & NOTIFICATIONS ─────────────────────────────
                SectionHeader("LIVE TRACKING & NOTIFICATIONS")

                SettingsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto Live Updates (3h Before)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text("Automatically pin & sync upcoming flights", fontSize = 11.sp, color = colors.textSecondary)
                        }
                        Switch(
                            checked = settings.autoSyncLiveNotification,
                            onCheckedChange = { onUpdateSettings(settings.copy(autoSyncLiveNotification = it)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = colors.emerald)
                        )
                    }

                    StatusCheckRow("Notifications Permission", notificationsAllowed)
                    if (supportsPromoted) {
                        StatusCheckRow("Promoted Live Updates (Android 16+)", promotedAllowed)
                        StatusCheckRow("ProgressStyle Spec", structureValid)
                    } else {
                        StatusCheckRow("Standard Progress Notification (API ${Build.VERSION.SDK_INT})", notificationsAllowed)
                    }
                    if (exactAlarmDeclared) {
                        StatusCheckRow("Exact Alarm (T−3h Wake)", exactAlarmAllowed)
                    } else {
                        StatusCheckRow("Scheduled Wake (Play-Safe)", notificationsAllowed)
                        Text(
                            text = "Play builds pair a buffered inexact alarm with WorkManager backup. Keep Battery set to Unrestricted for punctual T−3h starts.",
                            fontSize = 10.sp,
                            color = colors.textSecondary,
                            lineHeight = 14.sp
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!notificationsAllowed) {
                            Button(
                                onClick = onRequestNotificationPermission,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Text("Allow Notifs", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else if (exactAlarmDeclared && !exactAlarmAllowed) {
                            OutlinedButton(
                                onClick = { LiveFlightNotificationManager.openExactAlarmSettings(context) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.cardBorder),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Text("Allow Exact Alarms", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            }
                        }
                        OutlinedButton(
                            onClick = { LiveFlightNotificationManager.openBatterySettings(context) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(34.dp)
                        ) {
                            Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Battery Unrestricted", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (isSamsung) {
                        HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = colors.emerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text("Samsung Now Bar (One UI)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        }
                        val nowBarToggleOk = oneUiAllAppsEnabled ?: promotedAllowed
                        StatusCheckRow(
                            label = if (supportsPromoted) "One UI Live Notifications" else "One UI Notification Access",
                            ok = if (supportsPromoted) nowBarToggleOk else notificationsAllowed
                        )
                        Text(
                            text = "On One UI 8.5/9.0, enable 'Live notifications for all apps' in Developer Options and set Battery to Unrestricted.",
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                            lineHeight = 15.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (supportsPromoted && !nowBarToggleOk) {
                                Button(
                                    onClick = { LiveFlightNotificationManager.openDeveloperOptions(context) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f).height(34.dp)
                                ) {
                                    Text("Developer Options", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = { LiveFlightNotificationManager.openLiveNotificationSettings(context) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.cardBorder),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f).height(34.dp)
                            ) {
                                Text("One UI Live Settings", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1)
                            }
                        }
                    }
                }

                // ── 3. DATA, BACKUP & SYNC ───────────────────────────────────────
                SectionHeader("DATA, BACKUP & SYNC")

                SettingsCard {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Export Flights (.CSV)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        Text(
                            text = if (flightCount > 0) {
                                "Universal RFC-4180 CSV backup ($flightCount ${if (flightCount == 1) "flight" else "flights"}) compatible with Flighty, myFlightradar24 & SkyPulse."
                            } else {
                                "Add a flight first to create a portable CSV backup."
                            },
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                            lineHeight = 15.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val fileName = "skypulse-flights-${LocalDate.now()}.csv"
                                exportCsvLauncher.launch(fileName)
                            },
                            enabled = flightCount > 0,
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
                            enabled = flightCount > 0,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).height(36.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, tint = if (flightCount > 0) colors.textPrimary else colors.textMuted, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Share .CSV", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (flightCount > 0) colors.textPrimary else colors.textMuted, maxLines = 1)
                        }
                    }

                    HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenImportSync)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(colors.cardElevated)
                        ) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Import & Sync", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            Text("Calendar scan, booking email, share link & CSV import", fontSize = 11.sp, color = colors.textSecondary)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
                    }

                    Text(
                        text = "Manage Local Data: $flightCount saved ${if (flightCount == 1) "flight" else "flights"} stored strictly on-device. Long-press any flight in Passport to share individually.",
                        fontSize = 10.sp,
                        color = colors.textMuted,
                        lineHeight = 14.sp
                    )
                }

                // ── 4. AIRLABS LIVE FEED ─────────────────────────────────────────
                SectionHeader("AIRLABS LIVE FEED")

                SettingsCard {
                    val hasKey = settings.apiKey.isNotBlank()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = if (hasKey) colors.emerald else colors.amber,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "AirLabs Live Feed",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            color = if (hasKey) colors.emeraldDim else colors.cardElevated,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (hasKey) "Connected" else "OpenSky Only",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (hasKey) colors.emerald else colors.amber,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = if (hasKey) {
                            "Encrypted in Android Keystore. Used for flight search, gates & delays with automatic OpenSky ADS-B fallback."
                        } else {
                            "Create or connect a free airlabs.co account (1,000 req/mo) for flight search & gates. OpenSky ADS-B remains active at \$0."
                        },
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                        lineHeight = 15.sp
                    )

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
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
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
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text("Clear", fontSize = 11.sp, color = colors.textSecondary, maxLines = 1, softWrap = false)
                            }
                        }

                        val refreshInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onRefreshQuota,
                            enabled = hasKey && !isRefreshingQuota,
                            interactionSource = refreshInteraction,
                            color = colors.cardElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.cardBorder),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .height(34.dp)
                                .bouncyPress(refreshInteraction, pressedScale = 0.94f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                if (isRefreshingQuota) {
                                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.8.dp, color = colors.textPrimary)
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh quota",
                                        tint = if (hasKey) colors.textPrimary else colors.textMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isRefreshingQuota) "Syncing" else "Refresh",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasKey) colors.textPrimary else colors.textMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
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

                    val currentMonth = remember {
                        YearMonth.from(Instant.now().atZone(ZoneOffset.UTC)).toString()
                    }
                    val usedThisMonth = if (settings.airLabsQuotaMonth == currentMonth) settings.airLabsRequestsUsed else 0
                    val limit = settings.airLabsMonthlyLimit.coerceAtLeast(1)
                    val remaining = settings.airLabsRemainingFromApi?.takeIf { settings.airLabsQuotaMonth == currentMonth }
                        ?: (limit - usedThisMonth).coerceAtLeast(0)
                    val usageFraction = (usedThisMonth.toFloat() / limit.toFloat()).coerceIn(0f, 1f)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.cardElevated, RoundedCornerShape(10.dp))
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
                                text = "$usedThisMonth / $limit used • $remaining left",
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
                            trackColor = colors.cardSurface
                        )
                    }
                }

                // ── 5. APP UPDATES & CLOSED TESTING ──────────────────────────────
                SectionHeader("APP UPDATES")

                SettingsCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App Updates", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text(
                                text = if (updaterEnabled) {
                                    "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) • GitHub Releases"
                                } else {
                                    "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) • Google Play Store"
                                },
                                fontSize = 11.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (updaterEnabled) {
                        when (val st = updateState) {
                            AppUpdateState.Idle -> Unit
                            AppUpdateState.Checking -> {
                                Text("Checking GitHub Releases…", fontSize = 11.sp, color = colors.textSecondary)
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = colors.cyan,
                                    trackColor = colors.cardElevated
                                )
                            }
                            is AppUpdateState.UpToDate -> {
                                Text(
                                    "Up to date (v${st.currentVersion}).",
                                    fontSize = 11.sp,
                                    color = colors.emerald,
                                    fontWeight = FontWeight.Medium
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
                                    trackColor = colors.cardElevated
                                )
                            }
                            is AppUpdateState.ReadyToInstall -> {
                                Text(
                                    "v${st.manifest.versionName} verified and ready to install.",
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
                        }

                        if (updateState !is AppUpdateState.Checking && updateState !is AppUpdateState.Downloading) {
                            OutlinedButton(
                                onClick = onCheckForUpdates,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.cardBorder),
                                contentPadding = PaddingValues(vertical = 6.dp),
                                modifier = Modifier.fillMaxWidth().height(34.dp)
                            ) {
                                Text("Check for Updates", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            }
                        }
                    } else {
                        // Google Play In-App Updates API (flexible background downloads)
                        when (val pst = playUpdateState) {
                            PlayStoreUpdateState.Idle -> {
                                Text(
                                    "Automatic updates are delivered by Google Play. You can also check manually below.",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary,
                                    lineHeight = 15.sp
                                )
                            }
                            PlayStoreUpdateState.Checking -> {
                                Text("Checking Google Play…", fontSize = 11.sp, color = colors.textSecondary)
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = colors.cyan,
                                    trackColor = colors.cardElevated
                                )
                            }
                            PlayStoreUpdateState.UpToDate -> {
                                Text(
                                    "Up to date on Google Play (v${BuildConfig.VERSION_NAME}).",
                                    fontSize = 11.sp,
                                    color = colors.emerald,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            PlayStoreUpdateState.Available -> {
                                Text(
                                    "A newer version is ready on Google Play.",
                                    fontSize = 11.sp,
                                    color = colors.emerald,
                                    fontWeight = FontWeight.Medium
                                )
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
                                    trackColor = colors.cardElevated
                                )
                            }
                            PlayStoreUpdateState.ReadyToRestart -> {
                                Text(
                                    "Update downloaded and ready to install.",
                                    fontSize = 11.sp,
                                    color = colors.emerald,
                                    fontWeight = FontWeight.Medium
                                )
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
                            }
                        }

                        if (playUpdateState !is PlayStoreUpdateState.Checking && playUpdateState !is PlayStoreUpdateState.Downloading) {
                            OutlinedButton(
                                onClick = onCheckPlayUpdates,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.cardBorder),
                                contentPadding = PaddingValues(vertical = 6.dp),
                                modifier = Modifier.fillMaxWidth().height(34.dp)
                            ) {
                                Text("Check for Play Updates", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                            }
                        }
                    }

                    HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f))

                    Text(
                        text = "Join Google Play Closed Testing",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Join the tester group first, then opt in to get automatic Play Store updates.",
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                        lineHeight = 15.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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

                // ── 6. PREVIEW & TESTING ─────────────────────────────────────────
                SectionHeader("PREVIEW & TESTING")

                SettingsCard {
                    val isLive = activeLiveFlight != null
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
                            color = if (isSimulating) colors.inverseSurface else colors.cardElevated,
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

                // ── 7. ABOUT, LICENSE & FUTURE PROJECTS ──────────────────────────
                SectionHeader("ABOUT, LICENSE & FUTURE PROJECTS")

                SettingsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SkyPulse v${BuildConfig.VERSION_NAME}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text("Build ${BuildConfig.VERSION_CODE} • Source-Available", fontSize = 11.sp, color = colors.textSecondary)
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

                    Text(
                        text = "Licensed under ${AppConfig.LICENSE_NAME} License (Source-Available). Free for personal and noncommercial use; commercial use requires permission.",
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                        lineHeight = 15.sp
                    )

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

                    HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenAttributions)
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Data Sources & Map Attributions", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                            Text(
                                text = "OSM, CARTO, ADSB.lol, adsb.fi, OpenSky, NOAA METAR & more",
                                fontSize = 11.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Open data attributions", tint = colors.textMuted, modifier = Modifier.size(18.dp))
                    }
                }

                // Future Releases & Projects
                SettingsCard {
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

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
        color = SkyPulseTheme.colors.textMuted,
        modifier = Modifier.padding(start = 4.dp, top = 2.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    val colors = SkyPulseTheme.colors
    val cornerRadius = LocalDisplayCornerRadii.current.compactCardCornerRadius
    Surface(
        color = colors.cardSurface,
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun StatusCheckRow(label: String, ok: Boolean) {
    val colors = SkyPulseTheme.colors
    val bg by animateColorAsState(
        targetValue = if (ok) colors.emeraldDim.copy(alpha = 0.7f) else colors.cardElevated,
        animationSpec = SkyPulseMotion.effectSpring(),
        label = "status_row_bg"
    )
    val accent by animateColorAsState(
        targetValue = if (ok) colors.emerald else colors.amber,
        animationSpec = SkyPulseMotion.effectSpring(),
        label = "status_row_accent"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (ok) "Active" else "Action Needed",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}
