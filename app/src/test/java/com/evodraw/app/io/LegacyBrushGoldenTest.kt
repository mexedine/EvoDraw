package com.evodraw.app.io

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.Layer
import com.evodraw.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs
import kotlin.math.sin

/**
 * Freezes today's brush appearance before the stamp engine lands. The legacy `when (brushType)`
 * path must keep producing these pixels for every v1-v4 file, so any drift fails here.
 *
 * Regenerate with `EVODRAW_UPDATE_GOLDENS=1 ./gradlew testDebugUnitTest --tests '*LegacyBrushGoldenTest*'`
 * and review the resulting PNGs by eye before committing them.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class LegacyBrushGoldenTest {

    private val ctx = RuntimeEnvironment.getApplication()

    private val size = 192
    private val tolerance = 6

    @Test
    fun everyLegacyBrushMatchesItsGolden() {
        // The PNGs are optional: without them this still proves the legacy path is stable and
        // deterministic, and the run reports as skipped instead of failing.
        var compared = 0
        for (brush in BrushType.entries) {
            val rendered = render(brush)
            assertMatchesRerender(brush, rendered)
            if (System.getenv("EVODRAW_UPDATE_GOLDENS") == "1") {
                writeGolden(brush.name, rendered)
                continue
            }
            val golden = readGolden(brush.name) ?: continue
            compared++
            assertSameAppearance(brush.name, golden, rendered, expectInk = brush != BrushType.ERASER)
        }
        assumeTrue("no golden PNGs on the test classpath; image comparison skipped", compared > 0)
    }

    /** Stamps are seeded, so a second render of the same stroke must be pixel-identical. */
    private fun assertMatchesRerender(brush: BrushType, first: Bitmap) {
        val second = render(brush)
        var maxDiff = 0
        for (y in 0 until first.height) {
            for (x in 0 until first.width) {
                val a = first.getPixel(x, y)
                val b = second.getPixel(x, y)
                for (shift in intArrayOf(0, 8, 16, 24)) {
                    val d = abs((a shr shift and 0xFF) - (b shr shift and 0xFF))
                    if (d > maxDiff) maxDiff = d
                }
            }
        }
        assertEquals("$brush: rendering is not deterministic (max diff $maxDiff)", 0, maxDiff)
    }

    private fun render(brush: BrushType): Bitmap {
        val stroke = DrawStroke(
            id = 7L,
            points = fixturePoints(),
            colorArgb = 0xFF1E3A8AL,
            strokeWidth = 14f,
            alpha = 0.9f,
            brushType = brush,
            spraySeed = 1234
        )
        val layer = Layer(id = 1L, strokes = listOf(stroke))
        return EvoBitmapRenderer.renderLayerToBitmap(
        ctx,layer, size, size, size, size, maxEdge = size)
            ?: error("renderer returned null for $brush")
    }

    /** An S-curve with varying pressure, so pressure-sensitive brushes exercise their path. */
    private fun fixturePoints(): List<StrokePoint> = buildList {
        val steps = 40
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            add(
                StrokePoint(
                    x = 24f + t * (size - 48f),
                    y = size / 2f + sin(t * 3f * Math.PI.toFloat()) * (size / 5f),
                    pressure = 0.25f + 0.7f * sin(t * Math.PI.toFloat())
                )
            )
        }
    }

    private fun assertSameAppearance(
        name: String,
        expected: Bitmap,
        actual: Bitmap,
        expectInk: Boolean
    ) {
        assertTrue("$name: size changed", expected.width == actual.width && expected.height == actual.height)
        var maxDiff = 0
        var totalDiff = 0L
        var opaquePixels = 0
        for (y in 0 until expected.height) {
            for (x in 0 until expected.width) {
                val a = expected.getPixel(x, y)
                val b = actual.getPixel(x, y)
                if (a ushr 24 != 0) opaquePixels++
                for (shift in intArrayOf(0, 8, 16, 24)) {
                    val d = abs((a shr shift and 0xFF) - (b shr shift and 0xFF))
                    if (d > maxDiff) maxDiff = d
                    totalDiff += d
                }
            }
        }
        // The eraser only clears, so its layer bitmap is expected to stay empty
        if (expectInk) assertTrue("$name: nothing rendered", opaquePixels > 0)
        assertTrue("$name: max channel diff $maxDiff exceeds $tolerance", maxDiff <= tolerance)
        val pixels = expected.width.toLong() * expected.height
        val mean = totalDiff.toDouble() / (pixels * 4)
        assertTrue("$name: mean channel diff $mean too high", mean <= 1.5)
    }

    private fun readGolden(name: String): Bitmap? {
        val stream = javaClass.getResourceAsStream("/goldens/legacy_$name.png") ?: return null
        return stream.use { BitmapFactory.decodeStream(it) }
    }

    private fun writeGolden(name: String, bitmap: Bitmap) {
        val dir = File("src/test/resources/goldens").apply { mkdirs() }
        File(dir, "legacy_$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
