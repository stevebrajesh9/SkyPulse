package com.skypulse.flighttracker.feature.passport.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.PassportStats
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.design.theme.rememberSkyPulseLayoutMetrics
import com.skypulse.flighttracker.feature.passport.stats.PassportBreakdown
import com.skypulse.flighttracker.feature.passport.stats.PassportBreakdownSection
import com.skypulse.flighttracker.feature.passport.stats.PassportFilter
import com.skypulse.flighttracker.feature.passport.stats.PassportFilterStats
import com.skypulse.flighttracker.feature.passport.stats.PassportFilterStrip
import com.skypulse.flighttracker.feature.passport.stats.PassportHeroCard
import com.skypulse.flighttracker.feature.passport.stats.PassportSideSummaryCard
import com.skypulse.flighttracker.ui.design.sheets.AppleSheetOverlay
import com.skypulse.flighttracker.ui.design.controls.SheetHeader

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun PassportScreen(
    flights: List<Flight>,
    stats: PassportStats,
    useMetricUnits: Boolean,
    use24HourClock: Boolean = true,
    onSelectFlight: (String) -> Unit,
    onDeleteFlight: (String) -> Unit,
    onShareFlight: (Flight) -> Unit = {},
    externalFilter: PassportFilter? = null,
    onExternalFilterChange: ((PassportFilter) -> Unit)? = null,
    onOpenStatsSheet: ((PassportStats, PassportBreakdown, Boolean) -> Unit)? = null
) {
    val colors = SkyPulseTheme.colors
    val layout = rememberSkyPulseLayoutMetrics()
    val haptic = LocalHapticFeedback.current
    var pendingDelete by remember { mutableStateOf<Flight?>(null) }
    var showStatsSheet by remember { mutableStateOf(false) }

    val nowMs = remember(flights) { System.currentTimeMillis() }
    val allCompletedFlights = remember(flights, nowMs) {
        flights.filter { (FlightClock.isLandedBeforeNow(it, nowMs) || it.isPast) && !it.cancelled }
    }
    var localFilter by remember { mutableStateOf(PassportFilter()) }
    val activeFilter = externalFilter ?: localFilter
    val updateFilter: (PassportFilter) -> Unit = { next ->
        if (onExternalFilterChange != null) onExternalFilterChange(next) else localFilter = next
    }
    val availableYears = remember(allCompletedFlights) { PassportFilterStats.availableYears(allCompletedFlights) }
    val availableAirlines = remember(allCompletedFlights) { PassportFilterStats.availableAirlines(allCompletedFlights) }
    val availableAircraft = remember(allCompletedFlights) { PassportFilterStats.availableAircraft(allCompletedFlights) }
    val availableAirports = remember(allCompletedFlights) { PassportFilterStats.availableAirports(allCompletedFlights) }

    val filteredCompleted = remember(allCompletedFlights, activeFilter) {
        PassportFilterStats.filterFlights(allCompletedFlights, activeFilter)
    }
    val effectiveStats = remember(filteredCompleted, activeFilter, stats) {
        if (!activeFilter.isActive) stats
        else PassportFilterStats.computeStats(filteredCompleted, upcomingFlights = 0)
    }
    val breakdown = remember(filteredCompleted) {
        PassportFilterStats.computeBreakdown(filteredCompleted)
    }

    val orderedFlights = remember(flights, activeFilter, nowMs) {
        val base = FlightClock.sortForPassport(flights, nowMs)
        if (!activeFilter.isActive) base else PassportFilterStats.filterFlights(base, activeFilter)
    }

    val animatedDistanceKm by animateFloatAsState(
        targetValue = effectiveStats.totalDistanceKm.toFloat(),
        animationSpec = SkyPulseMotion.gentleSpring(),
        label = "passport_dist"
    )
    val animatedHours by animateFloatAsState(
        targetValue = effectiveStats.totalHours.toFloat(),
        animationSpec = SkyPulseMotion.gentleSpring(),
        label = "passport_hours"
    )
    val animatedOrbits by animateFloatAsState(
        targetValue = effectiveStats.earthOrbits.toFloat(),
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
                    text = stringResource(R.string.passport_title),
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

            if (allCompletedFlights.isNotEmpty()) {
                item {
                    PassportFilterStrip(
                        years = availableYears,
                        airlines = availableAirlines,
                        aircraft = availableAircraft,
                        airports = availableAirports,
                        activeFilter = activeFilter,
                        onFilterChange = updateFilter
                    )
                }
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
                            stats = effectiveStats,
                            animatedDistanceKm = animatedDistanceKm,
                            animatedHours = animatedHours,
                            animatedOrbits = animatedOrbits,
                            useMetricUnits = useMetricUnits,
                            modifier = Modifier.weight(1.35f),
                            onClick = {
                                if (onOpenStatsSheet != null) {
                                    onOpenStatsSheet(effectiveStats, breakdown, activeFilter.isActive)
                                } else {
                                    showStatsSheet = true
                                }
                            }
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
                        stats = effectiveStats,
                        animatedDistanceKm = animatedDistanceKm,
                        animatedHours = animatedHours,
                        animatedOrbits = animatedOrbits,
                        useMetricUnits = useMetricUnits,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (onOpenStatsSheet != null) {
                                onOpenStatsSheet(effectiveStats, breakdown, activeFilter.isActive)
                            } else {
                                showStatsSheet = true
                            }
                        }
                    )
                }

                if (visitedAirports.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.passport_stamps_header),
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
                        text = stringResource(R.string.passport_logbook_count, orderedFlights.size),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        color = colors.textSecondary
                    )
                    if (orderedFlights.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.passport_hold_hint),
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

    if (onOpenStatsSheet == null) {
        AppleSheetOverlay(
            visible = showStatsSheet,
            onDismiss = { showStatsSheet = false },
            heightFraction = 0.85f
        ) { requestDismiss ->
            PassportStatsSheetContent(
                stats = effectiveStats,
                breakdown = breakdown,
                isFiltered = activeFilter.isActive,
                useMetricUnits = useMetricUnits,
                onSelectAirport = { iata ->
                    updateFilter(
                        activeFilter.copy(
                            airportIata = if (activeFilter.airportIata == iata) null else iata
                        )
                    )
                    requestDismiss()
                },
                onSelectAirline = { al ->
                    updateFilter(
                        activeFilter.copy(
                            airline = if (activeFilter.airline == al) null else al
                        )
                    )
                    requestDismiss()
                },
                onSelectAircraft = { ac ->
                    updateFilter(
                        activeFilter.copy(
                            aircraft = if (activeFilter.aircraft == ac) null else ac
                        )
                    )
                    requestDismiss()
                },
                onClose = requestDismiss
            )
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.sheetBackground,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text(stringResource(R.string.passport_remove_title, target.flightNumber)) },
            text = {
                Text(stringResource(R.string.passport_remove_body, target.origin.iata, target.destination.iata, target.flightDate))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDelete = null
                        onDeleteFlight(target.id)
                    }
                ) {
                    Text(stringResource(R.string.action_remove), color = colors.rose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel), color = colors.textSecondary)
                }
            }
        )
    }
}

/** Shared body for the Passport Stats pop-out sheet (rendered above the bottom navigation bar). */
@Composable
fun PassportStatsSheetContent(
    stats: PassportStats,
    breakdown: com.skypulse.flighttracker.feature.passport.stats.PassportBreakdown,
    isFiltered: Boolean,
    useMetricUnits: Boolean,
    onSelectAirport: (String) -> Unit,
    onSelectAirline: (String) -> Unit,
    onSelectAircraft: (String) -> Unit,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        SheetHeader(
            title = "Passport Stats",
            subtitle = if (isFiltered) "Filtered logbook breakdown" else "Lifetime flight telemetry",
            onClose = onClose
        )
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 56.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PassportBreakdownSection(
                    breakdown = breakdown,
                    stats = stats,
                    useMetricUnits = useMetricUnits,
                    onSelectAirport = onSelectAirport,
                    onSelectAirline = onSelectAirline,
                    onSelectAircraft = onSelectAircraft
                )
            }
        }
    }
}
