package com.evodraw.app.model

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Axis-aligned bounding box in canvas coordinates.
 */
data class Bounds(
    val minX: Float,
    val minY: Float,
    val maxX: Float,
    val maxY: Float
)

/**
 * Bounding box of a stroke, padded by half its width so culling never clips
 * the stroke's halo (glow/spray draw beyond the centerline).
 */
fun strokeBounds(stroke: DrawStroke): Bounds {
    val pts = stroke.points
    if (pts.isEmpty()) return Bounds(0f, 0f, 0f, 0f)
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    for (p in pts) {
        minX = min(minX, p.x)
        minY = min(minY, p.y)
        maxX = max(maxX, p.x)
        maxY = max(maxY, p.y)
    }
    val pad = stroke.strokeWidth / 2f + 4f
    return Bounds(minX - pad, minY - pad, maxX + pad, maxY + pad)
}

fun boundsIntersect(a: Bounds, b: Bounds): Boolean =
    a.minX <= b.maxX && a.maxX >= b.minX && a.minY <= b.maxY && a.maxY >= b.minY

fun distanceToSegment(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    val dx = x2 - x1
    val dy = y2 - y1
    val len2 = dx * dx + dy * dy
    if (len2 == 0f) return hypot(px - x1, py - y1)
    val t = (((px - x1) * dx + (py - y1) * dy) / len2).coerceIn(0f, 1f)
    return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
}

private fun perpendicularDistance(p: StrokePoint, a: StrokePoint, b: StrokePoint): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val len = sqrt(dx * dx + dy * dy)
    if (len == 0f) return hypot(p.x - a.x, p.y - a.y)
    return abs((p.y - a.y) * dx - (p.x - a.x) * dy) / len
}

/**
 * Ramer–Douglas–Peucker simplification, iterative (no recursion so 20k-point
 * strokes can't blow the stack). Endpoints are always kept.
 */
fun simplifyRdp(points: List<StrokePoint>, epsilon: Float): List<StrokePoint> {
    if (points.size < 3) return points
    val keep = BooleanArray(points.size)
    keep[0] = true
    keep[points.size - 1] = true
    val stack = ArrayDeque<Pair<Int, Int>>()
    stack.addLast(0 to points.size - 1)
    while (stack.isNotEmpty()) {
        val (first, last) = stack.removeLast()
        var maxDist = 0f
        var index = -1
        for (i in first + 1 until last) {
            val d = perpendicularDistance(points[i], points[first], points[last])
            if (d > maxDist) {
                maxDist = d
                index = i
            }
        }
        if (index >= 0 && maxDist > epsilon) {
            keep[index] = true
            stack.addLast(first to index)
            stack.addLast(index to last)
        }
    }
    return points.filterIndexed { i, _ -> keep[i] }
}

/**
 * Maps raw pressure (0..1) to a stroke-width multiplier. Light touch still leaves a
 * visible line, full pressure gives the full brush size.
 */
fun pressureWidthFactor(pressure: Float): Float = 0.3f + 0.7f * pressure.coerceIn(0f, 1f)

/** True when any point carries real pressure data (not the 1f default). */
fun strokeHasPressure(stroke: DrawStroke): Boolean =
    stroke.points.any { it.pressure < 0.999f }

/** Snaps a point to the nearest multiple of [grid] on both axes. */
fun snapToGrid(x: Float, y: Float, grid: Float): Pair<Float, Float> {
    if (grid <= 0f) return x to y
    return kotlin.math.round(x / grid) * grid to kotlin.math.round(y / grid) * grid
}

/**
 * Snaps the angle of vector (dx, dy) to the nearest multiple of [stepDeg] degrees,
 * preserving the vector's length. Used for shape tools so lines/rects/ellipses
 * align to 15° increments.
 */
fun snapAngle(dx: Float, dy: Float, stepDeg: Float): Pair<Float, Float> {
    if (stepDeg <= 0f) return dx to dy
    val len = hypot(dx, dy)
    if (len == 0f) return 0f to 0f
    val angle = kotlin.math.atan2(dy, dx)
    val step = Math.toRadians(stepDeg.toDouble())
    val snapped = kotlin.math.round(angle / step) * step
    return (kotlin.math.cos(snapped) * len).toFloat() to (kotlin.math.sin(snapped) * len).toFloat()
}

/**
 * Snaps the end point of a shape drag: first the angle around [start] is snapped
 * to [angleStepDeg] increments, then the result is snapped to the grid.
 */
fun snapShapeEnd(
    startX: Float, startY: Float,
    endX: Float, endY: Float,
    grid: Float,
    angleStepDeg: Float
): Pair<Float, Float> {
    val (adx, ady) = snapAngle(endX - startX, endY - startY, angleStepDeg)
    return snapToGrid(startX + adx, startY + ady, grid)
}
