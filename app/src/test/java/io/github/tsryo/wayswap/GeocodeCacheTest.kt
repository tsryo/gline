package io.github.tsryo.wayswap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GeocodeCacheTest {

    private var saved: String? = null
    private fun cache(maxEntries: Int = 500) = GeocodeCache(load = { saved }, save = { saved = it }, maxEntries = maxEntries)

    private val dam = LatLng(52.373, 4.893)

    @Test
    fun `finds a place again whatever its case and spacing`() {
        val cache = cache()
        cache.put("Dam Square, Amsterdam", dam)
        assertEquals(dam, cache.get("  dam   square,  AMSTERDAM "))
        assertNull(cache.get("Dam Square, Rotterdam"))
    }

    @Test
    fun `remembers places after a restart`() {
        cache().put("Dam Square, Amsterdam", dam)
        assertEquals(dam, cache().get("Dam Square, Amsterdam"))
    }

    @Test
    fun `keeps only the most recently used places`() {
        val cache = cache(maxEntries = 2)
        cache.put("a", LatLng(1.0, 1.0))
        cache.put("b", LatLng(2.0, 2.0))
        cache.get("a")
        cache.put("c", LatLng(3.0, 3.0))
        assertNull(cache.get("b"))
        assertEquals(LatLng(1.0, 1.0), cache.get("a"))
        assertEquals(LatLng(3.0, 3.0), cache().get("c"))
    }

    @Test
    fun `skips damaged saved lines`() {
        saved = "not a line\n52.1\t4.1\tgood place\nx\ty\tbad place"
        val cache = cache()
        assertEquals(LatLng(52.1, 4.1), cache.get("good place"))
        assertNull(cache.get("bad place"))
    }
}
