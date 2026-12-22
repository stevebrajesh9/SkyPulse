package com.skypulse.flighttracker.ui.design.controls

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.skypulse.flighttracker.core.config.AppConfig
import com.skypulse.flighttracker.feature.settings.airlabs.logic.AirLabsOnboardingLogic
import com.skypulse.flighttracker.core.updater.AppUpdateState
import com.skypulse.flighttracker.feature.importexport.share.FlightShareCodec
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateController
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateControllerFactory
import com.skypulse.flighttracker.core.updater.PlayStoreUpdateState
import com.skypulse.flighttracker.feature.importexport.share.SharedFlightPayload
import com.skypulse.flighttracker.feature.live.scheduler.FlightLiveScheduler
import com.skypulse.flighttracker.feature.live.notification.LiveFlightNotificationManager
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.ui.animation.launch.ColdStartAnimationGuard
import com.skypulse.flighttracker.ui.animation.launch.ColdStartLaunchOverlay
import com.skypulse.flighttracker.core.state.SkyPulseViewModel
import com.skypulse.flighttracker.core.state.StatusBanner
import com.skypulse.flighttracker.feature.addflight.sheet.AddFlightBottomSheet
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.app.LauncherShortcuts
import com.skypulse.flighttracker.app.ShortcutDestination
import com.skypulse.flighttracker.feature.addflight.sheet.AddFlightInitialMode
import com.skypulse.flighttracker.feature.settings.airlabs.ui.AirLabsOnboardingSheet
import com.skypulse.flighttracker.ui.design.sheets.AppleSheetOverlay
import com.skypulse.flighttracker.feature.settings.attributions.AttributionsSheet
import com.skypulse.flighttracker.ui.design.surface.LiquidGlassCircleButton
import com.skypulse.flighttracker.ui.design.surface.LiquidGlassSurface
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii
import com.skypulse.flighttracker.feature.map.renderer.MapTileSource
import com.skypulse.flighttracker.ui.design.surface.ProvideDisplayCornerRadii
import com.skypulse.flighttracker.feature.map.renderer.SkyPulseMapView
import com.skypulse.flighttracker.feature.flights.screen.FlightsScreen
import com.skypulse.flighttracker.feature.map.hud.MapScreen
import com.skypulse.flighttracker.feature.passport.screen.PassportScreen
import com.skypulse.flighttracker.feature.settings.screen.SettingsScreen
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.ProvideReducedBlur
import com.skypulse.flighttracker.ui.animation.specs.ProvideReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.design.theme.applySkyPulseSystemBarAppearance
import com.skypulse.flighttracker.ui.design.theme.enableSkyPulseEdgeToEdge
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.design.theme.rememberSkyPulseLayoutMetrics
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import com.skypulse.flighttracker.app.SkyPulseTab

/**
 * Apple iOS 26 / 27 Liquid Glass Bottom Bar:
 *  - Left translucent capsule holds the 3 tabs with **slide-to-select** scrubbing + lens expansion + haptics.
 *  - Right standalone circular Liquid Glass Search pill opens Add / Search Flight.
 *  - Icons and labels use `includeFontPadding = false` to sit optically dead-center inside the pill.
 */
@Composable
internal fun AppleLiquidGlassBottomBar(
    currentTab: SkyPulseTab,
    hazeState: HazeState,
    onSelectTab: (SkyPulseTab) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    compactRightAligned: Boolean = false
) {
    val colors = SkyPulseTheme.colors
    val tabs = SkyPulseTab.entries
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val compactLabelStyle = remember {
        TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
    }
    val pillHeight = if (compactRightAligned) 56.dp else 62.dp
    val searchSize = if (compactRightAligned) 56.dp else 62.dp

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(if (compactRightAligned) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: 3-Tab Slide-to-Select Liquid Glass Pill (real Haze blur, zero shadow artifacts)
        LiquidGlassSurface(
            shape = RoundedCornerShape(50),
            hazeState = hazeState,
            modifier = Modifier
                .then(if (compactRightAligned) Modifier.width(292.dp) else Modifier.weight(1f))
                .height(pillHeight)
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 5.dp, vertical = 5.dp)
            ) {
                val slotWidthDp = maxWidth / tabs.size
                val slotWidthPx = with(density) { slotWidthDp.toPx() }
                val maxOffsetPx = (slotWidthPx * (tabs.size - 1)).coerceAtLeast(0f)
                val reducedMotion = LocalReducedMotion.current
                val barScope = rememberCoroutineScope()

                var isDragging by remember { mutableStateOf(false) }
                val lensOffsetPx = remember { Animatable(currentTab.ordinal * slotWidthPx) }
                val latestTab by rememberUpdatedState(currentTab)
                val latestOnSelectTab by rememberUpdatedState(onSelectTab)

                // Re-sync pill position whenever tab changes externally or bar width changes
                LaunchedEffect(currentTab, slotWidthPx, isDragging, reducedMotion) {
                    if (!isDragging) {
                        val targetPx = (currentTab.ordinal * slotWidthPx).coerceIn(0f, maxOffsetPx)
                        if (reducedMotion || slotWidthPx <= 0f) {
                            lensOffsetPx.snapTo(targetPx)
                        } else {
                            lensOffsetPx.animateTo(
                                targetValue = targetPx,
                                animationSpec = SkyPulseMotion.snappySpring()
                            )
                        }
                    }
                }
                val lensScaleX by animateFloatAsState(
                    targetValue = if (isDragging) 1.07f else 1.0f,
                    animationSpec = if (reducedMotion) snap() else SkyPulseMotion.snappySpring(),
                    label = "lens_scale_x"
                )
                val lensScaleY by animateFloatAsState(
                    targetValue = if (isDragging) 1.04f else 1.0f,
                    animationSpec = if (reducedMotion) snap() else SkyPulseMotion.snappySpring(),
                    label = "lens_scale_y"
                )

                val currentOffsetPx = lensOffsetPx.value.coerceIn(0f, maxOffsetPx)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(slotWidthPx, maxOffsetPx, reducedMotion) {
                            val tracker = VelocityTracker()
                            detectHorizontalDragGestures(
                                onDragStart = { startOffset ->
                                    isDragging = true
                                    tracker.resetTracking()
                                    val snappedStart = (startOffset.x - slotWidthPx * 0.5f).coerceIn(0f, maxOffsetPx)
                                    barScope.launch { lensOffsetPx.snapTo(snappedStart) }
                                    val idx = (snappedStart / slotWidthPx.coerceAtLeast(1f)).roundToInt().coerceIn(0, tabs.lastIndex)
                                    if (tabs[idx] != latestTab) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnSelectTab(tabs[idx])
                                    }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    val next = (lensOffsetPx.value + dragAmount).coerceIn(0f, maxOffsetPx)
                                    barScope.launch { lensOffsetPx.snapTo(next) }
                                    val idx = (next / slotWidthPx.coerceAtLeast(1f)).roundToInt().coerceIn(0, tabs.lastIndex)
                                    if (tabs[idx] != latestTab) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        latestOnSelectTab(tabs[idx])
                                    }
                                },
                                onDragEnd = {
                                    val velocityX = tracker.calculateVelocity().x
                                    val targetPx = (latestTab.ordinal * slotWidthPx).coerceIn(0f, maxOffsetPx)
                                    isDragging = false
                                    barScope.launch {
                                        if (reducedMotion) {
                                            lensOffsetPx.snapTo(targetPx)
                                        } else {
                                            lensOffsetPx.animateTo(
                                                targetValue = targetPx,
                                                animationSpec = SkyPulseMotion.snappySpring(),
                                                initialVelocity = velocityX.coerceIn(-4500f, 4500f)
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    val targetPx = (latestTab.ordinal * slotWidthPx).coerceIn(0f, maxOffsetPx)
                                    isDragging = false
                                    barScope.launch {
                                        if (reducedMotion) lensOffsetPx.snapTo(targetPx)
                                        else lensOffsetPx.animateTo(targetPx, SkyPulseMotion.snappySpring())
                                    }
                                }
                            )
                        }
                ) {
                    // Gliding Liquid Glass Active Lens Capsule with subtle top rim
                    Surface(
                        color = colors.glassPillActiveLens,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(0.6.dp, colors.glassPillLensBorder),
                        modifier = Modifier
                            .offset { IntOffset(currentOffsetPx.roundToInt(), 0) }
                            .width(slotWidthDp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = lensScaleX
                                scaleY = lensScaleY
                            }
                    ) {}

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEach { tab ->
                            val selected = tab == currentTab
                            val interaction = remember { MutableInteractionSource() }
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.10f else 1.0f,
                                animationSpec = SkyPulseMotion.snappySpring(),
                                label = "tab_icon_scale_${tab.name}"
                            )
                            val tint by animateColorAsState(
                                targetValue = if (selected) colors.cyan else colors.textPrimary.copy(alpha = 0.80f),
                                animationSpec = SkyPulseMotion.effectSpring(),
                                label = "tab_tint_${tab.name}"
                            )

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .bouncyPress(interaction, pressedScale = 0.93f)
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = null,
                                        role = Role.Tab
                                    ) {
                                        if (!selected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(tab)
                                        }
                                    }
                                    .padding(top = 2.dp)
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = stringResource(tab.labelRes()),
                                    tint = tint,
                                    modifier = Modifier
                                        .size(21.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = stringResource(tab.labelRes()),
                                    style = compactLabelStyle,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = tint,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right: Separated Circular Liquid Glass Search Pill (real Haze blur, zero shadow artifacts)
        LiquidGlassCircleButton(
            icon = Icons.Rounded.Search,
            contentDescription = stringResource(R.string.cd_search_or_add),
            size = searchSize,
            iconSize = if (compactRightAligned) 22.dp else 25.dp,
            hazeState = hazeState,
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenSearch()
            }
        )
    }
}

/**
 * Semi-translucent Liquid Glass floating status banner matching the bottom nav pill & Settings
 * gear button. Caches the last non-null [StatusBanner] so the pill keeps its full text & width
 * throughout the entire exit animation, and supports tap or swipe-up to dismiss early.
 */
@Composable
internal fun FloatingStatusBanner(
    statusBanner: StatusBanner?,
    hazeState: HazeState,
    onUndoDelete: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    var lastNonNullBanner by remember { mutableStateOf<StatusBanner?>(null) }
    SideEffect {
        if (statusBanner != null) lastNonNullBanner = statusBanner
    }
    val displayBanner = statusBanner ?: lastNonNullBanner
    val bannerShape = RoundedCornerShape(26.dp)

    AnimatedVisibility(
        visible = statusBanner != null,
        enter = if (reducedMotion) {
            fadeIn(tween(0))
        } else {
            slideInVertically(SkyPulseMotion.bannerEnterSpring()) { -it / 2 } +
                scaleIn(initialScale = 0.94f, animationSpec = SkyPulseMotion.bannerEnterSpring()) +
                fadeIn(SkyPulseMotion.bannerFadeTween())
        },
        exit = if (reducedMotion) {
            fadeOut(tween(0))
        } else {
            slideOutVertically(SkyPulseMotion.bannerExitTween()) { -it / 2 } +
                scaleOut(targetScale = 0.96f, animationSpec = SkyPulseMotion.bannerExitTween()) +
                fadeOut(SkyPulseMotion.bannerFadeTween())
        },
        modifier = modifier
    ) {
        LiquidGlassSurface(
            shape = bannerShape,
            hazeState = hazeState,
            modifier = Modifier
                .animateContentSize(animationSpec = if (reducedMotion) snap() else SkyPulseMotion.utilitySpring())
                .pointerInput(Unit) {
                    var cumulativeDragY = 0f
                    detectVerticalDragGestures(
                        onDragStart = { cumulativeDragY = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            cumulativeDragY += dragAmount
                            if (cumulativeDragY < -28f) onDismiss()
                        }
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                AnimatedContent(
                    targetState = displayBanner,
                    contentKey = { it?.id },
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    },
                    label = "status_banner_content"
                ) { banner ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.emerald)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = banner?.message.orEmpty(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        val actionText = when {
                            banner?.canUndoDelete == true -> stringResource(R.string.action_undo)
                            !banner?.actionLabel.isNullOrBlank() -> banner.actionLabel
                            else -> null
                        }
                        if (actionText != null) {
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = {
                                    when {
                                        banner?.canUndoDelete == true -> onUndoDelete()
                                        banner?.opensSettings == true -> onOpenSettings()
                                        else -> onDismiss()
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = actionText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.emerald
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
