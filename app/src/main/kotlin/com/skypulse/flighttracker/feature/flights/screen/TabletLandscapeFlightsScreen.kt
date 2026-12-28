package com.skypulse.flighttracker.feature.flights.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.ui.design.surface.LiquidGlassCircleButton
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii
import com.skypulse.flighttracker.ui.design.surface.TopStatusBarFade
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import dev.chrisbanes.haze.HazeState
import java.util.Locale
import com.skypulse.flighttracker.feature.flights.card.ActiveFlightBoardingCard
import com.skypulse.flighttracker.feature.flights.card.EmptyFlightsGuidanceBanner
import com.skypulse.flighttracker.feature.flights.card.TripSwitcherMiniCard

/**
 * Split-pane side-by-side Flights layout for tablet landscape:
 *  - Left pane leaves the live MapLibre route map completely open (tap to expand).
 *  - Right pane holds the Settings gear, compact boarding card, and a 2-column grid of flights.
 */
@Composable
internal fun TabletLandscapeFlightsScreen(
    orderedFlights: List<Flight>,
    selectedFlight: Flight?,
    activeLiveFlight: Flight?,
    isSyncingRadar: Boolean,
    hasAvailableUpdate: Boolean,
    hasApiKey: Boolean,
    useMetricUnits: Boolean,
    use24HourClock: Boolean = true,
    autoLiveLeadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS,
    clockNowMs: Long = System.currentTimeMillis(),
    airportWeather: Map<String, AirportWeather>,
    hazeState: HazeState?,
    rightPaneWidth: androidx.compose.ui.unit.Dp,
    deviceLabel: String,
    isSamsung: Boolean,
    supportsPromoted: Boolean,
    onSelectFlight: (String) -> Unit,
    onExpandMap: () -> Unit,
    onOpenSettings: () -> Unit,
    onSyncRadar: () -> Unit,
    onBookingRefCopied: (String) -> Unit = {},
    onOpenYourPlane: (Flight) -> Unit = {},
    onOpenGatePass: (Flight) -> Unit = {},
    onOpenWeatherDetail: (Airport, AirportWeather?) -> Unit = { _, _ -> }
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val cornerRadii = LocalDisplayCornerRadii.current
    val scrollState = rememberScrollState()

    Box(modifier = Modifier.fillMaxSize()) {
        // Wide, seamless 11-stop horizontal alpha fade anchored to the right edge so the
        // Active Flights pane melts organically into the live MapLibre map with ZERO hard line.
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(rightPaneWidth + 156.dp)
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.00f to Color.Transparent,
                        0.06f to colors.canvas.copy(alpha = 0.03f),
                        0.12f to colors.canvas.copy(alpha = 0.09f),
                        0.18f to colors.canvas.copy(alpha = 0.18f),
                        0.24f to colors.canvas.copy(alpha = 0.30f),
                        0.30f to colors.canvas.copy(alpha = 0.45f),
                        0.36f to colors.canvas.copy(alpha = 0.61f),
                        0.42f to colors.canvas.copy(alpha = 0.76f),
                        0.48f to colors.canvas.copy(alpha = 0.89f),
                        0.54f to colors.canvas.copy(alpha = 0.97f),
                        0.60f to colors.canvas,
                        1.00f to colors.canvas
                    )
                )
        )

        Row(modifier = Modifier.fillMaxSize()) {
            // Left: open live MapLibre window with floating SkyPulse wordmark
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onExpandMap
                    )
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = if (activeLiveFlight != null) {
                            val liveSurface = if (isSamsung && supportsPromoted) "LIVE IN NOW BAR" else "LIVE TRACKING"
                            "$liveSurface • ${activeLiveFlight.flightNumber}"
                        } else {
                            "$deviceLabel • LIVE"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = if (activeLiveFlight != null) colors.emerald else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // Subtle bottom-left "Tap map to explore" frosted hint
                Surface(
                    color = colors.cardSurface.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(start = 24.dp, bottom = 24.dp + cornerRadii.bottomBarExtraBottomPadding)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Map,
                            contentDescription = null,
                            tint = colors.cyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.flights_tap_map_full),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                    }
                }
            }

            // Right: sleek scrollable boarding card + 2-column side-by-side flights grid
            Box(
                modifier = Modifier
                    .width(rightPaneWidth)
                    .fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(
                            start = 18.dp,
                            end = 20.dp + cornerRadii.bottomBarExtraHorizontalPadding,
                            top = 10.dp,
                            bottom = 112.dp + cornerRadii.bottomBarExtraBottomPadding
                        ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                // Header row with section label + Settings gear
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.flights_active_flight),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        color = colors.textSecondary
                    )
                    Box {
                        LiquidGlassCircleButton(
                            icon = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            onClick = onOpenSettings,
                            size = 42.dp,
                            iconSize = 20.dp,
                            hazeState = hazeState
                        )
                        if (hasAvailableUpdate) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 2.dp, end = 2.dp)
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(colors.emerald)
                            )
                        }
                    }
                }

                // Boarding card
                AnimatedContent(
                    targetState = selectedFlight?.id,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (slideInVertically(SkyPulseMotion.utilitySpring()) { it / 18 } +
                                scaleIn(initialScale = 0.975f, animationSpec = SkyPulseMotion.utilitySpring()) +
                                fadeIn(SkyPulseMotion.utilityFadeTween())) togetherWith
                                (slideOutVertically(SkyPulseMotion.utilitySpring()) { -it / 22 } +
                                    scaleOut(targetScale = 0.98f, animationSpec = SkyPulseMotion.utilitySpring()) +
                                    fadeOut(SkyPulseMotion.tabExitTween()))
                        }
                    },
                    label = "tablet_selected_flight_transition"
                ) { targetId ->
                    val displayed = orderedFlights.firstOrNull { it.id == targetId } ?: selectedFlight
                    if (displayed != null) {
                        val isThisLive = activeLiveFlight?.id == displayed.id
                        ActiveFlightBoardingCard(
                            flight = displayed,
                            isLiveActive = isThisLive,
                            isSyncingRadar = isSyncingRadar,
                            useMetricUnits = useMetricUnits,
                            use24HourClock = use24HourClock,
                            autoLiveLeadHours = autoLiveLeadHours,
                            clockNowMs = clockNowMs,
                            originWeather = airportWeather[displayed.origin.iata.uppercase(Locale.ROOT)],
                            destinationWeather = airportWeather[displayed.destination.iata.uppercase(Locale.ROOT)],
                            isCompact = true,
                            onSyncRadar = onSyncRadar,
                            onBookingRefCopied = onBookingRefCopied,
                            onOpenYourPlane = onOpenYourPlane,
                            onOpenGatePass = onOpenGatePass,
                            onOpenWeatherDetail = onOpenWeatherDetail
                        )
                    } else {
                        EmptyFlightsGuidanceBanner(
                            hasApiKey = hasApiKey,
                            autoLiveLeadHours = autoLiveLeadHours,
                            isCompact = true
                        )
                    }
                }

                // Side-by-side 2-column grid of smaller flight cards
                if (orderedFlights.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.flights_my_flights_count, orderedFlights.size),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        color = colors.textSecondary
                    )
                    orderedFlights.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { item ->
                                TripSwitcherMiniCard(
                                    item = item,
                                    isSelected = item.id == selectedFlight?.id,
                                    isLive = item.id == activeLiveFlight?.id,
                                    use24HourClock = use24HourClock,
                                    onClick = { onSelectFlight(item.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
        }

        // Single full-width top status-bar fade spanning both map & Active Flights panes seamlessly
        TopStatusBarFade(modifier = Modifier.align(Alignment.TopCenter))
    }
}
