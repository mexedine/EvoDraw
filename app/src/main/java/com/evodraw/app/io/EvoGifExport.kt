package com.evodraw.app.io

import android.content.Context
import android.graphics.Bitmap
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.Layer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Builds the frames for an animated "stroke replay" GIF: frame 0 is the empty canvas,
 * then strokes are revealed one by one in z-order (bottom layer first), sampled so the
 * total stays within [EvoGifEncoder.MAX_FRAMES]. Text stamps appear in the final frame.
 */
object EvoGifExport {

    fun buildFrames(
        context: Context? = null,
        layers: List<Layer>,
        canvasBackgroundArgb: Long,
        canvasPattern: CanvasPattern,
        docW: Int,
        docH: Int,
        maxEdge: Int = 480,
        guideSpacingPx: Float = 48f
    ): List<EvoGifEncoder.GifFrame> {
        val scale = min(1f, maxEdge / maxOf(docW, docH).toFloat())
        val w = max(8, (docW * scale).roundToInt())
        val h = max(8, (docH * scale).roundToInt())

        val visibleLayers = layers.filter { it.visible }
        val total = visibleLayers.sumOf { it.strokes.size }
        val frameCount = (total + 1).coerceAtMost(EvoGifEncoder.MAX_FRAMES)

        val frames = ArrayList<EvoGifEncoder.GifFrame>(frameCount)
        for (f in 0 until frameCount) {
            val show = if (frameCount <= 1 || total == 0) {
                if (f == frameCount - 1) total else 0
            } else {
                ((f.toLong() * total) / (frameCount - 1)).toInt()
            }
            var remaining = show
            val frameLayers = visibleLayers.map { layer ->
                val take = min(remaining, layer.strokes.size)
                remaining -= take
                val texts = if (f == frameCount - 1) layer.texts else emptyList()
                layer.copy(strokes = layer.strokes.take(take), texts = texts)
            }
            val bmp = EvoBitmapRenderer.renderArtworkBitmap(
                context = context,
                width = w,
                height = h,
                layers = frameLayers,
                canvasBackgroundArgb = canvasBackgroundArgb,
                canvasPattern = canvasPattern,
                backgroundBitmap = null,
                backgroundImageAlpha = 1f,
                includeBackground = true,
                maxEdgePx = max(w, h),
                // frames are pre-scaled to w x h, so pre-scale the guide spacing to keep
                // it at guideSpacingPx in document pixels (matches the live canvas)
                guideSpacingPx = guideSpacingPx * scale
            )
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            bmp.recycle()
            val indices = ByteArray(w * h) { i -> EvoGifEncoder.quantizeIndex(pixels[i]).toByte() }
            frames.add(EvoGifEncoder.GifFrame(indices, w, h))
        }
        return frames
    }
}
