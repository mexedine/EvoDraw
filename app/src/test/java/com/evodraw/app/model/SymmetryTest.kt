package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

class SymmetryTest {

    private fun stroke(points: List<Pair<Float, Float>>) = DrawStroke(
        id = 1L,
        points = points.map { StrokePoint(it.first, it.second) },
        colorArgb = 0xFF000000L, strokeWidth = 10f, alpha = 1f, brushType = BrushType.PEN
    )

    @Test
    fun noneModeReturnsOriginalOnly() {
        val s = stroke(listOf(10f to 20f))
        val variants = symmetricStrokeVariants(s, SymmetryMode.NONE, 500f, 500f)
        assertEquals(1, variants.size)
        assertEquals(10f, variants[0].points[0].x, 0.001f)
    }

    @Test
    fun mirrorHReflectsAcrossVerticalCenterAxis() {
        val s = stroke(listOf(100f to 200f))
        val variants = symmetricStrokeVariants(s, SymmetryMode.MIRROR_H, 500f, 900f, idAllocator = { 99L })
        assertEquals(2, variants.size)
        assertEquals(100f, variants[0].points[0].x, 0.001f)
        assertEquals(900f, variants[1].points[0].x, 0.001f) // 2*500 - 100
        assertEquals(200f, variants[1].points[0].y, 0.001f) // y unchanged
        assertEquals(99L, variants[1].id)
        assertEquals(1L, variants[0].id) // original keeps its id
    }

    @Test
    fun mirrorVReflectsAcrossHorizontalCenterAxis() {
        val s = stroke(listOf(100f to 200f))
        val variants = symmetricStrokeVariants(s, SymmetryMode.MIRROR_V, 500f, 900f)
        assertEquals(2, variants.size)
        assertEquals(1600f, variants[1].points[0].y, 0.001f) // 2*900 - 200
        assertEquals(100f, variants[1].points[0].x, 0.001f)
    }

    @Test
    fun quadProducesFourCopies() {
        val s = stroke(listOf(100f to 200f, 300f to 400f))
        val variants = symmetricStrokeVariants(s, SymmetryMode.QUAD, 500f, 900f)
        assertEquals(4, variants.size)
        assertEquals(900f, variants[1].points[0].x, 0.001f)
        assertEquals(1600f, variants[2].points[0].y, 0.001f)
        assertEquals(900f, variants[3].points[0].x, 0.001f)
        assertEquals(1600f, variants[3].points[0].y, 0.001f)
        // all variants keep all points
        assertTrue(variants.all { it.points.size == 2 })
    }

    @Test
    fun radialRotatesAroundCenter() {
        val s = stroke(listOf(600f to 500f)) // 100px right of center (500,500)
        val variants = symmetricStrokeVariants(s, SymmetryMode.RADIAL, 500f, 500f, radialCount = 4)
        assertEquals(4, variants.size)
        val pts = variants.map { it.points[0] }
        // k=1: rotate 90° → (500, 600)
        assertEquals(500f, pts[1].x, 0.01f)
        assertEquals(600f, pts[1].y, 0.01f)
        // k=2: 180° → (400, 500)
        assertEquals(400f, pts[2].x, 0.01f)
        assertEquals(500f, pts[2].y, 0.01f)
        // all variants stay 100px from center
        for (p in pts) {
            val d = kotlin.math.hypot(p.x - 500f, p.y - 500f)
            assertEquals(100f, d, 0.01f)
        }
    }

    @Test
    fun symmetricOffsetsMatchesVariantCount() {
        assertEquals(1, symmetricOffsets(1f, 1f, SymmetryMode.NONE, 0f, 0f).size)
        assertEquals(2, symmetricOffsets(1f, 1f, SymmetryMode.MIRROR_H, 0f, 0f).size)
        assertEquals(4, symmetricOffsets(1f, 1f, SymmetryMode.QUAD, 0f, 0f).size)
        assertEquals(4, symmetricOffsets(1f, 1f, SymmetryMode.RADIAL, 0f, 0f, radialCount = 4).size)
        assertEquals(90.0, Math.toDegrees(PI / 2), 0.001) // sanity
        assertTrue(abs(symmetricOffsets(10f, 0f, SymmetryMode.RADIAL, 0f, 0f, 4)[1].second - 10f) < 0.01f)
    }
}
