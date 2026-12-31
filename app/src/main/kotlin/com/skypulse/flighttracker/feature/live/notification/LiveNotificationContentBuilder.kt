package com.skypulse.flighttracker.feature.live.notification

import com.skypulse.flighttracker.core.model.flight.AppSettings
import com.skypulse.flighttracker.core.model.flight.AirportWeather
import com.skypulse.flighttracker.core.model.flight.Flight
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.FlightStatus
import com.skypulse.flighttracker.core.model.flight.formatTerminalShort
import com.skypulse.flighttracker.core.model.format.FlightFormatters
import java.util.Locale

enum class NotificationPhase {
    PRE_DEPARTURE,
    IN_FLIGHT,
    LANDED,
    CANCELLED
}

/** Compact label/value pair rendered as the live notification's sub-text info pill. */
data class LiveMiniBanner(val label: String, val value: String)

/** Which at-a-glance field a [LiveMiniBanner] represents (labels resolve per locale). */
enum class LiveBannerLabel {
    GATE,
    TERMINAL,
    SEAT,
    BELT,
    ETA
}

data class LiveNotificationContent(
    val title: String,
    val detailText: String,
    val subText: String,
    val chipText: String,
    val targetWhenMs: Long,
    val accentColorArgb: Int,
    val phase: NotificationPhase,
    val progressPercent: Int = 0,
    val expandedText: String = detailText,
    val miniBanners: List<LiveMiniBanner> = emptyList()
)

/**
 * Pure-Kotlin phase-aware live notification content: title/body/chip/progress math,
 * mini-banner selection, and diff-gate signature. No Android framework types except
 * the localized overload's [android.content.Context] (kept in
 * [LiveNotificationLocalizedContentBuilder]).
 */
internal object LiveNotificationContentBuilder {

    internal const val COLOR_EMERALD = 0xFF30D158.toInt()
    internal const val COLOR_CYAN = 0xFF0A84FF.toInt()
    internal const val COLOR_AMBER = 0xFFE0B84D.toInt()
    internal const val COLOR_ROSE = 0xFFFF453A.toInt()
    internal const val COLOR_VIOLET = 0xFFBF5AF2.toInt()
    internal const val COLOR_REMAINING_TRACK = 0xFF48484E.toInt()

    internal const val BOARDING_MILESTONE_PCT = 75 // T-45m out of T-180m window
    internal const val MAX_CHIP_LEN = 7
    internal const val MAX_MINI_BANNERS = 3
    internal const val MAX_BANNER_LINE_LEN = 34
    internal const val MINUTE_MS = 60_000L

    internal val PLACEHOLDER_TOKENS = setOf("—", "-", "--", "N/A", "NA", "TBD", "TBA", "NULL", "NONE")
    internal val GATE_PREFIX_RE = Regex("""^gate\s*""", RegexOption.IGNORE_CASE)
    internal val SEAT_PREFIX_RE = Regex("""^seat\s*""", RegexOption.IGNORE_CASE)
    internal val BELT_PREFIX_RE = Regex("""^(?:baggage\s+)?(?:belt|carousel)\s*""", RegexOption.IGNORE_CASE)

    /** Pure-Kotlin phase classifier usable in JVM unit tests. */
    fun phaseFor(status: FlightStatus): NotificationPhase = when (status) {
        FlightStatus.SCHEDULED, FlightStatus.BOARDING, FlightStatus.DELAYED -> NotificationPhase.PRE_DEPARTURE
        FlightStatus.DEPARTED, FlightStatus.IN_FLIGHT, FlightStatus.APPROACH -> NotificationPhase.IN_FLIGHT
        FlightStatus.LANDED -> NotificationPhase.LANDED
        FlightStatus.CANCELLED -> NotificationPhase.CANCELLED
    }

    /**
     * Pure-Kotlin compact status chip label strictly <= 7 chars for API 36 Live Updates / Now Bar.
     * Examples: `Gate A1`, `G·B14`, `+25m`, `2h14m`, `TAXI`, `Belt 4`, `LANDED`, `CANCEL`.
     */
    fun compactStatusChip(flight: Flight): String {
        val depGate = cleanGate(flight.gate)
        val belt = cleanBelt(flight.baggageBelt)
        val raw = when (flight.status) {
            FlightStatus.SCHEDULED, FlightStatus.DELAYED -> when {
                depGate != null -> {
                    val full = "Gate $depGate"
                    if (full.length <= MAX_CHIP_LEN) full else "G·$depGate"
                }
                flight.delayMinutes > 0 -> FlightFormatters.delayBadge(flight.delayMinutes).orEmpty()
                else -> FlightFormatters.chipCountdown(flight.minutesToDeparture.coerceAtLeast(1))
            }
            FlightStatus.BOARDING -> when {
                depGate != null -> "G·$depGate"
                flight.minutesToDeparture > 0 -> "${flight.minutesToDeparture}m"
                else -> "BOARD"
            }
            FlightStatus.DEPARTED -> {
                if (flight.altitudeFeet <= 0 || flight.progressPercent <= 18) "TAXI"
                else FlightFormatters.chipCountdown(flight.remainingMinutes.coerceAtLeast(1))
            }
            FlightStatus.IN_FLIGHT, FlightStatus.APPROACH ->
                FlightFormatters.chipCountdown(flight.remainingMinutes.coerceAtLeast(1))
            FlightStatus.LANDED -> when {
                belt != null -> {
                    val compact = belt.filter(Char::isLetterOrDigit)
                    val full = "Belt $compact"
                    if (compact.isEmpty()) "LANDED"
                    else if (full.length <= MAX_CHIP_LEN) full
                    else "B·$compact"
                }
                else -> "LANDED"
            }
            FlightStatus.CANCELLED -> "CANCEL"
        }
        return raw.take(MAX_CHIP_LEN)
    }

    /**
     * Pure-Kotlin phase-aware notification content builder usable in JVM unit tests.
     * Inject [nowMs] for 100% deterministic tests.
     */
    fun buildNotificationContent(
        flight: Flight,
        destWeather: AirportWeather? = null,
        useMetricUnits: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
        use24HourClock: Boolean = true,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): LiveNotificationContent {
        val phase = phaseFor(flight.status)
        val delaySuffix = if (flight.delayMinutes > 0 && flight.status != FlightStatus.CANCELLED) {
            " · +${flight.delayMinutes}m"
        } else ""

        val accentColor = when {
            flight.status == FlightStatus.CANCELLED -> COLOR_ROSE
            flight.status == FlightStatus.DELAYED || flight.delayMinutes > 15 -> COLOR_ROSE
            flight.status == FlightStatus.BOARDING -> COLOR_AMBER
            flight.status == FlightStatus.APPROACH -> COLOR_VIOLET
            flight.status == FlightStatus.LANDED -> COLOR_EMERALD
            flight.status == FlightStatus.DEPARTED -> COLOR_CYAN
            else -> COLOR_EMERALD
        }

        val org = flight.origin.iata
        val dst = flight.destination.iata
        val fn = flight.flightNumber.trim()
        val depTermGate = FlightFormatters.terminalGate(cleanTerminal(flight.terminal), cleanGate(flight.gate))
        val arrTermGate = FlightFormatters.terminalGate(cleanTerminal(flight.arrivalTerminal), cleanGate(flight.arrivalGate))
        val seatLabel = cleanSeat(flight.seat)?.let { "Seat $it" }
        val beltLabel = cleanBelt(flight.baggageBelt)?.let { "Baggage Belt $it" }
        val pnrLabel = cleanText(flight.bookingRef)?.uppercase(Locale.ROOT)?.let { "Ref $it" }
        val metarShort = formatDestMetar(flight, destWeather, useMetricUnits)

        val effectiveDepMs = FlightClock.effectiveDeparture(flight)
        val effectiveArrMs = flight.liveEtaEpochMs ?: FlightClock.effectiveArrival(flight)
        val localArrTime = FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock, effectiveArrMs)

        val title: String
        val bodyLines: List<String>

        when (flight.status) {
            FlightStatus.SCHEDULED, FlightStatus.DELAYED -> {
                title = "$fn · $org → $dst$delaySuffix"
                val boardingTime = cleanText(flight.formatBoardingTime(use24HourClock))
                val depTime = cleanText(flight.formatDepartureTime(use24HourClock))
                val primary = buildList {
                    if (boardingTime != null) add("Boards $boardingTime")
                    if (depTime != null) add("Departs $depTime")
                    if (depTermGate != null) add(depTermGate)
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary).filter { it.isNotBlank() }
            }

            FlightStatus.BOARDING -> {
                title = "BOARDING · $fn ($org → $dst)$delaySuffix"
                val depTime = cleanText(flight.formatDepartureTime(use24HourClock))
                val depCountdown = if (flight.minutesToDeparture > 0) {
                    " (in ${Flight.formatDuration(flight.minutesToDeparture)})"
                } else ""
                val primary = buildList {
                    if (depTermGate != null) add(depTermGate)
                    if (depTime != null) add("Departs $depTime$depCountdown")
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary).filter { it.isNotBlank() }
            }

            FlightStatus.DEPARTED -> {
                title = "$fn · $org → $dst$delaySuffix"
                val primary = buildList {
                    add("Taxiing")
                    add("Est. arrival $localArrTime $dst")
                    if (seatLabel != null) add(seatLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }

            FlightStatus.IN_FLIGHT, FlightStatus.APPROACH -> {
                title = if (flight.status == FlightStatus.APPROACH) {
                    "APPROACH · $fn$delaySuffix"
                } else {
                    "$fn · $org → $dst$delaySuffix"
                }
                val remLabel = Flight.formatDuration(flight.remainingMinutes.coerceAtLeast(1))
                val primary = buildList {
                    add("Lands in $remLabel ($localArrTime $dst)")
                    if (arrTermGate != null) add(arrTermGate)
                    if (metarShort != null) add(metarShort)
                }.joinToString(" · ")

                // Live altitude/speed ONLY when fresh Layer 1 ADS-B fix (or sim) provides real values (>0).
                val hasFreshLive = flight.live == null || FlightClock.freshLive(flight, nowMs) != null
                val telemetry = if (hasFreshLive) {
                    buildList {
                        if (flight.altitudeFeet > 0) add("%,d ft".format(Locale.ENGLISH, flight.altitudeFeet))
                        if (flight.speedKnots > 0) add("${flight.speedKnots} kt")
                    }.joinToString(" · ")
                } else ""

                bodyLines = listOf(primary, telemetry).filter { it.isNotBlank() }
            }

            FlightStatus.LANDED -> {
                title = "LANDED · $fn at $dst"
                val delta = formatArrivalDelta(flight, effectiveArrMs)
                val primary = buildList {
                    add(if (delta != null) "Arrived $localArrTime $delta" else "Arrived $localArrTime")
                    if (arrTermGate != null) add(arrTermGate)
                    if (beltLabel != null) add(beltLabel)
                    if (metarShort != null) add(metarShort)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }

            FlightStatus.CANCELLED -> {
                title = "CANCELLED · $fn ($org → $dst)"
                val primary = buildList {
                    add("Check airline for rebooking")
                    if (pnrLabel != null) add(pnrLabel)
                }.joinToString(" · ")
                bodyLines = listOf(primary)
            }
        }

        val detailText = bodyLines.joinToString(" · ")
        val expandedText = bodyLines.joinToString("\n")
        val progress = computeNotificationProgress(flight, effectiveDepMs, nowMs, leadHours)
        val miniBanners = buildMiniBanners(flight, effectiveArrMs, use24HourClock) { label ->
            when (label) {
                LiveBannerLabel.GATE -> "Gate"
                LiveBannerLabel.TERMINAL -> "Terminal"
                LiveBannerLabel.SEAT -> "Seat"
                LiveBannerLabel.BELT -> "Belt"
                LiveBannerLabel.ETA -> "ETA"
            }
        }

        val targetWhen = when (phase) {
            NotificationPhase.PRE_DEPARTURE, NotificationPhase.CANCELLED -> effectiveDepMs
            NotificationPhase.IN_FLIGHT, NotificationPhase.LANDED -> effectiveArrMs
        }

        return LiveNotificationContent(
            title = title,
            detailText = detailText,
            subText = "",
            chipText = compactStatusChip(flight),
            targetWhenMs = targetWhen,
            accentColorArgb = accentColor,
            phase = phase,
            progressPercent = progress,
            expandedText = expandedText,
            miniBanners = miniBanners
        )
    }

    /**
     * Phase-aware compact info pills (<= [MAX_MINI_BANNERS]) shown as the notification sub-text:
     * pre-departure surfaces Gate/Terminal (Seat fallback); airborne surfaces ETA + arrival
     * terminal/gate; landed surfaces belt + arrival gate/terminal; cancelled stays empty.
     */
    internal fun buildMiniBanners(
        flight: Flight,
        effectiveArrMs: Long,
        use24HourClock: Boolean,
        labelFor: (LiveBannerLabel) -> String
    ): List<LiveMiniBanner> = when (flight.status) {
        FlightStatus.SCHEDULED, FlightStatus.DELAYED, FlightStatus.BOARDING -> buildList {
            cleanGate(flight.gate)?.let { add(LiveMiniBanner(labelFor(LiveBannerLabel.GATE), it)) }
            cleanTerminal(flight.terminal)?.let { add(LiveMiniBanner(labelFor(LiveBannerLabel.TERMINAL), it)) }
            if (isEmpty()) {
                cleanSeat(flight.seat)?.let { add(LiveMiniBanner(labelFor(LiveBannerLabel.SEAT), it)) }
            }
        }
        FlightStatus.DEPARTED, FlightStatus.IN_FLIGHT, FlightStatus.APPROACH -> buildList {
            add(
                LiveMiniBanner(
                    labelFor(LiveBannerLabel.ETA),
                    FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock, effectiveArrMs)
                )
            )
            cleanTerminal(flight.arrivalTerminal)?.let { add(LiveMiniBanner(labelFor(LiveBannerLabel.TERMINAL), it)) }
            cleanGate(flight.arrivalGate)?.let { add(LiveMiniBanner(labelFor(LiveBannerLabel.GATE), it)) }
        }.take(MAX_MINI_BANNERS)
        FlightStatus.LANDED -> buildList {
            cleanBelt(flight.baggageBelt)?.let { add(LiveMiniBanner(labelFor(LiveBannerLabel.BELT), it)) }
            cleanGate(flight.arrivalGate)?.let { add(LiveMiniBanner(labelFor(LiveBannerLabel.GATE), it)) }
            cleanTerminal(flight.arrivalTerminal)?.let { add(LiveMiniBanner(labelFor(LiveBannerLabel.TERMINAL), it)) }
        }.take(MAX_MINI_BANNERS)
        FlightStatus.CANCELLED -> emptyList()
    }

    /**
     * Joins mini-banners into one concise sub-text line (<= [MAX_BANNER_LINE_LEN] chars),
     * dropping trailing banners until it fits. Returns `null` when there is nothing to show
     * so callers never attach an empty or oversized sub-text.
     */
    fun formatBannerLine(banners: List<LiveMiniBanner>): String? {
        if (banners.isEmpty()) return null
        var kept = banners
        while (kept.isNotEmpty()) {
            val line = kept.joinToString(" · ") { "${it.label} ${it.value}" }
            if (line.length <= MAX_BANNER_LINE_LEN) return line
            kept = kept.dropLast(1)
        }
        return null
    }

    /**
     * Computes a crisp 0..100 progress bar position matching each phase:
     * - Pre-departure: smoothly counts down through the T−3h window toward departure (boarding milestone at 75%).
     * - Boarding: highlights the boarding window (75..96%) unless a simulation provides explicit progress.
     * - In-flight / Departed / Approach: live flight progress (1..99%).
     * - Landed: 100%. Cancelled: 0%.
     */
    internal fun computeNotificationProgress(
        flight: Flight,
        effectiveDepMs: Long = FlightClock.effectiveDeparture(flight),
        nowMs: Long = System.currentTimeMillis(),
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): Int {
        val windowMin = (AppSettings.coerceLeadHours(leadHours) * 60).coerceAtLeast(FlightClock.BOARDING_WINDOW_MIN + 1)
        val preBoardSpan = (windowMin - FlightClock.BOARDING_WINDOW_MIN).coerceAtLeast(1)
        return when (flight.status) {
            FlightStatus.CANCELLED -> 0
            FlightStatus.LANDED -> 100
            FlightStatus.DEPARTED, FlightStatus.IN_FLIGHT, FlightStatus.APPROACH ->
                flight.progressPercent.coerceIn(1, 99)
            FlightStatus.BOARDING -> {
                if (flight.progressPercent in 1..99) {
                    flight.progressPercent.coerceIn(1, 99)
                } else {
                    val minsOut = ((effectiveDepMs - nowMs) / MINUTE_MS).toInt().coerceIn(0, FlightClock.BOARDING_WINDOW_MIN)
                    val boardFrac = (FlightClock.BOARDING_WINDOW_MIN - minsOut).toDouble() / FlightClock.BOARDING_WINDOW_MIN.toDouble()
                    (BOARDING_MILESTONE_PCT + (boardFrac * (96 - BOARDING_MILESTONE_PCT)).toInt()).coerceIn(BOARDING_MILESTONE_PCT, 96)
                }
            }
            FlightStatus.SCHEDULED, FlightStatus.DELAYED -> {
                val rawMinsOut = if (flight.minutesToDeparture > 0) {
                    flight.minutesToDeparture
                } else {
                    ((effectiveDepMs - nowMs) / MINUTE_MS).toInt().coerceAtLeast(0)
                }
                if (rawMinsOut >= FlightClock.BOARDING_WINDOW_MIN) {
                    val clamped = rawMinsOut.coerceIn(FlightClock.BOARDING_WINDOW_MIN, windowMin)
                    val elapsedPreBoard = (windowMin - clamped).coerceIn(0, preBoardSpan)
                    val pct = (elapsedPreBoard * BOARDING_MILESTONE_PCT) / preBoardSpan
                    pct.coerceIn(5, BOARDING_MILESTONE_PCT)
                } else {
                    val boardFrac = (FlightClock.BOARDING_WINDOW_MIN - rawMinsOut.coerceAtLeast(0)).toDouble() /
                        FlightClock.BOARDING_WINDOW_MIN.toDouble()
                    (BOARDING_MILESTONE_PCT + (boardFrac * (95 - BOARDING_MILESTONE_PCT)).toInt())
                        .coerceIn(BOARDING_MILESTONE_PCT, 95)
                }
            }
        }
    }

    /**
     * Compact state signature used for strict diff-gating so `notify()` never fires redundantly
     * when rendered notification content is unchanged.
     */
    fun signature(
        flight: Flight,
        destWeather: AirportWeather? = null,
        useMetricUnits: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
        use24HourClock: Boolean = true,
        leadHours: Int = AppSettings.DEFAULT_AUTO_LIVE_LEAD_HOURS
    ): String {
        val content = buildNotificationContent(flight, destWeather, useMetricUnits, nowMs, use24HourClock, leadHours)
        return buildString {
            append(flight.id).append('|')
            append(content.phase.name).append('|')
            append(flight.status.name).append('|')
            append(content.progressPercent).append('|')
            append(content.chipText).append('|')
            append(content.title).append('|')
            append(content.detailText).append('|')
            append(content.accentColorArgb).append('|')
            append(content.miniBanners.joinToString(",") { "${it.label}=${it.value}" })
        }
    }

    /** Pure-Kotlin diff-gate helper usable in JVM unit tests. */
    fun shouldNotify(previousSignature: String?, nextSignature: String): Boolean =
        previousSignature != nextSignature

    // ---- Field sanitation helpers (never render placeholder tokens) ----

    internal fun cleanText(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed.uppercase(Locale.ROOT) in PLACEHOLDER_TOKENS) return null
        return trimmed
    }

    internal fun cleanTerminal(raw: String?): String? {
        val cleaned = cleanText(raw) ?: return null
        val short = formatTerminalShort(cleaned)
        return if (short.isBlank() || short == "—") null else short
    }

    internal fun cleanGate(raw: String?): String? {
        val cleaned = cleanText(raw) ?: return null
        return cleanText(cleaned.replaceFirst(GATE_PREFIX_RE, ""))
    }

    internal fun cleanSeat(raw: String?): String? {
        val cleaned = cleanText(raw) ?: return null
        return cleanText(cleaned.replaceFirst(SEAT_PREFIX_RE, ""))
    }

    internal fun cleanBelt(raw: String?): String? {
        val cleaned = cleanText(raw) ?: return null
        return cleanText(cleaned.replaceFirst(BELT_PREFIX_RE, ""))
    }

    internal fun formatDestMetar(
        flight: Flight,
        destWeather: AirportWeather?,
        useMetricUnits: Boolean
    ): String? {
        val wx = destWeather ?: return null
        val temp = wx.formatTemperature(useMetricUnits)
        if (temp.isBlank() || temp == "—") return null
        return "${flight.destination.iata} $temp"
    }

    internal fun formatArrivalDelta(flight: Flight, actualArrMs: Long): String? {
        val diffMin = ((actualArrMs - flight.arrivalEpochMs) / MINUTE_MS).toInt()
        return when {
            diffMin <= -2 -> "(${-diffMin}m early)"
            diffMin >= 2 -> "(${diffMin}m late)"
            else -> "(on time)"
        }
    }
}