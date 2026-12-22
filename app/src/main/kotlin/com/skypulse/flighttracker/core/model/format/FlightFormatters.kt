package com.skypulse.flighttracker.core.model.format

import kotlin.math.abs

/**
 * Single source of truth for small, pure text formatters shared by the Flights, Passport, Live
 * notification and Widget features. Pure Kotlin (no Android types) so it is JVM unit-testable.
 */
object FlightFormatters {
    private const val MINUTES_PER_DAY = 24 * 60
    private val SUPERSCRIPT_DIGITS = charArrayOf(
        '\u2070', '\u00B9', '\u00B2', '\u00B3', '\u2074', '\u2075', '\u2076', '\u2077', '\u2078', '\u2079'
    )
    private const val SUPERSCRIPT_PLUS = "\u207A"
    private const val SUPERSCRIPT_MINUS = "\u207B"
    private const val ROUTE_ARROW = "\u2192"

    /** `"BLR → SIN"` style route label. */
    fun routeLabel(originIata: String, destinationIata: String): String =
        "$originIata $ROUTE_ARROW $destinationIata"

    /** Delay badge such as `"+25m"`, or `null` when the flight is not delayed. */
    fun delayBadge(delayMinutes: Int): String? =
        if (delayMinutes > 0) "+${delayMinutes}m" else null

    /** Terminal + gate line such as `"T2 Gate B14"`, or `null` when both are blank. */
    fun terminalGate(terminal: String?, gate: String?): String? {
        val joined = listOfNotNull(terminal, gate?.let { "Gate $it" }).joinToString(" ")
        return joined.ifBlank { null }
    }

    /**
     * Compact countdown used by notification chips: `"3d4h"`, `"12h"`, `"6h20m"`, `"45m"`.
     * Hours at or above 10 drop minutes to stay within the chip character budget.
     */
    fun chipCountdown(totalMinutes: Int): String {
        val mins = totalMinutes.coerceAtLeast(0)
        val days = mins / MINUTES_PER_DAY
        val hours = (mins % MINUTES_PER_DAY) / 60
        val minutes = mins % 60
        return when {
            days > 0 -> if (hours > 0) "${days}d${hours}h" else "${days}d"
            hours >= 10 -> "${hours}h"
            hours > 0 && minutes == 0 -> "${hours}h"
            hours > 0 -> "${hours}h${minutes.toString().padStart(2, '0')}m"
            else -> "${minutes}m"
        }
    }

    /** Compact countdown used by the 2x1 widget pill: `"3d4h"`, `"6h20m"`, `"45m"`. */
    fun pillCountdown(totalMinutes: Int): String {
        val mins = totalMinutes.coerceAtLeast(0)
        val days = mins / MINUTES_PER_DAY
        val hours = (mins % MINUTES_PER_DAY) / 60
        val minutes = mins % 60
        return when {
            days > 0 -> "${days}d${hours}h"
            hours > 0 -> "${hours}h${minutes.toString().padStart(2, '0')}m"
            else -> "${minutes}m"
        }
    }

    /** Unicode superscript day offset: `""` for 0, `"⁺¹"`, `"⁺²"`, `"⁻¹"`. */
    fun arrivalDayOffsetSuperscript(dayOffset: Int): String {
        if (dayOffset == 0) return ""
        val sign = if (dayOffset > 0) SUPERSCRIPT_PLUS else SUPERSCRIPT_MINUS
        val digits = abs(dayOffset).toString().map { SUPERSCRIPT_DIGITS[it - '0'] }.joinToString("")
        return "$sign$digits"
    }
}
