package com.evodraw.app.model

import kotlin.math.cos
import kotlin.math.sin

/** Symmetry drawing modes — the stroke is mirrored/rotated around the document center. */
enum class SymmetryMode {
    NONE,
    MIRROR_H,   // mirror across the vertical center axis
    MIRROR_V,   // mirror across the horizontal center axis
    QUAD,       // both mirrors (4 copies)
    RADIAL      // 4-fold rotation around the center
}

const val RADIAL_SYMMETRY_COUNT = 4

/**
 * All point positions for a stroke drawn at (x, y) under [mode], centered at
 * (centerX, centerY). NONE returns just the original point.
 */
fun symmetricOffsets(
    x: Float,
    y: Float,
    mode: SymmetryMode,
    centerX: Float,
    centerY: Float,
    radialCount: Int = RADIAL_SYMMETRY_COUNT
): List<Pair<Float, Float>> = when (mode) {
    SymmetryMode.NONE -> listOf(x to y)
    SymmetryMode.MIRROR_H -> listOf(x to y, (2 * centerX - x) to y)
    SymmetryMode.MIRROR_V -> listOf(x to y, x to (2 * centerY - y))
    SymmetryMode.QUAD -> listOf(
        x to y,
        (2 * centerX - x) to y,
        x to (2 * centerY - y),
        (2 * centerX - x) to (2 * centerY - y)
    )
    SymmetryMode.RADIAL -> {
        val n = radialCount.coerceAtLeast(2)
        List(n) { k ->
            if (k == 0) {
                x to y
            } else {
                val angle = 2.0 * kotlin.math.PI * k / n
                val dx = x - centerX
                val dy = y - centerY
                val rx = dx * cos(angle) - dy * sin(angle)
                val ry = dx * sin(angle) + dy * cos(angle)
                (centerX + rx).toFloat() to (centerY + ry).toFloat()
            }
        }
    }
}

/**
 * All stroke variants produced by [mode] around (centerX, centerY). The first variant
 * is the original stroke; further variants get fresh ids via [idAllocator] (null keeps
 * the same id — used for live preview rendering where ids don't matter).
 */
fun symmetricStrokeVariants(
    stroke: DrawStroke,
    mode: SymmetryMode,
    centerX: Float,
    centerY: Float,
    radialCount: Int = RADIAL_SYMMETRY_COUNT,
    idAllocator: (() -> Long)? = null
): List<DrawStroke> {
    if (mode == SymmetryMode.NONE) return listOf(stroke)
    // Transform all points at once: variant k maps each point through offset k relative
    // to the point's own position is wrong for rotation — compute per-point instead.
    return when (mode) {
        SymmetryMode.NONE -> listOf(stroke)
        SymmetryMode.MIRROR_H -> listOf(
            stroke,
            stroke.withPoints { p -> p.copy(x = 2 * centerX - p.x) }
        )
        SymmetryMode.MIRROR_V -> listOf(
            stroke,
            stroke.withPoints { p -> p.copy(y = 2 * centerY - p.y) }
        )
        SymmetryMode.QUAD -> listOf(
            stroke,
            stroke.withPoints { p -> p.copy(x = 2 * centerX - p.x) },
            stroke.withPoints { p -> p.copy(y = 2 * centerY - p.y) },
            stroke.withPoints { p -> p.copy(x = 2 * centerX - p.x, y = 2 * centerY - p.y) }
        )
        SymmetryMode.RADIAL -> {
            val n = radialCount.coerceAtLeast(2)
            List(n) { k ->
                if (k == 0) stroke else stroke.withPoints { p ->
                    val angle = 2.0 * kotlin.math.PI * k / n
                    val dx = p.x - centerX
                    val dy = p.y - centerY
                    p.copy(
                        x = (centerX + dx * cos(angle) - dy * sin(angle)).toFloat(),
                        y = (centerY + dx * sin(angle) + dy * cos(angle)).toFloat()
                    )
                }
            }
        }
    }.mapIndexed { i, s -> if (i == 0 || idAllocator == null) s else s.copy(id = idAllocator()) }
}

private fun DrawStroke.withPoints(transform: (StrokePoint) -> StrokePoint): DrawStroke =
    copy(points = points.map(transform))
