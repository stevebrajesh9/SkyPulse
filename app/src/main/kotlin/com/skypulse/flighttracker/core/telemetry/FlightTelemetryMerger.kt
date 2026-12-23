package com.skypulse.flighttracker.core.telemetry

import com.skypulse.flighttracker.core.model.flight.Flight

/**
 * Pure-Kotlin source priority & freshness merge layer for flight telemetry.
 *
 * Priority hierarchy:
 *   `USER_PASS` > `LIVE_ADSB` (live GPS/alt/speed/airborne phase)
 *   > `AIRLABS` (authoritative schedule, terminal, gate, baggage belt, delay, aircraft)
 *   > `KEYLESS_ROUTE`
 *
 * Critical fix for flights added before an AirLabs key was connected:
 * when `existing.hasEstimatedTimes == true` or `existing.dataSource == "KEYLESS_ROUTE"`,
 * an incoming `AIRLABS` sync overwrites stale placeholder times, terminal, gate, aircraft,
 * tail number, and delay in place, clearing `hasEstimatedTimes = false` and setting
 * `dataSource = "AIRLABS"`.
 */
object FlightTelemetryMerger {

    const val SOURCE_USER_PASS = "USER_PASS"
    const val SOURCE_LIVE_ADSB = "LIVE_ADSB"
    const val SOURCE_AIRLABS = "AIRLABS"
    const val SOURCE_KEYLESS_ROUTE = "KEYLESS_ROUTE"

    /**
     * Merges an incoming [incoming] update from [incomingSource] into [existing],
     * stamping `lastUpdatedEpochMs = nowMs`.
     */
    fun merge(
        existing: Flight,
        incoming: Flight,
        incomingSource: String,
        nowMs: Long
    ): Flight {
        return when (incomingSource) {
            SOURCE_AIRLABS -> mergeAirLabs(existing, incoming, nowMs)
            SOURCE_LIVE_ADSB -> mergeLiveAdsB(existing, incoming, nowMs)
            else -> incoming.copy(lastUpdatedEpochMs = nowMs)
        }
    }

    private fun mergeAirLabs(existing: Flight, incoming: Flight, nowMs: Long): Flight {
        val isStaleKeyless = existing.hasEstimatedTimes ||
            existing.dataSource == SOURCE_KEYLESS_ROUTE
        val isUserPass = existing.dataSource == SOURCE_USER_PASS

        val mergedDep = if (isStaleKeyless && incoming.departureEpochMs > 0L) {
            incoming.departureEpochMs
        } else if (incoming.departureEpochMs > 0L && !isUserPass) {
            incoming.departureEpochMs
        } else {
            existing.departureEpochMs
        }

        val mergedArr = if (isStaleKeyless && incoming.arrivalEpochMs > 0L) {
            incoming.arrivalEpochMs
        } else if (incoming.arrivalEpochMs > 0L && !isUserPass) {
            incoming.arrivalEpochMs
        } else {
            existing.arrivalEpochMs
        }

        val mergedTerminal = if (isStaleKeyless) {
            incoming.terminal.ifBlank { existing.terminal }
        } else {
            incoming.terminal.ifBlank { existing.terminal }
        }

        val mergedGate = incoming.gate.ifBlank { existing.gate }
        val mergedArrTerminal = incoming.arrivalTerminal.ifBlank { existing.arrivalTerminal }
        val mergedArrGate = incoming.arrivalGate.ifBlank { existing.arrivalGate }
        val mergedBelt = incoming.baggageBelt.ifBlank { existing.baggageBelt }
        val mergedAircraftType = if (isStaleKeyless) {
            incoming.aircraftType.ifBlank { existing.aircraftType }
        } else {
            incoming.aircraftType.ifBlank { existing.aircraftType }
        }
        val mergedTail = if (isStaleKeyless) {
            incoming.tailNumber.ifBlank { existing.tailNumber }
        } else {
            existing.tailNumber.ifBlank { incoming.tailNumber }
        }

        val resolvedSource = if (isUserPass) SOURCE_USER_PASS else SOURCE_AIRLABS
        val resolvedHasEstimated = if (isStaleKeyless) false else existing.hasEstimatedTimes

        // Preserve user-entered seat and PNR on USER_PASS flights
        val mergedSeat = if (isUserPass) existing.seat else existing.seat.ifBlank { incoming.seat }
        val mergedPnr = if (isUserPass) existing.bookingRef else existing.bookingRef.ifBlank { incoming.bookingRef }

        return existing.copy(
            departureEpochMs = mergedDep,
            arrivalEpochMs = mergedArr,
            terminal = mergedTerminal,
            gate = mergedGate,
            arrivalTerminal = mergedArrTerminal,
            arrivalGate = mergedArrGate,
            baggageBelt = mergedBelt,
            seat = mergedSeat,
            bookingRef = mergedPnr,
            aircraftType = mergedAircraftType,
            tailNumber = mergedTail,
            aircraftRegistration = incoming.aircraftRegistration?.takeIf { it.isNotBlank() }
                ?: existing.aircraftRegistration,
            aircraftManufacturer = incoming.aircraftManufacturer?.takeIf { it.isNotBlank() }
                ?: existing.aircraftManufacturer,
            aircraftOperator = incoming.aircraftOperator?.takeIf { it.isNotBlank() }
                ?: existing.aircraftOperator,
            aircraftPhotoUrl = incoming.aircraftPhotoUrl?.takeIf { it.isNotBlank() }
                ?: existing.aircraftPhotoUrl,
            icao24Hex = incoming.icao24Hex?.takeIf { it.isNotBlank() }
                ?: existing.icao24Hex,
            delayMinutes = incoming.delayMinutes,
            cancelled = incoming.cancelled || existing.cancelled,
            live = incoming.live ?: existing.live,
            sourceNote = incoming.sourceNote.ifBlank { existing.sourceNote },
            hasEstimatedTimes = resolvedHasEstimated,
            dataSource = resolvedSource,
            lastUpdatedEpochMs = nowMs
        )
    }

    private fun mergeLiveAdsB(existing: Flight, incoming: Flight, nowMs: Long): Flight {
        val resolvedSource = when {
            existing.dataSource == SOURCE_USER_PASS -> SOURCE_USER_PASS
            existing.dataSource == SOURCE_AIRLABS -> SOURCE_AIRLABS
            else -> SOURCE_LIVE_ADSB
        }
        return existing.copy(
            live = incoming.live ?: existing.live,
            aircraftType = existing.aircraftType.ifBlank { incoming.aircraftType },
            tailNumber = existing.tailNumber.ifBlank { incoming.tailNumber },
            aircraftRegistration = existing.aircraftRegistration?.takeIf { it.isNotBlank() }
                ?: incoming.aircraftRegistration,
            icao24Hex = existing.icao24Hex?.takeIf { it.isNotBlank() }
                ?: incoming.icao24Hex,
            sourceNote = incoming.sourceNote.ifBlank { existing.sourceNote },
            dataSource = resolvedSource,
            lastUpdatedEpochMs = nowMs
        )
    }
}
