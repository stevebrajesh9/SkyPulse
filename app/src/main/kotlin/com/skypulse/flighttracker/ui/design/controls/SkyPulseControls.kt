package com.skypulse.flighttracker.ui.design.controls

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.design.haptics.rememberSkyPulseHaptics
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import java.util.Locale
import com.skypulse.flighttracker.ui.design.theme.LocalSkyPulseColors

@Composable
fun SheetHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            if (onBack != null) {
                Surface(
                    onClick = onBack,
                    color = colors.cardElevated,
                    shape = CircleShape,
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
            }
            androidx.compose.foundation.layout.Column {
                Text(
                    text = title,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    letterSpacing = (-0.5).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (onClose != null) {
            Spacer(Modifier.width(8.dp))
            val closeInteraction = remember { MutableInteractionSource() }
            Surface(
                onClick = onClose,
                interactionSource = closeInteraction,
                color = colors.cardElevated,
                shape = CircleShape,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .size(34.dp)
                    .bouncyPress(closeInteraction, pressedScale = 0.90f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun <T> SegmentedPillSelector(
    items: List<T>,
    selected: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 36.dp
) {
    val colors = SkyPulseTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.cardElevated, RoundedCornerShape(12.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.inverseSurface else Color.Transparent,
                animationSpec = SkyPulseMotion.effectSpring(),
                label = "seg_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.inverseOnSurface else colors.textSecondary,
                animationSpec = SkyPulseMotion.effectSpring(),
                label = "seg_fg"
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(height)
                    .clip(RoundedCornerShape(9.dp))
                    .background(bg)
                    .clickable { onSelect(item) }
            ) {
                Text(
                    text = labelFor(item),
                    fontSize = if (items.size >= 4) 11.sp else 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun skyPulseTextFieldColors(focusedAccent: Color = SkyPulseTheme.colors.cyan) =
    OutlinedTextFieldDefaults.colors(
        focusedBorderColor = focusedAccent,
        unfocusedBorderColor = SkyPulseTheme.colors.cardBorder,
        focusedContainerColor = SkyPulseTheme.colors.cardSurface,
        unfocusedContainerColor = SkyPulseTheme.colors.cardSurface,
        focusedTextColor = SkyPulseTheme.colors.textPrimary,
        unfocusedTextColor = SkyPulseTheme.colors.textPrimary,
        focusedLabelColor = focusedAccent,
        unfocusedLabelColor = SkyPulseTheme.colors.textSecondary,
        cursorColor = focusedAccent
    )

/**
 * Compact status/metadata pill styled strictly with `LocalSkyPulseColors`.
 */
@Composable
fun SkyPulseBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = SkyPulseTheme.colors.cardElevated,
    contentColor: Color = SkyPulseTheme.colors.textPrimary,
    borderColor: Color? = SkyPulseTheme.colors.cardBorder
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        border = borderColor?.let { BorderStroke(1.dp, it) },
        modifier = modifier
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Shared airport lookup chip displaying bold IATA code and optional city label.
 */
@Composable
fun AirportCodeChip(
    iata: String,
    modifier: Modifier = Modifier,
    city: String? = null,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = SkyPulseTheme.colors
    val container = if (selected) colors.inverseSurface else colors.cardElevated
    val primary = if (selected) colors.inverseOnSurface else colors.textPrimary
    val secondary = if (selected) colors.inverseOnSurface.copy(alpha = 0.78f) else colors.textSecondary
    val border = if (selected) null else BorderStroke(1.dp, colors.cardBorder)

    val chipContent: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Text(
                text = iata.uppercase(Locale.ENGLISH),
                color = primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (!city.isNullOrBlank()) {
                Text(
                    text = city,
                    color = secondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            color = container,
            shape = RoundedCornerShape(10.dp),
            border = border,
            modifier = modifier
        ) { chipContent() }
    } else {
        Surface(
            color = container,
            shape = RoundedCornerShape(10.dp),
            border = border,
            modifier = modifier
        ) { chipContent() }
    }
}

/**
 * High-contrast monochrome primary action button matching SkyPulse's Light/Dark visual system.
 */
@Composable
fun SkyPulsePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val colors = SkyPulseTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.inverseSurface,
            contentColor = colors.inverseOnSurface,
            disabledContainerColor = colors.cardElevated,
            disabledContentColor = colors.textMuted
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        modifier = modifier.bouncyPress(interaction, pressedScale = 0.97f)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Apple iOS 26-inspired tactile liquid toggle switch supporting BOTH crisp tap and 1:1 finger-tracking drag:
 * - Touching down morphs the thumb into a glossy elongated liquid pill.
 * - Dragging horizontally slides the thumb 1:1 with your finger while continuously blending track/thumb colors
 *   and emitting a subtle midpoint haptic tick as you cross 50%.
 * - In REDdOt theme (`colors.isRedDot`), checked state uses the white track with REDdOt crimson (`#D71921`) inner thumb;
 *   Light & Dark themes keep green track + white/black thumb.
 * - Honors [LocalReducedMotion] by collapsing motion to an instant snap.
 */
@Composable
fun SkyPulseSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val haptics = rememberSkyPulseHaptics()
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val latestChecked by rememberUpdatedState(checked)
    val latestOnCheckedChange by rememberUpdatedState(onCheckedChange)

    val trackWidth = 52.dp
    val trackHeight = 30.dp
    val thumbHeight = 24.dp
    val thumbInset = 3.dp
    val restThumbWidth = 24.dp
    val pressedThumbWidth = 31.dp

    var isInteracting by remember { mutableStateOf(false) }
    val progressAnim = remember { Animatable(if (checked) 1f else 0f) }

    LaunchedEffect(checked, reducedMotion) {
        val target = if (checked) 1f else 0f
        if (!isInteracting && progressAnim.targetValue != target) {
            if (reducedMotion) {
                progressAnim.snapTo(target)
            } else {
                progressAnim.animateTo(
                    targetValue = target,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f)
                )
            }
        }
    }

    val progress = progressAnim.value.coerceIn(0f, 1f)
    val thumbWidth by animateDpAsState(
        targetValue = if (isInteracting && !reducedMotion) pressedThumbWidth else restThumbWidth,
        animationSpec = SkyPulseMotion.toggleThumbSpec(reducedMotion),
        label = "liquid_switch_thumb_w"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (isInteracting && !reducedMotion) 1.06f else 1.0f,
        animationSpec = SkyPulseMotion.toggleThumbSpec(reducedMotion),
        label = "liquid_switch_thumb_scale"
    )

    val maxTravelDp = (trackWidth - thumbWidth - thumbInset * 2).coerceAtLeast(0.dp)
    val maxTravelPx = with(density) { (trackWidth - restThumbWidth - thumbInset * 2).toPx().coerceAtLeast(1f) }
    val thumbOffsetX = thumbInset + maxTravelDp * progress

    val checkedTrack = colors.emerald
    val uncheckedTrack = colors.cardElevated
    val checkedBorder = colors.emerald
    val uncheckedBorder = colors.cardBorder
    // REDdOt uses signature crimson (#D71921 via colors.cyan) inside the white toggle track;
    // Light & Dark keep green track + white/black thumb.
    val checkedThumb = if (colors.isRedDot) colors.cyan else colors.inverseOnSurface
    val uncheckedThumb = colors.textSecondary

    val trackColor = lerp(uncheckedTrack, checkedTrack, progress)
    val borderColor = lerp(uncheckedBorder, checkedBorder, progress)
    val thumbColor = lerp(uncheckedThumb, checkedThumb, progress)

    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, borderColor, CircleShape)
            .semantics { role = Role.Switch }
            .pointerInput(enabled, reducedMotion, maxTravelPx) {
                if (!enabled) return@pointerInput
                val touchSlopPx = viewConfiguration.touchSlop * 0.6f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isInteracting = true
                    var totalDragX = 0f
                    var didDrag = false
                    var lastHalfState = progressAnim.value >= 0.5f

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val dx = change.position.x - change.previousPosition.x
                        totalDragX += dx
                        if (abs(totalDragX) > touchSlopPx) {
                            didDrag = true
                        }
                        if (didDrag && dx != 0f) {
                            change.consume()
                            val nextProgress = (progressAnim.value + dx / maxTravelPx).coerceIn(0f, 1f)
                            val crossedHalf = (nextProgress >= 0.5f) != lastHalfState
                            if (crossedHalf) {
                                lastHalfState = nextProgress >= 0.5f
                                haptics.tick()
                            }
                            scope.launch { progressAnim.snapTo(nextProgress) }
                        }
                    }

                    val nextChecked = if (didDrag) progressAnim.value >= 0.5f else !latestChecked
                    isInteracting = false
                    if (nextChecked != latestChecked) {
                        haptics.toggle(nextChecked)
                        latestOnCheckedChange(nextChecked)
                    }
                    scope.launch {
                        val target = if (nextChecked) 1f else 0f
                        if (reducedMotion) {
                            progressAnim.snapTo(target)
                        } else {
                            progressAnim.animateTo(
                                targetValue = target,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f)
                            )
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffsetX)
                .graphicsLayer {
                    scaleX = thumbScale
                    scaleY = thumbScale
                }
                .size(width = thumbWidth, height = thumbHeight)
                .clip(CircleShape)
                .background(thumbColor)
                .then(
                    if (isInteracting && !reducedMotion) {
                        Modifier.border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.12f)
                                )
                            ),
                            shape = CircleShape
                        )
                    } else {
                        Modifier
                    }
                )
        )
    }
}

/**
 * Reusable flight date selector combining quick chips (`Today`, `Tomorrow`, `+2d`) with a
 * prominent `Pick Date` pill that opens a theme-matched Material 3 calendar [DatePickerDialog]
 * supporting any past or future date with zero theme clash.
 */
