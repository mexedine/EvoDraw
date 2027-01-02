package com.evodraw.app.io

import com.evodraw.app.model.BlendMode
import com.evodraw.app.model.brush.BrushRegistry
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.CanvasText
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.EvoProjectData
import com.evodraw.app.model.ImageTransform
import com.evodraw.app.model.Layer
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.StrokePoint
import org.json.JSONArray
import org.json.JSONObject

object EvoProjectSerializer {
    const val CURRENT_VERSION = 6

    fun serialize(project: EvoProjectData): String {
        val root = JSONObject()
        root.put("format", "evodraw")
        root.put("version", project.version)
        root.put("canvasBackgroundArgb", project.canvasBackgroundArgb)
        root.put("canvasPattern", project.canvasPattern.name)
        root.put("canvasWidth", project.canvasWidth)
        root.put("canvasHeight", project.canvasHeight)
        if (project.backgroundImageBase64 != null) {
            root.put("backgroundImage", project.backgroundImageBase64)
        }
        // v6: reference-image placement; identity is omitted so old files stay byte-identical
        val transform = project.imageTransform.sanitized()
        if (!transform.isIdentity) {
            root.put("backgroundTransform", JSONObject().apply {
                put("offsetX", transform.offsetX.toDouble())
                put("offsetY", transform.offsetY.toDouble())
                put("scale", transform.scale.toDouble())
                put("rotationDeg", transform.rotationDeg.toDouble())
            })
        }

        val layersArray = JSONArray()
        for (layer in project.layers) {
            val lObj = JSONObject()
            lObj.put("id", layer.id)
            lObj.put("name", layer.name)
            lObj.put("visible", layer.visible)
            lObj.put("opacity", layer.opacity.toDouble())
            lObj.put("blendMode", layer.blendMode.name)
            lObj.put("strokes", serializeStrokes(layer.strokes))
            if (layer.texts.isNotEmpty()) {
                val textsArray = JSONArray()
                for (t in layer.texts) {
                    val tObj = JSONObject()
                    tObj.put("id", t.id)
                    tObj.put("text", t.text)
                    tObj.put("x", t.x.toDouble())
                    tObj.put("y", t.y.toDouble())
                    tObj.put("sizePx", t.sizePx.toDouble())
                    tObj.put("colorArgb", t.colorArgb)
                    tObj.put("alpha", t.alpha.toDouble())
                    tObj.put("fontStyle", t.fontStyle)
                    textsArray.put(tObj)
                }
                lObj.put("texts", textsArray)
            }
            layersArray.put(lObj)
        }
        root.put("layers", layersArray)
        // v5: the brush snapshots the document uses, so the file stands alone
        val brushes = project.brushes.ifEmpty { referencedBrushes(project.layers) }
        if (brushes.isNotEmpty()) {
            root.put("brushes", EvoBrushJson.encodeArray(brushes))
        }
        return root.toString()
    }

    private fun serializeStrokes(strokes: List<DrawStroke>): JSONArray {
        val strokesArray = JSONArray()
        for (stroke in strokes) {
            val sObj = JSONObject()
            sObj.put("id", stroke.id)
            sObj.put("colorArgb", stroke.colorArgb)
            sObj.put("strokeWidth", stroke.strokeWidth.toDouble())
            sObj.put("alpha", stroke.alpha.toDouble())
            sObj.put("brushType", stroke.brushType.name)
            stroke.brushId?.let { sObj.put("brushId", it) }
            sObj.put("shapeTool", stroke.shapeTool.name)
            sObj.put("spraySeed", stroke.spraySeed)
            if (stroke.filled) sObj.put("filled", true)
            if (stroke.gradientColorArgb != null) sObj.put("gradientColorArgb", stroke.gradientColorArgb)

            val ptsArray = JSONArray()
            for (pt in stroke.points) {
                val pair = JSONArray()
                // Floats (not Doubles) so org.json prints "0.2" instead of 0.20000000298023224
                pair.put(pt.x)
                pair.put(pt.y)
                // Optional 3rd element: pressure — omitted when default to keep files small
                if (pt.pressure != 1f) pair.put(pt.pressure)
                ptsArray.put(pair)
            }
            sObj.put("points", ptsArray)
            strokesArray.put(sObj)
        }
        return strokesArray
    }

    /** Serializes [strokes] as a minimal .evodraw document (top-level "strokes") — used for the clipboard. */
    fun serializeStrokesToJson(strokes: List<DrawStroke>): String {
        val root = JSONObject()
        root.put("format", "evodraw")
        root.put("version", CURRENT_VERSION)
        root.put("strokes", serializeStrokes(strokes))
        // Pasting into another document must keep the brushes these strokes were drawn with
        val brushes = strokes.mapNotNull { BrushRegistry.find(it.brushId) }.distinctBy { it.id }
        if (brushes.isNotEmpty()) root.put("brushes", EvoBrushJson.encodeArray(brushes))
        return root.toString()
    }

    /** Snapshots referenced by [layers], deduped, used when a project does not carry a table. */
    private fun referencedBrushes(layers: List<Layer>): List<BrushSpec> =
        layers.asSequence()
            .flatMap { it.strokes.asSequence() }
            .mapNotNull { BrushRegistry.find(it.brushId) }
            .distinctBy { it.id }
            .toList()

    /**
     * Parses a clipboard payload back into strokes: accepts either a minimal
     * top-level "strokes" document or a full project with "layers" (all layers flattened).
     */
    fun parseStrokesFromJson(jsonText: String): Result<List<DrawStroke>> = runCatching {
        val root = JSONObject(jsonText)
        require(root.optString("format", "evodraw") == "evodraw") { "Not an EvoDraw payload" }
        root.optJSONArray("brushes")?.let { BrushRegistry.registerProject(EvoBrushJson.decodeArray(it)) }
        when {
            root.has("strokes") -> parseStrokes(root.getJSONArray("strokes"))
            root.has("layers") -> {
                val arr = root.getJSONArray("layers")
                (0 until arr.length()).flatMap { i ->
                    parseStrokes(arr.getJSONObject(i).optJSONArray("strokes") ?: JSONArray())
                }
            }
            else -> emptyList()
        }
    }

    fun deserialize(jsonText: String): Result<EvoProjectData> {
        return runCatching {
            val root = JSONObject(jsonText)
            val format = root.optString("format", "evodraw")
            require(format == "evodraw") { "Unsupported file format: $format" }

            val version = root.optInt("version", CURRENT_VERSION)
            // Newer files may carry fields this version would silently drop; fail loudly instead
            require(version in 1..CURRENT_VERSION) {
                "Unsupported project version: $version (this app supports up to $CURRENT_VERSION)"
            }
            // v5 brush snapshots: register first so strokes parsed below resolve immediately
            val brushes = root.optJSONArray("brushes")
                ?.let { runCatching { EvoBrushJson.decodeArray(it) }.getOrDefault(emptyList()) }
                ?: emptyList()
            if (brushes.isNotEmpty()) BrushRegistry.registerProject(brushes)
            val bgArgb = root.optLong("canvasBackgroundArgb", 0xFFFFFFFFL)
            val patternName = root.optString("canvasPattern", CanvasPattern.SOLID.name)
            val pattern = enumOrDefault(patternName, CanvasPattern.SOLID)

            val layers: List<Layer> = if (root.has("layers")) {
                val layersArray = root.getJSONArray("layers")
                val parsed = ArrayList<Layer>(layersArray.length())
                for (i in 0 until layersArray.length()) {
                    runCatching {
                        val lObj = layersArray.getJSONObject(i)
                        val strokesArr = lObj.optJSONArray("strokes")
                        // "strokes" present but not an array -> malformed layer, skip it
                        if (lObj.has("strokes") && !lObj.isNull("strokes") && strokesArr == null) return@runCatching
                        parsed.add(
                            Layer(
                                id = lObj.optLong("id", (i + 1).toLong()),
                                name = lObj.optString("name", "Layer ${i + 1}"),
                                visible = lObj.optBoolean("visible", true),
                                opacity = lObj.optDouble("opacity", 1.0).toFloat().coerceIn(0.05f, 1f),
                                blendMode = enumOrDefault(lObj.optString("blendMode", BlendMode.NORMAL.name), BlendMode.NORMAL),
                                strokes = parseStrokes(strokesArr ?: JSONArray()),
                                texts = parseTexts(lObj.optJSONArray("texts"))
                            )
                        )
                    }
                }
                parsed
            } else {
                // v1/v2 files: a single implicit layer holding the top-level "strokes" array
                listOf(
                    Layer(
                        id = 1L,
                        name = "Layer 1",
                        strokes = parseStrokes(root.getJSONArray("strokes"))
                    )
                )
            }

            EvoProjectData(
                version = version,
                canvasBackgroundArgb = bgArgb,
                canvasPattern = pattern,
                layers = layers,
                // v1 files have no dimensions; 0 keeps meaning "unknown / legacy"
                canvasWidth = root.optInt("canvasWidth", 0).coerceAtLeast(0),
                canvasHeight = root.optInt("canvasHeight", 0).coerceAtLeast(0),
                backgroundImageBase64 = if (root.isNull("backgroundImage")) null else root.optString("backgroundImage", null),
                brushes = brushes,
                imageTransform = root.optJSONObject("backgroundTransform")?.let { t ->
                    ImageTransform(
                        offsetX = t.optDouble("offsetX", 0.0).toFloat(),
                        offsetY = t.optDouble("offsetY", 0.0).toFloat(),
                        scale = t.optDouble("scale", 1.0).toFloat(),
                        rotationDeg = t.optDouble("rotationDeg", 0.0).toFloat()
                    ).sanitized()
                } ?: ImageTransform.IDENTITY
            )
        }
    }

    private fun parseTexts(textsArray: JSONArray?): List<CanvasText> {
        if (textsArray == null) return emptyList()
        val out = ArrayList<CanvasText>(textsArray.length())
        for (i in 0 until textsArray.length()) {
            runCatching {
                val tObj = textsArray.getJSONObject(i)
                val text = tObj.optString("text", "")
                if (text.isEmpty()) return@runCatching
                out.add(
                    CanvasText(
                        id = tObj.optLong("id", (i + 1).toLong()),
                        text = text,
                        x = tObj.optDouble("x", 0.0).toFloat(),
                        y = tObj.optDouble("y", 0.0).toFloat(),
                        sizePx = tObj.optDouble("sizePx", 48.0).toFloat().coerceIn(8f, 400f),
                        colorArgb = tObj.optLong("colorArgb", 0xFF111827L),
                        alpha = tObj.optDouble("alpha", 1.0).toFloat().coerceIn(0.05f, 1f),
                        fontStyle = tObj.optString("fontStyle", "SANS")
                    )
                )
            }
        }
        return out
    }

    private fun parseStrokes(strokesArray: JSONArray): List<DrawStroke> {
        val strokes = ArrayList<DrawStroke>(strokesArray.length())
        for (i in 0 until strokesArray.length()) {
            // One malformed stroke must not sink the whole file — skip it and keep the rest
            runCatching {
                val sObj = strokesArray.getJSONObject(i)
                val ptsArray = sObj.optJSONArray("points") ?: return@runCatching
                val points = ArrayList<StrokePoint>(ptsArray.length())
                for (j in 0 until ptsArray.length()) {
                    val item = ptsArray.get(j)
                    if (item is JSONArray && item.length() >= 2) {
                        val x = item.getDouble(0).toFloat()
                        val y = item.getDouble(1).toFloat()
                        // Optional 3rd element: pressure (v3+, ignored by older readers)
                        val p = if (item.length() >= 3) item.getDouble(2).toFloat() else 1f
                        if (x.isFinite() && y.isFinite() && p.isFinite()) {
                            points.add(StrokePoint(x, y, p.coerceIn(0f, 1f)))
                        }
                    } else if (item is JSONObject) {
                        val x = item.getDouble("x").toFloat()
                        val y = item.getDouble("y").toFloat()
                        val p = item.optDouble("pressure", 1.0).toFloat()
                        if (x.isFinite() && y.isFinite() && p.isFinite()) {
                            points.add(StrokePoint(x, y, p.coerceIn(0f, 1f)))
                        }
                    }
                }
                if (points.isEmpty()) return@runCatching

                strokes.add(
                    DrawStroke(
                        id = sObj.optLong("id", (i + 1).toLong()),
                        points = points,
                        colorArgb = sObj.optLong("colorArgb", 0xFF111827L),
                        strokeWidth = sObj.optDouble("strokeWidth", 10.0).toFloat().coerceIn(1f, 200f),
                        alpha = sObj.optDouble("alpha", 1.0).toFloat().coerceIn(0.05f, 1f),
                        brushType = enumOrDefault(sObj.optString("brushType", BrushType.PEN.name), BrushType.PEN),
                        shapeTool = enumOrDefault(sObj.optString("shapeTool", ShapeTool.FREEHAND.name), ShapeTool.FREEHAND),
                        spraySeed = sObj.optInt("spraySeed", 0),
                        filled = sObj.optBoolean("filled", false),
                        gradientColorArgb = if (sObj.has("gradientColorArgb") && !sObj.isNull("gradientColorArgb")) {
                            sObj.optLong("gradientColorArgb")
                        } else null,
                        brushId = sObj.optString("brushId").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
        return strokes
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T {
        return try {
            enumValueOf<T>(name)
        } catch (_: IllegalArgumentException) {
            default
        }
    }
}
