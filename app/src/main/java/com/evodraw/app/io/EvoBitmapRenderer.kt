package com.evodraw.app.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.BlendMode
import com.evodraw.app.model.brush.BrushRegistry
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.brush.BrushStamper
import com.evodraw.app.model.brush.StampBlend
import com.evodraw.app.model.brush.StampPainter
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.ImagePlacement
import com.evodraw.app.model.ImageTransform
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.Layer
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.StrokePoint
import com.evodraw.app.model.pressureWidthFactor
import com.evodraw.app.model.arrowHead
import com.evodraw.app.model.arrowHeadLength
import com.evodraw.app.model.regularPolygonVertices
import com.evodraw.app.model.starVertices
import com.evodraw.app.model.strokeHasPressure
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

    /** Maps a layer [BlendMode] to an android.graphics compositing mode (all available since API 11). */
    fun BlendMode.toPorterDuff(): PorterDuff.Mode = when (this) {
        BlendMode.NORMAL -> PorterDuff.Mode.SRC_OVER
        BlendMode.MULTIPLY -> PorterDuff.Mode.MULTIPLY
        BlendMode.SCREEN -> PorterDuff.Mode.SCREEN
        BlendMode.ADD -> PorterDuff.Mode.ADD
        BlendMode.DARKEN -> PorterDuff.Mode.DARKEN
        BlendMode.LIGHTEN -> PorterDuff.Mode.LIGHTEN
    }

    fun renderArtworkBitmap(
        width: Int,
        height: Int,
        layers: List<Layer>,
        canvasBackgroundArgb: Long,
        canvasPattern: CanvasPattern,
        backgroundBitmap: Bitmap?,
        backgroundImageAlpha: Float,
        imageTransform: ImageTransform = ImageTransform.IDENTITY,
        includeBackground: Boolean = true,
        maxEdgePx: Int = 2048,
        guideSpacingPx: Float = 48f,
        context: Context? = null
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
            drawPatternToCanvas(canvas, bgInt, canvasPattern, safeW.toFloat(), safeH.toFloat(), guideSpacingPx)
            if (backgroundBitmap != null && !backgroundBitmap.isRecycled) {
                val placement = ImagePlacement.placement(
                    safeW.toFloat(), safeH.toFloat(),
                    backgroundBitmap.width, backgroundBitmap.height, imageTransform
                )
                if (placement != null) {
                    val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = (backgroundImageAlpha.coerceIn(0.05f, 1f) * 255).roundToInt()
                    }
                    val save = canvas.save()
                    if (placement.rotationDeg != 0f) {
                        canvas.rotate(placement.rotationDeg, placement.centerX, placement.centerY)
                    }
                    canvas.drawBitmap(
                        backgroundBitmap,
                        null,
                        RectF(
                            placement.left,
                            placement.top,
                            placement.left + placement.width,
                            placement.top + placement.height
                        ),
                        imgPaint
                    )
                    canvas.restoreToCount(save)
                }
            }
        }

        // Each visible layer gets its own offscreen layer so a CLEAR eraser only
        // erases within its own layer, and the layer's opacity applies on composite
        for (layer in layers) {
            if (!layer.visible) continue
            val layerPaint = Paint().apply {
                alpha = (layer.opacity.coerceIn(0.05f, 1f) * 255).roundToInt()
                if (layer.blendMode != BlendMode.NORMAL) {
                    xfermode = PorterDuffXfermode(layer.blendMode.toPorterDuff())
                }
            }
            val layerId = canvas.saveLayer(0f, 0f, safeW.toFloat(), safeH.toFloat(), layerPaint)
            for (stroke in layer.strokes) {
                drawStrokeToAndroidCanvas(canvas, stroke, context)
            }
            for (text in layer.texts) {
                drawTextToCanvas(canvas, text)
            }
            canvas.restoreToCount(layerId)
        }

        return output
    }

    fun drawPatternToCanvas(
        canvas: Canvas,
        bgColor: Int,
        pattern: CanvasPattern,
        width: Float,
        height: Float,
        spacingPx: Float = 48f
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
        val spacing = spacingPx.coerceIn(12f, 120f)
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

    /** Maps a [CanvasText.fontStyle] (EvoFontOption name) to an Android Typeface. */
    fun typefaceForStyle(style: String): Typeface = when (style) {
        "SERIF" -> Typeface.SERIF
        "MONO" -> Typeface.MONOSPACE
        "DISPLAY" -> Typeface.create("cursive", Typeface.NORMAL)
        else -> Typeface.SANS_SERIF
    }

    private fun drawTextToCanvas(canvas: Canvas, text: com.evodraw.app.model.CanvasText, layerAlpha: Float = 1f) {
        if (text.text.isEmpty()) return
        val baseInt = text.colorArgb.toInt()
        val alphaInt = (text.alpha.coerceIn(0.05f, 1f) * layerAlpha * 255).roundToInt()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(alphaInt, Color.red(baseInt), Color.green(baseInt), Color.blue(baseInt))
            textSize = text.sizePx
            typeface = typefaceForStyle(text.fontStyle)
        }
        // y is the top of the text box; drawText expects the baseline
        canvas.drawText(text.text, text.x, text.y + text.sizePx, paint)
    }

    /** Renders a single layer into a transparent bitmap in document space.
     *
     * Pixel dimensions follow the document dimensions (subject to the cache's memory budget),
     * rather than the current viewport. Zooming therefore does not magnify a screen-sized cache.
     *
     * Layer opacity is NOT baked in: the canvas applies it when it composites the bitmap, so
     * overlapping strokes fade as a group exactly like [renderArtworkBitmap] does with
     * `saveLayer(alpha)`. Eraser strokes CLEAR inside the bitmap so they stay layer-local.
     * Returns null for invisible/empty layers. */
    fun renderLayerToBitmap(
        context: Context,
        layer: Layer,
        viewW: Int,
        viewH: Int,
        docW: Int,
        docH: Int,
        maxEdge: Int = 1600
    ): Bitmap? {
        if (!layer.visible) return null
        if (layer.strokes.isEmpty() && layer.texts.isEmpty()) return null
        val scale = min(1f, maxEdge / maxOf(docW, docH).toFloat())
        val w = maxOf(8, (docW * scale).roundToInt())
        val h = maxOf(8, (docH * scale).roundToInt())
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(w / docW.toFloat(), h / docH.toFloat())
        // Layer opacity is applied when the bitmap is composited (canvas draw and export both do
        // it), so baking it here would apply it twice: a 50% layer would render at 25%
        for (stroke in layer.strokes) {
            drawStrokeToAndroidCanvas(canvas, stroke, context)
        }
        for (text in layer.texts) {
            drawTextToCanvas(canvas, text)
        }
        return bmp
    }

    /** Stamp-engine rendering: identical geometry to the Compose and SVG backends because the dabs
     * come from [StampPainter]. Layer alpha applies on top of the stroke alpha; eraser brushes
     * CLEAR so they stay local to the layer bitmap. */
    private fun drawEngineStamps(
        context: Context,
        canvas: Canvas,
        stroke: DrawStroke,
        spec: BrushSpec,
        layerAlpha: Float
    ) {
        val stamps = BrushStamper.plan(stroke, spec)
        if (stamps.isEmpty()) return
        val eraser = StampPainter.isEraser(stroke, spec)
        val strokeAlpha = stroke.alpha.coerceIn(0.05f, 1f) * layerAlpha
        val blend = if (eraser) null else spec.composite.blend.toPorterDuff()
        for (stamp in stamps) {
            for (dab in StampPainter.dabs(context, stroke, spec, stamp)) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = dab.colorArgb.toInt()
                    alpha = (dab.alpha * strokeAlpha * 255).roundToInt().coerceIn(0, 255)
                    if (eraser) {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    } else if (blend != null) {
                        xfermode = PorterDuffXfermode(blend)
                    }
                }
                val tip = dab.draw
                if (tip.isEllipse) {
                    val save = canvas.save()
                    canvas.rotate(tip.angleDeg, tip.cx, tip.cy)
                    canvas.drawOval(
                        RectF(tip.cx - tip.rx, tip.cy - tip.ry, tip.cx + tip.rx, tip.cy + tip.ry),
                        paint
                    )
                    canvas.restoreToCount(save)
                } else if (tip.hasMask) {
                    // Draw textured tip using the alpha mask as a shader
                    val maskPaint = Paint(paint).apply {
                        val mask = tip.maskBitmap!!
                        val shader = android.graphics.BitmapShader(
                            mask,
                            android.graphics.Shader.TileMode.CLAMP,
                            android.graphics.Shader.TileMode.CLAMP
                        )
                        val matrix = Matrix().apply {
                            // Scale mask to fit tip bounds
                            val scaleX = (tip.rx * 2f) / mask.width.toFloat()
                            val scaleY = (tip.ry * 2f) / mask.height.toFloat()
                            setScale(scaleX * tip.maskScale, scaleY * tip.maskScale)
                            postRotate(tip.angleDeg, tip.cx, tip.cy)
                            postTranslate(tip.cx - tip.rx, tip.cy - tip.ry)
                        }
                        shader.setLocalMatrix(matrix)
                    }
                    val save = canvas.save()
                    canvas.rotate(tip.angleDeg, tip.cx, tip.cy)
                    canvas.drawOval(
                        RectF(tip.cx - tip.rx, tip.cy - tip.ry, tip.cx + tip.rx, tip.cy + tip.ry),
                        maskPaint
                    )
                    canvas.restoreToCount(save)
                } else {
                    val path = Path().apply {
                        moveTo(tip.xs[0], tip.ys[0])
                        for (i in 1 until tip.xs.size) lineTo(tip.xs[i], tip.ys[i])
                        close()
                    }
                    canvas.drawPath(path, paint)
                }
            }
        }
    }

    private fun StampBlend.toPorterDuff(): PorterDuff.Mode? = when (this) {
        StampBlend.NORMAL -> null
        StampBlend.MULTIPLY -> PorterDuff.Mode.MULTIPLY
        StampBlend.SCREEN -> PorterDuff.Mode.SCREEN
        StampBlend.ADD -> PorterDuff.Mode.ADD
        StampBlend.DARKEN -> PorterDuff.Mode.DARKEN
        StampBlend.LIGHTEN -> PorterDuff.Mode.LIGHTEN
    }

    private fun drawStrokeToAndroidCanvas(canvas: Canvas, stroke: DrawStroke, context: Context?, layerAlpha: Float = 1f) {
        val pts = stroke.points
        if (pts.isEmpty()) return

        val baseInt = stroke.colorArgb.toInt()
        val alphaInt = (stroke.alpha.coerceIn(0.05f, 1f) * layerAlpha * 255).roundToInt()
        val colorWithAlpha = Color.argb(alphaInt, Color.red(baseInt), Color.green(baseInt), Color.blue(baseInt))

        if (stroke.filled) {
            if (pts.size >= 3) {
                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                    close()
                }
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorWithAlpha
                    style = Paint.Style.FILL
                }
                canvas.drawPath(path, fillPaint)
            }
            return
        }

        if (stroke.shapeTool != ShapeTool.FREEHAND && pts.size >= 2) {
            drawShapeToCanvas(canvas, stroke, colorWithAlpha)
            return
        }

        // v5 strokes carry a brush snapshot: the stamp engine draws them, legacy strokes fall
        // through to the frozen brushType path below so old artwork cannot change.
        // Without a context the texture-mask stamp engine cannot run; fall through to the
        // frozen legacy brushType path so headless/test callers still get deterministic output.
        if (context != null) {
            BrushRegistry.find(stroke.brushId)?.let { spec ->
                drawEngineStamps(context, canvas, stroke, spec, layerAlpha)
                return
            }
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
                    canvas.drawCircle(pts[0].x, pts[0].y, stroke.strokeWidth / 2f * pressureWidthFactor(pts[0].pressure), paint)
                } else if (strokeHasPressure(stroke)) {
                    drawPressureSegmentsAndroid(canvas, pts, paint, stroke.strokeWidth)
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
                    val half = stroke.strokeWidth / 2f * pressureWidthFactor(pts[0].pressure)
                    canvas.drawRect(pts[0].x - half, pts[0].y - half, pts[0].x + half, pts[0].y + half, paint)
                } else if (strokeHasPressure(stroke)) {
                    drawPressureSegmentsAndroid(canvas, pts, paint, stroke.strokeWidth * 1.25f)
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

            BrushType.GRADIENT -> {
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
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = if (pts.size == 1) Paint.Style.FILL else Paint.Style.STROKE
                    strokeWidth = stroke.strokeWidth
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    shader = gradientShader(stroke, colorWithAlpha, minX, minY, maxX, maxY)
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

        val left = min(start.x, end.x)
        val top = min(start.y, end.y)
        val right = max(start.x, end.x)
        val bottom = max(start.y, end.y)

        // GLOW shapes get the same two-pass halo as on the live canvas (StrokeRenderer),
        // so exports/prints match what the user saw while drawing
        if (stroke.brushType == BrushType.GLOW) {
            val baseInt = stroke.colorArgb.toInt()
            val alphaInt = (stroke.alpha.coerceIn(0.05f, 1f) * 255).roundToInt()
            val outerColor = Color.argb(
                (alphaInt * 0.25f).roundToInt(),
                Color.red(baseInt), Color.green(baseInt), Color.blue(baseInt)
            )
            val coreColor = blendToWhite(baseInt, 0.5f, alphaInt)
            val outerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = outerColor
                strokeWidth = stroke.strokeWidth * 2.3f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = coreColor
                strokeWidth = stroke.strokeWidth * 0.7f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            when (stroke.shapeTool) {
                ShapeTool.FREEHAND -> Unit
                ShapeTool.LINE -> {
                    canvas.drawLine(start.x, start.y, end.x, end.y, outerPaint)
                    canvas.drawLine(start.x, start.y, end.x, end.y, corePaint)
                }
                ShapeTool.RECTANGLE -> {
                    canvas.drawRect(left, top, right, bottom, outerPaint)
                    canvas.drawRect(left, top, right, bottom, corePaint)
                }
                ShapeTool.CIRCLE -> {
                    canvas.drawOval(left, top, right, bottom, outerPaint)
                    canvas.drawOval(left, top, right, bottom, corePaint)
                }
                ShapeTool.POLYGON, ShapeTool.STAR, ShapeTool.ARROW -> {
                    val p = shapeAndroidPath(stroke, start, end)
                    if (p != null) {
                        canvas.drawPath(p, outerPaint)
                        canvas.drawPath(p, corePaint)
                    }
                }
            }
            return
        }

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
            shader = gradientShader(stroke, colorWithAlpha, left, top, right, bottom)
        }

        when (stroke.shapeTool) {
            ShapeTool.FREEHAND -> Unit
            ShapeTool.LINE -> canvas.drawLine(start.x, start.y, end.x, end.y, paint)
            ShapeTool.RECTANGLE -> canvas.drawRect(left, top, right, bottom, paint)
            ShapeTool.CIRCLE -> canvas.drawOval(left, top, right, bottom, paint)
            ShapeTool.POLYGON, ShapeTool.STAR, ShapeTool.ARROW -> {
                val p = shapeAndroidPath(stroke, start, end)
                if (p != null) canvas.drawPath(p, paint)
            }
        }
    }

    /** android.graphics.Path for the polygon/star/arrow shape tools (drag start->end bounds). */
    private fun shapeAndroidPath(stroke: DrawStroke, start: StrokePoint, end: StrokePoint): Path? {
        val left = min(start.x, end.x)
        val right = max(start.x, end.x)
        val top = min(start.y, end.y)
        val bottom = max(start.y, end.y)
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
                val (tip, barbL, barbR) = arrowHead(
                    start.x to start.y, end.x to end.y, arrowHeadLength(stroke.strokeWidth)
                )
                path.moveTo(start.x, start.y)
                path.lineTo(tip.first, tip.second)
                path.moveTo(barbL.first, barbL.second)
                path.lineTo(tip.first, tip.second)
                path.lineTo(barbR.first, barbR.second)
            }
            else -> return null
        }
        return path
    }

    /** Segment-wise draw so width follows local pressure (round caps keep it continuous). */
    private fun drawPressureSegmentsAndroid(
        canvas: Canvas,
        pts: List<StrokePoint>,
        paint: Paint,
        baseWidth: Float
    ) {
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        for (i in 1 until pts.size) {
            val p0 = pts[i - 1]
            val p1 = pts[i]
            paint.strokeWidth = baseWidth * (pressureWidthFactor(p0.pressure) + pressureWidthFactor(p1.pressure)) * 0.5f
            canvas.drawLine(p0.x, p0.y, p1.x, p1.y, paint)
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

    /** Two-color diagonal gradient shader across the given bounds (null for non-gradient strokes). */
    private fun gradientShader(
        stroke: DrawStroke,
        colorWithAlpha: Int,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): Shader? {
        if (stroke.brushType != BrushType.GRADIENT) return null
        val a = Color.alpha(colorWithAlpha)
        val endInt = stroke.gradientColorArgb?.let { c ->
            Color.argb(a, Color.red(c.toInt()), Color.green(c.toInt()), Color.blue(c.toInt()))
        } ?: blendToWhite(
            Color.rgb(Color.red(colorWithAlpha), Color.green(colorWithAlpha), Color.blue(colorWithAlpha)),
            0.65f,
            a
        )
        return LinearGradient(
            left, top, max(right, left + 1f), max(bottom, top + 1f),
            intArrayOf(colorWithAlpha, endInt), null, Shader.TileMode.CLAMP
        )
    }

    private fun blendToWhite(colorInt: Int, amount: Float, alphaInt: Int): Int {
        val r = (Color.red(colorInt) + (255 - Color.red(colorInt)) * amount).roundToInt().coerceIn(0, 255)
        val g = (Color.green(colorInt) + (255 - Color.green(colorInt)) * amount).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(colorInt) + (255 - Color.blue(colorInt)) * amount).roundToInt().coerceIn(0, 255)
        return Color.argb(alphaInt, r, g, b)
    }
}