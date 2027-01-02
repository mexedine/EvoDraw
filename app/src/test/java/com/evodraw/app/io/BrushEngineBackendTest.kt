package com.evodraw.app.io

import android.graphics.Bitmap
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.Layer
import com.evodraw.app.model.StrokePoint
import com.evodraw.app.model.brush.BrushRegistry
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.brush.TipShape
import com.evodraw.app.model.brush.TipSpec
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class BrushEngineBackendTest {

    private val ctx = RuntimeEnvironment.getApplication()

    private val spec = BrushSpec(
        id = "test.round",
        name = "Round",
        tip = TipSpec(shape = TipShape.CIRCLE, hardness = 1f, size = 1f)
    )

    @After
    fun tearDown() = BrushRegistry.clear()

    private fun stroke(brushId: String?) = DrawStroke(
        id = 11L,
        points = listOf(StrokePoint(8f, 32f), StrokePoint(56f, 32f)),
        colorArgb = 0xFF000000L,
        strokeWidth = 8f,
        alpha = 1f,
        brushType = BrushType.PEN,
        brushId = brushId
    )

    private fun render(stroke: DrawStroke): Bitmap = EvoBitmapRenderer.renderLayerToBitmap(
        ctx,
        Layer(id = 1L, strokes = listOf(stroke)), 64, 64, 64, 64, 64
    )!!

    private fun inkCount(bitmap: Bitmap): Int {
        var count = 0
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                if (bitmap.getPixel(x, y) ushr 24 > 8) count++
            }
        }
        return count
    }

    @Test
    fun registeredBrushPaintsThroughTheStampEngine() {
        BrushRegistry.register(spec)

        val bitmap = render(stroke(spec.id))

        assertTrue("the engine must leave ink", inkCount(bitmap) > 100)
    }

    @Test
    fun unregisteredBrushIdFallsBackToTheFrozenLegacyPath() {
        val legacy = render(stroke(null))
        val unknown = render(stroke("missing.brush"))

        // Same pixels as a brushId-less stroke: an unknown id must not break old documents
        for (y in 0 until legacy.height) {
            for (x in 0 until legacy.width) {
                assertEquals(legacy.getPixel(x, y), unknown.getPixel(x, y))
            }
        }
    }

    @Test
    fun engineStrokesAreDeterministic() {
        BrushRegistry.register(spec.copy(path = spec.path.copy(scatterRadius = 0.4f, scatterCount = 3)))

        val first = render(stroke(spec.id))
        val second = render(stroke(spec.id))

        for (y in 0 until first.height) {
            for (x in 0 until first.width) {
                assertEquals(first.getPixel(x, y), second.getPixel(x, y))
            }
        }
    }

    @Test
    fun svgExportWritesDabsForEngineBrushes() {
        BrushRegistry.register(spec)

        val svg = SvgExporter.exportSvg(
            context = ctx,
            width = 64,
            height = 64,
            layers = listOf(Layer(id = 1L, strokes = listOf(stroke(spec.id)))),
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID
        )

        assertTrue("stamp brushes must export as dab geometry", svg.contains("<ellipse") || svg.contains("<polygon"))

        val legacySvg = SvgExporter.exportSvg(
            context = ctx,
            width = 64,
            height = 64,
            layers = listOf(Layer(id = 1L, strokes = listOf(stroke(null)))),
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID
        )
        assertTrue("legacy strokes must keep their path output", legacySvg.contains("<path"))
    }

    @Test
    fun projectRoundTripKeepsBrushSnapshotsAndIds() {
        BrushRegistry.register(spec)
        val project = com.evodraw.app.model.EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID,
            layers = listOf(Layer(id = 1L, strokes = listOf(stroke(spec.id)))),
            canvasWidth = 64,
            canvasHeight = 64,
            brushes = listOf(spec)
        )

        val json = EvoProjectSerializer.serialize(project)
        val parsed = EvoProjectSerializer.deserialize(json).getOrThrow()

        // v6 added the reference-image placement (backgroundTransform)
        assertEquals(EvoProjectSerializer.CURRENT_VERSION, 6)
        assertEquals(spec.id, parsed.layers.single().strokes.single().brushId)
        assertEquals(spec.id, parsed.brushes.single().id)

        // A fresh process must be able to render the file without the library
        BrushRegistry.clear()
        EvoProjectSerializer.deserialize(json).getOrThrow()
        assertTrue("loading a project must register its brushes", BrushRegistry.find(spec.id) != null)
    }
}
