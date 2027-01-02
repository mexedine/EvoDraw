package com.evodraw.app.model

/**
 * Placement of the tracing reference image inside the document. The image keeps its own
 * centre anchor, so scaling and rotating never make it wander off the canvas.
 */
data class ImageTransform(
    /** Offset of the image centre from the document centre, in document px. */
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    /** Multiplier on top of the fit-to-document base scale. */
    val scale: Float = 1f,
    val rotationDeg: Float = 0f
) {
    fun sanitized() = copy(
        offsetX = offsetX.coerceIn(-MAX_OFFSET, MAX_OFFSET),
        offsetY = offsetY.coerceIn(-MAX_OFFSET, MAX_OFFSET),
        scale = scale.coerceIn(MIN_SCALE, MAX_SCALE),
        rotationDeg = CanvasAnglePreset.normalize(rotationDeg)
    )

    fun translated(dx: Float, dy: Float): ImageTransform =
        copy(offsetX = offsetX + dx, offsetY = offsetY + dy).sanitized()

    fun scaledBy(factor: Float): ImageTransform = copy(scale = scale * factor).sanitized()

    fun rotatedBy(deltaDeg: Float): ImageTransform = copy(rotationDeg = rotationDeg + deltaDeg).sanitized()

    val isIdentity: Boolean
        get() = offsetX == 0f && offsetY == 0f && scale == 1f && rotationDeg == 0f

    companion object {
        const val MIN_SCALE = 0.1f
        const val MAX_SCALE = 8f
        const val MAX_OFFSET = 20_000f
        val IDENTITY = ImageTransform()
    }
}
