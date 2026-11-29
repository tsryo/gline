package io.github.tsryo.wayswap

import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.SAXException
import org.xml.sax.helpers.DefaultHandler
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.StringReader
import java.util.zip.ZipInputStream
import javax.xml.parsers.SAXParserFactory

/** A route read from a file: its name, its lines (each in order), and its named points. */
data class RouteFile(val name: String?, val tracks: List<List<LatLng>>, val waypoints: List<Stop>)

/**
 * Reads the routes other apps hand out: GPX (tracks, routes and waypoints), TCX (courses and
 * activities), KML (lines, points and recorded tracks) and KMZ (a zipped KML). Keeps only
 * positions and names; elevation and times are dropped.
 */
object RouteFileReader {
    private const val NOT_A_ROUTE = "That file isn't a route. WaySwap reads GPX, TCX, KML or KMZ files."
    private const val NO_ROUTE = "There's no route in that file: no track, and fewer than two points."

    /** A KMZ is a zip, so its KML could unpack to far more than the file's size. */
    private const val MAX_UNZIPPED_BYTES = 64 * 1024 * 1024

    fun read(bytes: ByteArray): RouteFile {
        val xml = if (isZip(bytes)) kmlInside(bytes) else bytes
        if (hasDoctype(xml)) throw ConversionException(NOT_A_ROUTE)
        val handler = Handler()
        try {
            parserFactory().newSAXParser().parse(InputSource(ByteArrayInputStream(xml)), handler)
        } catch (_: SAXException) {
            throw ConversionException(NOT_A_ROUTE)
        } catch (_: IOException) {
            throw ConversionException(NOT_A_ROUTE)
        }
        val file = handler.result()
        if (file.tracks.isEmpty() && file.waypoints.size < 2) throw ConversionException(NO_ROUTE)
        return file
    }

    private fun parserFactory() = SAXParserFactory.newInstance().apply {
        isNamespaceAware = true
        // Not every platform parser knows every feature; the doctype check above covers the rest.
        for ((feature, on) in listOf(
            "http://apache.org/xml/features/disallow-doctype-decl" to true,
            "http://xml.org/sax/features/external-general-entities" to false,
            "http://xml.org/sax/features/external-parameter-entities" to false,
        )) {
            runCatching { setFeature(feature, on) }
        }
    }

    private fun isZip(bytes: ByteArray) =
        bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() &&
            bytes[2] == 3.toByte() && bytes[3] == 4.toByte()

    /** The KMZ's main KML: `doc.kml` by convention, else the first `.kml` in it. */
    private fun kmlInside(bytes: ByteArray): ByteArray {
        var first: ByteArray? = null
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name.lowercase()
                    if (entry.isDirectory || !name.endsWith(".kml")) continue
                    val content = readCapped(zip)
                    if (name.substringAfterLast('/') == "doc.kml") return content
                    if (first == null) first = content
                }
            }
        } catch (_: IOException) {
            throw ConversionException(NOT_A_ROUTE)
        }
        return first ?: throw ConversionException(NOT_A_ROUTE)
    }

    private fun readCapped(zip: ZipInputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val n = zip.read(buffer)
            if (n < 0) return out.toByteArray()
            out.write(buffer, 0, n)
            if (out.size() > MAX_UNZIPPED_BYTES) throw ConversionException("That KMZ unpacks to more than WaySwap can read.")
        }
    }

    /**
     * True if a document type declaration comes before the first element. Route files never
     * need one, and one can pull in outside files or expand into huge text.
     */
    private fun hasDoctype(xml: ByteArray): Boolean {
        val text = String(xml, 0, minOf(xml.size, 64 * 1024), Charsets.ISO_8859_1)
        var i = if (text.startsWith("ï»¿")) 3 else 0 // UTF-8 byte order mark
        while (i < text.length) {
            when {
                text[i].isWhitespace() -> i++
                text.startsWith("<?", i) -> i = text.indexOf("?>", i).takeIf { it >= 0 }?.plus(2) ?: return false
                text.startsWith("<!--", i) -> i = text.indexOf("-->", i).takeIf { it >= 0 }?.plus(3) ?: return false
                else -> return text.startsWith("<!DOCTYPE", i)
            }
        }
        return false
    }

    private enum class Format { GPX, TCX, KML }

    private class Handler : DefaultHandler() {
        private var format: Format? = null
        private val path = mutableListOf<String>()
        private val text = StringBuilder()

        private var fileName: String? = null
        private var firstLineName: String? = null
        private val tracks = mutableListOf<List<LatLng>>()
        private val waypoints = mutableListOf<Stop>()

        private var line: MutableList<LatLng>? = null
        private var point: LatLng? = null
        private var pointName: String? = null
        private var lat: Double? = null
        private var lng: Double? = null

        fun result() = RouteFile(fileName ?: firstLineName, tracks.toList(), waypoints.toList())

        override fun resolveEntity(publicId: String?, systemId: String?) = InputSource(StringReader(""))

        override fun startElement(uri: String, localName: String, qName: String, attributes: Attributes) {
            val name = localName.ifEmpty { qName.substringAfter(':') }
            if (path.isEmpty()) {
                format = when (name) {
                    "gpx" -> Format.GPX
                    "TrainingCenterDatabase" -> Format.TCX
                    "kml" -> Format.KML
                    else -> throw SAXException("not a route file")
                }
            }
            path += name
            text.setLength(0)
            when (format) {
                Format.GPX -> startGpx(name, attributes)
                Format.TCX -> startTcx(name)
                Format.KML -> startKml(name)
                null -> Unit
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            text.appendRange(ch, start, start + length)
        }

        override fun endElement(uri: String, localName: String, qName: String) {
            val name = path.removeAt(path.lastIndex)
            val parent = path.lastOrNull()
            val value = text.toString().trim()
            text.setLength(0)
            when (format) {
                Format.GPX -> endGpx(name, parent, value)
                Format.TCX -> endTcx(name, parent, value)
                Format.KML -> endKml(name, parent, value)
                null -> Unit
            }
        }

        // GPX: <trk><trkseg><trkpt lat lon>, <rte><rtept lat lon>, <wpt lat lon>, each with <name>.

        private fun startGpx(name: String, attributes: Attributes) {
            when (name) {
                "trkseg", "rte" -> line = mutableListOf()
                "trkpt", "rtept", "wpt" -> {
                    point = latLng(attributes.getValue("lat")?.toDoubleOrNull(), attributes.getValue("lon")?.toDoubleOrNull())
                    pointName = null
                    if (name != "wpt") point?.let { line?.add(it) }
                }
            }
        }

        private fun endGpx(name: String, parent: String?, value: String) {
            when (name) {
                "trkseg", "rte" -> finishLine()
                "wpt" -> addWaypoint(pointName ?: "Waypoint ${waypoints.size + 1}")
                "rtept" -> pointName?.let(::addWaypoint) // only named route points are stops
                "name" -> when (parent) {
                    "metadata", "gpx" -> fileName = fileName ?: value.ifEmpty { null }
                    "trk", "rte" -> firstLineName = firstLineName ?: value.ifEmpty { null }
                    "wpt", "rtept" -> pointName = value.ifEmpty { null }
                }
            }
        }

        // TCX: <Course><Name>, <Track><Trackpoint><Position><LatitudeDegrees>, <CoursePoint>.

        private fun startTcx(name: String) {
            when (name) {
                "Track" -> line = mutableListOf()
                "Trackpoint", "CoursePoint" -> {
                    lat = null
                    lng = null
                    pointName = null
                }
            }
        }

        private fun endTcx(name: String, parent: String?, value: String) {
            when (name) {
                "LatitudeDegrees" -> lat = value.toDoubleOrNull()
                "LongitudeDegrees" -> lng = value.toDoubleOrNull()
                "Trackpoint" -> latLng(lat, lng)?.let { line?.add(it) }
                "Track" -> finishLine()
                "CoursePoint" -> {
                    point = latLng(lat, lng)
                    addWaypoint(pointName ?: "Point ${waypoints.size + 1}")
                }
                "Name" -> when (parent) {
                    "Course" -> fileName = fileName ?: value.ifEmpty { null }
                    "CoursePoint" -> pointName = value.ifEmpty { null }
                }
            }
        }

        // KML: <Placemark><name> with <LineString><coordinates>, <Point><coordinates> or
        // <gx:Track><gx:coord>. Areas (<LinearRing>) aren't routes and are left out.

        private fun startKml(name: String) {
            when (name) {
                "Placemark" -> {
                    point = null
                    pointName = null
                }
                "Track" -> line = mutableListOf()
            }
        }

        private fun endKml(name: String, parent: String?, value: String) {
            when (name) {
                "coordinates" -> when (parent) {
                    "LineString" -> {
                        line = kmlCoordinates(value).toMutableList()
                        finishLine()
                    }
                    "Point" -> point = kmlCoordinates(value).firstOrNull()
                }
                "coord" -> value.split(Regex("\\s+")).let { parts ->
                    latLng(parts.getOrNull(1)?.toDoubleOrNull(), parts.getOrNull(0)?.toDoubleOrNull())?.let { line?.add(it) }
                }
                "Track" -> finishLine()
                "Placemark" -> if (point != null) addWaypoint(pointName ?: "Point ${waypoints.size + 1}")
                "name" -> when (parent) {
                    "Document" -> fileName = fileName ?: value.ifEmpty { null }
                    "Placemark" -> {
                        pointName = value.ifEmpty { null }
                        firstLineName = firstLineName ?: pointName
                    }
                }
            }
        }

        /** KML writes "lon,lat[,alt]" tuples separated by whitespace. */
        private fun kmlCoordinates(value: String): List<LatLng> =
            value.split(Regex("\\s+")).mapNotNull { tuple ->
                val parts = tuple.split(',')
                latLng(parts.getOrNull(1)?.toDoubleOrNull(), parts.getOrNull(0)?.toDoubleOrNull())
            }

        private fun finishLine() {
            line?.takeIf { it.size >= 2 }?.let { tracks += it.toList() }
            line = null
        }

        private fun addWaypoint(name: String) {
            point?.let { waypoints += Stop(name, it, isVia = false) }
            point = null
        }

        private fun latLng(lat: Double?, lng: Double?): LatLng? =
            if (lat == null || lng == null) null else LatLng(lat, lng).takeIf { it.isValid }
    }
}
