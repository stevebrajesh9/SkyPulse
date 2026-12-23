package com.skypulse.flighttracker.feature.flights.screen

import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.PerformancePolicy

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.provider.CalendarContract
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.FlightLand
import androidx.compose.material.icons.rounded.FlightTakeoff
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.core.model.clock.LayoverInfo
import com.skypulse.flighttracker.core.model.clock.LayoverSeverity
import com.skypulse.flighttracker.core.model.flight.formatTerminalShort
import com.skypulse.flighttracker.ui.design.surface.AdaptiveFrostedCard
import com.skypulse.flighttracker.ui.design.surface.LiquidGlassCircleButton
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii
import com.skypulse.flighttracker.ui.design.surface.TopStatusBarFade
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotionSpec
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.animation.specs.pullToMapOffset
import com.skypulse.flighttracker.ui.design.theme.rememberSkyPulseLayoutMetrics
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin
import com.skypulse.flighttracker.feature.flights.card.ActiveFlightBoardingCard
import com.skypulse.flighttracker.feature.flights.card.EmptyFlightsGuidanceBanner
import com.skypulse.flighttracker.feature.flights.card.TripConnectionChip
import com.skypulse.flighttracker.feature.flights.card.TripSwitcherMiniCard

/**
 * Flighty-inspired pure obsidian Flights foreground sitting over the persistent real black
 * MapLibre vector map.
 * - Clean production boarding card (Now Bar / Sim Live test controls live at the bottom of Settings).
 * - Clean empty state with an organic curved cue arrow pointing gently toward the Search pill.
 */
@Composable
fun FlightsScreen(
    flights: List<Flight>,
    selectedFlight: Flight?,
    activeLiveFlight: Flight?,
    isSyncingRadar: Boolean,
    hasAvailableUpdate: Boolean = false,
    hasApiKey: Boolean = true,
    useMetricUnits: Boolean = true,
    use24HourClock: Boolean = true,
    autoLiveLeadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS,
    clockNowMs: Long = System.currentTimeMillis(),
    airportWeather: Map<String, AirportWeather> = emptyMap(),
    hazeState: HazeState? = null,
    onSelectFlight: (String) -> Unit,
    onExpandMap: () -> Unit,
    onOpenSettings: () -> Unit,
    onSyncRadar: () -> Unit,
    onBookingRefCopied: (String) -> Unit = {},
    onOpenYourPlane: (Flight) -> Unit = {},
    onOpenGatePass: (Flight) -> Unit = {},
    onOpenWeatherDetail: (Airport, AirportWeather?) -> Unit = { _, _ -> },
    onPullToMapOffsetChange: (Float) -> Unit = {}
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val cornerRadii = LocalDisplayCornerRadii.current
    val layout = rememberSkyPulseLayoutMetrics()
    val nowMs = clockNowMs
    val orderedFlights = remember(flights, nowMs) {
        FlightClock.sortForPassport(flights, nowMs)
    }
    val deviceLabel = Build.MODEL.ifBlank { "ANDROID" }.uppercase(Locale.ROOT)
    val isSamsung = remember { LiveFlightNotificationManager.isSamsungDevice() }
    val supportsPromoted = remember { LiveFlightNotificationManager.supportsPromotedLiveUpdates() }
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnExpandMap by rememberUpdatedState(onExpandMap)

    if (layout.isTabletLandscape) {
        TabletLandscapeFlightsScreen(
            orderedFlights = orderedFlights,
            selectedFlight = selectedFlight,
            activeLiveFlight = activeLiveFlight,
            isSyncingRadar = isSyncingRadar,
            hasAvailableUpdate = hasAvailableUpdate,
            hasApiKey = hasApiKey,
            useMetricUnits = useMetricUnits,
            use24HourClock = use24HourClock,
            autoLiveLeadHours = autoLiveLeadHours,
            clockNowMs = nowMs,
            airportWeather = airportWeather,
            hazeState = hazeState,
            rightPaneWidth = layout.flightsRightPaneWidth,
            deviceLabel = deviceLabel,
            isSamsung = isSamsung,
            supportsPromoted = supportsPromoted,
            onSelectFlight = onSelectFlight,
            onExpandMap = onExpandMap,
            onOpenSettings = onOpenSettings,
            onSyncRadar = onSyncRadar,
            onBookingRefCopied = onBookingRefCopied,
            onOpenYourPlane = onOpenYourPlane,
            onOpenGatePass = onOpenGatePass,
            onOpenWeatherDetail = onOpenWeatherDetail
        )
        return
    }

    // Deliberate high-effort pull-down gesture to open full Map tab (only at scroll top).
    val pullThresholdDp = AppConfig.PULL_TO_MAP_THRESHOLD_DP
    val maxVisualPullPx = with(density) { AppConfig.PULL_TO_MAP_MAX_OFFSET_DP.dp.toPx() }

    val isAtScrollTop by remember { derivedStateOf { scrollState.value == 0 } }
    var rawPullPx by remember { mutableFloatStateOf(0f) }
    val settleAnim = remember { Animatable(0f) }
    var isSettling by remember { mutableStateOf(false) }
    var thresholdHapticFired by remember { mutableStateOf(false) }

    val activePullPx by remember {
        derivedStateOf { if (isSettling) settleAnim.value else rawPullPx }
    }
    val dampedPullDp by remember(density, maxVisualPullPx) {
        derivedStateOf {
            val raw = activePullPx.coerceAtLeast(0f)
            if (raw <= 0f) 0f
            else {
                val dampedPx = pullToMapOffset(raw, maxVisualPullPx)
                with(density) { dampedPx.toDp().value }
            }
        }
    }
    val mapThresholdReached by remember {
        derivedStateOf { dampedPullDp >= pullThresholdDp }
    }
    val pullProgress by remember {
        derivedStateOf { (dampedPullDp / pullThresholdDp).coerceIn(0f, 1f) }
    }

    val latestOnPullOffsetChange by rememberUpdatedState(onPullToMapOffsetChange)
    // Wakes the map the very first frame of a Pull-to-Map drag; sleeps again when released or tab leaves.
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { PerformancePolicy.isPullToMapActive(dampedPullDp) }
            .collect { active -> latestOnPullOffsetChange(if (active) dampedPullDp else 0f) }
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { latestOnPullOffsetChange(0f) }
    }

    LaunchedEffect(mapThresholdReached, isSettling) {
        if (!isSettling) {
            if (mapThresholdReached && !thresholdHapticFired) {
                thresholdHapticFired = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            } else if (!mapThresholdReached && thresholdHapticFired) {
                thresholdHapticFired = false
            }
        }
    }

    fun settlePull(allowTrigger: Boolean, initialVelocityPxPerSec: Float = 0f) {
        if (rawPullPx <= 0f || isSettling) return
        val shouldOpenMap = allowTrigger && mapThresholdReached
        val startPx = rawPullPx
        isSettling = true
        thresholdHapticFired = false
        rawPullPx = 0f
        if (shouldOpenMap) {
            latestOnExpandMap()
        }
        scope.launch {
            try {
                settleAnim.snapTo(startPx)
                if (reducedMotion) {
                    settleAnim.snapTo(0f)
                } else {
                    settleAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = SkyPulseMotion.rubberBandSpring(),
                        initialVelocity = initialVelocityPxPerSec.coerceIn(-4000f, 4000f)
                    )
                }
            } finally {
                isSettling = false
            }
        }
    }

    val pullToMapConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && rawPullPx > 0f && available.y < 0f) {
                    val consumedY = available.y.coerceAtLeast(-rawPullPx)
                    rawPullPx = (rawPullPx + consumedY).coerceAtLeast(0f)
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && isAtScrollTop && available.y > 0f && consumed.y == 0f) {
                    if (isSettling) {
                        scope.launch { settleAnim.stop() }
                        isSettling = false
                    }
                    rawPullPx += available.y
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (rawPullPx > 0f) {
                    settlePull(allowTrigger = true, initialVelocityPxPerSec = available.y)
                    return Velocity(0f, available.y)
                }
                return Velocity.Zero
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(pullToMapConnection)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (rawPullPx > 0f && event.changes.none { it.pressed }) {
                            settlePull(allowTrigger = true)
                        }
                    }
                }
            }
    ) {
        val isCompact = maxWidth < 385.dp
        val sidePad = if (isCompact) 14.dp else 20.dp
        val mapWindowHeight = (maxHeight * 0.30f).coerceIn(180.dp, 280.dp)

        // Shared permanent top status-bar fade gradient
        TopStatusBarFade(modifier = Modifier.align(Alignment.TopCenter))

        // Smooth vertical fade from transparent upper map window into theme canvas below
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = with(density) { dampedPullDp.dp.toPx() }
                }
                .padding(top = (mapWindowHeight - 64.dp).coerceAtLeast(120.dp))
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Transparent,
                        0.18f to colors.canvas.copy(alpha = 0.88f),
                        0.32f to colors.canvas,
                        1.0f to colors.canvas
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = with(density) { dampedPullDp.dp.toPx() }
                }
                .verticalScroll(scrollState)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 128.dp + cornerRadii.bottomBarExtraBottomPadding)
        ) {
            // Top bar with SkyPulse title + semi-transparent Liquid Glass Settings Gear button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = sidePad, end = sidePad, top = 4.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontSize = if (isCompact) 22.sp else 24.sp,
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

                Spacer(Modifier.width(10.dp))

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

            // Open interactive window showing the live black MapLibre map (tap to expand full-screen)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((mapWindowHeight - 86.dp).coerceAtLeast(112.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onExpandMap
                    )
            )

            // Main Boarding Card OR Clean Empty Banner with Organic Curved Arrow Cue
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
                label = "selected_flight_card_transition"
            ) { targetId ->
                val displayed = flights.firstOrNull { it.id == targetId } ?: selectedFlight
                if (displayed != null) {
                    val isThisLive = activeLiveFlight?.id == displayed.id
                    ActiveFlightBoardingCard(
                        flight = displayed,
                        isLiveActive = isThisLive,
                        isSyncingRadar = isSyncingRadar,
                        useMetricUnits = useMetricUnits,
                        use24HourClock = use24HourClock,
                        autoLiveLeadHours = autoLiveLeadHours,
                        clockNowMs = nowMs,
                        originWeather = airportWeather[displayed.origin.iata.uppercase(Locale.ROOT)],
                        destinationWeather = airportWeather[displayed.destination.iata.uppercase(Locale.ROOT)],
                        isCompact = isCompact,
                        onSyncRadar = onSyncRadar,
                        onBookingRefCopied = onBookingRefCopied,
                        onOpenYourPlane = onOpenYourPlane,
                        onOpenGatePass = onOpenGatePass,
                        onOpenWeatherDetail = onOpenWeatherDetail,
                        modifier = Modifier.padding(horizontal = if (isCompact) 12.dp else 16.dp)
                    )
                } else {
                    EmptyFlightsGuidanceBanner(
                        hasApiKey = hasApiKey,
                        autoLiveLeadHours = autoLiveLeadHours,
                        isCompact = isCompact,
                        modifier = Modifier.padding(horizontal = if (isCompact) 12.dp else 16.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Horizontal Trip Switcher Carousel (upcoming flight first)
            if (orderedFlights.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.flights_my_flights_count, orderedFlights.size),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(orderedFlights, key = { _, item -> item.id }) { index, item ->
                        val layover = if (index > 0) {
                            val prev = orderedFlights[index - 1]
                            val bothUpcoming = !prev.isPast && !item.isPast &&
                                prev.status != FlightStatus.LANDED && item.status != FlightStatus.LANDED
                            if (bothUpcoming) FlightClock.layoverBetweenAdjacent(prev, item) else null
                        } else null
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.animateItem(placementSpec = SkyPulseMotion.spatialSpring())
                        ) {
                            if (layover != null) {
                                TripConnectionChip(layover = layover)
                            }
                            TripSwitcherMiniCard(
                                item = item,
                                isSelected = item.id == selectedFlight?.id,
                                isLive = item.id == activeLiveFlight?.id,
                                use24HourClock = use24HourClock,
                                onClick = { onSelectFlight(item.id) },
                                modifier = Modifier.width(168.dp)
                            )
                        }
                    }
                }
            }
        }

        // Subtle frosted Pull-to-Map pill revealed during deliberate downward pull at scroll top
        if (dampedPullDp > 8f) {
            val pillAlpha = ((dampedPullDp - 8f) / 36f).coerceIn(0f, 1f)
            val pillScale = 0.90f + 0.10f * pullProgress
            val pillBg by animateColorAsState(
                targetValue = if (mapThresholdReached) colors.inverseSurface else colors.cardElevated.copy(alpha = 0.88f),
                animationSpec = SkyPulseMotion.effectSpring(),
                label = "pull_map_pill_bg"
            )
            val pillFg by animateColorAsState(
                targetValue = if (mapThresholdReached) colors.inverseOnSurface else colors.textPrimary,
                animationSpec = SkyPulseMotion.effectSpring(),
                label = "pull_map_pill_fg"
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = (16f + dampedPullDp * 0.34f).coerceAtMost(72f).dp)
                    .graphicsLayer {
                        alpha = pillAlpha
                        scaleX = pillScale
                        scaleY = pillScale
                    }
            ) {
                if (mapThresholdReached) {
                    Surface(
                        color = pillBg,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, colors.inverseSurface)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = null,
                                tint = pillFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.flights_pull_release),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = pillFg
                            )
                        }
                    }
                } else {
                    AdaptiveFrostedCard(
                        shape = RoundedCornerShape(50),
                        hazeState = hazeState,
                        borderColor = colors.cardBorder
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = pillFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.flights_pull_more),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = pillFg
                            )
                        }
                    }
                }
            }
        }

        // Smooth top fade scrim under status bar when scrolled
        val topFadeAlpha by animateFloatAsState(
            targetValue = (scrollState.value / 120f).coerceIn(0f, 1f),
            animationSpec = SkyPulseMotion.effectSpring(),
            label = "flights_top_fade"
        )
        if (topFadeAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.canvas.copy(alpha = 0.94f * topFadeAlpha),
                                colors.canvas.copy(alpha = 0.55f * topFadeAlpha),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
    }
}
