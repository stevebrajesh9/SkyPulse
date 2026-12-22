package com.skypulse.flighttracker.feature.widget.layouts

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.glance.unit.ColorProvider as FixedColorProvider
import com.skypulse.flighttracker.app.MainActivity
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.AppLanguageManager
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import kotlinx.serialization.json.Json
import java.io.File
import com.skypulse.flighttracker.feature.widget.theme.GlanceWidgetColors
import com.skypulse.flighttracker.feature.widget.theme.WidgetPalette
import com.skypulse.flighttracker.feature.widget.theme.WidgetThemeResolver

@Composable
internal fun Medium4x2FlightBody(
    context: Context,
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    palette: WidgetPalette,
    innerRadius: Dp,
    use24HourClock: Boolean = true
) {
    val statusColor = widgetColors.statusColor(flight.status, flight.isOnTime)
    val statusColorArgb = WidgetThemeResolver.resolveStatusColorArgb(palette, flight.status, flight.isOnTime)
    val trackBmp = renderProgressTrackBitmap(
        context = context,
        widthPx = 320,
        heightPx = 34,
        progressPercent = flight.progressPercent,
        activeColorArgb = statusColorArgb.toInt(),
        trackColorArgb = palette.trackRemainingArgb.toInt()
    )

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WidgetHeaderRow(flight = flight, widgetColors = widgetColors, statusColor = statusColor, innerRadius = innerRadius)
        Spacer(GlanceModifier.height(8.dp))
        WidgetRouteRow(flight = flight, widgetColors = widgetColors, trackBmp = trackBmp, iataSizeSp = 22, use24HourClock = use24HourClock)
        Spacer(GlanceModifier.height(8.dp))
        WidgetBottomStrip(flight = flight, widgetColors = widgetColors)
    }
}

@Composable
internal fun Expanded4x3FlightBody(
    context: Context,
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    palette: WidgetPalette,
    innerRadius: Dp,
    use24HourClock: Boolean = true
) {
    val statusColor = widgetColors.statusColor(flight.status, flight.isOnTime)
    val statusColorArgb = WidgetThemeResolver.resolveStatusColorArgb(palette, flight.status, flight.isOnTime)
    val trackBmp = renderProgressTrackBitmap(
        context = context,
        widthPx = 360,
        heightPx = 36,
        progressPercent = flight.progressPercent,
        activeColorArgb = statusColorArgb.toInt(),
        trackColorArgb = palette.trackRemainingArgb.toInt()
    )

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WidgetHeaderRow(flight = flight, widgetColors = widgetColors, statusColor = statusColor, innerRadius = innerRadius)
        Spacer(GlanceModifier.height(10.dp))
        WidgetRouteRow(flight = flight, widgetColors = widgetColors, trackBmp = trackBmp, iataSizeSp = 26, use24HourClock = use24HourClock)
        Spacer(GlanceModifier.height(6.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                text = flight.origin.city.ifBlank { flight.origin.name },
                style = TextStyle(color = widgetColors.mutedText, fontSize = 11.sp),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = flight.formattedDuration,
                style = TextStyle(color = widgetColors.secondaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = flight.destination.city.ifBlank { flight.destination.name },
                style = TextStyle(color = widgetColors.mutedText, fontSize = 11.sp),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.height(10.dp))
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(1.dp)
                .background(widgetColors.border)
        ) {}
        Spacer(GlanceModifier.height(8.dp))
        val locCtx = AppLanguageManager.localizedContext(LocalContext.current)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExpandedMetaCell(
                label = locCtx.getString(R.string.widget_meta_terminal),
                value = flight.shortTerminal,
                widgetColors = widgetColors,
                modifier = GlanceModifier.defaultWeight()
            )
            ExpandedMetaCell(
                label = locCtx.getString(R.string.widget_meta_gate),
                value = flight.gate.ifBlank { "—" },
                widgetColors = widgetColors,
                modifier = GlanceModifier.defaultWeight()
            )
            ExpandedMetaCell(
                label = if (flight.baggageBelt.isNotBlank()) {
                    locCtx.getString(R.string.widget_meta_belt)
                } else {
                    locCtx.getString(R.string.widget_meta_seat)
                },
                value = flight.baggageBelt.ifBlank { flight.seat.ifBlank { "—" } },
                widgetColors = widgetColors,
                modifier = GlanceModifier.defaultWeight()
            )
        }
        Spacer(GlanceModifier.height(8.dp))
        WidgetBottomStrip(flight = flight, widgetColors = widgetColors)
    }
}

@Composable
internal fun ExpandedMetaCell(
    label: String,
    value: String,
    widgetColors: GlanceWidgetColors,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = TextStyle(color = widgetColors.mutedText, fontSize = 9.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
        Text(
            text = value,
            style = TextStyle(color = widgetColors.primaryText, fontSize = 13.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
    }
}

@Composable
internal fun WidgetHeaderRow(
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    statusColor: ColorProvider,
    innerRadius: Dp
) {
    val locCtx = AppLanguageManager.localizedContext(LocalContext.current)
    val badgeText = when {
        flight.status == FlightStatus.CANCELLED -> locCtx.getString(R.string.widget_badge_cancelled)
        !flight.isOnTime && flight.delayMinutes > 0 -> locCtx.getString(R.string.widget_badge_delay, flight.delayMinutes)
        flight.status == FlightStatus.BOARDING -> locCtx.getString(R.string.widget_badge_boarding)
        flight.status == FlightStatus.LANDED -> locCtx.getString(R.string.widget_badge_landed)
        flight.status == FlightStatus.IN_FLIGHT || flight.status == FlightStatus.APPROACH -> locCtx.getString(R.string.widget_badge_in_flight)
        else -> locCtx.getString(R.string.widget_badge_on_time)
    }

    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = flight.flightNumber,
            style = TextStyle(color = widgetColors.pillText, fontSize = 11.sp, fontWeight = FontWeight.Bold),
            modifier = GlanceModifier
                .background(widgetColors.pillBg)
                .cornerRadius(innerRadius.coerceAtMost(8.dp))
                .padding(horizontal = 7.dp, vertical = 3.dp),
            maxLines = 1
        )
        Spacer(GlanceModifier.width(6.dp))
        Text(
            text = badgeText,
            style = TextStyle(color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(GlanceModifier.defaultWeight())
        Text(
            text = flight.formattedTimeRemaining,
            style = TextStyle(color = widgetColors.secondaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
    }
}

@Composable
internal fun WidgetRouteRow(
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    trackBmp: Bitmap,
    iataSizeSp: Int,
    use24HourClock: Boolean = true
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                text = flight.origin.iata,
                style = TextStyle(
                    color = widgetColors.primaryText,
                    fontSize = iataSizeSp.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Text(
                text = flight.formatDepartureTime(use24HourClock),
                style = TextStyle(
                    color = widgetColors.secondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.width(10.dp))
        Image(
            provider = ImageProvider(trackBmp),
            contentDescription = "Flight progress ${flight.progressPercent}%",
            contentScale = ContentScale.Fit,
            modifier = GlanceModifier.defaultWeight().height(20.dp)
        )
        Spacer(GlanceModifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = flight.destination.iata,
                style = TextStyle(
                    color = widgetColors.primaryText,
                    fontSize = iataSizeSp.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Text(
                text = FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock),
                style = TextStyle(
                    color = widgetColors.secondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun WidgetBottomStrip(
    flight: Flight,
    widgetColors: GlanceWidgetColors
) {
    val leftParts = buildList {
        flight.shortTerminal.takeIf { it != "—" }?.let { add(it) }
        if (flight.gate.isNotBlank()) add("Gate ${flight.gate}")
        if (isEmpty() && flight.baggageBelt.isNotBlank()) add("Belt ${flight.baggageBelt}")
        if (isEmpty()) add(flight.flightDate)
    }
    val rightText = flight.displayAircraftLabel.ifBlank { flight.flightDate }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(widgetColors.surfaceElevated)
            .cornerRadius(9.dp)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = leftParts.joinToString(" · "),
            style = TextStyle(color = widgetColors.primaryText, fontSize = 10.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
        Spacer(GlanceModifier.defaultWeight())
        Text(
            text = rightText,
            style = TextStyle(color = widgetColors.mutedText, fontSize = 10.sp),
            maxLines = 1
        )
    }
}

internal fun shortCompactStatus(flight: Flight): String = when (flight.status) {
    FlightStatus.CANCELLED -> "CNCL"
    FlightStatus.LANDED -> "LANDED"
    FlightStatus.BOARDING -> "BOARD"
    FlightStatus.DELAYED -> if (flight.delayMinutes > 0) "+${flight.delayMinutes}m" else "DELAY"
    FlightStatus.DEPARTED, FlightStatus.IN_FLIGHT, FlightStatus.APPROACH ->
        Flight.compactDuration(flight.remainingMinutes.coerceAtLeast(1))
    FlightStatus.SCHEDULED -> Flight.compactDuration(flight.minutesToDeparture.coerceAtLeast(1))
}
