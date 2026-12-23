package com.skypulse.flighttracker.feature.passport.stats

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import kotlin.math.roundToInt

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
            androidx.compose.foundation.layout.Box {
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
            androidx.compose.foundation.layout.Box {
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
            androidx.compose.foundation.layout.Box {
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

/** App in the Air–style compact breakdown cards: Top Airports, Airlines, Aircraft & Flight Records. */
@Composable
fun PassportBreakdownSection(
    breakdown: PassportBreakdown,
    useMetricUnits: Boolean,
    onSelectAirport: (String) -> Unit,
    onSelectAirline: (String) -> Unit,
    onSelectAircraft: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (breakdown.topAirports.isNotEmpty()) {
            BreakdownCard(title = "TOP AIRPORTS") {
                breakdown.topAirports.forEach { row ->
                    BreakdownRow(
                        primary = "${row.iata} · ${row.city}",
                        trailing = "${row.visits}",
                        onClick = { onSelectAirport(row.iata) }
                    )
                }
            }
        }
        if (breakdown.topAirlines.isNotEmpty()) {
            BreakdownCard(title = "TOP AIRLINES") {
                breakdown.topAirlines.forEach { row ->
                    val dist = if (useMetricUnits) {
                        "${row.distanceKm.roundToInt()} km"
                    } else {
                        "${(row.distanceKm * 0.621371).roundToInt()} mi"
                    }
                    BreakdownRow(
                        primary = row.name,
                        trailing = "${row.flights} · $dist",
                        onClick = { onSelectAirline(row.name) }
                    )
                }
            }
        }
        if (breakdown.topAircraft.isNotEmpty()) {
            BreakdownCard(title = "TOP AIRCRAFT") {
                breakdown.topAircraft.forEach { row ->
                    BreakdownRow(
                        primary = row.label,
                        trailing = "${row.flights}",
                        onClick = { onSelectAircraft(row.label) }
                    )
                }
            }
        }
        BreakdownCard(title = "FLIGHT RECORDS") {
            BreakdownRow(primary = "Longest Flight", trailing = breakdown.longestFlightLabel, onClick = null)
            BreakdownRow(primary = "Shortest Flight", trailing = breakdown.shortestFlightLabel, onClick = null)
            BreakdownRow(primary = "Most Flown Route", trailing = breakdown.mostFlownRouteLabel, onClick = null)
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
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                color = colors.textMuted
            )
            Spacer(Modifier.height(2.dp))
            content()
        }
    }
}

@Composable
private fun BreakdownRow(
    primary: String,
    trailing: String,
    onClick: (() -> Unit)?
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = primary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = trailing,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.textSecondary
        )
    }
}
