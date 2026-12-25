package com.skypulse.flighttracker.feature.importexport.share

import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.Flight
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.Locale
import java.util.UUID
import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.feature.addflight.search.FlightFactory

/**
 * Compact, self-contained payload encoded inside `skypulse://import?v=1&d=<base64url>` share links.
 * Private fields ([seat], [pnr]) are stripped when encoding with `includePrivate = false`.
 */
@Serializable
data class SharedFlightPayload(
    val v: Int = FlightShareCodec.VERSION,
    val fn: String,
    val al: String = "",
    val ac: String = "",
    val org: String,
    val dst: String,
    val dep: Long,
    val arr: Long,
    val trm: String = "",
    val gat: String = "",
    val atrm: String = "",
    val agat: String = "",
    val typ: String = "",
    val reg: String = "",
    val seat: String = "",
    val pnr: String = "",
    val orgName: String = "",
    val orgCity: String = "",
    val orgTz: String = "",
    val dstName: String = "",
    val dstCity: String = "",
    val dstTz: String = ""
) {
    val flightNumber: String get() = fn
    val airlineName: String get() = al
    val airlineCode: String get() = ac
    val originIata: String get() = org
    val destinationIata: String get() = dst
    val departureEpochMs: Long get() = dep
    val arrivalEpochMs: Long get() = arr
    val terminal: String get() = trm
    val gate: String get() = gat
    val arrivalTerminal: String get() = atrm
    val arrivalGate: String get() = agat
    val aircraftType: String get() = typ
    val registration: String get() = reg
    val bookingRef: String get() = pnr

    /** Converts this payload into a local [Flight], resolving airports via [AirportDirectory] when available. */
    fun toFlight(sourceNote: String = "Shared Link"): Flight? {
        val cleanFn = FlightFactory.normalizeFlightNumber(fn) ?: fn.trim().uppercase(Locale.ROOT)
        if (cleanFn.isBlank() || org.length != 3 || dst.length != 3 || dep <= 0L || arr <= dep) {
            return null
        }
        val origin = AirportDirectory.findByIata(org) ?: Airport(
            iata = org.uppercase(Locale.ROOT),
            icao = "",
            name = orgName.ifBlank { org.uppercase(Locale.ROOT) },
            city = orgCity.ifBlank { org.uppercase(Locale.ROOT) },
            country = "",
            lat = 0.0,
            lon = 0.0,
            zoneId = orgTz.ifBlank { "UTC" }
        )
        val destination = AirportDirectory.findByIata(dst) ?: Airport(
            iata = dst.uppercase(Locale.ROOT),
            icao = "",
            name = dstName.ifBlank { dst.uppercase(Locale.ROOT) },
            city = dstCity.ifBlank { dst.uppercase(Locale.ROOT) },
            country = "",
            lat = 0.0,
            lon = 0.0,
            zoneId = dstTz.ifBlank { "UTC" }
        )
        val code = ac.ifBlank { cleanFn.substringBefore(' ').take(2) }.uppercase(Locale.ROOT)
        val airline = al.ifBlank {
            AirlineDirectory.airlineNameFor(code) ?: AirportDirectory.airlineNameFor(code)
        }
        return Flight(
            id = UUID.randomUUID().toString(),
            flightNumber = cleanFn,
            airlineName = airline,
            airlineCode = code,
            origin = origin,
            destination = destination,
            departureEpochMs = dep,
            arrivalEpochMs = arr,
            terminal = trm.trim(),
            gate = gat.trim().uppercase(Locale.ROOT),
            arrivalTerminal = atrm.trim(),
            arrivalGate = agat.trim().uppercase(Locale.ROOT),
            seat = seat.trim().uppercase(Locale.ROOT),
            bookingRef = pnr.trim().uppercase(Locale.ROOT),
            aircraftType = typ.trim().uppercase(Locale.ROOT),
            tailNumber = reg.trim().uppercase(Locale.ROOT),
            aircraftRegistration = reg.trim().uppercase(Locale.ROOT).takeIf { it.isNotBlank() },
            sourceNote = sourceNote
        )
    }
}

/**
 * Zero-server flight sharing codec producing compact `skypulse://import?v=1&d=<base64url>` links.
 * Uses `java.util.Base64` (available on minSdk 34 and pure JVM tests).
 */
object FlightShareCodec {

    const val SCHEME: String = "skypulse"
    const val HOST: String = "import"
    const val VERSION: Int = 1
    const val URI_PREFIX: String = "skypulse://import?v=1&d="

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    }

    private val SHARE_LINK_REGEX = Regex(
        """skypulse://import\?[^\s<>"')]+""",
        RegexOption.IGNORE_CASE
    )
    private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    /** Builds a [SharedFlightPayload] from [flight], stripping seat and bookingRef/PNR unless [includePrivate] is true. */
    fun toPayload(flight: Flight, includePrivate: Boolean = false): SharedFlightPayload =
        SharedFlightPayload(
            v = VERSION,
            fn = flight.flightNumber,
            al = flight.airlineName,
            ac = flight.airlineCode,
            org = flight.origin.iata.uppercase(Locale.ROOT),
            dst = flight.destination.iata.uppercase(Locale.ROOT),
            dep = flight.departureEpochMs,
            arr = flight.arrivalEpochMs,
            trm = flight.terminal,
            gat = flight.gate,
            atrm = flight.arrivalTerminal,
            agat = flight.arrivalGate,
            typ = flight.aircraftType,
            reg = flight.displayRegistration,
            seat = if (includePrivate) flight.seat else "",
            pnr = if (includePrivate) flight.bookingRef else "",
            orgName = flight.origin.name,
            orgCity = flight.origin.city,
            orgTz = flight.origin.zoneId,
            dstName = flight.destination.name,
            dstCity = flight.destination.city,
            dstTz = flight.destination.zoneId
        )

    /** Encodes [flight] as a `skypulse://import?v=1&d=<base64url-payload>` URI string. */
    fun encode(flight: Flight, includePrivate: Boolean = false): String =
        encodePayload(toPayload(flight, includePrivate))

    /** Encodes a [SharedFlightPayload] as a `skypulse://import?v=1&d=<base64url-payload>` URI string. */
    fun encodePayload(payload: SharedFlightPayload): String {
        val rawJson = json.encodeToString(payload)
        val encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(rawJson.toByteArray(Charsets.UTF_8))
        return "$URI_PREFIX$encoded"
    }

    /** Builds a clean human-readable share message containing the `skypulse://import?...` link. */
    fun buildShareText(flight: Flight, includePrivate: Boolean = false): String {
        val link = encode(flight, includePrivate)
        val depZoned = Instant.ofEpochMilli(flight.departureEpochMs).atZone(flight.origin.zone)
        val arrZoned = Instant.ofEpochMilli(flight.arrivalEpochMs).atZone(flight.destination.zone)
        val dateStr = DATE_FMT.format(depZoned)
        val depTimeStr = TIME_FMT.format(depZoned)
        val arrTimeStr = TIME_FMT.format(arrZoned)

        return buildString {
            append("SkyPulse Flight · ").append(flight.flightNumber)
            if (flight.airlineName.isNotBlank()) {
                append(" (").append(flight.airlineName).append(')')
            }
            append('\n')
            append(flight.origin.iata).append(" → ").append(flight.destination.iata)
            append(" · ").append(dateStr).append('\n')
            append("Dep ").append(depTimeStr).append(" · Arr ").append(arrTimeStr)
            append(" (").append(flight.formattedDuration).append(')')

            val gateParts = buildList {
                if (flight.terminal.isNotBlank()) add(flight.shortTerminal)
                if (flight.gate.isNotBlank()) add("Gate ${flight.gate}")
            }
            if (gateParts.isNotEmpty()) {
                append('\n').append(gateParts.joinToString(" · "))
            }

            if (includePrivate) {
                val privateParts = buildList {
                    if (flight.seat.isNotBlank()) add("Seat ${flight.seat}")
                    if (flight.bookingRef.isNotBlank()) add("Ref ${flight.bookingRef}")
                }
                if (privateParts.isNotEmpty()) {
                    append('\n').append(privateParts.joinToString(" · "))
                }
            }

            append("\n\nOpen in SkyPulse:\n").append(link)
        }
    }

    /**
     * Builds a concise, single-line plain-text summary suitable for WhatsApp/SMS/pickup drivers.
     * Always excludes private seat and booking reference (PNR) fields.
     */
    fun buildPlainTextSummary(flight: Flight, use24HourClock: Boolean = true): String {
        val depTermGate = listOfNotNull(
            flight.shortTerminal.takeIf { it != "—" && it.isNotBlank() },
            flight.gate.trim().takeIf { it.isNotBlank() }?.let { "Gate $it" }
        ).joinToString(", ")
        val arrTermGate = listOfNotNull(
            flight.shortArrivalTerminal.takeIf { it != "—" && it.isNotBlank() },
            flight.arrivalGate.trim().takeIf { it.isNotBlank() }?.let { "Gate $it" }
        ).joinToString(", ")
        val depSuffix = if (depTermGate.isNotBlank()) " ($depTermGate)" else ""
        val arrSuffix = if (arrTermGate.isNotBlank()) " ($arrTermGate)" else ""
        val airline = flight.airlineName.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        return buildString {
            append(flight.flightNumber).append(airline)
            append(" · ").append(flight.origin.iata).append(" → ").append(flight.destination.iata)
            append(" · ").append(flight.flightDate)
            append(" · Dep ").append(flight.formatDepartureTime(use24HourClock)).append(depSuffix)
            append(" · Arr ").append(com.skypulse.flighttracker.core.model.clock.FlightClock.formatArrivalTimeWithDayOffset(flight, use24HourClock)).append(arrSuffix)
        }
    }

    /** Decodes a `skypulse://import?v=1&d=...` URI string, returning null on invalid input. */
    fun decodeUri(uriString: String): SharedFlightPayload? {
        val trimmed = uriString.trim().trimEnd('.', ',', ';', '!', '>', ')')
        if (!trimmed.startsWith("$SCHEME://$HOST", ignoreCase = true)) return null
        val query = trimmed.substringAfter('?', "")
        if (query.isEmpty()) return null

        val params = LinkedHashMap<String, String>()
        for (pair in query.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            params[pair.substring(0, eq).lowercase(Locale.ROOT)] = pair.substring(eq + 1)
        }

        val version = params["v"]?.toIntOrNull() ?: VERSION
        if (version > VERSION) return null
        val data = params["d"]?.takeIf { it.isNotBlank() } ?: return null

        return runCatching {
            val decodedBytes = Base64.getUrlDecoder().decode(data)
            val rawJson = String(decodedBytes, Charsets.UTF_8)
            val payload = json.decodeFromString<SharedFlightPayload>(rawJson)
            if (payload.fn.isBlank() || payload.org.length != 3 || payload.dst.length != 3) null
            else if (payload.dep <= 0L || payload.arr <= payload.dep) null
            else payload
        }.getOrNull()
    }

    /** Scans arbitrary shared text (WhatsApp/SMS/email) for a `skypulse://import?...` link and decodes it. */
    fun extractFromText(text: String): SharedFlightPayload? {
        if (text.isBlank()) return null
        for (match in SHARE_LINK_REGEX.findAll(text)) {
            decodeUri(match.value)?.let { return it }
        }
        return null
    }

    /** True if [existingFlights] already contains the same flight number, origin, destination, and local departure date. */
    fun isDuplicate(candidate: SharedFlightPayload, existingFlights: List<Flight>): Boolean {
        val candNum = normalizeNumberKey(candidate.fn)
        val candOrg = candidate.org.trim().uppercase(Locale.ROOT)
        val candDst = candidate.dst.trim().uppercase(Locale.ROOT)
        val candZone = runCatching { ZoneId.of(candidate.orgTz.ifBlank { "UTC" }) }.getOrDefault(ZoneId.of("UTC"))
        val candDate = Instant.ofEpochMilli(candidate.dep).atZone(candZone).toLocalDate()

        return existingFlights.any { existing ->
            normalizeNumberKey(existing.flightNumber) == candNum &&
                existing.origin.iata.equals(candOrg, ignoreCase = true) &&
                existing.destination.iata.equals(candDst, ignoreCase = true) &&
                Instant.ofEpochMilli(existing.departureEpochMs).atZone(existing.origin.zone).toLocalDate() == candDate
        }
    }

    /** Convenience overload checking a [Flight] candidate against [existingFlights]. */
    fun isDuplicateFlight(candidate: Flight, existingFlights: List<Flight>): Boolean =
        isDuplicate(toPayload(candidate, includePrivate = false), existingFlights)

    private fun normalizeNumberKey(raw: String): String =
        raw.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
}
