package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectionTest {

    private fun stroke(id: Long, x1: Float, y1: Float, x2: Float, y2: Float, width: Float = 10f) = DrawStroke(
        id = id,
        points = listOf(StrokePoint(x1, y1), StrokePoint(x2, y2)),
        colorArgb = 0xFF000000L,
        strokeWidth = width,
        alpha = 1f,
        brushType = BrushType.PEN
    )

    private val layers = listOf(
        Layer(id = 1L, strokes = listOf(stroke(1L, 0f, 0f, 10f, 10f))),
        Layer(id = 2L, strokes = listOf(stroke(2L, 100f, 100f, 110f, 110f)))
    )

    @Test
    fun marqueeSelectsOnlyIntersectingStrokesAcrossLayers() {
        val rect = rectFromPoints(-5f, -5f, 50f, 50f)
        assertEquals(setOf(1L), selectStrokeIdsInRect(layers, rect))
        val both = rectFromPoints(-10f, -10f, 200f, 200f)
        assertEquals(setOf(1L, 2L), selectStrokeIdsInRect(layers, both))
    }

    @Test
    fun rectFromPointsNormalizesCorners() {
        val r = rectFromPoints(30f, 40f, 10f, 5f)
        assertEquals(Bounds(10f, 5f, 30f, 40f), r)
        assertTrue(r.area() > 0f)
    }

    @Test
    fun strokeAtPointFindsTopmostWithinTolerance() {
        // stroke 2 is in a later (top) layer and near (100, 100)
        assertEquals(2L, strokeAtPoint(layers, 102f, 102f))
        assertEquals(1L, strokeAtPoint(layers, 5f, 5f))
        assertNull(strokeAtPoint(layers, 500f, 500f))
        // invisible layers are skipped
        val hidden = listOf(Layer(id = 2L, visible = false, strokes = layers[1].strokes))
        assertNull(strokeAtPoint(hidden, 102f, 102f))
    }

    @Test
    fun strokeAtPointRespectsStrokeWidth() {
        val fat = listOf(Layer(id = 1L, strokes = listOf(stroke(1L, 0f, 0f, 100f, 0f, width = 40f))))
        // 20px away from the line, but within half-width (20) + tolerance (6)
        assertEquals(1L, strokeAtPoint(fat, 50f, 24f))
        assertNull(strokeAtPoint(fat, 50f, 30f))
    }

    @Test
    fun translateStrokeShiftsAllPointsAndKeepsPressure() {
        val s = stroke(7L, 0f, 0f, 10f, 10f).copy(
            points = listOf(StrokePoint(1f, 2f, 0.5f), StrokePoint(3f, 4f, 0.8f))
        )
        val moved = translateStroke(s, 100f, -50f)
        assertEquals(101f, moved.points[0].x, 0.001f)
        assertEquals(-48f, moved.points[0].y, 0.001f)
        assertEquals(0.5f, moved.points[0].pressure, 0.001f)
        assertEquals(103f, moved.points[1].x, 0.001f)
        assertEquals(7L, moved.id) // id unchanged — move, not copy
    }

    @Test
    fun unionBoundsCoversAllStrokes() {
        val strokes = listOf(stroke(1L, 0f, 0f, 10f, 10f), stroke(2L, -5f, 20f, 30f, 40f))
        // strokeBounds pads by strokeWidth/2 + 4 = 9 for width 10
        assertEquals(Bounds(-14f, -9f, 39f, 49f), unionBounds(strokes))
        assertNull(unionBounds(emptyList()))
    }

    @Test
    fun containsPaddedHonorsPadding() {
        val b = Bounds(10f, 10f, 20f, 20f)
        assertTrue(b.containsPadded(8f, 15f, 2.5f))
        assertTrue(!b.containsPadded(7f, 15f, 2.5f))
    }
}
