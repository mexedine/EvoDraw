package com.evodraw.app.ui

import android.graphics.Bitmap
import com.evodraw.app.io.EvoBitmapRenderer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.model.Bounds
import com.evodraw.app.model.DrawMode
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.Layer
import com.evodraw.app.model.TouchRippleEvent
import com.evodraw.app.model.ViewportMath
import com.evodraw.app.model.SymmetryMode
import com.evodraw.app.model.symmetricStrokeVariants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun DrawingCanvas(
    layers: List<Layer>,
    activeStroke: DrawStroke?,
    canvasBackgroundColor: Color,
    canvasPattern: CanvasPattern,
    backgroundBitmap: Bitmap?,
    backgroundImageAlpha: Float,
    zoom: Float,
    panOffset: Offset,
    viewSize: IntSize,
    documentSize: IntSize,
    touchRipple: TouchRippleEvent?,
    touchRippleEnabled: Boolean,
    onCanvasSizeChanged: (IntSize) -> Unit,
    // [eraserTip] is true when the stroke comes from a stylus eraser end (PointerType.Eraser)
    onStrokeStart: (Offset, Float, Boolean) -> Unit,
    onStrokeMove: (Offset, Float, Float) -> Unit,
    onStrokeEnd: () -> Unit,
    onStrokeCancel: () -> Unit,
    onTransformGesture: (zoomDelta: Float, panDelta: Offset, centroid: Offset) -> Unit,
    // Selection mode: marquee drag / tap-select / move, reported in document coordinates
    drawMode: DrawMode = DrawMode.DRAW,
    selectionColor: Color = Color(0xFF5B5CE2),
    symmetryMode: SymmetryMode = SymmetryMode.NONE,
    selectionRect: Bounds? = null,
    selectionBounds: Bounds? = null,
    onSelectionDragStart: (Offset) -> Unit = {},
    onSelectionDragMove: (Offset) -> Unit = {},
    onSelectionDragEnd: (Offset) -> Unit = {},
    // Fill mode: a tap flood-fills from that point
    onFillTap: (Offset) -> Unit = {},
    // Text mode: a tap opens the text dialog at that point
    onTextTap: (Offset) -> Unit = {},
    // Eyedropper mode: a tap samples the color under the finger
    onColorPickTap: (Offset) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(backgroundBitmap) { backgroundBitmap?.asImageBitmap() }
    val currentZoom by rememberUpdatedState(zoom)
    val currentPan by rememberUpdatedState(panOffset)
    val currentDrawMode by rememberUpdatedState(drawMode)
    val currentViewSize by rememberUpdatedState(viewSize)
    val currentDocSize by rememberUpdatedState(documentSize)

    // Render cache: each layer is rasterized ONCE per content/view-size change on a worker
    // thread into an ImageBitmap; pan/zoom then only blits images instead of re-tracing every
    // stroke path each frame. A pixel budget caps total cached memory.
    val layerBitmaps = remember(layers, viewSize) { mutableStateOf<Map<Long, ImageBitmap>>(emptyMap()) }
    LaunchedEffect(layers, viewSize) {
        // compose ImageBitmap has no close(); the GC releases the previous bitmaps
        layerBitmaps.value = withContext(Dispatchers.Default) {
            val maxEdge = 1600
            val pixelBudget = 24L * 1024 * 1024 // ~24M px (~96MB ARGB worst case)
            var totalPixels = 0L
            val map = HashMap<Long, ImageBitmap>()
            for (layer in layers) {
                val bmp = EvoBitmapRenderer.renderLayerToBitmap(
                    layer, viewSize.width, viewSize.height,
                    documentSize.width, documentSize.height, maxEdge
                ) ?: continue
                totalPixels += bmp.width.toLong() * bmp.height
                if (totalPixels > pixelBudget) {
                    bmp.recycle()
                    break
                }
                map[layer.id] = bmp.asImageBitmap()
            }
            map
        }
    }

    // Paper + guide pattern is rasterized once per (pattern, bg, doc size) change at document
    // resolution, so panning keeps the grid glued to the document.
    val patternBitmap = remember(canvasPattern, canvasBackgroundColor, documentSize) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(canvasPattern, canvasBackgroundColor, documentSize) {
        patternBitmap.value = withContext(Dispatchers.Default) {
            val maxEdge = 1600
            val scale = minOf(1f, maxEdge / maxOf(documentSize.width, documentSize.height).toFloat())
            val w = maxOf(8, (documentSize.width * scale).roundToInt())
            val h = maxOf(8, (documentSize.height * scale).roundToInt())
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            EvoBitmapRenderer.drawPatternToCanvas(
                c, canvasBackgroundColor.value.toLong().toInt(), canvasPattern, w.toFloat(), h.toFloat()
            )
            bmp.asImageBitmap()
        }
    }

    val rippleProgress = remember { Animatable(0f) }
    var lastRippleId by remember { mutableStateOf(-1L) }

    LaunchedEffect(touchRipple?.id) {
        if (touchRipple != null && touchRippleEnabled && touchRipple.id != lastRippleId) {
            lastRippleId = touchRipple.id
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(1f, animationSpec = tween(durationMillis = 360))
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { onCanvasSizeChanged(it) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    var activePointerId: PointerId? = firstDown.id
                    var isMultitouchGesture = false
                    // Stylus input: ignore palm/finger contacts while the pen is down, and
                    // route eraser-tip contact to the eraser brush
                    val isStylus = firstDown.type == PointerType.Stylus || firstDown.type == PointerType.Eraser
                    val eraserTip = firstDown.type == PointerType.Eraser

                    // screen = doc * (baseScale * zoom) + (baseOffset + pan)
                    fun screenToCanvas(pos: Offset): Offset {
                        val base = ViewportMath.fitScale(
                            currentViewSize.width, currentViewSize.height,
                            currentDocSize.width, currentDocSize.height
                        )
                        val offX = ViewportMath.centerOffsetX(currentViewSize.width, currentDocSize.width, base)
                        val offY = ViewportMath.centerOffsetY(currentViewSize.height, currentDocSize.height, base)
                        val total = base * currentZoom
                        return Offset(
                            (pos.x - offX - currentPan.x) / total,
                            (pos.y - offY - currentPan.y) / total
                        )
                    }

                    var lastCanvasPos = screenToCanvas(firstDown.position)
                    val selecting = currentDrawMode == DrawMode.SELECT
                    val filling = currentDrawMode == DrawMode.FILL
                    val texting = currentDrawMode == DrawMode.TEXT
                    val picking = currentDrawMode == DrawMode.EYEDROPPER
                    if (selecting) {
                        onSelectionDragStart(lastCanvasPos)
                    } else if (filling) {
                        onFillTap(lastCanvasPos)
                    } else if (texting) {
                        onTextTap(lastCanvasPos)
                    } else if (picking) {
                        onColorPickTap(lastCanvasPos)
                    } else {
                        onStrokeStart(lastCanvasPos, firstDown.pressure, eraserTip)
                    }
                    firstDown.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedPointers = event.changes.filter { it.pressed }

                        if (pressedPointers.size >= 2 && !isStylus) {
                            if (!isMultitouchGesture) {
                                isMultitouchGesture = true
                                activePointerId = null
                                when {
                                    selecting -> onSelectionDragEnd(lastCanvasPos)
                                    currentDrawMode == DrawMode.DRAW -> onStrokeCancel()
                                    // FILL/TEXT: tap already handled, nothing to cancel
                                }
                            }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                onTransformGesture(zoomChange, panChange, centroid)
                            }
                            event.changes.forEach { it.consume() }
                        } else if (!isMultitouchGesture) {
                            val tracked = event.changes.firstOrNull { it.id == activePointerId }
                            if (tracked == null || !tracked.pressed) {
                                if (tracked != null) tracked.consume()
                                if (selecting) onSelectionDragEnd(lastCanvasPos)
                                else if (currentDrawMode == DrawMode.DRAW) onStrokeEnd()
                                break
                            } else {
                                val nextCanvasPos = screenToCanvas(tracked.position)
                                if (selecting) {
                                    onSelectionDragMove(nextCanvasPos)
                                    lastCanvasPos = nextCanvasPos
                                } else if (currentDrawMode == DrawMode.FILL || currentDrawMode == DrawMode.TEXT) {
                                    // fill/text are tap actions — ignore drag movement
                                } else {
                                    val dist = hypot(
                                        (nextCanvasPos.x - lastCanvasPos.x).toDouble(),
                                        (nextCanvasPos.y - lastCanvasPos.y).toDouble()
                                    ).toFloat()
                                    if (dist >= 1.2f) {
                                        onStrokeMove(nextCanvasPos, dist * currentZoom, tracked.pressure)
                                        lastCanvasPos = nextCanvasPos
                                    }
                                }
                                tracked.consume()
                            }
                        } else {
                            // End of multitouch when all fingers lift
                            if (pressedPointers.isEmpty()) {
                                break
                            }
                        }
                    }
                }
            }
    ) {
        // Layer 1: Paper background, pattern, and optional imported background/reference image
        Canvas(modifier = Modifier.fillMaxSize()) {
            val base = ViewportMath.fitScale(
                size.width.toInt(), size.height.toInt(),
                documentSize.width, documentSize.height
            )
            val offX = ViewportMath.centerOffsetX(size.width.toInt(), documentSize.width, base)
            val offY = ViewportMath.centerOffsetY(size.height.toInt(), documentSize.height, base)
            val docW = documentSize.width.toFloat()
            val docH = documentSize.height.toFloat()
            withTransform({
                translate(left = offX + panOffset.x, top = offY + panOffset.y)
                scale(scaleX = base * zoom, scaleY = base * zoom, pivot = Offset.Zero)
            }) {
                // Cached paper+pattern bitmap (document resolution), drawn in doc space
                patternBitmap.value?.let { pb ->
                    drawImage(
                        image = pb,
                        dstOffset = IntOffset(-48, -48),
                        dstSize = IntSize((docW + 96f).roundToInt(), (docH + 96f).roundToInt())
                    )
                } ?: drawRect(
                    color = canvasBackgroundColor,
                    topLeft = Offset(-48f, -48f),
                    size = Size(docW + 96f, docH + 96f)
                )

                if (imageBitmap != null) {
                    val imgScale = minOf(
                        docW / imageBitmap.width.toFloat(),
                        docH / imageBitmap.height.toFloat()
                    )
                    val dstW = (imageBitmap.width * imgScale).roundToInt().coerceAtLeast(1)
                    val dstH = (imageBitmap.height * imgScale).roundToInt().coerceAtLeast(1)
                    val dstX = ((docW - dstW) / 2f).roundToInt()
                    val dstY = ((docH - dstH) / 2f).roundToInt()
                    drawImage(
                        image = imageBitmap,
                        dstOffset = IntOffset(dstX, dstY),
                        dstSize = IntSize(dstW, dstH),
                        alpha = backgroundImageAlpha.coerceIn(0.05f, 1f)
                    )
                }
            }
        }

        // Layer 2: blit the cached per-layer bitmaps (bottom to top). Eraser strokes were
        // already applied inside each layer's bitmap, so erase stays layer-local.
        val bitmaps = layerBitmaps.value
        if (bitmaps.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val base = ViewportMath.fitScale(
                    size.width.toInt(), size.height.toInt(),
                    documentSize.width, documentSize.height
                )
                val offX = ViewportMath.centerOffsetX(size.width.toInt(), documentSize.width, base)
                val offY = ViewportMath.centerOffsetY(size.height.toInt(), documentSize.height, base)
                // Bitmap pixels are view-space at zoom=1: screen = v*zoom + off*(1-zoom) + pan
                val dstX = (offX * (1f - zoom) + panOffset.x).roundToInt()
                val dstY = (offY * (1f - zoom) + panOffset.y).roundToInt()
                val dstW = (size.width * zoom).roundToInt().coerceAtLeast(1)
                val dstH = (size.height * zoom).roundToInt().coerceAtLeast(1)
                for (layer in layers) {
                    if (!layer.visible) continue
                    val bmp = bitmaps[layer.id] ?: continue
                    drawImage(
                        image = bmp,
                        dstOffset = IntOffset(dstX, dstY),
                        dstSize = IntSize(dstW, dstH)
                    )
                }
            }
        }

        // In-progress stroke renders above all layers
        if (activeStroke != null) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                val base = ViewportMath.fitScale(
                    size.width.toInt(), size.height.toInt(),
                    documentSize.width, documentSize.height
                )
                val offX = ViewportMath.centerOffsetX(size.width.toInt(), documentSize.width, base)
                val offY = ViewportMath.centerOffsetY(size.height.toInt(), documentSize.height, base)
                withTransform({
                    translate(left = offX + panOffset.x, top = offY + panOffset.y)
                    scale(scaleX = base * zoom, scaleY = base * zoom, pivot = Offset.Zero)
                }) {
                    // Live symmetry preview: draw all mirrored/rotated variants of the in-progress stroke
                    for (variant in symmetricStrokeVariants(
                        activeStroke,
                        symmetryMode,
                        documentSize.width / 2f,
                        documentSize.height / 2f
                    )) {
                        drawEvoStroke(variant)
                    }
                }
            }
        }

        // Selection overlay (select mode only — never part of exports)
        if (drawMode == DrawMode.SELECT && (selectionBounds != null || selectionRect != null)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val base = ViewportMath.fitScale(
                    size.width.toInt(), size.height.toInt(),
                    documentSize.width, documentSize.height
                )
                val offX = ViewportMath.centerOffsetX(size.width.toInt(), documentSize.width, base)
                val offY = ViewportMath.centerOffsetY(size.height.toInt(), documentSize.height, base)
                withTransform({
                    translate(left = offX + panOffset.x, top = offY + panOffset.y)
                    scale(scaleX = base * zoom, scaleY = base * zoom, pivot = Offset.Zero)
                }) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    val lineW = 2.5f / (base * zoom)
                    fun drawMarquee(b: Bounds, fillAlpha: Float) {
                        drawRect(
                            color = selectionColor.copy(alpha = fillAlpha),
                            topLeft = Offset(b.minX, b.minY),
                            size = Size(b.maxX - b.minX, b.maxY - b.minY)
                        )
                        drawRect(
                            color = selectionColor,
                            topLeft = Offset(b.minX, b.minY),
                            size = Size(b.maxX - b.minX, b.maxY - b.minY),
                            style = Stroke(width = lineW, pathEffect = dash)
                        )
                    }
                    selectionBounds?.let { drawMarquee(it, 0.12f) }
                    selectionRect?.let { drawMarquee(it, 0.08f) }
                }
            }
        }

        // Layer 3: Touch-press visual ripple overlay
        if (touchRippleEnabled && touchRipple != null && rippleProgress.value < 1f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val base = ViewportMath.fitScale(
                    size.width.toInt(), size.height.toInt(),
                    documentSize.width, documentSize.height
                )
                val offX = ViewportMath.centerOffsetX(size.width.toInt(), documentSize.width, base)
                val offY = ViewportMath.centerOffsetY(size.height.toInt(), documentSize.height, base)
                val p = rippleProgress.value
                val screenPos = Offset(
                    touchRipple.x * base * zoom + offX + panOffset.x,
                    touchRipple.y * base * zoom + offY + panOffset.y
                )
                val rippleColor = Color(touchRipple.colorArgb.toInt()).copy(alpha = (1f - p) * 0.45f)
                drawCircle(
                    color = rippleColor,
                    radius = (10f + 34f * p),
                    center = screenPos,
                    style = Stroke(width = 3f * (1f - p * 0.5f))
                )
            }
        }
    }
}

