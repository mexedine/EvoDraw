package com.evodraw.app.io

import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.EvoProjectData
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.StrokePoint
import org.json.JSONArray
import org.json.JSONObject

object EvoProjectSerializer {
    private const val CURRENT_VERSION = 1

    fun serialize(project: EvoProjectData): String {
        val root = JSONObject()
        root.put("format", "evodraw")
        root.put("version", project.version)
        root.put("canvasBackgroundArgb", project.canvasBackgroundArgb)
        root.put("canvasPattern", project.canvasPattern.name)

        val strokesArray = JSONArray()
        for (stroke in project.strokes) {
            val sObj = JSONObject()
            sObj.put("id", stroke.id)
            sObj.put("colorArgb", stroke.colorArgb)
            sObj.put("strokeWidth", stroke.strokeWidth.toDouble())
            sObj.put("alpha", stroke.alpha.toDouble())
            sObj.put("brushType", stroke.brushType.name)
            sObj.put("shapeTool", stroke.shapeTool.name)
            sObj.put("spraySeed", stroke.spraySeed)

            val ptsArray = JSONArray()
            for (pt in stroke.points) {
                val pair = JSONArray()
                pair.put(pt.x.toDouble())
                pair.put(pt.y.toDouble())
                ptsArray.put(pair)
            }
            sObj.put("points", ptsArray)
            strokesArray.put(sObj)
        }
        root.put("strokes", strokesArray)
        return root.toString()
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
            val bgArgb = root.optLong("canvasBackgroundArgb", 0xFFFFFFFFL)
            val patternName = root.optString("canvasPattern", CanvasPattern.SOLID.name)
            val pattern = enumOrDefault(patternName, CanvasPattern.SOLID)

            val strokesArray = root.getJSONArray("strokes")
            val strokes = ArrayList<DrawStroke>(strokesArray.length())

            for (i in 0 until strokesArray.length()) {
                val sObj = strokesArray.getJSONObject(i)
                val ptsArray = sObj.getJSONArray("points")
                val points = ArrayList<StrokePoint>(ptsArray.length())
                for (j in 0 until ptsArray.length()) {
                    val item = ptsArray.get(j)
                    if (item is JSONArray && item.length() >= 2) {
                        val x = item.getDouble(0).toFloat()
                        val y = item.getDouble(1).toFloat()
                        if (x.isFinite() && y.isFinite()) {
                            points.add(StrokePoint(x, y))
                        }
                    } else if (item is JSONObject) {
                        val x = item.getDouble("x").toFloat()
                        val y = item.getDouble("y").toFloat()
                        if (x.isFinite() && y.isFinite()) {
                            points.add(StrokePoint(x, y))
                        }
                    }
                }
                if (points.isEmpty()) continue

                strokes.add(
                    DrawStroke(
                        id = sObj.optLong("id", (i + 1).toLong()),
                        points = points,
                        colorArgb = sObj.optLong("colorArgb", 0xFF111827L),
                        strokeWidth = sObj.optDouble("strokeWidth", 10.0).toFloat().coerceIn(1f, 200f),
                        alpha = sObj.optDouble("alpha", 1.0).toFloat().coerceIn(0.05f, 1f),
                        brushType = enumOrDefault(sObj.optString("brushType", BrushType.PEN.name), BrushType.PEN),
                        shapeTool = enumOrDefault(sObj.optString("shapeTool", ShapeTool.FREEHAND.name), ShapeTool.FREEHAND),
                        spraySeed = sObj.optInt("spraySeed", 0)
                    )
                )
            }

            EvoProjectData(
                version = version,
                canvasBackgroundArgb = bgArgb,
                canvasPattern = pattern,
                strokes = strokes
            )
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T {
        return try {
            enumValueOf<T>(name)
        } catch (_: IllegalArgumentException) {
            default
        }
    }
}
