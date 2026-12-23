package com.skypulse.flighttracker.feature.passport.stats

import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.format.FlightFormatters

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
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.clock.LayoverInfo
import com.skypulse.flighttracker.core.model.clock.LayoverSeverity
import com.skypulse.flighttracker.core.model.flight.PassportStats
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.design.theme.rememberSkyPulseLayoutMetrics
import java.util.Locale
import com.skypulse.flighttracker.feature.passport.screen.AirportStampChip

@Composable
internal fun PassportHeroCard(
    stats: PassportStats,
    animatedDistanceKm: Float,
    animatedHours: Float,
    animatedOrbits: Float,
    useMetricUnits: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val colors = SkyPulseTheme.colors
    val cardModifier = if (onClick != null) {
        modifier.combinedClickable(
            onClick = onClick
        )
    } else {
        modifier
    }
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, colors.cardBorder),
        modifier = cardModifier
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
                            text = stringResource(R.string.passport_card_header),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp,
                            color = colors.emerald
                        )
                    }
                    Text(
                        text = if (onClick != null) {
                            String.format(Locale.US, "%.2fx EARTH  ·  Stats ›", animatedOrbits)
                        } else {
                            String.format(Locale.US, "%.2fx EARTH", animatedOrbits)
                        },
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
                        Text(stringResource(R.string.passport_longest_route), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.textMuted)
                        Text(stats.longestRouteLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = colors.violet)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PassportSideSummaryCard(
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
                    text = stringResource(R.string.passport_next_upcoming),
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
                                text = FlightFormatters.routeLabel(nextUpcomingFlight.origin.iata, nextUpcomingFlight.destination.iata),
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
                text = stringResource(R.string.passport_stamps_count, visitedAirports.size),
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
                    text = stringResource(R.string.passport_stamps_empty),
                    fontSize = 12.sp,
                    color = colors.textMuted
                )
            }
        }
    }
}

@Composable
internal fun BigStat(label: String, value: String, color: Color) {
    val colors = SkyPulseTheme.colors
    Column {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = colors.textSecondary)
        Text(value, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
internal fun MiniStat(label: String, value: String) {
    val colors = SkyPulseTheme.colors
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = colors.textPrimary)
        Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp, color = colors.textSecondary)
    }
}
