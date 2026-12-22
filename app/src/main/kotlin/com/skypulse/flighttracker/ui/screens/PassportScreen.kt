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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.data.AirportDirectory
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.model.FlightClock
import com.skypulse.flighttracker.model.LayoverInfo
import com.skypulse.flighttracker.model.LayoverSeverity
import com.skypulse.flighttracker.model.PassportStats
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.theme.bouncyPress
import com.skypulse.flighttracker.ui.theme.rememberSkyPulseLayoutMetrics
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun PassportScreen(
    flights: List<Flight>,
    stats: PassportStats,
    useMetricUnits: Boolean,
    use24HourClock: Boolean = true,
    onSelectFlight: (String) -> Unit,
    onDeleteFlight: (String) -> Unit,
    onShareFlight: (Flight) -> Unit = {}
) {
    val colors = SkyPulseTheme.colors
    val layout = rememberSkyPulseLayoutMetrics()
    val haptic = LocalHapticFeedback.current
    var pendingDelete by remember { mutableStateOf<Flight?>(null) }

    val nowMs = remember(flights) { System.currentTimeMillis() }
    val orderedFlights = remember(flights, nowMs) {
        FlightClock.sortForPassport(flights, nowMs)
    }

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
    val visitedAirports = remember(orderedFlights, nowMs) {
        orderedFlights
            .filter { FlightClock.isLandedBeforeNow(it, nowMs) || it.isPast }
            .flatMap { listOf(it.origin.iata, it.destination.iata) }
            .distinct()
    }
    val nextUpcomingFlight = remember(orderedFlights, nowMs) {
        FlightClock.pickDefaultUpcomingFlight(orderedFlights, nowMs)
            ?.takeIf { !FlightClock.isLandedBeforeNow(it, nowMs) && !it.cancelled }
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
                start = if (layout.isTabletLandscape) 24.dp else 16.dp,
                end = if (layout.isTabletLandscape) 24.dp else 16.dp,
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

            if (layout.isTabletLandscape) {
                // Tablet Landscape: Hero Passport card + Stamps / Next Upcoming card side by side
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        PassportHeroCard(
                            stats = stats,
                            animatedDistanceKm = animatedDistanceKm,
                            animatedHours = animatedHours,
                            animatedOrbits = animatedOrbits,
                            useMetricUnits = useMetricUnits,
                            modifier = Modifier.weight(1.35f)
                        )
                        PassportSideSummaryCard(
                            visitedAirports = visitedAirports,
                            nextUpcomingFlight = nextUpcomingFlight,
                            use24HourClock = use24HourClock,
                            onSelectFlight = onSelectFlight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                // Portrait (Phone & Tablet Portrait): unchanged stacked Android look
                item {
                    PassportHeroCard(
                        stats = stats,
                        animatedDistanceKm = animatedDistanceKm,
                        animatedHours = animatedHours,
                        animatedOrbits = animatedOrbits,
                        useMetricUnits = useMetricUnits,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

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
                                AirportStampChip(code = code)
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
                        text = "FLIGHT LOGBOOK (${orderedFlights.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        color = colors.textSecondary
                    )
                    if (orderedFlights.isNotEmpty()) {
                        Text(
                            text = "HOLD TO EDIT OR SHARE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                            color = colors.textMuted
                        )
                    }
                }
            }

            if (layout.isTabletLandscape) {
                val columns = layout.passportColumns
                val rows = orderedFlights.chunked(columns)
                itemsIndexed(
                    items = rows,
                    key = { _, row -> row.joinToString("|") { it.id } }
                ) { rowIdx, rowFlights ->
                    val rowConnections = rowFlights.mapIndexedNotNull { colIdx, flight ->
                        val globalIdx = rowIdx * columns + colIdx
                        if (globalIdx > 0) FlightClock.layoverBetweenAdjacent(orderedFlights[globalIdx - 1], flight) else null
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = SkyPulseMotion.effectSpring(),
                                fadeOutSpec = SkyPulseMotion.effectSpring(),
                                placementSpec = SkyPulseMotion.spatialSpring()
                            ),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (rowConnections.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                            ) {
                                rowConnections.forEach { layover ->
                                    PassportLayoverChip(layover = layover)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowFlights.forEach { flight ->
                                PassportFlightCard(
                                    flight = flight,
                                    nowMs = nowMs,
                                    useMetricUnits = useMetricUnits,
                                    compact = true,
                                    onClick = { onSelectFlight(flight.id) },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onShareFlight(flight)
                                    },
                                    onDeleteClick = { pendingDelete = flight },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowFlights.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(orderedFlights, key = { _, f -> f.id }) { index, flight ->
                    val layover = if (index > 0) {
                        FlightClock.layoverBetweenAdjacent(orderedFlights[index - 1], flight)
                    } else null
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = SkyPulseMotion.effectSpring(),
                                fadeOutSpec = SkyPulseMotion.effectSpring(),
                                placementSpec = SkyPulseMotion.spatialSpring()
                            ),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (layover != null) {
                            PassportLayoverChip(
                                layover = layover,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                        }
                        PassportFlightCard(
                            flight = flight,
                            nowMs = nowMs,
                            useMetricUnits = useMetricUnits,
                            compact = false,
                            onClick = { onSelectFlight(flight.id) },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onShareFlight(flight)
                            },
                            onDeleteClick = { pendingDelete = flight },
                            modifier = Modifier.fillMaxWidth()
                        )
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
private fun PassportHeroCard(
    stats: PassportStats,
    animatedDistanceKm: Float,
    animatedHours: Float,
    animatedOrbits: Float,
    useMetricUnits: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PassportSideSummaryCard(
    visitedAirports: List<String>,
    nextUpcomingFlight: Flight?,
    use24HourClock: Boolean = true,
    onSelectFlight: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Surface(
        color = colors.cardSurface,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (nextUpcomingFlight != null) {
                val interaction = remember { MutableInteractionSource() }
                Text(
                    text = "NEXT UPCOMING FLIGHT",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = colors.cyan
                )
                Surface(
                    onClick = { onSelectFlight(nextUpcomingFlight.id) },
                    interactionSource = interaction,
                    color = colors.cardElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.cyan.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyPress(interaction, pressedScale = 0.98f)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${nextUpcomingFlight.origin.iata} → ${nextUpcomingFlight.destination.iata}",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = nextUpcomingFlight.flightNumber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.cyan
                            )
                        }
                        Text(
                            text = "${nextUpcomingFlight.flightDate} • Dep ${nextUpcomingFlight.formatDepartureTime(use24HourClock)}",
                            fontSize = 12.sp,
                            color = colors.textSecondary
                        )
                        Text(
                            text = nextUpcomingFlight.formattedTimeRemaining,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.emerald
                        )
                    }
                }
            }

            Text(
                text = "AIRPORT STAMPS (${visitedAirports.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                color = colors.textSecondary
            )
            if (visitedAirports.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visitedAirports.forEach { code ->
                        AirportStampChip(code = code)
                    }
                }
            } else {
                Text(
                    text = "Stamps unlock automatically once your flights land.",
                    fontSize = 12.sp,
                    color = colors.textMuted
                )
            }
        }
    }
}

@Composable
private fun PassportLayoverChip(
    layover: LayoverInfo,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val (bg, fg, border) = when (layover.severity) {
        LayoverSeverity.MISSED -> Triple(colors.rose.copy(alpha = 0.14f), colors.rose, colors.rose.copy(alpha = 0.42f))
        LayoverSeverity.TIGHT -> Triple(colors.amberDim, colors.amber, colors.amber.copy(alpha = 0.42f))
        LayoverSeverity.NORMAL -> Triple(colors.cardElevated, colors.textSecondary, colors.cardBorder)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.75.dp, border),
        modifier = modifier
    ) {
        Text(
            text = layover.label,
            style = TextStyle(fontFeatureSettings = "tnum"),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun AirportStampChip(code: String) {
    val colors = SkyPulseTheme.colors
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PassportFlightCard(
    flight: Flight,
    nowMs: Long,
    useMetricUnits: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val km = AirportDirectory.distanceKm(flight.origin, flight.destination)
    val distText = if (useMetricUnits) "${km.toInt()} km" else "${(km * 0.621371).toInt()} mi"
    val tag = FlightClock.passportTagFor(flight, nowMs)
    val rowInteraction = remember { MutableInteractionSource() }

    val (tagBg, tagFg) = when (tag.kind) {
        FlightClock.PassportTagKind.LANDED -> colors.emeraldDim to colors.emerald
        FlightClock.PassportTagKind.LIVE -> colors.amberDim to colors.amber
        FlightClock.PassportTagKind.CANCELLED -> colors.rose.copy(alpha = 0.16f) to colors.rose
        FlightClock.PassportTagKind.UPCOMING -> colors.cyanDim to colors.cyan
    }

    Surface(
        color = colors.cardSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
            .bouncyPress(rowInteraction, pressedScale = 0.98f)
            .combinedClickable(
                interactionSource = rowInteraction,
                indication = null,
                onClickLabel = "Open flight",
                onLongClickLabel = "Trip actions",
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 14.dp else 16.dp, vertical = if (compact) 12.dp else 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${flight.origin.iata} → ${flight.destination.iata}",
                        fontSize = if (compact) 16.sp else 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 1
                    )
                    Surface(
                        color = colors.cardElevated,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = flight.flightNumber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = tagBg,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.6.dp, tagFg.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = tag.label,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp,
                            color = tagFg,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${flight.airlineName} • ${flight.flightDate} • $distText",
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val detail = buildString {
                    if (flight.aircraftType.isNotBlank()) append("${flight.aircraftType} • ")
                    append(flight.sourceNote)
                }
                Text(
                    text = detail,
                    fontSize = 11.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete ${flight.flightNumber}",
                    tint = colors.textMuted
                )
            }
        }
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
