package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeSmootherTest {

    @Test
    fun zeroStrengthPassesPointsThrough() {
        val s = StrokeSmoother(strength = 0f)
        assertEquals(10f to 20f, s.next(10f, 20f))
        assertEquals(30f to 40f, s.next(30f, 40f))
    }

    @Test
    fun firstPointIsNotSmoothed() {
        val s = StrokeSmoother(strength = 0.9f)
        assertEquals(5f to 7f, s.next(5f, 7f))
    }

    @Test
    fun smoothingPullsTowardPreviousPoint() {
        val s = StrokeSmoother(strength = 0.5f)
        s.next(0f, 0f)
        val (x, y) = s.next(100f, 0f)
        // EMA with s=0.5: 0 + (100-0)*0.5 = 50
        assertEquals(50f, x, 0.001f)
        assertEquals(0f, y, 0.001f)
    }

    @Test
    fun heavySmoothingStaysCloseToStart() {
        val s = StrokeSmoother(strength = 0.95f)
        s.next(0f, 0f)
        val (x, _) = s.next(1000f, 0f)
        assertTrue("expected x << 1000 but was $x", x < 100f)
    }

    @Test
    fun resetRestartsFromNextSample() {
        val s = StrokeSmoother(strength = 0.9f)
        s.next(0f, 0f)
        s.next(100f, 100f)
        s.reset()
        assertEquals(500f to 500f, s.next(500f, 500f))
    }

    @Test
    fun strengthIsClamped() {
        val s = StrokeSmoother(strength = 99f)
        s.next(0f, 0f)
        val (x, _) = s.next(100f, 0f)
        // clamped to 0.95 -> x = 5
        assertEquals(5f, x, 0.01f)
    }

    @Test
    fun pressureCurveIsIdentityAtExponentOne() {
        assertEquals(0.4f, applyPressureCurve(0.4f, 1f), 0.0001f)
    }

    @Test
    fun pressureCurveExponentShapesMidTones() {
        // exponent 2: 0.5 -> 0.25 (lighter mid-tones)
        assertEquals(0.25f, applyPressureCurve(0.5f, 2f), 0.0001f)
        // exponent 0.5: 0.25 -> 0.5 (bolder mid-tones)
        assertEquals(0.5f, applyPressureCurve(0.25f, 0.5f), 0.0001f)
        // endpoints unchanged
        assertEquals(0f, applyPressureCurve(0f, 3f), 0.0001f)
        assertEquals(1f, applyPressureCurve(1f, 0.25f), 0.0001f)
    }

    @Test
    fun pressureCurveClampsInput() {
        assertEquals(1f, applyPressureCurve(5f, 2f), 0.0001f)
        assertEquals(0f, applyPressureCurve(-1f, 2f), 0.0001f)
    }
}
