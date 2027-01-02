package com.evodraw.app.model.brush

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CurveEditingTest {

    @Test
    fun resampleKeepsTheShapeWhenThePointCountGrows() {
        val line = Curve(listOf(0f, 1f))
        val three = CurveEditing.resample(line, 3)
        assertEquals(listOf(0f, 0.5f, 1f), three.values)
        assertEquals(0.25f, three.at(0.25f), 0.01f)
    }

    @Test
    fun resampleClampsToTheSupportedRange() {
        val curve = Curve(listOf(0f, 1f))
        assertEquals(Curve.MAX_POINTS, CurveEditing.resample(curve, 99).values.size)
        assertEquals(CurveEditing.MIN_POINTS, CurveEditing.resample(curve, 0).values.size)
    }

    @Test
    fun addPointStopsAtTheMaximum() {
        var curve = Curve(listOf(0f, 1f))
        repeat(10) { curve = CurveEditing.addPoint(curve) }
        assertEquals(Curve.MAX_POINTS, curve.values.size)
    }

    @Test
    fun removePointStopsAtTwoAndDropsTheEditedValue() {
        val curve = Curve(listOf(0f, 0.2f, 0.9f, 1f))
        val fewer = CurveEditing.removePoint(curve, 1)
        assertEquals(listOf(0f, 0.9f, 1f), fewer.values)

        var shrunk = curve
        repeat(6) { shrunk = CurveEditing.removePoint(shrunk, 0) }
        assertEquals(CurveEditing.MIN_POINTS, shrunk.values.size)
    }

    @Test
    fun movingAPointClampsAndOnlyTouchesThatIndex() {
        val curve = Curve(listOf(0.2f, 0.4f, 0.6f))
        val moved = CurveEditing.movePoint(curve, 1, 5f)
        assertEquals(listOf(0.2f, 1f, 0.6f), moved.values)
        assertEquals(curve, CurveEditing.movePoint(curve, 9, 0.1f))
    }

    @Test
    fun flatCurvesAreDetected() {
        assertTrue(CurveEditing.isFlat(Curve(listOf(0.5f, 0.5f, 0.5f))))
        assertFalse(CurveEditing.isFlat(Curve(listOf(0.5f, 0.6f))))
    }
}
