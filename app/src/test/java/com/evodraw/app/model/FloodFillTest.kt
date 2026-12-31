package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class FloodFillTest {

    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val red = 0xFFFF0000.toInt()

    private fun grid(w: Int, h: Int, filled: Set<Pair<Int, Int>>, fillColor: Int = white): IntArray {
        val px = IntArray(w * h) { white }
        for ((x, y) in filled) px[y * w + x] = fillColor
        return px
    }

    @Test
    fun floodFillFillsConnectedRegionOnly() {
        // 6x6 white canvas with a black vertical wall at x=3 splitting left/right halves
        val wall = (0 until 6).map { 3 to it }
        val px = grid(6, 6, wall.toSet(), black)
        val mask = FloodFill.floodFillMask(px, 6, 6, sx = 0, sy = 0, fillColor = red, tolerance = 10f)
        // left half (18 pixels) filled, wall and right half untouched
        assertEquals(18, mask.count { it })
        assertTrue(mask[0]) // top-left
        assertTrue(!mask[3]) // wall pixel
        assertTrue(!mask[4 * 6 + 4]) // right half
    }

    @Test
    fun floodFillNoOpsWhenTappedColorAlreadyMatchesFill() {
        val px = grid(4, 4, emptySet(), white)
        val mask = FloodFill.floodFillMask(px, 4, 4, 1, 1, fillColor = white, tolerance = 10f)
        assertEquals(0, mask.count { it })
    }

    @Test
    fun floodFillToleranceBridgesNearColors() {
        val nearWhite = 0xFFF0F0F0.toInt()
        // left half nearWhite, right half pure white; tap on the nearWhite side
        val px = IntArray(4 * 4) { if (it % 4 < 2) nearWhite else white }
        // distance nearWhite<->white = sqrt(3*15^2) ≈ 26: with tolerance 48 the fill crosses over
        val mask = FloodFill.floodFillMask(px, 4, 4, 0, 0, fillColor = red, tolerance = 48f)
        assertEquals(16, mask.count { it })
        // with tolerance 10 only the nearWhite half (distance 0 to the tapped pixel) fills
        val strict = FloodFill.floodFillMask(px, 4, 4, 0, 0, fillColor = red, tolerance = 10f)
        assertEquals(8, strict.count { it })
    }

    @Test
    fun outOfRangeSeedReturnsEmptyMask() {
        val px = IntArray(4) { white }
        assertEquals(0, FloodFill.floodFillMask(px, 2, 2, 99, 99, red, 10f).count { it })
    }

    @Test
    fun outerBoundaryOfFilledSquareIsTheSquarePerimeter() {
        // fill a 3x3 block at (1..3, 1..3) in a 5x5 mask
        val mask = BooleanArray(25)
        for (y in 1..3) for (x in 1..3) mask[y * 5 + x] = true
        val loop = FloodFill.outerBoundary(mask, 5, 5)!!
        // closed loop: last point == first point
        assertEquals(loop.first(), loop.last())
        // perimeter of the 3x3 block = 12 crack edges
        assertEquals(13, loop.size)
        // area of the loop should equal the block area (3x3 = 9)
        assertEquals(9.0, abs(FloodFill.polygonArea(loop.dropLast(1))), 0.001)
        // all corners within the block's crack bounds
        assertTrue(loop.all { it.first in 1..4 && it.second in 1..4 })
    }

    @Test
    fun outerBoundaryOfEmptyMaskIsNull() {
        assertEquals(null, FloodFill.outerBoundary(BooleanArray(25), 5, 5))
    }

    @Test
    fun colorDistanceIsZeroForSameColorAndLargeForOpposite() {
        assertEquals(0f, FloodFill.colorDistance(white, white), 0.001f)
        assertTrue(FloodFill.colorDistance(white, black) > 400f)
    }

    @Test
    fun fillOnLargeCanvasCoversUniformRegionCompletely() {
        val w = 1080
        val h = 1920
        val px = IntArray(w * h) { white }
        val mask = FloodFill.floodFillMask(px, w, h, sx = 540, sy = 960, fillColor = red, tolerance = 10f)
        assertEquals(w * h, mask.count { it })
    }

    @Test
    fun fillOnLargeCanvasRespectsABoundary() {
        val w = 1080
        val h = 1920
        val px = IntArray(w * h) { white }
        // vertical black wall at x = 540
        for (y in 0 until h) px[y * w + 540] = black
        val mask = FloodFill.floodFillMask(px, w, h, sx = 10, sy = 10, fillColor = red, tolerance = 10f)
        // left half only: 540 * 1920
        assertEquals(540 * h, mask.count { it })
        assertTrue(mask[0])
        assertTrue(!mask[541])
    }
}
