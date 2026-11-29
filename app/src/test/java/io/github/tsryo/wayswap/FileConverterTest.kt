package io.github.tsryo.wayswap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class FileConverterTest {

    private fun fixture(name: String): ByteArray =
        requireNotNull(javaClass.getResourceAsStream("/routes/$name")).use { it.readBytes() }

    private fun gpx(body: String) =
        """<?xml version="1.0"?><gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1">$body</gpx>""".toByteArray()

    @Test
    fun `turns a multi-track file into one GPX track`() {
        val conversion = FileConverter.convert(fixture("multi.gpx"), "multi.gpx")
        assertEquals("Day one", conversion.name)
        assertEquals("Day one.gpx", conversion.fileName)
        assertEquals(6, conversion.points.size)
        assertEquals(1, Regex("<trk>").findAll(conversion.gpx).count())
        assertEquals(6, Regex("<trkpt ").findAll(conversion.gpx).count())
        assertTrue(conversion.notes.any { it.contains("Joined 3 parts") })
        assertTrue(conversion.origin.contains("multi.gpx"))
        assertEquals(null, conversion.mode)
        assertEquals(null, conversion.durationSeconds)
    }

    @Test
    fun `keeps the file's named points as stops`() {
        val conversion = FileConverter.convert(fixture("single.gpx"), null)
        assertEquals(listOf("Start café", "Bridge"), conversion.stops.map { it.name })
        assertEquals(2, Regex("<wpt ").findAll(conversion.gpx).count())
        assertTrue(conversion.distanceMeters in 700.0..900.0)
    }

    @Test
    fun `names the route after the file when the file has no name`() {
        val bytes = gpx("""<trk><trkseg><trkpt lat="1" lon="1"/><trkpt lat="1.01" lon="1"/></trkseg></trk>""")
        assertEquals("Evening ride", FileConverter.convert(bytes, "Evening ride.gpx").name)
        assertEquals("Route", FileConverter.convert(bytes, null).name)
    }

    @Test
    fun `says so when a file has points but no line`() {
        val bytes = gpx("""<wpt lat="1" lon="1"><name>A</name></wpt><wpt lat="2" lon="2"><name>B</name></wpt>""")
        val error = assertThrows(ConversionException::class.java) { FileConverter.convert(bytes, "pins.gpx") }
        assertTrue(error.message!!.contains("no line"))
    }

    @Test
    fun `warns above Beeline's turn-by-turn limit`() {
        val bytes = gpx("""<trk><trkseg><trkpt lat="40" lon="0"/><trkpt lat="60" lon="0"/></trkseg></trk>""")
        val conversion = FileConverter.convert(bytes, "long.gpx")
        assertTrue(conversion.notes.any { it.contains("1,500 km") })
    }

    @Test
    fun `thins a big file to fit the size limit`() {
        val points = (0 until 20_000).joinToString("") {
            """<trkpt lat="${52.0 + it * 0.00005}" lon="${5.0 + 0.0003 * sin(it / 15.0)}"/>"""
        }
        val conversion = FileConverter.convert(gpx("<trk><trkseg>$points</trkseg></trk>"), "big.gpx", maxBytes = 300_000)
        assertTrue(conversion.gpx.toByteArray().size <= 300_000)
        assertTrue(conversion.notes.any { it.startsWith("Thinned the line from 20000") })
    }
}
