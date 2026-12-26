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

class SvgExporterTest {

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
            100, 100,
            emptyList(),
            0xFFFFFFFFL,
            CanvasPattern.SQUARE_GRID
        )
        assertTrue(svg.contains("<pattern"))
        assertTrue(svg.contains("url(#p)"))
    }
}
