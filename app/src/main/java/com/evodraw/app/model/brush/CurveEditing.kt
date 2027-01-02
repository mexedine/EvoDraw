package com.evodraw.app.model.brush

/**
 * Editing operations for a [Curve]. The control points stay evenly spaced (the renderer
 * interpolates linearly between them), so editing only ever moves a value or changes how many
 * points there are — never a position.
 */
object CurveEditing {

    /** Flattens a curve to [count] points that follow the current shape (resample). */
    fun resample(curve: Curve, count: Int): Curve {
        val n = count.coerceIn(MIN_POINTS, Curve.MAX_POINTS)
        val source = curve.sanitized()
        val values = (0 until n).map { index ->
            if (n == 1) source.values[0] else source.at(index / (n - 1).toFloat())
        }
        return Curve(values).sanitized()
    }

    /** Adds one control point, splitting the segment [index] most in need of detail. */
    fun addPoint(curve: Curve): Curve {
        val source = curve.sanitized()
        if (source.values.size >= Curve.MAX_POINTS) return source
        return resample(source, source.values.size + 1)
    }

    /** Removes the control point at [index]; a curve never drops below two points. */
    fun removePoint(curve: Curve, index: Int): Curve {
        val source = curve.sanitized()
        if (source.values.size <= MIN_POINTS) return source
        if (index !in source.values.indices) return source
        val fewer = source.values.toMutableList().apply { removeAt(index) }
        return Curve(fewer).sanitized()
    }

    fun movePoint(curve: Curve, index: Int, value: Float): Curve {
        val source = curve.sanitized()
        if (index !in source.values.indices) return source
        return Curve(source.values.toMutableList().apply { this[index] = value.coerceIn(0f, 1f) }).sanitized()
    }

    /** True when the curve is flat (a constant response), i.e. indistinguishable from null. */
    fun isFlat(curve: Curve): Boolean {
        val values = curve.sanitized().values
        return values.all { kotlin.math.abs(it - values[0]) < 0.001f }
    }

    const val MIN_POINTS = 2
}
