package com.skypulse.flighttracker.feature.widget.layouts

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.config.AppLanguageManager
import com.skypulse.flighttracker.feature.widget.theme.GlanceWidgetColors
import com.skypulse.flighttracker.feature.widget.theme.WidgetFormFactor

/**
 * Shared "no flights" guidance body for all 4 Glance form factors: the sleek 2×1 pill gets a
 * compact 2-line variant; squircle/medium/banner get brand + tap guidance (plus the Add Flight
 * CTA pill on 4×2/4×3). Strings resolve through [AppLanguageManager.localizedContext].
 */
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