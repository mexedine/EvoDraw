package com.evodraw.app.io

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.model.Layer
import kotlin.math.sqrt

/** Keeps the rasterized bitmap of every layer between edits so that committing a stroke only
 * re-rasterizes the layer it touched instead of every layer in the document.
 *
 * Reuse is keyed on the [Layer] instance: layer mutations copy the layer they change and leave
 * the others untouched, so identity is both cheap and precise. Any size change invalidates
 * everything. The cache only ever holds bitmaps of layers that made it into the last returned
 * map, which keeps the resident set under [pixelBudget].
 *
 * Re-rasterizing allocates while the previous generation is still on screen, so peak usage is
 * about twice [pixelBudget] (worst case: a view resize invalidating every layer). [forContext]
 * sizes the budget for that, and superseded bitmaps are left to the GC rather than recycled:
 * HWUI may still reference the frame that drew them, and a recycled bitmap that is drawn throws. */
class EvoLayerBitmapCache(
    private val context: Context,
    internal val maxEdge: Int = DEFAULT_MAX_EDGE,
    internal val pixelBudget: Long = DEFAULT_PIXEL_BUDGET,
    private val rasterize: (Context, Layer, IntSize, IntSize, Int) -> Bitmap? = { ctx, layer, view, doc, edge ->
        EvoBitmapRenderer.renderLayerToBitmap(ctx, layer, view.width, view.height, doc.width, doc.height, edge)
    }
) {

    private class Entry(
        val layer: Layer,
        val viewSize: IntSize,
        val documentSize: IntSize,
        /** BrushRegistry.generation at raster time: a brush edit must repaint every layer. */
        val generation: Int,
        val bitmap: Bitmap
    )

    private val entries = HashMap<Long, Entry>()
    private val lock = Any()

    /** Returns the layer bitmaps to draw, bottom to top, rasterizing only layers whose content or
     * geometry changed. Stops early (returning a consistent prefix) when [isCancelled] turns true.
     *
     * Superseded bitmaps are not freed here: the frame that drew them may still be referencing
     * them on the render thread, so they are left to the GC. */
    fun render(
        layers: List<Layer>,
        viewSize: IntSize,
        documentSize: IntSize,
        generation: Int = 0,
        isCancelled: () -> Boolean = { false }
    ): Map<Long, Bitmap> = synchronized(lock) {
        val result = LinkedHashMap<Long, Bitmap>(layers.size)
        var usedPixels = 0L
        for (layer in layers) {
            if (isCancelled()) return@synchronized result

            val cached = entries[layer.id]
            val reusable = cached != null &&
                cached.layer === layer &&
                cached.viewSize == viewSize &&
                cached.documentSize == documentSize &&
                cached.generation == generation
            val bitmap = if (reusable) {
                cached.bitmap
            } else {
                rasterizeWithinBudget(layer, viewSize, documentSize, pixelBudget - usedPixels)
                    ?.also { entries[layer.id] = Entry(layer, viewSize, documentSize, generation, it) }
                    ?: run {
                        // Hidden or empty layer: forget any stale bitmap we kept for it
                        entries.remove(layer.id)
                        null
                    }
            }
            if (bitmap == null) continue

            val pixels = bitmap.width.toLong() * bitmap.height
            if (usedPixels + pixels > pixelBudget) {
                // Only a bitmap cached by an earlier, roomier pass can land here
                if (!reusable) {
                    bitmap.recycle()
                    entries.remove(layer.id)
                }
                break
            }
            usedPixels += pixels
            result[layer.id] = bitmap
        }
        // Drop layers that were removed, hidden, or fell outside the budget
        entries.keys.retainAll(result.keys)
        result
    }

    /** Drops all cached bitmaps (memory pressure); the next render re-rasterizes from scratch. */
    fun clear() = synchronized(lock) { entries.clear() }

    /** Rasterizes at the highest resolution that fits [remainingPixels], so a tight budget costs
     * sharpness instead of making the upper layers disappear from the canvas. */
    private fun rasterizeWithinBudget(
        layer: Layer,
        viewSize: IntSize,
        documentSize: IntSize,
        remainingPixels: Long
    ): Bitmap? {
        // Base the raster budget on document dimensions, not the viewport dimensions.
        var edge = edgeFor(documentSize, remainingPixels)
        repeat(BUDGET_RETRIES) {
            if (edge < MIN_EDGE) return null
            val bitmap = rasterize(context, layer, viewSize, documentSize, edge) ?: return null
            if (bitmap.width.toLong() * bitmap.height <= remainingPixels) return bitmap
            // The real renderer rounds up to whole pixels, so a computed edge can still overshoot
            bitmap.recycle()
            edge = (edge * 0.75f).toInt()
        }
        return null
    }

    /** Edge length whose rasterized bitmap fits [remainingPixels], capped at [maxEdge]. */
    private fun edgeFor(viewSize: IntSize, remainingPixels: Long): Int {
        if (remainingPixels <= 0) return 0
        val width = viewSize.width.coerceAtLeast(1).toDouble()
        val height = viewSize.height.coerceAtLeast(1).toDouble()
        val longest = maxOf(width, height)
        val fit = minOf(1.0, maxEdge / longest)
        if (width * fit * height * fit <= remainingPixels) return minOf(maxEdge, longest.toInt())
        return sqrt(remainingPixels * longest * longest / (width * height)).toInt()
            .coerceAtMost(maxEdge)
    }

    companion object {
        const val DEFAULT_MAX_EDGE = 4096

        /** Fallback resident budget (~96 MB of ARGB) when no device information is available. */
        const val DEFAULT_PIXEL_BUDGET = 24L * 1024 * 1024

        /** Sizes the cache for the device: an eighth of the app heap for the resident set, so a
         * full re-rasterization peaking at twice that still stays around a quarter of the heap.
         *
         * [ActivityManager.memoryClass] is the per-app Java heap limit. Since API 26 bitmap
         * pixels live in native memory, this is a proxy rather than a hard ceiling — which is a
         * reason to keep the fraction conservative, not to treat it as exact. */
        fun forContext(context: Context): EvoLayerBitmapCache {
            val memoryClassMb = context.getSystemService(ActivityManager::class.java)?.memoryClass
                ?: 128
            val bytes = memoryClassMb.toLong() * 1024 * 1024 / 8
            val pixels = (bytes / 4).coerceIn(MIN_PIXEL_BUDGET, DEFAULT_PIXEL_BUDGET)
            return EvoLayerBitmapCache(context, maxEdge = DEFAULT_MAX_EDGE, pixelBudget = pixels)
        }

        /** Two full-size layers on a small screen; below this the cache stops being useful. */
        private const val MIN_PIXEL_BUDGET = 2L * 1024 * 1024

        /** Below this edge a layer is not worth rasterizing; the canvas skips it instead. */
        private const val MIN_EDGE = 256

        private const val BUDGET_RETRIES = 3
    }
}