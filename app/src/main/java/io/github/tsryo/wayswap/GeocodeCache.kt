package io.github.tsryo.wayswap

import java.util.Locale

/**
 * Remembers where place names were found, so a stop used again doesn't ask a geocoder again.
 * Nominatim's policy expects apps to cache. Saved as one "lat, tab, lng, tab, name" line per
 * place, most recently used last; only the newest [maxEntries] are kept.
 */
class GeocodeCache(
    private val load: () -> String?,
    private val save: (String) -> Unit,
    private val maxEntries: Int = 500,
) {
    private val places: LinkedHashMap<String, LatLng> by lazy {
        LinkedHashMap<String, LatLng>(16, 0.75f, true).apply {
            load()?.lineSequence()?.forEach { line ->
                val parts = line.split('\t', limit = 3)
                if (parts.size != 3) return@forEach
                val lat = parts[0].toDoubleOrNull()
                val lng = parts[1].toDoubleOrNull()
                if (lat != null && lng != null && LatLng(lat, lng).isValid) put(parts[2], LatLng(lat, lng))
            }
        }
    }

    fun get(query: String): LatLng? = synchronized(this) { places[key(query)] }

    fun put(query: String, position: LatLng) = synchronized(this) {
        places[key(query)] = position
        while (places.size > maxEntries) places.remove(places.keys.first())
        save(places.entries.joinToString("\n") { (name, p) -> "${p.lat}\t${p.lng}\t$name" })
    }

    private fun key(query: String) = query.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
}
