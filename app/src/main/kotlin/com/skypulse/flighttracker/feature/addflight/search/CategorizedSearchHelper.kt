package com.skypulse.flighttracker.feature.addflight.search

import com.skypulse.flighttracker.core.directory.airlines.AirlineDirectory
import com.skypulse.flighttracker.core.directory.airlines.AirlineRecord
import com.skypulse.flighttracker.core.directory.airports.AirportDirectory
import com.skypulse.flighttracker.core.model.flight.Airport
import com.skypulse.flighttracker.core.model.flight.Flight
import java.util.Locale

data class AirlineSearchHit(
    val airline: AirlineRecord,
    val score: Int
)

data class AirportSearchHit(
    val airport: Airport,
    val score: Int
)

data class CategorizedSearchResults(
    val query: String,
    val airlines: List<AirlineSearchHit>,
    val airports: List<AirportSearchHit>
) {
    val isEmpty: Boolean get() = airlines.isEmpty() && airports.isEmpty()
}

/**
 * Pure-Kotlin categorized matcher returning BOTH grouped Airlines (up to 4) and Airports (up to 6)
 * simultaneously for byAir-style dual-section search.
 */
object CategorizedSearchHelper {

    private val MAJOR_AIRLINES = setOf(
        "SQ", "TR", "EK", "EY", "QR", "AI", "6E", "UK", "QP", "IX",
        "LH", "LX", "OS", "SN", "BA", "AF", "KL", "IB", "VY", "FR", "U2", "W6", "TK", "AZ",
        "DL", "UA", "AA", "WN", "B6", "AS", "AC", "WS", "AM", "LA", "AV",
        "CX", "NH", "JL", "KE", "OZ", "TG", "MH", "GA", "PR", "VN", "BR", "CI", "MU", "CA", "CZ",
        "QF", "VA", "NZ", "JQ", "SA", "ET", "MS", "FZ", "G9", "WY", "SV", "RJ", "SK", "AY", "TP", "EI"
    )

    private val MAJOR_AIRPORT_HUBS = setOf(
        "SIN", "DXB", "LHR", "JFK", "LAX", "SFO", "ORD", "ATL", "DFW", "DEN", "SEA", "MIA", "BOS", "EWR",
        "CDG", "AMS", "FRA", "MUC", "MAD", "BCN", "FCO", "ZRH", "VIE", "IST", "DOH", "AUH", "KUL", "BKK",
        "HKG", "ICN", "NRT", "HND", "PEK", "PVG", "CAN", "TPE", "MNL", "CGK", "SYD", "MEL", "AKL", "BNE",
        "DEL", "BOM", "BLR", "MAA", "HYD", "CCU", "COK", "AMD", "GOI", "PNQ", "YYZ", "YVR", "GRU", "MEX",
        "JNB", "CAI", "ADD", "NBO", "LGW", "MAN", "DUB", "CPH", "OSL", "ARN", "HEL", "LIS"
    )

    private val AIRLINE_ALIASES = mapOf(
        "singapore" to "SQ",
        "sia" to "SQ",
        "scoot" to "TR",
        "indigo" to "6E",
        "air india" to "AI",
        "airindia" to "AI",
        "akasa" to "QP",
        "emirates" to "EK",
        "etihad" to "EY",
        "qatar" to "QR",
        "lufthansa" to "LH",
        "british" to "BA",
        "ryanair" to "FR",
        "easyjet" to "U2",
        "klm" to "KL",
        "delta" to "DL",
        "united" to "UA",
        "american" to "AA",
        "turkish" to "TK",
        "cathay" to "CX",
        "qantas" to "QF",
        "ana" to "NH",
        "jal" to "JL",
        "korean" to "KE",
        "thai" to "TG",
        "malaysia" to "MH",
        "garuda" to "GA",
        "eva" to "BR",
        "swiss" to "LX",
        "austrian" to "OS",
        "finnair" to "AY",
        "iberia" to "IB",
        "air france" to "AF",
        "virgin" to "VS",
        "flydubai" to "FZ",
        "air arabia" to "G9"
    )

    fun categorizedSearch(
        query: String,
        savedFlights: List<Flight> = emptyList(),
        airlines: Collection<AirlineRecord> = AirlineDirectory.allAirlines(),
        airports: Collection<Airport> = AirportDirectory.allAirports(),
        airlineLimit: Int = 4,
        airportLimit: Int = 6
    ): CategorizedSearchResults {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.length < 2) {
            return CategorizedSearchResults(query = query, airlines = emptyList(), airports = emptyList())
        }

        val savedAirlines = savedFlights.map { it.airlineCode.uppercase(Locale.ROOT) }.toSet()
        val savedAirports = savedFlights.flatMap { listOf(it.origin.iata.uppercase(Locale.ROOT), it.destination.iata.uppercase(Locale.ROOT)) }.toSet()

        val airlineHits = ArrayList<AirlineSearchHit>()
        val seenAirlineCodes = HashSet<String>()
        val qLen = q.length
        val maxFuzzy = if (qLen >= 6) 2 else if (qLen >= 4) 1 else 0

        for (rec in airlines) {
            val iataL = rec.iata.lowercase(Locale.ROOT)
            val icaoL = rec.icao.lowercase(Locale.ROOT)
            val nameL = rec.name.lowercase(Locale.ROOT)
            val nameNoSpace = nameL.replace(" ", "")
            val firstWord = nameL.substringBefore(' ')
            val iataUp = rec.iata.uppercase(Locale.ROOT)

            var score = when {
                iataL == q || icaoL == q -> 100
                nameL == q -> 96
                firstWord == q -> 90
                nameL.startsWith(q) -> 85
                iataL.startsWith(q) || icaoL.startsWith(q) -> 80
                nameL.contains(" $q") -> 72
                nameL.contains(q) || nameNoSpace.contains(q) -> 65
                maxFuzzy > 0 && FlightQueryParser.damerauLevenshteinWithin(firstWord, q, maxFuzzy) <= maxFuzzy -> 55
                else -> 0
            }

            if (score == 0) {
                val aliasCode = AIRLINE_ALIASES[q]
                if (aliasCode == iataUp) score = 88
            }

            if (score > 0 && seenAirlineCodes.add(iataUp)) {
                if (iataUp in MAJOR_AIRLINES) score += 20
                if (iataUp in savedAirlines) score += 8
                val lowerName = rec.name.lowercase(Locale.ROOT)
                if (lowerName.contains("cargo") || lowerName.contains("charter") || lowerName.contains("air force") || lowerName.contains("military")) {
                    score -= 18
                }
                airlineHits.add(AirlineSearchHit(rec, score))
            }
        }

        val sortedAirlines = airlineHits
            .sortedWith(compareByDescending<AirlineSearchHit> { it.score }.thenBy { it.airline.name.length }.thenBy { it.airline.name })
            .take(airlineLimit)

        val airportHits = ArrayList<AirportSearchHit>()
        val seenAirportCodes = HashSet<String>()

        for (apt in airports) {
            val iataL = apt.iata.lowercase(Locale.ROOT)
            val icaoL = apt.icao.lowercase(Locale.ROOT)
            val cityL = apt.city.lowercase(Locale.ROOT)
            val nameL = apt.name.lowercase(Locale.ROOT)
            val countryL = apt.country.lowercase(Locale.ROOT)
            val iataUp = apt.iata.uppercase(Locale.ROOT)

            var score = when {
                iataL == q || icaoL == q -> 110
                cityL == q -> 95
                cityL.startsWith(q) -> 85
                nameL.startsWith(q) -> 78
                iataL.startsWith(q) -> 75
                cityL.contains(q) -> 68
                nameL.contains(q) -> 62
                countryL == q -> 58
                countryL.startsWith(q) -> 52
                maxFuzzy > 0 && cityL.length >= 4 && FlightQueryParser.damerauLevenshteinWithin(cityL, q, maxFuzzy) <= maxFuzzy -> 50
                else -> 0
            }

            if (score > 0 && seenAirportCodes.add(iataUp)) {
                if (iataUp in MAJOR_AIRPORT_HUBS) score += 25
                if (iataUp in savedAirports) score += 10
                if (nameL.contains("international")) score += 8
                if (nameL.contains("air base") || nameL.contains("airbase") || nameL.contains("raf ") || nameL.contains("military")) {
                    score -= 30
                }
                airportHits.add(AirportSearchHit(apt, score))
            }
        }

        val sortedAirports = airportHits
            .sortedWith(compareByDescending<AirportSearchHit> { it.score }.thenBy { it.airport.iata })
            .take(airportLimit)

        return CategorizedSearchResults(
            query = query,
            airlines = sortedAirlines,
            airports = sortedAirports
        )
    }

    /** Pure-Kotlin country name -> flag emoji mapper covering major global aviation markets. */
    fun countryFlagEmoji(country: String?): String {
        val key = country?.trim()?.lowercase(Locale.ROOT) ?: return "🌐"
        if (key.isEmpty()) return "🌐"
        val iso2 = COUNTRY_ISO2[key] ?: COUNTRY_ISO2.entries.firstOrNull { key.contains(it.key) }?.value ?: return "🌐"
        if (iso2.length != 2) return "🌐"
        val first = Character.codePointAt(iso2, 0) - 0x41 + 0x1F1E6
        val second = Character.codePointAt(iso2, 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    /** Curated airline brand color hex (0xFFRRGGBB) for top global carriers with clean hashed fallback. */
    fun airlineBrandColorHex(iata: String): Long {
        val code = iata.trim().uppercase(Locale.ROOT)
        AIRLINE_COLORS[code]?.let { return it }
        val palette = FALLBACK_BADGE_COLORS
        val idx = (code.hashCode() and 0x7FFFFFFF) % palette.size
        return palette[idx]
    }

    private val FALLBACK_BADGE_COLORS = longArrayOf(
        0xFF2563EB, 0xFF0D9488, 0xFF7C3AED, 0xFFDC2626, 0xFFEA580C, 0xFF0284C7, 0xFF4F46E5, 0xFF059669
    )

    private val AIRLINE_COLORS = mapOf(
        "SQ" to 0xFF00205B, "TR" to 0xFFFFE600, "EK" to 0xFFD71921, "EY" to 0xFFB4975A, "QR" to 0xFF5C0632,
        "AI" to 0xFFED1C24, "6E" to 0xFF001B94, "UK" to 0xFF522D6D, "QP" to 0xFFFF6600, "IX" to 0xFFD9261C,
        "LH" to 0xFF05164D, "LX" to 0xFFE30613, "OS" to 0xFFD51317, "BA" to 0xFF075AAA, "AF" to 0xFF002157,
        "KL" to 0xFF00A1DE, "IB" to 0xFFD71920, "FR" to 0xFF073590, "U2" to 0xFFFF6600, "W6" to 0xFFC6007E,
        "TK" to 0xFFC70A0C, "DL" to 0xFF003366, "UA" to 0xFF002244, "AA" to 0xFF0078D2, "WN" to 0xFF304CB2,
        "B6" to 0xFF003876, "AS" to 0xFF01426A, "AC" to 0xFFF01428, "CX" to 0xFF006564, "NH" to 0xFF001C71,
        "JL" to 0xFFCC0000, "KE" to 0xFF00A8E0, "OZ" to 0xFFCC0033, "TG" to 0xFF4B2E83, "MH" to 0xFF003087,
        "GA" to 0xFF006B75, "PR" to 0xFF0038A8, "VN" to 0xFF00677F, "BR" to 0xFF00843D, "CI" to 0xFFD86C9F,
        "QF" to 0xFFE40000, "VA" to 0xFFCC0000, "NZ" to 0xFF1A1A1A, "FZ" to 0xFF0068B3, "G9" to 0xFFCE0E2D,
        "AY" to 0xFF0B1560, "SK" to 0xFF000066, "TP" to 0xFF5DA547, "EI" to 0xFF006272, "VS" to 0xFFE10A0A,
        "SA" to 0xFF007749, "ET" to 0xFF078930, "MS" to 0xFF002D72, "SV" to 0xFF006C35, "WY" to 0xFF009B77,
        "RJ" to 0xFF1B1F3B, "MU" to 0xFF002F6C, "CA" to 0xFFE30613, "CZ" to 0xFF008BCE, "LA" to 0xFF1B0088
    )

    private val COUNTRY_ISO2 = mapOf(
        "singapore" to "SG", "india" to "IN", "united arab emirates" to "AE", "uae" to "AE",
        "united kingdom" to "GB", "uk" to "GB", "great britain" to "GB", "united states" to "US",
        "usa" to "US", "australia" to "AU", "new zealand" to "NZ", "canada" to "CA",
        "germany" to "DE", "france" to "FR", "spain" to "ES", "italy" to "IT", "netherlands" to "NL",
        "switzerland" to "CH", "austria" to "AT", "belgium" to "BE", "portugal" to "PT", "ireland" to "IE",
        "sweden" to "SE", "norway" to "NO", "denmark" to "DK", "finland" to "FI", "poland" to "PL",
        "turkey" to "TR", "greece" to "GR", "qatar" to "QA", "saudi arabia" to "SA", "oman" to "OM",
        "bahrain" to "BH", "kuwait" to "KW", "jordan" to "JO", "egypt" to "EG", "south africa" to "ZA",
        "ethiopia" to "ET", "kenya" to "KE", "morocco" to "MA", "nigeria" to "NG",
        "japan" to "JP", "south korea" to "KR", "korea" to "KR", "china" to "CN", "hong kong" to "HK",
        "taiwan" to "TW", "macau" to "MO", "thailand" to "TH", "malaysia" to "MY", "indonesia" to "ID",
        "vietnam" to "VN", "philippines" to "PH", "sri lanka" to "LK", "maldives" to "MV", "nepal" to "NP",
        "bangladesh" to "BD", "pakistan" to "PK", "brazil" to "BR", "mexico" to "MX", "argentina" to "AR",
        "chile" to "CL", "colombia" to "CO", "peru" to "PE", "russia" to "RU", "israel" to "IL",
        "czech republic" to "CZ", "czechia" to "CZ", "hungary" to "HU", "romania" to "RO", "iceland" to "IS",
        "norway" to "NO", "croatia" to "HR", "scotland" to "GB", "england" to "GB"
    )
}
