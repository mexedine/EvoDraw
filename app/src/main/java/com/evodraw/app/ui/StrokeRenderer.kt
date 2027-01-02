package com.evodraw.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.brush.BrushRegistry
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.brush.BrushStamper
import com.evodraw.app.model.brush.StampBlend
import com.evodraw.app.model.brush.StampPainter
import com.evodraw.app.model.brush.StampGeometry
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.arrowHead
import com.evodraw.app.model.arrowHeadLength
import com.evodraw.app.model.regularPolygonVertices
import com.evodraw.app.model.starVertices
import com.evodraw.app.model.StrokePoint
import com.evodraw.app.model.pressureWidthFactor
import com.evodraw.app.model.strokeHasPressure
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

fun DrawScope.drawCanvasPattern(
    backgroundColor: Color,
    pattern: CanvasPattern,
    width: Float,
    height: Float,
    startX: Float = 0f,
    startY: Float = 0f,
    spacingPx: Float = 48f
) {
    drawRect(
        color = backgroundColor,
        topLeft = Offset(startX, startY),
        size = Size(width, height)
    )
    if (pattern == CanvasPattern.SOLID) return

    val luminance = 0.299f * backgroundColor.red +
        0.587f * backgroundColor.green +
        0.114f * backgroundColor.blue
    val guideColor = if (luminance < 0.45f) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.11f)
    }

    val spacing = spacingPx.coerceIn(12f, 120f)
    val endX = startX + width
    val endY = startY + height
    val firstX = kotlin.math.floor(startX / spacing) * spacing
    val firstY = kotlin.math.floor(startY / spacing) * spacing

    when (pattern) {
        CanvasPattern.SOLID -> Unit
        CanvasPattern.DOT_GRID -> {
            var x = firstX
            while (x <= endX) {
                var y = firstY
                while (y <= endY) {
                    drawCircle(color = guideColor, radius = 2.2f, center = Offset(x, y))
                    y += spacing
                }
                x += spacing
            }
        }
        CanvasPattern.SQUARE_GRID -> {
            var x = firstX
            while (x <= endX) {
                drawLine(guideColor, Offset(x, startY), Offset(x, endY), strokeWidth = 1f)
                x += spacing
            }
            var y = firstY
            while (y <= endY) {
                drawLine(guideColor, Offset(startX, y), Offset(endX, y), strokeWidth = 1f)
                y += spacing
            }
        }
        CanvasPattern.RULED -> {
            var y = firstY + spacing * 0.5f
            while (y <= endY) {
                drawLine(guideColor, Offset(startX, y), Offset(endX, y), strokeWidth = 1.2f)
                y += spacing
            }
        }
    }
}

/** Draws a stroke segment-by-segment so each segment's width follows the local pressure.
 * Used only when the stroke actually carries pressure data; otherwise the single-width
 * smooth path is both prettier and cheaper. */
private fun DrawScope.drawPressureSegments(
    pts: List<StrokePoint>,
    color: Color,
    baseWidth: Float
) {
    for (i in 1 until pts.size) {
        val a = pts[i - 1]
        val b = pts[i]
        val w = baseWidth * (pressureWidthFactor(a.pressure) + pressureWidthFactor(b.pressure)) * 0.5f
        drawLine(color, Offset(a.x, a.y), Offset(b.x, b.y), strokeWidth = w, cap = StrokeCap.Round)
    }
}

/** Stamp-engine preview. Same dabs as the bitmap and SVG backends, so what the finger sees during
 * the stroke is what gets committed and exported. */
private fun DrawScope.drawEngineStamps(context: Context, stroke: DrawStroke, spec: BrushSpec) {
    val stamps = BrushStamper.plan(stroke, spec)
    if (stamps.isEmpty()) return
    val eraser = StampPainter.isEraser(stroke, spec)
    val strokeAlpha = stroke.alpha.coerceIn(0.05f, 1f)
    val blend = if (eraser) BlendMode.Clear else spec.composite.blend.toComposeBlendMode()
    for (stamp in stamps) {
        for (dab in StampPainter.dabs(context, stroke, spec, stamp)) {
            val color = Color(dab.colorArgb.toInt()).copy(alpha = (dab.alpha * strokeAlpha).coerceIn(0f, 1f))
            val tip = dab.draw
            if (tip.hasMask) {
                // Textured tip: stamp the color through the alpha mask
                drawTextureTip(tip, color, blend)
            } else if (tip.isEllipse) {
                rotate(degrees = tip.angleDeg, pivot = Offset(tip.cx, tip.cy)) {
                    drawOval(
                        color = color,
                        topLeft = Offset(tip.cx - tip.rx, tip.cy - tip.ry),
                        size = Size(tip.rx * 2f, tip.ry * 2f),
                        blendMode = blend
                    )
                }
            } else {
                val path = Path().apply {
                    moveTo(tip.xs[0], tip.ys[0])
                    for (i in 1 until tip.xs.size) lineTo(tip.xs[i], tip.ys[i])
                    close()
                }
                drawPath(path, color, blendMode = blend)
            }
        }
    }
}

/** Draws a textured tip by filling the tip bounds with color, then masking with the alpha bitmap. */
private fun DrawScope.drawTextureTip(
    tip: StampGeometry.TipDraw,
    color: Color,
    blendMode: BlendMode
) {
    tip.maskBitmap?.let { mask ->
        val rect = androidx.compose.ui.geometry.Rect(
            left = tip.cx - tip.rx,
            top = tip.cy - tip.ry,
            right = tip.cx + tip.rx,
            bottom = tip.cy + tip.ry
        )
        // Draw the solid color first
        drawRect(
            color = color,
            topLeft = rect.topLeft,
            size = rect.size,
            blendMode = blendMode
        )
        // Then apply the mask as alpha (DstIn keeps the color only where the mask is opaque)
        val maskImage = mask.asImageBitmap()
        drawImage(
            image = maskImage,
            dstOffset = androidx.compose.ui.unit.IntOffset(rect.left.toInt(), rect.top.toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(rect.width.toInt(), rect.height.toInt()),
            blendMode = BlendMode.DstIn
        )
    }
}

private fun StampBlend.toComposeBlendMode(): BlendMode = when (this) {
    StampBlend.NORMAL -> BlendMode.SrcOver
    StampBlend.MULTIPLY -> BlendMode.Multiply
    StampBlend.SCREEN -> BlendMode.Screen
    StampBlend.ADD -> BlendMode.Plus
    StampBlend.DARKEN -> BlendMode.Darken
    StampBlend.LIGHTEN -> BlendMode.Lighten
}

fun DrawScope.drawEvoStroke(context: Context, stroke: DrawStroke) {
    val pts = stroke.points
    if (pts.isEmpty()) return

    val baseColor = Color(stroke.colorArgb.toInt()).copy(alpha = stroke.alpha.coerceIn(0.05f, 1f))

    // Flood-fill result: fill the closed polygon instead of stroking it
    if (stroke.filled) {
        if (pts.size >= 3) {
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                close()
            }
            drawPath(path, baseColor)
        } else if (pts.size == 1) {
            drawCircle(baseColor, radius = stroke.strokeWidth / 2f, center = Offset(pts[0].x, pts[0].y))
        }
        return
    }

    if (stroke.shapeTool != ShapeTool.FREEHAND && pts.size >= 2) {
        drawShapeStroke(stroke, baseColor)
        return
    }

    BrushRegistry.find(stroke.brushId)?.let { spec ->
        drawEngineStamps(context, stroke, spec)
        return
    }

    when (stroke.brushType) {
        BrushType.ERASER -> {
            if (pts.size == 1) {
                drawCircle(
                    color = Color.Transparent,
                    radius = stroke.strokeWidth / 2f,
                    center = Offset(pts[0].x, pts[0].y),
                    blendMode = BlendMode.Clear
                )
            } else {
                val path = buildSmoothPath(pts)
                drawPath(
                    path = path,
                    color = Color.Transparent,
                    style = Stroke(
                        width = stroke.strokeWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    ),
                    blendMode = BlendMode.Clear
                )
            }
        }

        BrushType.PEN -> {
            if (pts.size == 1) {
                drawCircle(
                    color = baseColor,
                    radius = stroke.strokeWidth / 2f * pressureWidthFactor(pts[0].pressure),
                    center = Offset(pts[0].x, pts[0].y)
                )
            } else if (strokeHasPressure(stroke)) {
                drawPressureSegments(pts, baseColor, stroke.strokeWidth)
            } else {
                drawPath(
                    path = buildSmoothPath(pts),
                    color = baseColor,
                    style = Stroke(
                        width = stroke.strokeWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        BrushType.MARKER -> {
            val markerColor = baseColor.copy(alpha = (stroke.alpha * 0.65f).coerceIn(0.05f, 0.85f))
            if (pts.size == 1) {
                drawRect(
                    color = markerColor,
                    topLeft = Offset(
                        pts[0].x - stroke.strokeWidth / 2f,
                        pts[0].y - stroke.strokeWidth / 2f
                    ),
                    size = Size(stroke.strokeWidth, stroke.strokeWidth)
                )
            } else if (strokeHasPressure(stroke)) {
                drawPressureSegments(pts, markerColor, stroke.strokeWidth * 1.25f)
            } else {
                drawPath(
                    path = buildSmoothPath(pts),
                    color = markerColor,
                    style = Stroke(
                        width = stroke.strokeWidth * 1.25f,
                        cap = StrokeCap.Square,
                        join = StrokeJoin.Bevel
                    )
                )
            }
        }

        BrushType.CALLIGRAPHY -> {
            drawCalligraphy(stroke, baseColor)
        }

        BrushType.SPRAY -> {
            drawSpray(stroke, baseColor)
        }

        BrushType.DASHED -> {
            val dash = max(8f, stroke.strokeWidth * 2.0f)
            val gap = max(6f, stroke.strokeWidth * 1.4f)
            val effect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f)
            if (pts.size == 1) {
                drawCircle(
                    color = baseColor,
                    radius = stroke.strokeWidth / 2f,
                    center = Offset(pts[0].x, pts[0].y)
                )
            } else {
                drawPath(
                    path = buildSmoothPath(pts),
                    color = baseColor,
                    style = Stroke(
                        width = stroke.strokeWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                        pathEffect = effect
                    )
                )
            }
        }

        BrushType.GRADIENT -> {
            val (minX, minY, maxX, maxY) = ptsBounds(pts)
            val brush = gradientBrushFor(stroke, baseColor, minX, minY, maxX, maxY)
                ?: SolidColor(baseColor)
            if (pts.size == 1) {
                drawCircle(
                    brush = brush,
                    radius = stroke.strokeWidth / 2f,
                    center = Offset(pts[0].x, pts[0].y)
                )
            } else {
                drawPath(
                    path = buildSmoothPath(pts),
                    brush = brush,
                    style = Stroke(
                        width = stroke.strokeWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }

        BrushType.GLOW -> {
            val coreColor = lerp(baseColor, Color.White, 0.55f).copy(alpha = stroke.alpha)
            val outerGlow = baseColor.copy(alpha = (stroke.alpha * 0.22f).coerceIn(0.03f, 0.35f))
            val midGlow = baseColor.copy(alpha = (stroke.alpha * 0.42f).coerceIn(0.05f, 0.55f))
            if (pts.size == 1) {
                val c = Offset(pts[0].x, pts[0].y)
                drawCircle(outerGlow, radius = stroke.strokeWidth * 1.25f, center = c)
                drawCircle(midGlow, radius = stroke.strokeWidth * 0.8f, center = c)
                drawCircle(coreColor, radius = stroke.strokeWidth * 0.4f, center = c)
            } else {
                val path = buildSmoothPath(pts)
                drawPath(
                    path = path,
                    color = outerGlow,
                    style = Stroke(
                        width = stroke.strokeWidth * 2.5f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                drawPath(
                    path = path,
                    color = midGlow,
                    style = Stroke(
                        width = stroke.strokeWidth * 1.6f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                drawPath(
                    path = path,
                    color = coreColor,
                    style = Stroke(
                        width = stroke.strokeWidth * 0.68f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

private fun ptsBounds(pts: List<StrokePoint>): List<Float> {
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    for (p in pts) {
        minX = min(minX, p.x)
        minY = min(minY, p.y)
        maxX = max(maxX, p.x)
        maxY = max(maxY, p.y)
    }
    return listOf(minX, minY, maxX, maxY)
}

/** Two-color diagonal gradient across the stroke bounds, or null for non-gradient strokes. */
private fun gradientBrushFor(
    stroke: DrawStroke,
    baseColor: Color,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float
): Brush? {
    if (stroke.brushType != BrushType.GRADIENT) return null
    val end = stroke.gradientColorArgb?.let { Color(it.toInt()) } ?: lerp(baseColor, Color.White, 0.65f)
    return Brush.linearGradient(
        listOf(baseColor, end.copy(alpha = baseColor.alpha)),
        start = Offset(left, top),
        end = Offset(max(right, left + 1f), max(bottom, top + 1f))
    )
}

private fun DrawScope.drawShapeStroke(stroke: DrawStroke, baseColor: Color) {
    val start = Offset(stroke.points.first().x, stroke.points.first().y)
    val end = Offset(stroke.points.last().x, stroke.points.last().y)
    val sLeft = min(start.x, end.x)
    val sTop = min(start.y, end.y)
    val sRight = max(start.x, end.x)
    val sBottom = max(start.y, end.y)
    val shapeBrush: Brush = gradientBrushFor(stroke, baseColor, sLeft, sTop, sRight, sBottom)
        ?: SolidColor(if (stroke.brushType == BrushType.ERASER) Color.Transparent else baseColor)

    val isEraser = stroke.brushType == BrushType.ERASER
    val blend = if (isEraser) BlendMode.Clear else BlendMode.SrcOver
    val pathEffect = if (stroke.brushType == BrushType.DASHED) {
        PathEffect.dashPathEffect(
            floatArrayOf(max(8f, stroke.strokeWidth * 2f), max(6f, stroke.strokeWidth * 1.4f)),
            0f
        )
    } else null

    val style = Stroke(
        width = stroke.strokeWidth,
        cap = StrokeCap.Round,
        join = StrokeJoin.Round,
        pathEffect = pathEffect
    )

    when (stroke.shapeTool) {
        ShapeTool.FREEHAND -> Unit
        ShapeTool.POLYGON, ShapeTool.STAR, ShapeTool.ARROW -> {
            val path = shapeComposePath(stroke, start, end)
            if (stroke.brushType == BrushType.GLOW) {
                drawPath(path, baseColor.copy(alpha = stroke.alpha * 0.25f), style = Stroke(stroke.strokeWidth * 2.3f, join = StrokeJoin.Round))
                drawPath(path, lerp(baseColor, Color.White, 0.5f), style = Stroke(stroke.strokeWidth * 0.7f, join = StrokeJoin.Round))
            } else {
                drawPath(path, shapeBrush, style = style, blendMode = blend)
            }
        }
        ShapeTool.LINE -> {
            if (stroke.brushType == BrushType.GLOW) {
                drawLine(baseColor.copy(alpha = stroke.alpha * 0.25f), start, end, stroke.strokeWidth * 2.3f, StrokeCap.Round)
                drawLine(lerp(baseColor, Color.White, 0.5f), start, end, stroke.strokeWidth * 0.7f, StrokeCap.Round)
            } else {
                drawLine(
                    brush = shapeBrush,
                    start = start,
                    end = end,
                    strokeWidth = stroke.strokeWidth,
                    cap = StrokeCap.Round,
                    pathEffect = pathEffect,
                    blendMode = blend
                )
            }
        }

        ShapeTool.RECTANGLE -> {
            val topLeft = Offset(min(start.x, end.x), min(start.y, end.y))
            val rectSize = Size(abs(end.x - start.x), abs(end.y - start.y))
            if (stroke.brushType == BrushType.GLOW) {
                drawRect(baseColor.copy(alpha = stroke.alpha * 0.25f), topLeft, rectSize, style = Stroke(stroke.strokeWidth * 2.3f, join = StrokeJoin.Round))
                drawRect(lerp(baseColor, Color.White, 0.5f), topLeft, rectSize, style = Stroke(stroke.strokeWidth * 0.7f, join = StrokeJoin.Round))
            } else {
                drawRect(
                    brush = shapeBrush,
                    topLeft = topLeft,
                    size = rectSize,
                    style = style,
                    blendMode = blend
                )
            }
        }

        ShapeTool.CIRCLE -> {
            val topLeft = Offset(min(start.x, end.x), min(start.y, end.y))
            val ovalSize = Size(abs(end.x - start.x), abs(end.y - start.y))
            if (stroke.brushType == BrushType.GLOW) {
                drawOval(baseColor.copy(alpha = stroke.alpha * 0.25f), topLeft, ovalSize, style = Stroke(stroke.strokeWidth * 2.3f))
                drawOval(lerp(baseColor, Color.White, 0.5f), topLeft, ovalSize, style = Stroke(stroke.strokeWidth * 0.7f))
            } else {
                drawOval(
                    brush = shapeBrush,
                    topLeft = topLeft,
                    size = ovalSize,
                    style = style,
                    blendMode = blend
                )
            }
        }
    }
}

private fun DrawScope.drawCalligraphy(stroke: DrawStroke, color: Color) {
    val pts = stroke.points
    val nibWidth = stroke.strokeWidth * 1.35f
    val nibHeight = max(2.5f, stroke.strokeWidth * 0.34f)
    val stepPx = max(1.5f, stroke.strokeWidth * 0.14f)

    fun stamp(x: Float, y: Float) {
        rotate(degrees = -38f, pivot = Offset(x, y)) {
            drawOval(
                color = color,
                topLeft = Offset(x - nibWidth / 2f, y - nibHeight / 2f),
                size = Size(nibWidth, nibHeight)
            )
        }
    }

    if (pts.size == 1) {
        stamp(pts[0].x, pts[0].y)
        return
    }

    for (i in 0 until pts.size - 1) {
        val p0 = pts[i]
        val p1 = pts[i + 1]
        val dist = hypot((p1.x - p0.x).toDouble(), (p1.y - p0.y).toDouble()).toFloat()
        val steps = max(1, (dist / stepPx).toInt())
        for (s in 0..steps) {
            val t = s.toFloat() / steps
            stamp(p0.x + (p1.x - p0.x) * t, p0.y + (p1.y - p0.y) * t)
        }
    }
}

private fun DrawScope.drawSpray(stroke: DrawStroke, color: Color) {
    val pts = stroke.points
    val radius = stroke.strokeWidth * 1.45f
    val particleCount = max(10, (stroke.strokeWidth * 1.1f).toInt())
    val dotRadius = max(1.2f, stroke.strokeWidth * 0.08f)

    for (i in pts.indices) {
        val p = pts[i]
        val rng = Random(stroke.spraySeed xor (i * 7919))
        for (n in 0 until particleCount) {
            val angle = rng.nextDouble(0.0, 2.0 * PI)
            // Bias slightly toward center for realistic airbrush falloff
            val dist = rng.nextDouble(0.0, 1.0) * rng.nextDouble(0.25, 1.0) * radius
            val dx = (cos(angle) * dist).toFloat()
            val dy = (sin(angle) * dist).toFloat()
            val alphaScale = (1f - (dist / radius).toFloat() * 0.65f).coerceIn(0.15f, 1f)
            drawCircle(
                color = color.copy(alpha = (color.alpha * alphaScale).coerceIn(0.03f, 1f)),
                radius = dotRadius,
                center = Offset(p.x + dx, p.y + dy)
            )
        }
    }
}

fun buildSmoothPath(points: List<com.evodraw.app.model.StrokePoint>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points[0].x, points[0].y)
    if (points.size == 1) return path

    for (i in 1 until points.size - 1) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val midX = (p0.x + p1.x) / 2f
        val midY = (p0.y + p1.y) / 2f
        path.quadraticTo(p0.x, p0.y, midX, midY)
    }
    val last = points.last()
    path.lineTo(last.x, last.y)
    return path
}

/** Builds the compose [Path] for the polygon/star/arrow shape tools (drag start->end bounds). */
private fun shapeComposePath(stroke: DrawStroke, start: Offset, end: Offset): Path {
    val left = minOf(start.x, end.x)
    val right = maxOf(start.x, end.x)
    val top = minOf(start.y, end.y)
    val bottom = maxOf(start.y, end.y)
    val cx = (left + right) / 2f
    val cy = (top + bottom) / 2f
    val rx = (right - left) / 2f
    val ry = (bottom - top) / 2f
    val path = Path()
    when (stroke.shapeTool) {
        ShapeTool.POLYGON -> {
            regularPolygonVertices(cx, cy, rx, ry, sides = 6).forEachIndexed { i, p ->
                if (i == 0) path.moveTo(p.first, p.second) else path.lineTo(p.first, p.second)
            }
            path.close()
        }
        ShapeTool.STAR -> {
            starVertices(cx, cy, rx, ry, points = 5).forEachIndexed { i, p ->
                if (i == 0) path.moveTo(p.first, p.second) else path.lineTo(p.first, p.second)
            }
            path.close()
        }
        ShapeTool.ARROW -> {
            val (tip, barbL, barbR) = arrowHead(start.x to start.y, end.x to end.y, arrowHeadLength(stroke.strokeWidth))
            path.moveTo(start.x, start.y)
            path.lineTo(tip.first, tip.second)
            path.moveTo(barbL.first, barbL.second)
            path.lineTo(tip.first, tip.second)
            path.lineTo(barbR.first, barbR.second)
        }
        else -> Unit
    }
    return path
}