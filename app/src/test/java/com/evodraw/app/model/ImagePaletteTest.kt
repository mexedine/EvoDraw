package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImagePaletteTest {

    private fun pixels(vararg colors: Int, repeat: Int = 1): IntArray {
        val list = ArrayList<Int>()
        repeat(repeat) { colors.forEach { list.add(it) } }
        return list.toIntArray()
    }

    @Test
    fun dominantColoursComeBackInFrequencyOrder() {
        val list = ArrayList<Int>()
        repeat(60) { list.add(0xFFFF0000.toInt()) }
        repeat(30) { list.add(0xFF00FF00.toInt()) }
        repeat(10) { list.add(0xFF0000FF.toInt()) }
        val palette = ImagePalette.extract(list.toIntArray(), maxColors = 3)
        assertEquals(3, palette.size)
        assertEquals(0xFFFF0000L, palette[0])
        assertEquals(0xFF00FF00L, palette[1])
        assertEquals(0xFF0000FFL, palette[2])
    }

    @Test
    fun nearDuplicatesAreCollapsed() {
        val argb = IntArray(200) { index -> if (index % 2 == 0) 0xFF808080.toInt() else 0xFF828282.toInt() }
        val palette = ImagePalette.extract(argb, maxColors = 8, minSeparation = 30)
        assertEquals(1, palette.size)
    }

    @Test
    fun transparentPixelsAreIgnored() {
        val argb = pixels(0x00FF0000, 0x10FFFFFF) + pixels(0xFF123456.toInt(), repeat = 5)
        val palette = ImagePalette.extract(argb, maxColors = 4)
        assertEquals(listOf(0xFF123456L), palette)
    }

    @Test
    fun emptyInputYieldsAnEmptyPalette() {
        assertTrue(ImagePalette.extract(IntArray(0)).isEmpty())
    }

    @Test
    fun sharesSumToOne() {
        val swatches = ImagePalette.extractSwatches(
            IntArray(40) { if (it < 30) 0xFFFF0000.toInt() else 0xFF00FF00.toInt() }, maxColors = 2
        )
        val shares = ImagePalette.shares(swatches)
        assertEquals(1f, shares.sum(), 0.001f)
        assertEquals(0.75f, shares[0], 0.01f)
    }

    @Test
    fun maxColoursIsRespected() {
        val colors = listOf(
            0xFFFF0000, 0xFF00FF00, 0xFF0000FF, 0xFFFFFF00, 0xFF00FFFF,
            0xFFFF00FF, 0xFF101010, 0xFFF0F0F0, 0xFF804000, 0xFF408000
        )
        val argb = IntArray(colors.size * 10) { i -> colors[i % colors.size].toInt() }
        assertEquals(5, ImagePalette.extract(argb, maxColors = 5).size)
    }
}
