package com.skypulse.flighttracker.feature.passport.stats

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.model.flight.PassportStats
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import java.util.Locale
import kotlin.math.roundToInt

private val StatsRevealEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Horizontally scrollable compact filter strip for Year, Airline, Aircraft, and Airport. */
@Composable
fun PassportFilterStrip(
    years: List<Int>,
    airlines: List<String>,
    aircraft: List<String>,
    airports: List<String>,
    activeFilter: PassportFilter,
    onFilterChange: (PassportFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    var showAirlineMenu by remember { mutableStateOf(false) }
    var showAircraftMenu by remember { mutableStateOf(false) }
    var showAirportMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChipPill(
            label = "All Time",
            active = activeFilter.year == null,
            onClick = { onFilterChange(activeFilter.copy(year = null)) }
        )
        years.forEach { yr ->
            FilterChipPill(
                label = yr.toString(),
                active = activeFilter.year == yr,
                onClick = {
                    onFilterChange(activeFilter.copy(year = if (activeFilter.year == yr) null else yr))
                }
            )
        }
        if (airlines.isNotEmpty()) {
            Box {
                FilterChipPill(
                    label = activeFilter.airline ?: "Airline",
                    active = activeFilter.airline != null,
                    onClick = { showAirlineMenu = true }
                )
                DropdownMenu(
                    expanded = showAirlineMenu,
                    onDismissRequest = { showAirlineMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("All Airlines") },
                        onClick = {
                            onFilterChange(activeFilter.copy(airline = null))
                            showAirlineMenu = false
                        }
                    )
                    airlines.forEach { name ->
                        DropdownMenuItem(
                            text = { Text(name) },
                            onClick = {
                                onFilterChange(activeFilter.copy(airline = name))
                                showAirlineMenu = false
                            }
                        )
                    }
                }
            }
        }
        if (aircraft.isNotEmpty()) {
            Box {
                FilterChipPill(
                    label = activeFilter.aircraft ?: "Aircraft",
                    active = activeFilter.aircraft != null,
                    onClick = { showAircraftMenu = true }
                )
                DropdownMenu(
                    expanded = showAircraftMenu,
                    onDismissRequest = { showAircraftMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("All Aircraft") },
                        onClick = {
                            onFilterChange(activeFilter.copy(aircraft = null))
                            showAircraftMenu = false
                        }
                    )
                    aircraft.forEach { ac ->
                        DropdownMenuItem(
                            text = { Text(ac) },
                            onClick = {
                                onFilterChange(activeFilter.copy(aircraft = ac))
                                showAircraftMenu = false
                            }
                        )
                    }
                }
            }
        }
        if (airports.isNotEmpty()) {
            Box {
                FilterChipPill(
                    label = activeFilter.airportIata ?: "Airport",
                    active = activeFilter.airportIata != null,
                    onClick = { showAirportMenu = true }
                )
                DropdownMenu(
                    expanded = showAirportMenu,
                    onDismissRequest = { showAirportMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("All Airports") },
                        onClick = {
                            onFilterChange(activeFilter.copy(airportIata = null))
                            showAirportMenu = false
                        }
                    )
                    airports.forEach { iata ->
                        DropdownMenuItem(
                            text = { Text(iata) },
                            onClick = {
                                onFilterChange(activeFilter.copy(airportIata = iata))
                                showAirportMenu = false
                            }
                        )
                    }
                }
            }
        }
        if (activeFilter.isActive) {
            Text(
                text = "Clear",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.rose,
                modifier = Modifier
                    .clickable { onFilterChange(PassportFilter()) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (active) colors.inverseSurface else colors.cardSurface,
        border = BorderStroke(1.dp, if (active) colors.inverseSurface else colors.cardBorder)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) colors.inverseOnSurface else colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

/**
 * Rich, lively aviation logbook showcase inside the Passport Stats sheet:
 * - Animated 2x2 hero metric tiles + Earth/Moon distance comparison pill
 * - Proportional horizontal progress bars with country flags & carrier monograms
 * - Expressive Flight Records mini-cards with drawn curved route arcs
 * - Pure-Compose radar/stamp illustration when empty
 */
@Composable
fun PassportBreakdownSection(
    breakdown: PassportBreakdown,
    useMetricUnits: Boolean,
    onSelectAirport: (String) -> Unit,
    onSelectAirline: (String) -> Unit,
    onSelectAircraft: (String) -> Unit,
    modifier: Modifier = Modifier,
    stats: PassportStats? = null
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    var revealed by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(reducedMotion) {
        revealed = true
    }

    val isEmpty = breakdown.topAirports.isEmpty() &&
        breakdown.topAirlines.isEmpty() &&
        breakdown.topAircraft.isEmpty() &&
        (stats == null || stats.totalFlights == 0)

    if (isEmpty) {
        PassportStatsEmptyIllustration(modifier = modifier)
        return
    }

    val accentCycle = listOf(colors.emerald, colors.cyan, colors.violet, colors.amber, colors.rose)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (stats != null && stats.totalFlights > 0) {
            PassportStatsHeroSummary(
                stats = stats,
                useMetricUnits = useMetricUnits,
                revealed = revealed,
                reducedMotion = reducedMotion
            )
        }

        if (breakdown.topAirports.isNotEmpty()) {
            val maxVisits = breakdown.topAirports.maxOf { it.visits }.coerceAtLeast(1)
            BreakdownCard(title = "TOP AIRPORTS") {
                breakdown.topAirports.forEachIndexed { idx, row ->
                    val ratio = PassportFilterStats.proportionalRatio(row.visits, maxVisits)
                    val flag = remember(row.country) { PassportFilterStats.countryFlagEmoji(row.country) }
                    ProportionalBreakdownRow(
                        ratio = if (revealed) ratio else 0f,
                        barColor = colors.emerald,
                        reducedMotion = reducedMotion,
                        leading = {
                            Text(text = flag, fontSize = 15.sp)
                        },
                        primary = "${row.iata} · ${row.city}",
                        trailing = "${row.visits} ${if (row.visits == 1) "visit" else "visits"}",
                        rank = idx + 1,
                        onClick = { onSelectAirport(row.iata) }
                    )
                }
            }
        }

        if (breakdown.topAirlines.isNotEmpty()) {
            val maxFlights = breakdown.topAirlines.maxOf { it.flights }.coerceAtLeast(1)
            BreakdownCard(title = "TOP AIRLINES") {
                breakdown.topAirlines.forEachIndexed { idx, row ->
                    val ratio = PassportFilterStats.proportionalRatio(row.flights, maxFlights)
                    val monogram = remember(row.code, row.name) {
                        PassportFilterStats.airlineMonogram(row.code, row.name)
                    }
                    val badgeColor = accentCycle[PassportFilterStats.airlineAccentBucket(row.name)]
                    val dist = if (useMetricUnits) {
                        String.format(Locale.US, "%,d km", row.distanceKm.roundToInt())
                    } else {
                        String.format(Locale.US, "%,d mi", (row.distanceKm * 0.621371).roundToInt())
                    }
                    ProportionalBreakdownRow(
                        ratio = if (revealed) ratio else 0f,
                        barColor = badgeColor,
                        reducedMotion = reducedMotion,
                        leading = {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(badgeColor.copy(alpha = 0.18f))
                            ) {
                                Text(
                                    text = monogram,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = badgeColor,
                                    maxLines = 1
                                )
                            }
                        },
                        primary = row.name,
                        trailing = "${row.flights} · $dist",
                        rank = idx + 1,
                        onClick = { onSelectAirline(row.name) }
                    )
                }
            }
        }

        if (breakdown.topAircraft.isNotEmpty()) {
            val maxAc = breakdown.topAircraft.maxOf { it.flights }.coerceAtLeast(1)
            BreakdownCard(title = "TOP AIRCRAFT") {
                breakdown.topAircraft.forEachIndexed { idx, row ->
                    val ratio = PassportFilterStats.proportionalRatio(row.flights, maxAc)
                    ProportionalBreakdownRow(
                        ratio = if (revealed) ratio else 0f,
                        barColor = colors.violet,
                        reducedMotion = reducedMotion,
                        leading = {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(colors.violet.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AirplanemodeActive,
                                    contentDescription = null,
                                    tint = colors.violet,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        },
                        primary = row.label,
                        trailing = "${row.flights} ${if (row.flights == 1) "flight" else "flights"}",
                        rank = idx + 1,
                        onClick = { onSelectAircraft(row.label) }
                    )
                }
            }
        }

        // Expressive Flight Records Showcase
        BreakdownCard(title = "FLIGHT RECORDS") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlightRecordMiniCard(
                    title = "LONGEST FLIGHT",
                    fallbackLabel = breakdown.longestFlightLabel,
                    record = breakdown.longestFlightRecord,
                    useMetricUnits = useMetricUnits,
                    accent = colors.emerald
                )
                FlightRecordMiniCard(
                    title = "SHORTEST FLIGHT",
                    fallbackLabel = breakdown.shortestFlightLabel,
                    record = breakdown.shortestFlightRecord,
                    useMetricUnits = useMetricUnits,
                    accent = colors.cyan
                )
                FlightRecordMiniCard(
                    title = "MOST FLOWN ROUTE",
                    fallbackLabel = breakdown.mostFlownRouteLabel,
                    record = breakdown.mostFlownRouteRecord,
                    useMetricUnits = useMetricUnits,
                    accent = colors.violet
                )
            }
        }
    }
}

@Composable
private fun PassportStatsHeroSummary(
    stats: PassportStats,
    useMetricUnits: Boolean,
    revealed: Boolean,
    reducedMotion: Boolean
) {
    val colors = SkyPulseTheme.colors
    val animSpecFloat = if (reducedMotion) snap<Float>() else tween<Float>(620, easing = StatsRevealEasing)
    val animSpecInt = if (reducedMotion) snap<Int>() else tween<Int>(560, easing = StatsRevealEasing)

    val displayDist = if (useMetricUnits) stats.totalDistanceKm else stats.totalDistanceKm * 0.621371
    val animDist by animateFloatAsState(
        targetValue = if (revealed) displayDist.toFloat() else 0f,
        animationSpec = animSpecFloat,
        label = "stats_hero_dist"
    )
    val animHours by animateFloatAsState(
        targetValue = if (revealed) stats.totalHours.toFloat() else 0f,
        animationSpec = animSpecFloat,
        label = "stats_hero_hours"
    )
    val animFlights by animateIntAsState(
        targetValue = if (revealed) stats.totalFlights else 0,
        animationSpec = animSpecInt,
        label = "stats_hero_flights"
    )
    val animCountries by animateIntAsState(
        targetValue = if (revealed) stats.uniqueCountries else 0,
        animationSpec = animSpecInt,
        label = "stats_hero_countries"
    )
    val comparisonLabel = remember(stats.totalDistanceKm) {
        PassportFilterStats.distanceComparisonLabel(stats.totalDistanceKm)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HeroMetricTile(
                icon = Icons.Rounded.Straighten,
                accent = colors.emerald,
                label = "DISTANCE",
                value = if (useMetricUnits) {
                    String.format(Locale.US, "%,.0f km", animDist)
                } else {
                    String.format(Locale.US, "%,.0f mi", animDist)
                },
                modifier = Modifier.weight(1f)
            )
            HeroMetricTile(
                icon = Icons.Rounded.Schedule,
                accent = colors.cyan,
                label = "TIME IN AIR",
                value = String.format(Locale.US, "%.1f hrs", animHours),
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HeroMetricTile(
                icon = Icons.Rounded.Flight,
                accent = colors.violet,
                label = "FLIGHTS FLOWN",
                value = "$animFlights",
                subLabel = "${stats.uniqueAirlines} airlines",
                modifier = Modifier.weight(1f)
            )
            HeroMetricTile(
                icon = Icons.Rounded.Public,
                accent = colors.amber,
                label = "COUNTRIES",
                value = "$animCountries",
                subLabel = "${stats.uniqueAirports} airports",
                modifier = Modifier.weight(1f)
            )
        }

        // Lively Earth / Moon comparison pill
        Surface(
            color = colors.emerald.copy(alpha = if (colors.isDark) 0.12f else 0.09f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, colors.emerald.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Public,
                    contentDescription = null,
                    tint = colors.emerald,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = comparisonLabel,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun HeroMetricTile(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subLabel: String? = null
) {
    val colors = SkyPulseTheme.colors
    Surface(
        color = colors.cardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = label,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subLabel.isNullOrBlank()) {
                Text(
                    text = subLabel,
                    fontSize = 11.sp,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProportionalBreakdownRow(
    ratio: Float,
    barColor: Color,
    reducedMotion: Boolean,
    leading: @Composable () -> Unit,
    primary: String,
    trailing: String,
    rank: Int,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val animatedFill by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 520, delayMillis = (rank - 1) * 45, easing = StatsRevealEasing),
        label = "breakdown_bar_$rank"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .background(colors.cardElevated.copy(alpha = 0.45f))
    ) {
        // Subtle proportional fill bar behind the row
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedFill.coerceAtLeast(0.04f))
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            barColor.copy(alpha = if (colors.isDark) 0.18f else 0.13f),
                            barColor.copy(alpha = if (colors.isDark) 0.06f else 0.04f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    leading()
                    Text(
                        text = primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = trailing,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
            // Sleek hairline proportional track under row
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.progressTrack.copy(alpha = 0.7f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFill)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(barColor.copy(alpha = 0.85f))
                )
            }
        }
    }
}

@Composable
private fun FlightRecordMiniCard(
    title: String,
    fallbackLabel: String,
    record: FlightRecordHighlight?,
    useMetricUnits: Boolean,
    accent: Color
) {
    val colors = SkyPulseTheme.colors
    Surface(
        color = colors.cardElevated.copy(alpha = 0.6f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = accent
                )
                if (record != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = record.originIata,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary
                        )
                        // Mini drawn curved route arc accent
                        Canvas(modifier = Modifier.width(34.dp).height(14.dp)) {
                            val path = Path().apply {
                                moveTo(2f, size.height - 2f)
                                quadraticTo(size.width * 0.5f, -2f, size.width - 2f, size.height - 2f)
                            }
                            drawPath(
                                path = path,
                                color = accent,
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawCircle(accent, radius = 2.dp.toPx(), center = Offset(2f, size.height - 2f))
                            drawCircle(accent, radius = 2.dp.toPx(), center = Offset(size.width - 2f, size.height - 2f))
                        }
                        Text(
                            text = record.destinationIata,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = colors.textPrimary
                        )
                    }
                } else {
                    Text(
                        text = fallbackLabel,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                }
            }

            if (record != null) {
                val badgeText = when {
                    record.count != null -> "${record.count}x flown"
                    record.distanceKm != null -> {
                        val dist = if (useMetricUnits) {
                            String.format(Locale.US, "%,d km", record.distanceKm.roundToInt())
                        } else {
                            String.format(Locale.US, "%,d mi", (record.distanceKm * 0.621371).roundToInt())
                        }
                        val dur = record.durationMinutes?.let { mins ->
                            val h = mins / 60
                            val m = mins % 60
                            if (h > 0) " · ${h}h ${m}m" else " · ${m}m"
                        }.orEmpty()
                        "$dist$dur"
                    }
                    else -> ""
                }
                if (badgeText.isNotBlank()) {
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = badgeText,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Pure-Compose radar & passport stamp illustration shown when no completed flights match. */
@Composable
fun PassportStatsEmptyIllustration(modifier: Modifier = Modifier) {
    val colors = SkyPulseTheme.colors
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp)) {
                Canvas(modifier = Modifier.size(96.dp)) {
                    val c = center
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    drawCircle(
                        color = colors.cyan.copy(alpha = 0.25f),
                        radius = size.minDimension * 0.46f,
                        center = c,
                        style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash)
                    )
                    drawCircle(
                        color = colors.emerald.copy(alpha = 0.22f),
                        radius = size.minDimension * 0.30f,
                        center = c,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    drawLine(
                        color = colors.cardBorder,
                        start = Offset(c.x - size.minDimension * 0.42f, c.y),
                        end = Offset(c.x + size.minDimension * 0.42f, c.y),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = colors.cardBorder,
                        start = Offset(c.x, c.y - size.minDimension * 0.42f),
                        end = Offset(c.x, c.y + size.minDimension * 0.42f),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Route,
                    contentDescription = null,
                    tint = colors.emerald,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                text = "No Completed Flights Yet",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )
            Text(
                text = "Landed trips automatically unlock your distance milestones, top airports, carrier breakdowns, and flight records.",
                fontSize = 12.sp,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun BreakdownCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = SkyPulseTheme.colors
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.cardSurface,
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = colors.textMuted,
                modifier = Modifier.padding(start = 2.dp)
            )
            content()
        }
    }
}
