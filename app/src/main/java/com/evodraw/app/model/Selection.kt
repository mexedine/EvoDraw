package com.evodraw.app.model

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.max
import kotlin.math.min

/** Interaction mode of the canvas: freehand drawing vs. marquee/move selection. */
enum class DrawMode { DRAW, SELECT, FILL, TEXT, EYEDROPPER }

/** Normalizes two drag corners into a [Bounds] rect. */
fun rectFromPoints(x1: Float, y1: Float, x2: Float, y2: Float): Bounds = Bounds(
    minX = min(x1, x2),
    minY = min(y1, y2),
    maxX = max(x1, x2),
    maxY = max(y1, y2)
)

/** Area of a rect — a drag smaller than this counts as a tap, not a marquee. */
fun Bounds.area(): Float = (maxX - minX) * (maxY - minY)

/** Ids of all strokes whose bounds intersect [rect], across all layers. */
fun selectStrokeIdsInRect(layers: List<Layer>, rect: Bounds): Set<Long> =
    layers
        .flatMap { it.strokes }
        .filter { boundsIntersect(strokeBounds(it), rect) }
        .map { it.id }
        .toSet()

/** Shortest distance from a point to the stroke's polyline. */
fun distanceToStroke(px: Float, py: Float, stroke: DrawStroke): Float {
    val pts = stroke.points
    if (pts.isEmpty()) return Float.MAX_VALUE
    if (pts.size == 1) return hypot(px - pts[0].x, py - pts[0].y)
    var best = Float.MAX_VALUE
    for (i in 1 until pts.size) {
        val d = distanceToSegment(px, py, pts[i - 1].x, pts[i - 1].y, pts[i].x, pts[i].y)
        if (d < best) best = d
    }
    return best
}

/**
 * Topmost stroke near a tap point (later layers render on top, so search reversed).
 * [tolerancePx] is extra slack beyond half the stroke width.
 */
fun strokeAtPoint(layers: List<Layer>, x: Float, y: Float, tolerancePx: Float = 6f): Long? {
    for (layer in layers.asReversed()) {
        if (!layer.visible) continue
        for (stroke in layer.strokes.asReversed()) {
            val tol = tolerancePx + stroke.strokeWidth / 2f
            if (distanceToStroke(x, y, stroke) <= tol) return stroke.id
        }
    }
    return null
}

/**
 * Returns [stroke] scaled by [scale] and rotated by [rotationRad] (radians, screen
 * coordinates: positive = clockwise) around the pivot (cx, cy). The stroke width
 * scales along so the stroke keeps its proportions.
 */
fun transformStroke(stroke: DrawStroke, cx: Float, cy: Float, scale: Float, rotationRad: Float): DrawStroke {
    val cos = cos(rotationRad)
    val sin = sin(rotationRad)
    return stroke.copy(
        points = stroke.points.map { p ->
            val dx = p.x - cx
            val dy = p.y - cy
            p.copy(
                x = cx + (dx * cos - dy * sin) * scale,
                y = cy + (dx * sin + dy * cos) * scale
            )
        },
        strokeWidth = (stroke.strokeWidth * scale).coerceAtLeast(0.5f)
    )
}

/** Returns a copy of [stroke] shifted by (dx, dy); points keep their pressure. */
fun translateStroke(stroke: DrawStroke, dx: Float, dy: Float): DrawStroke =
    stroke.copy(points = stroke.points.map { it.copy(x = it.x + dx, y = it.y + dy) })

/** Union of the bounds of [strokes], or null when empty. */
fun unionBounds(strokes: List<DrawStroke>): Bounds? {
    if (strokes.isEmpty()) return null
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    for (stroke in strokes) {
        val b = strokeBounds(stroke)
        minX = min(minX, b.minX)
        minY = min(minY, b.minY)
        maxX = max(maxX, b.maxX)
        maxY = max(maxY, b.maxY)
    }
    return Bounds(minX, minY, maxX, maxY)
}

/** True when (x, y) lies inside [b] padded by [pad]. */
fun Bounds.containsPadded(x: Float, y: Float, pad: Float): Boolean =
    x >= minX - pad && x <= maxX + pad && y >= minY - pad && y <= maxY + pad
