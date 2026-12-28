package com.skypulse.flighttracker.feature.settings.sections

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.design.controls.skyPulseTextFieldColors
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme

@Composable
internal fun PowerUserSettingsSection(
    settings: AppSettings,
    selectedFlight: Flight?,
    activeLiveFlight: Flight?,
    isSimulating: Boolean,
    isSamsung: Boolean,
    supportsPromoted: Boolean,
    demoFlightCount: Int,
    powerUserExpanded: Boolean,
    expandEnter: EnterTransition,
    expandExit: ExitTransition,
    onToggleExpanded: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onSaveSecondaryAirLabsKey: (String) -> Unit,
    onClearSecondaryAirLabsKey: () -> Unit,
    onPinNowBar: (Flight) -> Unit,
    onSimulateLive: (Flight) -> Unit,
    onStopLive: () -> Unit,
    onResetDemo: () -> Unit,
    onDeleteDemo: () -> Unit,
    onClearTelemetryCaches: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val colors = SkyPulseTheme.colors
    var secondaryAirLabsKeyDraft by remember(settings.secondaryAirLabsApiKey) { mutableStateOf(settings.secondaryAirLabsApiKey) }
    var showSecondaryAirLabsKey by remember { mutableStateOf(false) }
    var oagKeyDraft by remember(settings.oagApiKey) { mutableStateOf(settings.oagApiKey) }
    var showOagKey by remember { mutableStateOf(false) }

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
                onClick = onToggleExpanded
            )

            AnimatedVisibility(visible = powerUserExpanded, enter = expandEnter, exit = expandExit) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    SettingsRowDivider()

                    // 1. Secondary AirLabs Key (Auto-Failover)
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Secondary AirLabs Key (Auto-Failover)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                Text(
                                    "Backup free AirLabs key (+1,000 req/mo) used automatically if your primary key hits quota.",
                                    fontSize = 11.sp, color = colors.textSecondary, lineHeight = 14.sp
                                )
                            }
                            if (hasSecondaryKey) {
                                Surface(color = colors.emerald.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                                    Text("Connected", color = colors.emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                        }
                        OutlinedTextField(
                            value = secondaryAirLabsKeyDraft,
                            onValueChange = { secondaryAirLabsKeyDraft = it },
                            placeholder = { Text("Backup AirLabs API Key", fontSize = 12.sp, color = colors.textMuted) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                            visualTransformation = if (showSecondaryAirLabsKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showSecondaryAirLabsKey = !showSecondaryAirLabsKey }) {
                                    Icon(
                                        imageVector = if (showSecondaryAirLabsKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp)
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
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("OAG Flight Info API", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                                Text(
                                    "1,000 free calls/mo · Used first for tomorrow & future dates, then falls back to AirLabs.",
                                    fontSize = 11.sp, color = colors.textSecondary, lineHeight = 14.sp
                                )
                            }
                            if (hasOagKey) {
                                Surface(color = colors.emerald.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                                    Text("Connected", color = colors.emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                }
                            }
                        }
                        Button(
                            onClick = { onOpenExternalUrl("https://developers.oag.com/") },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.cyan.copy(alpha = 0.16f), contentColor = colors.cyan),
                            modifier = Modifier.fillMaxWidth().height(36.dp)
                        ) {
                            Text("Sign Up / Login on OAG Portal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(5.dp))
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                        OutlinedTextField(
                            value = oagKeyDraft,
                            onValueChange = { oagKeyDraft = it },
                            placeholder = { Text("OAG Subscription-Key", fontSize = 12.sp, color = colors.textMuted) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
                            visualTransformation = if (showOagKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showOagKey = !showOagKey }) {
                                    Icon(
                                        imageVector = if (showOagKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            colors = skyPulseTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactSettingsPillButton(
                                label = if (hasOagKey) "Update Key" else "Save Key",
                                onClick = { onUpdateSettings(settings.copy(oagApiKey = oagKeyDraft.trim())) },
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

                    // 3. Preview & Demo Tools
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Preview & Demo Tools", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.textPrimary)
                        Text("Adds upcoming + 2024–2026 history to preview Passport & live tracking", fontSize = 11.sp, color = colors.textSecondary, lineHeight = 14.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            val pinInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = { if (isLive && !isSimulating) onStopLive() else selectedFlight?.let(onPinNowBar) },
                                enabled = isLive || selectedFlight != null,
                                interactionSource = pinInteraction,
                                color = if (isLive && !isSimulating) colors.inverseSurface else colors.cardElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier.weight(1f).height(36.dp).bouncyPress(pinInteraction, pressedScale = 0.95f)
                            ) {
                                Row(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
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
                                        fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                        color = if (isLive && !isSimulating) colors.inverseOnSurface else colors.textPrimary,
                                        maxLines = 1, softWrap = false
                                    )
                                }
                            }

                            val simInteraction = remember { MutableInteractionSource() }
                            Surface(
                                onClick = { if (isSimulating) onStopLive() else selectedFlight?.let(onSimulateLive) },
                                enabled = isSimulating || selectedFlight != null,
                                interactionSource = simInteraction,
                                color = if (isSimulating) colors.inverseSurface else colors.cardElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, colors.cardBorder),
                                modifier = Modifier.weight(1f).height(36.dp).bouncyPress(simInteraction, pressedScale = 0.95f)
                            ) {
                                Row(modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (isSimulating) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = if (isSimulating) colors.inverseOnSurface else colors.textPrimary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isSimulating) stringResource(R.string.btn_stop_sim) else stringResource(R.string.btn_sim_live),
                                        fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                        color = if (isSimulating) colors.inverseOnSurface else colors.textPrimary,
                                        maxLines = 1, softWrap = false
                                    )
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactSettingsPillButton(label = "Load Sample Flights", onClick = onResetDemo, modifier = Modifier.weight(1f))
                            CompactSettingsPillButton(
                                label = if (demoFlightCount > 0) "Delete Samples ($demoFlightCount)" else "Delete Samples",
                                onClick = onDeleteDemo, modifier = Modifier.weight(1f)
                            )
                        }
                        if (demoFlightCount > 0) {
                            Text(
                                text = "Remove $demoFlightCount sample flight${if (demoFlightCount == 1) "" else "s"} · Keeps your real flights safe",
                                fontSize = 10.sp, color = colors.textMuted
                            )
                        }
                    }

                    SettingsRowDivider()
                    SettingsDisclosureRow(
                        title = "Clear Route & Weather Cache",
                        subtitle = "Force fresh schedule & METAR lookups without deleting flights",
                        onClick = onClearTelemetryCaches
                    )
                    SettingsRowDivider()
                    SettingsDisclosureRow(
                        title = "Hide Power-User Tools",
                        subtitle = "Keeps any saved keys intact until cleared",
                        onClick = { onUpdateSettings(settings.copy(powerUserMode = false)) }
                    )
                }
            }
        }
    }
}
