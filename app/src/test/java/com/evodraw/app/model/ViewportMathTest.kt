package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ViewportMathTest {

    private val min = 0.4f
    private val max = 6.0f

    @Test
    fun zoomIsClampedToMinAndMax() {
        val zoomedOut = ViewportMath.zoomAt(1f, 0f, 0f, 0.01f, 0f, 0f, 0f, 0f, false, min, max)
        assertEquals(min, zoomedOut.zoom, 0.0001f)
        val zoomedIn = ViewportMath.zoomAt(1f, 0f, 0f, 100f, 0f, 0f, 0f, 0f, false, min, max)
        assertEquals(max, zoomedIn.zoom, 0.0001f)
    }

    @Test
    fun canvasPointUnderCentroidStaysFixedOnScreen() {
        // screen = canvas * zoom + pan; the centroid anchor must not move
        val zoom = 1.7f
        val panX = 120f
        val panY = -40f
        val centroidX = 500f
        val centroidY = 800f
        val canvasX = (centroidX - panX) / zoom
        val canvasY = (centroidY - panY) / zoom

        val result = ViewportMath.zoomAt(
            oldZoom = zoom, panX = panX, panY = panY,
            zoomDelta = 1.25f, panDX = 13f, panDY = -7f,
            centroidX = centroidX, centroidY = centroidY, hasCentroid = true,
            minZoom = min, maxZoom = max
        )

        val screenBeforeX = canvasX * zoom + panX
        val screenBeforeY = canvasY * zoom + panY
        val screenAfterX = canvasX * result.zoom + result.panX
        val screenAfterY = canvasY * result.zoom + result.panY
        // pan delta shifts everything by (panDX, panDY) on top of the anchored zoom
        assertEquals(screenBeforeX + 13f, screenAfterX, 0.01f)
        assertEquals(screenBeforeY - 7f, screenAfterY, 0.01f)
    }

    @Test
    fun withoutCentroidPanIsAppliedDirectly() {
        val result = ViewportMath.zoomAt(2f, 10f, 20f, 1f, 5f, 6f, 0f, 0f, false, min, max)
        assertEquals(2f, result.zoom, 0.0001f)
        assertEquals(15f, result.panX, 0.0001f)
        assertEquals(26f, result.panY, 0.0001f)
    }

    @Test
    fun zoomingToSameFactorIsIdentity() {
        val result = ViewportMath.zoomAt(1.5f, 33f, -12f, 1f, 0f, 0f, 400f, 300f, true, min, max)
        assertEquals(1.5f, result.zoom, 0.0001f)
        assertEquals(33f, result.panX, 0.0001f)
        assertEquals(-12f, result.panY, 0.0001f)
    }

    @Test
    fun fitScalePicksTheLimitingDimension() {
        // 1080x2400 view, 1080x1920 doc -> limited by width? no: 2400/1920 > 1080/1080
        assertEquals(1f, ViewportMath.fitScale(1080, 2400, 1080, 1920), 0.0001f)
        // wide doc in tall view -> limited by width
        assertEquals(0.5f, ViewportMath.fitScale(1080, 2400, 2160, 1920), 0.0001f)
        // unknown sizes fall back to 1
        assertEquals(1f, ViewportMath.fitScale(0, 0, 100, 100), 0.0001f)
    }

    @Test
    fun centerOffsetCentersTheDocument() {
        // doc 1080x1920 at scale 1 in a 1080x2400 view -> 240px letterbox split top/bottom
        assertEquals(240f, ViewportMath.centerOffsetY(2400, 1920, 1f), 0.0001f)
        assertEquals(0f, ViewportMath.centerOffsetX(1080, 1080, 1f), 0.0001f)
        assertEquals(30f, ViewportMath.centerOffsetX(1140, 1080, 1f), 0.0001f)
    }
}
