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
import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import kotlinx.serialization.json.Json
import java.io.File

/** Renders a crisp proportional progress track bitmap with rounded caps, endpoint dots, and plane icon. */
internal fun renderProgressTrackBitmap(
    context: Context,
    widthPx: Int,
    heightPx: Int,
    progressPercent: Int,
    activeColorArgb: Int,
    trackColorArgb: Int
): Bitmap {
    val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val fraction = (progressPercent.coerceIn(0, 100)) / 100f
    val cy = heightPx / 2f
    val padX = heightPx * 0.42f
    val trackLeft = padX
    val trackRight = widthPx - padX
    val trackSpan = (trackRight - trackLeft).coerceAtLeast(1f)
    val trackHeight = (heightPx * 0.16f).coerceAtLeast(4f)
    val halfTrack = trackHeight / 2f
    val planeX = trackLeft + trackSpan * fraction

    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Remaining background track
    paint.color = trackColorArgb
    canvas.drawRoundRect(
        RectF(trackLeft, cy - halfTrack, trackRight, cy + halfTrack),
        halfTrack,
        halfTrack,
        paint
    )

    // Active flown track
    if (fraction > 0f) {
        paint.color = activeColorArgb
        canvas.drawRoundRect(
            RectF(trackLeft, cy - halfTrack, planeX.coerceAtLeast(trackLeft + trackHeight), cy + halfTrack),
            halfTrack,
            halfTrack,
            paint
        )
    }

    // Origin & destination endpoint dots
    val dotR = (heightPx * 0.13f).coerceAtLeast(3.5f)
    paint.color = activeColorArgb
    canvas.drawCircle(trackLeft, cy, dotR, paint)
    paint.color = if (fraction >= 0.99f) activeColorArgb else trackColorArgb
    canvas.drawCircle(trackRight, cy, dotR, paint)

    // Plane tracker glyph (ic_flight_tracker points right along +X)
    runCatching {
        val rawDrawable = ContextCompat.getDrawable(context, R.drawable.ic_flight_tracker)
        if (rawDrawable != null) {
            val drawable = DrawableCompat.wrap(rawDrawable.mutate())
            DrawableCompat.setTint(drawable, activeColorArgb)
            val iconHalf = (heightPx * 0.42f).toInt().coerceAtLeast(7)
            val cx = planeX.toInt().coerceIn(iconHalf, widthPx - iconHalf)
            val cyInt = cy.toInt()
            drawable.setBounds(cx - iconHalf, cyInt - iconHalf, cx + iconHalf, cyInt + iconHalf)
            drawable.draw(canvas)
        }
    }
    return bmp
}
