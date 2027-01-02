package com.evodraw.app.model

/**
 * Result of a viewport (zoom/pan) update.
 */
data class ZoomPan(
    val zoom: Float,
    val panX: Float,
    val panY: Float
)

/**
 * Pure zoom/pan math, kept free of Compose/Android types so it is unit-testable.
 * Screen position of a canvas point c is: screen = c * zoom + pan.
 */
object ViewportMath {
    /**
     * Rotates ([x], [y]) around ([cx], [cy]) by [degrees] (clockwise on screen, y down).
     * Purely numeric so the canvas transform and its inverse can be unit-tested together.
     */
    fun rotateAround(x: Float, y: Float, cx: Float, cy: Float, degrees: Float): Pair<Float, Float> {
        if (degrees % 360f == 0f) return x to y
        val rad = Math.toRadians(degrees.toDouble())
        val cos = kotlin.math.cos(rad).toFloat()
        val sin = kotlin.math.sin(rad).toFloat()
        val dx = x - cx
        val dy = y - cy
        return (cx + dx * cos - dy * sin) to (cy + dx * sin + dy * cos)
    }

    /** Inverse of [rotateAround]: undoes the same rotation. */
    fun unrotateAround(x: Float, y: Float, cx: Float, cy: Float, degrees: Float): Pair<Float, Float> =
        rotateAround(x, y, cx, cy, -degrees)

    /**
     * Document point to screen point for a given zoom, pan and view rotation.
     * Order: scale/zoom, pan, then rotate the whole canvas around the view center, so the
     * rotation looks like the paper turning under a fixed pen.
     */
    fun docToScreen(
        docX: Float,
        docY: Float,
        viewW: Int,
        viewH: Int,
        docW: Int,
        docH: Int,
        zoom: Float,
        panX: Float,
        panY: Float,
        rotationDeg: Float
    ): Pair<Float, Float> {
        val base = fitScale(viewW, viewH, docW, docH)
        val total = base * zoom
        val sx = docX * total + centerOffsetX(viewW, docW, base) + panX
        val sy = docY * total + centerOffsetY(viewH, docH, base) + panY
        return rotateAround(sx, sy, viewW / 2f, viewH / 2f, rotationDeg)
    }

    /** Inverse of [docToScreen]: screen point back to document coordinates. */
    fun screenToDoc(
        screenX: Float,
        screenY: Float,
        viewW: Int,
        viewH: Int,
        docW: Int,
        docH: Int,
        zoom: Float,
        panX: Float,
        panY: Float,
        rotationDeg: Float
    ): Pair<Float, Float> {
        val (rx, ry) = unrotateAround(screenX, screenY, viewW / 2f, viewH / 2f, rotationDeg)
        val base = fitScale(viewW, viewH, docW, docH)
        val total = base * zoom
        if (total == 0f) return 0f to 0f
        return ((rx - centerOffsetX(viewW, docW, base) - panX) / total) to
            ((ry - centerOffsetY(viewH, docH, base) - panY) / total)
    }


    /**
     * Scale that fits a document of [docW]×[docH] inside a view of [viewW]×[viewH]
     * ("fit" mode, letterboxed). Returns 1 when any size is unknown.
     */
    fun fitScale(viewW: Int, viewH: Int, docW: Int, docH: Int): Float {
        if (viewW <= 0 || viewH <= 0 || docW <= 0 || docH <= 0) return 1f
        return minOf(viewW / docW.toFloat(), viewH / docH.toFloat())
    }

    /** X offset that centers a document scaled by [scale] inside a [viewW]-wide view. */
    fun centerOffsetX(viewW: Int, docW: Int, scale: Float): Float =
        if (viewW <= 0 || docW <= 0) 0f else (viewW - docW * scale) / 2f

    fun centerOffsetY(viewH: Int, docH: Int, scale: Float): Float =
        if (viewH <= 0 || docH <= 0) 0f else (viewH - docH * scale) / 2f

    /**
     * Applies a pinch [zoomDelta] and [panDX]/[panDY] around [centroidX]/[centroidY]
     * (screen coords), keeping the canvas point under the centroid fixed on screen.
     * Without a centroid ([hasCentroid] = false) the pan is applied as-is.
     */
    fun zoomAt(
        oldZoom: Float,
        panX: Float,
        panY: Float,
        zoomDelta: Float,
        panDX: Float,
        panDY: Float,
        centroidX: Float,
        centroidY: Float,
        hasCentroid: Boolean,
        minZoom: Float,
        maxZoom: Float
    ): ZoomPan {
        val nextZoom = (oldZoom * zoomDelta).coerceIn(minZoom, maxZoom)
        val scaleRatio = nextZoom / oldZoom
        val nextPanX: Float
        val nextPanY: Float
        if (hasCentroid) {
            nextPanX = centroidX * (1f - scaleRatio) + panX * scaleRatio + panDX
            nextPanY = centroidY * (1f - scaleRatio) + panY * scaleRatio + panDY
        } else {
            nextPanX = panX + panDX
            nextPanY = panY + panDY
        }
        return ZoomPan(nextZoom, nextPanX, nextPanY)
    }
}
