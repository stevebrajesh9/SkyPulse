package com.skypulse.flighttracker.feature.settings.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.ui.design.controls.SegmentedPillSelector
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme

@Composable
internal fun LiveTrackingSettingsSection(
    settings: AppSettings,
    isSamsung: Boolean,
    isDynamicPillOem: Boolean = false,
    supportsPromoted: Boolean,
    notificationsAllowed: Boolean,
    promotedAllowed: Boolean,
    exactAlarmDeclared: Boolean,
    exactAlarmAllowed: Boolean,
    oneUiNowBarOk: Boolean,
    batteryUnrestricted: Boolean,
    permissionsExpanded: Boolean,
    expandEnter: EnterTransition,
    expandExit: ExitTransition,
    onTogglePermissionsExpanded: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val context = LocalContext.current
    val missingNotifications = !notificationsAllowed
    val missingPromoted = supportsPromoted && !promotedAllowed
    val missingExactAlarm = exactAlarmDeclared && !exactAlarmAllowed
    val missingOneUi = isSamsung && supportsPromoted && !oneUiNowBarOk && !missingPromoted
    val missingBattery = !batteryUnrestricted
    val backgroundStartReady = (exactAlarmDeclared && exactAlarmAllowed) || batteryUnrestricted
    val allPermissionsReady = !missingNotifications && !missingPromoted && !missingOneUi && backgroundStartReady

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
                    onClick = onTogglePermissionsExpanded
                )
            } else {
                var firstMissing = true
                if (missingNotifications) {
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
                    onClick = onTogglePermissionsExpanded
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
                    if (isDynamicPillOem && !isSamsung) {
                        DiagnosticLine(
                            label = stringResource(R.string.perm_oem_pill_title),
                            subtitle = stringResource(R.string.perm_oem_pill_sub),
                            ok = notificationsAllowed
                        ) {
                            LiveFlightNotificationManager.openAppNotificationSettings(context)
                        }
                    }
                    if (isSamsung && supportsPromoted) {
                        DiagnosticLine(
                            label = stringResource(R.string.perm_oneui_title),
                            subtitle = stringResource(R.string.perm_oneui_sub),
                            ok = oneUiNowBarOk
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
