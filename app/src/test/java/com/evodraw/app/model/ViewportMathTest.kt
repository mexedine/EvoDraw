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

    @Test
    fun centroidAnchorStaysStableDuringCombinedZoomPanAndRotation() {
        val cx = 400f
        val cy = 300f
        val oldZoom = 2f
        val panX = 28f
        val panY = -17f
        val oldRotation = 24f
        val centroidX = 530f
        val centroidY = 390f
        val panDX = -11f
        val panDY = 7f
        val previousX = centroidX - panDX
        val previousY = centroidY - panDY

        val result = ViewportMath.transformAt(
            oldZoom, panX, panY, oldRotation, 1.35f, 31f,
            panDX, panDY, centroidX, centroidY, cx, cy, true, min, max
        )
        val r0 = Math.toRadians((-oldRotation).toDouble())
        val c0 = kotlin.math.cos(r0).toFloat()
        val s0 = kotlin.math.sin(r0).toFloat()
        val dx = (previousX - cx - panX) / oldZoom
        val dy = (previousY - cy - panY) / oldZoom
        val localX = dx * c0 - dy * s0
        val localY = dx * s0 + dy * c0
        val r1 = Math.toRadians(result.rotationDegrees.toDouble())
        val c1 = kotlin.math.cos(r1).toFloat()
        val s1 = kotlin.math.sin(r1).toFloat()
        val rotatedX = localX * result.zoom * c1 - localY * result.zoom * s1
        val rotatedY = localX * result.zoom * s1 + localY * result.zoom * c1
        assertEquals(centroidX, cx + result.panX + rotatedX, 0.02f)
        assertEquals(centroidY, cy + result.panY + rotatedY, 0.02f)
        assertEquals(55f, result.rotationDegrees, 0.0001f)
    }

    @Test
    fun rotationWrapsIntoStableAngleRange() {
        assertEquals(-179f, ViewportMath.normalizeRotation(181f), 0.0001f)
        assertEquals(179f, ViewportMath.normalizeRotation(-181f), 0.0001f)
        assertEquals(0f, ViewportMath.normalizeRotation(720f), 0.0001f)
    }

    @Test
    fun transformWithoutCentroidStillPansAndRotatesAroundViewCenter() {
        val result = ViewportMath.transformAt(
            2f, 10f, 20f, 15f, 1f, 20f,
            5f, -6f, 0f, 0f, 100f, 100f, false, min, max
        )
        assertEquals(15f, result.panX, 0.0001f)
        assertEquals(14f, result.panY, 0.0001f)
        assertEquals(35f, result.rotationDegrees, 0.0001f)
    }

    @Test
    fun documentAndScreenMappingRoundTripsAcrossRotations() {
        val angles = listOf(0f, 23.5f, 90f, -135f, 179f)
        val points = listOf(
            0f to 0f,
            320.25f to 760.75f,
            999f to 1599f
        )

        for (angle in angles) {
            for ((x, y) in points) {
                val screen = ViewportMath.documentToScreen(
                    x = x,
                    y = y,
                    viewWidth = 800,
                    viewHeight = 1200,
                    documentWidth = 1000,
                    documentHeight = 1600,
                    totalScale = 0.42f,
                    panX = 37f,
                    panY = -22f,
                    rotationDegrees = angle
                )
                val document = ViewportMath.screenToDocument(
                    x = screen.x,
                    y = screen.y,
                    viewWidth = 800,
                    viewHeight = 1200,
                    documentWidth = 1000,
                    documentHeight = 1600,
                    totalScale = 0.42f,
                    panX = 37f,
                    panY = -22f,
                    rotationDegrees = angle
                )
                assertEquals("x at $angle degrees", x, document.x, 0.01f)
                assertEquals("y at $angle degrees", y, document.y, 0.01f)
            }
        }
    }

    @Test
    fun centeredDocumentMappingMatchesExpectedOffsetAtZeroRotation() {
        val point = ViewportMath.documentToScreen(
            x = 100f, y = 300f,
            viewWidth = 1000, viewHeight = 800,
            documentWidth = 400, documentHeight = 400,
            totalScale = 1.5f, panX = 0f, panY = 0f,
            rotationDegrees = 0f
        )
        assertEquals(350f, point.x, 0.0001f)
        assertEquals(550f, point.y, 0.0001f)
    }


}
