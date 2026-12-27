package com.evodraw.app.io

import java.io.OutputStream

/**
 * Minimal animated GIF89a encoder — pure JVM (operates on ARGB IntArrays), no Android
 * imports, so it is fully unit-testable. Uses a fixed 256-color global palette with
 * 3-3-2 RGB quantization and standard GIF LZW compression.
 */
object EvoGifEncoder {

    /** Cap on frames per animation so exports stay reasonable in size and time. */
    const val MAX_FRAMES = 48

    /** One frame: 256-color palette indices plus dimensions. */
    data class GifFrame(val indices: ByteArray, val width: Int, val height: Int)

    /** 3-3-2 RGB quantization: 3 bits red, 3 bits green, 2 bits blue → 0..255. */
    fun quantizeIndex(argb: Int): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return ((r shr 5) shl 5) or ((g shr 5) shl 2) or (b shr 6)
    }

    /** Palette entry for a 3-3-2 index, as 0xRRGGBB. */
    fun paletteColor(index: Int): Int {
        val r = ((index shr 5) and 0x7) * 255 / 7
        val g = ((index shr 2) and 0x7) * 255 / 7
        val b = (index and 0x3) * 255 / 3
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    fun encode(
        frames: List<GifFrame>,
        delayCentiseconds: Int,
        loop: Boolean,
        out: OutputStream
    ) {
        require(frames.isNotEmpty()) { "Need at least one frame" }
        val w = frames[0].width
        val h = frames[0].height
        require(frames.all { it.width == w && it.height == h }) { "All frames must share dimensions" }

        // Header + Logical Screen Descriptor (global 256-color table)
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(out, w)
        writeShort(out, h)
        out.write(0xF7) // GCT present, 8-bit color resolution, 256 entries
        out.write(0)    // background color index
        out.write(0)    // aspect ratio
        for (i in 0 until 256) {
            val c = paletteColor(i)
            out.write((c shr 16) and 0xFF)
            out.write((c shr 8) and 0xFF)
            out.write(c and 0xFF)
        }

        if (loop) {
            // NETSCAPE looping extension: loop forever
            out.write(0x21); out.write(0xFF); out.write(0x0B)
            out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
            out.write(0x03); out.write(0x01)
            writeShort(out, 0)
            out.write(0x00)
        }

        for (frame in frames) {
            // Graphic Control Extension: no transparency, disposal = leave in place
            out.write(0x21); out.write(0xF9); out.write(0x04)
            out.write(0x04) // disposal method 1 (do not dispose), no transparent flag
            writeShort(out, delayCentiseconds.coerceIn(2, 65535))
            out.write(0x00) // transparent color index (unused)
            out.write(0x00)

            // Image Descriptor (no local color table)
            out.write(0x2C)
            writeShort(out, 0); writeShort(out, 0)
            writeShort(out, w); writeShort(out, h)
            out.write(0x00)

            // LZW-compressed image data in sub-blocks of ≤ 255 bytes
            out.write(8) // LZW minimum code size
            val bw = BitWriter(out)
            lzwCompress(frame.indices, 8, bw)
            bw.flushSubBlocks()
        }

        out.write(0x3B) // trailer
        out.flush()
    }

    private fun writeShort(out: OutputStream, v: Int) {
        out.write(v and 0xFF)
        out.write((v shr 8) and 0xFF)
    }

    /** LSB-first bit writer that emits GIF sub-blocks (≤255 bytes each) and a 0 terminator. */
    private class BitWriter(private val out: OutputStream) {
        private var accum = 0
        private var nBits = 0
        private val block = ByteArray(255)
        private var blockLen = 0

        fun write(code: Int, size: Int) {
            accum = accum or (code shl nBits)
            nBits += size
            while (nBits >= 8) {
                block[blockLen++] = (accum and 0xFF).toByte()
                accum = accum shr 8
                nBits -= 8
                if (blockLen == 255) flushBlock()
            }
        }

        private fun flushBlock() {
            if (blockLen > 0) {
                out.write(blockLen)
                out.write(block, 0, blockLen)
                blockLen = 0
            }
        }

        fun flushSubBlocks() {
            // pack remaining bits
            if (nBits > 0) {
                block[blockLen++] = (accum and 0xFF).toByte()
                accum = 0
                nBits = 0
            }
            flushBlock()
            out.write(0) // block terminator
        }
    }

    /** Standard GIF LZW compression with clear/EOI codes and 12-bit code width cap. */
    private fun lzwCompress(indices: ByteArray, minCodeSize: Int, bw: BitWriter) {
        val clearCode = 1 shl minCodeSize
        val eoiCode = clearCode + 1
        var codeSize = minCodeSize + 1
        var maxCode = (1 shl codeSize) - 1
        var nextCode = eoiCode + 1
        val dict = HashMap<Long, Int>(4096)

        bw.write(clearCode, codeSize)
        if (indices.isEmpty()) {
            bw.write(eoiCode, codeSize)
            return
        }
        var prefix = indices[0].toInt() and 0xFF
        for (i in 1 until indices.size) {
            val k = indices[i].toInt() and 0xFF
            val key = (prefix.toLong() shl 8) or k.toLong()
            val found = dict[key]
            if (found != null) {
                prefix = found
            } else {
                bw.write(prefix, codeSize)
                if (nextCode < 4096) {
                    dict[key] = nextCode++
                    if (nextCode > maxCode && codeSize < 12) {
                        codeSize++
                        maxCode = (1 shl codeSize) - 1
                    }
                } else {
                    bw.write(clearCode, codeSize)
                    dict.clear()
                    nextCode = eoiCode + 1
                    codeSize = minCodeSize + 1
                    maxCode = (1 shl codeSize) - 1
                }
                prefix = k
            }
        }
        bw.write(prefix, codeSize)
        bw.write(eoiCode, codeSize)
    }
}
