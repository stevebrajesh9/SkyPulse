package com.skypulse.flighttracker.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.model.Flight
import com.skypulse.flighttracker.ui.theme.CardBorderSubtle
import com.skypulse.flighttracker.ui.theme.CardGlassDark
import com.skypulse.flighttracker.ui.theme.CardGlassElevated
import com.skypulse.flighttracker.ui.theme.CyanRadar
import com.skypulse.flighttracker.ui.theme.EmeraldPulse
import com.skypulse.flighttracker.ui.theme.GlassPillBorder
import com.skypulse.flighttracker.ui.theme.GlassPillBorderBottom
import com.skypulse.flighttracker.ui.theme.GlassPillFillBottom
import com.skypulse.flighttracker.ui.theme.GlassPillFillTop
import com.skypulse.flighttracker.ui.theme.OledBlack
import com.skypulse.flighttracker.ui.theme.SkyPulseMotion
import com.skypulse.flighttracker.ui.theme.TextPrimary
import com.skypulse.flighttracker.ui.theme.TextSecondary
import com.skypulse.flighttracker.ui.theme.bouncyPress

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
    onToggleShowAllRoutes: () -> Unit,
    onRecenter: () -> Unit,
    onSelectFlight: (String) -> Unit
) {
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val glassFill = remember { Brush.verticalGradient(listOf(GlassPillFillTop, GlassPillFillBottom)) }
    val glassBorder = remember { Brush.verticalGradient(listOf(GlassPillBorder, GlassPillBorderBottom)) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Permanent top status-bar fade gradient (Samsung Settings style: from y=0 to ~3/4 above header)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusBarTop + 26.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to OledBlack,
                        0.55f to OledBlack.copy(alpha = 0.80f),
                        1.0f to Color.Transparent
                    )
                )
        )

        // Floating Semi-Transparent Liquid Glass Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, glassBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(glassFill, RoundedCornerShape(22.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Global Flight Map",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = when {
                                flights.isEmpty() -> "Pinch • Drag • Tilt • No routes yet"
                                flights.size == 1 -> "Pinch • Drag • Tilt • 1 route"
                                else -> "Pinch • Drag • Tilt • ${flights.size} routes"
                            },
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    if (flights.isNotEmpty()) {
                        Spacer(Modifier.width(8.dp))
                        val toggleBg by animateColorAsState(
                            targetValue = if (showAllRoutes) TextPrimary else CardGlassElevated.copy(alpha = 0.8f),
                            animationSpec = SkyPulseMotion.effectSpring(),
                            label = "map_toggle_bg"
                        )
                        val toggleFg by animateColorAsState(
                            targetValue = if (showAllRoutes) OledBlack else TextPrimary,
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

        // Recenter / Fit-to-Routes floating Liquid Glass pill
        val recenterInteraction = remember { MutableInteractionSource() }
        Surface(
            onClick = onRecenter,
            interactionSource = recenterInteraction,
            color = Color.Transparent,
            shape = CircleShape,
            border = BorderStroke(1.dp, glassBorder),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 18.dp, bottom = if (flights.isEmpty()) 96.dp else 166.dp)
                .bouncyPress(recenterInteraction, pressedScale = 0.90f)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .background(glassFill, CircleShape)
                    .padding(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CenterFocusStrong,
                    contentDescription = "Fit routes to screen",
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Bottom flight route pills cleanly above the floating Liquid Glass nav bar
        if (flights.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 96.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(flights, key = { it.id }) { item ->
                    val active = !showAllRoutes && item.id == selectedFlight?.id
                    val borderColor by animateColorAsState(
                        targetValue = if (active) CyanRadar else CardBorderSubtle,
                        animationSpec = SkyPulseMotion.effectSpring(),
                        label = "route_pill_border"
                    )
                    val pillScale by animateFloatAsState(
                        targetValue = if (active) 1.04f else 1.0f,
                        animationSpec = SkyPulseMotion.snappySpring(),
                        label = "route_pill_scale"
                    )
                    val pillInteraction = remember { MutableInteractionSource() }
                    Surface(
                        color = if (active) CardGlassElevated.copy(alpha = 0.88f) else CardGlassDark.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(if (active) 1.5.dp else 1.dp, borderColor),
                        modifier = Modifier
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
                                text = "${item.origin.iata} → ${item.destination.iata}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = "${item.flightNumber} • ${item.progressPercent}%",
                                fontSize = 11.sp,
                                color = if (item.isPast) TextSecondary else EmeraldPulse
                            )
                        }
                    }
                }
            }
        }
    }
}
