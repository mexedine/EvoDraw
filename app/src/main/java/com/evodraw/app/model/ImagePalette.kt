package com.evodraw.app.model

import kotlin.math.abs

/**
 * Reduces an image to a small palette. Colours are counted in a 5-bit-per-channel histogram,
 * then picked greedily by frequency while keeping a minimum distance, so a photo of a sunset
 * yields a handful of distinct hues instead of near-duplicates of the same orange.
 */
object ImagePalette {

    data class Swatch(val argb: Long, val count: Int)

    /**
     * @param argb pixels as packed ARGB ints (row-major, any length).
     * @param maxColors upper bound of the result (1..32).
     * @param minAlpha pixels below this alpha are ignored (transparent background).
     * @param minSeparation Euclidean RGB distance two picks must exceed.
     */
    fun extract(
        argb: IntArray,
        maxColors: Int = 8,
        minAlpha: Int = 32,
        minSeparation: Int = 30
    ): List<Long> = extractSwatches(argb, maxColors, minAlpha, minSeparation).map { it.argb }

    fun extractSwatches(
        argb: IntArray,
        maxColors: Int = 8,
        minAlpha: Int = 32,
        minSeparation: Int = 30
    ): List<Swatch> {
        val limit = maxColors.coerceIn(1, 32)
        if (argb.isEmpty()) return emptyList()

        val counts = IntArray(HISTOGRAM_SIZE)
        val sumR = LongArray(HISTOGRAM_SIZE)
        val sumG = LongArray(HISTOGRAM_SIZE)
        val sumB = LongArray(HISTOGRAM_SIZE)
        val sumA = LongArray(HISTOGRAM_SIZE)

        for (pixel in argb) {
            val a = (pixel ushr 24) and 0xFF
            if (a < minAlpha) continue
            val r = (pixel ushr 16) and 0xFF
            val g = (pixel ushr 8) and 0xFF
            val b = pixel and 0xFF
            val key = bucketOf(r, g, b)
            counts[key]++
            sumR[key] += r.toLong()
            sumG[key] += g.toLong()
            sumB[key] += b.toLong()
            sumA[key] += a.toLong()
        }

        val buckets = counts.indices
            .filter { counts[it] > 0 }
            .sortedByDescending { counts[it] }

        val picked = ArrayList<Swatch>(limit)
        for (index in buckets) {
            val n = counts[index]
            val r = (sumR[index] / n).toInt()
            val g = (sumG[index] / n).toInt()
            val b = (sumB[index] / n).toInt()
            val a = (sumA[index] / n).toInt()
            if (picked.any { squaredDistance(it.argb, r, g, b) < minSeparation * minSeparation }) continue
            picked += Swatch(pack(a, r, g, b), n)
            if (picked.size == limit) break
        }
        return picked
    }

    /** Share of the image each extracted swatch covers, as 0..1 of the counted pixels. */
    fun shares(swatches: List<Swatch>): List<Float> {
        val total = swatches.sumOf { it.count }.toFloat()
        if (total <= 0f) return swatches.map { 0f }
        return swatches.map { it.count / total }
    }

    private const val BITS = 5
    private const val SHIFT = 8 - BITS
    private const val HISTOGRAM_SIZE = 1 shl (BITS * 3)

    private fun bucketOf(r: Int, g: Int, b: Int): Int =
        ((r ushr SHIFT) shl (BITS * 2)) or ((g ushr SHIFT) shl BITS) or (b ushr SHIFT)

    private fun pack(a: Int, r: Int, g: Int, b: Int): Long =
        ((a.toLong() and 0xFF) shl 24) or ((r.toLong() and 0xFF) shl 16) or
            ((g.toLong() and 0xFF) shl 8) or (b.toLong() and 0xFF)

    private fun squaredDistance(argb: Long, r: Int, g: Int, b: Int): Int {
        val dr = abs(((argb shr 16) and 0xFF).toInt() - r)
        val dg = abs(((argb shr 8) and 0xFF).toInt() - g)
        val db = abs((argb and 0xFF).toInt() - b)
        return dr * dr + dg * dg + db * db
    }
}
