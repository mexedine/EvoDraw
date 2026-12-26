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
