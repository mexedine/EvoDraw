package com.evodraw.app.model.brush

import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.StrokePoint
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** One dab of the tip. [scale] multiplies the stroke width; [alpha] excludes the stroke alpha. */
data class Stamp(
    val x: Float,
    val y: Float,
    val scale: Float,
    val angleDeg: Float,
    val alpha: Float,
    val colorArgb: Long,
    val index: Int
)

/**
 * Resamples a stroke into stamps. Deterministic: the same points, spec and stroke id produce
 * the same stamps on every backend and every run, because all randomness comes from
 * [Random] seeded with the stroke id and the stamp index.
 *
 * Live drawing appends points ([addPoint]) and commits replan the whole stroke ([plan]) so
 * taper-out and end-anchored gradients can use the exact length. Both paths emit identical
 * stamps for the same prefix except for those two end-anchored effects.
 */
class BrushStamper(
    rawSpec: BrushSpec,
    private val strokeId: Long,
    private val colorArgb: Long,
    private val strokeWidth: Float,
    private val maxStamps: Int = MAX_STAMPS_PER_STROKE
) {

    private val spec = rawSpec.sanitized()
    private val step: Float
        get() = max(spec.path.minSpacingPx, spec.path.spacing * strokeWidth).coerceAtLeast(0.1f)

    private var last: Sample? = null
    private var carry = 0f
    private var travelled = 0f
    private var index = 0
    private var totalLength: Float? = null

    private data class Sample(val x: Float, val y: Float, val pressure: Float, val pathT: Float)

    /** Appends one source point and returns the stamps it produced (usually zero or one). */
    fun addPoint(point: StrokePoint, pathT: Float = 0f): List<Stamp> {
        val next = Sample(point.x, point.y, point.pressure.coerceIn(0f, 1f), pathT)
        val previous = last
        last = next
        if (previous == null) {
            // A tap still needs a dab, scattered and coloured like any other
            return dab(next, directionDeg = 0f, velocity01 = 0f, carriedAlong = false)
        }
        val out = ArrayList<Stamp>(4)
        walk(previous, next, out)
        return out
    }

    /** Number of stamps emitted so far. */
    val emittedCount: Int get() = index

    private fun walk(from: Sample, to: Sample, out: MutableList<Stamp>) {
        val dx = to.x - from.x
        val dy = to.y - from.y
        val length = hypot(dx, dy)
        if (length <= 0f) return
        val angle = atan2(dy, dx) * 180.0 / PI
        val velocity01 = (length / VELOCITY_REF_PX).coerceIn(0f, 1f)
        var consumed = 0f
        while (carry + (length - consumed) >= step) {
            if (index >= maxStamps) return
            consumed += step - carry
            carry = 0f
            val fraction = consumed / length
            val point = Sample(
                x = from.x + dx * fraction,
                y = from.y + dy * fraction,
                pressure = from.pressure + (to.pressure - from.pressure) * fraction,
                pathT = from.pathT + (to.pathT - from.pathT) * fraction
            )
            travelled += step
            out += dab(point, angle.toFloat(), velocity01, carriedAlong = true)
        }
        carry += length - consumed
        travelled += length - consumed
    }

    private fun dab(
        point: Sample,
        directionDeg: Float,
        velocity01: Float,
        carriedAlong: Boolean
    ): List<Stamp> {
        val rng = Random(seedAt(index))
        val scale = spec.tip.size * sizeFactor(point, velocity01, rng)
        val alpha = alphaFor(point, velocity01, rng)
        val angle = if (spec.path.rotateToStroke) directionDeg + spec.tip.angleDeg else spec.tip.angleDeg
        val baseAngle = (angle + spec.dynamics.angle.evaluate(point.pressure, velocity01, rng.nextFloat())).normalized()
        val colour = colorFor(point.pathT, rng)

        val scatterFactor = spec.dynamics.scatter.evaluate(point.pressure, velocity01, rng.nextFloat())
        val radius = spec.path.scatterRadius * strokeWidth * scatterFactor
        val copies = spec.path.scatterCount
        if (copies <= 1 && radius <= 0f && spec.path.jitterAlongPath <= 0f) {
            return listOf(
                Stamp(point.x, point.y, scale.coerceIn(MIN_SCALE, MAX_SCALE), baseAngle, alpha, colour, index++)
            )
        }
        if (index + copies > maxStamps) return emptyList()
        val out = ArrayList<Stamp>(copies)
        val alongJitter = spec.path.jitterAlongPath * step *
            if (carriedAlong) (rng.nextFloat() * 2f - 1f) else 0f
        val rad = directionDeg * PI.toFloat() / 180f
        val cx = point.x + cos(rad) * alongJitter
        val cy = point.y + sin(rad) * alongJitter
        for (copy in 0 until copies) {
            val distance = if (radius <= 0f) 0f else radius * sqrt(rng.nextFloat())
            val scatterAngle = rng.nextFloat() * 2f * PI.toFloat()
            out += Stamp(
                x = cx + cos(scatterAngle) * distance,
                y = cy + sin(scatterAngle) * distance,
                scale = scale.coerceIn(MIN_SCALE, MAX_SCALE),
                angleDeg = baseAngle,
                alpha = alpha,
                colorArgb = colour,
                index = index++
            )
        }
        return out
    }

    private fun sizeFactor(point: Sample, velocity01: Float, rng: Random): Float {
        val dynamics = spec.dynamics.size.evaluate(point.pressure, velocity01, rng.nextFloat())
        return dynamics * taperFactor(point)
    }

    /**
     * Taper-in is anchored to the start (known while drawing). Taper-out needs the total length,
     * so it only applies to committed strokes, where [totalLength] is known.
     */
    private fun taperFactor(point: Sample): Float {
        var factor = 1f
        val taperInPx = spec.path.taperIn * TAPER_SPAN_STEPS * step
        if (taperInPx > 0f) {
            factor *= clampTaper(travelled / taperInPx)
        }
        val total = totalLength
        val taperOutPx = spec.path.taperOut * TAPER_SPAN_STEPS * step
        if (total != null && taperOutPx > 0f) {
            factor *= clampTaper((total - travelled) / taperOutPx)
        }
        return factor
    }

    private fun clampTaper(value: Float): Float = value.coerceIn(MIN_TAPER, 1f)

    private fun alphaFor(point: Sample, velocity01: Float, rng: Random): Float {
        val flow = spec.dynamics.flow.evaluate(point.pressure, velocity01, rng.nextFloat())
        val opacity = spec.dynamics.opacity.evaluate(point.pressure, velocity01, rng.nextFloat())
        return (spec.composite.flow * spec.tip.alpha * flow * opacity).coerceIn(0f, 1f)
    }

    private fun colorFor(pathT: Float, rng: Random): Long {
        val end = spec.color.gradientEndArgb
        var argb = if (end == null) colorArgb else lerpColor(colorArgb, end, pathT)
        if (spec.color.hueJitter > 0f || spec.color.saturationJitter > 0f || spec.color.valueJitter > 0f) {
            argb = jitterColor(
                argb,
                hueJitter = spec.color.hueJitter,
                saturationJitter = spec.color.saturationJitter,
                valueJitter = spec.color.valueJitter,
                rng = rng
            )
        }
        return argb
    }

    private fun seedAt(stampIndex: Int): Int =
        (strokeId * 1_000_003L + stampIndex * 7919L).toInt()

    companion object {
        const val MAX_STAMPS_PER_STROKE = 4000
        const val VELOCITY_REF_PX = 24f
        private const val MIN_SCALE = 0.01f
        private const val MAX_SCALE = 12f
        private const val MIN_TAPER = 0.04f
        private const val TAPER_SPAN_STEPS = 6f

        /** Plans a committed stroke, including taper-out and end-anchored gradients. */
        fun plan(
            stroke: DrawStroke,
            spec: BrushSpec,
            maxStamps: Int = MAX_STAMPS_PER_STROKE
        ): List<Stamp> {
            val points = stroke.points
            if (points.isEmpty()) return emptyList()
            val stamper = BrushStamper(
                rawSpec = spec,
                strokeId = stroke.id,
                colorArgb = stroke.colorArgb,
                strokeWidth = stroke.strokeWidth,
                maxStamps = maxStamps
            )
            val total = polylineLength(points)
            stamper.totalLength = total
            val out = ArrayList<Stamp>()
            val lastIndex = points.size - 1
            for ((i, point) in points.withIndex()) {
                out += stamper.addPoint(point, if (lastIndex == 0) 0f else i.toFloat() / lastIndex)
            }
            return if (out.size > maxStamps) out.subList(0, maxStamps) else out
        }

        fun polylineLength(points: List<StrokePoint>): Float {
            var total = 0f
            for (i in 1 until points.size) {
                total += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
            }
            return total
        }

        /** Spacing needed to keep a stroke under [maxStamps]. */
        fun spacingFor(points: List<StrokePoint>, strokeWidth: Float, maxStamps: Int): Float {
            val length = polylineLength(points)
            if (length <= 0f || maxStamps <= 0) return 0f
            return length / maxStamps / strokeWidth.coerceAtLeast(0.1f)
        }

        internal fun lerpColor(from: Long, to: Long, t: Float): Long {
            val f = t.coerceIn(0f, 1f)
            fun channel(shift: Int): Long {
                val a = (from shr shift and 0xFF).toFloat()
                val b = (to shr shift and 0xFF).toFloat()
                return (a + (b - a) * f).toLong().coerceIn(0, 255)
            }
            return (channel(24) shl 24) or (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
        }

        internal fun jitterColor(
            argb: Long,
            hueJitter: Float,
            saturationJitter: Float,
            valueJitter: Float,
            rng: Random
        ): Long {
            val alpha = argb shr 24 and 0xFF
            val r = (argb shr 16 and 0xFF) / 255f
            val g = (argb shr 8 and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            val hsv = rgbToHsv(r, g, b)
            val h = (hsv[0] + (rng.nextFloat() * 2f - 1f) * hueJitter * 180f).mod(360f)
            val s = (hsv[1] + (rng.nextFloat() * 2f - 1f) * saturationJitter).coerceIn(0f, 1f)
            val v = (hsv[2] + (rng.nextFloat() * 2f - 1f) * valueJitter).coerceIn(0f, 1f)
            val (nr, ng, nb) = hsvToRgb(h, s, v)
            return (alpha shl 24) or
                ((nr * 255f).toInt().coerceIn(0, 255).toLong() shl 16) or
                ((ng * 255f).toInt().coerceIn(0, 255).toLong() shl 8) or
                (nb * 255f).toInt().coerceIn(0, 255).toLong()
        }

        private fun rgbToHsv(r: Float, g: Float, b: Float): FloatArray {
            val maxV = max(r, max(g, b))
            val minV = min(r, min(g, b))
            val delta = maxV - minV
            val h = when {
                delta == 0f -> 0f
                maxV == r -> 60f * (((g - b) / delta).mod(6f))
                maxV == g -> 60f * (((b - r) / delta) + 2f)
                else -> 60f * (((r - g) / delta) + 4f)
            }
            return floatArrayOf(h, if (maxV == 0f) 0f else delta / maxV, maxV)
        }

        private fun hsvToRgb(h: Float, s: Float, v: Float): Triple<Float, Float, Float> {
            val c = v * s
            val x = c * (1f - kotlin.math.abs((h / 60f).mod(2f) - 1f))
            val m = v - c
            val (r, g, b) = when {
                h < 60f -> Triple(c, x, 0f)
                h < 120f -> Triple(x, c, 0f)
                h < 180f -> Triple(0f, c, x)
                h < 240f -> Triple(0f, x, c)
                h < 300f -> Triple(x, 0f, c)
                else -> Triple(c, 0f, x)
            }
            return Triple(r + m, g + m, b + m)
        }
    }
}

private fun Float.normalized(): Float {
    val wrapped = this % 360f
    return if (wrapped < 0f) wrapped + 360f else wrapped
}
