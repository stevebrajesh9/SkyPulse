package com.skypulse.flighttracker.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.data.AirportDirectory
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.PassportStats
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.theme.bouncyPress
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun PassportScreen(
    flights: List<Flight>,
    stats: PassportStats,
    useMetricUnits: Boolean,
    onSelectFlight: (String) -> Unit,
    onDeleteFlight: (String) -> Unit,
    onShareFlight: (Flight) -> Unit = {}
) {
    val colors = SkyPulseTheme.colors
    val haptic = LocalHapticFeedback.current
    var pendingDelete by remember { mutableStateOf<Flight?>(null) }

    val animatedDistanceKm by animateFloatAsState(
        targetValue = stats.totalDistanceKm.toFloat(),
        animationSpec = SkyPulseMotion.gentleSpring(),
        label = "passport_dist"
    )
    val animatedHours by animateFloatAsState(
        targetValue = stats.totalHours.toFloat(),
        animationSpec = SkyPulseMotion.gentleSpring(),
        label = "passport_hours"
    )
    val animatedOrbits by animateFloatAsState(
        targetValue = stats.earthOrbits.toFloat(),
        animationSpec = SkyPulseMotion.gentleSpring(),
        label = "passport_orbits"
    )

    val listState = rememberLazyListState()
    val visitedAirports = remember(flights) {
        flights
            .filter { it.isPast }
            .flatMap { listOf(it.origin.iata, it.destination.iata) }
            .distinct()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 14.dp,
            bottom = 112.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Flight Passport",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Text(
                text = if (stats.upcomingFlights > 0) {
                    "Completed flights lifetime logbook • ${stats.upcomingFlights} upcoming not yet counted"
                } else {
                    "Your personal aviation logbook & lifetime telemetry"
                },
                fontSize = 13.sp,
                color = colors.textSecondary
            )
        }

        // Hero Passport Booklet Card (completed flights only)
        item {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(brush = Brush.linearGradient(colors = colors.passportGradient))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Public,
                                    contentDescription = null,
                                    tint = colors.emerald,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "SKYPULSE PASSPORT",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.6.sp,
                                    color = colors.emerald
                                )
                            }
                            Text(
                                text = String.format(Locale.US, "%.2fx EARTH", animatedOrbits),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.cyan
                            )
                        }

                        val distValue = if (useMetricUnits) {
                            String.format(Locale.US, "%,.0f km", animatedDistanceKm)
                        } else {
                            String.format(Locale.US, "%,.0f mi", animatedDistanceKm * 0.621371f)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            BigStat("DISTANCE", distValue, colors.emerald)
                            BigStat(
                                "TIME IN AIR",
                                String.format(Locale.US, "%.1f hrs", animatedHours),
                                colors.cyan
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MiniStat("FLOWN", "${stats.totalFlights}")
                            MiniStat("AIRPORTS", "${stats.uniqueAirports}")
                            MiniStat("AIRLINES", "${stats.uniqueAirlines}")
                            MiniStat("COUNTRIES", "${stats.uniqueCountries}")
                        }

                        Surface(
                            color = if (colors.isDark) colors.canvas.copy(alpha = 0.45f) else colors.cardElevated,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("LONGEST ROUTE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                                Text(stats.longestRouteLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.violet)
                            }
                        }
                    }
                }
            }
        }

        // Airport Stamps (visited airports from completed flights)
        if (visitedAirports.isNotEmpty()) {
            item {
                Text(
                    text = "AIRPORT STAMPS",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visitedAirports.forEach { code ->
                        Surface(
                            color = colors.cardElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = code,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.emerald,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FLIGHT LOGBOOK (${flights.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = colors.textSecondary
                )
                if (flights.isNotEmpty()) {
                    Text(
                        text = "HOLD TO SHARE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        color = colors.textMuted
                    )
                }
            }
        }

        items(flights, key = { it.id }) { flight ->
            val km = AirportDirectory.distanceKm(flight.origin, flight.destination)
            val distText = if (useMetricUnits) "${km.toInt()} km" else "${(km * 0.621371).toInt()} mi"
            val rowInteraction = remember { MutableInteractionSource() }

            Surface(
                color = colors.cardSurface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .animateItem(
                        fadeInSpec = SkyPulseMotion.effectSpring(),
                        fadeOutSpec = SkyPulseMotion.effectSpring(),
                        placementSpec = SkyPulseMotion.spatialSpring()
                    )
                    .fillMaxWidth()
                    .bouncyPress(rowInteraction, pressedScale = 0.98f)
                    .combinedClickable(
                        interactionSource = rowInteraction,
                        indication = null,
                        onClickLabel = "Open flight",
                        onLongClickLabel = "Share flight",
                        onClick = { onSelectFlight(flight.id) },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onShareFlight(flight)
                        }
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${flight.origin.iata} → ${flight.destination.iata}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                color = if (flight.isPast) colors.emeraldDim else colors.cardElevated,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = flight.flightNumber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (flight.isPast) colors.emerald else colors.cyan,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            if (!flight.isPast) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "UPCOMING",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.cyan
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "${flight.airlineName} • ${flight.flightDate} • $distText",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                        val detail = buildString {
                            if (flight.aircraftType.isNotBlank()) append("${flight.aircraftType} • ")
                            append(flight.sourceNote)
                        }
                        Text(
                            text = detail,
                            fontSize = 11.sp,
                            color = colors.textMuted
                        )
                    }

                    IconButton(onClick = { pendingDelete = flight }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${flight.flightNumber}",
                            tint = colors.textMuted
                        )
                    }
                }
            }
        }
    }

        // Smooth top fade gradient under status bar so scrolled content dissolves softly
        val topFadeAlpha by animateFloatAsState(
            targetValue = if (listState.firstVisibleItemIndex > 0) 1f else (listState.firstVisibleItemScrollOffset / 90f).coerceIn(0f, 1f),
            animationSpec = SkyPulseMotion.effectSpring(),
            label = "passport_top_fade"
        )
        if (topFadeAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.canvas.copy(alpha = 0.96f * topFadeAlpha),
                                colors.canvas.copy(alpha = 0.60f * topFadeAlpha),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.sheetBackground,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("Remove ${target.flightNumber}?") },
            text = {
                Text("Remove ${target.origin.iata} → ${target.destination.iata} (${target.flightDate}) from your logbook? You can undo right after.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteFlight(target.id)
                    }
                ) {
                    Text("Remove", color = colors.rose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun BigStat(label: String, value: String, color: Color) {
    val colors = SkyPulseTheme.colors
    Column {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = colors.textSecondary)
        Text(value, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    val colors = SkyPulseTheme.colors
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
        Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = colors.textSecondary)
    }
}
