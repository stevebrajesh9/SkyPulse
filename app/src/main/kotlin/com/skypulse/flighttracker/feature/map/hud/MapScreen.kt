package com.skypulse.flighttracker.feature.map.hud

import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.format.FlightFormatters

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.ui.design.surface.LiquidGlassCircleButton
import com.skypulse.flighttracker.ui.design.surface.LiquidGlassSurface
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii
import com.skypulse.flighttracker.feature.map.renderer.MapTileSource
import com.skypulse.flighttracker.ui.design.surface.TopStatusBarFade
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.design.theme.rememberSkyPulseLayoutMetrics
import dev.chrisbanes.haze.HazeState

/**
 * Transparent Flighty-style HUD overlay sitting directly over the persistent MapLibre black map.
 * Includes a permanent Samsung-Settings-style top fade gradient behind the status bar and
 * semi-transparent Apple Liquid Glass controls.
 */
@Composable
fun MapScreen(
    flights: List<Flight>,
    selectedFlight: Flight?,
    showAllRoutes: Boolean,
    clockNowMs: Long = System.currentTimeMillis(),
    activeTileSource: MapTileSource = MapTileSource.CARTO,
    hazeState: HazeState? = null,
    onToggleShowAllRoutes: () -> Unit,
    onRecenter: () -> Unit,
    onSelectFlight: (String) -> Unit,
    onOpenAttributions: () -> Unit = {}
) {
    val colors = SkyPulseTheme.colors
    val cornerRadii = LocalDisplayCornerRadii.current
    val layout = rememberSkyPulseLayoutMetrics()
    val isTabLand = layout.isTabletLandscape
    val bottomControlsExtraH = cornerRadii.bottomBarExtraHorizontalPadding
    val bottomControlsExtraB = cornerRadii.bottomBarExtraBottomPadding
    val floatingRowBottomPad = if (isTabLand) {
        (if (flights.isEmpty()) 24.dp else 94.dp) + bottomControlsExtraB
    } else {
        (if (flights.isEmpty()) 96.dp else 166.dp) + bottomControlsExtraB
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Shared permanent top status-bar fade gradient
        TopStatusBarFade(modifier = Modifier.align(Alignment.TopCenter))

        // Floating Liquid Glass Header (compact top-left on tablet landscape, full-width on portrait)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .then(
                    if (isTabLand) Modifier.widthIn(max = 460.dp) else Modifier.fillMaxWidth()
                )
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                hazeState = hazeState
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.map_title),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = when {
                                flights.isEmpty() -> "Pinch • Drag • Tilt • No routes yet"
                                flights.size == 1 -> "Pinch • Drag • Tilt • 1 route"
                                else -> "Pinch • Drag • Tilt • ${flights.size} routes"
                            },
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                    }
                    if (flights.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        val toggleBg by animateColorAsState(
                            targetValue = if (showAllRoutes) colors.inverseSurface else colors.cardElevated.copy(alpha = 0.85f),
                            animationSpec = SkyPulseMotion.effectSpring(),
                            label = "map_toggle_bg"
                        )
                        val toggleFg by animateColorAsState(
                            targetValue = if (showAllRoutes) colors.inverseOnSurface else colors.textPrimary,
                            animationSpec = SkyPulseMotion.effectSpring(),
                            label = "map_toggle_fg"
                        )
                        val toggleInteraction = remember { MutableInteractionSource() }
                        Surface(
                            onClick = onToggleShowAllRoutes,
                            interactionSource = toggleInteraction,
                            color = toggleBg,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.bouncyPress(toggleInteraction, pressedScale = 0.94f)
                        ) {
                            Text(
                                text = if (showAllRoutes) "All Routes" else "Active Only",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = toggleFg,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Always-visible unobtrusive frosted map attribution chip (OSM / CARTO / OpenFreeMap)
        val attrInteraction = remember { MutableInteractionSource() }
        LiquidGlassSurface(
            shape = RoundedCornerShape(50),
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 18.dp + bottomControlsExtraH, bottom = floatingRowBottomPad)
                .bouncyPress(attrInteraction, pressedScale = 0.94f)
                .clickable(
                    interactionSource = attrInteraction,
                    indication = null,
                    onClick = onOpenAttributions
                )
        ) {
            Text(
                text = activeTileSource.attributionChipText,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary.copy(alpha = 0.86f),
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
            )
        }

        // Recenter / Fit-to-Routes floating Liquid Glass pill (stacked above bottom-right pill on tablet landscape)
        LiquidGlassCircleButton(
            icon = Icons.Rounded.CenterFocusStrong,
            contentDescription = stringResource(R.string.cd_fit_routes),
            onClick = onRecenter,
            size = 44.dp,
            iconSize = 20.dp,
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(
                    end = 18.dp + bottomControlsExtraH,
                    bottom = if (isTabLand) 88.dp + bottomControlsExtraB else floatingRowBottomPad
                )
        )

        // Bottom flight route pills (canonical order: Active -> Upcoming asc -> Past desc)
        val orderedFlights = remember(flights, clockNowMs) {
            FlightClock.sortCanonical(flights, clockNowMs)
        }
        val stripListState = rememberLazyListState()
        val tnumStyle = remember { TextStyle(fontFeatureSettings = "tnum") }
        LaunchedEffect(showAllRoutes, selectedFlight?.id) {
            if (orderedFlights.isEmpty()) return@LaunchedEffect
            val targetIdx = if (showAllRoutes) {
                0
            } else {
                orderedFlights.indexOfFirst { it.id == selectedFlight?.id }.takeIf { it >= 0 } ?: 0
            }
            stripListState.animateScrollToItem(targetIdx)
        }
        if (orderedFlights.isNotEmpty()) {
            val showLeftFade by remember {
                derivedStateOf {
                    stripListState.firstVisibleItemIndex > 0 || stripListState.firstVisibleItemScrollOffset > 4
                }
            }
            val showRightFade by remember {
                derivedStateOf { stripListState.canScrollForward }
            }
            LazyRow(
                state = stripListState,
                modifier = Modifier
                    .align(if (isTabLand) Alignment.BottomStart else Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        end = if (isTabLand) 368.dp + bottomControlsExtraH else 0.dp,
                        bottom = if (isTabLand) 20.dp + bottomControlsExtraB else 96.dp + bottomControlsExtraB
                    )
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithCache {
                        val maskBrush = if (showLeftFade || showRightFade) {
                            val leftStop = if (showLeftFade) 0.08f else 0.0f
                            val rightStop = if (showRightFade) 0.92f else 1.0f
                            Brush.horizontalGradient(
                                0.0f to if (showLeftFade) Color.Transparent else Color.Black,
                                leftStop to Color.Black,
                                rightStop to Color.Black,
                                1.0f to if (showRightFade) Color.Transparent else Color.Black
                            )
                        } else null
                        onDrawWithContent {
                            drawContent()
                            if (maskBrush != null) {
                                drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                            }
                        }
                    },
                contentPadding = PaddingValues(
                    start = 18.dp + bottomControlsExtraH,
                    end = 24.dp + if (isTabLand) 0.dp else bottomControlsExtraH
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(orderedFlights, key = { it.id }) { item ->
                    val active = !showAllRoutes && item.id == selectedFlight?.id
                    val borderColor by animateColorAsState(
                        targetValue = if (active) colors.cyan else colors.cardBorder,
                        animationSpec = SkyPulseMotion.effectSpring(),
                        label = "route_pill_border"
                    )
                    val pillScale by animateFloatAsState(
                        targetValue = if (active) 1.03f else 1.0f,
                        animationSpec = SkyPulseMotion.snappySpring(),
                        label = "route_pill_scale"
                    )
                    val pillInteraction = remember { MutableInteractionSource() }
                    Surface(
                        color = if (active) colors.cardElevated.copy(alpha = 0.92f) else colors.cardSurface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(cornerRadii.compactCardCornerRadius),
                        border = BorderStroke(if (active) 1.5.dp else 1.dp, borderColor),
                        modifier = Modifier
                            .widthIn(min = 136.dp, max = 168.dp)
                            .graphicsLayer {
                                scaleX = pillScale
                                scaleY = pillScale
                            }
                            .bouncyPress(pillInteraction, pressedScale = 0.95f)
                            .clickable(interactionSource = pillInteraction, indication = null) {
                                onSelectFlight(item.id)
                            }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(
                                text = FlightFormatters.routeLabel(item.origin.iata, item.destination.iata),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.flightNumber} • ${item.progressPercent}%",
                                style = tnumStyle,
                                fontSize = 11.sp,
                                color = if (item.isPast) colors.textSecondary else colors.emerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
