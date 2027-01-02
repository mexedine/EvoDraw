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
        // Exercises the production pair the canvas actually renders with:
        // documentToScreen / screenToDocument (doc-centre rotation, screen-space pan).
        val viewW = 1080
        val viewH = 1920
        val docW = 1240
        val docH = 1754
        val totalScale = 1.7f
        for (angle in listOf(0f, 15f, 45f, -45f, 90f, 180f)) {
            val screen = ViewportMath.documentToScreen(
                x = 400f, y = 700f,
                viewWidth = viewW, viewHeight = viewH,
                documentWidth = docW, documentHeight = docH,
                totalScale = totalScale, panX = -80f, panY = 45f,
                rotationDegrees = angle
            )
            val doc = ViewportMath.screenToDocument(
                x = screen.x, y = screen.y,
                viewWidth = viewW, viewHeight = viewH,
                documentWidth = docW, documentHeight = docH,
                totalScale = totalScale, panX = -80f, panY = 45f,
                rotationDegrees = angle
            )
            assertEquals("x at $angle°", 400f, doc.x, 0.01f)
            assertEquals("y at $angle°", 700f, doc.y, 0.01f)
        }
    }

    @Test
    fun quarterTurnMapsTheDocumentCentreToItself() {
        val screen = ViewportMath.documentToScreen(
            x = 500f, y = 500f,
            viewWidth = 1000, viewHeight = 1000,
            documentWidth = 1000, documentHeight = 1000,
            totalScale = 1f, panX = 0f, panY = 0f,
            rotationDegrees = 90f
        )
        assertEquals(500f, screen.x, 0.01f)
        assertEquals(500f, screen.y, 0.01f)
    }

    @Test
    fun unrotatingRestoresTheOriginalPoint() {
        val (rx, ry) = ViewportMath.rotateAround(120f, 60f, 500f, 500f, 30f)
        val (bx, by) = ViewportMath.unrotateAround(rx, ry, 500f, 500f, 30f)
        assertEquals(120f, bx, 0.01f)
        assertEquals(60f, by, 0.01f)
    }
}
