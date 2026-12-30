package com.evodraw.app.io

import com.evodraw.app.model.brush.BrushCategory
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.brush.ColorSpec
import com.evodraw.app.model.brush.CompositeSpec
import com.evodraw.app.model.brush.Curve
import com.evodraw.app.model.brush.DynamicSpec
import com.evodraw.app.model.brush.DynamicsSpec
import com.evodraw.app.model.brush.PathSpec
import com.evodraw.app.model.brush.StampBlend
import com.evodraw.app.model.brush.TextureSpec
import com.evodraw.app.model.brush.TipShape
import com.evodraw.app.model.brush.TipSpec
import org.json.JSONArray
import org.json.JSONObject

/**
 * JSON codec for [BrushSpec]. Used by the built-in asset catalog, the user library, project
 * brush tables and `.evobrush` files, so encoding stays in one place and every entry point
 * decodes through the same sanitizing path.
 */
object EvoBrushJson {

    const val FORMAT = "evobrush"
    const val VERSION = 1

    fun encode(spec: BrushSpec): JSONObject {
        val clean = spec.sanitized()
        val root = JSONObject()
        root.put("id", clean.id)
        root.put("name", clean.name)
        root.put("version", clean.version)
        root.put("category", clean.category.name)
        if (clean.tags.isNotEmpty()) root.put("tags", JSONArray(clean.tags))
        if (clean.eraser) root.put("eraser", true)

        root.put(
            "tip",
            JSONObject().apply {
                put("shape", clean.tip.shape.name)
                put("size", clean.tip.size.toDouble())
                put("aspect", clean.tip.aspect.toDouble())
                put("angle", clean.tip.angleDeg.toDouble())
                put("roundness", clean.tip.roundness.toDouble())
                put("hardness", clean.tip.hardness.toDouble())
                put("alpha", clean.tip.alpha.toDouble())
                if (clean.tip.maskId != null) put("mask", clean.tip.maskId)
                if (clean.tip.shape == TipShape.POLYGON) put("sides", clean.tip.polygonSides)
                if (clean.tip.shape == TipShape.STAR) put("points", clean.tip.starPoints)
            }
        )
        root.put(
            "path",
            JSONObject().apply {
                put("spacing", clean.path.spacing.toDouble())
                put("minSpacingPx", clean.path.minSpacingPx.toDouble())
                if (clean.path.taperIn > 0f) put("taperIn", clean.path.taperIn.toDouble())
                if (clean.path.taperOut > 0f) put("taperOut", clean.path.taperOut.toDouble())
                if (clean.path.scatterRadius > 0f) put("scatterRadius", clean.path.scatterRadius.toDouble())
                if (clean.path.scatterCount > 1) put("scatterCount", clean.path.scatterCount)
                if (clean.path.jitterAlongPath > 0f) put("jitterAlongPath", clean.path.jitterAlongPath.toDouble())
                if (!clean.path.rotateToStroke) put("rotateToStroke", false)
            }
        )
        root.put(
            "dynamics",
            JSONObject().apply {
                put("size", encodeDynamic(clean.dynamics.size))
                put("flow", encodeDynamic(clean.dynamics.flow))
                put("opacity", encodeDynamic(clean.dynamics.opacity))
                put("angle", encodeDynamic(clean.dynamics.angle))
                put("scatter", encodeDynamic(clean.dynamics.scatter))
            }
        )
        root.put(
            "color",
            JSONObject().apply {
                if (clean.color.gradientEndArgb != null) put("gradientEndArgb", clean.color.gradientEndArgb)
                if (clean.color.hueJitter > 0f) put("hueJitter", clean.color.hueJitter.toDouble())
                if (clean.color.saturationJitter > 0f) put("saturationJitter", clean.color.saturationJitter.toDouble())
                if (clean.color.valueJitter > 0f) put("valueJitter", clean.color.valueJitter.toDouble())
            }
        )
        root.put(
            "texture",
            JSONObject().apply {
                if (clean.texture.assetId != null) put("assetId", clean.texture.assetId)
                put("scale", clean.texture.scale.toDouble())
                if (clean.texture.rotationDeg != 0f) put("rotation", clean.texture.rotationDeg.toDouble())
                put("depth", clean.texture.depth.toDouble())
                if (clean.texture.invert) put("invert", true)
                if (clean.texture.jitter > 0f) put("jitter", clean.texture.jitter.toDouble())
            }
        )
        root.put(
            "composite",
            JSONObject().apply {
                put("blend", clean.composite.blend.name)
                put("flow", clean.composite.flow.toDouble())
                if (clean.composite.buildup) put("buildup", true)
            }
        )
        return root
    }

    private fun encodeDynamic(dynamic: DynamicSpec): JSONObject = JSONObject().apply {
        put("base", dynamic.base.toDouble())
        dynamic.pressure?.let { put("pressure", JSONArray(it.values)) }
        dynamic.velocity?.let { put("velocity", JSONArray(it.values)) }
        if (dynamic.random > 0f) put("random", dynamic.random.toDouble())
    }

    fun decode(json: JSONObject): BrushSpec? {
        val id = json.optString("id").trim()
        if (id.isEmpty()) return null
        val tip = json.optJSONObject("tip")
        val path = json.optJSONObject("path")
        val dynamics = json.optJSONObject("dynamics")
        val color = json.optJSONObject("color")
        val texture = json.optJSONObject("texture")
        val composite = json.optJSONObject("composite")

        return BrushSpec(
            id = id,
            name = json.optString("name", id),
            version = json.optInt("version", 1),
            category = enumOrDefault(json.optString("category"), BrushCategory.INK),
            tags = json.optJSONArray("tags")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            } ?: emptyList(),
            tip = TipSpec(
                shape = enumOrDefault(tip?.optString("shape") ?: "", TipShape.CIRCLE),
                size = tip.float("size", 1f),
                aspect = tip.float("aspect", 1f),
                angleDeg = tip.float("angle", 0f),
                roundness = tip.float("roundness", 1f),
                hardness = tip.float("hardness", 1f),
                alpha = tip.float("alpha", 1f),
                maskId = tip?.optString("mask")?.takeIf { it.isNotBlank() },
                polygonSides = tip?.optInt("sides", 6) ?: 6,
                starPoints = tip?.optInt("points", 5) ?: 5
            ),
            path = PathSpec(
                spacing = path.float("spacing", 0.18f),
                minSpacingPx = path.float("minSpacingPx", 0.75f),
                taperIn = path.float("taperIn", 0f),
                taperOut = path.float("taperOut", 0f),
                scatterRadius = path.float("scatterRadius", 0f),
                scatterCount = path?.optInt("scatterCount", 1) ?: 1,
                jitterAlongPath = path.float("jitterAlongPath", 0f),
                rotateToStroke = path?.optBoolean("rotateToStroke", true) ?: true
            ),
            dynamics = DynamicsSpec(
                size = decodeDynamic(dynamics?.optJSONObject("size")),
                flow = decodeDynamic(dynamics?.optJSONObject("flow")),
                opacity = decodeDynamic(dynamics?.optJSONObject("opacity")),
                angle = decodeDynamic(dynamics?.optJSONObject("angle")),
                scatter = decodeDynamic(dynamics?.optJSONObject("scatter"))
            ),
            color = ColorSpec(
                gradientEndArgb = if (color?.has("gradientEndArgb") == true) color.optLong("gradientEndArgb") else null,
                hueJitter = color.float("hueJitter", 0f),
                saturationJitter = color.float("saturationJitter", 0f),
                valueJitter = color.float("valueJitter", 0f)
            ),
            texture = TextureSpec(
                assetId = texture?.optString("assetId")?.takeIf { it.isNotBlank() },
                scale = texture.float("scale", 1f),
                rotationDeg = texture.float("rotation", 0f),
                depth = texture.float("depth", 1f),
                invert = texture?.optBoolean("invert", false) ?: false,
                jitter = texture.float("jitter", 0f)
            ),
            composite = CompositeSpec(
                blend = enumOrDefault(composite?.optString("blend") ?: "", StampBlend.NORMAL),
                flow = composite.float("flow", 1f),
                buildup = composite?.optBoolean("buildup", false) ?: false
            ),
            eraser = json.optBoolean("eraser", false)
        ).sanitized()
    }

    private fun decodeDynamic(json: JSONObject?): DynamicSpec {
        if (json == null) return DynamicSpec()
        return DynamicSpec(
            base = json.float("base", 1f),
            pressure = json.optJSONArray("pressure")?.let { curve(it) },
            velocity = json.optJSONArray("velocity")?.let { curve(it) },
            random = json.float("random", 0f)
        )
    }

    private fun curve(array: JSONArray): Curve? {
        if (array.length() < 2) return null
        return Curve((0 until array.length()).map { array.optDouble(it, 1.0).toFloat() }).sanitized()
    }

    fun encodeDocument(spec: BrushSpec): String = JSONObject().apply {
        put("format", FORMAT)
        put("version", VERSION)
        put("brush", encode(spec))
    }.toString(2)

    fun decodeDocument(text: String): BrushSpec? = runCatching {
        val root = JSONObject(text)
        require(root.optString("format", FORMAT) == FORMAT) { "Not an EvoDraw brush file" }
        require(root.optInt("version", VERSION) in 1..VERSION) { "Unsupported brush version" }
        decode(root.getJSONObject("brush"))
    }.getOrNull()

    fun encodeArray(specs: Collection<BrushSpec>): JSONArray = JSONArray().apply {
        for (spec in specs) put(encode(spec))
    }

    fun decodeArray(array: JSONArray): List<BrushSpec> =
        (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { runCatching { decode(it) }.getOrNull() }
        }

    private fun JSONObject?.float(key: String, default: Float): Float =
        this?.optDouble(key, default.toDouble())?.toFloat() ?: default

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        try {
            if (name.isBlank()) default else enumValueOf<T>(name)
        } catch (_: IllegalArgumentException) {
            default
        }
}
