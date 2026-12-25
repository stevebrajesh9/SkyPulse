package com.skypulse.flighttracker.feature.importexport.calendar

import android.content.Intent
import android.provider.CalendarContract
import com.skypulse.flighttracker.core.model.clock.FlightClock
import com.skypulse.flighttracker.core.model.flight.Flight

/** Pure-Kotlin calendar event draft built from a tracked [Flight] (unit-testable on JVM). */
data class CalendarEventDraft(
    val title: String,
    val description: String,
    val location: String,
    val beginEpochMs: Long,
    val endEpochMs: Long
)

/**
 * Exports any flight into the user's preferred Calendar app via [Intent.ACTION_INSERT] on
 * [CalendarContract.Events.CONTENT_URI] — requires ZERO `WRITE_CALENDAR` permission.
 */
object FlightCalendarExporter {

    fun buildDraft(flight: Flight, use24HourClock: Boolean = true): CalendarEventDraft {
        val depMs = FlightClock.effectiveDeparture(flight)
        val arrMs = FlightClock.effectiveArrival(flight).coerceAtLeast(depMs + 30L * 60_000L)
        val title = "${flight.flightNumber} · ${flight.origin.iata} → ${flight.destination.iata}"
        val location = buildString {
            append(flight.origin.name.ifBlank { flight.origin.city })
            append(" (${flight.origin.iata})")
            if (flight.shortTerminal != "—") append(" · ${flight.shortTerminal}")
            if (flight.gate.isNotBlank()) append(" Gate ${flight.gate}")
        }
        val lines = buildList {
            add("${flight.airlineName} ${flight.flightNumber}")
            add("Route: ${flight.origin.city} (${flight.origin.iata}) → ${flight.destination.city} (${flight.destination.iata})")
            add("Departure: ${flight.formatDepartureTime(use24HourClock)} local (${flight.origin.iata})")
            add("Arrival: ${FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock)} local (${flight.destination.iata})")
            if (flight.shortTerminal != "—" || flight.gate.isNotBlank()) {
                val termGate = listOfNotNull(
                    flight.shortTerminal.takeIf { it != "—" },
                    flight.gate.takeIf { it.isNotBlank() }?.let { "Gate $it" }
                ).joinToString(" · ")
                add("Departure Gate: $termGate")
            }
            if (flight.seat.isNotBlank()) add("Seat: ${flight.seat}")
            if (flight.bookingRef.isNotBlank()) add("Booking Ref (PNR): ${flight.bookingRef}")
            if (flight.displayAircraftLabel.isNotBlank()) add("Aircraft: ${flight.displayAircraftLabel}")
            add("Added from SkyPulse")
        }
        return CalendarEventDraft(
            title = title,
            description = lines.joinToString("\n"),
            location = location,
            beginEpochMs = depMs,
            endEpochMs = arrMs
        )
    }

    fun buildInsertIntent(flight: Flight, use24HourClock: Boolean = true): Intent {
        val draft = buildDraft(flight, use24HourClock)
        return Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, draft.beginEpochMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, draft.endEpochMs)
            putExtra(CalendarContract.Events.TITLE, draft.title)
            putExtra(CalendarContract.Events.DESCRIPTION, draft.description)
            putExtra(CalendarContract.Events.EVENT_LOCATION, draft.location)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
