package com.skypulse.flighttracker.feature.widget.layouts

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.feature.widget.theme.GlanceWidgetColors
import com.skypulse.flighttracker.feature.widget.theme.WidgetMiniCardData
import com.skypulse.flighttracker.feature.widget.theme.WidgetMiniCardSpec

/**
 * Compact elevated inner cards (label + value) for the 2×2 / 4×2 / 4×3 Glance widgets.
 * Rows always distribute width with `GlanceModifier.defaultWeight()` (never Compose weights)
 * and every text is single-line so long gate/airport values can never clip the card.
 */
@Composable
internal fun WidgetMiniCard(
    label: String,
    value: String,
    widgetColors: GlanceWidgetColors,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier
            .background(widgetColors.surfaceElevated)
            .cornerRadius(8.dp)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = TextStyle(color = widgetColors.mutedText, fontSize = 8.sp, fontWeight = FontWeight.Medium),
            maxLines = 1
        )
        Text(
            text = value,
            style = TextStyle(color = widgetColors.primaryText, fontSize = 12.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
    }
}

/** Equal-weight row of [WidgetMiniCard]s; [labelFor] resolves each spec to a localized label. */
@Composable
internal fun WidgetMiniCardRow(
    cards: List<WidgetMiniCardData>,
    widgetColors: GlanceWidgetColors,
    labelFor: (WidgetMiniCardSpec) -> String,
    modifier: GlanceModifier = GlanceModifier
) {
    if (cards.isEmpty()) return
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        cards.forEachIndexed { index, card ->
            if (index > 0) Spacer(GlanceModifier.width(6.dp))
            WidgetMiniCard(
                label = labelFor(card.spec),
                value = card.value,
                widgetColors = widgetColors,
                modifier = GlanceModifier.defaultWeight()
            )
        }
    }
}

/** Maps a [WidgetMiniCardSpec] to its localized uppercase label (reuses `widget_meta_*` keys). */
internal fun widgetMiniCardLabel(locCtx: Context, spec: WidgetMiniCardSpec): String = when (spec) {
    WidgetMiniCardSpec.TERMINAL -> locCtx.getString(R.string.widget_meta_terminal)
    WidgetMiniCardSpec.GATE -> locCtx.getString(R.string.widget_meta_gate)
    WidgetMiniCardSpec.BELT -> locCtx.getString(R.string.widget_meta_belt)
    WidgetMiniCardSpec.SEAT -> locCtx.getString(R.string.widget_meta_seat)
    WidgetMiniCardSpec.ETA -> locCtx.getString(R.string.widget_meta_eta)
    WidgetMiniCardSpec.AIRCRAFT -> locCtx.getString(R.string.widget_meta_aircraft)
}