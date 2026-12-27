package com.evodraw.app.model

import kotlin.math.pow

/**
 * Exponential-moving-average smoother for freehand stroke input.
 *
 * [strength] 0 = raw pointer input (no smoothing), up to 0.95 = very heavy smoothing.
 * Pure Kotlin so the behavior is unit-testable on the JVM.
 */
class StrokeSmoother(var strength: Float = 0.5f) {

    private var lastX: Float = Float.NaN
    private var lastY: Float = Float.NaN

    fun reset() {
        lastX = Float.NaN
        lastY = Float.NaN
    }

    /** Feeds one raw pointer sample and returns the smoothed point. */
    fun next(x: Float, y: Float): Pair<Float, Float> {
        if (lastX.isNaN() || lastY.isNaN()) {
            lastX = x
            lastY = y
            return x to y
        }
        val s = strength.coerceIn(0f, 0.95f)
        val nx = lastX + (x - lastX) * (1f - s)
        val ny = lastY + (y - lastY) * (1f - s)
        lastX = nx
        lastY = ny
        return nx to ny
    }
}

/**
 * Applies a pressure response curve to a raw pressure sample: p^exponent.
 * exponent 1 = linear (default), > 1 = lighter mid-tones, < 1 = bolder mid-tones.
 */
fun applyPressureCurve(pressure: Float, exponent: Float): Float {
    val p = pressure.coerceIn(0f, 1f)
    val e = exponent.coerceIn(0.25f, 4f)
    return if (e == 1f) p else p.toDouble().pow(e.toDouble()).toFloat()
}
