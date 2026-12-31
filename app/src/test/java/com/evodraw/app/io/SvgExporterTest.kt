package com.evodraw.app.io

import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.Layer
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import com.evodraw.app.model.BlendMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SvgExporterTest {

    private val ctx = RuntimeEnvironment.getApplication()

    private fun penStroke(id: Long = 1L) = DrawStroke(
        id = id,
        points = listOf(StrokePoint(10f, 20f), StrokePoint(30f, 40f), StrokePoint(50f, 60f)),
        colorArgb = 0xFFEF4444L,
        strokeWidth = 8f,
        alpha = 1f,
        brushType = BrushType.PEN
    )

    @Test
    fun svgHasHeaderBackgroundAndStrokePath() {
        val svg = SvgExporter.exportSvg(
            context = ctx,
            width = 800,
            height = 600,
            layers = listOf(Layer(id = 1L, strokes = listOf(penStroke()))),
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID
        )
        assertTrue(svg.startsWith("<?xml"))
        assertTrue(svg.contains("""<svg xmlns="http://www.w3.org/2000/svg" width="800" height="600" viewBox="0 0 800 600">"""))
        assertTrue(svg.contains("""<rect width="800" height="600" fill="#FFFFFF"/>"""))
        assertTrue(svg.contains("<path d="))
        assertTrue(svg.contains("""stroke="#EF4444"""))
        assertTrue(svg.trim().endsWith("</svg>"))
    }

    @Test
    fun invisibleLayersAreSkippedAndLayerOpacityIsApplied() {
        val svg = SvgExporter.exportSvg(
            context = ctx,
            100, 100,
            layers = listOf(
                Layer(id = 1L, visible = false, strokes = listOf(penStroke(1L))),
                Layer(id = 2L, opacity = 0.5f, strokes = listOf(penStroke(2L)))
            ),
            canvasBackgroundArgb = 0xFF000000L,
            canvasPattern = CanvasPattern.SOLID
        )
        assertTrue(svg.contains("""<g opacity="0.5">"""))
        assertFalse(svg.contains("""<g opacity="1">"""))
        // only one stroke path (the visible layer)
        assertEquals(1, Regex("<path d=").findAll(svg).count())
    }

    @Test
    fun shapeToolsExportAsSvgPrimitives() {
        val rect = DrawStroke(
            id = 1L,
            points = listOf(StrokePoint(0f, 0f), StrokePoint(100f, 50f)),
            colorArgb = 0xFF000000L,
            strokeWidth = 4f,
            alpha = 1f,
            brushType = BrushType.PEN,
            shapeTool = ShapeTool.RECTANGLE
        )
        val svg = SvgExporter.exportSvg(
            context = ctx,
            200, 200,
            listOf(Layer(id = 1L, strokes = listOf(rect))),
            0xFFFFFFFFL,
            CanvasPattern.SOLID
        )
        assertTrue(svg.contains("<rect x=\"0\" y=\"0\" width=\"100\" height=\"50\""))
    }

    @Test
    fun eraserStrokeUsesBackgroundColor() {
        val eraser = DrawStroke(
            id = 1L,
            points = listOf(StrokePoint(5f, 5f), StrokePoint(15f, 15f)),
            colorArgb = 0xFF0000FFL,
            strokeWidth = 10f,
            alpha = 1f,
            brushType = BrushType.ERASER
        )
        val svg = SvgExporter.exportSvg(
            context = ctx,
            100, 100,
            listOf(Layer(id = 1L, strokes = listOf(eraser))),
            0xFF00FF00L,
            CanvasPattern.SOLID
        )
        assertTrue(svg.contains("""stroke="#00FF00"""))
        assertFalse(svg.contains("#0000FF"))
    }

    @Test
    fun gridPatternEmitsPatternDef() {
        val svg = SvgExporter.exportSvg(
            context = ctx,
            100, 100,
            emptyList(),
            0xFFFFFFFFL,
            CanvasPattern.SQUARE_GRID
        )
        assertTrue(svg.contains("<pattern"))
        assertTrue(svg.contains("url(#p)"))
    }

    @Test
    fun gradientStrokeExportsLinearGradientDefAndUrlReference() {
        val grad = DrawStroke(
            id = 7L,
            points = listOf(StrokePoint(10f, 10f), StrokePoint(110f, 60f)),
            colorArgb = 0xFF0000FFL,
            strokeWidth = 6f,
            alpha = 1f,
            brushType = BrushType.GRADIENT,
            gradientColorArgb = 0xFFFF0000L
        )
        val svg = SvgExporter.exportSvg(
            context = ctx,
            width = 200,
            height = 200,
            layers = listOf(Layer(id = 1L, strokes = listOf(grad))),
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID
        )
        assertTrue(svg.contains("<linearGradient id=\"lg7\" gradientUnits=\"userSpaceOnUse\""))
        assertTrue(svg.contains("stroke=\"url(#lg7)\""))
        assertTrue(svg.contains("stop-color=\"#0000FF\""))
        assertTrue(svg.contains("stop-color=\"#FF0000\""))
    }

    @Test
    fun gradientShapeToolAlsoUsesTheGradientRef() {
        val gradRect = DrawStroke(
            id = 9L,
            points = listOf(StrokePoint(10f, 10f), StrokePoint(90f, 80f)),
            colorArgb = 0xFF00FF00L,
            strokeWidth = 4f,
            alpha = 0.8f,
            brushType = BrushType.GRADIENT,
            shapeTool = ShapeTool.RECTANGLE,
            gradientColorArgb = 0xFF0000FFL
        )
        val svg = SvgExporter.exportSvg(
            context = ctx,
            width = 200,
            height = 200,
            layers = listOf(Layer(id = 1L, strokes = listOf(gradRect))),
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID
        )
        assertTrue(svg.contains("<linearGradient id=\"lg9\""))
        assertTrue(svg.contains("<rect"))
        assertTrue(svg.contains("stroke=\"url(#lg9)\""))
    }

    @Test
    fun svgPreservesLayerOrderOpacityBlendModeGlowAndEraserApproximation() {
        val bottom = Layer(
            id = 1L, opacity = 0.5f, blendMode = BlendMode.MULTIPLY,
            strokes = listOf(
                DrawStroke(
                    id = 1L, points = listOf(StrokePoint(10f, 10f), StrokePoint(40f, 40f)),
                    colorArgb = 0xFF0000FFL, strokeWidth = 8f, alpha = 1f, brushType = BrushType.PEN
                )
            )
        )
        val top = Layer(
            id = 2L,
            strokes = listOf(
                DrawStroke(
                    id = 2L, points = listOf(StrokePoint(50f, 50f), StrokePoint(90f, 90f)),
                    colorArgb = 0xFF00FF00L, strokeWidth = 8f, alpha = 1f, brushType = BrushType.GLOW
                ),
                DrawStroke(
                    id = 3L, points = listOf(StrokePoint(60f, 60f), StrokePoint(80f, 80f)),
                    colorArgb = 0xFFFF0000L, strokeWidth = 8f, alpha = 1f, brushType = BrushType.ERASER
                )
            )
        )
        val svg = SvgExporter.exportSvg(
            context = ctx,
            width = 800, height = 600, layers = listOf(bottom, top),
            canvasBackgroundArgb = 0xFFFFFFFFL, canvasPattern = CanvasPattern.SOLID
        )
        // layer order: bottom layer's blue stroke is emitted before the top layer's green
        assertTrue(svg.indexOf("#0000FF") < svg.indexOf("#00FF00"))
        // layer opacity + blend mode
        assertTrue(svg.contains("<g opacity=\"0.5\" style=\"mix-blend-mode:multiply\">"))
        // glow = three passes with increasing opacity
        assertTrue(svg.contains("stroke-opacity=\"0.22\""))
        assertTrue(svg.contains("stroke-opacity=\"0.42\""))
        // eraser is approximated with the canvas background color
        assertTrue(svg.contains("stroke=\"#FFFFFF\""))
    }
}
