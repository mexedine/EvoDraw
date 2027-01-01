package com.evodraw.app.io

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class EvoPsdWriterTest {

    /** Decodes PackBits rows back to bytes (inverse of EvoPsdWriter.packBits). */
    private fun unpackBits(encoded: ByteArray, expectedSize: Int): ByteArray {
        val out = ByteArrayOutputStream()
        var i = 0
        while (out.size() < expectedSize) {
            val n = encoded[i++].toInt()
            when {
                n >= 0 -> {
                    out.write(encoded, i, n + 1)
                    i += n + 1
                }
                n == -128 -> Unit
                else -> {
                    val v = encoded[i++]
                    repeat(1 - n) { out.write(v.toInt()) }
                }
            }
        }
        return out.toByteArray()
    }

    private fun write(w: Int, h: Int, composite: IntArray, layers: List<EvoPsdWriter.LayerSource>): ByteArray {
        val out = ByteArrayOutputStream()
        EvoPsdWriter.write(out, w, h, composite, layers)
        return out.toByteArray()
    }

    @Test
    fun packBits_roundTripsRunsAndLiterals() {
        val data = ByteArray(700) { i ->
            when {
                i < 200 -> (i % 7).toByte()          // literals
                i < 400 -> 9.toByte()                 // long run (>128 split)
                else -> if (i % 3 == 0) 1.toByte() else 2.toByte() // mixed
            }
        }
        val out = ByteArrayOutputStream()
        EvoPsdWriter.packBits(data, out)
        assertArrayEquals(data, unpackBits(out.toByteArray(), data.size))
    }

    @Test
    fun header_andLayerRecords_matchDocument() {
        val w = 4
        val h = 3
        val composite = IntArray(w * h) { 0xFF112233.toInt() }
        val red = IntArray(w * h) { 0xFFFF0000.toInt() }
        val blue = IntArray(w * h) { 0x800000FF.toInt() }
        val bytes = write(
            w, h, composite,
            listOf(
                EvoPsdWriter.LayerSource("Bottom", true, 1f, EvoPsdWriter.PsdBlend.NORMAL) { red },
                EvoPsdWriter.LayerSource("Top", false, 0.5f, EvoPsdWriter.PsdBlend.MULTIPLY) { blue }
            )
        )
        val buf = ByteBuffer.wrap(bytes)
        assertEquals("8BPS", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals(1, buf.getShort(4).toInt())
        assertEquals(3, buf.getShort(12).toInt()) // channels
        assertEquals(h, buf.getInt(14))
        assertEquals(w, buf.getInt(18))
        assertEquals(8, buf.getShort(22).toInt()) // depth
        assertEquals(3, buf.getShort(24).toInt()) // RGB

        // Layer section: outer length @34, inner length @38, layer count @42, records @44
        assertEquals(2, buf.getShort(42).toInt())
        assertEquals(h, buf.getInt(52)) // bottom of first record
        assertEquals(w, buf.getInt(56)) // right of first record
        assertEquals(4, buf.getShort(60).toInt()) // channels in first record
        assertEquals("8BIM", String(bytes, 86, 4, Charsets.US_ASCII))
        assertEquals("norm", String(bytes, 90, 4, Charsets.US_ASCII))
        assertEquals(255, bytes[94].toInt() and 0xFF) // opacity 100%
        assertEquals(0, bytes[96].toInt()) // visible
        // Second record starts after the first record's extra data (length @98)
        val extraLen = buf.getInt(98)
        val second = 102 + extraLen
        assertEquals("8BIM", String(bytes, second + 42, 4, Charsets.US_ASCII))
        assertEquals("mul ", String(bytes, second + 46, 4, Charsets.US_ASCII))
        assertEquals(128, bytes[second + 50].toInt() and 0xFF) // 50% opacity
        assertEquals(2, bytes[second + 52].toInt()) // hidden flag
    }

    @Test
    fun compositeImage_decodesToOriginalPixels() {
        val w = 5
        val h = 2
        val composite = IntArray(w * h) { i -> (0xFF000000.toInt()) or ((i * 37) shl 8) or (i * 11) }
        val bytes = write(w, h, composite, emptyList())
        // No layers: layer section is len(0 layers) info; merged data is the last section.
        // Find it by scanning from the end: 2 (compression) + 3*h row counts + rows.
        val rowCounts = 3 * h
        // Parse: compression is the first 2 bytes of the merged section, which ends the file.
        // Locate via known structure: header 26 bytes + 4 (color mode) + 4 (resources)
        // + 4 (layer section len) + layer section body + merged section.
        val layerSectionLen = ByteBuffer.wrap(bytes).getInt(34)
        val mergedStart = 34 + 4 + layerSectionLen
        assertEquals(1, ByteBuffer.wrap(bytes).getShort(mergedStart).toInt())
        val counts = IntArray(rowCounts) { ByteBuffer.wrap(bytes).getShort(mergedStart + 2 + it * 2).toInt() and 0xFFFF }
        var pos = mergedStart + 2 + rowCounts * 2
        val planes = Array(3) { ByteArray(w * h) }
        for (row in 0 until rowCounts) {
            val len = counts[row]
            val decoded = unpackBits(bytes.copyOfRange(pos, pos + len), w)
            pos += len
            val channel = row / h
            val y = row % h
            System.arraycopy(decoded, 0, planes[channel], y * w, w)
        }
        for (i in composite.indices) {
            assertEquals((composite[i] shr 16) and 0xFF, planes[0][i].toInt() and 0xFF)
            assertEquals((composite[i] shr 8) and 0xFF, planes[1][i].toInt() and 0xFF)
            assertEquals(composite[i] and 0xFF, planes[2][i].toInt() and 0xFF)
        }
        assertFalse(bytes.isEmpty())
    }
}
