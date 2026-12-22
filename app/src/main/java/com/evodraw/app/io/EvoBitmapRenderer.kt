package com.evodraw.app.io

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.ShapeTool
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

object EvoBitmapRenderer {

    fun renderArtworkBitmap(
        width: Int,
        height: Int,
        strokes: List<DrawStroke>,
        canvasBackgroundArgb: Long,
        canvasPattern: CanvasPattern,
        backgroundBitmap: Bitmap?,
        backgroundImageAlpha: Float,
        includeBackground: Boolean = true,
        maxEdgePx: Int = 2048
    ): Bitmap {
        val safeW = width.coerceAtLeast(320)
        val safeH = height.coerceAtLeast(320)

        val scale = if (max(safeW, safeH) > maxEdgePx) {
            maxEdgePx.toFloat() / max(safeW, safeH).toFloat()
        } else {
            1f
        }

        val outW = (safeW * scale).roundToInt().coerceAtLeast(1)
        val outH = (safeH * scale).roundToInt().coerceAtLeast(1)

        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.scale(scale, scale)

        val bgInt = if (includeBackground) canvasBackgroundArgb.toInt() else Color.WHITE
        canvas.drawColor(bgInt)

        if (includeBackground) {
            drawPattern(canvas, bgInt, canvasPattern, safeW.toFloat(), safeH.toFloat())
            if (backgroundBitmap != null && !backgroundBitmap.isRecycled) {
                val imgScale = min(
                    safeW.toFloat() / backgroundBitmap.width.toFloat(),
                    safeH.toFloat() / backgroundBitmap.height.toFloat()
                )
                val dstW = backgroundBitmap.width * imgScale
                val dstH = backgroundBitmap.height * imgScale
                val left = (safeW - dstW) / 2f
                val top = (safeH - dstH) / 2f
                val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (backgroundImageAlpha.coerceIn(0.05f, 1f) * 255).roundToInt()
                }
                canvas.drawBitmap(
                    backgroundBitmap,
                    null,
                    RectF(left, top, left + dstW, top + dstH),
                    imgPaint
                )
            }
        }

        // Offscreen stroke layer so BlendMode.Clear eraser reveals paper cleanly
        val layerId = canvas.saveLayer(0f, 0f, safeW.toFloat(), safeH.toFloat(), null)
        for (stroke in strokes) {
            drawStrokeToAndroidCanvas(canvas, stroke)
        }
        canvas.restoreToCount(layerId)

        return output
    }

    private fun drawPattern(
        canvas: Canvas,
        bgColor: Int,
        pattern: CanvasPattern,
        width: Float,
        height: Float
    ) {
        if (pattern == CanvasPattern.SOLID) return
        val r = Color.red(bgColor) / 255f
        val g = Color.green(bgColor) / 255f
        val b = Color.blue(bgColor) / 255f
        val lum = 0.299f * r + 0.587f * g + 0.114f * b
        val guideColor = if (lum < 0.45f) {
            Color.argb(36, 255, 255, 255)
        } else {
            Color.argb(28, 0, 0, 0)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = guideColor
            strokeWidth = 1.2f
        }
        val spacing = 48f
        when (pattern) {
            CanvasPattern.SOLID -> Unit
            CanvasPattern.DOT_GRID -> {
                paint.style = Paint.Style.FILL
                var x = spacing
                while (x < width) {
                    var y = spacing
                    while (y < height) {
                        canvas.drawCircle(x, y, 2.2f, paint)
                        y += spacing
                    }
                    x += spacing
                }
            }
            CanvasPattern.SQUARE_GRID -> {
                paint.style = Paint.Style.STROKE
                var x = spacing
                while (x < width) {
                    canvas.drawLine(x, 0f, x, height, paint)
                    x += spacing
                }
                var y = spacing
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, paint)
                    y += spacing
                }
            }
            CanvasPattern.RULED -> {
                paint.style = Paint.Style.STROKE
                var y = spacing * 1.5f
                while (y < height) {
                    canvas.drawLine(0f, y, width, y, paint)
                    y += spacing
                }
            }
        }
    }

    private fun drawStrokeToAndroidCanvas(canvas: Canvas, stroke: DrawStroke) {
        val pts = stroke.points
        if (pts.isEmpty()) return

        val baseInt = stroke.colorArgb.toInt()
        val alphaInt = (stroke.alpha.coerceIn(0.05f, 1f) * 255).roundToInt()
        val colorWithAlpha = Color.argb(alphaInt, Color.red(baseInt), Color.green(baseInt), Color.blue(baseInt))

        if (stroke.shapeTool != ShapeTool.FREEHAND && pts.size >= 2) {
            drawShapeToCanvas(canvas, stroke, colorWithAlpha)
            return
        }

        when (stroke.brushType) {
            BrushType.ERASER -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    style = if (pts.size == 1) Paint.Style.FILL else Paint.Style.STROKE
                    strokeWidth = stroke.strokeWidth
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                if (pts.size == 1) {
                    canvas.drawCircle(pts[0].x, pts[0].y, stroke.strokeWidth / 2f, paint)
                } else {
                    canvas.drawPath(buildAndroidPath(pts), paint)
                }
            }

            BrushType.PEN -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorWithAlpha
                    style = if (pts.size == 1) Paint.Style.FILL else Paint.Style.STROKE
                    strokeWidth = stroke.strokeWidth
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                if (pts.size == 1) {
                    canvas.drawCircle(pts[0].x, pts[0].y, stroke.strokeWidth / 2f, paint)
                } else {
                    canvas.drawPath(buildAndroidPath(pts), paint)
                }
            }

            BrushType.MARKER -> {
                val markerAlpha = (stroke.alpha * 0.65f).coerceIn(0.05f, 0.85f)
                val markerColor = Color.argb(
                    (markerAlpha * 255).roundToInt(),
                    Color.red(baseInt),
                    Color.green(baseInt),
                    Color.blue(baseInt)
                )
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = markerColor
                    style = if (pts.size == 1) Paint.Style.FILL else Paint.Style.STROKE
                    strokeWidth = stroke.strokeWidth * 1.25f
                    strokeCap = Paint.Cap.SQUARE
                    strokeJoin = Paint.Join.BEVEL
                }
                if (pts.size == 1) {
                    val half = stroke.strokeWidth / 2f
                    canvas.drawRect(pts[0].x - half, pts[0].y - half, pts[0].x + half, pts[0].y + half, paint)
                } else {
                    canvas.drawPath(buildAndroidPath(pts), paint)
                }
            }

            BrushType.CALLIGRAPHY -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorWithAlpha
                    style = Paint.Style.FILL
                }
                val nibW = stroke.strokeWidth * 1.35f
                val nibH = max(2.5f, stroke.strokeWidth * 0.34f)
                val stepPx = max(1.5f, stroke.strokeWidth * 0.14f)

                fun stamp(x: Float, y: Float) {
                    canvas.save()
                    canvas.rotate(-38f, x, y)
                    canvas.drawOval(x - nibW / 2f, y - nibH / 2f, x + nibW / 2f, y + nibH / 2f, paint)
                    canvas.restore()
                }

                if (pts.size == 1) {
                    stamp(pts[0].x, pts[0].y)
                } else {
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
            }

            BrushType.SPRAY -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
                val radius = stroke.strokeWidth * 1.45f
                val particleCount = max(10, (stroke.strokeWidth * 1.1f).toInt())
                val dotRadius = max(1.2f, stroke.strokeWidth * 0.08f)

                for (i in pts.indices) {
                    val p = pts[i]
                    val rng = Random(stroke.spraySeed xor (i * 7919))
                    for (n in 0 until particleCount) {
                        val angle = rng.nextDouble(0.0, 2.0 * PI)
                        val dist = rng.nextDouble(0.0, 1.0) * rng.nextDouble(0.25, 1.0) * radius
                        val dx = (cos(angle) * dist).toFloat()
                        val dy = (sin(angle) * dist).toFloat()
                        val alphaScale = (1f - (dist / radius).toFloat() * 0.65f).coerceIn(0.15f, 1f)
                        paint.color = Color.argb(
                            (stroke.alpha * alphaScale * 255).roundToInt().coerceIn(8, 255),
                            Color.red(baseInt),
                            Color.green(baseInt),
                            Color.blue(baseInt)
                        )
                        canvas.drawCircle(p.x + dx, p.y + dy, dotRadius, paint)
                    }
                }
            }

            BrushType.DASHED -> {
                val dash = max(8f, stroke.strokeWidth * 2.0f)
                val gap = max(6f, stroke.strokeWidth * 1.4f)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorWithAlpha
                    style = if (pts.size == 1) Paint.Style.FILL else Paint.Style.STROKE
                    strokeWidth = stroke.strokeWidth
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    pathEffect = DashPathEffect(floatArrayOf(dash, gap), 0f)
                }
                if (pts.size == 1) {
                    canvas.drawCircle(pts[0].x, pts[0].y, stroke.strokeWidth / 2f, paint)
                } else {
                    canvas.drawPath(buildAndroidPath(pts), paint)
                }
            }

            BrushType.GLOW -> {
                val coreColor = blendToWhite(baseInt, 0.55f, alphaInt)
                val outerColor = Color.argb((alphaInt * 0.22f).roundToInt(), Color.red(baseInt), Color.green(baseInt), Color.blue(baseInt))
                val midColor = Color.argb((alphaInt * 0.42f).roundToInt(), Color.red(baseInt), Color.green(baseInt), Color.blue(baseInt))
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                if (pts.size == 1) {
                    paint.style = Paint.Style.FILL
                    paint.color = outerColor
                    canvas.drawCircle(pts[0].x, pts[0].y, stroke.strokeWidth * 1.25f, paint)
                    paint.color = midColor
                    canvas.drawCircle(pts[0].x, pts[0].y, stroke.strokeWidth * 0.8f, paint)
                    paint.color = coreColor
                    canvas.drawCircle(pts[0].x, pts[0].y, stroke.strokeWidth * 0.4f, paint)
                } else {
                    val path = buildAndroidPath(pts)
                    paint.style = Paint.Style.STROKE
                    paint.color = outerColor
                    paint.strokeWidth = stroke.strokeWidth * 2.5f
                    canvas.drawPath(path, paint)
                    paint.color = midColor
                    paint.strokeWidth = stroke.strokeWidth * 1.6f
                    canvas.drawPath(path, paint)
                    paint.color = coreColor
                    paint.strokeWidth = stroke.strokeWidth * 0.68f
                    canvas.drawPath(path, paint)
                }
            }
        }
    }

    private fun drawShapeToCanvas(canvas: Canvas, stroke: DrawStroke, colorWithAlpha: Int) {
        val start = stroke.points.first()
        val end = stroke.points.last()
        val isEraser = stroke.brushType == BrushType.ERASER

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke.strokeWidth
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            if (isEraser) {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            } else {
                color = colorWithAlpha
            }
            if (stroke.brushType == BrushType.DASHED) {
                pathEffect = DashPathEffect(
                    floatArrayOf(max(8f, stroke.strokeWidth * 2f), max(6f, stroke.strokeWidth * 1.4f)),
                    0f
                )
            }
        }

        val left = min(start.x, end.x)
        val top = min(start.y, end.y)
        val right = max(start.x, end.x)
        val bottom = max(start.y, end.y)

        when (stroke.shapeTool) {
            ShapeTool.FREEHAND -> Unit
            ShapeTool.LINE -> canvas.drawLine(start.x, start.y, end.x, end.y, paint)
            ShapeTool.RECTANGLE -> canvas.drawRect(left, top, right, bottom, paint)
            ShapeTool.CIRCLE -> canvas.drawOval(left, top, right, bottom, paint)
        }
    }

    private fun buildAndroidPath(points: List<com.evodraw.app.model.StrokePoint>): Path {
        val path = Path()
        path.moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size - 1) {
            val p0 = points[i]
            val p1 = points[i + 1]
            path.quadTo(p0.x, p0.y, (p0.x + p1.x) / 2f, (p0.y + p1.y) / 2f)
        }
        val last = points.last()
        path.lineTo(last.x, last.y)
        return path
    }

    private fun blendToWhite(colorInt: Int, amount: Float, alphaInt: Int): Int {
        val r = (Color.red(colorInt) + (255 - Color.red(colorInt)) * amount).roundToInt().coerceIn(0, 255)
        val g = (Color.green(colorInt) + (255 - Color.green(colorInt)) * amount).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(colorInt) + (255 - Color.blue(colorInt)) * amount).roundToInt().coerceIn(0, 255)
        return Color.argb(alphaInt, r, g, b)
    }

    fun suppressUnusedWarning(matrix: Matrix) = matrix
}
