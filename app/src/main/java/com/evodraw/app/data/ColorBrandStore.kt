package com.evodraw.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * A saved colour bundle ("brand"): a named set of inks the artist keeps coming back to, either
 * mixed by hand or lifted from an image with [com.evodraw.app.model.ImagePalette].
 */
data class ColorBrand(
    val id: String,
    val name: String,
    val colors: List<Long>,
    val createdMs: Long = 0L
) {
    fun sanitized(): ColorBrand = copy(
        id = id.trim().ifEmpty { newId() },
        name = name.trim().ifEmpty { "Untitled brand" }.take(MAX_NAME),
        colors = colors.map { it and 0xFFFFFFFFL }.distinct().take(MAX_COLORS)
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("createdMs", createdMs)
        put("colors", JSONArray(colors.map { it.toString() }))
    }

    companion object {
        const val MAX_NAME = 40
        const val MAX_COLORS = 24
        const val EXTENSION = ".evobrand"

        fun newId(): String = "brand." + UUID.randomUUID().toString().take(8)

        fun fromJson(raw: String): ColorBrand? = runCatching {
            val obj = JSONObject(raw)
            val array = obj.optJSONArray("colors") ?: JSONArray()
            val colors = (0 until array.length()).mapNotNull { index ->
                val text = array.optString(index, "")
                text.toLongOrNull()
            }
            ColorBrand(
                id = obj.optString("id", newId()),
                name = obj.optString("name", "Untitled brand"),
                colors = colors,
                createdMs = obj.optLong("createdMs", 0L)
            ).sanitized()
        }.getOrNull()
    }
}

/**
 * On-device storage for colour brands: one small JSON file per brand, written through a temp
 * file plus rename so a crash never leaves a half-written palette behind.
 */
class ColorBrandStore(private val dir: File) {

    fun list(): List<ColorBrand> {
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(ColorBrand.EXTENSION) } ?: return emptyList()
        return files.mapNotNull { file -> runCatching { file.readText() }.getOrNull()?.let(ColorBrand::fromJson) }
            .sortedBy { it.name.lowercase() }
    }

    fun save(brand: ColorBrand): ColorBrand {
        val clean = brand.sanitized()
        dir.mkdirs()
        val target = fileFor(clean.id)
        val temp = File(dir, clean.id + ".tmp")
        temp.writeText(clean.toJson().toString())
        if (!temp.renameTo(target)) {
            target.writeText(temp.readText())
            temp.delete()
        }
        return clean
    }

    fun delete(id: String): Boolean = fileFor(id).delete()

    fun fileFor(id: String): File = File(dir, id.trim().ifEmpty { "brand.unnamed" } + ColorBrand.EXTENSION)

    companion object {
        const val DIRECTORY = "brands"

        fun forDirectory(parent: File): ColorBrandStore = ColorBrandStore(File(parent, DIRECTORY))

        fun defaultBrands(): List<ColorBrand> = listOf(
            ColorBrand(
                id = "brand.ink",
                name = "Ink & Wash",
                colors = listOf(0xFF111318L, 0xFF2F3542L, 0xFF57606FL, 0xFF9AA5B1L, 0xFF5B5CE2L)
            ),
            ColorBrand(
                id = "brand.sunset",
                name = "Sunset",
                colors = listOf(0xFFF94144L, 0xFFF3722CL, 0xFFF8961EL, 0xFFF9C74FL, 0xFF577590L)
            )
        )
    }
}
