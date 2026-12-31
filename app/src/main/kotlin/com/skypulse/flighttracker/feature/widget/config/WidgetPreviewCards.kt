package com.skypulse.flighttracker.feature.widget.config

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme
import com.skypulse.flighttracker.feature.widget.theme.WidgetFormFactor
import com.skypulse.flighttracker.feature.widget.theme.WidgetPalette
import com.skypulse.flighttracker.feature.widget.theme.WidgetTheme
import com.skypulse.flighttracker.feature.widget.theme.WidgetThemeResolver

/** Miniature of the selected form factor rendered with the chosen [WidgetPalette]. */
@Composable
internal fun WidgetLivePreviewCard(
    snapshot: PreviewFlightSnapshot,
    palette: WidgetPalette,
    formFactor: WidgetFormFactor
) {
    val bg = Color(palette.backgroundArgb)
    val elevated = Color(palette.surfaceElevatedArgb)
    val border = Color(palette.borderArgb)
    val primary = Color(palette.primaryTextArgb)
    val secondary = Color(palette.secondaryTextArgb)
    val muted = Color(palette.mutedTextArgb)
    val pillBg = Color(palette.pillBgArgb)
    val statusColor = Color(WidgetThemeResolver.resolveStatusColorArgb(palette, snapshot.status, snapshot.isOnTime))
    val trackRemaining = Color(palette.trackRemainingArgb)
    val progress = (snapshot.progressPercent / 100f).coerceIn(0.05f, 0.95f)
    val corner = formFactor.cornerRadiusDp.dp

    when (formFactor) {
        WidgetFormFactor.SIZE_2X1 -> {
            Surface(
                color = bg,
                shape = RoundedCornerShape(percent = 50),
                border = BorderStroke(1.dp, border),
                modifier = Modifier
                    .width(184.dp)
                    .height(84.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(snapshot.flightNumber, color = secondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.weight(1f))
                        Text(snapshot.shortStatus, color = statusColor, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Spacer(Modifier.height(1.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(snapshot.originIata, color = primary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Spacer(Modifier.width(7.dp))
                        PreviewTrack(progress = progress, statusColor = statusColor, remainingColor = trackRemaining, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(7.dp))
                        Text(snapshot.destIata, color = primary, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Spacer(Modifier.height(1.dp))
                    Text(
                        text = snapshot.pillSubline,
                        color = secondary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
        WidgetFormFactor.SIZE_2X2 -> {
            Surface(
                color = bg,
                shape = RoundedCornerShape(corner),
                border = BorderStroke(1.dp, border),
                modifier = Modifier
                    .size(176.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(pillBg)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(snapshot.flightNumber, color = primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.weight(1f))
                        Text(snapshot.shortStatus, color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Column {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(snapshot.originIata, color = primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text(snapshot.destIata, color = primary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(6.dp))
                        PreviewTrack(progress = progress, statusColor = statusColor, remainingColor = trackRemaining, modifier = Modifier.fillMaxWidth())
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(snapshot.depTime, color = secondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (snapshot.gate != "—") "Gate ${snapshot.gate}" else snapshot.arrTime,
                            color = muted,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
        WidgetFormFactor.SIZE_4X2, WidgetFormFactor.SIZE_4X3 -> {
            val isExpanded = formFactor == WidgetFormFactor.SIZE_4X3
            Surface(
                color = bg,
                shape = RoundedCornerShape(corner),
                border = BorderStroke(1.dp, border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(pillBg)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(snapshot.flightNumber, color = primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(snapshot.statusLabel, color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(snapshot.countdown, color = secondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                snapshot.originIata,
                                color = primary,
                                fontSize = if (isExpanded) 26.sp else 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(snapshot.depTime, color = secondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(Modifier.width(12.dp))
                        PreviewTrack(progress = progress, statusColor = statusColor, remainingColor = trackRemaining, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                snapshot.destIata,
                                color = primary,
                                fontSize = if (isExpanded) 26.sp else 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(snapshot.arrTime, color = secondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }

                    if (isExpanded) {
                        Spacer(Modifier.height(6.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(snapshot.originCity, color = muted, fontSize = 10.sp)
                            Spacer(Modifier.weight(1f))
                            Text(snapshot.duration, color = secondary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.weight(1f))
                            Text(snapshot.destCity, color = muted, fontSize = 10.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(border))
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.widget_meta_terminal), color = muted, fontSize = 9.sp)
                                Text(snapshot.terminal, color = primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.widget_meta_gate), color = muted, fontSize = 9.sp)
                                Text(snapshot.gate, color = primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(snapshot.seatOrBeltLabel, color = muted, fontSize = 9.sp)
                                Text(snapshot.seatOrBeltValue, color = primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(elevated)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(snapshot.bottomLeft, color = primary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        Text(snapshot.bottomRight, color = muted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun PreviewTrack(
    progress: Float,
    statusColor: Color,
    remainingColor: Color,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .weight(progress)
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(statusColor)
        )
        Icon(
            imageVector = Icons.Rounded.Flight,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier
                .size(16.dp)
                .rotate(90f)
        )
        Box(
            modifier = Modifier
                .weight(1f - progress)
                .height(3.dp)
                .clip(RoundedCornerShape(50))
                .background(remainingColor)
        )
    }
}

@Composable
internal fun ThemeOptionCard(
    theme: WidgetTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    Surface(
        color = if (selected) colors.cardElevated else colors.cardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) colors.textPrimary else colors.cardBorder
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .border(1.dp, colors.cardBorder, CircleShape)
                    .background(
                        when (theme) {
                            WidgetTheme.TRANSPARENT -> Color(0x883A4150)
                            WidgetTheme.BLACK -> Color(0xFF0A0A0C)
                            WidgetTheme.WHITE -> Color(0xFFFFFFFF)
                            WidgetTheme.RED_DOT -> Color(0xFF000000)
                            WidgetTheme.SYSTEM -> Color(0xFF7B818E)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when (theme) {
                    WidgetTheme.SYSTEM -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFF0A0A0C)))
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFFFFFFFF)))
                        }
                    }
                    WidgetTheme.RED_DOT -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFF000000)))
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0xFFD71921)))
                        }
                    }
                    WidgetTheme.TRANSPARENT -> {
                        Row(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0x664A5568)))
                            Box(modifier = Modifier.weight(1f).fillMaxSize().background(Color(0x88CBD5E1)))
                        }
                    }
                    else -> Unit
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (theme == WidgetTheme.WHITE) Color(0xFF0A0A0C) else Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = stringResource(
                    when (theme) {
                        WidgetTheme.TRANSPARENT -> R.string.widget_theme_glass
                        WidgetTheme.BLACK -> R.string.widget_theme_black
                        WidgetTheme.WHITE -> R.string.widget_theme_white
                        WidgetTheme.RED_DOT -> R.string.widget_theme_reddot
                        WidgetTheme.SYSTEM -> R.string.widget_theme_system
                    }
                ),
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
            Text(
                text = when (theme) {
                    WidgetTheme.TRANSPARENT -> stringResource(R.string.widget_theme_sub_glass)
                    WidgetTheme.BLACK -> "#0A0A0C"
                    WidgetTheme.WHITE -> "#FFFFFF"
                    WidgetTheme.RED_DOT -> "#D71921"
                    WidgetTheme.SYSTEM -> stringResource(R.string.widget_theme_sub_auto)
                },
                color = colors.textMuted,
                fontSize = 9.sp,
                maxLines = 1
            )
        }
    }
}