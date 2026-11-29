package io.github.tsryo.wayswap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class RouteFileReaderTest {

    private fun fixture(name: String): ByteArray =
        requireNotNull(javaClass.getResourceAsStream("/routes/$name")) { "missing fixture $name" }.use { it.readBytes() }

    private fun read(name: String) = RouteFileReader.read(fixture(name))

    @Test
    fun `reads a GPX track, its waypoints and the file's name`() {
        val file = read("single.gpx")
        assertEquals("Canal loop", file.name)
        assertEquals(listOf(listOf(LatLng(52.37, 4.89), LatLng(52.372, 4.895), LatLng(52.375, 4.9))), file.tracks)
        assertEquals(listOf("Start café", "Bridge"), file.waypoints.map { it.name })
        assertEquals(LatLng(52.375, 4.9), file.waypoints[1].position)
    }

    @Test
    fun `keeps each GPX segment as its own track and skips impossible points`() {
        val file = read("multi.gpx")
        assertEquals("Day one", file.name)
        assertEquals(listOf(2, 2, 2), file.tracks.map { it.size })
        assertEquals(LatLng(50.3, 4.3), file.tracks[1][1])
    }

    @Test
    fun `reads a GPX 1_0 route as a track and its named points as waypoints`() {
        val file = read("route-only.gpx")
        assertEquals("Route & more", file.name)
        assertEquals(listOf(listOf(LatLng(48.0, 11.0), LatLng(48.1, 11.1), LatLng(48.2, 11.2))), file.tracks)
        assertEquals(listOf("Home", "Lake"), file.waypoints.map { it.name })
    }

    @Test
    fun `reads a TCX course and its course points`() {
        val file = read("course.tcx")
        assertEquals("Hill ride", file.name)
        assertEquals(listOf(listOf(LatLng(45.0, 6.0), LatLng(45.1, 6.1), LatLng(45.2, 6.2))), file.tracks)
        assertEquals(listOf("Summit"), file.waypoints.map { it.name })
    }

    @Test
    fun `reads KML lines and points, and leaves out areas`() {
        val file = read("line.kml")
        assertEquals("Light walk", file.name)
        assertEquals(listOf(listOf(LatLng(52.37, 4.9), LatLng(52.371, 4.901), LatLng(52.372, 4.902))), file.tracks)
        assertEquals(listOf("Artwork 1"), file.waypoints.map { it.name })
    }

    @Test
    fun `reads a recorded KML track`() {
        val file = read("gx-track.kml")
        assertEquals("Recorded", file.name)
        assertEquals(listOf(listOf(LatLng(51.1, 4.1), LatLng(51.2, 4.2))), file.tracks)
    }

    @Test
    fun `reads the KML inside a KMZ`() {
        val kmz = ByteArrayOutputStream().also { bytes ->
            ZipOutputStream(bytes).use { zip ->
                zip.putNextEntry(ZipEntry("files/icon.png"))
                zip.write(byteArrayOf(1, 2, 3))
                zip.putNextEntry(ZipEntry("doc.kml"))
                zip.write(fixture("line.kml"))
            }
        }.toByteArray()
        val file = RouteFileReader.read(kmz)
        assertEquals("Light walk", file.name)
        assertEquals(3, file.tracks.single().size)
    }

    @Test
    fun `says plainly when a file isn't a route`() {
        val other = assertThrows(ConversionException::class.java) { read("not-a-route.xml") }
        assertTrue(other.message!!.contains("GPX, TCX, KML or KMZ"))
        assertThrows(ConversionException::class.java) { RouteFileReader.read("just some text".toByteArray()) }
        assertThrows(ConversionException::class.java) { RouteFileReader.read(byteArrayOf()) }
    }

    @Test
    fun `says plainly when a route file has no route in it`() {
        val empty = """<?xml version="1.0"?><gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"></gpx>"""
        val error = assertThrows(ConversionException::class.java) { RouteFileReader.read(empty.toByteArray()) }
        assertTrue(error.message!!.contains("no route"))
    }

    @Test
    fun `refuses a document type declaration, which could pull in outside files`() {
        val xxe = """<?xml version="1.0"?><!DOCTYPE gpx [<!ENTITY x SYSTEM "file:///etc/passwd">]>""" +
            """<gpx xmlns="http://www.topografix.com/GPX/1/1"><wpt lat="1" lon="1"><name>&x;</name></wpt></gpx>"""
        assertThrows(ConversionException::class.java) { RouteFileReader.read(xxe.toByteArray()) }
    }
}
