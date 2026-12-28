package com.skypulse.flighttracker.feature.settings.sections

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.BuildConfig
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.updater.AppUpdateState
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateState
import com.skypulse.flighttracker.core.updater.UpdateManifest
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import java.io.File

@Composable
internal fun AboutSettingsSection(
    settings: AppSettings,
    updateState: AppUpdateState,
    playUpdateState: PlayStoreUpdateState,
    updaterEnabled: Boolean,
    closedTestingExpanded: Boolean,
    expandEnter: EnterTransition,
    expandExit: ExitTransition,
    onToggleClosedTesting: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: (UpdateManifest) -> Unit,
    onInstallApk: (File) -> Unit,
    onCheckPlayUpdates: () -> Unit,
    onStartPlayUpdate: () -> Unit,
    onCompletePlayUpdate: () -> Unit,
    onOpenAttributions: () -> Unit,
    onOpenFaq: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val colors = SkyPulseTheme.colors
    val context = LocalContext.current
    var versionTapCount by remember { mutableIntStateOf(0) }
    var versionFirstTapMs by remember { mutableLongStateOf(0L) }

    SettingsSectionBlock(stringResource(R.string.settings_section_about)) {
        SettingsCard {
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
                            Toast.makeText(context, "Power-user tools unlocked", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )

            SettingsRowDivider()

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

            val showUpdateDetail = if (updaterEnabled) {
                updateState !is AppUpdateState.Idle && updateState !is AppUpdateState.UpToDate
            } else {
                playUpdateState !is PlayStoreUpdateState.Idle && playUpdateState !is PlayStoreUpdateState.UpToDate
            }
            AnimatedVisibility(visible = showUpdateDetail, enter = expandEnter, exit = expandExit) {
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
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.cyan, trackColor = colors.cardSurface)
                            }
                            is AppUpdateState.Available -> {
                                Text(
                                    text = stringResource(R.string.update_ver_available, st.manifest.versionName) +
                                        if (st.manifest.notes.isNotBlank()) " — ${st.manifest.notes}" else "",
                                    fontSize = 11.sp, color = colors.emerald, fontWeight = FontWeight.Medium, lineHeight = 15.sp
                                )
                                Button(
                                    onClick = { onDownloadUpdate(st.manifest) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                    modifier = Modifier.fillMaxWidth().height(36.dp)
                                ) { Text(stringResource(R.string.update_download_install, st.manifest.versionName), fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            }
                            is AppUpdateState.Downloading -> {
                                Text(stringResource(R.string.update_downloading_ver, st.manifest.versionName, st.progressPercent), fontSize = 11.sp, color = colors.textPrimary)
                                LinearProgressIndicator(progress = { st.progressPercent / 100f }, modifier = Modifier.fillMaxWidth(), color = colors.emerald, trackColor = colors.cardSurface)
                            }
                            is AppUpdateState.ReadyToInstall -> {
                                Text(stringResource(R.string.update_sha_verified, st.manifest.versionName), fontSize = 11.sp, color = colors.emerald, fontWeight = FontWeight.Medium)
                                Button(
                                    onClick = { onInstallApk(st.apkFile) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                    modifier = Modifier.fillMaxWidth().height(36.dp)
                                ) { Text(stringResource(R.string.update_install_btn), fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            }
                            is AppUpdateState.Error -> Text(st.message, fontSize = 11.sp, color = colors.amber)
                            else -> Unit
                        }
                    } else {
                        when (val pst = playUpdateState) {
                            PlayStoreUpdateState.Checking -> {
                                Text(stringResource(R.string.update_checking_play), fontSize = 11.sp, color = colors.textSecondary)
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.cyan, trackColor = colors.cardSurface)
                            }
                            PlayStoreUpdateState.Available -> {
                                Text(stringResource(R.string.update_play_available), fontSize = 11.sp, color = colors.emerald, fontWeight = FontWeight.Medium)
                                Button(
                                    onClick = onStartPlayUpdate,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                    modifier = Modifier.fillMaxWidth().height(36.dp)
                                ) { Text(stringResource(R.string.update_download_btn), fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            }
                            is PlayStoreUpdateState.Downloading -> {
                                Text(stringResource(R.string.update_downloading_play, pst.progressPercent), fontSize = 11.sp, color = colors.textPrimary)
                                LinearProgressIndicator(progress = { pst.progressPercent / 100f }, modifier = Modifier.fillMaxWidth(), color = colors.emerald, trackColor = colors.cardSurface)
                            }
                            PlayStoreUpdateState.ReadyToRestart -> {
                                Text(stringResource(R.string.update_play_ready), fontSize = 11.sp, color = colors.emerald, fontWeight = FontWeight.Medium)
                                Button(
                                    onClick = onCompletePlayUpdate,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface),
                                    modifier = Modifier.fillMaxWidth().height(36.dp)
                                ) { Text(stringResource(R.string.update_restart_install), fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            }
                            is PlayStoreUpdateState.Unavailable -> {
                                Text(pst.message, fontSize = 11.sp, color = colors.amber, lineHeight = 15.sp)
                                ExternalLinkPill(
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    label = stringResource(R.string.update_open_play),
                                    onClick = { onOpenExternalUrl(AppConfig.PLAY_STORE_LISTING_URL) },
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
                onClick = onToggleClosedTesting
            )
            AnimatedVisibility(visible = closedTestingExpanded, enter = expandEnter, exit = expandExit) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.cardElevated.copy(alpha = 0.45f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExternalLinkPill(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.link_google_group), { onOpenExternalUrl(AppConfig.PLAY_CLOSED_TEST_GROUP_URL) }, Modifier.weight(1f))
                    ExternalLinkPill(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.link_opt_in_play), { onOpenExternalUrl(AppConfig.PLAY_CLOSED_TEST_OPT_IN_URL) }, Modifier.weight(1f))
                }
            }

            SettingsRowDivider()
            SettingsDisclosureRow(
                title = stringResource(R.string.settings_attr_title),
                subtitle = "OSM, CARTO, ADSB.lol, adsb.fi, OpenSky, NOAA METAR",
                onClick = onOpenAttributions
            )
            SettingsRowDivider()
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${stringResource(R.string.app_name)} v${BuildConfig.VERSION_NAME}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                        Text(stringResource(R.string.settings_source_available, AppConfig.LICENSE_NAME), fontSize = 11.sp, color = colors.textSecondary)
                    }
                    Surface(color = colors.cardElevated, shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, colors.cardBorder)) {
                        Text(stringResource(R.string.brand_polyform), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExternalLinkPill(Icons.Rounded.Code, stringResource(R.string.link_github_profile), { onOpenExternalUrl(AppConfig.APP_GITHUB_PROFILE_URL) }, Modifier.weight(1f))
                    ExternalLinkPill(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.link_github_repo), { onOpenExternalUrl(AppConfig.APP_REPO_URL) }, Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExternalLinkPill(Icons.Rounded.PrivacyTip, stringResource(R.string.link_privacy), { onOpenExternalUrl(AppConfig.PRIVACY_POLICY_URL) }, Modifier.weight(1f))
                    ExternalLinkPill(Icons.Rounded.Info, stringResource(R.string.link_license), { onOpenExternalUrl(AppConfig.LICENSE_URL) }, Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        SettingsCard {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.settings_future_projects), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = colors.textMuted)
                RoadmapRow(Icons.Rounded.Watch, stringResource(R.string.roadmap_wear_title), stringResource(R.string.roadmap_wear_sub), stringResource(R.string.badge_planned), null)
                HorizontalDivider(color = colors.cardBorder.copy(alpha = 0.7f))
                RoadmapRow(Icons.Rounded.Speed, stringResource(R.string.roadmap_speedtest_title), stringResource(R.string.roadmap_speedtest_sub), stringResource(R.string.badge_github)) {
                    onOpenExternalUrl(AppConfig.APP_GITHUB_PROFILE_URL)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        SettingsCard {
            SettingsDisclosureRow(
                title = stringResource(R.string.settings_faq_title),
                subtitle = stringResource(R.string.settings_faq_sub),
                onClick = onOpenFaq
            )
        }
    }
}
