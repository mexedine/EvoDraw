package com.evodraw.app.io

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.OutputStream
import kotlin.math.roundToInt

/**
 * Pure-Kotlin layered Photoshop (PSD) writer, 8-bit RGB + alpha per layer, RLE (PackBits)
 * compressed. No Android dependencies, so it is unit-testable on the JVM.
 *
 * File layout (Adobe PSD spec, version 1):
 *  - header (8BPS, 3 channels RGB, 8-bit, RGB color mode)
 *  - empty color mode data and image resources sections
 *  - layer and mask information: layer records (+ alpha channel per layer) then channel data
 *  - merged (composite) image data, RGB only
 *
 * Every layer is written at full canvas bounds, so each layer's pixels line up with the
 * composite. Layer pixels are ARGB, NOT premultiplied.
 */
object EvoPsdWriter {

    /** Largest side PSD (version 1) supports. */
    const val MAX_SIDE = 30000

    /** A single layer as the writer sees it. [pixels] is called once and may allocate lazily. */
    class LayerSource(
        val name: String,
        val visible: Boolean,
        val opacity: Float,
        val blend: PsdBlend,
        val pixels: () -> IntArray
    )

    /** PSD blend keys (4 ASCII chars). */
    enum class PsdBlend(val key: String) {
        NORMAL("norm"),
        MULTIPLY("mul "),
        SCREEN("scrn"),
        ADD("lddg"),
        DARKEN("dark"),
        LIGHTEN("lite")
    }

    fun write(
        out: OutputStream,
        width: Int,
        height: Int,
        composite: IntArray,
        layers: List<LayerSource>
    ) {
        require(width in 1..MAX_SIDE && height in 1..MAX_SIDE) { "PSD size out of range: ${width}x$height" }
        require(composite.size == width * height) { "composite size mismatch" }

        val dos = DataOutputStream(out)

        // Header
        dos.write("8BPS".toByteArray(Charsets.US_ASCII))
        dos.writeShort(1)
        dos.write(ByteArray(6))
        dos.writeShort(3)
        dos.writeInt(height)
        dos.writeInt(width)
        dos.writeShort(8)
        dos.writeShort(3) // RGB
        dos.writeInt(0) // color mode data
        dos.writeInt(0) // image resources

        // Layer and mask information
        val info = ByteArrayOutputStream()
        val infoOut = DataOutputStream(info)
        val channelData = ByteArrayOutputStream()
        infoOut.writeShort(layers.size)
        for (layer in layers) {
            val argb = layer.pixels()
            require(argb.size == width * height) { "layer '${layer.name}' size mismatch" }
            // Channel order in the file: R, G, B, then alpha (id -1)
            val planes = arrayOf(
                encodePlane(argb, width, height, 0),
                encodePlane(argb, width, height, 1),
                encodePlane(argb, width, height, 2),
                encodePlane(argb, width, height, 3)
            )
            val channelIds = intArrayOf(0, 1, 2, -1)

            infoOut.writeInt(0) // top
            infoOut.writeInt(0) // left
            infoOut.writeInt(height) // bottom
            infoOut.writeInt(width) // right
            infoOut.writeShort(4)
            for (i in planes.indices) {
                infoOut.writeShort(channelIds[i])
                infoOut.writeInt(planes[i].size)
            }
            infoOut.write("8BIM".toByteArray(Charsets.US_ASCII))
            infoOut.write(layer.blend.key.toByteArray(Charsets.US_ASCII))
            infoOut.writeByte((layer.opacity.coerceIn(0f, 1f) * 255f).roundToInt())
            infoOut.writeByte(0) // clipping: base
            infoOut.writeByte(if (layer.visible) 0 else 2) // flags bit 1 = hidden
            infoOut.writeByte(0) // filler

            val extra = ByteArrayOutputStream()
            val extraOut = DataOutputStream(extra)
            extraOut.writeInt(0) // layer mask data
            extraOut.writeInt(0) // blending ranges
            val nameBytes = pascalName(layer.name)
            extraOut.writeByte(nameBytes.size)
            extraOut.write(nameBytes)
            val extraBytes = padTo4(extra.toByteArray())
            infoOut.writeInt(extraBytes.size)
            infoOut.write(extraBytes)

            for (plane in planes) channelData.write(plane)
        }

        val layerSection = ByteArrayOutputStream()
        val sectionOut = DataOutputStream(layerSection)
        sectionOut.writeInt(info.size() + channelData.size())
        sectionOut.write(info.toByteArray())
        sectionOut.write(channelData.toByteArray())
        sectionOut.writeInt(0) // global layer mask info

        dos.writeInt(layerSection.size())
        dos.write(layerSection.toByteArray())

        // Merged image data: RLE, RGB planes (row counts for all channels first, then row data)
        dos.writeShort(1)
        val rows = ArrayList<ByteArray>(height * 3)
        for (ch in 0..2) {
            for (y in 0 until height) rows.add(packRow(composite, y * width, width, ch))
        }
        for (row in rows) dos.writeShort(row.size)
        for (row in rows) dos.write(row)
        dos.flush()
    }

    /** Plane bytes for one channel: compression (1 = RLE), row byte counts, then RLE rows. */
    private fun encodePlane(argb: IntArray, width: Int, height: Int, channel: Int): ByteArray {
        // Channel 3 is alpha. Encode as ARGB shifts: R=16, G=8, B=0, A=24 (see channelValue).
        val rows = ArrayList<ByteArray>(height)
        for (y in 0 until height) rows.add(packRow(argb, y * width, width, channel))
        val bytes = ByteArrayOutputStream()
        val out = DataOutputStream(bytes)
        out.writeShort(1)
        for (row in rows) out.writeShort(row.size)
        for (row in rows) out.write(row)
        out.flush()
        return bytes.toByteArray()
    }

    /** Extracts one channel of a row: 0=R, 1=G, 2=B, 3=A. */
    private fun channelValue(pixel: Int, channel: Int): Int = when (channel) {
        0 -> (pixel shr 16) and 0xFF
        1 -> (pixel shr 8) and 0xFF
        2 -> pixel and 0xFF
        else -> (pixel ushr 24) and 0xFF
    }

    private fun packRow(pixels: IntArray, offset: Int, width: Int, channel: Int): ByteArray {
        val raw = ByteArray(width) { x -> channelValue(pixels[offset + x], channel).toByte() }
        val out = ByteArrayOutputStream(width + width / 64 + 8)
        packBits(raw, out)
        return out.toByteArray()
    }

    /** PackBits RLE (Apple/PSD flavor). Runs of 3+ identical bytes are repeats; the rest literal. */
    internal fun packBits(src: ByteArray, out: ByteArrayOutputStream) {
        val n = src.size
        var i = 0
        while (i < n) {
            var run = 1
            while (i + run < n && src[i + run] == src[i] && run < 128) run++
            if (run >= 3) {
                out.write(257 - run)
                out.write(src[i].toInt())
                i += run
                continue
            }
            var lit = 0
            while (i + lit < n && lit < 128) {
                if (i + lit + 2 < n && src[i + lit] == src[i + lit + 1] && src[i + lit] == src[i + lit + 2]) break
                lit++
            }
            if (lit == 0) lit = 1
            out.write(lit - 1)
            out.write(src, i, lit)
            i += lit
        }
    }

    private fun pascalName(name: String): ByteArray {
        val ascii = name.filter { it.code in 32..126 }.take(31)
        return (ascii.ifEmpty { "Layer" }).toByteArray(Charsets.US_ASCII)
    }

    private fun padTo4(bytes: ByteArray): ByteArray {
        val pad = (4 - bytes.size % 4) % 4
        return if (pad == 0) bytes else bytes + ByteArray(pad)
    }
}
