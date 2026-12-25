package com.skypulse.flighttracker.feature.widget.config

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.design.theme.enableSkyPulseEdgeToEdge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.skypulse.flighttracker.feature.widget.receivers.SkyPulseFlightWidget
import com.skypulse.flighttracker.feature.widget.theme.SkyPulseWidgetPreferences
import com.skypulse.flighttracker.feature.widget.theme.WidgetFormFactor
import com.skypulse.flighttracker.feature.widget.theme.WidgetPalette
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
            text = if (previewFlight.isSample) "Sample preview · updates automatically with your tracked flights"
            else "Live preview using your next tracked flight",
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
                text = if (isSaving) "Saving…" else "Save Widget",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
internal fun WidgetLivePreviewCard(
    snapshot: PreviewFlightSnapshot,
    palette: WidgetPalette,
    formFactor: WidgetFormFactor
) {
    val bg = Color(palette.backgroundArgb)
    val elevated = Color(palette.surfaceElevatedArgb)
    val border = Color(palette.borderArgb)
    val primary = Color(palette.primaryTextArgb)
    val secondary = Color(palette.secondaryTextArgb)
    val muted = Color(palette.mutedTextArgb)
    val pillBg = Color(palette.pillBgArgb)
    val statusColor = Color(WidgetThemeResolver.resolveStatusColorArgb(palette, snapshot.status, snapshot.isOnTime))
    val trackRemaining = Color(palette.trackRemainingArgb)
    val progress = (snapshot.progressPercent / 100f).coerceIn(0.05f, 0.95f)
    val corner = formFactor.cornerRadiusDp.dp

    when (formFactor) {
        WidgetFormFactor.SIZE_2X1 -> {
            Surface(
                color = bg,
                shape = RoundedCornerShape(percent = 50),
                border = BorderStroke(1.dp, border),
                modifier = Modifier
                    .width(184.dp)
                    .height(78.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(snapshot.flightNumber, color = secondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.weight(1f))
                        Text(snapshot.shortStatus, color = statusColor, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Spacer(Modifier.height(1.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(snapshot.originIata, color = primary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.width(7.dp))
                        PreviewTrack(progress = progress, statusColor = statusColor, remainingColor = trackRemaining, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(7.dp))
                        Text(snapshot.destIata, color = primary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = snapshot.pillSubline,
                        color = secondary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
        WidgetFormFactor.SIZE_2X2 -> {
            Surface(
                color = bg,
                shape = RoundedCornerShape(corner),
                border = BorderStroke(1.dp, border),
                modifier = Modifier
                    .size(176.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(pillBg)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(snapshot.flightNumber, color = primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.weight(1f))
                        Text(snapshot.shortStatus, color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(snapshot.originIata, color = primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text(snapshot.destIata, color = primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(6.dp))
                        PreviewTrack(progress = progress, statusColor = statusColor, remainingColor = trackRemaining, modifier = Modifier.fillMaxWidth())
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(snapshot.depTime, color = secondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (snapshot.gate != "—") "Gate ${snapshot.gate}" else snapshot.arrTime,
                            color = muted,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
        WidgetFormFactor.SIZE_4X2, WidgetFormFactor.SIZE_4X3 -> {
            val isExpanded = formFactor == WidgetFormFactor.SIZE_4X3
            Surface(
                color = bg,
                shape = RoundedCornerShape(corner),
                border = BorderStroke(1.dp, border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(pillBg)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(snapshot.flightNumber, color = primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(snapshot.statusLabel, color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(snapshot.countdown, color = secondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                snapshot.originIata,
                                color = primary,
                                fontSize = if (isExpanded) 26.sp else 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(snapshot.depTime, color = secondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.width(12.dp))
                        PreviewTrack(progress = progress, statusColor = statusColor, remainingColor = trackRemaining, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                snapshot.destIata,
                                color = primary,
                                fontSize = if (isExpanded) 26.sp else 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(snapshot.arrTime, color = secondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    if (isExpanded) {
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(snapshot.originCity, color = muted, fontSize = 10.sp)
                            Spacer(Modifier.weight(1f))
                            Text(snapshot.duration, color = secondary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.weight(1f))
                            Text(snapshot.destCity, color = muted, fontSize = 10.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(border))
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.widget_meta_terminal), color = muted, fontSize = 9.sp)
                                Text(snapshot.terminal, color = primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.widget_meta_gate), color = muted, fontSize = 9.sp)
                                Text(snapshot.gate, color = primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snapshot.seatOrBeltLabel, color = muted, fontSize = 9.sp)
                                Text(snapshot.seatOrBeltValue, color = primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(elevated)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(snapshot.bottomLeft, color = primary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        Text(snapshot.bottomRight, color = muted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PreviewTrack(
    progress: Float,
    statusColor: Color,
    remainingColor: Color,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .weight(progress)
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(statusColor)
        )
        Icon(
            imageVector = Icons.Rounded.Flight,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier
                .size(16.dp)
                .rotate(90f)
        )
        Box(
            modifier = Modifier
                .weight(1f - progress)
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(remainingColor)
        )
    }
}

@Composable
internal fun ThemeOptionCard(
    theme: WidgetTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Surface(
        color = if (selected) colors.cardElevated else colors.cardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) colors.textPrimary else colors.cardBorder
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .border(1.dp, colors.cardBorder, CircleShape)
                    .background(
                        when (theme) {
                            WidgetTheme.TRANSPARENT -> Color(0x883A4150)
                            WidgetTheme.BLACK -> Color(0xFF0A0A0C)
                            WidgetTheme.WHITE -> Color(0xFFFFFFFF)
                            WidgetTheme.RED_DOT -> Color(0xFF000000)
                            WidgetTheme.SYSTEM -> Color(0xFF7B818E)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when (theme) {
                    WidgetTheme.SYSTEM -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFF0A0A0C)))
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFFFFFFFF)))
                        }
                    }
                    WidgetTheme.RED_DOT -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFF000000)))
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFFD71921)))
                        }
                    }
                    WidgetTheme.TRANSPARENT -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0x664A5568)))
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0x88CBD5E1)))
                        }
                    }
                    else -> Unit
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (theme == WidgetTheme.WHITE) Color(0xFF0A0A0C) else Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = when (theme) {
                    WidgetTheme.TRANSPARENT -> "Glass"
                    WidgetTheme.BLACK -> "Black"
                    WidgetTheme.WHITE -> "White"
                    WidgetTheme.RED_DOT -> "REDdOt"
                    WidgetTheme.SYSTEM -> "System"
                },
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
            Text(
                text = when (theme) {
                    WidgetTheme.TRANSPARENT -> "Frosted"
                    WidgetTheme.BLACK -> "#0A0A0C"
                    WidgetTheme.WHITE -> "#FFFFFF"
                    WidgetTheme.RED_DOT -> "#D71921"
                    WidgetTheme.SYSTEM -> "Auto"
                },
                color = colors.textMuted,
                fontSize = 9.sp,
                maxLines = 1
            )
        }
    }
}
