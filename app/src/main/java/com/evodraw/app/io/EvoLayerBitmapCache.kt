package com.evodraw.app.io

import android.graphics.Bitmap
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.model.Layer

/**
 * Keeps the rasterized bitmap of every layer between edits so that committing a stroke only
 * re-rasterizes the layer it touched instead of every layer in the document.
 *
 * Reuse is keyed on the [Layer] instance: layer mutations copy the layer they change and leave
 * the others untouched, so identity is both cheap and precise. Any size change invalidates
 * everything. The cache only ever holds bitmaps of layers that made it into the last returned
 * map, which keeps peak memory under [pixelBudget].
 */
class EvoLayerBitmapCache(
    private val maxEdge: Int = 1600,
    private val pixelBudget: Long = 24L * 1024 * 1024,
    private val rasterize: (Layer, IntSize, IntSize, Int) -> Bitmap? = { layer, view, doc, edge ->
        EvoBitmapRenderer.renderLayerToBitmap(
            layer, view.width, view.height, doc.width, doc.height, edge
        )
    }
) {

    private class Entry(
        val layer: Layer,
        val viewSize: IntSize,
        val documentSize: IntSize,
        val bitmap: Bitmap
    )

    private val entries = HashMap<Long, Entry>()
    private val lock = Any()

    /**
     * Returns the layer bitmaps to draw, bottom to top, rasterizing only layers whose content or
     * geometry changed. Stops early (returning a consistent prefix) when [isCancelled] turns true.
     *
     * Callers own nothing here: evicted bitmaps are released by the GC, because the previously
     * published map may still be drawing them for a frame.
     */
    fun render(
        layers: List<Layer>,
        viewSize: IntSize,
        documentSize: IntSize,
        isCancelled: () -> Boolean = { false }
    ): Map<Long, Bitmap> = synchronized(lock) {
        val result = LinkedHashMap<Long, Bitmap>(layers.size)
        var totalPixels = 0L
        for (layer in layers) {
            if (isCancelled()) return@synchronized result

            val cached = entries[layer.id]
            val reusable = cached != null &&
                cached.layer === layer &&
                cached.viewSize == viewSize &&
                cached.documentSize == documentSize
            val bitmap = if (reusable) {
                cached.bitmap
            } else {
                rasterize(layer, viewSize, documentSize, maxEdge)
                    ?.also { entries[layer.id] = Entry(layer, viewSize, documentSize, it) }
                    ?: run {
                        // Hidden or empty layer: forget any stale bitmap we kept for it
                        entries.remove(layer.id)
                        null
                    }
            }
            if (bitmap == null) continue

            totalPixels += bitmap.width.toLong() * bitmap.height
            if (totalPixels > pixelBudget) {
                if (!reusable) {
                    // Never handed to the canvas, so it is safe to free right away
                    bitmap.recycle()
                    entries.remove(layer.id)
                }
                break
            }
            result[layer.id] = bitmap
        }
        // Drop layers that were removed, hidden, or fell outside the budget
        entries.keys.retainAll(result.keys)
        result
    }
}
