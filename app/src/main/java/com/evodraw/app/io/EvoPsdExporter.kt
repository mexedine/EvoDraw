package com.evodraw.app.io

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.evodraw.app.model.BlendMode
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.Layer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Exports the artwork as a layered Photoshop (.psd) file. Each canvas [Layer] becomes one PSD
 * layer (same order, opacity, visibility, blend mode and name); a flattened composite with the
 * canvas background is stored as the merged image.
 *
 * Limits (documented to the user): the longest side is capped at [MAX_EDGE] px to bound memory,
 * and the reference (background) image is not included.
 */
object EvoPsdExporter {

    const val MAX_EDGE = 4096

    fun writePsdToUri(
        context: Context,
        uri: Uri,
        layers: List<Layer>,
        docWidth: Int,
        docHeight: Int,
        canvasBackgroundArgb: Long,
        canvasPattern: CanvasPattern,
        guideSpacingPx: Float = 48f
    ): Result<Unit> = runCatching {
        val scale = min(1f, MAX_EDGE / max(docWidth, docHeight).toFloat())
        val outW = max(1, (docWidth * scale).roundToInt())
        val outH = max(1, (docHeight * scale).roundToInt())

        val composite = renderNormalized(outW, outH) {
            EvoBitmapRenderer.renderArtworkBitmap(
                width = docWidth,
                height = docHeight,
                layers = layers,
                canvasBackgroundArgb = canvasBackgroundArgb,
                canvasPattern = canvasPattern,
                backgroundBitmap = null,
                backgroundImageAlpha = 1f,
                includeBackground = true,
                maxEdgePx = MAX_EDGE,
                guideSpacingPx = guideSpacingPx,
                context = context
            )
        }

        val sources = layers.map { layer ->
            EvoPsdWriter.LayerSource(
                name = layer.name,
                // Hidden layers still get pixels (rendered as if visible) so the PSD keeps their content
                visible = layer.visible,
                opacity = layer.opacity,
                blend = layer.blendMode.toPsdBlend(),
                pixels = {
                    renderNormalized(outW, outH) {
                        EvoBitmapRenderer.renderLayerToBitmap(
                            context = context,
                            layer = layer.copy(visible = true),
                            viewW = docWidth,
                            viewH = docHeight,
                            docW = docWidth,
                            docH = docHeight,
                            maxEdge = MAX_EDGE
                        ) ?: Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                    }
                }
            )
        }

        context.contentResolver.openOutputStream(uri)?.use { out ->
            EvoPsdWriter.write(out, outW, outH, composite, sources)
        } ?: error("Unable to open destination file")
    }

    /** Reads bitmap pixels at exactly [w]x[h] (the renderer may clamp small sizes to 320px). */
    private fun renderNormalized(w: Int, h: Int, render: () -> Bitmap): IntArray {
        val raw = render()
        val bmp = if (raw.width == w && raw.height == h) {
            raw
        } else {
            Bitmap.createScaledBitmap(raw, w, h, true).also { raw.recycle() }
        }
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        bmp.recycle()
        return pixels
    }

    internal fun BlendMode.toPsdBlend(): EvoPsdWriter.PsdBlend = when (this) {
        BlendMode.NORMAL -> EvoPsdWriter.PsdBlend.NORMAL
        BlendMode.MULTIPLY -> EvoPsdWriter.PsdBlend.MULTIPLY
        BlendMode.SCREEN -> EvoPsdWriter.PsdBlend.SCREEN
        BlendMode.ADD -> EvoPsdWriter.PsdBlend.ADD
        BlendMode.DARKEN -> EvoPsdWriter.PsdBlend.DARKEN
        BlendMode.LIGHTEN -> EvoPsdWriter.PsdBlend.LIGHTEN
    }
}
