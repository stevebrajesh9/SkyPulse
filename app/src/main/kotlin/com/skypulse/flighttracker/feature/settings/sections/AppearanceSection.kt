package com.skypulse.flighttracker.feature.settings.sections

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
import com.skypulse.flighttracker.core.config.AppConfig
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

@Composable
internal fun AppearanceSettingsSection(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onSetReducedBlur: (Boolean) -> Unit
) {
    val colors = SkyPulseTheme.colors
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
}
