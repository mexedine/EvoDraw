package com.evodraw.app.model.brush

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Resolves a stamp into plain numbers every backend can draw from, so Compose, Android Canvas
 * and the SVG exporter cannot drift apart: same vertices, same feather rings, same alpha.
 */
object StampGeometry {

    /** Tip footprint in path space. [xs]/[ys] are empty for elliptical tips. */
    data class TipDraw(
        val cx: Float,
        val cy: Float,
        val rx: Float,
        val ry: Float,
        val angleDeg: Float,
        val xs: FloatArray,
        val ys: FloatArray
    ) {
        val isEllipse: Boolean get() = xs.isEmpty()

        override fun equals(other: Any?): Boolean = this === other
        override fun hashCode(): Int = System.identityHashCode(this)
    }

    /**
     * Concentric filled circles approximating a feathered edge, innermost last.
     * Returned as (radiusScale, alphaScale) pairs; a hard tip is a single ring.
     */
    fun rings(tip: TipSpec): List<Pair<Float, Float>> {
        val hardness = tip.hardness.coerceIn(0f, 1f)
        if (hardness >= 0.98f) return listOf(1f to 1f)
        val soft = 1f - hardness
        return listOf(
            1f to 0.10f + 0.20f * soft,
            0.78f to 0.16f + 0.26f * soft,
            0.56f to 0.24f + 0.34f * soft,
            0.34f to 0.40f + 0.55f * soft
        )
    }

    /**
     * Stamp footprint for a dab of [radius] (half the stroke width times the stamp scale).
     * [aspect] widens the tip horizontally; the area is preserved.
     */
    fun tipDraw(tip: TipSpec, cx: Float, cy: Float, radius: Float, angleDeg: Float): TipDraw {
        val aspect = tip.aspect.coerceIn(0.05f, 20f)
        val rx = radius * sqrt(aspect)
        val ry = radius / sqrt(aspect)
        val angle = angleDeg + tip.angleDeg
        val vertices = when (tip.shape) {
            TipShape.POLYGON -> regularPolygon(tip.polygonSides)
            TipShape.STAR -> star(tip.starPoints, innerRatio = 0.35f + 0.4f * tip.roundness)
            TipShape.RECT, TipShape.ROUNDED_RECT ->
                if (tip.roundness >= 0.98f) null else roundedRect(tip.roundness)
            // Texture masks are not sampled yet: fall back to the plain tip so the brush still
            // paints instead of silently disappearing.
            TipShape.CIRCLE, TipShape.ELLIPSE, TipShape.TEXTURE -> null
        } ?: return TipDraw(cx, cy, rx, ry, angle, FloatArray(0), FloatArray(0))

        val radians = angle * PI.toFloat() / 180f
        val cosA = cos(radians)
        val sinA = sin(radians)
        val xs = FloatArray(vertices.size)
        val ys = FloatArray(vertices.size)
        for (i in vertices.indices) {
            val vx = vertices[i].first * rx
            val vy = vertices[i].second * ry
            xs[i] = cx + vx * cosA - vy * sinA
            ys[i] = cy + vx * sinA + vy * cosA
        }
        return TipDraw(cx, cy, rx, ry, angle, xs, ys)
    }

    /** Unit-radius polygon, first vertex at the top. */
    private fun regularPolygon(sides: Int): List<Pair<Float, Float>> {
        val n = sides.coerceIn(3, 12)
        return (0 until n).map { i ->
            val a = (-PI / 2 + 2 * PI * i / n).toFloat()
            cos(a) to sin(a)
        }
    }

    private fun star(points: Int, innerRatio: Float): List<Pair<Float, Float>> {
        val n = points.coerceIn(3, 12)
        val inner = innerRatio.coerceIn(0.1f, 0.95f)
        return (0 until n * 2).map { i ->
            val radius = if (i % 2 == 0) 1f else inner
            val a = (-PI / 2 + PI * i / n).toFloat()
            (cos(a) * radius) to (sin(a) * radius)
        }
    }

    /** Square with corners clipped by [roundness]; 0 = plain square, 1 = octagon-ish. */
    private fun roundedRect(roundness: Float): List<Pair<Float, Float>> {
        val cut = roundness.coerceIn(0f, 1f) * 0.5f
        val edge = 1f - cut
        val e = edge
        val c = 1f - 2f * cut
        return listOf(
            -c to -1f, c to -1f,
            e to -e, 1f to -c,
            1f to c, e to e,
            c to 1f, -c to 1f,
            -e to e, -1f to c,
            -1f to -c, -e to -e
        )
    }
}
