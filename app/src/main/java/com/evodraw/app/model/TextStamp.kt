package com.evodraw.app.model

/**
 * A text stamp placed on a layer. Pure data (no Android imports) so it stays
 * unit-testable; renderers map [fontStyle] (an [EvoFontOption] name) to a Typeface.
 */
data class CanvasText(
    val id: Long,
    val text: String,
    val x: Float,
    val y: Float,
    val sizePx: Float,
    val colorArgb: Long,
    val alpha: Float = 1f,
    val fontStyle: String = "SANS"
)

/**
 * Approximate on-canvas bounds of a text stamp (top-left anchored).
 * Average glyph width ≈ 0.55 em, line height ≈ 1.25 em.
 */
fun textBounds(t: CanvasText): Bounds = Bounds(
    minX = t.x,
    minY = t.y,
    maxX = t.x + t.text.length * t.sizePx * 0.55f,
    maxY = t.y + t.sizePx * 1.25f
)

/** Topmost (last placed) text stamp under a point, or null. */
fun textAtPoint(texts: List<CanvasText>, x: Float, y: Float): CanvasText? =
    texts.lastOrNull { textBounds(it).containsPadded(x, y, 4f) }

/** Escapes text for embedding inside an XML/SVG element. */
fun escapeXmlText(s: String): String = s
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
