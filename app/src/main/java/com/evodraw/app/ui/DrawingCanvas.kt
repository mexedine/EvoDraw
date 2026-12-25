package com.evodraw.app.ui

import android.graphics.Bitmap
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.TouchRippleEvent
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun DrawingCanvas(
    strokes: List<DrawStroke>,
    activeStroke: DrawStroke?,
    canvasBackgroundColor: Color,
    canvasPattern: CanvasPattern,
    backgroundBitmap: Bitmap?,
    backgroundImageAlpha: Float,
    zoom: Float,
    panOffset: Offset,
    touchRipple: TouchRippleEvent?,
    touchRippleEnabled: Boolean,
    onCanvasSizeChanged: (IntSize) -> Unit,
    onStrokeStart: (Offset) -> Unit,
    onStrokeMove: (Offset, Float) -> Unit,
    onStrokeEnd: () -> Unit,
    onStrokeCancel: () -> Unit,
    onTransformGesture: (zoomDelta: Float, panDelta: Offset, centroid: Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(backgroundBitmap) { backgroundBitmap?.asImageBitmap() }
    val currentZoom by rememberUpdatedState(zoom)
    val currentPan by rememberUpdatedState(panOffset)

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

                    fun screenToCanvas(pos: Offset): Offset {
                        return (pos - currentPan) / currentZoom
                    }

                    var lastCanvasPos = screenToCanvas(firstDown.position)
                    onStrokeStart(lastCanvasPos)
                    firstDown.consume()

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedPointers = event.changes.filter { it.pressed }

                        if (pressedPointers.size >= 2) {
                            if (!isMultitouchGesture) {
                                isMultitouchGesture = true
                                activePointerId = null
                                onStrokeCancel()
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
                                onStrokeEnd()
                                break
                            } else {
                                val nextCanvasPos = screenToCanvas(tracked.position)
                                val dist = hypot(
                                    (nextCanvasPos.x - lastCanvasPos.x).toDouble(),
                                    (nextCanvasPos.y - lastCanvasPos.y).toDouble()
                                ).toFloat()
                                if (dist >= 1.2f) {
                                    onStrokeMove(nextCanvasPos, dist * currentZoom)
                                    lastCanvasPos = nextCanvasPos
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
            val viewLeft = -panOffset.x / zoom
            val viewTop = -panOffset.y / zoom
            val viewWidth = size.width / zoom
            val viewHeight = size.height / zoom
            withTransform({
                translate(left = panOffset.x, top = panOffset.y)
                scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
            }) {
                drawCanvasPattern(
                    backgroundColor = canvasBackgroundColor,
                    pattern = canvasPattern,
                    width = viewWidth + 96f,
                    height = viewHeight + 96f,
                    startX = viewLeft - 48f,
                    startY = viewTop - 48f
                )

                if (imageBitmap != null) {
                    val scale = minOf(
                        size.width / imageBitmap.width.toFloat(),
                        size.height / imageBitmap.height.toFloat()
                    )
                    val dstW = (imageBitmap.width * scale).roundToInt().coerceAtLeast(1)
                    val dstH = (imageBitmap.height * scale).roundToInt().coerceAtLeast(1)
                    val dstX = ((size.width - dstW) / 2f).roundToInt()
                    val dstY = ((size.height - dstH) / 2f).roundToInt()
                    drawImage(
                        image = imageBitmap,
                        dstOffset = IntOffset(dstX, dstY),
                        dstSize = IntSize(dstW, dstH),
                        alpha = backgroundImageAlpha.coerceIn(0.05f, 1f)
                    )
                }
            }
        }

        // Layer 2: Offscreen-composited strokes so BlendMode.Clear eraser never turns black
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
        ) {
            withTransform({
                translate(left = panOffset.x, top = panOffset.y)
                scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
            }) {
                for (stroke in strokes) {
                    drawEvoStroke(stroke)
                }
                if (activeStroke != null) {
                    drawEvoStroke(activeStroke)
                }
            }
        }

        // Layer 3: Touch-press visual ripple overlay
        if (touchRippleEnabled && touchRipple != null && rippleProgress.value < 1f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val p = rippleProgress.value
                val screenPos = Offset(
                    touchRipple.x * zoom + panOffset.x,
                    touchRipple.y * zoom + panOffset.y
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
