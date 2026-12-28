package com.skypulse.flighttracker.feature.widget.layouts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.unit.ColorProvider as FixedColorProvider
import com.skypulse.flighttracker.R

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
