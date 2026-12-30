package com.evodraw.app.model

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** A 2D point as plain floats (kept free of Android/Compose imports for unit tests). */
typealias Pt = Pair<Float, Float>

/**
 * Vertices of a regular [sides]-gon inscribed in the ellipse (cx, cy, rx, ry),
 * starting at [startAngleDeg] (default: top, -90°) and going clockwise (screen coords).
 */
fun regularPolygonVertices(
    cx: Float, cy: Float, rx: Float, ry: Float,
    sides: Int, startAngleDeg: Float = -90f
): List<Pt> {
    require(sides >= 3) { "polygon needs at least 3 sides" }
    val a0 = Math.toRadians(startAngleDeg.toDouble())
    return (0 until sides).map { i ->
        val a = a0 + i * 2.0 * Math.PI / sides
        Pt(cx + rx * cos(a).toFloat(), cy + ry * sin(a).toFloat())
    }
}

/**
 * Vertices of a [points]-point star inscribed in the ellipse (cx, cy, rx, ry),
 * alternating outer and inner (scaled by [innerRatio]) radius, closed.
 */
fun starVertices(
    cx: Float, cy: Float, rx: Float, ry: Float,
    points: Int = 5, innerRatio: Float = 0.45f
): List<Pt> {
    require(points >= 3) { "star needs at least 3 points" }
    val a0 = Math.toRadians(-90.0)
    return (0 until points * 2).map { i ->
        val f = if (i % 2 == 0) 1f else innerRatio
        val a = a0 + i * Math.PI / points
        Pt(cx + rx * f * cos(a).toFloat(), cy + ry * f * sin(a).toFloat())
    }
}

/**
 * Arrow head for a drag from [start] to [end] (the tip is [end]).
 * Returns (tip, barbLeft, barbRight); [headLength] is the head's back length.
 */
fun arrowHead(start: Pt, end: Pt, headLength: Float): Triple<Pt, Pt, Pt> {
    val dx = end.first - start.first
    val dy = end.second - start.second
    val len = sqrt(dx * dx + dy * dy)
    val ux = if (len > 0.001f) dx / len else 1f
    val uy = if (len > 0.001f) dy / len else 0f
    val bx = end.first - ux * headLength
    val by = end.second - uy * headLength
    val half = headLength * 0.5f
    // perpendicular of (ux, uy) is (-uy, ux)
    return Triple(end, Pt(bx - uy * half, by + ux * half), Pt(bx + uy * half, by - ux * half))
}

/** Head length for an arrow stroke of the given [strokeWidth] (in document px). */
fun arrowHeadLength(strokeWidth: Float): Float = maxOf(16f, strokeWidth * 2.5f)
