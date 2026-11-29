package io.github.tsryo.wayswap

import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/** A line, and what was done to it, in words for the person using the app. */
data class CleanedLine(val points: List<LatLng>, val notes: List<String>)

/** Makes the lines from route files fit what route apps import: one track, not too many points. */
object RouteCleaner {
    private const val GAP_WORTH_MENTIONING_M = 1_000.0
    private const val MAX_TOLERANCE_M = 10_000.0

    /** Joins the file's lines into one, in the order the file lists them. */
    fun merge(tracks: List<List<LatLng>>): CleanedLine {
        if (tracks.size <= 1) return CleanedLine(tracks.firstOrNull().orEmpty(), emptyList())
        val notes = mutableListOf("Joined ${tracks.size} parts into one line, in the order the file lists them.")
        tracks.zipWithNext().forEachIndexed { i, (before, after) ->
            val gap = distanceMeters(before.last(), after.first())
            if (gap > GAP_WORTH_MENTIONING_M) {
                notes += "There's a gap of ${formatKm(gap)} between parts ${i + 1} and ${i + 2}, which the GPX crosses in a straight line."
            }
        }
        return CleanedLine(tracks.flatten(), notes)
    }

    /** Drops a point that repeats the one before it, as written to the GPX's 6 decimals. */
    fun dropRepeats(points: List<LatLng>): List<LatLng> {
        val kept = mutableListOf<LatLng>()
        var last: Pair<Long, Long>? = null
        for (p in points) {
            val key = (p.lat * 1e6).roundToLong() to (p.lng * 1e6).roundToLong()
            if (key != last) kept += p
            last = key
        }
        return kept
    }

    /**
     * Douglas-Peucker: keeps the fewest points that stay within [toleranceMeters] of the line.
     * The first and last points always stay.
     */
    fun thin(points: List<LatLng>, toleranceMeters: Double): List<LatLng> {
        if (points.size <= 2) return points
        val origin = points.first()
        val xScale = METERS_PER_DEGREE * cos(Math.toRadians(origin.lat))
        val x = DoubleArray(points.size) { (points[it].lng - origin.lng) * xScale }
        val y = DoubleArray(points.size) { (points[it].lat - origin.lat) * METERS_PER_DEGREE }

        val keep = BooleanArray(points.size).apply {
            this[0] = true
            this[lastIndex] = true
        }
        val spans = ArrayDeque<Pair<Int, Int>>().apply { add(0 to points.lastIndex) }
        while (spans.isNotEmpty()) {
            val (start, end) = spans.removeLast()
            var farthest = -1
            var farthestDistance = toleranceMeters
            for (i in start + 1 until end) {
                val d = distanceToSegment(x[i], y[i], x[start], y[start], x[end], y[end])
                if (d > farthestDistance) {
                    farthest = i
                    farthestDistance = d
                }
            }
            if (farthest >= 0) {
                keep[farthest] = true
                spans.add(start to farthest)
                spans.add(farthest to end)
            }
        }
        return points.filterIndexed { i, _ -> keep[i] }
    }

    /**
     * Thins the line, with a tolerance that doubles from 1 m, until [bytes] of it fit in
     * [maxBytes]. A line that fits already comes back as it is.
     */
    fun fitToSize(points: List<LatLng>, maxBytes: Int, bytes: (List<LatLng>) -> Int): CleanedLine {
        if (bytes(points) <= maxBytes) return CleanedLine(points, emptyList())
        var tolerance = 1.0
        var thinned = thin(points, tolerance)
        while (bytes(thinned) > maxBytes && tolerance < MAX_TOLERANCE_M) {
            tolerance *= 2
            thinned = thin(points, tolerance)
        }
        val limit = String.format(Locale.getDefault(), "%.1f MB", maxBytes / 1_000_000.0)
        return CleanedLine(
            thinned,
            listOf(
                "Thinned the line from ${points.size} to ${thinned.size} points to keep the file under $limit. " +
                    "It stays within ${tolerance.toInt()} m of the original.",
            ),
        )
    }

    fun lengthMeters(points: List<LatLng>): Double =
        points.zipWithNext().sumOf { (a, b) -> distanceMeters(a, b) }

    /** Great-circle distance (haversine). */
    fun distanceMeters(a: LatLng, b: LatLng): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2).let { it * it } +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2).let { it * it }
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    private fun distanceToSegment(px: Double, py: Double, ax: Double, ay: Double, bx: Double, by: Double): Double {
        val dx = bx - ax
        val dy = by - ay
        val lengthSquared = dx * dx + dy * dy
        if (lengthSquared == 0.0) return hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / lengthSquared).coerceIn(0.0, 1.0)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }

    private fun formatKm(meters: Double): String {
        val km = meters / 1000
        return if (km < 10) String.format(Locale.getDefault(), "%.1f km", km) else "${km.roundToLong()} km"
    }

    private const val EARTH_RADIUS_M = 6_371_000.0
    private const val METERS_PER_DEGREE = 111_195.0
}
