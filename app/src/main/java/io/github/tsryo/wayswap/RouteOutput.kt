package io.github.tsryo.wayswap

import java.time.Instant

/** A finished route, ready to hand to another app. */
class Conversion(
    val name: String,
    val stops: List<Stop>,
    val points: List<LatLng>,
    val distanceMeters: Double,
    /** Null for a route from a file, which carries no travel time. */
    val durationSeconds: Double?,
    /** Null for a route from a file. */
    val mode: TravelMode?,
    /** Where the line came from, such as "roads from OpenStreetMap". */
    val origin: String,
    val gpx: String,
    val fileName: String,
    val notes: List<String>,
)

/** Turns a route file someone opened or shared with WaySwap into a [Conversion]. */
object FileConverter {
    fun convert(bytes: ByteArray, displayName: String?, maxBytes: Int = RouteOutput.MAX_FILE_BYTES): Conversion {
        val file = RouteFileReader.read(bytes)
        if (file.tracks.isEmpty()) {
            throw ConversionException("That file has only separate points and no line to follow. WaySwap needs a track or a route in it.")
        }
        val merged = RouteCleaner.merge(file.tracks)
        val name = file.name
            ?: displayName?.substringBeforeLast('.')?.trim()?.ifEmpty { null }
            ?: "Route"
        return RouteOutput.finish(
            name = name,
            stops = file.waypoints,
            line = merged.points,
            distanceMeters = RouteCleaner.lengthMeters(merged.points),
            durationSeconds = null,
            mode = null,
            origin = "from ${displayName ?: "a file"}",
            notes = merged.notes,
            maxBytes = maxBytes,
        )
    }
}

/** The last step for every route: tidy the line, fit it to size, and write the GPX. */
object RouteOutput {
    /** Beeline imports GPX files "up to 4MB". */
    const val MAX_FILE_BYTES = 4_000_000

    /** Beeline's turn-by-turn imports "must be under 1500km". */
    private const val TURN_BY_TURN_LIMIT_M = 1_500_000.0

    fun finish(
        name: String,
        stops: List<Stop>,
        line: List<LatLng>,
        distanceMeters: Double,
        durationSeconds: Double?,
        mode: TravelMode?,
        origin: String,
        notes: List<String>,
        maxBytes: Int = MAX_FILE_BYTES,
    ): Conversion {
        val time = Instant.now()
        val allNotes = notes.toMutableList()
        val fitted = RouteCleaner.fitToSize(RouteCleaner.dropRepeats(line), maxBytes) { points ->
            GpxWriter.write(name, stops, points, time).toByteArray().size
        }
        allNotes += fitted.notes
        if (distanceMeters > TURN_BY_TURN_LIMIT_M) {
            allNotes += "Beeline's turn-by-turn navigation takes routes under 1,500 km. For a longer one, pick its breadcrumb mode or split the route."
        }
        return Conversion(
            name = name,
            stops = stops,
            points = fitted.points,
            distanceMeters = distanceMeters,
            durationSeconds = durationSeconds,
            mode = mode,
            origin = origin,
            gpx = GpxWriter.write(name, stops, fitted.points, time),
            fileName = fileNameFor(name),
            notes = allNotes,
        )
    }

    private fun fileNameFor(name: String): String =
        name.replace(Regex("""[\\/:*?"<>|\p{Cntrl}]"""), "_").take(80).trim() + ".gpx"
}
