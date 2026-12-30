package com.evodraw.app.io

import android.content.Context
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.BlendMode
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.brush.BrushRegistry
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.brush.BrushStamper
import com.evodraw.app.model.brush.StampBlend
import com.evodraw.app.model.brush.StampPainter
import com.evodraw.app.model.Layer
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.arrowHead
import com.evodraw.app.model.arrowHeadLength
import com.evodraw.app.model.regularPolygonVertices
import com.evodraw.app.model.starVertices
import com.evodraw.app.model.StrokePoint
import com.evodraw.app.model.pressureWidthFactor
import com.evodraw.app.model.strokeHasPressure
import com.evodraw.app.model.escapeXmlText
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Exports the drawing as a standalone SVG document. Pure string building (no Android
 * imports) so it is fully unit-testable on the JVM. Eraser strokes are approximated
 * with the canvas background color (SVG has no compositing erase). */
object SvgExporter {

    private const val MAX_SPRAY_CIRCLES = 20_000

    fun exportSvg(
        context: Context,
        width: Int,
        height: Int,
        layers: List<Layer>,
        canvasBackgroundArgb: Long,
        canvasPattern: CanvasPattern,
        backgroundImageBase64Jpeg: String? = null,
        backgroundImageAlpha: Float = 1f,
        guideSpacingPx: Float = 48f
    ): String {
        val bgHex = hex(canvasBackgroundArgb)
        val sb = StringBuilder(64 * 1024)
        sb.append("""<?xml version="1.0" encoding="UTF-8"?>""")
        sb.append("\n")
        sb.append("""<svg xmlns="http://www.w3.org/2000/svg" width="$width" height="$height" viewBox="0 0 $width $height">""")
        sb.append("\n")
        sb.append("""<rect width="$width" height="$height" fill="$bgHex"/>""")
        sb.append("\n")
        appendPattern(sb, canvasPattern, width, height, canvasBackgroundArgb, guideSpacingPx)
        if (!backgroundImageBase64Jpeg.isNullOrBlank()) {
            val op = fmt(backgroundImageAlpha.coerceIn(0f, 1f))
            sb.append("""<image href="data:image/jpeg;base64,$backgroundImageBase64Jpeg" x="0" y="0" width="$width" height="$height" opacity="$op" preserveAspectRatio="none"/>""")
            sb.append("\n")
        }

        for (layer in layers) {
            if (!layer.visible) continue
            val cssBlend = when (layer.blendMode) {
                BlendMode.NORMAL -> null
                BlendMode.MULTIPLY -> "multiply"
                BlendMode.SCREEN -> "screen"
                BlendMode.ADD -> "plus-lighter"
                BlendMode.DARKEN -> "darken"
                BlendMode.LIGHTEN -> "lighten"
            }
            val styleAttr = cssBlend?.let { """ style="mix-blend-mode:$it"""" } ?: ""
            sb.append("""<g opacity="${fmt(layer.opacity.coerceIn(0.05f, 1f))}"$styleAttr>""")
            sb.append("\n")
            for (stroke in layer.strokes) {
                appendStroke(sb, context, stroke, bgHex)
            }
            for (text in layer.texts) {
                if (text.text.isEmpty()) continue
                val fam = when (text.fontStyle) {
                    "SERIF" -> "serif"
                    "MONO" -> "monospace"
                    "DISPLAY" -> "cursive"
                    else -> "sans-serif"
                }
                sb.append("""<text x="${fmt(text.x)}" y="${fmt(text.y + text.sizePx)}" font-size="${fmt(text.sizePx)}" font-family="$fam" fill="${hex(text.colorArgb)}" fill-opacity="${fmt(text.alpha.coerceIn(0.05f, 1f))}">${escapeXmlText(text.text)}</text>""")
                sb.append("\n")
            }
            sb.append("</g>\n")
        }
        sb.append("</svg>\n")
        return sb.toString()
    }

    private fun appendPattern(
        sb: StringBuilder,
        pattern: CanvasPattern,
        width: Int,
        height: Int,
        bgArgb: Long,
        guideSpacingPx: Float = 48f
    ) {
        if (pattern == CanvasPattern.SOLID) return
        val sp = guideSpacingPx.coerceIn(12f, 120f)
        val spFmt = fmt(sp)
        val spHalfFmt = fmt(sp * 1.5f)
        val lum = luminance(bgArgb)
        val guide = if (lum < 0.45f) "#FFFFFF" else "#000000"
        val guideOpacity = if (lum < 0.45f) 0.14 else 0.11
        when (pattern) {
            CanvasPattern.SOLID -> Unit
            CanvasPattern.DOT_GRID -> {
                sb.append("""<defs><pattern id="p" width="$spFmt" height="$spFmt" patternUnits="userSpaceOnUse"><circle cx="$spFmt" cy="$spFmt" r="2.2" fill="$guide" fill-opacity="$guideOpacity"/></pattern></defs>""")
                sb.append("\n")
                sb.append("""<rect width="$width" height="$height" fill="url(#p)"/>""")
            }
            CanvasPattern.SQUARE_GRID -> {
                sb.append("""<defs><pattern id="p" width="$spFmt" height="$spFmt" patternUnits="userSpaceOnUse"><path d="M$spFmt 0H0V$spFmt" fill="none" stroke="$guide" stroke-opacity="$guideOpacity" stroke-width="1"/></pattern></defs>""")
                sb.append("\n")
                sb.append("""<rect width="$width" height="$height" fill="url(#p)"/>""")
            }
            CanvasPattern.RULED -> {
                sb.append("""<defs><pattern id="p" width="$spFmt" height="$spHalfFmt" patternUnits="userSpaceOnUse"><line x1="0" y1="$spHalfFmt" x2="$spFmt" y2="$spHalfFmt" stroke="$guide" stroke-opacity="$guideOpacity" stroke-width="1.2"/></pattern></defs>""")
                sb.append("\n")
                sb.append("""<rect width="$width" height="$height" fill="url(#p)"/>""")
            }
        }
        sb.append("\n")
    }

    /** Stamp-engine export: one ellipse/polygon per dab, matching the on-screen dabs exactly. */
    private fun appendEngineStamps(
        context: Context,
        sb: StringBuilder,
        stroke: DrawStroke,
        spec: BrushSpec,
        color: String,
        bgHex: String
    ) {
        val stamps = BrushStamper.plan(stroke, spec)
        if (stamps.isEmpty()) return
        val eraser = StampPainter.isEraser(stroke, spec)
        val strokeAlpha = stroke.alpha.coerceIn(0.05f, 1f)
        val cssBlend = if (eraser) null else spec.composite.blend.toCssBlend()
        sb.append("<g")
        cssBlend?.let { sb.append(""" style="mix-blend-mode:$it"""") }
        sb.append(">\n")
        for (stamp in stamps) {
            for (dab in StampPainter.dabs(context, stroke, spec, stamp)) {
                val fill = if (eraser) bgHex else hex(dab.colorArgb)
                val opacity = fmt((dab.alpha * strokeAlpha).coerceIn(0f, 1f))
                val tip = dab.draw
                if (tip.isEllipse) {
                    sb.append(
                        """<ellipse cx="${fmt(tip.cx)}" cy="${fmt(tip.cy)}" rx="${fmt(tip.rx)}" ry="${fmt(tip.ry)}"""" +
                            """ transform="rotate(${fmt(tip.angleDeg)} ${fmt(tip.cx)} ${fmt(tip.cy)})"""" +
                            """ fill="$fill" fill-opacity="$opacity"/>"""
                    )
                } else if (tip.hasMask) {
                    // For textured tips, emit as a pattern-filled ellipse (closest SVG equivalent)
                    // Note: SVG doesn't easily support arbitrary alpha masks; we fall back to the
                    // ellipse shape with the mask's average opacity as a reasonable approximation.
                    sb.append(
                        """<ellipse cx="${fmt(tip.cx)}" cy="${fmt(tip.cy)}" rx="${fmt(tip.rx)}" ry="${fmt(tip.ry)}"""" +
                            """ transform="rotate(${fmt(tip.angleDeg)} ${fmt(tip.cx)} ${fmt(tip.cy)})"""" +
                            """ fill="$fill" fill-opacity="${opacity}"/>"""
                    )
                } else {
                    val points = StringBuilder()
                    for (i in tip.xs.indices) {
                        if (i > 0) points.append(' ')
                        points.append(fmt(tip.xs[i])).append(',').append(fmt(tip.ys[i]))
                    }
                    sb.append("""<polygon points="$points" fill="$fill" fill-opacity="$opacity"/>""")
                }
            }
        }
        sb.append("</g>\n")
    }

    private fun StampBlend.toCssBlend(): String? = when (this) {
        StampBlend.NORMAL -> null
        StampBlend.MULTIPLY -> "multiply"
        StampBlend.SCREEN -> "screen"
        StampBlend.ADD -> "plus-lighter"
        StampBlend.DARKEN -> "darken"
        StampBlend.LIGHTEN -> "lighten"
    }

    private fun appendStroke(sb: StringBuilder, context: Context, stroke: DrawStroke, bgHex: String) {
        val pts = stroke.points
        if (pts.isEmpty()) return
        val color = if (stroke.brushType == BrushType.ERASER) bgHex else hex(stroke.colorArgb)
        val alpha = stroke.alpha.coerceIn(0.05f, 1f)
        val w = stroke.strokeWidth

        BrushRegistry.find(stroke.brushId)?.let { spec ->
            appendEngineStamps(context, sb, stroke, spec, color, bgHex)
            return
        }

        // Gradient strokes reference a per-stroke <linearGradient> def instead of a flat color
        val gradRef = if (stroke.brushType == BrushType.GRADIENT) {
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            for (pt in pts) {
                minX = min(minX, pt.x)
                minY = min(minY, pt.y)
                maxX = max(maxX, pt.x)
                maxY = max(maxY, pt.y)
            }
            val id = "lg${stroke.id}"
            val endHex = stroke.gradientColorArgb?.let { hex(it) } ?: blendToWhite(stroke.colorArgb, 0.65f)
            sb.append("""<defs><linearGradient id="$id" gradientUnits="userSpaceOnUse" x1="${fmt(minX)}" y1="${fmt(minY)}" x2="${fmt(max(maxX, minX + 1f))}" y2="${fmt(max(maxY, minY + 1f))}"><stop offset="0" stop-color="$color" stop-opacity="${fmt(alpha)}"/><stop offset="1" stop-color="$endHex" stop-opacity="${fmt(alpha)}"/></linearGradient></defs>""")
            sb.append("\n")
            "url(#$id)"
        } else color

        if (stroke.filled) {
            if (pts.size >= 3) {
                sb.append("""<path d="${pathData(pts)}Z" fill="$color" fill-opacity="${fmt(alpha)}" stroke="none"/>""")
                sb.append("\n")
            }
            return
        }

        if (stroke.shapeTool != ShapeTool.FREEHAND && pts.size >= 2) {
            val (x1, y1) = pts.first()
            val (x2, y2) = pts.last()
            val left = min(x1, x2)
            val top = min(y1, y2)
            val right = max(x1, x2)
            val bottom = max(y1, y2)
            val common = strokeAttrs(stroke, gradRef, alpha)
            when (stroke.shapeTool) {
                ShapeTool.FREEHAND -> Unit
                ShapeTool.LINE -> sb.append("""<line x1="${fmt(x1)}" y1="${fmt(y1)}" x2="${fmt(x2)}" y2="${fmt(y2)}" $common/>""")
                ShapeTool.RECTANGLE -> sb.append("""<rect x="${fmt(left)}" y="${fmt(top)}" width="${fmt(right - left)}" height="${fmt(bottom - top)}" fill="none" $common/>""")
                ShapeTool.CIRCLE -> sb.append("""<ellipse cx="${fmt((left + right) / 2f)}" cy="${fmt((top + bottom) / 2f)}" rx="${fmt((right - left) / 2f)}" ry="${fmt((bottom - top) / 2f)}" fill="none" $common/>""")
                ShapeTool.POLYGON, ShapeTool.STAR -> {
                    val cx = (left + right) / 2f
                    val cy = (top + bottom) / 2f
                    val rx = (right - left) / 2f
                    val ry = (bottom - top) / 2f
                    val verts = when (stroke.shapeTool) {
                        ShapeTool.POLYGON -> regularPolygonVertices(cx, cy, rx, ry, sides = 6)
                        else -> starVertices(cx, cy, rx, ry, points = 5)
                    }
                    val ptsAttr = verts.joinToString(" ") { (x, y) -> "${fmt(x)},${fmt(y)}" }
                    sb.append("""<polygon points="$ptsAttr" fill="none" $common/>""")
                }
                ShapeTool.ARROW -> {
                    val (tip, barbL, barbR) = arrowHead(x1 to y1, x2 to y2, arrowHeadLength(stroke.strokeWidth))
                    sb.append("""<path d="M ${fmt(x1)} ${fmt(y1)} L ${fmt(x2)} ${fmt(y2)} M ${fmt(barbL.first)} ${fmt(barbL.second)} L ${fmt(tip.first)} ${fmt(tip.second)} L ${fmt(barbR.first)} ${fmt(barbR.second)}" fill="none" $common/>""")
                }
            }
            sb.append("\n")
            return
        }

        when (stroke.brushType) {
            BrushType.SPRAY -> appendSpray(sb, stroke, color)
            BrushType.GLOW -> appendGlow(sb, stroke, color, alpha)
            BrushType.CALLIGRAPHY -> {
                // Approximate the nib with a wide butt-cap stroke
                appendPath(sb, stroke, color, alpha * 1f, w * 1.35f, cap = "butt", dash = false)
            }
            else -> {
                val markerAlpha = if (stroke.brushType == BrushType.MARKER) (alpha * 0.65f).coerceIn(0.05f, 0.85f) else alpha
                val markerWidth = if (stroke.brushType == BrushType.MARKER) w * 1.25f else w
                val cap = if (stroke.brushType == BrushType.MARKER) "square" else "round"
                // SVG paths cannot vary width along their length — emit one <line> per
                // segment when the stroke carries pressure data
                if (strokeHasPressure(stroke) && pts.size > 1 &&
                    stroke.brushType != BrushType.DASHED && stroke.brushType != BrushType.ERASER &&
                    stroke.brushType != BrushType.GRADIENT
                ) {
                    for (i in 1 until pts.size) {
                        val p0 = pts[i - 1]
                        val p1 = pts[i]
                        val segW = markerWidth * (pressureWidthFactor(p0.pressure) + pressureWidthFactor(p1.pressure)) * 0.5f
                        sb.append("""<line x1="${fmt(p0.x)}" y1="${fmt(p0.y)}" x2="${fmt(p1.x)}" y2="${fmt(p1.y)}" stroke="$color" stroke-opacity="${fmt(markerAlpha)}" stroke-width="${fmt(segW)}" stroke-linecap="round"/>""")
                        sb.append("\n")
                    }
                } else {
                    appendPath(sb, stroke, gradRef, markerAlpha, markerWidth, cap = cap, dash = stroke.brushType == BrushType.DASHED)
                }
            }
        }
    }

    private fun appendPath(
        sb: StringBuilder,
        stroke: DrawStroke,
        paint: String,
        alpha: Float,
        width: Float,
        cap: String,
        dash: Boolean
    ) {
        val pts = stroke.points
        val attrs = strokeAttrs(stroke, paint, alpha, width, cap, dash)
        if (pts.size == 1) {
            sb.append("""<circle cx="${fmt(pts[0].x)}" cy="${fmt(pts[0].y)}" r="${fmt(width / 2f)}" fill="$paint" fill-opacity="${fmt(alpha)}"/>""")
        } else {
            sb.append("""<path d="${pathData(pts)}" fill="none" $attrs/>""")
        }
        sb.append("\n")
    }

    private fun appendGlow(sb: StringBuilder, stroke: DrawStroke, color: String, alpha: Float) {
        val pts = stroke.points
        val core = blendToWhite(stroke.colorArgb, 0.55f)
        if (pts.size == 1) {
            val (x, y) = pts[0]
            sb.append("""<circle cx="${fmt(x)}" cy="${fmt(y)}" r="${fmt(stroke.strokeWidth * 1.25f)}" fill="$color" fill-opacity="${fmt(alpha * 0.22f)}"/>""")
            sb.append("\n")
            sb.append("""<circle cx="${fmt(x)}" cy="${fmt(y)}" r="${fmt(stroke.strokeWidth * 0.8f)}" fill="$color" fill-opacity="${fmt(alpha * 0.42f)}"/>""")
            sb.append("\n")
            sb.append("""<circle cx="${fmt(x)}" cy="${fmt(y)}" r="${fmt(stroke.strokeWidth * 0.4f)}" fill="$core" fill-opacity="${fmt(alpha)}"/>""")
        } else {
            val d = pathData(pts)
            sb.append("""<path d="$d" fill="none" stroke="$color" stroke-opacity="${fmt(alpha * 0.22f)}" stroke-width="${fmt(stroke.strokeWidth * 2.5f)}" stroke-linecap="round" stroke-linejoin="round"/>""")
            sb.append("\n")
            sb.append("""<path d="$d" fill="none" stroke="$color" stroke-opacity="${fmt(alpha * 0.42f)}" stroke-width="${fmt(stroke.strokeWidth * 1.6f)}" stroke-linecap="round" stroke-linejoin="round"/>""")
            sb.append("\n")
            sb.append("""<path d="$d" fill="none" stroke="$core" stroke-opacity="${fmt(alpha)}" stroke-width="${fmt(stroke.strokeWidth * 0.68f)}" stroke-linecap="round" stroke-linejoin="round"/>""")
        }
        sb.append("\n")
    }

    private fun appendSpray(sb: StringBuilder, stroke: DrawStroke, color: String) {
        val radius = stroke.strokeWidth * 1.45f
        val particleCount = max(10, (stroke.strokeWidth * 1.1f).toInt())
        val dotRadius = max(1.2f, stroke.strokeWidth * 0.08f)
        var emitted = 0
        for (i in stroke.points.indices) {
            if (emitted >= MAX_SPRAY_CIRCLES) return
            val p = stroke.points[i]
            val rng = Random(stroke.spraySeed xor (i * 7919))
            for (n in 0 until particleCount) {
                if (emitted >= MAX_SPRAY_CIRCLES) return
                val angle = rng.nextDouble(0.0, 2.0 * kotlin.math.PI)
                val dist = rng.nextDouble(0.0, 1.0) * rng.nextDouble(0.25, 1.0) * radius
                val dx = (cos(angle) * dist).toFloat()
                val dy = (sin(angle) * dist).toFloat()
                val alphaScale = (1f - (dist / radius).toFloat() * 0.65f).coerceIn(0.15f, 1f)
                val a = (stroke.alpha * alphaScale).coerceIn(0.03f, 1f)
                sb.append("""<circle cx="${fmt(p.x + dx)}" cy="${fmt(p.y + dy)}" r="${fmt(dotRadius)}" fill="$color" fill-opacity="${fmt(a)}"/>""")
                sb.append("\n")
                emitted++
            }
        }
    }

    private fun strokeAttrs(
        stroke: DrawStroke,
        paint: String,
        alpha: Float,
        width: Float = stroke.strokeWidth,
        cap: String = "round",
        dash: Boolean = false
    ): String {
        val dashAttr = if (dash) {
            val d = max(8f, stroke.strokeWidth * 2f)
            val g = max(6f, stroke.strokeWidth * 1.4f)
            """ stroke-dasharray="${fmt(d)},${fmt(g)}""""
        } else ""
        return """stroke="$paint" stroke-opacity="${fmt(alpha)}" stroke-width="${fmt(width)}" stroke-linecap="$cap" stroke-linejoin="round"$dashAttr"""
    }

    private fun pathData(points: List<StrokePoint>): String {
        val sb = StringBuilder(points.size * 16)
        sb.append("M${fmt(points[0].x)},${fmt(points[0].y)}")
        for (i in 1 until points.size - 1) {
            val p0 = points[i]
            val p1 = points[i + 1]
            sb.append(" Q${fmt(p0.x)},${fmt(p0.y)} ${fmt((p0.x + p1.x) / 2f)},${fmt((p0.y + p1.y) / 2f)}")
        }
        val last = points.last()
        sb.append(" L${fmt(last.x)},${fmt(last.y)}")
        return sb.toString()
    }

    private fun hex(argb: Long): String = String.format("#%06X", argb and 0xFFFFFFL)

    private fun blendToWhite(argb: Long, amount: Float): String {
        val r = (red(argb) + (255 - red(argb)) * amount).roundToInt().coerceIn(0, 255)
        val g = (green(argb) + (255 - green(argb)) * amount).roundToInt().coerceIn(0, 255)
        val b = (blue(argb) + (255 - blue(argb)) * amount).roundToInt().coerceIn(0, 255)
        return String.format("#%02X%02X%02X", r, g, b)
    }

    private fun red(argb: Long) = ((argb shr 16) and 0xFF).toInt()
    private fun green(argb: Long) = ((argb shr 8) and 0xFF).toInt()
    private fun blue(argb: Long) = (argb and 0xFF).toInt()

    private fun luminance(argb: Long): Float {
        val r = red(argb) / 255f
        val g = green(argb) / 255f
        val b = blue(argb) / 255f
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    private fun fmt(v: Float): String {
        val s = String.format("%.2f", v)
        return if (s.endsWith(".00")) s.dropLast(3) else s.trimEnd('0').trimEnd('.')
    }
}