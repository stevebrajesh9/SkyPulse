package com.skypulse.flighttracker.core.telemetry.cache

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Lightweight, Mutex-guarded, atomic `.tmp` JSON cache for static route & aircraft metadata.
 *
 * Stored at `filesDir/skypulse_meta_cache_v1.json` (excluded from cloud backup by omission
 * from `backup_rules.xml` & `data_extraction_rules.xml`).
 *
 * TTL & eviction policy:
 *  - AirLabs `/api/v9/routes` entries: 7-day TTL, max 150 entries (LRU eviction)
 *  - Layer 2 ADSBdb / routeset / HexDB entries: 30-day TTL, max 250 entries (LRU eviction)
 */
class TelemetryMetadataCache(
    private val cacheFile: File,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    private var loaded = false
    private val airLabsRoutes = LinkedHashMap<String, CacheEntry>(16, 0.75f, true)
    private val layer2Metadata = LinkedHashMap<String, CacheEntry>(16, 0.75f, true)

    /** Clears all in-memory and on-disk cached route/aircraft metadata. */
    fun clear() {
        airLabsRoutes.clear()
        layer2Metadata.clear()
        loaded = true
        runCatching { cacheFile.delete() }
    }

    @Serializable
    private data class CacheEntry(
        val payloadJson: String,
        val cachedAtMs: Long,
        val lastAccessMs: Long
    )

    @Serializable
    private data class CacheSnapshot(
        val version: Int = 1,
        val airLabsRoutes: Map<String, CacheEntry> = emptyMap(),
        val layer2Metadata: Map<String, CacheEntry> = emptyMap()
    )

    suspend fun getAirLabsRoute(queryKey: String): String? = mutex.withLock {
        ensureLoadedLocked()
        val key = queryKey.trim().uppercase()
        val entry = airLabsRoutes[key] ?: return@withLock null
        val now = nowMs()
        if (now - entry.cachedAtMs > AIRLABS_ROUTE_TTL_MS) {
            airLabsRoutes.remove(key)
            return@withLock null
        }
        airLabsRoutes[key] = entry.copy(lastAccessMs = now)
        entry.payloadJson
    }

    suspend fun putAirLabsRoute(queryKey: String, payloadJson: String) = mutex.withLock {
        ensureLoadedLocked()
        val key = queryKey.trim().uppercase()
        val now = nowMs()
        airLabsRoutes[key] = CacheEntry(payloadJson = payloadJson, cachedAtMs = now, lastAccessMs = now)
        trimLruLocked(airLabsRoutes, MAX_AIRLABS_ROUTE_ENTRIES)
        persistLocked()
    }

    suspend fun getLayer2Metadata(lookupKey: String): String? = mutex.withLock {
        ensureLoadedLocked()
        val key = lookupKey.trim().uppercase()
        val entry = layer2Metadata[key] ?: return@withLock null
        val now = nowMs()
        if (now - entry.cachedAtMs > LAYER2_METADATA_TTL_MS) {
            layer2Metadata.remove(key)
            return@withLock null
        }
        layer2Metadata[key] = entry.copy(lastAccessMs = now)
        entry.payloadJson
    }

    suspend fun putLayer2Metadata(lookupKey: String, payloadJson: String) = mutex.withLock {
        ensureLoadedLocked()
        val key = lookupKey.trim().uppercase()
        val now = nowMs()
        layer2Metadata[key] = CacheEntry(payloadJson = payloadJson, cachedAtMs = now, lastAccessMs = now)
        trimLruLocked(layer2Metadata, MAX_LAYER2_METADATA_ENTRIES)
        persistLocked()
    }

    private fun ensureLoadedLocked() {
        if (loaded) return
        loaded = true
        if (!cacheFile.exists()) return
        runCatching {
            val snapshot = json.decodeFromString<CacheSnapshot>(cacheFile.readText())
            snapshot.airLabsRoutes.entries
                .sortedBy { it.value.lastAccessMs }
                .forEach { (k, v) -> airLabsRoutes[k] = v }
            snapshot.layer2Metadata.entries
                .sortedBy { it.value.lastAccessMs }
                .forEach { (k, v) -> layer2Metadata[k] = v }
        }
    }

    private fun trimLruLocked(map: LinkedHashMap<String, CacheEntry>, maxEntries: Int) {
        val iter = map.entries.iterator()
        while (map.size > maxEntries && iter.hasNext()) {
            iter.next()
            iter.remove()
        }
    }

    private fun persistLocked() {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val snapshot = CacheSnapshot(
                version = 1,
                airLabsRoutes = airLabsRoutes.toMap(),
                layer2Metadata = layer2Metadata.toMap()
            )
            val encoded = json.encodeToString(snapshot)
            val tmpFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            tmpFile.writeText(encoded)
            if (!tmpFile.renameTo(cacheFile)) {
                cacheFile.writeText(encoded)
                tmpFile.delete()
            }
        }
    }

    companion object {
        const val CACHE_FILE_NAME = "skypulse_meta_cache_v1.json"
        const val AIRLABS_ROUTE_TTL_MS = 7L * 24L * 60L * 60L * 1000L
        const val LAYER2_METADATA_TTL_MS = 30L * 24L * 60L * 60L * 1000L
        const val MAX_AIRLABS_ROUTE_ENTRIES = 150
        const val MAX_LAYER2_METADATA_ENTRIES = 250
    }
}
