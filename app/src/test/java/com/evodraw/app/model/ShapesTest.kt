package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class ShapesTest {

    @Test
    fun polygonHasRequestedSidesOnTheEllipse() {
        val v = regularPolygonVertices(cx = 100f, cy = 100f, rx = 50f, ry = 30f, sides = 6)
        assertEquals(6, v.size)
        assertEquals(100f, v[0].first, 0.01f)
        assertEquals(70f, v[0].second, 0.01f)
        for ((x, y) in v) {
            val e = ((x - 100f) / 50f) * ((x - 100f) / 50f) + ((y - 100f) / 30f) * ((y - 100f) / 30f)
            assertEquals(1.0, e.toDouble(), 0.001)
        }
    }

    @Test
    fun starAlternatesOuterAndInnerRadius() {
        val v = starVertices(cx = 0f, cy = 0f, rx = 100f, ry = 100f, points = 5, innerRatio = 0.5f)
        assertEquals(10, v.size)
        for (i in v.indices) {
            val r = hypot(v[i].first.toDouble(), v[i].second.toDouble()).toFloat()
            val expected = if (i % 2 == 0) 100f else 50f
            assertEquals(expected, r, 0.5f)
        }
    }

    @Test
    fun arrowHeadTipIsTheDragEndAndBarbsAreSymmetric() {
        val (tip, left, right) = arrowHead(0f to 0f, 100f to 0f, headLength = 20f)
        assertEquals(100f to 0f, tip)
        assertEquals(80f, left.first, 0.01f)
        assertEquals(80f, right.first, 0.01f)
        assertEquals(10f, left.second, 0.01f)
        assertEquals(-10f, right.second, 0.01f)
        assertEquals(
            hypot((left.first - tip.first).toDouble(), (left.second - tip.second).toDouble()),
            hypot((right.first - tip.first).toDouble(), (right.second - tip.second).toDouble()),
            0.001
        )
    }

    @Test
    fun arrowHeadDegradesToRightwardForZeroLengthDrag() {
        val (tip, left, right) = arrowHead(50f to 50f, 50f to 50f, headLength = 20f)
        assertEquals(50f to 50f, tip)
        // unit x direction: base 20 behind the tip, barbs offset +/-10 perpendicular (y)
        assertEquals(30f, left.first, 0.01f)
        assertEquals(60f, left.second, 0.01f)
        assertEquals(30f, right.first, 0.01f)
        assertEquals(40f, right.second, 0.01f)
    }

    @Test
    fun arrowHeadLengthScalesWithStrokeWidth() {
        assertEquals(16f, arrowHeadLength(2f), 0.01f)
        assertEquals(50f, arrowHeadLength(20f), 0.01f)
    }
}
