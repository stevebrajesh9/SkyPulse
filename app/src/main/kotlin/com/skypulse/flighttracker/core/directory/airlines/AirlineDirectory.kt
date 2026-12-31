package com.skypulse.flighttracker.core.directory.airlines

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.InputStream
import java.util.Locale
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory

data class AirlineRecord(
    val iata: String,
    val icao: String,
    val name: String
)

/**
 * Offline IATA ↔ ICAO airline lookup directory and ADS-B transponder callsign converter.
 *
 * Lazily loads the bundled `assets/airlines.json` (derived from OpenFlights / standing-data)
 * while retaining a built-in fallback table of major global carriers so callsign conversion
 * works reliably even in isolated JVM unit tests before assets are loaded.
 */
object AirlineDirectory {

    private val callsignRegex = Regex("^([A-Z0-9]{2})0*(\\d{1,4})[A-Z]?$")
    private val nonAlnumRegex = Regex("[^A-Z0-9]")

    @Volatile
    private var byIata: Map<String, AirlineRecord> = emptyMap()

    @Volatile
    private var byIcao: Map<String, AirlineRecord> = emptyMap()

    @Volatile
    private var airportIcaoToIata: Map<String, String> = emptyMap()

    val isLoaded: Boolean get() = byIata.isNotEmpty()
    val size: Int get() = if (byIata.isNotEmpty()) byIata.size else builtInAirlines.size

    /** Loads the bundled `assets/airlines.json` dataset. Thread-safe and idempotent. */
    fun loadFromAssets(context: Context) {
        if (isLoaded) return
        synchronized(this) {
            if (isLoaded) return
            runCatching {
                context.assets.open("airlines.json").use { load(it) }
            }
        }
    }

    /** Parses compact `[[iata, icao, name], ...]` JSON stream into memory. */
    fun load(input: InputStream) {
        val text = input.bufferedReader(Charsets.UTF_8).readText()
        val rows: JsonArray = Json.parseToJsonElement(text).jsonArray
        val iataMap = HashMap<String, AirlineRecord>(rows.size * 2)
        val icaoMap = HashMap<String, AirlineRecord>(rows.size * 2)
        for (row in rows) {
            val r = row.jsonArray
            if (r.size < 3) continue
            val iata = r[0].jsonPrimitive.content.trim().uppercase(Locale.ROOT)
            val icao = r[1].jsonPrimitive.content.trim().uppercase(Locale.ROOT)
            val name = r[2].jsonPrimitive.content.trim()
            if (iata.length != 2 || icao.length != 3) continue
            val rec = AirlineRecord(iata = iata, icao = icao, name = name)
            iataMap[iata] = rec
            icaoMap.putIfAbsent(icao, rec)
        }
        if (iataMap.isNotEmpty()) {
            byIata = iataMap
            byIcao = icaoMap
        }
    }

    /**
     * Builds an ICAO -> IATA airport lookup index from bundled `assets/airports.json` so
     * ICAO-only route feeds (e.g. HexDB.io `VOBL-WSSS`) resolve across all ~7,900 airports.
     */
    fun loadAirportIcaoFromAssets(context: Context) {
        if (airportIcaoToIata.isNotEmpty()) return
        synchronized(this) {
            if (airportIcaoToIata.isNotEmpty()) return
            runCatching {
                context.assets.open("airports.json").use { loadAirportIcaoMap(it) }
            }
        }
    }

    fun loadAirportIcaoMap(input: InputStream) {
        val text = input.bufferedReader(Charsets.UTF_8).readText()
        val rows: JsonArray = Json.parseToJsonElement(text).jsonArray
        val map = HashMap<String, String>(rows.size * 2)
        for (row in rows) {
            val r = row.jsonArray
            if (r.size < 2) continue
            val iata = r[0].jsonPrimitive.content.trim().uppercase(Locale.ROOT)
            val icao = r[1].jsonPrimitive.content.trim().uppercase(Locale.ROOT)
            if (iata.length == 3 && icao.length == 4) {
                map.putIfAbsent(icao, iata)
            }
        }
        if (map.isNotEmpty()) {
            airportIcaoToIata = map
        }
    }

    /** Resolves an ICAO airport code (e.g. "VOBL", "WSSS") to its 3-letter IATA code ("BLR", "SIN"). */
    fun airportIataForIcao(icao: String?): String? {
        val code = icao?.trim()?.uppercase(Locale.ROOT) ?: return null
        if (code.length == 3 && AirportDirectory.findByIata(code) != null) return code
        return airportIcaoToIata[code]
            ?: AirportDirectory.findByIcao(code)?.iata
            ?: builtInAirportIcaoToIata[code]
    }

    fun findByIata(iata: String?): AirlineRecord? {
        val key = iata?.trim()?.uppercase(Locale.ROOT) ?: return null
        return byIata[key] ?: builtInAirlines[key]
    }

    fun findByIcao(icao: String?): AirlineRecord? {
        val key = icao?.trim()?.uppercase(Locale.ROOT) ?: return null
        return byIcao[key] ?: builtInAirlinesByIcao[key]
    }

    /** Offline substring search across bundled airlines (IATA, ICAO, or name). */
    fun searchAirlines(query: String, limit: Int = 4): List<AirlineRecord> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.length < 2) return emptyList()
        val source = if (byIata.isNotEmpty()) byIata.values else builtInAirlines.values
        return source.asSequence()
            .filter {
                it.iata.lowercase(Locale.ROOT).startsWith(q) ||
                    it.icao.lowercase(Locale.ROOT).startsWith(q) ||
                    it.name.lowercase(Locale.ROOT).contains(q)
            }
            .sortedWith(
                compareBy(
                    { !it.iata.lowercase(Locale.ROOT).equals(q) && !it.icao.lowercase(Locale.ROOT).equals(q) },
                    { !it.name.lowercase(Locale.ROOT).startsWith(q) },
                    { it.name.length },
                    { it.name }
                )
            )
            .take(limit)
            .toList()
    }

    /** Returns all loaded airlines (or built-in major carriers before assets are loaded). */
    fun allAirlines(): Collection<AirlineRecord> =
        if (byIata.isNotEmpty()) byIata.values else builtInAirlines.values

    fun icaoForIata(iata: String?): String? = findByIata(iata)?.icao

    fun iataForIcao(icao: String?): String? = findByIcao(icao)?.iata

    fun airlineNameFor(code: String?): String? {
        val key = code?.trim()?.uppercase(Locale.ROOT) ?: return null
        return findByIata(key)?.name ?: findByIcao(key)?.name
    }

    /**
     * Converts an IATA flight number (e.g. `SQ509`, `SQ 509`, `6E204`, `AI 101`, `BA117`) into
     * its 3-letter ICAO ADS-B transponder callsign (`SIA509`, `IGO204`, `AIC101`, `BAW117`).
     * Unknown prefixes and already-ICAO callsigns pass through unchanged (sanitized uppercase).
     */
    fun toIcaoCallsign(flightNumber: String): String {
        val cleaned = flightNumber.uppercase(Locale.ROOT).replace(nonAlnumRegex, "")
        if (cleaned.isEmpty()) return ""
        val match = callsignRegex.find(cleaned) ?: return cleaned
        val prefix = match.groupValues[1]
        if (prefix.none { it.isLetter() }) return cleaned
        val digits = match.groupValues[2].ifEmpty { "0" }
        val icaoPrefix = icaoForIata(prefix) ?: prefix
        return "$icaoPrefix$digits"
    }

    private val builtInAirlines: Map<String, AirlineRecord> = listOf(
        AirlineRecord("SQ", "SIA", "Singapore Airlines"),
        AirlineRecord("6E", "IGO", "IndiGo"),
        AirlineRecord("AI", "AIC", "Air India"),
        AirlineRecord("QP", "AKJ", "Akasa Air"),
        AirlineRecord("IX", "AXB", "Air India Express"),
        AirlineRecord("SG", "SEJ", "SpiceJet"),
        AirlineRecord("UK", "VTI", "Vistara"),
        AirlineRecord("BA", "BAW", "British Airways"),
        AirlineRecord("LH", "DLH", "Lufthansa"),
        AirlineRecord("EK", "UAE", "Emirates"),
        AirlineRecord("QR", "QTR", "Qatar Airways"),
        AirlineRecord("EY", "ETD", "Etihad Airways"),
        AirlineRecord("UA", "UAL", "United Airlines"),
        AirlineRecord("DL", "DAL", "Delta Air Lines"),
        AirlineRecord("AA", "AAL", "American Airlines"),
        AirlineRecord("AF", "AFR", "Air France"),
        AirlineRecord("KL", "KLM", "KLM Royal Dutch Airlines"),
        AirlineRecord("LX", "SWR", "SWISS"),
        AirlineRecord("TK", "THY", "Turkish Airlines"),
        AirlineRecord("VS", "VIR", "Virgin Atlantic"),
        AirlineRecord("AC", "ACA", "Air Canada"),
        AirlineRecord("QF", "QFA", "Qantas"),
        AirlineRecord("NZ", "ANZ", "Air New Zealand"),
        AirlineRecord("NH", "ANA", "All Nippon Airways"),
        AirlineRecord("JL", "JAL", "Japan Airlines"),
        AirlineRecord("KE", "KAL", "Korean Air"),
        AirlineRecord("OZ", "AAR", "Asiana Airlines"),
        AirlineRecord("CX", "CPA", "Cathay Pacific"),
        AirlineRecord("TR", "TGW", "Scoot"),
        AirlineRecord("AK", "AXM", "AirAsia"),
        AirlineRecord("MH", "MAS", "Malaysia Airlines"),
        AirlineRecord("TG", "THA", "Thai Airways"),
        AirlineRecord("VN", "HVN", "Vietnam Airlines"),
        AirlineRecord("BR", "EVA", "EVA Air"),
        AirlineRecord("CI", "CAL", "China Airlines"),
        AirlineRecord("PR", "PAL", "Philippine Airlines"),
        AirlineRecord("GA", "GIA", "Garuda Indonesia"),
        AirlineRecord("IB", "IBE", "Iberia"),
        AirlineRecord("AZ", "ITY", "ITA Airways"),
        AirlineRecord("OS", "AUA", "Austrian Airlines"),
        AirlineRecord("SK", "SAS", "SAS"),
        AirlineRecord("EI", "EIN", "Aer Lingus"),
        AirlineRecord("TP", "TAP", "TAP Air Portugal"),
        AirlineRecord("WN", "SWA", "Southwest Airlines"),
        AirlineRecord("B6", "JBU", "JetBlue"),
        AirlineRecord("AS", "ASA", "Alaska Airlines"),
        AirlineRecord("FR", "RYR", "Ryanair"),
        AirlineRecord("U2", "EZY", "easyJet"),
        AirlineRecord("VY", "VLG", "Vueling"),
        AirlineRecord("FZ", "FDB", "flydubai"),
        AirlineRecord("WY", "OMA", "Oman Air"),
        AirlineRecord("SV", "SVA", "Saudia"),
        AirlineRecord("G9", "ABY", "Air Arabia"),
        AirlineRecord("MS", "MSR", "EgyptAir"),
        AirlineRecord("ET", "ETH", "Ethiopian Airlines"),
        AirlineRecord("SA", "SAA", "South African Airways"),
        AirlineRecord("CA", "CCA", "Air China"),
        AirlineRecord("MU", "CES", "China Eastern Airlines"),
        AirlineRecord("CZ", "CSN", "China Southern Airlines"),
        AirlineRecord("HU", "CHH", "Hainan Airlines"),
        AirlineRecord("3K", "JSA", "Jetstar Asia"),
        AirlineRecord("JQ", "JST", "Jetstar Airways"),
        AirlineRecord("VA", "VOZ", "Virgin Australia"),
        AirlineRecord("AY", "FIN", "Finnair"),
        AirlineRecord("LO", "LOT", "LOT Polish Airlines"),
        AirlineRecord("SN", "BEL", "Brussels Airlines"),
        AirlineRecord("LA", "LAN", "LATAM Airlines"),
        AirlineRecord("AV", "AVA", "Avianca"),
        AirlineRecord("AM", "AMX", "Aeromexico"),
        AirlineRecord("UL", "ALK", "SriLankan Airlines"),
        AirlineRecord("BG", "BBC", "Biman Bangladesh Airlines"),
        AirlineRecord("PK", "PIA", "Pakistan International Airlines"),
        AirlineRecord("W6", "WZZ", "Wizz Air"),
        AirlineRecord("EW", "EWG", "Eurowings"),
        AirlineRecord("FI", "ICE", "Icelandair"),
        AirlineRecord("A3", "AEE", "Aegean Airlines"),
        AirlineRecord("JX", "SJX", "STARLUX Airlines"),
        AirlineRecord("NK", "NKS", "Spirit Airlines"),
        AirlineRecord("F9", "FFT", "Frontier Airlines"),
        AirlineRecord("WS", "WJA", "WestJet")
    ).associateBy { it.iata }

    private val builtInAirlinesByIcao: Map<String, AirlineRecord> =
        builtInAirlines.values.associateBy { it.icao }

    private val builtInAirportIcaoToIata: Map<String, String> = mapOf(
        "VOBL" to "BLR", "WSSS" to "SIN", "EGLL" to "LHR", "KJFK" to "JFK",
        "VIDP" to "DEL", "VABB" to "BOM", "VOMM" to "MAA", "VOHS" to "HYD",
        "VECC" to "CCU", "VOCI" to "COK", "VAAH" to "AMD", "VAPO" to "PNQ",
        "VOGO" to "GOI", "VOTV" to "TRV", "OMDB" to "DXB", "OMAA" to "AUH",
        "OTHH" to "DOH", "OOMS" to "MCT", "OERK" to "RUH", "OEJN" to "JED",
        "EDDF" to "FRA", "EDDM" to "MUC", "LFPG" to "CDG", "LFPO" to "ORY",
        "EHAM" to "AMS", "EGKK" to "LGW", "LEMD" to "MAD", "LEBL" to "BCN",
        "LIRF" to "FCO", "LIMC" to "MXP", "LSZH" to "ZRH", "LOWW" to "VIE",
        "LTFM" to "IST", "EFHK" to "HEL", "EKCH" to "CPH", "ESSA" to "ARN",
        "ENGM" to "OSL", "EIDW" to "DUB", "LPPT" to "LIS", "LGAV" to "ATH",
        "KLAX" to "LAX", "KSFO" to "SFO", "KORD" to "ORD", "KATL" to "ATL",
        "KDFW" to "DFW", "KDEN" to "DEN", "KSEA" to "SEA", "KMIA" to "MIA",
        "KBOS" to "BOS", "KEWR" to "EWR", "KIAD" to "IAD", "KLAS" to "LAS",
        "CYYZ" to "YYZ", "CYVR" to "YVR", "CYUL" to "YUL", "MMMX" to "MEX",
        "RJTT" to "HND", "RJAA" to "NRT", "RJBB" to "KIX", "RKSI" to "ICN",
        "VHHH" to "HKG", "RCTP" to "TPE", "ZSPD" to "PVG", "ZBAA" to "PEK",
        "ZGGG" to "CAN", "WMKK" to "KUL", "VTBS" to "BKK", "VVNB" to "HAN",
        "VVTS" to "SGN", "RPLL" to "MNL", "WIII" to "CGK", "WADD" to "DPS",
        "YSSY" to "SYD", "YMML" to "MEL", "YBBN" to "BNE", "NZAA" to "AKL",
        "HECA" to "CAI", "HAAB" to "ADD", "FAOR" to "JNB", "HKJK" to "NBO",
        "SBGR" to "GRU", "SCEL" to "SCL", "SKBO" to "BOG", "VCBI" to "CMB"
    )
}
