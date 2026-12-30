package com.evodraw.app.io

import android.graphics.Bitmap
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.Layer
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RuntimeEnvironment

/**
 * The layers sheet renders thumbnails through EvoBitmapRenderer.renderLayerToBitmap at a small
 * maxEdge; these tests pin the contract the UI relies on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LayerThumbnailTest {

    private val docW = 1080
    private val docH = 1920
    private val ctx = RuntimeEnvironment.getApplication()

    private fun stroke(id: Long, points: Int) = DrawStroke(
        id = id,
        points = (0 until points).map { StrokePoint(it * 10f, it * 10f, 0.8f) },
        colorArgb = 0xFF112233L,
        strokeWidth = 8f,
        alpha = 1f,
        brushType = BrushType.PEN,
        shapeTool = ShapeTool.FREEHAND
    )

    @Test
    fun emptyLayerHasNoThumbnail() {
        val layer = Layer(id = 1L, strokes = emptyList())
        assertNull(EvoBitmapRenderer.renderLayerToBitmap(ctx, layer, docW, docH, docW, docH, maxEdge = 96))
    }

    @Test
    fun hiddenLayerHasNoThumbnail() {
        val layer = Layer(id = 1L, visible = false, strokes = listOf(stroke(1L, 10)))
        assertNull(EvoBitmapRenderer.renderLayerToBitmap(ctx, layer, docW, docH, docW, docH, maxEdge = 96))
    }

    @Test
    fun populatedLayerRendersWithinThumbnailBudget() {
        val layer = Layer(id = 1L, strokes = listOf(stroke(1L, 200)))
        val bmp = EvoBitmapRenderer.renderLayerToBitmap(ctx, layer, docW, docH, docW, docH, maxEdge = 96)
        assertNotNull(bmp)
        // maxEdge caps the larger dimension of the thumbnail
        assertTrue(maxOf(bmp!!.width, bmp.height) <= 96)
        assertTrue(minOf(bmp.width, bmp.height) >= 8)
        // the stroke actually painted something (not a fully transparent bitmap)
        var painted = false
        outer@ for (y in 0 until bmp.height step 7) {
            for (x in 0 until bmp.width step 7) {
                if (Bitmap.Config.ARGB_8888 == bmp.config && android.graphics.Color.alpha(bmp.getPixel(x, y)) > 0) {
                    painted = true
                    break@outer
                }
            }
        }
        assertTrue(painted)
        bmp.recycle()
    }

    @Test
    fun eraserStrokeClearsWithinTheLayerBitmap() {
        // NOTE: layer opacity is intentionally NOT baked into the bitmap (the canvas applies
        // it at composite time); the eraser, however, must CLEAR inside the layer bitmap.
        val pen = stroke(1L, 200)
        val eraser = stroke(2L, 200).copy(brushType = BrushType.ERASER)
        val bmp = EvoBitmapRenderer.renderLayerToBitmap(
            ctx, Layer(id = 1L, strokes = listOf(pen)), docW, docH, docW, docH, maxEdge = 96
        )!!
        val bmpErased = EvoBitmapRenderer.renderLayerToBitmap(
            ctx, Layer(id = 1L, strokes = listOf(pen, eraser)), docW, docH, docW, docH, maxEdge = 96
        )!!
        fun inkCount(b: Bitmap): Int {
            var n = 0
            for (y in 0 until b.height) for (x in 0 until b.width) {
                if (android.graphics.Color.alpha(b.getPixel(x, y)) > 8) n++
            }
            return n
        }
        assertTrue(inkCount(bmp) > 0)
        assertTrue("eraser must clear pixels inside the layer bitmap", inkCount(bmpErased) < inkCount(bmp))
        bmp.recycle()
        bmpErased.recycle()
    }
}
