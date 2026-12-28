package com.skypulse.flighttracker.feature.settings.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.DataProviderMode
import com.skypulse.flighttracker.ui.design.controls.skyPulseTextFieldColors
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

@Composable
internal fun AirLabsSettingsSection(
    settings: AppSettings,
    airLabsExpanded: Boolean,
    isRefreshingQuota: Boolean,
    expandEnter: EnterTransition,
    expandExit: ExitTransition,
    onToggleExpanded: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onOpenAirLabsAuth: () -> Unit,
    onRefreshQuota: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val colors = SkyPulseTheme.colors
    var apiKeyDraft by remember(settings.apiKey) { mutableStateOf(settings.apiKey) }
    var showApiKey by remember { mutableStateOf(false) }

    SettingsSectionBlock(stringResource(R.string.settings_section_airlabs)) {
        val hasKey = settings.apiKey.isNotBlank()
        val currentMonth = remember { YearMonth.from(Instant.now().atZone(ZoneOffset.UTC)).toString() }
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
                    onClick = onToggleExpanded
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
                    onClick = onToggleExpanded
                )
            }

            AnimatedVisibility(visible = airLabsExpanded, enter = expandEnter, exit = expandExit) {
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
                        modifier = Modifier.fillMaxWidth().height(36.dp)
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
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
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
                                    onUpdateSettings(settings.copy(apiKey = "", providerMode = DataProviderMode.OPENSKY))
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
                            onClick = { onOpenExternalUrl("https://airlabs.co") },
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
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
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
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)),
                            color = if (usageFraction > 0.85f) colors.amber else colors.cyan,
                            trackColor = colors.cardElevated
                        )
                    }
                }
            }
        }
    }
}
