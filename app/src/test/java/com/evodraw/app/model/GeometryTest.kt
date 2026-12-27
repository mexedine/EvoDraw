package com.evodraw.app.model

import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometryTest {

    private fun stroke(points: List<StrokePoint>, width: Float = 10f) = DrawStroke(
        id = 1L,
        points = points,
        colorArgb = 0xFF111827L,
        strokeWidth = width,
        alpha = 1f,
        brushType = BrushType.PEN
    )

    @Test
    fun rdpKeepsEndpointsAndDropsCollinearMiddlePoints() {
        val pts = (0..100).map { StrokePoint(it.toFloat(), it.toFloat() * 2f) } // perfectly straight line
        val simplified = simplifyRdp(pts, epsilon = 0.5f)
        assertEquals(2, simplified.size)
        assertEquals(pts.first(), simplified.first())
        assertEquals(pts.last(), simplified.last())
    }

    @Test
    fun rdpKeepsPointsThatDeviateMoreThanEpsilon() {
        val pts = listOf(
            StrokePoint(0f, 0f),
            StrokePoint(50f, 40f), // far off the 0,0 -> 100,0 line
            StrokePoint(100f, 0f)
        )
        val simplified = simplifyRdp(pts, epsilon = 1f)
        assertEquals(3, simplified.size)
        val tiny = simplifyRdp(pts, epsilon = 100f)
        assertEquals(2, tiny.size) // deviation 40 < 100 -> middle dropped
    }

    @Test
    fun rdpShortInputIsReturnedUnchanged() {
        val pts = listOf(StrokePoint(1f, 1f), StrokePoint(2f, 2f))
        assertEquals(pts, simplifyRdp(pts, 1f))
        assertEquals(pts, simplifyRdp(pts, 1f).also { assertEquals(2, it.size) })
    }

    @Test
    fun strokeBoundsPadsByHalfStrokeWidth() {
        val b = strokeBounds(stroke(listOf(StrokePoint(100f, 200f), StrokePoint(300f, 400f)), width = 20f))
        assertEquals(100f - 14f, b.minX, 0.001f)
        assertEquals(200f - 14f, b.minY, 0.001f)
        assertEquals(300f + 14f, b.maxX, 0.001f)
        assertEquals(400f + 14f, b.maxY, 0.001f)
    }

    @Test
    fun boundsIntersectWorks() {
        val a = Bounds(0f, 0f, 10f, 10f)
        assertTrue(boundsIntersect(a, Bounds(5f, 5f, 20f, 20f)))
        assertTrue(boundsIntersect(a, Bounds(10f, 10f, 20f, 20f))) // touching edges
        assertFalse(boundsIntersect(a, Bounds(11f, 0f, 20f, 5f)))
        assertFalse(boundsIntersect(a, Bounds(0f, 20f, 5f, 30f)))
    }

    @Test
    fun distanceToSegmentHandlesDegenerateAndNormalCases() {
        assertEquals(5f, distanceToSegment(5f, 5f, 0f, 0f, 10f, 0f), 0.001f)
        assertEquals(0f, distanceToSegment(5f, 0f, 0f, 0f, 10f, 0f), 0.001f)
        // beyond the end -> distance to endpoint
        assertEquals(5f, distanceToSegment(15f, 0f, 0f, 0f, 10f, 0f), 0.001f)
        // zero-length segment -> distance to the point
        assertEquals(5f, distanceToSegment(3f, 4f, 0f, 0f, 0f, 0f), 0.001f)
    }

    @Test
    fun pressureWidthFactorMapsZeroToThirtyPercentAndOneToFull() {
        assertEquals(0.3f, pressureWidthFactor(0f), 0.001f)
        assertEquals(1f, pressureWidthFactor(1f), 0.001f)
        assertEquals(0.65f, pressureWidthFactor(0.5f), 0.001f)
        // out of range input is clamped, never explodes the width
        assertEquals(1f, pressureWidthFactor(5f), 0.001f)
        assertEquals(0.3f, pressureWidthFactor(-1f), 0.001f)
    }

    @Test
    fun strokeHasPressureOnlyWhenPointsCarryIt() {
        val plain = DrawStroke(
            id = 1L,
            points = listOf(StrokePoint(0f, 0f), StrokePoint(1f, 1f)),
            colorArgb = 0xFF000000L, strokeWidth = 5f, alpha = 1f, brushType = BrushType.PEN
        )
        val stylus = plain.copy(points = listOf(StrokePoint(0f, 0f, 0.4f), StrokePoint(1f, 1f)))
        assertFalse(strokeHasPressure(plain))
        assertTrue(strokeHasPressure(stylus))
    }
}

class SnapTest {

    @Test
    fun snapToGridRoundsToNearestCell() {
        val (x, y) = snapToGrid(13f, 27f, 10f)
        assertEquals(10f, x, 0.001f)
        assertEquals(30f, y, 0.001f)
        val (x2, y2) = snapToGrid(16f, 24f, 10f)
        assertEquals(20f, x2, 0.001f)
        assertEquals(20f, y2, 0.001f)
    }

    @Test
    fun snapToGridWithZeroGridIsIdentity() {
        val (x, y) = snapToGrid(13.3f, 27.8f, 0f)
        assertEquals(13.3f, x, 0.001f)
        assertEquals(27.8f, y, 0.001f)
    }

    @Test
    fun snapAngleSnapsToFifteenDegrees() {
        // vector at ~20° should snap to 15°, preserving length
        val len = hypot(100f, 36f) // ≈ 20.5°
        val (dx, dy) = snapAngle(100f, 36f, 15f)
        val snappedAngleDeg = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble()))
        assertEquals(15.0, snappedAngleDeg, 0.01)
        assertEquals(len, hypot(dx, dy), 0.01f)
        // 50° snaps to 45°
        val (dx2, dy2) = snapAngle(100f, 119f, 15f)
        assertEquals(45.0, Math.toDegrees(kotlin.math.atan2(dy2.toDouble(), dx2.toDouble())), 0.01)
    }

    @Test
    fun snapShapeEndCombinesAngleAndGrid() {
        // start (0,0), drag to (100, 8) ≈ 4.6° → snaps to 0° → end on x-axis, then grid 10 → (100, 0)
        val (x, y) = snapShapeEnd(0f, 0f, 100f, 8f, grid = 10f, angleStepDeg = 15f)
        assertEquals(100f, x, 0.001f)
        assertEquals(0f, y, 0.001f)
    }
}
