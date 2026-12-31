package com.evodraw.app.io

import android.graphics.Bitmap
import com.evodraw.app.model.BlendMode
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.Layer
import com.evodraw.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/**
 * The live canvas composites one cached bitmap per layer, while exports composite each layer
 * through `saveLayer` with the layer's alpha and blend mode. Those two paths must agree, which
 * means layer opacity has to be applied once, at composite time — not baked into the layer
 * bitmap (that darkens every overlap inside the layer).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class LayerCompositeParityTest {

    private val ctx = RuntimeEnvironment.getApplication()

    private fun crossingStrokes(): List<DrawStroke> = listOf(
        DrawStroke(
            id = 1L,
            points = listOf(StrokePoint(8f, 8f), StrokePoint(56f, 56f)),
            colorArgb = 0xFF2244AAL,
            strokeWidth = 12f,
            alpha = 0.6f,
            brushType = BrushType.PEN
        ),
        DrawStroke(
            id = 2L,
            points = listOf(StrokePoint(56f, 8f), StrokePoint(8f, 56f)),
            colorArgb = 0xFF2244AAL,
            strokeWidth = 12f,
            alpha = 0.6f,
            brushType = BrushType.PEN
        )
    )

    @Test
    fun layerBitmapDoesNotBakeLayerOpacity() {
        val strokes = crossingStrokes()
        val solid = Layer(id = 1L, opacity = 1f, strokes = strokes)
        val faded = solid.copy(opacity = 0.25f)

        val solidBitmap = EvoBitmapRenderer.renderLayerToBitmap(
        ctx,solid, 64, 64, 64, 64, 64)!!
        val fadedBitmap = EvoBitmapRenderer.renderLayerToBitmap(
        ctx,faded, 64, 64, 64, 64, 64)!!

        for (y in 0 until solidBitmap.height) {
            for (x in 0 until solidBitmap.width) {
                assertEquals(
                    "pixel $x,$y differs: opacity leaked into the layer bitmap",
                    solidBitmap.getPixel(x, y),
                    fadedBitmap.getPixel(x, y)
                )
            }
        }
    }

    @Test
    fun exportsStillApplyLayerOpacity() {
        val strokes = crossingStrokes()
        val solid = Layer(id = 1L, opacity = 1f, strokes = strokes)
        val faded = solid.copy(opacity = 0.4f)

        val solidBitmap = render(solid)
        val fadedBitmap = render(faded)

        // Over an opaque white background the alpha channel is constant, so compare ink coverage
        val solidInk = ink(solidBitmap)
        val fadedInk = ink(fadedBitmap)
        assertTrue("faded layer must be lighter ($fadedInk vs $solidInk)", fadedInk < solidInk)
        assertTrue("faded layer must still show ink", fadedInk > 0)
    }

    @Test
    fun blendModeSurvivesTheLayerSplit() {
        val strokes = crossingStrokes()
        val normal = render(Layer(id = 1L, strokes = strokes, blendMode = BlendMode.NORMAL))
        val multiplied = render(Layer(id = 1L, strokes = strokes, blendMode = BlendMode.MULTIPLY))

        assertTrue("MULTIPLY must composite differently from NORMAL", differ(normal, multiplied) > 0)
    }

    private fun render(layer: Layer): Bitmap = EvoBitmapRenderer.renderArtworkBitmap(
        context = ctx,
        width = 64,
        height = 64,
        layers = listOf(layer),
        canvasBackgroundArgb = 0xFFFFFFFFL,
        canvasPattern = CanvasPattern.SOLID,
        backgroundBitmap = null,
        backgroundImageAlpha = 1f,
        includeBackground = true,
        maxEdgePx = 64
    )

    /** Sum of "how far from white" per pixel: a cheap ink-coverage measure. */
    private fun ink(bitmap: Bitmap): Long {
        var total = 0L
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val r = pixel shr 16 and 0xFF
                val g = pixel shr 8 and 0xFF
                val b = pixel and 0xFF
                total += (255 * 3 - (r + g + b)).toLong()
            }
        }
        return total
    }

    private fun differ(a: Bitmap, b: Bitmap): Int {
        var count = 0
        for (y in 0 until a.height) {
            for (x in 0 until a.width) if (a.getPixel(x, y) != b.getPixel(x, y)) count++
        }
        return count
    }
}
