package com.evodraw.app.model

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure-JVM flood fill + boundary tracing (no Android imports) so the algorithm is
 * unit-testable. Works on a rasterized ARGB pixel array of the canvas.
 */
object FloodFill {

    /** Euclidean distance in RGB space between two ARGB colors (alpha ignored). */
    fun colorDistance(c1: Int, c2: Int): Float {
        val dr = ((c1 shr 16) and 0xFF) - ((c2 shr 16) and 0xFF)
        val dg = ((c1 shr 8) and 0xFF) - ((c2 shr 8) and 0xFF)
        val db = (c1 and 0xFF) - (c2 and 0xFF)
        return sqrt((dr * dr + dg * dg + db * db).toFloat())
    }

    /**
     * 4-connected scanline-free stack fill. Returns a mask of the filled pixels.
     * Pixels whose color is within [tolerance] of the tapped pixel's color are filled.
     * If the tapped pixel already matches [fillColor], the mask is empty (no-op guard).
     */
    fun floodFillMask(
        pixels: IntArray,
        w: Int,
        h: Int,
        sx: Int,
        sy: Int,
        fillColor: Int,
        tolerance: Float
    ): BooleanArray {
        val mask = BooleanArray(w * h)
        if (sx !in 0 until w || sy !in 0 until h) return mask
        val target = pixels[sy * w + sx]
        if (colorDistance(target, fillColor) <= tolerance) return mask
        val stack = ArrayDeque<Int>()
        stack.addLast(sy * w + sx)
        while (stack.isNotEmpty()) {
            val idx = stack.removeLast()
            if (mask[idx]) continue
            if (colorDistance(pixels[idx], target) > tolerance) continue
            mask[idx] = true
            val x = idx % w
            if (x > 0) stack.addLast(idx - 1)
            if (x < w - 1) stack.addLast(idx + 1)
            if (idx >= w) stack.addLast(idx - w)
            if (idx < w * (h - 1)) stack.addLast(idx + w)
        }
        return mask
    }

    private fun key(x: Int, y: Int, w: Int) = y * (w + 1) + x

    private fun packEdge(x1: Int, y1: Int, x2: Int, y2: Int): Long =
        (x1.toLong() and 0x7FF) or
            ((y1.toLong() and 0x7FF) shl 11) or
            ((x2.toLong() and 0x7FF) shl 22) or
            ((y2.toLong() and 0x7FF) shl 33)

    /**
     * Traces the "crack" boundaries (edges between filled and unfilled pixels) of [mask]
     * and stitches them into closed loops of corner coordinates (0..w, 0..h).
     * The outer boundary of a filled region is the loop with the largest area.
     */
    fun boundaryLoops(mask: BooleanArray, w: Int, h: Int): List<List<Pair<Int, Int>>> {
        data class Edge(val x1: Int, val y1: Int, val x2: Int, val y2: Int)
        val outgoing = HashMap<Int, ArrayList<Edge>>()
        fun addEdge(x1: Int, y1: Int, x2: Int, y2: Int) {
            outgoing.getOrPut(key(x1, y1, w)) { ArrayList(2) }.add(Edge(x1, y1, x2, y2))
        }
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (!mask[y * w + x]) continue
                // Walk each crack edge with the filled region on the right (screen coords, y down)
                if (y == 0 || !mask[(y - 1) * w + x]) addEdge(x, y, x + 1, y)         // top, go E
                if (x == w - 1 || !mask[y * w + x + 1]) addEdge(x + 1, y, x + 1, y + 1) // right, go S
                if (y == h - 1 || !mask[(y + 1) * w + x]) addEdge(x + 1, y + 1, x, y + 1) // bottom, go W
                if (x == 0 || !mask[y * w + x - 1]) addEdge(x, y + 1, x, y)         // left, go N
            }
        }
        val used = HashSet<Long>()
        val loops = ArrayList<List<Pair<Int, Int>>>()
        for (edges in outgoing.values) {
            for (e in edges) {
                if (packEdge(e.x1, e.y1, e.x2, e.y2) in used) continue
                val loop = ArrayList<Pair<Int, Int>>()
                var cur = e
                loop.add(cur.x1 to cur.y1)
                var guard = 0
                val maxSteps = 4L * w * h + 16
                while (guard++ < maxSteps) {
                    used.add(packEdge(cur.x1, cur.y1, cur.x2, cur.y2))
                    loop.add(cur.x2 to cur.y2)
                    if (cur.x2 == e.x1 && cur.y2 == e.y1) break
                    val next = outgoing[key(cur.x2, cur.y2, w)]
                        ?.firstOrNull { packEdge(it.x1, it.y1, it.x2, it.y2) !in used }
                    if (next == null) break
                    cur = next
                }
                if (loop.size >= 4) loops.add(loop)
            }
        }
        return loops
    }

    /** Shoelace area of a polygon given as (x, y) points; sign gives orientation. */
    fun polygonArea(points: List<Pair<Int, Int>>): Double {
        var a = 0.0
        for (i in points.indices) {
            val (x1, y1) = points[i]
            val (x2, y2) = points[(i + 1) % points.size]
            a += x1.toDouble() * y2 - x2.toDouble() * y1
        }
        return a / 2.0
    }

    /** The outer boundary loop of [mask] = the loop with the largest absolute area, or null. */
    fun outerBoundary(mask: BooleanArray, w: Int, h: Int): List<Pair<Int, Int>>? =
        boundaryLoops(mask, w, h).maxByOrNull { abs(polygonArea(it)) }
}
