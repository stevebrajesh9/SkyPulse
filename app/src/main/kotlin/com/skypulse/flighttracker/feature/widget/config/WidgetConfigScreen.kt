package com.skypulse.flighttracker.feature.widget.config

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.skypulse.flighttracker.feature.widget.receivers.SkyPulseFlightWidget
import com.skypulse.flighttracker.feature.widget.theme.SkyPulseWidgetPreferences
import com.skypulse.flighttracker.feature.widget.theme.WidgetFormFactor
import com.skypulse.flighttracker.feature.widget.theme.WidgetTheme
import com.skypulse.flighttracker.feature.widget.theme.WidgetThemeResolver

internal data class PreviewFlightSnapshot(
    val flightNumber: String,
    val statusLabel: String,
    val shortStatus: String,
    val pillSubline: String,
    val isOnTime: Boolean,
    val status: FlightStatus,
    val countdown: String,
    val originIata: String,
    val destIata: String,
    val originCity: String,
    val destCity: String,
    val depTime: String,
    val arrTime: String,
    val duration: String,
    val terminal: String,
    val gate: String,
    val seatOrBeltLabel: String,
    val seatOrBeltValue: String,
    val progressPercent: Int,
    val bottomLeft: String,
    val bottomRight: String,
    val isSample: Boolean
)

/**
 * Widget configuration & reconfiguration screen: live miniature preview of the selected
 * form factor over a wallpaper-like backdrop, 5 theme swatches (Glass / Black / White /
 * REDdOt / System), and the save action. Rendering lives in `WidgetPreviewCards.kt`.
 */
@Composable
internal fun WidgetConfigScreen(
    appWidgetId: Int,
    formFactor: WidgetFormFactor,
    onCancel: () -> Unit,
    onSave: (WidgetTheme) -> Unit
) {
    val colors = SkyPulseTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val systemIsDark = isSystemInDarkTheme()

    var selectedTheme by remember { mutableStateOf(WidgetTheme.TRANSPARENT) }
    var isSaving by remember { mutableStateOf(false) }
    var previewFlight by remember {
        mutableStateOf(
            PreviewFlightSnapshot(
                flightNumber = "EK 569",
                statusLabel = "IN FLIGHT",
                shortStatus = "2h14m",
                pillSubline = "Arr 07:05 DXB · 38k ft",
                isOnTime = true,
                status = FlightStatus.IN_FLIGHT,
                countdown = "2h 14m left",
                originIata = "BLR",
                destIata = "DXB",
                originCity = "Bengaluru",
                destCity = "Dubai",
                depTime = "04:30",
                arrTime = "07:05",
                duration = "4h 05m",
                terminal = "T2",
                gate = "B14",
                seatOrBeltLabel = "SEAT",
                seatOrBeltValue = "14A",
                progressPercent = 58,
                bottomLeft = "T2 · Gate B14",
                bottomRight = "B777-300ER",
                isSample = true
            )
        )
    }

    LaunchedEffect(appWidgetId) {
        withContext(Dispatchers.IO) {
            val manager = GlanceAppWidgetManager(context)
            val savedTheme = runCatching {
                val glanceId = manager.getGlanceIdBy(appWidgetId)
                val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                WidgetThemeResolver.fromStorageKey(prefs[SkyPulseWidgetPreferences.THEME_KEY])
            }.getOrDefault(WidgetTheme.TRANSPARENT)

            val realFlight: Flight? = SkyPulseFlightWidget.loadNextFlight(context)
            withContext(Dispatchers.Main) {
                selectedTheme = savedTheme
                if (realFlight != null) {
                    previewFlight = PreviewFlightSnapshot(
                        flightNumber = realFlight.flightNumber,
                        statusLabel = when {
                            realFlight.status == FlightStatus.CANCELLED -> "CANCELLED"
                            !realFlight.isOnTime && realFlight.delayMinutes > 0 -> "+${realFlight.delayMinutes}M DELAY"
                            realFlight.status == FlightStatus.BOARDING -> "BOARDING"
                            realFlight.status == FlightStatus.LANDED -> "LANDED"
                            realFlight.status == FlightStatus.IN_FLIGHT || realFlight.status == FlightStatus.APPROACH -> "IN FLIGHT"
                            else -> "ON TIME"
                        },
                        shortStatus = WidgetThemeResolver.compact2x1StatusBadge(realFlight),
                        pillSubline = WidgetThemeResolver.buildCompact2x1Subline(realFlight),
                        isOnTime = realFlight.isOnTime,
                        status = realFlight.status,
                        countdown = realFlight.formattedTimeRemaining,
                        originIata = realFlight.origin.iata,
                        destIata = realFlight.destination.iata,
                        originCity = realFlight.origin.city.ifBlank { realFlight.origin.name },
                        destCity = realFlight.destination.city.ifBlank { realFlight.destination.name },
                        depTime = realFlight.departureTime,
                        arrTime = realFlight.arrivalTime,
                        duration = realFlight.formattedDuration,
                        terminal = realFlight.shortTerminal,
                        gate = realFlight.gate.ifBlank { "—" },
                        seatOrBeltLabel = if (realFlight.baggageBelt.isNotBlank()) "BELT" else "SEAT",
                        seatOrBeltValue = realFlight.baggageBelt.ifBlank { realFlight.seat.ifBlank { "—" } },
                        progressPercent = realFlight.progressPercent.coerceIn(0, 100),
                        bottomLeft = listOfNotNull(
                            realFlight.shortTerminal.takeIf { it != "—" },
                            realFlight.gate.takeIf { it.isNotBlank() }?.let { "Gate $it" }
                        ).joinToString(" · ").ifBlank { realFlight.flightDate },
                        bottomRight = realFlight.displayAircraftLabel.ifBlank { realFlight.flightDate },
                        isSample = false
                    )
                }
            }
        }
    }

    val previewPalette = WidgetThemeResolver.resolvePalette(selectedTheme, systemIsDark)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.widget_config_title),
                    color = colors.textPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.widget_config_subtitle, formFactor.label),
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }
            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                    tint = colors.textSecondary
                )
            }
        }

        Spacer(Modifier.height(22.dp))

        // Subtle wallpaper-like gradient backdrop so Transparent glass preview clearly demonstrates translucency
        val backdropBrush = if (selectedTheme == WidgetTheme.TRANSPARENT) {
            if (systemIsDark) {
                Brush.linearGradient(
                    colors = listOf(Color(0xFF1A2238), Color(0xFF2B1E38), Color(0xFF11262D))
                )
            } else {
                Brush.linearGradient(
                    colors = listOf(Color(0xFFB7C7E3), Color(0xFFD7CCE3), Color(0xFFBFD7D6))
                )
            }
        } else {
            val solid = if (previewPalette.isDark) Color(0xFF18181C) else Color(0xFFE7EAF0)
            Brush.linearGradient(colors = listOf(solid, solid))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(backdropBrush)
                .border(1.dp, colors.cardBorder, RoundedCornerShape(28.dp))
                .padding(horizontal = 20.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            WidgetLivePreviewCard(
                snapshot = previewFlight,
                palette = previewPalette,
                formFactor = formFactor
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(
                if (previewFlight.isSample) R.string.widget_config_preview_sample
                else R.string.widget_config_preview_live
            ),
            color = colors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Spacer(Modifier.height(22.dp))

        Text(
            text = stringResource(R.string.widget_config_style),
            color = colors.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Spacer(Modifier.height(10.dp))

        // 5 theme swatches: Glass, Black, White, REDdOt, System
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WidgetTheme.entries.forEach { option ->
                val selected = option == selectedTheme
                ThemeOptionCard(
                    theme = option,
                    selected = selected,
                    onClick = { selectedTheme = option },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.weight(1f))

        Button(
            onClick = {
                if (!isSaving) {
                    isSaving = true
                    scope.launch { onSave(selectedTheme) }
                }
            },
            enabled = !isSaving,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.inverseSurface,
                contentColor = colors.inverseOnSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = stringResource(if (isSaving) R.string.widget_config_saving else R.string.widget_config_save),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}