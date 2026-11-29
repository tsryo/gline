package io.github.tsryo.wayswap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class RouteCleanerTest {

    private val a = LatLng(52.0, 5.0)
    private val b = LatLng(52.001, 5.0)
    private val c = LatLng(52.002, 5.0)
    private val d = LatLng(52.003, 5.0)

    @Test
    fun `joins tracks in file order and says so`() {
        val merged = RouteCleaner.merge(listOf(listOf(a, b), listOf(c, d)))
        assertEquals(listOf(a, b, c, d), merged.points)
        assertEquals(1, merged.notes.size)
        assertTrue(merged.notes.single().contains("2 parts"))
    }

    @Test
    fun `leaves a single track alone`() {
        val merged = RouteCleaner.merge(listOf(listOf(a, b, c)))
        assertEquals(listOf(a, b, c), merged.points)
        assertTrue(merged.notes.isEmpty())
    }

    @Test
    fun `points out a gap wider than a kilometre between parts`() {
        val far = LatLng(52.1, 5.0) // about 11 km north of b
        val merged = RouteCleaner.merge(listOf(listOf(a, b), listOf(far, LatLng(52.101, 5.0))))
        assertTrue(merged.notes.any { it.contains("gap of 11") && it.contains("parts 1 and 2") })
    }

    @Test
    fun `drops repeated points but keeps a loop that comes back to its start`() {
        val sameAsB = LatLng(52.0010000004, 5.0) // the same point once written to 6 decimals
        assertEquals(listOf(a, b, c, a), RouteCleaner.dropRepeats(listOf(a, b, sameAsB, b, c, a)))
    }

    @Test
    fun `thinning a straight line leaves its two ends`() {
        val line = (0..100).map { LatLng(52.0 + it * 0.0001, 5.0) }
        assertEquals(listOf(line.first(), line.last()), RouteCleaner.thin(line, toleranceMeters = 1.0))
    }

    @Test
    fun `thinning keeps corners that stick out more than the tolerance`() {
        // Around three sides of a square about 111 m across, with points every 11 m.
        val side = (0..10).map { it * 0.0001 }
        val square = side.map { LatLng(52.0 + it, 5.0) } +
            side.drop(1).map { LatLng(52.001, 5.0 + it / 0.616) } +
            side.drop(1).map { LatLng(52.001 - it, 5.0 + 0.001 / 0.616) }
        val thinned = RouteCleaner.thin(square, toleranceMeters = 5.0)
        assertEquals(4, thinned.size)
        assertEquals(square.first(), thinned.first())
        assertEquals(square.last(), thinned.last())
    }

    @Test
    fun `fits a long wiggly line under a byte budget and says how`() {
        val line = (0 until 20_000).map { LatLng(52.0 + it * 0.00005, 5.0 + 0.0003 * sin(it / 15.0)) }
        val size = { points: List<LatLng> -> GpxWriter.write("Test", emptyList(), points).toByteArray().size }
        val budget = size(line) / 4

        val fitted = RouteCleaner.fitToSize(line, budget, size)

        assertTrue(size(fitted.points) <= budget)
        assertEquals(line.first(), fitted.points.first())
        assertEquals(line.last(), fitted.points.last())
        assertTrue(fitted.points.size > 100)
        assertTrue(fitted.notes.single().contains("20000 to ${fitted.points.size} points"))
    }

    @Test
    fun `leaves a line that already fits untouched`() {
        val line = listOf(a, b, c, d)
        val fitted = RouteCleaner.fitToSize(line, 1_000_000) { 100 }
        assertEquals(line, fitted.points)
        assertTrue(fitted.notes.isEmpty())
    }
}
