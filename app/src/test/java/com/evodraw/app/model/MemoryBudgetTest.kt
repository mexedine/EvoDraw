package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryBudgetTest {

    private fun stroke(id: Long, points: Int, shape: ShapeTool = ShapeTool.FREEHAND) = DrawStroke(
        id = id,
        points = (0 until points).map { StrokePoint(it.toFloat(), (it % 7).toFloat()) },
        colorArgb = 0xFF000000L,
        strokeWidth = 4f,
        alpha = 1f,
        brushType = BrushType.PEN,
        shapeTool = shape
    )

    @Test
    fun withinBudgetReturnsSameInstance() {
        val layers = listOf(Layer(id = 1L, strokes = listOf(stroke(1L, 100))))
        assertSame(layers, enforceDocumentPointBudget(layers, maxPoints = 1000))
    }

    @Test
    fun overBudgetShrinksTotalPointsBelowCap() {
        val layers = listOf(
            Layer(
                id = 1L,
                strokes = listOf(stroke(1L, 5000), stroke(2L, 5000), stroke(3L, 5000))
            )
        )
        // cap above the protected newest stroke's size so the budget is reachable
        val out = enforceDocumentPointBudget(layers, maxPoints = 6000)
        assertTrue(totalStrokePoints(out) <= 6000)
        // the newest stroke (last) is always kept intact
        val last = out.single().strokes.last()
        assertEquals(3L, last.id)
        assertEquals(5000, last.points.size)
    }

    @Test
    fun shapeStrokesAreNeverSimplifiedOrDropped() {
        val layers = listOf(
            Layer(
                id = 1L,
                strokes = listOf(stroke(1L, 9000), stroke(2L, 10, shape = ShapeTool.RECTANGLE))
            )
        )
        val out = enforceDocumentPointBudget(layers, maxPoints = 100)
        // the shape stroke (protected as the last one) is untouched
        val rect = out.single().strokes.single { it.shapeTool == ShapeTool.RECTANGLE }
        assertEquals(10, rect.points.size)
        // the big freehand stroke was shrunk (simplified to a stub or dropped) instead
        val freehand = out.single().strokes.filter { it.shapeTool == ShapeTool.FREEHAND }
        assertTrue(freehand.isEmpty() || freehand.all { it.points.size <= 8 })
    }

    @Test
    fun totalStrokePointsCountsEverything() {
        val layers = listOf(
            Layer(id = 1L, strokes = listOf(stroke(1L, 10), stroke(2L, 20))),
            Layer(id = 2L, strokes = listOf(stroke(3L, 30)))
        )
        assertEquals(60, totalStrokePoints(layers))
    }
}
