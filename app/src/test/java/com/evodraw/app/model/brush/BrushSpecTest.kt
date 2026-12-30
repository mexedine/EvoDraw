package com.evodraw.app.model.brush

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushSpecTest {

    @Test
    fun curveInterpolatesLinearly() {
        val curve = Curve(listOf(0f, 0.5f, 1f))

        assertEquals(0f, curve.at(0f), 0.001f)
        assertEquals(0.5f, curve.at(0.5f), 0.001f)
        assertEquals(0.75f, curve.at(0.75f), 0.001f)
        assertEquals(1f, curve.at(2f), 0.001f)
        assertEquals(0f, curve.at(-1f), 0.001f)
    }

    @Test
    fun curveSanitizeClampsAndResizes() {
        val single = Curve(listOf(2f)).sanitized()
        assertEquals(listOf(1f, 1f), single.values)

        val tooMany = Curve((0 until 20).map { it / 19f }).sanitized()
        assertEquals(Curve.MAX_POINTS, tooMany.values.size)

        val clamped = Curve(listOf(-1f, 3f)).sanitized()
        assertEquals(listOf(0f, 1f), clamped.values)
    }

    @Test
    fun dynamicCombinesPressureVelocityAndRandom() {
        val dynamic = DynamicSpec(
            base = 1f,
            pressure = Curve(listOf(0.5f, 1f)),
            velocity = Curve(listOf(1f, 0.5f))
        )

        assertEquals(1f, dynamic.evaluate(pressure = 1f, velocity01 = 0f, random01 = 0.5f), 0.001f)
        assertEquals(0.25f, dynamic.evaluate(pressure = 0f, velocity01 = 1f, random01 = 0.5f), 0.001f)
    }

    @Test
    fun randomJitterStaysSymmetricAroundTheBase() {
        val dynamic = DynamicSpec(base = 1f, random = 0.5f)

        assertEquals(0.5f, dynamic.evaluate(1f, 0f, random01 = 0f), 0.001f)
        assertEquals(1.5f, dynamic.evaluate(1f, 0f, random01 = 1f), 0.001f)
    }

    @Test
    fun sanitizeClampsOutOfRangeSpecs() {
        val spec = BrushSpec(
            id = "  ",
            name = "x".repeat(80),
            tags = List(20) { "tag$it" } + "",
            tip = TipSpec(size = 100f, aspect = 0f, angleDeg = -90f, polygonSides = 99),
            path = PathSpec(spacing = 0f, scatterCount = 99, taperIn = 5f),
            composite = CompositeSpec(flow = 0f)
        ).sanitized()

        assertEquals("brush.unnamed", spec.id)
        assertEquals(BrushSpec.MAX_NAME_LENGTH, spec.name.length)
        assertEquals(BrushSpec.MAX_TAGS, spec.tags.size)
        assertEquals(8f, spec.tip.size, 0.001f)
        assertEquals(0.05f, spec.tip.aspect, 0.001f)
        assertEquals(270f, spec.tip.angleDeg, 0.001f)
        assertEquals(12, spec.tip.polygonSides)
        assertEquals(0.02f, spec.path.spacing, 0.001f)
        assertEquals(12, spec.path.scatterCount)
        assertEquals(0.9f, spec.path.taperIn, 0.001f)
        assertEquals(0.01f, spec.composite.flow, 0.001f)
    }

    @Test
    fun sanitizeIsIdempotent() {
        val spec = BrushSpec(id = "a", name = "A", tip = TipSpec(size = 2f)).sanitized()

        assertEquals(spec, spec.sanitized())
    }

    @Test
    fun blankNameFallsBack() {
        assertEquals("Untitled brush", BrushSpec(id = "a", name = "   ").sanitized().name)
    }

    @Test
    fun tagsAreTrimmedDedupedAndDroppedWhenBlank() {
        val spec = BrushSpec(id = "a", name = "A", tags = listOf(" ink ", "ink", "", "  ")).sanitized()

        assertEquals(listOf("ink"), spec.tags)
    }

    @Test
    fun penFallbackIsValid() {
        assertTrue(BrushSpec.PEN_FALLBACK.sanitized() == BrushSpec.PEN_FALLBACK)
    }
}
