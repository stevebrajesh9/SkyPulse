package com.skypulse.flighttracker.feature.live.notification

import android.content.Context
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.core.model.format.FlightFormatters
import java.util.Locale

/**
 * Localized twin of [LiveNotificationContentBuilder.buildNotificationContent]: same phase math,
 * but titles/bodies/chips/mini-banner labels resolve through [Context] string resources so every
 * one of the 16 supported locales renders <= 7-char chips and localized info pills.
 */
internal object LiveNotificationLocalizedContentBuilder {

    fun buildLocalizedNotificationContent(
        context: Context,
        flight: Flight,
        destWeather: AirportWeather?,
        useMetricUnits: Boolean,
        nowMs: Long,
        use24HourClock: Boolean,
        leadHours: Int
    ): LiveNotificationContent {
        val base = LiveNotificationContentBuilder.buildNotificationContent(
            flight, destWeather, useMetricUnits, nowMs, use24HourClock, leadHours
        )
        val delaySuffix = if (flight.delayMinutes > 0 && flight.status != FlightStatus.CANCELLED) {
            " · +${flight.delayMinutes}m"
        } else ""
        val org = flight.origin.iata
        val dst = flight.destination.iata
        val fn = flight.flightNumber.trim()
        val depTermGate = FlightFormatters.terminalGate(
            LiveNotificationContentBuilder.cleanTerminal(flight.terminal),
            LiveNotificationContentBuilder.cleanGate(flight.gate)
        )
        val arrTermGate = FlightFormatters.terminalGate(
            LiveNotificationContentBuilder.cleanTerminal(flight.arrivalTerminal),
            LiveNotificationContentBuilder.cleanGate(flight.arrivalGate)
        )
        val seatLabel = LiveNotificationContentBuilder.cleanSeat(flight.seat)?.let { context.getString(R.string.notif_seat, it) }
        val beltLabel = LiveNotificationContentBuilder.cleanBelt(flight.baggageBelt)?.let { context.getString(R.string.notif_belt, it) }
        val pnrLabel = LiveNotificationContentBuilder.cleanText(flight.bookingRef)?.uppercase(Locale.ROOT)?.let { context.getString(R.string.notif_ref, it) }
        val metarShort = LiveNotificationContentBuilder.formatDestMetar(flight, destWeather, useMetricUnits)
        val effectiveArrMs = flight.liveEtaEpochMs ?: FlightClock.effectiveArrival(flight)
        val localArrTime = FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock, effectiveArrMs)

        val localizedChip = localizedStatusChip(context, flight, base.chipText)
        val miniBanners = LiveNotificationContentBuilder.buildMiniBanners(
            flight = flight,
            effectiveArrMs = effectiveArrMs,
            use24HourClock = use24HourClock,
            labelFor = { label ->
                when (label) {
                    LiveBannerLabel.GATE -> context.getString(R.string.notif_label_gate)
                    LiveBannerLabel.TERMINAL -> context.getString(R.string.notif_label_terminal)
                    LiveBannerLabel.SEAT -> context.getString(R.string.notif_label_seat)
                    LiveBannerLabel.BELT -> context.getString(R.string.notif_label_belt)
                    LiveBannerLabel.ETA -> context.getString(R.string.notif_label_eta)
                }
            }
        )
        val title: String
        val bodyLines: List<String>

        when (flight.status) {
            FlightStatus.SCHEDULED, FlightStatus.DELAYED -> {
                title = "$fn · $org → $dst$delaySuffix"
                val boardingTime = LiveNotificationContentBuilder.cleanText(flight.formatBoardingTime(use24HourClock))
                val depTime = LiveNotificationContentBuilder.cleanText(flight.formatDepartureTime(use24HourClock))
                val primary = buildList {
                    if (boardingTime != null) add(context.getString(R.string.notif_boards, boardingTime))
                    if (depTime != null) add(context.getString(R.string.notif_departs, depTime))
                    if (depTermGate != null) add(depTermGate)
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary).filter { it.isNotBlank() }
            }
            FlightStatus.BOARDING -> {
                title = context.getString(R.string.notif_title_boarding, fn, org, dst, delaySuffix)
                val depTime = LiveNotificationContentBuilder.cleanText(flight.formatDepartureTime(use24HourClock))
                val depLine = when {
                    depTime != null && flight.minutesToDeparture > 0 ->
                        context.getString(R.string.notif_departs_in, depTime, Flight.formatDuration(flight.minutesToDeparture))
                    depTime != null -> context.getString(R.string.notif_departs, depTime)
                    else -> null
                }
                val primary = buildList {
                    if (depTermGate != null) add(depTermGate)
                    if (depLine != null) add(depLine)
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary).filter { it.isNotBlank() }
            }
            FlightStatus.DEPARTED -> {
                title = "$fn · $org → $dst$delaySuffix"
                val primary = buildList {
                    add(context.getString(R.string.notif_taxiing))
                    add(context.getString(R.string.notif_est_arrival, localArrTime, dst))
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }
            FlightStatus.IN_FLIGHT, FlightStatus.APPROACH -> {
                title = if (flight.status == FlightStatus.APPROACH) {
                    context.getString(R.string.notif_title_approach, fn, delaySuffix)
                } else {
                    "$fn · $org → $dst$delaySuffix"
                }
                val remLabel = Flight.formatDuration(flight.remainingMinutes.coerceAtLeast(1))
                val primary = buildList {
                    add(context.getString(R.string.notif_lands_in, remLabel, localArrTime, dst))
                    if (arrTermGate != null) add(arrTermGate)
                    if (metarShort != null) add(metarShort)
                }.joinToString(" · ")
                val hasFreshLive = flight.live == null || FlightClock.freshLive(flight, nowMs) != null
                val telemetry = if (hasFreshLive) {
                    buildList {
                        if (flight.altitudeFeet > 0) add("%,d ft".format(Locale.US, flight.altitudeFeet))
                        if (flight.speedKnots > 0) add("${flight.speedKnots} kt")
                    }.joinToString(" · ")
                } else ""
                bodyLines = listOf(primary, telemetry).filter { it.isNotBlank() }
            }
            FlightStatus.LANDED -> {
                title = context.getString(R.string.notif_title_landed, fn, dst)
                val delta = LiveNotificationContentBuilder.formatArrivalDelta(flight, effectiveArrMs)
                val arrived = context.getString(R.string.notif_arrived, localArrTime)
                val primary = buildList {
                    add(if (delta != null) "$arrived $delta" else arrived)
                    if (arrTermGate != null) add(arrTermGate)
                    if (beltLabel != null) add(beltLabel)
                    if (metarShort != null) add(metarShort)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }
            FlightStatus.CANCELLED -> {
                title = context.getString(R.string.notif_title_cancelled, fn, org, dst)
                val primary = buildList {
                    add(context.getString(R.string.notif_check_rebooking))
                    if (pnrLabel != null) add(pnrLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }
        }

        return base.copy(
            title = title,
            detailText = bodyLines.joinToString(" · "),
            expandedText = bodyLines.joinToString("\n"),
            chipText = localizedChip,
            miniBanners = miniBanners
        )
    }

    private fun localizedStatusChip(context: Context, flight: Flight, fallback: String): String {
        val depGate = LiveNotificationContentBuilder.cleanGate(flight.gate)
        val belt = LiveNotificationContentBuilder.cleanBelt(flight.baggageBelt)
        val raw = when (flight.status) {
            FlightStatus.BOARDING -> if (depGate == null && flight.minutesToDeparture <= 0) {
                context.getString(R.string.notif_chip_board)
            } else fallback
            FlightStatus.DEPARTED -> if (flight.altitudeFeet <= 0 || flight.progressPercent <= 18) {
                context.getString(R.string.notif_chip_taxi)
            } else fallback
            FlightStatus.LANDED -> if (belt == null || belt.none(Char::isLetterOrDigit)) {
                context.getString(R.string.notif_chip_landed)
            } else fallback
            FlightStatus.CANCELLED -> context.getString(R.string.notif_chip_cancel)
            else -> fallback
        }
        return raw.take(LiveNotificationContentBuilder.MAX_CHIP_LEN)
    }
}