package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasAngleTest {

    @Test
    fun presetsCoverTheHatchingAngles() {
        assertEquals(0f, CanvasAnglePreset.FLAT.degrees, 0f)
        assertTrue(CanvasAnglePreset.entries.map { it.degrees }.containsAll(listOf(15f, 30f, 45f, -45f, 90f, 180f)))
    }

    @Test
    fun normalizeWrapsIntoASignedRange() {
        assertEquals(0f, CanvasAnglePreset.normalize(360f), 0.001f)
        assertEquals(-90f, CanvasAnglePreset.normalize(270f), 0.001f)
        assertEquals(-45f, CanvasAnglePreset.normalize(-405f), 0.001f)
        assertEquals(15f, CanvasAnglePreset.normalize(375f), 0.001f)
    }

    @Test
    fun forDegreesFindsTheMatchingPresetOnly() {
        assertEquals(CanvasAnglePreset.TILT_45, CanvasAnglePreset.forDegrees(45f))
        assertEquals(CanvasAnglePreset.TILT_MINUS_45, CanvasAnglePreset.forDegrees(-45f))
        assertEquals(CanvasAnglePreset.FLAT, CanvasAnglePreset.forDegrees(0f))
        assertNull(CanvasAnglePreset.forDegrees(37f))
    }

    @Test
    fun rotationRoundTripsThroughTheViewport() {
        val viewW = 1080
        val viewH = 1920
        val docW = 1240
        val docH = 1754
        for (angle in listOf(0f, 15f, 45f, -45f, 90f, 180f)) {
            val (sx, sy) = ViewportMath.docToScreen(
                docX = 400f, docY = 700f, viewW = viewW, viewH = viewH,
                docW = docW, docH = docH, zoom = 1.7f, panX = -80f, panY = 45f, rotationDeg = angle
            )
            val (dx, dy) = ViewportMath.screenToDoc(
                screenX = sx, screenY = sy, viewW = viewW, viewH = viewH,
                docW = docW, docH = docH, zoom = 1.7f, panX = -80f, panY = 45f, rotationDeg = angle
            )
            assertEquals("x at $angle°", 400f, dx, 0.01f)
            assertEquals("y at $angle°", 700f, dy, 0.01f)
        }
    }

    @Test
    fun quarterTurnMapsTheDocumentCentreToItself() {
        val (x, y) = ViewportMath.docToScreen(
            docX = 500f, docY = 500f, viewW = 1000, viewH = 1000,
            docW = 1000, docH = 1000, zoom = 1f, panX = 0f, panY = 0f, rotationDeg = 90f
        )
        assertEquals(500f, x, 0.01f)
        assertEquals(500f, y, 0.01f)
    }

    @Test
    fun unrotatingRestoresTheOriginalPoint() {
        val (rx, ry) = ViewportMath.rotateAround(120f, 60f, 500f, 500f, 30f)
        val (bx, by) = ViewportMath.unrotateAround(rx, ry, 500f, 500f, 30f)
        assertEquals(120f, bx, 0.01f)
        assertEquals(60f, by, 0.01f)
    }
}
