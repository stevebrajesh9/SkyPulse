package com.skypulse.flighttracker.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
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
import com.skypulse.flighttracker.data.AppUpdateState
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
import java.io.File
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * Compact, grouped Settings sheet:
 * 1. API & Updates (AirLabs Key + Monthly Quota, GitHub Releases OTA Updater)
 * 2. Live Tracking & Notifications (Android 14–17 compatible)
 * 3. Samsung One UI (Now Bar) — shown conditionally on Samsung devices
 * 4. Preferences (Metric Units)
 * 5. Live Preview & Testing
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    selectedFlight: Flight? = null,
    activeLiveFlight: Flight? = null,
    isSimulating: Boolean = false,
    updateState: AppUpdateState = AppUpdateState.Idle,
    updaterEnabled: Boolean = BuildConfig.ENABLE_IN_APP_UPDATER,
    onCheckForUpdates: () -> Unit = {},
    onDownloadUpdate: (UpdateManifest) -> Unit = {},
    onInstallApk: (File) -> Unit = {},
    onUpdateSettings: (AppSettings) -> Unit,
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
        // Shared sticky sheet header with dynamic device info + circular close button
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
                // ── 1. API & UPDATES ─────────────────────────────────────────────
                SectionHeader(if (updaterEnabled) "API & UPDATES" else "LIVE DATA & API")

                // AirLabs API Key + Monthly Quota Card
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

                    // In-app Login / Register CTA (no external browser redirect)
                    Button(
                        onClick = onOpenAirLabsAuth,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.cyan,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Login,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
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
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.emerald,
                                contentColor = Color.White
                            ),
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
                            color = if (hasKey) colors.cyanDim else colors.cardElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (hasKey) colors.cyan.copy(alpha = 0.45f) else colors.cardBorder),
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
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(13.dp),
                                        strokeWidth = 1.8.dp,
                                        color = colors.cyan
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh quota",
                                        tint = if (hasKey) colors.cyan else colors.textMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (isRefreshingQuota) "Syncing" else "Refresh",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasKey) colors.cyan else colors.textMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://airlabs.co"))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("airlabs.co", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.cyan, maxLines = 1, softWrap = false)
                            Spacer(Modifier.width(3.dp))
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(13.dp))
                        }
                    }

                    // Monthly Quota Meter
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

                // App Updates Card (GitHub Releases — strictly hidden on Play flavor)
                if (updaterEnabled) {
                    SettingsCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = colors.cyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("App Updates", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}) • GitHub Releases",
                                    fontSize = 11.sp,
                                    color = colors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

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
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald, contentColor = Color.White),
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
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.emerald, contentColor = Color.White),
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
                    }
                }

                // ── 2. LIVE TRACKING & NOTIFICATIONS ─────────────────────────────
                SectionHeader("LIVE TRACKING & NOTIFICATIONS")

                SettingsCard {
                    StatusCheckRow("Notifications Permission", notificationsAllowed)
                    if (supportsPromoted) {
                        StatusCheckRow("Promoted Live Updates (Android 16+)", promotedAllowed)
                        StatusCheckRow("ProgressStyle Spec", structureValid)
                    } else {
                        StatusCheckRow("Standard Progress Notification (API ${Build.VERSION.SDK_INT})", notificationsAllowed)
                    }
                    if (exactAlarmDeclared) {
                        StatusCheckRow("Exact Alarm (T−3h Wake)", exactAlarmAllowed)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!notificationsAllowed) {
                            Button(
                                onClick = onRequestNotificationPermission,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.emerald, contentColor = Color.White),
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
                            Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = colors.cyan, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Battery Unrestricted", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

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
                }

                // ── 3. SAMSUNG ONE UI (NOW BAR) — Conditional ────────────────────
                if (isSamsung) {
                    SectionHeader("SAMSUNG ONE UI (NOW BAR)")

                    SettingsCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = colors.emerald,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Now Bar Lock Screen Pill", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        }

                        val nowBarToggleOk = oneUiAllAppsEnabled ?: promotedAllowed
                        StatusCheckRow(
                            label = if (supportsPromoted) "One UI Live Notifications" else "One UI Notification Access",
                            ok = if (supportsPromoted) nowBarToggleOk else notificationsAllowed
                        )

                        Text(
                            text = "On One UI 8.5/9.0, enable 'Live notifications for all apps' in Developer Options and set Battery to Unrestricted for uninterrupted Now Bar updates.",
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

                // ── 4. PREFERENCES ───────────────────────────────────────────────
                SectionHeader("PREFERENCES")

                SettingsCard {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Appearance", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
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
                }

                // ── 5. LIVE PREVIEW & TESTING ────────────────────────────────────
                SectionHeader("LIVE PREVIEW & TESTING")

                SettingsCard {
                    val isLive = activeLiveFlight != null
                    Text(
                        text = if (selectedFlight != null) {
                            "Preview with ${selectedFlight.flightNumber} (${selectedFlight.origin.iata} → ${selectedFlight.destination.iata})"
                        } else {
                            "Add a flight or load sample flights to test live notifications."
                        },
                        fontSize = 11.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val pinInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = {
                                if (isLive && !isSimulating) onStopLive()
                                else selectedFlight?.let(onPinNowBar)
                            },
                            enabled = isLive || selectedFlight != null,
                            interactionSource = pinInteraction,
                            color = if (isLive && !isSimulating) colors.emerald else colors.emeraldDim,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .weight(1f)
                                .bouncyPress(pinInteraction, pressedScale = 0.95f)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isLive && !isSimulating) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = if (isLive && !isSimulating) Color.White else colors.emerald,
                                    modifier = Modifier.size(15.dp)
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
                                    color = if (isLive && !isSimulating) Color.White else colors.emerald,
                                    maxLines = 1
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
                            color = if (isSimulating) colors.cyan else colors.cyanDim,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .weight(1f)
                                .bouncyPress(simInteraction, pressedScale = 0.95f)
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isSimulating) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isSimulating) Color.White else colors.cyan,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (isSimulating) "Stop Sim" else "Sim Live",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSimulating) Color.White else colors.cyan,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onResetDemo,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.textPrimary),
                        contentPadding = PaddingValues(vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth().height(34.dp)
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Load Sample Flights (keeps yours)", fontSize = 11.sp)
                    }
                }

                // ── 6. ABOUT & DATA ATTRIBUTIONS ─────────────────────────────────
                SectionHeader("ABOUT & ATTRIBUTIONS")

                val attrInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = onOpenAttributions,
                    interactionSource = attrInteraction,
                    color = colors.cardSurface,
                    shape = RoundedCornerShape(LocalDisplayCornerRadii.current.compactCardCornerRadius),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyPress(attrInteraction, pressedScale = 0.98f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = colors.cyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Data Sources & Attributions",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "OSM, CARTO, ADSB.lol, adsb.fi, OpenSky, NOAA METAR & more • v${BuildConfig.VERSION_NAME}",
                                fontSize = 11.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Open data attributions",
                            tint = colors.textMuted,
                            modifier = Modifier.size(18.dp)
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
