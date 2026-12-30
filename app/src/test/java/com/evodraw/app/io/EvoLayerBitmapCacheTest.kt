package com.evodraw.app.io

import android.graphics.Bitmap
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.model.Layer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EvoLayerBitmapCacheTest {

    private val view = IntSize(1080, 1920)
    private val doc = IntSize(1080, 1920)

    /** Counts rasterization calls and mimics the real renderer returning null for hidden layers. */
    private class Rasterizer {
        var renders = 0

        fun render(layer: Layer): Bitmap? {
            renders++
            return if (layer.visible) Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888) else null
        }
    }

    @Test
    fun reusesUnchangedLayersAndRerasterizesOnlyTheEditedOne() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(pixelBudget = Long.MAX_VALUE) { layer, _, _, _ -> raster.render(layer) }
        val bottom = Layer(id = 1L, name = "Bottom")
        val top = Layer(id = 2L, name = "Top")

        val first = cache.render(listOf(bottom, top), view, doc)
        assertEquals(2, raster.renders)
        assertEquals(listOf(1L, 2L), first.keys.toList())

        val editedTop = top.copy(name = "Top edited")
        val second = cache.render(listOf(bottom, editedTop), view, doc)

        assertEquals(3, raster.renders)
        assertSame(first[1L], second[1L])
        assertNotSame(first[2L], second[2L])
        assertEquals(listOf(1L, 2L), second.keys.toList())
    }

    @Test
    fun viewSizeChangeInvalidatesEveryLayer() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(pixelBudget = Long.MAX_VALUE) { layer, _, _, _ -> raster.render(layer) }
        val layer = Layer(id = 1L)

        cache.render(listOf(layer), view, doc)
        cache.render(listOf(layer), IntSize(720, 1280), doc)

        assertEquals(2, raster.renders)
    }

    @Test
    fun layersBeyondThePixelBudgetAreNotDrawnAndAreRetriedLater() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(pixelBudget = 2L * 8 * 8) { layer, _, _, _ -> raster.render(layer) }
        val bottom = Layer(id = 1L)
        val middle = Layer(id = 2L)
        val top = Layer(id = 3L)

        val first = cache.render(listOf(bottom, middle, top), view, doc)
        assertEquals(listOf(1L, 2L), first.keys.toList())
        assertEquals(3, raster.renders)

        // The dropped layer was not cached, so drawing it alone rasterizes it again
        val second = cache.render(listOf(bottom, top), view, doc)
        assertEquals(4, raster.renders)
        assertEquals(listOf(1L, 3L), second.keys.toList())
        assertSame(first[1L], second[1L])
    }

    @Test
    fun hiddenLayerDropsItsCachedBitmap() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(pixelBudget = Long.MAX_VALUE) { layer, _, _, _ -> raster.render(layer) }
        val visible = Layer(id = 1L, name = "Ink")
        val hidden = visible.copy(visible = false)

        assertEquals(1, cache.render(listOf(visible), view, doc).size)
        assertTrue(cache.render(listOf(hidden), view, doc).isEmpty())

        // Showing it again must rasterize instead of reusing the dropped bitmap
        assertEquals(1, cache.render(listOf(visible), view, doc).size)
        assertEquals(3, raster.renders)
    }

    @Test
    fun cancellationReturnsAConsistentPrefix() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(pixelBudget = Long.MAX_VALUE) { layer, _, _, _ -> raster.render(layer) }
        var checks = 0
        val layers = listOf(Layer(id = 1L), Layer(id = 2L), Layer(id = 3L))

        val partial = cache.render(layers, view, doc) {
            checks++
            checks > 1
        }

        assertEquals(listOf(1L), partial.keys.toList())
        assertEquals(1, raster.renders)
    }
}
