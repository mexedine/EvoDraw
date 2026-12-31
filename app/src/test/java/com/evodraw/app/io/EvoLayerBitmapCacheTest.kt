package com.evodraw.app.io

import android.graphics.Bitmap
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.model.Layer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EvoLayerBitmapCacheTest {

    private val ctx = RuntimeEnvironment.getApplication()

    private val view = IntSize(1080, 1920)
    private val doc = IntSize(1080, 1920)

    /** Counts rasterization calls and mimics the real renderer returning null for hidden layers. */
    private class Rasterizer {
        var renders = 0
        val requestedEdges = ArrayList<Int>()
        private val allocated = ArrayList<Bitmap>()

        /** Bitmaps scale with the requested edge, like the real renderer. */
        fun render(layer: Layer, edge: Int): Bitmap? {
            renders++
            if (!layer.visible) return null
            requestedEdges += edge
            val side = (edge / 8).coerceAtLeast(1)
            return Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888).also { allocated += it }
        }

        /** Bitmaps still alive, i.e. what the process is actually paying for. */
        fun liveCount(): Int = allocated.count { !it.isRecycled }
    }

    @Test
    fun reusesUnchangedLayersAndRerasterizesOnlyTheEditedOne() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(ctx, pixelBudget = Long.MAX_VALUE) { _, layer, _, _, edge -> raster.render(layer, edge) }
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
    fun cacheResolutionIsBasedOnDocumentRatherThanViewportSize() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(ctx, maxEdge = 4096, pixelBudget = Long.MAX_VALUE) {
                _, layer, _, _, edge -> raster.render(layer, edge)
        }
        val layer = Layer(id = 1L)
        val smallViewport = IntSize(360, 640)
        val largeDocument = IntSize(3000, 3000)

        cache.render(listOf(layer), smallViewport, largeDocument)

        assertEquals(3000, raster.requestedEdges.single())
    }

    @Test
    fun viewSizeChangeInvalidatesEveryLayer() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(ctx, pixelBudget = Long.MAX_VALUE) { _, layer, _, _, edge -> raster.render(layer, edge) }
        val layer = Layer(id = 1L)

        cache.render(listOf(layer), view, doc)
        cache.render(listOf(layer), IntSize(720, 1280), doc)

        assertEquals(2, raster.renders)
    }

    @Test
    fun tightBudgetDownscalesLayersInsteadOfDroppingThem() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(ctx, pixelBudget = 100_000) { _, layer, _, _, edge -> raster.render(layer, edge) }
        val layers = listOf(Layer(id = 1L), Layer(id = 2L), Layer(id = 3L))

        val rendered = cache.render(layers, view, doc)

        // Every layer is still on the canvas; the ones that do not fit the budget come out softer
        assertEquals(listOf(1L, 2L, 3L), rendered.keys.toList())
        assertTrue(raster.requestedEdges.all { it < EvoLayerBitmapCache.DEFAULT_MAX_EDGE })
        assertTrue(rendered.values.sumOf { it.width.toLong() * it.height } <= 100_000)
    }

    @Test
    fun layerIsSkippedRatherThanDrawnBelowTheMinimumEdge() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(ctx, pixelBudget = 64) { _, layer, _, _, edge -> raster.render(layer, edge) }

        val rendered = cache.render(listOf(Layer(id = 1L), Layer(id = 2L)), view, doc)

        assertTrue(rendered.isEmpty())
        assertEquals(0, raster.renders)
    }

    @Test
    fun oversizedRasterizerOutputIsRecycledWhileRetrying() {
        val allocated = ArrayList<Bitmap>()
        var calls = 0
        val cache = EvoLayerBitmapCache(ctx, pixelBudget = 100_000) { _, _, _, _, _ ->
            calls++
            Bitmap.createBitmap(500, 500, Bitmap.Config.ARGB_8888).also { allocated += it }
        }

        val rendered = cache.render(listOf(Layer(id = 1L)), view, doc)

        assertTrue(rendered.isEmpty())
        assertEquals(2, calls)
        assertTrue(allocated.all { it.isRecycled })
    }

    @Test
    fun hiddenLayerDropsItsCachedBitmap() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(ctx, pixelBudget = Long.MAX_VALUE) { _, layer, _, _, edge -> raster.render(layer, edge) }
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
        val cache = EvoLayerBitmapCache(ctx, pixelBudget = Long.MAX_VALUE) { _, layer, _, _, edge -> raster.render(layer, edge) }
        var checks = 0
        val layers = listOf(Layer(id = 1L), Layer(id = 2L), Layer(id = 3L))

        val partial = cache.render(layers, view, doc) {
            checks++
            checks > 1
        }

        assertEquals(listOf(1L), partial.keys.toList())
        assertEquals(1, raster.renders)
    }

    @Test
    fun fullInvalidationHoldsTwoGenerationsMomentarily() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(ctx, pixelBudget = Long.MAX_VALUE) { _, layer, _, _, edge -> raster.render(layer, edge) }
        val layers = listOf(Layer(id = 1L), Layer(id = 2L), Layer(id = 3L))

        cache.render(layers, view, doc)
        assertEquals(3, raster.liveCount())

        // A view resize reuses nothing, so the replacements coexist with the originals: the cache
        // is sized for this 2x peak rather than trying to free the old generation early.
        val resized = IntSize(720, 1280)
        val second = cache.render(layers, resized, doc)
        assertEquals(6, raster.liveCount())
        assertEquals(3, second.size)
    }

    @Test
    fun removedLayerBitmapIsNotKeptByTheCache() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(ctx, pixelBudget = Long.MAX_VALUE) { _, layer, _, _, edge -> raster.render(layer, edge) }
        val kept = Layer(id = 1L)
        val removed = Layer(id = 2L)

        cache.render(listOf(kept, removed), view, doc)
        cache.render(listOf(kept), view, doc)

        // Re-adding the layer must rasterize again instead of resurrecting a dropped bitmap
        cache.render(listOf(kept, removed), view, doc)
        assertEquals(3, raster.renders)
    }

    @Test
    fun forContextSizesTheBudgetToTheDeviceHeap() {
        val cache = EvoLayerBitmapCache.forContext(RuntimeEnvironment.getApplication())

        assertTrue(cache.pixelBudget >= 2L * 1024 * 1024)
        assertTrue(cache.pixelBudget <= EvoLayerBitmapCache.DEFAULT_PIXEL_BUDGET)
        assertEquals(EvoLayerBitmapCache.DEFAULT_MAX_EDGE, cache.maxEdge)
    }

    @Test
    fun clearDropsCachedBitmapsSoNextRenderReRasterizes() {
        val layer = Layer(id = 1L, name = "L1")
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(ctx, pixelBudget = Long.MAX_VALUE) { _, l, _, _, edge -> raster.render(l, edge) }
        cache.render(listOf(layer), view, doc)
        assertEquals(1, raster.renders)
        cache.render(listOf(layer), view, doc)
        assertEquals("second render must hit the cache", 1, raster.renders)
        cache.clear()
        cache.render(listOf(layer), view, doc)
        assertEquals("after clear the layer is re-rasterized", 2, raster.renders)
    }

    @Test
    fun brushGenerationChangeRerasterizesCachedLayers() {
        val raster = Rasterizer()
        val cache = EvoLayerBitmapCache(RuntimeEnvironment.getApplication(), pixelBudget = Long.MAX_VALUE) {
                _, layer, _, _, edge -> raster.render(layer, edge)
        }
        val layer = Layer(id = 1L, name = "Painted")

        val before = cache.render(listOf(layer), view, doc, generation = 3).getValue(1L)
        val reused = cache.render(listOf(layer), view, doc, generation = 3).getValue(1L)
        assertSame("same brush generation must reuse the bitmap", before, reused)

        // Editing a brush bumps the generation: every layer has to repaint from the new spec
        val after = cache.render(listOf(layer), view, doc, generation = 4).getValue(1L)
        assertNotSame("a brush edit must not reuse the stale bitmap", before, after)
    }
}
