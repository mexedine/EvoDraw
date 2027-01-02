package com.evodraw.app.io

import com.evodraw.app.model.BlendMode
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.ImageTransform
import com.evodraw.app.model.CanvasText
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.EvoProjectData
import com.evodraw.app.model.Layer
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
            layers = listOf(
                Layer(
                    id = 1L,
                    name = "Layer 1",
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

    @Test
    fun deserializeRejectsFutureVersion() {
        val future = EvoProjectSerializer.CURRENT_VERSION + 1
        val raw = """{"format":"evodraw","version":$future,"strokes":[]}"""
        val result = EvoProjectSerializer.deserialize(raw)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("version") == true)
    }

    @Test
    fun roundTripPreservesCanvasDimensions() {
        val original = EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SQUARE_GRID,
            layers = listOf(
                Layer(
                    id = 1L,
                    strokes = listOf(
                        DrawStroke(
                            id = 7L,
                            points = listOf(StrokePoint(100f, 200f), StrokePoint(300f, 400f)),
                            colorArgb = 0xFF3B82F6L,
                            strokeWidth = 12f,
                            alpha = 1f,
                            brushType = BrushType.PEN,
                            shapeTool = ShapeTool.LINE,
                            spraySeed = 5
                        )
                    )
                )
            ),
            canvasWidth = 1080,
            canvasHeight = 1920
        )

        val decoded = EvoProjectSerializer.deserialize(EvoProjectSerializer.serialize(original)).getOrThrow()
        assertEquals(EvoProjectSerializer.CURRENT_VERSION, decoded.version)
        assertEquals(1080, decoded.canvasWidth)
        assertEquals(1920, decoded.canvasHeight)
        assertEquals(ShapeTool.LINE, decoded.strokes[0].shapeTool)
    }

    @Test
    fun deserializeAcceptsLegacyV1FilesWithoutDimensions() {
        val raw = """{"format":"evodraw","version":1,"strokes":[{"points":[[1.0,2.0]]}]}"""
        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(1, decoded.version)
        assertEquals(0, decoded.canvasWidth)
        assertEquals(0, decoded.canvasHeight)
        assertEquals(1, decoded.strokes.size)
    }

    @Test
    fun deserializeRejectsMalformedJson() {
        assertTrue(EvoProjectSerializer.deserialize("not json at all").isFailure)
        assertTrue(EvoProjectSerializer.deserialize("""{"format":"evodraw"}""").isFailure)
    }

    @Test
    fun deserializeAcceptsObjectFormPoints() {
        val raw = """
            {
              "format": "evodraw",
              "version": 1,
              "strokes": [
                {
                  "points": [{"x": 1.5, "y": 2.5}, {"x": 3.0, "y": 4.0}]
                }
              ]
            }
        """.trimIndent()

        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(1, decoded.strokes.size)
        assertEquals(2, decoded.strokes[0].points.size)
        assertEquals(1.5f, decoded.strokes[0].points[0].x, 0.001f)
        assertEquals(4.0f, decoded.strokes[0].points[1].y, 0.001f)
    }

    @Test
    fun deserializeDropsNonFinitePointsAndSkipsEmptyStrokes() {
        val raw = """
            {
              "format": "evodraw",
              "version": 1,
              "strokes": [
                {
                  "points": [[1e309, 0.0], [10.0, 20.0]]
                },
                {
                  "points": [[1e309, 1e309]]
                }
              ]
            }
        """.trimIndent()

        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(1, decoded.strokes.size)
        assertEquals(1, decoded.strokes[0].points.size)
        assertEquals(10.0f, decoded.strokes[0].points[0].x, 0.001f)
    }

    @Test
    fun deserializeSkipsStrokesWithMissingOrInvalidPointsButKeepsValidOnes() {
        val raw = """
            {
              "format": "evodraw",
              "version": 1,
              "strokes": [
                { "id": 1, "colorArgb": 4278190080 },
                { "id": 2, "points": "not-an-array" },
                { "id": 3, "points": [[1.0, 2.0], [3.0, 4.0]] }
              ]
            }
        """.trimIndent()

        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(1, decoded.strokes.size)
        assertEquals(3L, decoded.strokes[0].id)
        assertEquals(2, decoded.strokes[0].points.size)
    }

    @Test
    fun deserializeAppliesDefaultsForMissingStrokeFields() {
        val raw = """
            {
              "format": "evodraw",
              "version": 1,
              "strokes": [
                {
                  "points": [[5.0, 6.0]]
                }
              ]
            }
        """.trimIndent()

        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        val stroke = decoded.strokes[0]
        assertEquals(1L, stroke.id)
        assertEquals(0xFF111827L, stroke.colorArgb)
        assertEquals(10f, stroke.strokeWidth, 0.001f)
        assertEquals(1f, stroke.alpha, 0.001f)
        assertEquals(BrushType.PEN, stroke.brushType)
        assertEquals(ShapeTool.FREEHAND, stroke.shapeTool)
        assertEquals(0, stroke.spraySeed)
        assertEquals(0xFFFFFFFFL, decoded.canvasBackgroundArgb)
        assertEquals(CanvasPattern.SOLID, decoded.canvasPattern)
    }

    @Test
    fun filledFlagRoundTripsAndIsOmittedByDefault() {
        val project = EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID,
            layers = listOf(
                Layer(
                    id = 1L,
                    strokes = listOf(
                        DrawStroke(
                            id = 1L,
                            points = listOf(StrokePoint(0f, 0f), StrokePoint(10f, 0f), StrokePoint(10f, 10f)),
                            colorArgb = 0xFF00FF00L, strokeWidth = 1f, alpha = 1f,
                            brushType = BrushType.PEN, filled = true
                        ),
                        DrawStroke(
                            id = 2L,
                            points = listOf(StrokePoint(5f, 5f), StrokePoint(9f, 9f)),
                            colorArgb = 0xFF000000L, strokeWidth = 4f, alpha = 1f,
                            brushType = BrushType.PEN
                        )
                    )
                )
            )
        )
        val json = EvoProjectSerializer.serialize(project)
        assertTrue(json.contains("\"filled\":true"))
        val decoded = EvoProjectSerializer.deserialize(json).getOrThrow()
        val strokes = decoded.layers[0].strokes
        assertTrue(strokes[0].filled)
        assertTrue(!strokes[1].filled)
        // legacy files without the flag default to false
        val legacy = EvoProjectSerializer.deserialize("""{"format":"evodraw","version":3,"layers":[{"id":1,"strokes":[{"points":[[0.0,0.0]]}]}]}""").getOrThrow()
        assertTrue(!legacy.layers[0].strokes[0].filled)
    }

    // ---- Text stamps (optional per-layer "texts" array) ----

    @Test
    fun textStampsRoundTripAndAreOmittedWhenEmpty() {
        val project = EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID,
            layers = listOf(
                Layer(
                    id = 1L,
                    strokes = emptyList(),
                    texts = listOf(
                        CanvasText(
                            id = 5L, text = "Hello <world> & \"friends\"", x = 10f, y = 20f,
                            sizePx = 48f, colorArgb = 0xFF123456L, alpha = 0.8f, fontStyle = "SERIF"
                        )
                    )
                ),
                Layer(id = 2L)
            )
        )
        val json = EvoProjectSerializer.serialize(project)
        assertTrue(json.contains("\"texts\""))
        val decoded = EvoProjectSerializer.deserialize(json).getOrThrow()
        val t = decoded.layers[0].texts.single()
        assertEquals(5L, t.id)
        assertEquals("Hello <world> & \"friends\"", t.text)
        assertEquals(10f, t.x, 0.001f)
        assertEquals(48f, t.sizePx, 0.001f)
        assertEquals(0xFF123456L, t.colorArgb)
        assertEquals(0.8f, t.alpha, 0.001f)
        assertEquals("SERIF", t.fontStyle)
        // layer without texts omits the key and reads back empty
        assertTrue(decoded.layers[1].texts.isEmpty())
        // legacy files without "texts" read fine
        val legacy = EvoProjectSerializer.deserialize("""{"format":"evodraw","version":3,"layers":[{"id":1,"strokes":[]}]}""").getOrThrow()
        assertTrue(legacy.layers[0].texts.isEmpty())
    }

    // ---- Pressure (optional 3rd point element) ----

    @Test
    fun pressureRoundTripsAndIsOmittedWhenDefault() {
        val withPressure = EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID,
            layers = listOf(
                Layer(
                    id = 1L,
                    strokes = listOf(
                        DrawStroke(
                            id = 1L,
                            points = listOf(
                                StrokePoint(0f, 0f, 0.2f),
                                StrokePoint(10f, 10f, 0.9f),
                                StrokePoint(20f, 20f) // default 1f
                            ),
                            colorArgb = 0xFF000000L, strokeWidth = 8f, alpha = 1f,
                            brushType = BrushType.PEN
                        )
                    )
                )
            )
        )
        val json = EvoProjectSerializer.serialize(withPressure)
        val decoded = EvoProjectSerializer.deserialize(json).getOrThrow()
        val pts = decoded.layers[0].strokes[0].points
        assertEquals(3, pts.size)
        assertEquals(0.2f, pts[0].pressure, 0.001f)
        assertEquals(0.9f, pts[1].pressure, 0.001f)
        assertEquals(1f, pts[2].pressure, 0.001f)
        // default pressure is not written -> [x, y] pair, keeps files small
        assertTrue(json.contains("[[0,0,0.2]"))
        assertTrue(!json.contains("20,1]"))
    }

    @Test
    fun legacyTwoElementPointsDefaultToFullPressure() {
        val raw = """{"format":"evodraw","version":3,"layers":[{"id":1,"strokes":[{"points":[[1.0,2.0],[3.0,4.0]]}]}]}"""
        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(2, decoded.layers[0].strokes[0].points.size)
        assertTrue(decoded.layers[0].strokes[0].points.all { it.pressure == 1f })
    }

    @Test
    fun outOfRangePressureIsClamped() {
        val raw = """{"format":"evodraw","version":3,"layers":[{"id":1,"strokes":[{"points":[[1.0,2.0,7.5]]}]}]}"""
        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(1f, decoded.layers[0].strokes[0].points[0].pressure, 0.001f)
    }

    // ---- Format v3: layers + embedded background image ----

    @Test
    fun v4RoundTripPreservesLayersVisibilityOpacityAndBackgroundImage() {
        val original = EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFF101010L,
            canvasPattern = CanvasPattern.RULED,
            layers = listOf(
                Layer(
                    id = 11L, name = "Ink", visible = true, opacity = 0.75f,
                    strokes = listOf(
                        DrawStroke(
                            id = 1L,
                            points = listOf(StrokePoint(1f, 2f), StrokePoint(3f, 4f)),
                            colorArgb = 0xFF000000L, strokeWidth = 6f, alpha = 1f,
                            brushType = BrushType.MARKER
                        )
                    )
                ),
                Layer(id = 12L, name = "Sketch", visible = false, opacity = 0.3f, strokes = emptyList())
            ),
            canvasWidth = 1080,
            canvasHeight = 1920,
            backgroundImageBase64 = "QkFTRTY0"
        )

        val json = EvoProjectSerializer.serialize(original)
        val decoded = EvoProjectSerializer.deserialize(json).getOrThrow()

        assertEquals(EvoProjectSerializer.CURRENT_VERSION, decoded.version)
        assertEquals(EvoProjectSerializer.CURRENT_VERSION, decoded.version)
        assertEquals(2, decoded.layers.size)
        assertEquals("Ink", decoded.layers[0].name)
        assertEquals(0.75f, decoded.layers[0].opacity, 0.001f)
        assertTrue(decoded.layers[0].visible)
        assertEquals(1, decoded.layers[0].strokes.size)
        assertEquals(BrushType.MARKER, decoded.layers[0].strokes[0].brushType)
        assertEquals(false, decoded.layers[1].visible)
        assertEquals(0.3f, decoded.layers[1].opacity, 0.001f)
        assertEquals("QkFTRTY0", decoded.backgroundImageBase64)
        // Convenience flat view still works
        assertEquals(1, decoded.strokes.size)
    }

    @Test
    fun legacyV2FileLoadsAsSingleImplicitLayer() {
        val raw = """
            {
              "format": "evodraw",
              "version": 2,
              "canvasBackgroundArgb": 4294967295,
              "canvasPattern": "SQUARE_GRID",
              "canvasWidth": 800,
              "canvasHeight": 600,
              "strokes": [
                { "id": 1, "points": [[0.0, 0.0], [10.0, 10.0]] },
                { "id": 2, "points": [[5.0, 5.0], [15.0, 15.0]] }
              ]
            }
        """.trimIndent()

        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(2, decoded.version)
        assertEquals(1, decoded.layers.size)
        assertEquals("Layer 1", decoded.layers[0].name)
        assertTrue(decoded.layers[0].visible)
        assertEquals(1f, decoded.layers[0].opacity, 0.001f)
        assertEquals(2, decoded.layers[0].strokes.size)
        assertEquals(2, decoded.strokes.size)
        assertEquals(800, decoded.canvasWidth)
        assertEquals(600, decoded.canvasHeight)
        assertEquals(null, decoded.backgroundImageBase64)
    }

    @Test
    fun v3FileWithBadLayerEntriesSkipsThemButKeepsValidOnes() {
        val raw = """
            {
              "format": "evodraw",
              "version": 3,
              "layers": [
                "not-an-object",
                { "id": 5, "name": "OK", "visible": true, "opacity": 0.5, "strokes": [ { "points": [[1.0, 1.0]] } ] },
                { "id": 6, "strokes": "not-an-array" }
              ]
            }
        """.trimIndent()

        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(1, decoded.layers.size)
        assertEquals(5L, decoded.layers[0].id)
        assertEquals(0.5f, decoded.layers[0].opacity, 0.001f)
        assertEquals(1, decoded.layers[0].strokes.size)
    }

    @Test
    fun serializeOmitsBackgroundImageWhenAbsent() {
        val json = EvoProjectSerializer.serialize(
            EvoProjectData(
                version = EvoProjectSerializer.CURRENT_VERSION,
                canvasBackgroundArgb = 0xFFFFFFFFL,
                canvasPattern = CanvasPattern.SOLID,
                layers = listOf(Layer(id = 1L, strokes = emptyList()))
            )
        )
        assertTrue(!json.contains("backgroundImage"))
        assertTrue(json.contains("\"layers\""))
    }

    @Test
    fun blendModesRoundTripInV4() {
        val original = EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID,
            layers = listOf(
                Layer(id = 1L, name = "Base", blendMode = BlendMode.NORMAL),
                Layer(id = 2L, name = "Ink", blendMode = BlendMode.MULTIPLY),
                Layer(id = 3L, name = "Glow", blendMode = BlendMode.ADD),
                Layer(id = 4L, name = "Shade", blendMode = BlendMode.DARKEN),
                Layer(id = 5L, name = "Tint", blendMode = BlendMode.SCREEN),
                Layer(id = 6L, name = "Hi", blendMode = BlendMode.LIGHTEN)
            ),
            canvasWidth = 800,
            canvasHeight = 600
        )
        val decoded = EvoProjectSerializer.deserialize(EvoProjectSerializer.serialize(original)).getOrThrow()
        assertEquals(EvoProjectSerializer.CURRENT_VERSION, decoded.version)
        assertEquals(EvoProjectSerializer.CURRENT_VERSION, decoded.version)
        assertEquals(
            listOf(BlendMode.NORMAL, BlendMode.MULTIPLY, BlendMode.ADD, BlendMode.DARKEN, BlendMode.SCREEN, BlendMode.LIGHTEN),
            decoded.layers.map { it.blendMode }
        )
    }

    @Test
    fun legacyV3FilesWithoutBlendModeDefaultToNormal() {
        val raw = """{"format":"evodraw","version":3,"canvasBackgroundArgb":-1,"canvasPattern":"SOLID","canvasWidth":100,"canvasHeight":100,"layers":[{"id":1,"name":"L","visible":true,"opacity":1.0,"strokes":[]}]}"""
        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(3, decoded.version)
        assertEquals(BlendMode.NORMAL, decoded.layers.single().blendMode)
    }

    @Test
    fun unknownBlendModeFallsBackToNormal() {
        val raw = """{"format":"evodraw","version":4,"layers":[{"id":1,"blendMode":"HUE","strokes":[]}]}"""
        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(BlendMode.NORMAL, decoded.layers.single().blendMode)
    }

    @Test
    fun unknownEnumNamesFallBackToDefaults() {
        val raw = """{"format":"evodraw","version":3,"canvasPattern":"POLKA_DOT","canvasWidth":100,"canvasHeight":100,"layers":[{"id":1,"strokes":[{"points":[[1.0,2.0]],"brushType":"LASER","shapeTool":"SPIRAL"}]}]}"""
        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(CanvasPattern.SOLID, decoded.canvasPattern)
        val stroke = decoded.layers.single().strokes.single()
        assertEquals(BrushType.PEN, stroke.brushType)
        assertEquals(ShapeTool.FREEHAND, stroke.shapeTool)
    }

    @Test
    fun versionZeroOrNegativeIsRejected() {
        for (v in listOf(0, -1)) {
            val raw = """{"format":"evodraw","version":$v,"strokes":[]}"""
            val result = EvoProjectSerializer.deserialize(raw)
            assertTrue("version $v must be rejected", result.isFailure)
        }
    }

    @Test
    fun strokeListJsonRoundTripsForClipboard() {
        val strokes = listOf(
            DrawStroke(
                id = 7L,
                points = listOf(StrokePoint(1f, 2f, 0.5f), StrokePoint(3f, 4f)),
                colorArgb = 0xFFEF4444L,
                strokeWidth = 12f,
                alpha = 0.9f,
                brushType = BrushType.MARKER,
                shapeTool = ShapeTool.RECTANGLE,
                spraySeed = 9
            )
        )
        val json = EvoProjectSerializer.serializeStrokesToJson(strokes)
        val parsed = EvoProjectSerializer.parseStrokesFromJson(json).getOrThrow()
        assertEquals(1, parsed.size)
        assertEquals(0xFFEF4444L, parsed[0].colorArgb)
        assertEquals(12f, parsed[0].strokeWidth, 0.001f)
        assertEquals(BrushType.MARKER, parsed[0].brushType)
        assertEquals(ShapeTool.RECTANGLE, parsed[0].shapeTool)
        assertEquals(0.5f, parsed[0].points[0].pressure, 0.001f)
    }

    @Test
    fun parseStrokesFromJsonAcceptsFullProjectLayers() {
        val raw = """{"format":"evodraw","version":4,"layers":[{"id":1,"strokes":[{"points":[[1.0,1.0]]}]},{"id":2,"strokes":[{"points":[[2.0,2.0]]},{"points":[[3.0,3.0]]}]}]}"""
        val parsed = EvoProjectSerializer.parseStrokesFromJson(raw).getOrThrow()
        assertEquals(3, parsed.size)
    }

    @Test
    fun parseStrokesFromJsonRejectsForeignPayloads() {
        assertTrue(EvoProjectSerializer.parseStrokesFromJson("""{"format":"other","strokes":[]}""").isFailure)
        assertTrue(EvoProjectSerializer.parseStrokesFromJson("not json at all").isFailure)
        assertEquals(0, EvoProjectSerializer.parseStrokesFromJson("""{"format":"evodraw"}""").getOrThrow().size)
    }

    @Test
    fun newShapeToolsRoundTripAndUnknownFallsBackToFreehand() {
        val original = EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID,
            layers = listOf(
                Layer(
                    id = 1L,
                    strokes = listOf(
                        DrawStroke(
                            id = 1L, points = listOf(StrokePoint(0f, 0f), StrokePoint(10f, 10f)),
                            colorArgb = 0xFF000000L, strokeWidth = 4f, alpha = 1f,
                            brushType = BrushType.PEN, shapeTool = ShapeTool.STAR
                        ),
                        DrawStroke(
                            id = 2L, points = listOf(StrokePoint(0f, 0f), StrokePoint(10f, 0f)),
                            colorArgb = 0xFF000000L, strokeWidth = 4f, alpha = 1f,
                            brushType = BrushType.PEN, shapeTool = ShapeTool.ARROW
                        ),
                        DrawStroke(
                            id = 3L, points = listOf(StrokePoint(0f, 0f), StrokePoint(9f, 9f)),
                            colorArgb = 0xFF000000L, strokeWidth = 4f, alpha = 1f,
                            brushType = BrushType.PEN, shapeTool = ShapeTool.POLYGON
                        )
                    )
                )
            ),
            canvasWidth = 100, canvasHeight = 100
        )
        val decoded = EvoProjectSerializer.deserialize(EvoProjectSerializer.serialize(original)).getOrThrow()
        assertEquals(
            listOf(ShapeTool.STAR, ShapeTool.ARROW, ShapeTool.POLYGON),
            decoded.layers.single().strokes.map { it.shapeTool }
        )
        val raw = """{"format":"evodraw","version":3,"layers":[{"id":1,"strokes":[{"points":[[0.0,0.0]],"shapeTool":"WARP"}]}]}"""
        assertEquals(ShapeTool.FREEHAND, EvoProjectSerializer.deserialize(raw).getOrThrow().layers.single().strokes.single().shapeTool)
    }

    @Test
    fun gradientBrushRoundTripsWithEndColorAndDefaultsToNull() {
        val withGrad = DrawStroke(
            id = 1L,
            points = listOf(StrokePoint(0f, 0f), StrokePoint(5f, 5f)),
            colorArgb = 0xFF102030L,
            strokeWidth = 8f,
            alpha = 1f,
            brushType = BrushType.GRADIENT,
            gradientColorArgb = 0xFFFFFFFFL
        )
        val plain = DrawStroke(
            id = 2L,
            points = listOf(StrokePoint(0f, 0f), StrokePoint(5f, 5f)),
            colorArgb = 0xFF102030L,
            strokeWidth = 8f,
            alpha = 1f,
            brushType = BrushType.PEN
        )
        val project = EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID,
            layers = listOf(Layer(id = 1L, strokes = listOf(withGrad, plain)))
        )
        val decoded = EvoProjectSerializer.deserialize(EvoProjectSerializer.serialize(project)).getOrThrow()
        val strokes = decoded.layers.single().strokes
        assertEquals(BrushType.GRADIENT, strokes[0].brushType)
        assertEquals(0xFFFFFFFFL, strokes[0].gradientColorArgb)
        assertEquals(BrushType.PEN, strokes[1].brushType)
        assertEquals(null, strokes[1].gradientColorArgb)
    }

    @Test
    fun referenceTransformRoundTripsAndIsOmittedWhenIdentity() {
        val base = EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID,
            layers = listOf(Layer(id = 1L))
        )
        val identityJson = EvoProjectSerializer.serialize(base)
        assertTrue(!identityJson.contains("backgroundTransform"))
        assertEquals(
            ImageTransform.IDENTITY,
            EvoProjectSerializer.deserialize(identityJson).getOrThrow().imageTransform
        )

        val moved = base.copy(
            imageTransform = ImageTransform(offsetX = 84.5f, offsetY = -42f, scale = 1.6f, rotationDeg = 12f)
        )
        val json = EvoProjectSerializer.serialize(moved)
        assertTrue(json.contains("backgroundTransform"))
        val decoded = EvoProjectSerializer.deserialize(json).getOrThrow()
        assertEquals(84.5f, decoded.imageTransform.offsetX, 0.001f)
        assertEquals(-42f, decoded.imageTransform.offsetY, 0.001f)
        assertEquals(1.6f, decoded.imageTransform.scale, 0.001f)
        assertEquals(12f, decoded.imageTransform.rotationDeg, 0.001f)
    }


    @Test
    fun v6TransformSurvivesOutOfRangeValues() {
        val raw = """{"format":"evodraw","version":6,"layers":[],"backgroundTransform":{"offsetX":999999.0,"offsetY":0.0,"scale":99.0,"rotationDeg":725.0}}"""
        val decoded = EvoProjectSerializer.deserialize(raw).getOrThrow()
        assertEquals(ImageTransform.MAX_OFFSET, decoded.imageTransform.offsetX, 0.001f)
        assertEquals(ImageTransform.MAX_SCALE, decoded.imageTransform.scale, 0.001f)
        assertEquals(5f, decoded.imageTransform.rotationDeg, 0.001f)
    }
}
