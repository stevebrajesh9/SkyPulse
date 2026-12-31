package com.skypulse.flighttracker.feature.live.notification

import android.app.Notification
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Bundle
import androidx.annotation.RequiresApi
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.feature.live.notification.LiveNotificationContentBuilder.BOARDING_MILESTONE_PCT
import com.skypulse.flighttracker.feature.live.notification.LiveNotificationContentBuilder.COLOR_AMBER
import com.skypulse.flighttracker.feature.live.notification.LiveNotificationContentBuilder.COLOR_CYAN
import com.skypulse.flighttracker.feature.live.notification.LiveNotificationContentBuilder.COLOR_REMAINING_TRACK
import com.skypulse.flighttracker.feature.live.notification.LiveNotificationContentBuilder.COLOR_VIOLET

/**
 * Android 16+ (API 36+) Promoted Ongoing "Live Update" styling: `Notification.ProgressStyle`
 * with flown/remaining segments, milestone points, and the plane tracker icon, plus the
 * `android.requestPromotedOngoing` extra that feeds AOSP Live Updates (Pixel) and the
 * Samsung One UI Now Bar.
 *
 * HARD RULE: nothing in this file may alter the promotion-critical contract —
 * `requestPromotedOngoing`, `CATEGORY_TRANSPORT`, ongoing + onlyAlertOnce, <= 2 actions,
 * and `setShortCriticalText` chip stay exactly as [LiveFlightNotificationManager.buildLiveNotification]
 * sets them, or `hasPromotableCharacteristics()` regresses and the Now Bar/Live pill drops the flight.
 */
internal object LiveNotificationPromotedStyle {

    @RequiresApi(36)
    fun hasPromotableCharacteristics(notification: Notification): Boolean =
        notification.hasPromotableCharacteristics()

    @RequiresApi(36)
    fun apply(
        context: Context,
        builder: Notification.Builder,
        flight: Flight,
        content: LiveNotificationContent
    ) {
        val progress = content.progressPercent.coerceIn(0, 100)
        val segments = buildList {
            when {
                progress <= 0 -> {
                    add(Notification.ProgressStyle.Segment(100).setColor(COLOR_REMAINING_TRACK))
                }
                progress >= 100 -> {
                    add(Notification.ProgressStyle.Segment(100).setColor(content.accentColorArgb))
                }
                content.phase == NotificationPhase.PRE_DEPARTURE -> {
                    if (flight.status == FlightStatus.BOARDING) {
                        val boardSlice = (progress - BOARDING_MILESTONE_PCT).coerceAtLeast(1)
                        val preBoard = (progress - boardSlice).coerceAtLeast(0)
                        val rem = (100 - progress).coerceAtLeast(0)
                        if (preBoard > 0) {
                            add(Notification.ProgressStyle.Segment(preBoard).setColor(COLOR_CYAN))
                        }
                        add(Notification.ProgressStyle.Segment(boardSlice).setColor(COLOR_AMBER))
                        if (rem > 0) {
                            add(Notification.ProgressStyle.Segment(rem).setColor(COLOR_REMAINING_TRACK))
                        }
                    } else {
                        add(Notification.ProgressStyle.Segment(progress).setColor(content.accentColorArgb))
                        add(Notification.ProgressStyle.Segment(100 - progress).setColor(COLOR_REMAINING_TRACK))
                    }
                }
                else -> {
                    add(Notification.ProgressStyle.Segment(progress).setColor(content.accentColorArgb))
                    add(Notification.ProgressStyle.Segment(100 - progress).setColor(COLOR_REMAINING_TRACK))
                }
            }
        }

        val points = when (content.phase) {
            NotificationPhase.PRE_DEPARTURE -> listOf(
                Notification.ProgressStyle.Point(BOARDING_MILESTONE_PCT).setColor(COLOR_AMBER)
            )
            NotificationPhase.IN_FLIGHT -> listOf(
                Notification.ProgressStyle.Point(15).setColor(COLOR_CYAN),
                Notification.ProgressStyle.Point(85).setColor(COLOR_VIOLET)
            )
            NotificationPhase.LANDED, NotificationPhase.CANCELLED -> emptyList()
        }

        val progressStyle = Notification.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(progress)
            .setProgressSegments(segments)
            .setProgressPoints(points)
            .apply {
                if (content.phase == NotificationPhase.IN_FLIGHT) {
                    setProgressTrackerIcon(Icon.createWithResource(context, R.drawable.ic_flight_tracker))
                }
            }

        builder
            .setShortCriticalText(content.chipText)
            .addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
            .setStyle(progressStyle)
    }
}