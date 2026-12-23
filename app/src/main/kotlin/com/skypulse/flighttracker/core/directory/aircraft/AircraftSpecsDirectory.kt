package com.skypulse.flighttracker.core.directory.aircraft

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.util.Locale

@Serializable
data class AircraftSpec(
    val icao: String,
    val iata: String = "",
    val manufacturer: String,
    val modelName: String,
    val bodyType: String,
    val cruiseSpeedKmh: Int,
    val rangeKm: Int,
    val typicalSeats: String,
    val engines: String,
    val firstFlightYear: Int
)

/**
 * Offline directory of 100+ commercial aircraft specifications loaded on `Dispatchers.IO`
 * from bundled `assets/aircraft_specs.json`.
 */
object AircraftSpecsDirectory {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var specs: List<AircraftSpec> = emptyList()

    @Volatile
    private var byIcao: Map<String, AircraftSpec> = emptyMap()

    @Volatile
    private var byIata: Map<String, AircraftSpec> = emptyMap()

    val isLoaded: Boolean get() = specs.isNotEmpty()
    val size: Int get() = specs.size

    fun loadFromAssets(context: Context) {
        if (isLoaded) return
        synchronized(this) {
            if (isLoaded) return
            runCatching {
                context.assets.open("aircraft_specs.json").use { load(it) }
            }
        }
    }

    fun load(input: InputStream) {
        val text = input.bufferedReader(Charsets.UTF_8).readText()
        val parsed = json.decodeFromString<List<AircraftSpec>>(text)
        if (parsed.isNotEmpty()) {
            specs = parsed
            byIcao = parsed.associateBy { it.icao.trim().uppercase(Locale.ROOT) }
            byIata = parsed.filter { it.iata.isNotBlank() }
                .associateBy { it.iata.trim().uppercase(Locale.ROOT) }
        }
    }

    /** Smart lookup by ICAO code (`A359`), IATA code (`359`), or model name (`A350-900`, `Boeing 787-9`). */
    fun find(rawQuery: String?): AircraftSpec? {
        val q = rawQuery?.trim() ?: return null
        if (q.isEmpty()) return null
        val up = q.uppercase(Locale.ROOT)
        byIcao[up]?.let { return it }
        byIata[up]?.let { return it }

        val norm = q.lowercase(Locale.ROOT)
            .replace("airbus", "")
            .replace("boeing", "")
            .replace("embraer", "")
            .replace("bombardier", "")
            .replace("dreamliner", "")
            .replace(" ", "")
            .replace("-", "")

        return specs.firstOrNull { spec ->
            val modelNorm = spec.modelName.lowercase(Locale.ROOT)
                .replace("dreamliner", "")
                .replace(" ", "")
                .replace("-", "")
            modelNorm == norm || modelNorm.startsWith(norm) || norm.startsWith(modelNorm)
        } ?: specs.firstOrNull { spec ->
            val modelL = spec.modelName.lowercase(Locale.ROOT)
            val queryL = q.lowercase(Locale.ROOT)
            queryL.contains(spec.icao.lowercase(Locale.ROOT)) ||
                modelL.contains(queryL) ||
                queryL.contains(modelL)
        }
    }
}
