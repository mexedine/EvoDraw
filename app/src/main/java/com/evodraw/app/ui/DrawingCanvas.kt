package com.evodraw.app.ui

import android.graphics.Bitmap
import com.evodraw.app.io.EvoBitmapRenderer
import com.evodraw.app.model.BlendMode
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.graphics.BlendMode as ComposeBlendMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.evodraw.app.io.EvoLayerBitmapCache
import com.evodraw.app.model.Bounds
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.PointerKind
import com.evodraw.app.model.stylusTakeoverId
import com.evodraw.app.model.DrawMode
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.Layer
import com.evodraw.app.model.TouchRippleEvent
import com.evodraw.app.model.ViewportMath
import com.evodraw.app.model.SymmetryMode
import com.evodraw.app.model.onionGhostLayer
import com.evodraw.app.model.eraserTipFor
import com.evodraw.app.model.symmetricStrokeVariants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Which selection handle a pointer grabbed (scale corners / rotate). */
private enum class SelectionHandle { TOP_LEFT, TOP_RIGHT, BOTTOM_RIGHT, BOTTOM_LEFT, ROTATE }


private fun documentToScreen(
    point: Offset, viewSize: IntSize, documentSize: IntSize,
    totalScale: Float, panOffset: Offset, rotationDegrees: Float
): Offset {
    val mapped = ViewportMath.documentToScreen(
        point.x, point.y, viewSize.width, viewSize.height,
        documentSize.width, documentSize.height, totalScale,
        panOffset.x, panOffset.y, rotationDegrees
    )
    return Offset(mapped.x, mapped.y)
}

private fun screenToDocument(
    point: Offset, viewSize: IntSize, documentSize: IntSize,
    totalScale: Float, panOffset: Offset, rotationDegrees: Float
): Offset {
    val mapped = ViewportMath.screenToDocument(
        point.x, point.y, viewSize.width, viewSize.height,
        documentSize.width, documentSize.height, totalScale,
        panOffset.x, panOffset.y, rotationDegrees
    )
    return Offset(mapped.x, mapped.y)
}

/** Shared transform for paper, ink, selection overlays, and the page boundary. */
private inline fun DrawScope.withDocumentTransform(
    documentSize: IntSize, panOffset: Offset, totalScale: Float,
    rotationDegrees: Float, block: DrawScope.() -> Unit
) {
    val dc = Offset(documentSize.width / 2f, documentSize.height / 2f)
    withTransform({
        translate(left = size.width / 2f + panOffset.x, top = size.height / 2f + panOffset.y)
        rotate(degrees = rotationDegrees, pivot = Offset.Zero)
        scale(scaleX = totalScale, scaleY = totalScale, pivot = Offset.Zero)
        translate(left = -dc.x, top = -dc.y)
    }, block)
}

/** Maps a layer [BlendMode] to a compose draw blend mode for the live canvas blit. */
private fun BlendMode.toComposeBlendMode(): ComposeBlendMode = when (this) {
    BlendMode.NORMAL -> ComposeBlendMode.SrcOver
    BlendMode.MULTIPLY -> ComposeBlendMode.Multiply
    BlendMode.SCREEN -> ComposeBlendMode.Screen
    BlendMode.ADD -> ComposeBlendMode.Plus
    BlendMode.DARKEN -> ComposeBlendMode.Darken
    BlendMode.LIGHTEN -> ComposeBlendMode.Lighten
}

@Composable
fun DrawingCanvas(
    layers: List<Layer>,
    activeStroke: DrawStroke?,
    canvasBackgroundColor: Color,
    workspaceBackgroundColor: Color = Color(0xFFE7E9EE),
    canvasPattern: CanvasPattern,
    guideSpacingPx: Float = 48f,
    backgroundBitmap: Bitmap?,
    backgroundImageAlpha: Float,
    imageTransform: com.evodraw.app.model.ImageTransform = com.evodraw.app.model.ImageTransform.IDENTITY,
    zoom: Float,
    panOffset: Offset,
    rotationDegrees: Float = 0f,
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
    onTransformGesture: (zoomDelta: Float, panDelta: Offset, rotationDeltaDegrees: Float, centroid: Offset) -> Unit,
    // Selection mode: marquee drag / tap-select / move, reported in document coordinates
    drawMode: DrawMode = DrawMode.DRAW,
    selectionColor: Color = Color(0xFF5B5CE2),
    symmetryMode: SymmetryMode = SymmetryMode.NONE,
    // Onion skinning: ghost of the layer below the active one, drawn on top at reduced alpha
    activeLayerId: Long = 1L,
    onionSkinEnabled: Boolean = false,
    onionSkinOpacity: Float = 0.35f,
    // Bumped by the system on memory pressure; clears the layer render cache
    memoryPressureTick: Int = 0,
    // BrushRegistry.generation: a brush edit must repaint layers already in the cache
    brushGeneration: Int = 0,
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
    // Selection transform handles: total scale + rotation (degrees, clockwise) since gesture start
    onSelectionTransformStart: () -> Unit = {},
    onSelectionTransformUpdate: (scale: Float, rotationDeg: Float) -> Unit = { _, _ -> },
    onSelectionTransformEnd: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(backgroundBitmap) { backgroundBitmap?.asImageBitmap() }
    val currentZoom by rememberUpdatedState(zoom)
    val currentPan by rememberUpdatedState(panOffset)
    val currentRotation by rememberUpdatedState(rotationDegrees)
    val currentDrawMode by rememberUpdatedState(drawMode)
    val currentSelectionBounds by rememberUpdatedState(selectionBounds)
    val currentViewSize by rememberUpdatedState(viewSize)
    val currentDocSize by rememberUpdatedState(documentSize)

    // Render cache: each layer is rasterized ONCE per content/view-size change on a worker
    // thread into an ImageBitmap, so committing a stroke only re-rasterizes the touched layer
    // and pan/zoom then only blits images instead of re-tracing every stroke path each frame.
    // The last published map stays on screen while the next one is built (no blank frame).
    val context = LocalContext.current
    val layerCache = remember(context) { EvoLayerBitmapCache.forContext(context.applicationContext) }
    val layerBitmaps = remember { mutableStateOf<Map<Long, ImageBitmap>>(emptyMap()) }
    // Keep the last live stroke over the old cache until its committed bitmap is ready.
    val handoffStroke = remember { mutableStateOf<DrawStroke?>(null) }
    SideEffect { activeStroke?.let { handoffStroke.value = it } }
    // System memory pressure: drop cached layer bitmaps (they re-rasterize on the next frame)
    LaunchedEffect(memoryPressureTick) {
        if (memoryPressureTick > 0) layerCache.clear()
    }
    LaunchedEffect(layers, viewSize, documentSize, brushGeneration) {
        val rendered = withContext(Dispatchers.Default) {
            layerCache.render(layers, viewSize, documentSize, brushGeneration) { !isActive }
                .mapValues { (_, bmp) -> bmp.asImageBitmap() }
        }
        layerBitmaps.value = rendered
        handoffStroke.value = null
    }

    // Paper + guide pattern is rasterized once per (pattern, bg, doc size) change at document
    // resolution, so panning keeps the grid glued to the document.
    val patternBitmap = remember(canvasPattern, canvasBackgroundColor, documentSize, guideSpacingPx) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(canvasPattern, canvasBackgroundColor, documentSize, guideSpacingPx) {
        patternBitmap.value = withContext(Dispatchers.Default) {
            val maxEdge = 1600
            val scale = minOf(1f, maxEdge / maxOf(documentSize.width, documentSize.height).toFloat())
            val w = maxOf(8, (documentSize.width * scale).roundToInt())
            val h = maxOf(8, (documentSize.height * scale).roundToInt())
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            // The pattern bitmap is doc-size * scale; the bitmap is drawn back into doc
            // space (1/scale), so the spacing must be pre-scaled to land at guideSpacingPx
            // in DOCUMENT pixels on large documents (e.g. 1600px cap on a 1920px doc)
            EvoBitmapRenderer.drawPatternToCanvas(
                c, canvasBackgroundColor.value.toLong().toInt(), canvasPattern, w.toFloat(), h.toFloat(),
                guideSpacingPx * scale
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
            .background(workspaceBackgroundColor)
            .clipToBounds()
            .onSizeChanged { onCanvasSizeChanged(it) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    var activePointerId: PointerId? = firstDown.id
                    var isMultitouchGesture = false
                    // Stylus input: ignore palm/finger contacts while the pen is down, and
                    // route eraser-tip contact to the eraser brush. A pen pressed while a
                    // finger is tracked takes over (palm rejection, see stylusTakeoverId).
                    var isStylus = firstDown.type == PointerType.Stylus || firstDown.type == PointerType.Eraser
                    // Barrel button: holding the stylus secondary button while touching routes
                    // the stroke to the eraser, same as the eraser tip (hardware affordance)
                    // BUTTON_STYLUS_SECONDARY = 0x4000 = 1 shl 14; PointerButtons.isPressed takes the bit index
                    val downButtons = awaitPointerEvent().buttons
                    var eraserTip = eraserTipFor(
                        isEraserContact = firstDown.type == PointerType.Eraser,
                        barrelSecondaryPressed = isStylus && downButtons.isPressed(14)
                    )

                    fun screenToCanvas(pos: Offset): Offset {
                        val total = ViewportMath.fitScale(
                            currentViewSize.width, currentViewSize.height,
                            currentDocSize.width, currentDocSize.height
                        ) * currentZoom
                        return screenToDocument(pos, currentViewSize, currentDocSize, total, currentPan, currentRotation)
                    }

                    var lastCanvasPos = screenToCanvas(firstDown.position)
                    val selecting = currentDrawMode == DrawMode.SELECT
                    val filling = currentDrawMode == DrawMode.FILL
                    val texting = currentDrawMode == DrawMode.TEXT
                    val picking = currentDrawMode == DrawMode.EYEDROPPER

                    fun canvasToScreen(pos: Offset): Offset {
                        val total = ViewportMath.fitScale(
                            currentViewSize.width, currentViewSize.height,
                            currentDocSize.width, currentDocSize.height
                        ) * currentZoom
                        return documentToScreen(pos, currentViewSize, currentDocSize, total, currentPan, currentRotation)
                    }

                    // In select mode with an active selection, corner handles scale and the
                    // handle above the top edge rotates the selection around its center.
                    fun handlePositions(): List<Pair<SelectionHandle, Offset>> {
                        val b = currentSelectionBounds ?: return emptyList()
                        val tl = canvasToScreen(Offset(b.minX, b.minY))
                        val tr = canvasToScreen(Offset(b.maxX, b.minY))
                        val br = canvasToScreen(Offset(b.maxX, b.maxY))
                        val bl = canvasToScreen(Offset(b.minX, b.maxY))
                        val topMid = Offset((tl.x + tr.x) / 2f, (tl.y + tr.y) / 2f)
                        return listOf(
                            SelectionHandle.TOP_LEFT to tl,
                            SelectionHandle.TOP_RIGHT to tr,
                            SelectionHandle.BOTTOM_RIGHT to br,
                            SelectionHandle.BOTTOM_LEFT to bl,
                            SelectionHandle.ROTATE to Offset(topMid.x, topMid.y - 44f)
                        )
                    }
                    fun handleAt(pos: Offset): SelectionHandle? =
                        handlePositions().firstOrNull { (handle, h) ->
                            hypot((pos.x - h.x).toDouble(), (pos.y - h.y).toDouble()).toFloat() <= 30f
                        }?.first

                    val transformHandle =
                        if (currentDrawMode == DrawMode.SELECT && currentSelectionBounds != null) {
                            handleAt(firstDown.position)
                        } else null

                    if (transformHandle != null) {
                        val b = currentSelectionBounds!!
                        val centerScreen = canvasToScreen(Offset((b.minX + b.maxX) / 2f, (b.minY + b.maxY) / 2f))
                        val startPos = firstDown.position
                        val startDist = hypot(
                            (startPos.x - centerScreen.x).toDouble(),
                            (startPos.y - centerScreen.y).toDouble()
                        ).toFloat()
                        val startAngle = atan2(startPos.y - centerScreen.y, startPos.x - centerScreen.x)
                        onSelectionTransformStart()
                        firstDown.consume()
                        while (true) {
                            val event = awaitPointerEvent()
                            val tracked = event.changes.firstOrNull { it.id == firstDown.id }
                            if (tracked == null || !tracked.pressed) {
                                tracked?.consume()
                                break
                            }
                            val pos = tracked.position
                            if (transformHandle == SelectionHandle.ROTATE) {
                                val angle = atan2(pos.y - centerScreen.y, pos.x - centerScreen.x)
                                var deg = Math.toDegrees((angle - startAngle).toDouble()).toFloat()
                                while (deg > 180f) deg -= 360f
                                while (deg <= -180f) deg += 360f
                                onSelectionTransformUpdate(1f, deg)
                            } else {
                                val dist = hypot(
                                    (pos.x - centerScreen.x).toDouble(),
                                    (pos.y - centerScreen.y).toDouble()
                                ).toFloat()
                                onSelectionTransformUpdate(if (startDist > 1f) dist / startDist else 1f, 0f)
                            }
                            tracked.consume()
                        }
                        onSelectionTransformEnd()
                        return@awaitEachGesture
                    }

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
                                    currentDrawMode == DrawMode.DRAW -> {
                                        handoffStroke.value = null
                                        onStrokeCancel()
                                    }
                                    // FILL/TEXT: tap already handled, nothing to cancel
                                }
                            }
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val rotationChange = event.calculateRotation()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (zoomChange != 1f || panChange != Offset.Zero || abs(rotationChange) > 0.01f) {
                                onTransformGesture(zoomChange, panChange, rotationChange, centroid)
                            }
                            event.changes.forEach { it.consume() }
                        } else if (!isMultitouchGesture) {
                            // Palm rejection: a pen pressed mid-finger-gesture takes over the
                            // stroke; the finger contact is abandoned, never merged into the ink
                            if (!isStylus) {
                                val takeoverId = stylusTakeoverId(
                                    trackedId = activePointerId?.value ?: -1L,
                                    trackedKind = PointerKind.TOUCH,
                                    pressed = event.changes.filter { it.pressed }.map { ch ->
                                        ch.id.value to when (ch.type) {
                                            PointerType.Stylus -> PointerKind.STYLUS
                                            PointerType.Eraser -> PointerKind.ERASER
                                            else -> PointerKind.TOUCH
                                        }
                                    }
                                )
                                if (takeoverId != null) {
                                    val pen = event.changes.first { it.id.value == takeoverId }
                                    if (currentDrawMode == DrawMode.DRAW) {
                                        handoffStroke.value = null
                                        onStrokeCancel()
                                    }
                                    activePointerId = pen.id
                                    isStylus = true
                                    eraserTip = eraserTipFor(
                                        isEraserContact = pen.type == PointerType.Eraser,
                                        barrelSecondaryPressed = event.buttons.isPressed(14) // BUTTON_STYLUS_SECONDARY bit
                                    )
                                    val pos = screenToCanvas(pen.position)
                                    lastCanvasPos = pos
                                    if (selecting) {
                                        onSelectionDragEnd(lastCanvasPos)
                                        onSelectionDragStart(pos)
                                    } else if (currentDrawMode == DrawMode.DRAW) {
                                        onStrokeStart(pos, pen.pressure, eraserTip)
                                    }
                                    pen.consume()
                                    continue
                                }
                            }
                            val tracked = event.changes.firstOrNull { it.id == activePointerId }
                            if (tracked == null || !tracked.pressed) {
                                if (tracked != null) tracked.consume()
                                if (selecting) onSelectionDragEnd(lastCanvasPos)
                                else if (currentDrawMode == DrawMode.DRAW) onStrokeEnd()
                                break
                            } else {
                                if (currentDrawMode == DrawMode.DRAW) {
                                    // Barrel button may be pressed/released mid-stroke
                                    eraserTip = eraserTipFor(
                                        isEraserContact = tracked.type == PointerType.Eraser,
                                        barrelSecondaryPressed = isStylus && event.buttons.isPressed(14)
                                    )
                                }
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
            val totalScale = ViewportMath.fitScale(
                size.width.toInt(), size.height.toInt(),
                documentSize.width, documentSize.height
            ) * zoom
            val docW = documentSize.width.toFloat()
            val docH = documentSize.height.toFloat()
            withDocumentTransform(documentSize, panOffset, totalScale, rotationDegrees) {
                // Cached paper+pattern bitmap (document resolution), drawn in doc space
                patternBitmap.value?.let { pb ->
                    drawImage(
                        image = pb,
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(documentSize.width, documentSize.height)
                    )
                } ?: drawRect(
                    color = canvasBackgroundColor,
                    topLeft = Offset.Zero,
                    size = Size(docW, docH)
                )

                if (imageBitmap != null) {
                    val placement = com.evodraw.app.model.ImagePlacement.placement(
                        docW, docH, imageBitmap.width, imageBitmap.height, imageTransform
                    )
                    if (placement != null) {
                        val dstW = placement.width.roundToInt().coerceAtLeast(1)
                        val dstH = placement.height.roundToInt().coerceAtLeast(1)
                        if (placement.rotationDeg == 0f) {
                            drawImage(
                                image = imageBitmap,
                                dstOffset = IntOffset(placement.left.roundToInt(), placement.top.roundToInt()),
                                dstSize = IntSize(dstW, dstH),
                                alpha = backgroundImageAlpha.coerceIn(0.05f, 1f)
                            )
                        } else {
                            withTransform({
                                rotate(
                                    degrees = placement.rotationDeg,
                                    pivot = Offset(placement.centerX, placement.centerY)
                                )
                            }) {
                                drawImage(
                                    image = imageBitmap,
                                    dstOffset = IntOffset(placement.left.roundToInt(), placement.top.roundToInt()),
                                    dstSize = IntSize(dstW, dstH),
                                    alpha = backgroundImageAlpha.coerceIn(0.05f, 1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Layer 2: cached layers are stored in document space, not viewport space.
        // They retain document-pixel detail when the user zooms in.
        val bitmaps = layerBitmaps.value
        if (bitmaps.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val totalScale = ViewportMath.fitScale(
                    size.width.toInt(), size.height.toInt(),
                    documentSize.width, documentSize.height
                ) * zoom
                withDocumentTransform(documentSize, panOffset, totalScale, rotationDegrees) {
                    for (layer in layers) {
                        if (!layer.visible) continue
                        val bmp = bitmaps[layer.id] ?: continue
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(documentSize.width, documentSize.height),
                            alpha = layer.opacity.coerceIn(0f, 1f),
                            blendMode = layer.blendMode.toComposeBlendMode()
                        )
                    }
                    if (onionSkinEnabled) {
                        val ghost = onionGhostLayer(layers, activeLayerId)
                        val ghostBmp = ghost?.let { bitmaps[it.id] }
                        if (ghost != null && ghostBmp != null) {
                            drawImage(
                                image = ghostBmp,
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(documentSize.width, documentSize.height),
                                alpha = onionSkinOpacity.coerceIn(0.05f, 0.9f)
                            )
                        }
                    }
                }
            }
        }

        // Keep the final live stroke above the previous cache until its replacement is published.
        val previewStrokes = listOfNotNull(handoffStroke.value, activeStroke).distinctBy { it.id }
        if (previewStrokes.isNotEmpty()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                val totalScale = ViewportMath.fitScale(
                    size.width.toInt(), size.height.toInt(),
                    documentSize.width, documentSize.height
                ) * zoom
                withDocumentTransform(documentSize, panOffset, totalScale, rotationDegrees) {
                    for (stroke in previewStrokes) {
                        for (variant in symmetricStrokeVariants(
                            stroke, symmetryMode,
                            documentSize.width / 2f, documentSize.height / 2f
                        )) {
                            drawEvoStroke(context, variant)
                        }
                    }
                }
            }
        }

        // Selection overlay (select mode only — never part of exports)
        if (drawMode == DrawMode.SELECT && (selectionBounds != null || selectionRect != null)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val totalScale = ViewportMath.fitScale(
                    size.width.toInt(), size.height.toInt(),
                    documentSize.width, documentSize.height
                ) * zoom
                withDocumentTransform(documentSize, panOffset, totalScale, rotationDegrees) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    val lineW = 2.5f / totalScale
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

                // Transform handles in screen space (constant tap size at any zoom),
                // drawn outside the document transform on purpose
                selectionBounds?.let { b ->
                    fun c2s(p: Offset): Offset = documentToScreen(
                        p, IntSize(size.width.toInt(), size.height.toInt()), documentSize,
                        totalScale, panOffset, rotationDegrees
                    )
                    val tl = c2s(Offset(b.minX, b.minY))
                    val tr = c2s(Offset(b.maxX, b.minY))
                    val br = c2s(Offset(b.maxX, b.maxY))
                    val bl = c2s(Offset(b.minX, b.maxY))
                    val topMid = Offset((tl.x + tr.x) / 2f, (tl.y + tr.y) / 2f)
                    val rotateHandle = Offset(topMid.x, topMid.y - 44f)
                    drawLine(
                        color = selectionColor,
                        start = topMid,
                        end = rotateHandle,
                        strokeWidth = 2.5f
                    )
                    for (h in listOf(tl, tr, br, bl)) {
                        drawCircle(Color.White, radius = 11f, center = h)
                        drawCircle(selectionColor, radius = 11f, center = h, style = Stroke(width = 3f))
                    }
                    drawCircle(Color.White, radius = 12f, center = rotateHandle)
                    drawCircle(selectionColor, radius = 12f, center = rotateHandle, style = Stroke(width = 3f))
                }
            }
        }

        // Layer 3: Touch-press visual ripple overlay
        if (touchRippleEnabled && touchRipple != null && rippleProgress.value < 1f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val totalScale = ViewportMath.fitScale(
                    size.width.toInt(), size.height.toInt(),
                    documentSize.width, documentSize.height
                ) * zoom
                val p = rippleProgress.value
                val screenPos = documentToScreen(
                    Offset(touchRipple.x, touchRipple.y),
                    IntSize(size.width.toInt(), size.height.toInt()),
                    documentSize, totalScale, panOffset, rotationDegrees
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
        // Document frame: rendered in the same document-space transform as the paper and
        // artwork, so it remains aligned during viewport navigation and never affects exports.
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("document-boundary")
        ) {
            val totalScale = (ViewportMath.fitScale(
                size.width.toInt(), size.height.toInt(),
                documentSize.width, documentSize.height
            ) * zoom).coerceAtLeast(0.0001f)
            val edgeColor = if (canvasBackgroundColor.luminance() > 0.5f) {
                Color.Black.copy(alpha = 0.52f)
            } else {
                Color.White.copy(alpha = 0.72f)
            }

            withDocumentTransform(documentSize, panOffset, totalScale, rotationDegrees) {
                val documentBounds = Size(documentSize.width.toFloat(), documentSize.height.toFloat())
                // A soft outer edge separates the sheet from the surrounding workspace.
                drawRect(
                    color = Color.Black.copy(alpha = 0.16f),
                    size = documentBounds,
                    style = Stroke(width = 2.5.dp.toPx() / totalScale)
                )
                // The crisp inner edge remains visible on both light and dark paper.
                drawRect(
                    color = edgeColor,
                    size = documentBounds,
                    style = Stroke(width = 0.9.dp.toPx() / totalScale)
                )
            }
        }

    }
}