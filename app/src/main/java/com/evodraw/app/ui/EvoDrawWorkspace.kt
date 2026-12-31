package com.evodraw.app.ui

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.evodraw.app.model.BlendMode
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.DrawMode
import com.evodraw.app.model.Layer
import com.evodraw.app.model.SymmetryMode
import com.evodraw.app.viewmodel.DrawingUiState
import com.evodraw.app.viewmodel.DrawingViewModel
import kotlin.math.min
import kotlin.math.roundToInt

private val ChromePanelColor = Color(0xF5242424)
private val WAccent = Color(0xFFFFB340)
private val WText = Color(0xFFF0F0F0)
private val WMuted = Color(0xFFBDBDBD)
private val WSelected = Color(0xFF3D2E12)
private enum class ChromePanelMode { NONE, BRUSH, COLOR, LAYERS }

@Composable
fun EvoDrawWorkspaceChrome(
    state: DrawingUiState,
    viewModel: DrawingViewModel,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onBrushStudio: () -> Unit,
    onColorStudio: () -> Unit,
    onLayersAdvanced: () -> Unit,
    onSettings: () -> Unit,
    onPrint: () -> Unit,
    onClear: () -> Unit,
    onFlipCanvas: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onDeleteSelection: () -> Unit
) {
    var panel by rememberSaveable { mutableStateOf(ChromePanelMode.NONE) }
    var visible by rememberSaveable { mutableStateOf(true) }
    var menu by remember { mutableStateOf(false) }

    // Touch target sizes respecting largeTouchTargets setting
    val largeTargets = state.uiCustomization.largeTouchTargets
    val iconTouchSize = if (largeTargets) 48.dp else 44.dp
    val iconImageSize = if (largeTargets) 24.dp else 22.dp
    val toolTouchSize = if (largeTargets) 48.dp else 40.dp
    val toolImageSize = if (largeTargets) 24.dp else 20.dp
    val bottomBarTouchSize = if (largeTargets) 48.dp else 40.dp

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val tablet = maxWidth >= 840.dp
        if (visible) {
            AnimatedVisibility(true, Modifier.align(Alignment.TopCenter).padding(top = 6.dp, start = 12.dp, end = 12.dp),
                enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
                WSurface(Modifier.fillMaxWidth().widthIn(max = 680.dp)) {
                    Row(Modifier.height(52.dp).padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        WIcon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, size = iconTouchSize, imageSize = iconImageSize)
                        Column(Modifier.weight(1f).padding(start = 5.dp)) {
                            Text("EvoDraw", color = WText, fontWeight = FontWeight.SemiBold)
                            Text("Untitled", color = WMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Text("${(state.zoom * 100).roundToInt()}%", color = WMuted,
                            style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 7.dp))
                        WIcon(Icons.AutoMirrored.Rounded.Undo, "Undo", viewModel::undo, enabled = state.canUndo, size = iconTouchSize, imageSize = iconImageSize)
                        WIcon(Icons.AutoMirrored.Rounded.Redo, "Redo", viewModel::redo, enabled = state.canRedo, size = iconTouchSize, imageSize = iconImageSize)
                        WIcon(Icons.Rounded.IosShare, "Export", onExport, size = iconTouchSize, imageSize = iconImageSize)
                        Box {
                            WIcon(Icons.Rounded.MoreVert, "More options", { menu = true }, size = iconTouchSize, imageSize = iconImageSize)
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(text = { Text("Brush Studio") }, onClick = { menu = false; onBrushStudio() })
                                DropdownMenuItem(text = { Text("Color Studio") }, onClick = { menu = false; onColorStudio() })
                                DropdownMenuItem(text = { Text("Layers") }, onClick = { menu = false; panel = ChromePanelMode.LAYERS })
                                DropdownMenuItem(text = { Text("Print") }, onClick = { menu = false; onPrint() })
                                DropdownMenuItem(text = { Text("Clear canvas") }, onClick = { menu = false; onClear() })
                                DropdownMenuItem(text = { Text("Customize workspace") }, onClick = { menu = false; onSettings() })
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(true, Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
                enter = slideInHorizontally { -it } + fadeIn(), exit = slideOutHorizontally { -it } + fadeOut()) {
                WSurface {
                    Column(Modifier.padding(6.dp).verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        WTool(Icons.Rounded.Brush, "Brush", state.drawMode == DrawMode.DRAW && state.selectedBrush != BrushType.ERASER, size = toolTouchSize, imageSize = toolImageSize) {
                            if (state.selectedBrush == BrushType.ERASER) viewModel.selectBrush(state.lastNonEraserBrush)
                            viewModel.setDrawMode(DrawMode.DRAW)
                            panel = if (panel == ChromePanelMode.BRUSH) ChromePanelMode.NONE else ChromePanelMode.BRUSH
                        }
                        WTool(Icons.Rounded.AutoFixOff, "Eraser", state.drawMode == DrawMode.DRAW && state.selectedBrush == BrushType.ERASER, size = toolTouchSize, imageSize = toolImageSize) {
                            if (state.selectedBrush != BrushType.ERASER) viewModel.selectBrush(BrushType.ERASER)
                            viewModel.setDrawMode(DrawMode.DRAW)
                            panel = if (panel == ChromePanelMode.BRUSH) ChromePanelMode.NONE else ChromePanelMode.BRUSH
                        }
                        WTool(Icons.Rounded.BlurOn, "Smudge (coming soon)", false, false, size = toolTouchSize, imageSize = toolImageSize) {}
                        WTool(Icons.Rounded.FormatColorFill, "Fill", state.drawMode == DrawMode.FILL, size = toolTouchSize, imageSize = toolImageSize) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.FILL) DrawMode.DRAW else DrawMode.FILL); panel = ChromePanelMode.NONE
                        }
                        WTool(Icons.Rounded.Colorize, "Eyedropper", state.drawMode == DrawMode.EYEDROPPER, size = toolTouchSize, imageSize = toolImageSize) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.EYEDROPPER) DrawMode.DRAW else DrawMode.EYEDROPPER); panel = ChromePanelMode.NONE
                        }
                        WTool(Icons.Rounded.SelectAll, "Lasso / selection", state.drawMode == DrawMode.SELECT, size = toolTouchSize, imageSize = toolImageSize) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.SELECT) DrawMode.DRAW else DrawMode.SELECT); panel = ChromePanelMode.NONE
                        }
                        WTool(Icons.Rounded.TextFields, "Text", state.drawMode == DrawMode.TEXT, size = toolTouchSize, imageSize = toolImageSize) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.TEXT) DrawMode.DRAW else DrawMode.TEXT); panel = ChromePanelMode.NONE
                        }
                        WTool(Icons.Rounded.Category, "Shapes", state.selectedShapeTool.name != "FREEHAND" && state.drawMode == DrawMode.DRAW, size = toolTouchSize, imageSize = toolImageSize) {
                            viewModel.setDrawMode(DrawMode.DRAW); panel = ChromePanelMode.NONE; onBrushStudio()
                        }
                        HorizontalDivider(Modifier.padding(vertical = 4.dp), color = WMuted.copy(alpha = .25f))
                        val modes = SymmetryMode.entries
                        val idx = modes.indexOf(state.uiCustomization.symmetryMode).coerceAtLeast(0)
                        WTool(Icons.Rounded.Flip, "Symmetry: ${state.uiCustomization.symmetryMode.name}",
                            state.uiCustomization.symmetryMode != SymmetryMode.NONE, size = toolTouchSize, imageSize = toolImageSize) {
                            viewModel.selectSymmetry(modes[(idx + 1) % modes.size])
                        }
                    }
                }
            }

            AnimatedVisibility(panel == ChromePanelMode.BRUSH, Modifier.align(Alignment.CenterStart).padding(start = 76.dp),
                enter = slideInHorizontally { -it / 3 } + fadeIn(), exit = slideOutHorizontally { -it / 3 } + fadeOut()) {
                WSurface(Modifier.width(244.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (state.selectedBrush == BrushType.ERASER) "Eraser" else "Brush settings",
                                color = WText, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            WIcon(Icons.Rounded.Close, "Close", { panel = ChromePanelMode.NONE }, size = iconTouchSize, imageSize = iconImageSize)
                        }
                        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(state.brushSize.coerceIn(2f, 42f).dp).clip(CircleShape)
                                .background(Color(state.selectedColorArgb.toInt()).copy(alpha = state.brushAlpha)))
                        }
                        WSlider("Size", "${state.brushSize.roundToInt()} px", state.brushSize, 2f..96f, viewModel::updateBrushSize)
                        WSlider("Opacity", "${(state.brushAlpha * 100).roundToInt()}%", state.brushAlpha, .05f..1f, viewModel::updateBrushAlpha)
                        val smooth = (state.uiCustomization.strokeSmoothing / .95f * 10f).coerceIn(0f, 10f)
                        WSlider("Stabilizer", smooth.roundToInt().toString(), smooth, 0f..10f) { value ->
                            viewModel.updateUiCustomization { customization ->
                                customization.copy(strokeSmoothing = (value / 10f * .95f).coerceIn(0f, .95f))
                            }
                        }
                        OutlinedButton({ panel = ChromePanelMode.NONE; onBrushStudio() }, Modifier.fillMaxWidth()) {
                            Text("Open Brush Studio", color = WText)
                        }
                    }
                }
            }

            AnimatedVisibility(panel == ChromePanelMode.COLOR, Modifier.align(Alignment.BottomCenter)
                .navigationBarsPadding().padding(bottom = 76.dp, start = 12.dp, end = 12.dp),
                enter = slideInVertically { it / 3 } + fadeIn(), exit = slideOutVertically { it / 3 } + fadeOut()) {
                val hsv = remember(state.selectedColorArgb) {
                    FloatArray(3).also { android.graphics.Color.colorToHSV(state.selectedColorArgb.toInt(), it) }
                }
                fun makeColor(h: Float, s: Float, v: Float): Long =
                    android.graphics.Color.HSVToColor(floatArrayOf(h.coerceIn(0f,360f),s.coerceIn(0f,1f),v.coerceIn(0f,1f))).toLong() and 0xFFFFFFFFL
                WSurface(Modifier.widthIn(max = 310.dp).fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(30.dp).clip(CircleShape).background(Color(state.selectedColorArgb.toInt())))
                            Spacer(Modifier.width(8.dp))
                            Text(String.format("#%06X", 0xFFFFFF and state.selectedColorArgb.toInt()), color = WText,
                                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            WIcon(Icons.Rounded.Close, "Close", { panel = ChromePanelMode.NONE }, size = iconTouchSize, imageSize = iconImageSize)
                        }
                        WSlider("Hue", hsv[0].roundToInt().toString(), hsv[0], 0f..360f) { viewModel.selectBrushColor(makeColor(it,hsv[1],hsv[2])) }
                        WSlider("Saturation", "${(hsv[1]*100).roundToInt()}%", hsv[1], 0f..1f) { viewModel.selectBrushColor(makeColor(hsv[0],it,hsv[2])) }
                        WSlider("Value", "${(hsv[2]*100).roundToInt()}%", hsv[2], 0f..1f) { viewModel.selectBrushColor(makeColor(hsv[0],hsv[1],it)) }
                        WSlider("Brush opacity", "${(state.brushAlpha*100).roundToInt()}%", state.brushAlpha, .05f..1f, viewModel::updateBrushAlpha)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.recentColors.take(8).forEach { argb ->
                                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(argb.toInt()))
                                    .border(1.dp, WMuted, CircleShape).clickable { viewModel.selectBrushColor(argb) })
                            }
                        }
                        OutlinedButton({ panel = ChromePanelMode.NONE; onColorStudio() }, Modifier.fillMaxWidth()) {
                            Text("Open Color Studio", color = WText)
                        }
                    }
                }
            }

            AnimatedVisibility(tablet || panel == ChromePanelMode.LAYERS,
                Modifier.align(Alignment.CenterEnd).padding(end = 12.dp, top = 72.dp, bottom = 76.dp),
                enter = slideInHorizontally { it / 3 } + fadeIn(), exit = slideOutHorizontally { it / 3 } + fadeOut()) {
                val active = state.layers.firstOrNull { it.id == state.activeLayerId }
                WSurface(Modifier.width(292.dp).fillMaxHeight(.86f)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Layers", color = WText, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(state.layers.size.toString(), color = WMuted)
                            if (!tablet) WIcon(Icons.Rounded.Close, "Close layers", { panel = ChromePanelMode.NONE }, size = iconTouchSize, imageSize = iconImageSize)
                        }
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.layers.asReversed().forEach { layer ->
                                var blendMenu by rememberSaveable(layer.id) { mutableStateOf(false) }
                                Surface(Modifier.fillMaxWidth().clickable { viewModel.selectLayer(layer.id) },
                                    shape = RoundedCornerShape(12.dp), color = if (layer.id == state.activeLayerId) WSelected else Color(0xFF303030)) {
                                    Row(Modifier.padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
                                        WLayerThumbnail(layer, state.documentSize.width, state.documentSize.height)
                                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                            Text(layer.name, color = WText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Box {
                                                Text("${layer.blendMode.name} · ${(layer.opacity*100).roundToInt()}%",
                                                    color = WMuted, style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.clickable { blendMenu = true })
                                                DropdownMenu(blendMenu, { blendMenu = false }) {
                                                    BlendMode.entries.forEach { mode ->
                                                        DropdownMenuItem(text = { Text(mode.name.replace('_',' ')) }, onClick = { blendMenu = false; viewModel.setLayerBlendMode(layer.id, mode) })
                                                    }
                                                }
                                            }
                                        }
                                        WIcon(if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                            "Toggle visibility", { viewModel.setLayerVisible(layer.id, !layer.visible) }, 34, selected = layer.visible)
                                    }
                                }
                            }
                        }
                        if (active != null) {
                            WSlider("Layer opacity", "${(active.opacity*100).roundToInt()}%", active.opacity, .05f..1f) {
                                viewModel.setLayerOpacity(active.id, it)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                OutlinedButton({ viewModel.duplicateLayer(active.id) }, Modifier.weight(1f)) { Text("Duplicate", color = WText) }
                                OutlinedButton({ viewModel.removeLayer(active.id) }, Modifier.weight(1f), enabled = state.layers.size > 1) { Text("Delete", color = WText) }
                            }
                        }
                        Button(viewModel::addLayer, Modifier.fillMaxWidth()) { Text("＋  Add layer", color = Color(0xFF111111)) }
                        TextButton(onLayersAdvanced, Modifier.align(Alignment.CenterHorizontally)) {
                            Text("Advanced layer controls", color = WMuted)
                        }
                    }
                }
            }

            AnimatedVisibility(true, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 10.dp),
                enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                WSurface(shape = RoundedCornerShape(28.dp)) {
                    Row(Modifier.padding(horizontal = 5.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        WIcon(Icons.AutoMirrored.Rounded.Undo, "Undo", viewModel::undo, size = bottomBarTouchSize, imageSize = iconImageSize, enabled = state.canUndo)
                        WIcon(Icons.AutoMirrored.Rounded.Redo, "Redo", viewModel::redo, size = bottomBarTouchSize, imageSize = iconImageSize, enabled = state.canRedo)
                        WDivider()
                        WIcon(Icons.Rounded.FitScreen, "Fit canvas", viewModel::resetViewport, size = bottomBarTouchSize, imageSize = iconImageSize)
                        WIcon(Icons.Rounded.Flip, "Flip canvas view", onFlipCanvas, size = bottomBarTouchSize, imageSize = iconImageSize)
                        WDivider()
                        WIcon(Icons.Rounded.Layers, "Layers", { panel = if (panel == ChromePanelMode.LAYERS) ChromePanelMode.NONE else ChromePanelMode.LAYERS }, size = bottomBarTouchSize, imageSize = iconImageSize, selected = panel == ChromePanelMode.LAYERS)
                        Box(Modifier.size(bottomBarTouchSize).clip(RoundedCornerShape(14.dp)).clickable {
                            panel = if (panel == ChromePanelMode.COLOR) ChromePanelMode.NONE else ChromePanelMode.COLOR
                        }, contentAlignment = Alignment.Center) {
                            Box(
                                Modifier.size(if (largeTargets) 24.dp else 20.dp)
                                    .clip(CircleShape)
                                    .background(Color(state.selectedColorArgb.toInt()))
                                    .border(2.dp, WMuted, CircleShape)
                            )
                        }
                        WDivider()
                        WIcon(Icons.Rounded.CloseFullscreen, "Hide interface", { visible = false }, size = bottomBarTouchSize, imageSize = iconImageSize)
                    }
                }
            }

            // Chrome hidden: one floating button brings the interface back
            AnimatedVisibility(!visible, Modifier.align(Alignment.TopEnd)
                .statusBarsPadding().padding(12.dp),
                enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                WSurface(shape = CircleShape) {
                    Box(Modifier.size(if (largeTargets) 52.dp else 44.dp).clip(CircleShape).clickable { visible = true },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.FullscreenExit, "Show interface", Modifier.size(if (largeTargets) 26.dp else 22.dp), tint = WAccent)
                    }
                }
            }
        }
    }
}

// --- Helper composables ---

@Composable
private fun WSurface(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(20.dp), content: @Composable () -> Unit) {
    Surface(Modifier.shadow(10.dp, shape).then(modifier).border(1.dp, Color(0xFF414141), shape),
        shape = shape, color = ChromePanelColor, contentColor = WText, tonalElevation = 0.dp, content = content)
}

@Composable
private fun WIcon(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    size: Int = 44,
    imageSize: Int = 22,
    enabled: Boolean = true,
    selected: Boolean = false
) {
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) WSelected else Color.Transparent)
            .clickable(enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, Modifier.size(imageSize.dp), tint = if (!enabled) WMuted.copy(alpha = .35f) else if (selected) WAccent else WMuted)
    }
}

@Composable
private fun WTool(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    size: Int = 44,
    imageSize: Int = 22
) = WIcon(icon, label, onClick, size = size, imageSize = imageSize, enabled = enabled, selected = selected)

@Composable
private fun WDivider() {
    VerticalDivider(Modifier.height(27.dp).padding(horizontal = 2.dp), color = WMuted.copy(alpha = .25f))
}

@Composable
private fun WSlider(label: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = WText, style = MaterialTheme.typography.labelMedium)
            Text(valueLabel, color = WMuted, style = MaterialTheme.typography.labelMedium)
        }
        Slider(value.coerceIn(range.start, range.endInclusive), onChange, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = WAccent, activeTrackColor = WAccent,
                inactiveTrackColor = WMuted.copy(alpha = .35f)))
    }
}

@Composable
private fun WLayerThumbnail(layer: Layer, documentWidth: Int, documentHeight: Int) {
    Box(
        Modifier.size(42.dp).clip(RoundedCornerShape(7.dp))
            .background(Color(0xFFE8E8E8))
            .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(7.dp))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val docW = documentWidth.coerceAtLeast(1).toFloat()
            val docH = documentHeight.coerceAtLeast(1).toFloat()
            val scale = min(size.width / docW, size.height / docH)
            val offsetX = (size.width - docW * scale) / 2f
            val offsetY = (size.height - docH * scale) / 2f
            layer.strokes.takeLast(40).forEach { stroke ->
                val points = stroke.points
                if (points.isNotEmpty()) {
                    val path = Path().apply {
                        moveTo(offsetX + points.first().x * scale, offsetY + points.first().y * scale)
                        points.drop(1).forEach { point ->
                            lineTo(offsetX + point.x * scale, offsetY + point.y * scale)
                        }
                    }
                    drawPath(
                        path,
                        Color(stroke.colorArgb.toInt()).copy(alpha = if (layer.visible) stroke.alpha else 0.14f),
                        style = Stroke(width = (stroke.strokeWidth * scale).coerceAtLeast(0.75f))
                    )
                }
            }
        }
    }
}