package com.evodraw.app.model.brush

import com.evodraw.app.model.BrushType
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class BrushStamperTest {

    private fun stroke(
        points: List<StrokePoint>,
        id: Long = 42L,
        color: Long = 0xFF101010L,
        width: Float = 10f
    ) = DrawStroke(
        id = id,
        points = points,
        colorArgb = color,
        strokeWidth = width,
        alpha = 1f,
        brushType = BrushType.PEN
    )

    private fun line(from: Float = 0f, to: Float = 100f, steps: Int = 100, pressure: Float = 1f) =
        (0..steps).map { i ->
            val t = i.toFloat() / steps
            StrokePoint(from + (to - from) * t, 0f, pressure)
        }

    @Test
    fun spacingDeterminesStampCount() {
        val spec = BrushSpec(id = "t", name = "t", path = PathSpec(spacing = 0.2f))
        val stamps = BrushStamper.plan(stroke(line()), spec)

        // 100 px at 2 px spacing, plus the initial tap
        assertTrue("got ${stamps.size}", stamps.size in 49..53)
    }

    @Test
    fun planningIsDeterministic() {
        val spec = BrushSpec(
            id = "t",
            name = "t",
            path = PathSpec(spacing = 0.3f, scatterRadius = 0.5f, scatterCount = 3),
            color = ColorSpec(hueJitter = 0.4f)
        )
        val first = BrushStamper.plan(stroke(line()), spec)
        val second = BrushStamper.plan(stroke(line()), spec)

        assertEquals(first, second)
    }

    @Test
    fun strokeSeedChangesRandomStamps() {
        val spec = BrushSpec(id = "t", name = "t", path = PathSpec(scatterRadius = 1f, scatterCount = 2))
        val a = BrushStamper.plan(stroke(line(), id = 1L), spec)
        val b = BrushStamper.plan(stroke(line(), id = 2L), spec)

        assertEquals(a.size, b.size)
        assertTrue("different seeds must scatter differently", a.first() != b.first())
    }

    @Test
    fun pressureCurveShrinksLowPressureStamps() {
        val spec = BrushSpec(
            id = "t",
            name = "t",
            dynamics = DynamicsSpec(size = DynamicSpec(base = 1f, pressure = Curve(listOf(0.2f, 1f))))
        )
        val light = BrushStamper.plan(stroke(line(pressure = 0.1f)), spec)
        val heavy = BrushStamper.plan(stroke(line(pressure = 1f)), spec)

        assertTrue(light.first().scale < heavy.first().scale)
    }

    @Test
    fun taperFadesTheEnds() {
        val spec = BrushSpec(id = "t", name = "t", path = PathSpec(taperIn = 0.3f, taperOut = 0.3f))
        val stamps = BrushStamper.plan(stroke(line()), spec)

        val middle = stamps[stamps.size / 2].scale
        assertTrue("taper-in expected", stamps.first().scale < middle)
        assertTrue("taper-out expected", stamps.last().scale < middle)
    }

    @Test
    fun stampCountIsCapped() {
        val spec = BrushSpec(id = "t", name = "t", path = PathSpec(spacing = 0.02f))
        val stamps = BrushStamper.plan(stroke(line()), spec, maxStamps = 50)

        assertTrue("got ${stamps.size}", stamps.size <= 50)
    }

    @Test
    fun scatterStaysWithinItsRadius() {
        val spec = BrushSpec(
            id = "t",
            name = "t",
            path = PathSpec(spacing = 0.5f, scatterRadius = 1f, scatterCount = 4)
        )
        val stamps = BrushStamper.plan(stroke(line(), width = 10f), spec)

        // Straight path along y = 0, radius = 1 x width = 10 px
        for (stamp in stamps) {
            assertTrue("stamp ${stamp.x},${stamp.y} escaped the scatter radius", hypot(stamp.y, 0f) <= 10.5f)
        }
    }

    @Test
    fun flowAndTipAlphaScaleStampAlpha() {
        val spec = BrushSpec(
            id = "t",
            name = "t",
            tip = TipSpec(alpha = 0.5f),
            composite = CompositeSpec(flow = 0.5f)
        )
        val stamps = BrushStamper.plan(stroke(line()), spec)

        assertEquals(0.25f, stamps.first().alpha, 0.001f)
    }

    @Test
    fun gradientReachesTheEndColour() {
        val spec = BrushSpec(id = "t", name = "t", color = ColorSpec(gradientEndArgb = 0xFFFFFFFFL))
        val stamps = BrushStamper.plan(stroke(line(), color = 0xFF000000L), spec)

        val last = stamps.last().colorArgb
        assertTrue("last stamp should be near white: ${last.toString(16)}", (last and 0xFF) >= 230)
        assertEquals(0L, stamps.first().colorArgb and 0xFF)
    }

    @Test
    fun singlePointStrokeStillDabsOnce() {
        val spec = BrushSpec(id = "t", name = "t")
        val stamps = BrushStamper.plan(stroke(listOf(StrokePoint(5f, 5f))), spec)

        assertEquals(1, stamps.size)
        assertEquals(5f, stamps.first().x, 0.001f)
    }

    @Test
    fun incrementalAppendMatchesBulkPrefix() {
        val spec = BrushSpec(id = "t", name = "t", path = PathSpec(spacing = 0.4f))
        val points = line()
        val bulk = BrushStamper.plan(stroke(points), spec)

        val live = BrushStamper(spec, 42L, 0xFF101010L, 10f)
        val incremental = ArrayList<Stamp>()
        val lastIndex = points.size - 1
        for ((i, point) in points.withIndex()) {
            incremental += live.addPoint(point, i.toFloat() / lastIndex)
        }

        // The committed plan differs only by the end-anchored taper (none configured here)
        assertEquals(bulk.size, incremental.size)
        assertEquals(bulk.first(), incremental.first())
        assertEquals(bulk.last(), incremental.last())
    }

    @Test
    fun spacingHelperKeepsLongStrokesUnderBudget() {
        val spacing = BrushStamper.spacingFor(line(), strokeWidth = 10f, maxStamps = 100)

        assertEquals(0.1f, spacing, 0.001f)
    }

    @Test
    fun jitterStaysInsideOneHueWheelTurn() {
        val rng = Random(7)
        val jittered = BrushStamper.jitterColor(0xFF3366CCL, 1f, 0f, 0f, rng)

        assertEquals(0xFFL, jittered shr 24)
    }
}
