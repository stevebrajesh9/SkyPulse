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
import com.skypulse.flighttracker.feature.widget.theme.widgetBackgroundRes
import com.skypulse.flighttracker.feature.widget.theme.WidgetFormFactor
import com.skypulse.flighttracker.feature.widget.theme.WidgetPalette
import com.skypulse.flighttracker.feature.widget.theme.WidgetTheme
import com.skypulse.flighttracker.feature.widget.theme.WidgetThemeResolver

@Composable
internal fun WidgetContent(
    context: Context,
    flight: Flight?,
    theme: WidgetTheme,
    formFactor: WidgetFormFactor,
    use24HourClock: Boolean = true
) {
    val widgetColors = GlanceWidgetColors.forTheme(theme)
    val systemIsDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val resolvedPalette = WidgetThemeResolver.resolvePalette(theme, systemIsDark)
    val bgRes = widgetBackgroundRes(theme, formFactor)
    val outerRadius = if (formFactor == WidgetFormFactor.SIZE_2X1) 999.dp else formFactor.cornerRadiusDp.dp
    val innerRadius: Dp = when (formFactor) {
        WidgetFormFactor.SIZE_2X1 -> 8.dp
        WidgetFormFactor.SIZE_2X2 -> 10.dp
        else -> 12.dp
    }

    val openIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (flight != null) putExtra(MainActivity.EXTRA_FLIGHT_ID, flight.id)
    }

    if (formFactor == WidgetFormFactor.SIZE_2X1) {
        // Full-height 2×1 stadium pill matching One UI native 2×1 pill widgets
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .cornerRadius(999.dp)
                .background(ImageProvider(bgRes))
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .clickable(actionStartActivity(openIntent)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (flight == null) {
                EmptyWidgetBody(
                    widgetColors = widgetColors,
                    formFactor = formFactor,
                    innerRadius = innerRadius
                )
            } else {
                Pill2x1FlightBody(
                    context = context,
                    flight = flight,
                    widgetColors = widgetColors,
                    palette = resolvedPalette,
                    use24HourClock = use24HourClock
                )
            }
        }
        return
    }

    // Single-layer XML shape drawable guarantees razor-sharp 1dp glass stroke & exact squircle
    // corner radius with zero double-alpha muddiness on translucent themes.
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(outerRadius)
            .background(ImageProvider(bgRes))
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .clickable(actionStartActivity(openIntent)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (flight == null) {
            EmptyWidgetBody(
                widgetColors = widgetColors,
                formFactor = formFactor,
                innerRadius = innerRadius
            )
        } else {
            when (formFactor) {
                WidgetFormFactor.SIZE_2X1 -> Pill2x1FlightBody(
                    context = context,
                    flight = flight,
                    widgetColors = widgetColors,
                    palette = resolvedPalette,
                    use24HourClock = use24HourClock
                )
                WidgetFormFactor.SIZE_2X2 -> Compact2x2FlightBody(
                    context = context,
                    flight = flight,
                    widgetColors = widgetColors,
                    palette = resolvedPalette,
                    use24HourClock = use24HourClock
                )
                WidgetFormFactor.SIZE_4X2 -> Medium4x2FlightBody(
                    context = context,
                    flight = flight,
                    widgetColors = widgetColors,
                    palette = resolvedPalette,
                    innerRadius = innerRadius,
                    use24HourClock = use24HourClock
                )
                WidgetFormFactor.SIZE_4X3 -> Expanded4x3FlightBody(
                    context = context,
                    flight = flight,
                    widgetColors = widgetColors,
                    palette = resolvedPalette,
                    innerRadius = innerRadius,
                    use24HourClock = use24HourClock
                )
            }
        }
    }
}

@Composable
internal fun EmptyWidgetBody(
    widgetColors: GlanceWidgetColors,
    formFactor: WidgetFormFactor,
    innerRadius: Dp
) {
    val locCtx = AppLanguageManager.localizedContext(LocalContext.current)
    when (formFactor) {
        WidgetFormFactor.SIZE_2X1 -> {
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = locCtx.getString(R.string.brand_skypulse_upper),
                        style = TextStyle(color = widgetColors.emerald, fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                    Text(
                        text = locCtx.getString(R.string.widget_empty_pill),
                        style = TextStyle(color = widgetColors.primaryText, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }
        }
        else -> {
            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = locCtx.getString(R.string.brand_skypulse_upper),
                    style = TextStyle(color = widgetColors.emerald, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = if (formFactor == WidgetFormFactor.SIZE_2X2) {
                        locCtx.getString(R.string.widget_empty_short)
                    } else {
                        locCtx.getString(R.string.widget_empty_long)
                    },
                    style = TextStyle(
                        color = widgetColors.primaryText,
                        fontSize = if (formFactor == WidgetFormFactor.SIZE_2X2) 14.sp else 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Spacer(GlanceModifier.height(3.dp))
                Text(
                    text = if (formFactor == WidgetFormFactor.SIZE_2X2) {
                        locCtx.getString(R.string.widget_tap_add)
                    } else {
                        locCtx.getString(R.string.widget_tap_scan)
                    },
                    style = TextStyle(color = widgetColors.secondaryText, fontSize = 11.sp),
                    maxLines = 2
                )
                if (formFactor == WidgetFormFactor.SIZE_4X2 || formFactor == WidgetFormFactor.SIZE_4X3) {
                    Spacer(GlanceModifier.height(10.dp))
                    Text(
                        text = locCtx.getString(R.string.widget_add_flight_cta),
                        style = TextStyle(color = widgetColors.pillText, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier
                            .background(widgetColors.pillBg)
                            .cornerRadius(innerRadius)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun Pill2x1FlightBody(
    context: Context,
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    palette: WidgetPalette,
    use24HourClock: Boolean = true
) {
    val statusColor = widgetColors.statusColor(flight.status, flight.isOnTime)
    val statusColorArgb = WidgetThemeResolver.resolveStatusColorArgb(palette, flight.status, flight.isOnTime)
    val trackBmp = renderProgressTrackBitmap(
        context = context,
        widthPx = 150,
        heightPx = 22,
        progressPercent = flight.progressPercent,
        activeColorArgb = statusColorArgb.toInt(),
        trackColorArgb = palette.trackRemainingArgb.toInt()
    )
    val subline = WidgetThemeResolver.buildCompact2x1Subline(flight, use24HourClock = use24HourClock)

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Row 1: flight number + compact status/countdown badge
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = flight.flightNumber,
                style = TextStyle(color = widgetColors.secondaryText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = WidgetThemeResolver.compact2x1StatusBadge(flight),
                style = TextStyle(color = statusColor, fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.height(1.dp))
        // Row 2: BLR -> progress track + plane -> DXB
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = flight.origin.iata,
                style = TextStyle(color = widgetColors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(GlanceModifier.width(7.dp))
            Image(
                provider = ImageProvider(trackBmp),
                contentDescription = "Flight progress ${flight.progressPercent}%",
                contentScale = ContentScale.Fit,
                modifier = GlanceModifier.defaultWeight().height(11.dp)
            )
            Spacer(GlanceModifier.width(7.dp))
            Text(
                text = flight.destination.iata,
                style = TextStyle(color = widgetColors.primaryText, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.height(1.dp))
        // Row 3: phase-aware info line (zero placeholders)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = subline,
                style = TextStyle(color = widgetColors.secondaryText, fontSize = 9.5.sp, fontWeight = FontWeight.Medium),
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun Compact2x2FlightBody(
    context: Context,
    flight: Flight,
    widgetColors: GlanceWidgetColors,
    palette: WidgetPalette,
    use24HourClock: Boolean = true
) {
    val statusColor = widgetColors.statusColor(flight.status, flight.isOnTime)
    val statusColorArgb = WidgetThemeResolver.resolveStatusColorArgb(palette, flight.status, flight.isOnTime)
    val trackBmp = renderProgressTrackBitmap(
        context = context,
        widthPx = 220,
        heightPx = 30,
        progressPercent = flight.progressPercent,
        activeColorArgb = statusColorArgb.toInt(),
        trackColorArgb = palette.trackRemainingArgb.toInt()
    )

    Column(
        modifier = GlanceModifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = flight.flightNumber,
                style = TextStyle(color = widgetColors.pillText, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                modifier = GlanceModifier
                    .background(widgetColors.pillBg)
                    .cornerRadius(7.dp)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = shortCompactStatus(flight),
                style = TextStyle(color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.height(8.dp))
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = flight.origin.iata,
                style = TextStyle(color = widgetColors.primaryText, fontSize = 19.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = flight.destination.iata,
                style = TextStyle(color = widgetColors.primaryText, fontSize = 19.sp, fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.height(3.dp))
        Image(
            provider = ImageProvider(trackBmp),
            contentDescription = "Flight progress ${flight.progressPercent}%",
            contentScale = ContentScale.Fit,
            modifier = GlanceModifier.fillMaxWidth().height(16.dp)
        )
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = WidgetThemeResolver.buildCompact2x2PhaseLine(flight, use24HourClock),
            style = TextStyle(color = widgetColors.secondaryText, fontSize = 10.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
        Spacer(GlanceModifier.height(6.dp))
        val termBadge = flight.shortTerminal.takeIf { it != "—" && it.isNotBlank() }
        val gateOrBelt = when {
            flight.status == FlightStatus.LANDED && flight.baggageBelt.isNotBlank() -> "Belt ${flight.baggageBelt}"
            flight.gate.isNotBlank() -> "Gate ${flight.gate}"
            else -> null
        }
        if (termBadge != null || gateOrBelt != null) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (termBadge != null) {
                    Text(
                        text = termBadge,
                        style = TextStyle(color = widgetColors.onAmber, fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier
                            .background(widgetColors.amber)
                            .cornerRadius(6.dp)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        maxLines = 1
                    )
                    Spacer(GlanceModifier.width(5.dp))
                }
                if (gateOrBelt != null) {
                    Text(
                        text = gateOrBelt,
                        style = TextStyle(color = widgetColors.onAmber, fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                        modifier = GlanceModifier
                            .background(widgetColors.amber)
                            .cornerRadius(6.dp)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        maxLines = 1
                    )
                }
                Spacer(GlanceModifier.defaultWeight())
            }
        } else {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = flight.formatDepartureTime(use24HourClock),
                    style = TextStyle(color = widgetColors.secondaryText, fontSize = 11.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock),
                    style = TextStyle(color = widgetColors.mutedText, fontSize = 10.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1
                )
            }
        }
    }
}
