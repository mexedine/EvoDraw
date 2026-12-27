package com.evodraw.app.io

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class EvoGifEncoderTest {

    private fun frame(w: Int, h: Int, colorIndex: Int): EvoGifEncoder.GifFrame {
        val indices = ByteArray(w * h) { colorIndex.toByte() }
        return EvoGifEncoder.GifFrame(indices, w, h)
    }

    @Test
    fun quantizeIndexUses332Rgb() {
        // pure red 0xFFFF0000 -> r=7,g=0,b=0 -> (7<<5)=224
        assertEquals(224, EvoGifEncoder.quantizeIndex(0xFFFF0000.toInt()))
        // pure green -> (7<<2)=28
        assertEquals(28, EvoGifEncoder.quantizeIndex(0xFF00FF00.toInt()))
        // pure blue -> 3
        assertEquals(3, EvoGifEncoder.quantizeIndex(0xFF0000FF.toInt()))
        // white -> 255
        assertEquals(255, EvoGifEncoder.quantizeIndex(0xFFFFFFFF.toInt()))
        // black -> 0
        assertEquals(0, EvoGifEncoder.quantizeIndex(0xFF000000.toInt()))
    }

    @Test
    fun paletteColorIsOpaqueAndInvertsQuantization() {
        val c = EvoGifEncoder.paletteColor(224) // red slot
        assertEquals(0xFF, (c ushr 24) and 0xFF)
        assertEquals(255, (c shr 16) and 0xFF)
    }

    @Test
    fun encodedGifHasHeaderTrailerLoopAndFrameStructure() {
        val out = ByteArrayOutputStream()
        val frames = listOf(frame(4, 4, 224), frame(4, 4, 56), frame(4, 4, 255))
        EvoGifEncoder.encode(frames, delayCentiseconds = 8, loop = true, out = out)
        val bytes = out.toByteArray()

        // header
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        // logical screen descriptor: 4x4 little-endian
        assertEquals(4, bytes[6].toInt() or (bytes[7].toInt() shl 8))
        assertEquals(4, bytes[8].toInt() or (bytes[9].toInt() shl 8))
        assertEquals(0xF7.toByte(), bytes[10]) // GCT flag + 256 colors
        // trailer
        assertEquals(0x3B.toByte(), bytes[bytes.size - 1])
        // NETSCAPE loop extension present
        val asString = String(bytes, Charsets.US_ASCII)
        assertTrue(asString.contains("NETSCAPE2.0"))
        // at least three image separators (0x2C) — one per frame (compressed data may
        // coincidentally contain 0x2C too, so assert a minimum)
        assertTrue(bytes.count { it == 0x2C.toByte() } >= 3)
        // three GCE blocks (0x21 0xF9)
        var gce = 0
        for (i in 0 until bytes.size - 1) {
            if (bytes[i] == 0x21.toByte() && bytes[i + 1] == 0xF9.toByte()) gce++
        }
        assertTrue(gce >= 3)
        // global color table: 6 (header+LSD) + 3 (bg/aspect) + 768 = 777 bytes before extensions
        assertTrue(bytes.size > 777 + 20)
    }

    @Test
    fun noLoopOmitsNetscapeExtension() {
        val out = ByteArrayOutputStream()
        EvoGifEncoder.encode(listOf(frame(2, 2, 0)), delayCentiseconds = 10, loop = false, out = out)
        assertTrue(!String(out.toByteArray(), Charsets.US_ASCII).contains("NETSCAPE2.0"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyFrameListIsRejected() {
        EvoGifEncoder.encode(emptyList(), 5, true, ByteArrayOutputStream())
    }

    @Test(expected = IllegalArgumentException::class)
    fun mismatchedFrameDimensionsAreRejected() {
        EvoGifEncoder.encode(
            listOf(frame(2, 2, 0), frame(3, 2, 0)),
            5, true, ByteArrayOutputStream()
        )
    }

    @Test
    fun largeFrameCompressesWithoutOverflow() {
        // 64x64 noisy frame exercises LZW dictionary growth and sub-block splitting
        val indices = ByteArray(64 * 64) { (it * 31 % 256).toByte() }
        val out = ByteArrayOutputStream()
        EvoGifEncoder.encode(
            listOf(EvoGifEncoder.GifFrame(indices, 64, 64)),
            delayCentiseconds = 5, loop = true, out = out
        )
        val bytes = out.toByteArray()
        assertEquals("GIF89a", String(bytes, 0, 6, Charsets.US_ASCII))
        assertEquals(0x3B.toByte(), bytes[bytes.size - 1])
    }
}
