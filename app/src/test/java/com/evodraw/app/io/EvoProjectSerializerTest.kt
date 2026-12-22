package com.evodraw.app.io

import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.EvoProjectData
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EvoProjectSerializerTest {

    @Test
    fun roundTripSerializationPreservesAllStrokesAndMetadata() {
        val original = EvoProjectData(
            version = 1,
            canvasBackgroundArgb = 0xFFFDF6E3L,
            canvasPattern = CanvasPattern.DOT_GRID,
            strokes = listOf(
                DrawStroke(
                    id = 1L,
                    points = listOf(StrokePoint(10f, 20f), StrokePoint(45.5f, 99.25f)),
                    colorArgb = 0xFFEF4444L,
                    strokeWidth = 18f,
                    alpha = 0.8f,
                    brushType = BrushType.CALLIGRAPHY,
                    shapeTool = ShapeTool.FREEHAND,
                    spraySeed = 42
                ),
                DrawStroke(
                    id = 2L,
                    points = listOf(StrokePoint(100f, 100f), StrokePoint(300f, 250f)),
                    colorArgb = 0xFF3B82F6L,
                    strokeWidth = 8f,
                    alpha = 1f,
                    brushType = BrushType.GLOW,
                    shapeTool = ShapeTool.RECTANGLE,
                    spraySeed = 777
                )
            )
        )

        val json = EvoProjectSerializer.serialize(original)
        val decoded = EvoProjectSerializer.deserialize(json).getOrThrow()

        assertEquals(original.version, decoded.version)
        assertEquals(original.canvasBackgroundArgb, decoded.canvasBackgroundArgb)
        assertEquals(original.canvasPattern, decoded.canvasPattern)
        assertEquals(original.strokes.size, decoded.strokes.size)

        assertEquals(BrushType.CALLIGRAPHY, decoded.strokes[0].brushType)
        assertEquals(2, decoded.strokes[0].points.size)
        assertEquals(45.5f, decoded.strokes[0].points[1].x, 0.01f)

        assertEquals(BrushType.GLOW, decoded.strokes[1].brushType)
        assertEquals(ShapeTool.RECTANGLE, decoded.strokes[1].shapeTool)
        assertEquals(777, decoded.strokes[1].spraySeed)
    }

    @Test
    fun deserializeClampsOutOfRangeBrushParameters() {
        val raw = """
            {
              "format": "evodraw",
              "version": 1,
              "canvasBackgroundArgb": 4294967295,
              "canvasPattern": "UNKNOWN_PATTERN",
              "strokes": [
                {
                  "id": 5,
                  "colorArgb": 4278190080,
                  "strokeWidth": 9999.0,
                  "alpha": 0.0,
                  "brushType": "UNKNOWN_BRUSH",
                  "shapeTool": "FREEHAND",
                  "points": [[12.0, 24.0]]
                }
              ]
            }
        """.trimIndent()

        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(CanvasPattern.SOLID, decoded.canvasPattern)
        assertEquals(1, decoded.strokes.size)
        assertEquals(BrushType.PEN, decoded.strokes[0].brushType)
        assertEquals(200f, decoded.strokes[0].strokeWidth, 0.01f)
        assertEquals(0.05f, decoded.strokes[0].alpha, 0.01f)
    }

    @Test
    fun deserializeRejectsInvalidFormat() {
        val result = EvoProjectSerializer.deserialize("""{"format":"other","strokes":[]}""")
        assertTrue(result.isFailure)
    }
}
