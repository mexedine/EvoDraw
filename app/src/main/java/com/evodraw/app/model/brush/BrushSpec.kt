package com.evodraw.app.model.brush

import kotlin.math.roundToInt

/**
 * Linear response curve over 2..8 evenly spaced control points. Index 0 is the lowest input
 * (no pressure / slow stroke), the last index the highest.
 */
data class Curve(val values: List<Float> = listOf(0f, 1f)) {

    fun at(t: Float): Float {
        if (values.isEmpty()) return 1f
        if (values.size == 1) return values[0]
        val scaled = t.coerceIn(0f, 1f) * (values.size - 1)
        val index = scaled.toInt().coerceAtMost(values.size - 2)
        val fraction = scaled - index
        return values[index] + (values[index + 1] - values[index]) * fraction
    }

    /** Clamps to 0..1 and to 2..[MAX_POINTS] control points. */
    fun sanitized(): Curve {
        val clamped = values.map { it.coerceIn(0f, 1f) }
        val sized = when {
            clamped.isEmpty() -> listOf(1f, 1f)
            clamped.size == 1 -> listOf(clamped[0], clamped[0])
            clamped.size > MAX_POINTS -> clamped.take(MAX_POINTS)
            else -> clamped
        }
        return Curve(sized)
    }

    companion object {
        const val MAX_POINTS = 8
        val FLAT_ONE = Curve(listOf(1f, 1f))
        val FLAT_ZERO = Curve(listOf(0f, 0f))
    }
}

enum class TipShape { CIRCLE, ELLIPSE, RECT, ROUNDED_RECT, POLYGON, STAR, TEXTURE }

enum class BrushCategory { INK, PENCIL, MARKER, PAINT, AIRBRUSH, CHARCOAL, TEXTURE, FX }

enum class StampBlend { NORMAL, MULTIPLY, SCREEN, ADD, DARKEN, LIGHTEN }

/**
 * Stamp footprint. [size] is a ratio of the stroke width, so the width slider stays the
 * authoritative size and scaled or dual tips never fork that handling.
 */
data class TipSpec(
    val shape: TipShape = TipShape.CIRCLE,
    val size: Float = 1f,
    val aspect: Float = 1f,
    val angleDeg: Float = 0f,
    val roundness: Float = 1f,
    /** 1 = hard edge, 0 = fully feathered. */
    val hardness: Float = 1f,
    val alpha: Float = 1f,
    /** Alpha mask used when [shape] is [TipShape.TEXTURE]; resolved by the backends. */
    val maskId: String? = null,
    val polygonSides: Int = 6,
    val starPoints: Int = 5
) {
    fun sanitized() = copy(
        size = size.coerceIn(0.02f, 8f),
        aspect = aspect.coerceIn(0.05f, 20f),
        angleDeg = angleDeg.normalizedDegrees(),
        roundness = roundness.coerceIn(0f, 1f),
        hardness = hardness.coerceIn(0f, 1f),
        alpha = alpha.coerceIn(0f, 1f),
        polygonSides = polygonSides.coerceIn(3, 12),
        starPoints = starPoints.coerceIn(3, 12)
    )
}

/** How stamps are laid out along the stroke. */
data class PathSpec(
    /** Spacing as a fraction of the stroke width. */
    val spacing: Float = 0.18f,
    val minSpacingPx: Float = 0.75f,
    /** Fraction of the stroke length over which the tip fades in / out. */
    val taperIn: Float = 0f,
    val taperOut: Float = 0f,
    /** Random offset radius as a fraction of the stroke width. */
    val scatterRadius: Float = 0f,
    val scatterCount: Int = 1,
    /** Random displacement along the path, as a fraction of the spacing. */
    val jitterAlongPath: Float = 0f,
    val rotateToStroke: Boolean = true
) {
    fun sanitized() = copy(
        spacing = spacing.coerceIn(0.02f, 4f),
        minSpacingPx = minSpacingPx.coerceIn(0.25f, 32f),
        taperIn = taperIn.coerceIn(0f, 0.9f),
        taperOut = taperOut.coerceIn(0f, 0.9f),
        scatterRadius = scatterRadius.coerceIn(0f, 4f),
        scatterCount = scatterCount.coerceIn(1, 12),
        jitterAlongPath = jitterAlongPath.coerceIn(0f, 1.5f)
    )
}

/**
 * One animated property: [base] scaled by an optional pressure curve, an optional velocity
 * curve and a symmetric random jitter of ±[random] × base.
 */
data class DynamicSpec(
    val base: Float = 1f,
    val pressure: Curve? = null,
    val velocity: Curve? = null,
    val random: Float = 0f
) {
    fun sanitized() = copy(
        base = base.coerceIn(0f, 8f),
        pressure = pressure?.sanitized(),
        velocity = velocity?.sanitized(),
        random = random.coerceIn(0f, 1f)
    )

    /** [velocity01] is the stroke speed normalised to 0..1, [random01] a uniform 0..1 sample. */
    fun evaluate(pressure: Float, velocity01: Float, random01: Float): Float {
        var value = base
        this.pressure?.let { value *= it.at(pressure.coerceIn(0f, 1f)) }
        this.velocity?.let { value *= it.at(velocity01.coerceIn(0f, 1f)) }
        if (random > 0f) value *= 1f + random * (random01 * 2f - 1f)
        return value.coerceAtLeast(0f)
    }
}

data class DynamicsSpec(
    val size: DynamicSpec = DynamicSpec(base = 1f),
    val flow: DynamicSpec = DynamicSpec(base = 1f),
    val opacity: DynamicSpec = DynamicSpec(base = 1f),
    val angle: DynamicSpec = DynamicSpec(base = 0f),
    val scatter: DynamicSpec = DynamicSpec(base = 1f)
) {
    fun sanitized() = copy(
        size = size.sanitized(),
        flow = flow.sanitized(),
        opacity = opacity.sanitized(),
        angle = angle.sanitized(),
        scatter = scatter.sanitized()
    )
}

data class ColorSpec(
    val gradientEndArgb: Long? = null,
    val hueJitter: Float = 0f,
    val saturationJitter: Float = 0f,
    val valueJitter: Float = 0f
) {
    fun sanitized() = copy(
        hueJitter = hueJitter.coerceIn(0f, 1f),
        saturationJitter = saturationJitter.coerceIn(0f, 1f),
        valueJitter = valueJitter.coerceIn(0f, 1f)
    )
}

data class TextureSpec(
    val assetId: String? = null,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val depth: Float = 1f,
    val invert: Boolean = false,
    val jitter: Float = 0f
) {
    fun sanitized() = copy(
        scale = scale.coerceIn(0.05f, 20f),
        rotationDeg = rotationDeg.normalizedDegrees(),
        depth = depth.coerceIn(0f, 1f),
        jitter = jitter.coerceIn(0f, 1f)
    )
}

data class CompositeSpec(
    val blend: StampBlend = StampBlend.NORMAL,
    /** Per-stamp alpha; below 1 the stamps build up where they overlap. */
    val flow: Float = 1f,
    val buildup: Boolean = false
) {
    fun sanitized() = copy(flow = flow.coerceIn(0.01f, 1f))
}

/**
 * The complete, serializable description of a brush. Everything a backend needs to draw a
 * stroke lives here; [sanitized] is the single gate for out-of-range values, whether they come
 * from the maker UI, a project file or an imported `.evobrush`.
 */
data class BrushSpec(
    val id: String,
    val name: String,
    val version: Int = 1,
    val category: BrushCategory = BrushCategory.INK,
    val tags: List<String> = emptyList(),
    val tip: TipSpec = TipSpec(),
    val path: PathSpec = PathSpec(),
    val dynamics: DynamicsSpec = DynamicsSpec(),
    val color: ColorSpec = ColorSpec(),
    val texture: TextureSpec = TextureSpec(),
    val composite: CompositeSpec = CompositeSpec(),
    val eraser: Boolean = false
) {
    fun sanitized() = copy(
        id = id.trim().ifEmpty { "brush.unnamed" },
        name = name.trim().ifEmpty { "Untitled brush" }.take(MAX_NAME_LENGTH),
        version = version.coerceAtLeast(1),
        tags = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(MAX_TAGS),
        tip = tip.sanitized(),
        path = path.sanitized(),
        dynamics = dynamics.sanitized(),
        color = color.sanitized(),
        texture = texture.sanitized(),
        composite = composite.sanitized()
    )

    companion object {
        const val MAX_NAME_LENGTH = 48
        const val MAX_TAGS = 8

        /** Fallback used when a stroke references a brush that cannot be resolved. */
        val PEN_FALLBACK = BrushSpec(id = "builtin.pen", name = "Pen")
    }
}

private fun Float.normalizedDegrees(): Float {
    val wrapped = this % 360f
    return if (wrapped < 0f) wrapped + 360f else wrapped
}

/** Rounds to the nearest degree; keeps serialized specs readable. */
internal fun Float.roundDegrees(): Int = normalizedDegrees().roundToInt() % 360
