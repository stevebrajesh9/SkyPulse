package com.skypulse.flighttracker.core.directory.airports

import android.content.Context
import com.skypulse.flighttracker.core.model.flight.Airport
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.InputStream
import java.util.Locale
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Airport + airline reference data. Airports come from the bundled `assets/airports.json`
 * (≈7,900 airports with an IATA code, with time zones) so any real airport can be used.
 * Source: github.com/mwgg/Airports (MIT).
 */
object AirportDirectory {

    @Volatile
    private var byIata: Map<String, Airport> = emptyMap()

    @Volatile
    private var byIcao: Map<String, Airport> = emptyMap()

    private val NON_ALNUM_REGEX = Regex("[^A-Z0-9]")
    private val FLIGHT_NUM_REGEX = Regex("^([A-Z0-9]{2})(\\d{1,4})[A-Z]?$")

    val isLoaded: Boolean get() = byIata.isNotEmpty()
    val size: Int get() = byIata.size

    /** Loads the bundled airport list. Safe to call more than once. */
    fun loadFromAssets(context: Context) {
        if (isLoaded) return
        context.assets.open("airports.json").use { load(it) }
    }

    /** Parses the compact `[[iata,icao,name,city,countryIso,lat,lon,tz], ...]` list in a single pass. */
    fun load(input: InputStream) {
        val text = input.bufferedReader(Charsets.UTF_8).readText()
        val rows: JsonArray = Json.parseToJsonElement(text).jsonArray
        val iataMap = HashMap<String, Airport>(rows.size * 2)
        val icaoMap = HashMap<String, Airport>(rows.size * 2)
        val countryCache = HashMap<String, String>(256)
        for (row in rows) {
            val r = row.jsonArray
            if (r.size < 8) continue
            val iata = r[0].jsonPrimitive.content
            val lat = r[5].jsonPrimitive.doubleOrNull ?: continue
            val lon = r[6].jsonPrimitive.doubleOrNull ?: continue
            val iso = r[4].jsonPrimitive.content
            val icao = r[1].jsonPrimitive.content
            val name = r[2].jsonPrimitive.content
            val airport = Airport(
                iata = iata,
                icao = icao,
                name = name,
                city = r[3].jsonPrimitive.content.ifBlank { name },
                country = countryCache.getOrPut(iso) { countryName(iso) },
                lat = lat,
                lon = lon,
                zoneId = r[7].jsonPrimitive.content
            )
            iataMap[iata] = airport
            if (icao.length == 4) {
                icaoMap.putIfAbsent(icao.uppercase(Locale.ROOT), airport)
            }
        }
        byIcao = icaoMap
        byIata = iataMap
    }

    private fun countryName(iso: String): String {
        if (iso.length != 2) return iso
        val name = Locale.Builder().setRegion(iso.uppercase(Locale.ROOT)).build().getDisplayCountry(Locale.ENGLISH)
        return name.ifBlank { iso }
    }

    fun findByIata(code: String?): Airport? = code?.trim()?.uppercase(Locale.ROOT)?.let { byIata[it] }

    fun findByIcao(code: String?): Airport? = code?.trim()?.uppercase(Locale.ROOT)?.let { byIcao[it] }

    fun isKnownIata(code: String): Boolean = byIata.containsKey(code.trim().uppercase(Locale.ROOT))

    /** Snapshot view of all loaded airports (empty until [loadFromAssets] or [load] is called). */
    fun allAirports(): Collection<Airport> = byIata.values

    /** Airports whose IATA code, city or name starts with / contains [query] (for autocomplete hints). */
    fun search(query: String, limit: Int = 6): List<Airport> {
        val q = query.trim().uppercase(Locale.ROOT)
        if (q.length < 2) return emptyList()
        return byIata.values.asSequence()
            .filter {
                it.iata.startsWith(q) ||
                    it.city.uppercase(Locale.ROOT).contains(q) ||
                    it.name.uppercase(Locale.ROOT).contains(q)
            }
            .sortedWith(
                compareBy(
                    { it.iata != q },
                    { !it.iata.startsWith(q) },
                    { !it.city.uppercase(Locale.ROOT).startsWith(q) },
                    { it.iata }
                )
            )
            .take(limit)
            .toList()
    }

    private val countryNameToIso: Map<String, String> by lazy {
        Locale.getISOCountries().associateBy { iso ->
            Locale.Builder().setRegion(iso).build().getDisplayCountry(Locale.ENGLISH).lowercase(Locale.ROOT)
        }
    }

    /** Pure-Kotlin ISO-2 or English country name -> regional-indicator flag emoji (safe 🌐 fallback). */
    fun countryFlagEmoji(country: String?): String {
        val raw = country?.trim().orEmpty()
        if (raw.isEmpty()) return "\uD83C\uDF10"
        val iso = when {
            raw.length == 2 && raw.all { it.isLetter() } -> raw.uppercase(Locale.ROOT)
            else -> when (raw.lowercase(Locale.ROOT)) {
                "usa", "united states of america" -> "US"
                "uk", "great britain", "england" -> "GB"
                "uae" -> "AE"
                "south korea" -> "KR"
                "russia" -> "RU"
                "vietnam" -> "VN"
                "taiwan" -> "TW"
                else -> countryNameToIso[raw.lowercase(Locale.ROOT)]
            }
        } ?: return "\uD83C\uDF10"
        if (iso.length != 2) return "\uD83C\uDF10"
        val first = Character.toChars(0x1F1E6 + (iso[0] - 'A'))
        val second = Character.toChars(0x1F1E6 + (iso[1] - 'A'))
        return String(first) + String(second)
    }

    // ---------------------------------------------------------------- airlines

    private val airlineNames: Map<String, String> = mapOf(
        "SQ" to "Singapore Airlines", "BA" to "British Airways", "EK" to "Emirates", "QR" to "Qatar Airways",
        "EY" to "Etihad Airways", "AI" to "Air India", "6E" to "IndiGo", "QP" to "Akasa Air",
        "IX" to "Air India Express", "SG" to "SpiceJet", "UK" to "Vistara", "LH" to "Lufthansa",
        "AF" to "Air France", "KL" to "KLM", "LX" to "SWISS", "TK" to "Turkish Airlines",
        "VS" to "Virgin Atlantic", "UA" to "United Airlines", "DL" to "Delta Air Lines",
        "AA" to "American Airlines", "AC" to "Air Canada", "QF" to "Qantas", "NZ" to "Air New Zealand",
        "NH" to "ANA", "JL" to "Japan Airlines", "KE" to "Korean Air", "OZ" to "Asiana Airlines",
        "CX" to "Cathay Pacific", "TR" to "Scoot", "AK" to "AirAsia", "MH" to "Malaysia Airlines",
        "TG" to "Thai Airways", "VN" to "Vietnam Airlines", "BR" to "EVA Air", "CI" to "China Airlines",
        "PR" to "Philippine Airlines", "GA" to "Garuda Indonesia", "IB" to "Iberia", "AZ" to "ITA Airways",
        "OS" to "Austrian Airlines", "SK" to "SAS", "EI" to "Aer Lingus", "TP" to "TAP Air Portugal",
        "WN" to "Southwest Airlines", "B6" to "JetBlue", "AS" to "Alaska Airlines", "FR" to "Ryanair",
        "U2" to "easyJet", "VY" to "Vueling", "FZ" to "flydubai", "WY" to "Oman Air", "SV" to "Saudia",
        "G9" to "Air Arabia", "MS" to "EgyptAir", "ET" to "Ethiopian Airlines", "SA" to "South African Airways",
        "CA" to "Air China", "MU" to "China Eastern", "CZ" to "China Southern", "HU" to "Hainan Airlines",
        "3K" to "Jetstar Asia", "JQ" to "Jetstar", "VA" to "Virgin Australia", "AY" to "Finnair",
        "LO" to "LOT Polish Airlines", "SN" to "Brussels Airlines", "LA" to "LATAM", "AV" to "Avianca",
        "AM" to "Aeromexico", "UL" to "SriLankan Airlines", "BG" to "Biman Bangladesh", "PK" to "PIA"
    )

    private val iataToIcaoAirline: Map<String, String> = mapOf(
        "SQ" to "SIA", "BA" to "BAW", "EK" to "UAE", "QR" to "QTR", "EY" to "ETD", "AI" to "AIC",
        "6E" to "IGO", "QP" to "AKJ", "IX" to "AXB", "SG" to "SEJ", "UK" to "VTI", "LH" to "DLH",
        "AF" to "AFR", "KL" to "KLM", "LX" to "SWR", "TK" to "THY", "VS" to "VIR", "UA" to "UAL",
        "DL" to "DAL", "AA" to "AAL", "AC" to "ACA", "QF" to "QFA", "NZ" to "ANZ", "NH" to "ANA",
        "JL" to "JAL", "KE" to "KAL", "OZ" to "AAR", "CX" to "CPA", "TR" to "TGW", "AK" to "AXM",
        "MH" to "MAS", "TG" to "THA", "VN" to "HVN", "BR" to "EVA", "CI" to "CAL", "PR" to "PAL",
        "GA" to "GIA", "IB" to "IBE", "AZ" to "ITY", "OS" to "AUA", "SK" to "SAS", "EI" to "EIN",
        "TP" to "TAP", "WN" to "SWA", "B6" to "JBU", "AS" to "ASA", "FR" to "RYR", "U2" to "EZY",
        "VY" to "VLG", "FZ" to "FDB", "WY" to "OMA", "SV" to "SVA", "G9" to "ABY", "MS" to "MSR",
        "ET" to "ETH", "SA" to "SAA", "CA" to "CCA", "MU" to "CES", "CZ" to "CSN", "HU" to "CHH",
        "3K" to "JSA", "JQ" to "JST", "VA" to "VOZ", "AY" to "FIN", "LO" to "LOT", "SN" to "BEL",
        "LA" to "LAN", "AV" to "AVA", "AM" to "AMX", "UL" to "ALK", "BG" to "BBC", "PK" to "PIA"
    )

    fun airlineNameFor(code: String): String =
        airlineNames[code.trim().uppercase(Locale.ROOT)] ?: "${code.uppercase(Locale.ROOT)} Airlines"

    /** Converts an IATA flight number such as "BA 117" into the ICAO callsign "BAW117" used by ADS-B. */
    fun toIcaoCallsign(flightNumber: String): String {
        val normalized = flightNumber.uppercase(Locale.ROOT).replace(NON_ALNUM_REGEX, "")
        val match = FLIGHT_NUM_REGEX.find(normalized) ?: return normalized
        val prefix = match.groupValues[1]
        val digits = match.groupValues[2]
        return "${iataToIcaoAirline[prefix] ?: prefix}$digits"
    }

    // ---------------------------------------------------------------- geometry

    fun distanceKm(a: Airport, b: Airport): Double = distanceKm(a.lat, a.lon, b.lat, b.lon)

    fun distanceKm(lat1d: Double, lon1d: Double, lat2d: Double, lon2d: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2d - lat1d)
        val dLon = Math.toRadians(lon2d - lon1d)
        val lat1 = Math.toRadians(lat1d)
        val lat2 = Math.toRadians(lat2d)
        val sinDLat = sin(dLat / 2.0)
        val sinDLon = sin(dLon / 2.0)
        val h = sinDLat * sinDLat + cos(lat1) * cos(lat2) * sinDLon * sinDLon
        return 2.0 * r * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    fun estimateDurationMinutes(a: Airport, b: Airport): Int {
        val km = distanceKm(a, b)
        // Average block speed ~820 km/h + 35 mins taxi/climb/approach
        return ((km / 820.0) * 60.0 + 35.0).roundToInt().coerceAtLeast(50)
    }

    /**
     * Spherical linear interpolation along the great-circle path between two points.
     * Returns (lat, lon) in degrees for fraction t in [0.0, 1.0]. Longitude is in -180..180.
     */
    fun interpolateGreatCircle(a: Airport, b: Airport, t: Double): Pair<Double, Double> =
        interpolateGreatCircle(a.lat, a.lon, b.lat, b.lon, t)

    /**
     * Spherical linear interpolation along the great-circle path between two lat/lon coordinates.
     * Returns (lat, lon) in degrees for fraction t in [0.0, 1.0]. Longitude is in -180..180.
     */
    fun interpolateGreatCircle(
        lat1Deg: Double,
        lon1Deg: Double,
        lat2Deg: Double,
        lon2Deg: Double,
        t: Double
    ): Pair<Double, Double> {
        val clampedT = t.coerceIn(0.0, 1.0)
        val lat1 = Math.toRadians(lat1Deg)
        val lon1 = Math.toRadians(lon1Deg)
        val lat2 = Math.toRadians(lat2Deg)
        val lon2 = Math.toRadians(lon2Deg)

        val x1 = cos(lat1) * cos(lon1)
        val y1 = cos(lat1) * sin(lon1)
        val z1 = sin(lat1)

        val x2 = cos(lat2) * cos(lon2)
        val y2 = cos(lat2) * sin(lon2)
        val z2 = sin(lat2)

        val dot = (x1 * x2 + y1 * y2 + z1 * z2).coerceIn(-1.0, 1.0)
        val omega = acos(dot)
        if (omega < 1e-6) return lat1Deg to lon1Deg

        val sinOmega = sin(omega)
        val k1 = sin((1.0 - clampedT) * omega) / sinOmega
        val k2 = sin(clampedT * omega) / sinOmega

        val x = k1 * x1 + k2 * x2
        val y = k1 * y1 + k2 * y2
        val z = k1 * z1 + k2 * z2

        return Math.toDegrees(atan2(z, sqrt(x * x + y * y))) to Math.toDegrees(atan2(y, x))
    }

    /**
     * Points along the great-circle route with **unwrapped longitudes** (continuous, may exceed ±180)
     * so a route such as Tokyo → Los Angeles is drawn as one smooth curve instead of a line across the map.
     */
    fun greatCirclePath(a: Airport, b: Airport, steps: Int): List<Pair<Double, Double>> {
        val out = ArrayList<Pair<Double, Double>>(steps + 1)
        var prevLon = a.lon
        for (i in 0..steps) {
            val (lat, rawLon) = interpolateGreatCircle(a, b, i.toDouble() / steps)
            var lon = rawLon
            while (lon - prevLon > 180.0) lon -= 360.0
            while (lon - prevLon < -180.0) lon += 360.0
            prevLon = lon
            out.add(lat to lon)
        }
        return out
    }
}
