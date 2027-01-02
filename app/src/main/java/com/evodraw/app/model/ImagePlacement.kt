package com.evodraw.app.model

import kotlin.math.min

/**
 * Where the reference image lands inside the document. Both the live canvas and the bitmap
 * renderer use this, so what the artist aligns on screen is exactly what gets exported.
 */
object ImagePlacement {

    data class Placement(
        val left: Float,
        val top: Float,
        val width: Float,
        val height: Float,
        val centerX: Float,
        val centerY: Float,
        val rotationDeg: Float
    )

    fun placement(
        docWidth: Float,
        docHeight: Float,
        imageWidth: Int,
        imageHeight: Int,
        transform: ImageTransform
    ): Placement? {
        if (docWidth <= 0f || docHeight <= 0f || imageWidth <= 0 || imageHeight <= 0) return null
        val base = min(docWidth / imageWidth.toFloat(), docHeight / imageHeight.toFloat())
        val scale = base * transform.scale.coerceIn(ImageTransform.MIN_SCALE, ImageTransform.MAX_SCALE)
        val w = imageWidth * scale
        val h = imageHeight * scale
        val cx = docWidth / 2f + transform.offsetX
        val cy = docHeight / 2f + transform.offsetY
        return Placement(
            left = cx - w / 2f,
            top = cy - h / 2f,
            width = w,
            height = h,
            centerX = cx,
            centerY = cy,
            rotationDeg = transform.rotationDeg
        )
    }
}
