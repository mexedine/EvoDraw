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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.evodraw.app.R
import com.evodraw.app.model.BlendMode
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.DrawMode
import com.evodraw.app.model.Layer
import com.evodraw.app.model.SymmetryMode
import com.evodraw.app.model.UiCustomization
import com.evodraw.app.model.WorkspaceQuickAction
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.ui.theme.LocalEvoThemeColors
import com.evodraw.app.viewmodel.DrawingViewModel
import kotlin.math.min
import kotlin.math.roundToInt

// High-frequency viewport and stroke data stay outside this snapshot to skip static chrome recomposition.
@Immutable
data class WorkspaceChromeState(
    val uiCustomization: UiCustomization,
    val canUndo: Boolean,
    val canRedo: Boolean,
    val drawMode: DrawMode,
    val selectedBrush: BrushType,
    val selectedBrushId: String?,
    val lastNonEraserBrush: BrushType,
    val selectedShapeToolName: String,
    val brushSize: Float,
    val selectedColorArgb: Long,
    val brushAlpha: Float,
    val recentColors: List<Long>,
    val favoriteColors: List<Long>,
    val recentBrushIds: List<String>,
    val favoriteBrushIds: List<String>,
    val libraryBrushes: List<BrushSpec>,
    val activeLayerId: Long,
    val documentSize: IntSize,
    val rotationDegrees: Float
)

private enum class ChromePanelMode { NONE, BRUSH, COLOR, LAYERS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EvoDrawWorkspaceChrome(
    state: WorkspaceChromeState,
    zoomState: State<Float>,
    layerState: State<List<Layer>>,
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
    val themeColors = LocalEvoThemeColors.current
    val panelText = themeColors.toolbarContent
    val panelMuted = MaterialTheme.colorScheme.onSurfaceVariant
    val panelAccent = themeColors.accent
    val panelSelected = themeColors.chipSelectedContainer
    val colorActionLabel = stringResource(R.string.color_studio)
    val toolbarShape = if (state.uiCustomization.compactFloatingBars) {
        RoundedCornerShape(28.dp)
    } else {
        RoundedCornerShape(12.dp)
    }

    // Touch target sizes respecting largeTouchTargets setting
    val largeTargets = state.uiCustomization.largeTouchTargets
    val iconTouchSize = if (largeTargets) 48 else 44
    val iconImageSize = if (largeTargets) 24 else 22
    val toolTouchSize = if (largeTargets) 48 else 40
    val toolImageSize = if (largeTargets) 24 else 20
    val bottomBarTouchSize = if (largeTargets) 48 else 40

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val tablet = maxWidth >= 840.dp
        if (visible) {
            AnimatedVisibility(true, Modifier.align(Alignment.TopCenter).padding(top = 6.dp, start = 12.dp, end = 12.dp),
                enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()) {
                WSurface(Modifier.fillMaxWidth().widthIn(max = 680.dp), toolbarShape) {
                    Row(Modifier.height(52.dp).padding(horizontal = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        WIcon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onBack, size = iconTouchSize, imageSize = iconImageSize)
                        Column(Modifier.weight(1f).padding(start = 5.dp)) {
                            Text(stringResource(R.string.app_name), color = panelText, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.untitled), color = panelMuted, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            stringResource(R.string.zoom_percent, (zoomState.value * 100).roundToInt()),
                            color = panelMuted,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .padding(horizontal = 7.dp)
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.resetViewport() }
                        )
                        if (kotlin.math.abs(state.rotationDegrees) >= 0.5f) {
                            Surface(color = panelSelected, shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.padding(horizontal = 3.dp).clip(RoundedCornerShape(12.dp)).clickable { viewModel.resetCanvasRotation() }) {
                                Row(Modifier.padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.reset_canvas_rotation),
                                        modifier = Modifier.size(16.dp), tint = panelAccent)
                                    Text(stringResource(R.string.canvas_rotation_degrees, state.rotationDegrees.roundToInt()),
                                        color = panelText, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        WIcon(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo), viewModel::undo, enabled = state.canUndo, size = iconTouchSize, imageSize = iconImageSize)
                        WIcon(Icons.AutoMirrored.Rounded.Redo, stringResource(R.string.redo), viewModel::redo, enabled = state.canRedo, size = iconTouchSize, imageSize = iconImageSize)
                        WIcon(Icons.Rounded.IosShare, stringResource(R.string.export), onExport, size = iconTouchSize, imageSize = iconImageSize)
                        Box {
                            WIcon(Icons.Rounded.MoreVert, stringResource(R.string.more_options), { menu = true }, size = iconTouchSize, imageSize = iconImageSize)

                        }
                    }
                }
            }

            AnimatedVisibility(true, Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
                enter = slideInHorizontally { -it } + fadeIn(), exit = slideOutHorizontally { -it } + fadeOut()) {
                WSurface(shape = toolbarShape) {
                    Column(Modifier.padding(6.dp).verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        WTool(Icons.Rounded.Brush, stringResource(R.string.tool_brush), state.drawMode == DrawMode.DRAW && state.selectedBrush != BrushType.ERASER, size = toolTouchSize, imageSize = toolImageSize) {
                            if (state.selectedBrush == BrushType.ERASER) viewModel.selectBrush(state.lastNonEraserBrush)
                            viewModel.setDrawMode(DrawMode.DRAW)
                            panel = if (panel == ChromePanelMode.BRUSH) ChromePanelMode.NONE else ChromePanelMode.BRUSH
                        }
                        WTool(Icons.Rounded.AutoFixOff, stringResource(R.string.brush_eraser), state.drawMode == DrawMode.DRAW && state.selectedBrush == BrushType.ERASER, size = toolTouchSize, imageSize = toolImageSize) {
                            if (state.selectedBrush != BrushType.ERASER) viewModel.selectBrush(BrushType.ERASER)
                            viewModel.setDrawMode(DrawMode.DRAW)
                            panel = if (panel == ChromePanelMode.BRUSH) ChromePanelMode.NONE else ChromePanelMode.BRUSH
                        }
                        WTool(Icons.Rounded.BlurOn, stringResource(R.string.smudge_coming_soon), false, false, size = toolTouchSize, imageSize = toolImageSize) {}
                        WTool(Icons.Rounded.FormatColorFill, stringResource(R.string.tool_fill), state.drawMode == DrawMode.FILL, size = toolTouchSize, imageSize = toolImageSize) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.FILL) DrawMode.DRAW else DrawMode.FILL); panel = ChromePanelMode.NONE
                        }
                        WTool(Icons.Rounded.Colorize, stringResource(R.string.tool_eyedropper), state.drawMode == DrawMode.EYEDROPPER, size = toolTouchSize, imageSize = toolImageSize) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.EYEDROPPER) DrawMode.DRAW else DrawMode.EYEDROPPER); panel = ChromePanelMode.NONE
                        }
                        WTool(Icons.Rounded.SelectAll, stringResource(R.string.lasso_selection), state.drawMode == DrawMode.SELECT, size = toolTouchSize, imageSize = toolImageSize) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.SELECT) DrawMode.DRAW else DrawMode.SELECT); panel = ChromePanelMode.NONE
                        }
                        WTool(Icons.Rounded.TextFields, stringResource(R.string.tool_text), state.drawMode == DrawMode.TEXT, size = toolTouchSize, imageSize = toolImageSize) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.TEXT) DrawMode.DRAW else DrawMode.TEXT); panel = ChromePanelMode.NONE
                        }
                        WTool(Icons.Rounded.Category, stringResource(R.string.tool_shapes), state.selectedShapeToolName != "FREEHAND" && state.drawMode == DrawMode.DRAW, size = toolTouchSize, imageSize = toolImageSize) {
                            viewModel.setDrawMode(DrawMode.DRAW); panel = ChromePanelMode.NONE; onBrushStudio()
                        }
                        // Fixed width: fillMaxWidth() here would stretch the wrap-content rail to the full screen
                        HorizontalDivider(Modifier.width(22.dp).padding(vertical = 4.dp), color = panelMuted.copy(alpha = .35f))
                        WTool(
                            Icons.Rounded.Flip,
                            "${stringResource(R.string.symmetry)}: ${stringResource(workspaceSymmetryLabel(state.uiCustomization.symmetryMode))}",
                            state.uiCustomization.symmetryMode != SymmetryMode.NONE,
                            size = toolTouchSize,
                            imageSize = toolImageSize
                        ) {
                            viewModel.selectSymmetry(toggleWorkspaceSymmetry(state.uiCustomization.symmetryMode))
                        }
                    }
                }
            }

            AnimatedVisibility(panel == ChromePanelMode.BRUSH, Modifier.align(Alignment.CenterStart).padding(start = 76.dp),
                enter = slideInHorizontally { -it / 3 } + fadeIn(), exit = slideOutHorizontally { -it / 3 } + fadeOut()) {
                WSurface(Modifier.width(244.dp)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (state.selectedBrush == BrushType.ERASER) stringResource(R.string.brush_eraser) else stringResource(R.string.brush_settings),
                                color = panelText, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            WIcon(Icons.Rounded.Close, stringResource(R.string.close), { panel = ChromePanelMode.NONE }, size = iconTouchSize, imageSize = iconImageSize)
                        }
                        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(state.brushSize.coerceIn(2f, 42f).dp).clip(CircleShape)
                                .background(Color(state.selectedColorArgb.toInt()).copy(alpha = state.brushAlpha)))
                        }
                        WSlider(stringResource(R.string.brush_size), "${state.brushSize.roundToInt()} px", state.brushSize, 2f..96f, viewModel::updateBrushSize)
                        WSlider(stringResource(R.string.opacity), "${(state.brushAlpha * 100).roundToInt()}%", state.brushAlpha, .05f..1f, viewModel::updateBrushAlpha)
                        val smooth = (state.uiCustomization.strokeSmoothing / .95f * 10f).coerceIn(0f, 10f)
                        WSlider(stringResource(R.string.stabilizer), smooth.roundToInt().toString(), smooth, 0f..10f) { value ->
                            viewModel.updateUiCustomization { customization ->
                                customization.copy(strokeSmoothing = (value / 10f * .95f).coerceIn(0f, .95f))
                            }
                        }
                        OutlinedButton({ panel = ChromePanelMode.NONE; onBrushStudio() }, Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.open_brush_studio), color = panelText)
                        }
                        if (state.favoriteBrushIds.isNotEmpty() || state.recentBrushIds.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (state.favoriteBrushIds.isNotEmpty()) {
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        state.favoriteBrushIds.forEach { brushId ->
                                            val spec = state.libraryBrushes.firstOrNull { it.id == brushId }
                                            if (spec != null) {
                                                FilterChip(
                                                    selected = state.selectedBrushId == brushId,
                                                    onClick = {
                                                        viewModel.selectLibraryBrush(brushId)
                                                        viewModel.addRecentBrush(brushId)
                                                    },
                                                    label = { Text(spec.name, maxLines = 1) },
                                                    leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null) }
                                                )
                                            }
                                        }
                                    }
                                }
                                if (state.recentBrushIds.isNotEmpty()) {
                                    Text(stringResource(R.string.brush_library_recent), color = panelMuted, style = MaterialTheme.typography.labelSmall)
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        state.recentBrushIds.forEach { brushId ->
                                            state.libraryBrushes.firstOrNull { it.id == brushId }?.let { spec ->
                                                FilterChip(
                                                    selected = state.selectedBrushId == brushId,
                                                    onClick = {
                                                        viewModel.selectLibraryBrush(brushId)
                                                        viewModel.addRecentBrush(brushId)
                                                    },
                                                    label = { Text(spec.name, maxLines = 1) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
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
                            Text(String.format("#%06X", 0xFFFFFF and state.selectedColorArgb.toInt()), color = panelText,
                                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            WIcon(Icons.Rounded.Close, stringResource(R.string.close), { panel = ChromePanelMode.NONE }, size = iconTouchSize, imageSize = iconImageSize)
                        }
                        WSlider(stringResource(R.string.hue), hsv[0].roundToInt().toString(), hsv[0], 0f..360f) { viewModel.selectBrushColor(makeColor(it,hsv[1],hsv[2])) }
                        WSlider(stringResource(R.string.saturation), "${(hsv[1]*100).roundToInt()}%", hsv[1], 0f..1f) { viewModel.selectBrushColor(makeColor(hsv[0],it,hsv[2])) }
                        WSlider(stringResource(R.string.value), "${(hsv[2]*100).roundToInt()}%", hsv[2], 0f..1f) { viewModel.selectBrushColor(makeColor(hsv[0],hsv[1],it)) }
                        WSlider(stringResource(R.string.brush_opacity), "${(state.brushAlpha*100).roundToInt()}%", state.brushAlpha, .05f..1f, viewModel::updateBrushAlpha)
                        if (state.favoriteColors.isNotEmpty()) {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.favoriteColors.forEach { argb ->
                                    Box(
                                        Modifier.size(32.dp).clip(CircleShape).background(Color(argb.toInt()))
                                            .border(2.dp, if (argb == state.selectedColorArgb) panelAccent else panelMuted, CircleShape)
                                            .clickable { viewModel.selectBrushColor(argb) }
                                            .semantics { contentDescription = String.format("#%06X", 0xFFFFFF and argb.toInt()) }
                                    )
                                }
                            }
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.recentColors.take(8).forEach { argb ->
                                Box(Modifier.size(28.dp).clip(CircleShape).background(Color(argb.toInt()))
                                    .border(1.dp, panelMuted, CircleShape).clickable { viewModel.selectBrushColor(argb) }
                                    .semantics { contentDescription = String.format("#%06X", 0xFFFFFF and argb.toInt()) })
                            }
                        }
                        OutlinedButton({ panel = ChromePanelMode.NONE; onColorStudio() }, Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.open_color_studio), color = panelText)
                        }
                    }
                }
            }

            AnimatedVisibility(tablet || panel == ChromePanelMode.LAYERS,
                Modifier.align(Alignment.CenterEnd).padding(end = 12.dp, top = 72.dp, bottom = 76.dp),
                enter = slideInHorizontally { it / 3 } + fadeIn(), exit = slideOutHorizontally { it / 3 } + fadeOut()) {
                val layers = layerState.value
                val active = layers.firstOrNull { it.id == state.activeLayerId }
                WSurface(Modifier.width(292.dp).fillMaxHeight(.86f)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.layers), color = panelText, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(layers.size.toString(), color = panelMuted)
                            if (!tablet) WIcon(Icons.Rounded.Close, stringResource(R.string.close_layers), { panel = ChromePanelMode.NONE }, size = iconTouchSize, imageSize = iconImageSize)
                        }
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            layers.asReversed().forEach { layer ->
                                var blendMenu by rememberSaveable(layer.id) { mutableStateOf(false) }
                                Surface(Modifier.fillMaxWidth().clickable { viewModel.selectLayer(layer.id) },
                                    shape = RoundedCornerShape(12.dp), color = if (layer.id == state.activeLayerId) panelSelected else MaterialTheme.colorScheme.surfaceVariant) {
                                    Row(Modifier.padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
                                        WLayerThumbnail(layer, state.documentSize.width, state.documentSize.height)
                                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                            Text(layer.name, color = panelText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Box {
                                                Text(stringResource(R.string.layer_blend_opacity, layer.blendMode.name, (layer.opacity*100).roundToInt()),
                                                    color = panelMuted, style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.clickable { blendMenu = true })
                                                DropdownMenu(blendMenu, { blendMenu = false }) {
                                                    BlendMode.entries.forEach { mode ->
                                                        DropdownMenuItem(text = { Text(mode.name.replace('_',' ')) }, onClick = { blendMenu = false; viewModel.setLayerBlendMode(layer.id, mode) })
                                                    }
                                                }
                                            }
                                        }
                                        WIcon(if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                            stringResource(R.string.toggle_layer_visibility), { viewModel.setLayerVisible(layer.id, !layer.visible) }, 34, selected = layer.visible)
                                    }
                                }
                            }
                        }
                        if (active != null) {
                            WSlider(stringResource(R.string.layer_opacity), "${(active.opacity*100).roundToInt()}%", active.opacity, 0f..1f) {
                                viewModel.setLayerOpacity(active.id, it)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                OutlinedButton({ viewModel.duplicateLayer(active.id) }, Modifier.weight(1f)) { Text(stringResource(R.string.duplicate_layer), color = panelText) }
                                OutlinedButton({ viewModel.removeLayer(active.id) }, Modifier.weight(1f), enabled = layers.size > 1) { Text(stringResource(R.string.delete_generic), color = panelText) }
                            }
                        }
                        Button(viewModel::addLayer, Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.add_layer), color = MaterialTheme.colorScheme.onPrimary)
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.onion_skin), color = panelText, modifier = Modifier.weight(1f))
                            Switch(
                                checked = state.uiCustomization.onionSkinEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.updateUiCustomization { it.copy(onionSkinEnabled = enabled) }
                                }
                            )
                        }
                        TextButton(onLayersAdvanced, Modifier.align(Alignment.CenterHorizontally)) {
                            Text(stringResource(R.string.advanced_layer_controls), color = panelMuted)
                        }
                    }
                }
            }

            AnimatedVisibility(true, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 10.dp),
                enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                WSurface(shape = toolbarShape) {
                    Row(
                        Modifier.padding(horizontal = 5.dp, vertical = 4.dp).horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                    state.uiCustomization.quickAccessActions.forEach { action ->
                        when (action) {
                            WorkspaceQuickAction.UNDO -> WIcon(
                                Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo), viewModel::undo,
                                size = bottomBarTouchSize, imageSize = iconImageSize, enabled = state.canUndo
                            )
                            WorkspaceQuickAction.REDO -> WIcon(
                                Icons.AutoMirrored.Rounded.Redo, stringResource(R.string.redo), viewModel::redo,
                                size = bottomBarTouchSize, imageSize = iconImageSize, enabled = state.canRedo
                            )
                            WorkspaceQuickAction.FIT_CANVAS -> WIcon(
                                Icons.Rounded.FitScreen, stringResource(R.string.fit_canvas), viewModel::resetViewport,
                                size = bottomBarTouchSize, imageSize = iconImageSize
                            )
                            WorkspaceQuickAction.FLIP_CANVAS -> WIcon(
                                Icons.Rounded.Flip, stringResource(R.string.flip_canvas_view), onFlipCanvas,
                                size = bottomBarTouchSize, imageSize = iconImageSize
                            )
                            WorkspaceQuickAction.LAYERS -> WIcon(
                                Icons.Rounded.Layers, stringResource(R.string.layers),
                                { panel = if (panel == ChromePanelMode.LAYERS) ChromePanelMode.NONE else ChromePanelMode.LAYERS },
                                size = bottomBarTouchSize, imageSize = iconImageSize,
                                selected = panel == ChromePanelMode.LAYERS
                            )
                            WorkspaceQuickAction.COLOR -> Box(
                                Modifier.size(bottomBarTouchSize.dp).clip(RoundedCornerShape(14.dp))
                                    .clickable { panel = if (panel == ChromePanelMode.COLOR) ChromePanelMode.NONE else ChromePanelMode.COLOR }
                                    .semantics { contentDescription = colorActionLabel },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    Modifier.size(if (largeTargets) 24.dp else 20.dp)
                                        .clip(CircleShape)
                                        .background(Color(state.selectedColorArgb.toInt()))
                                        .border(2.dp, panelMuted, CircleShape)
                                )
                            }
                            WorkspaceQuickAction.HIDE_INTERFACE -> WIcon(
                                Icons.Rounded.CloseFullscreen, stringResource(R.string.hide_interface), { visible = false },
                                size = bottomBarTouchSize, imageSize = iconImageSize
                            )
                        }
                    }
                    }
                }
            }

        }

        // Focus mode deliberately leaves only undo, redo, and a clear way back.
        AnimatedVisibility(
            visible = !visible,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(12.dp),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            WorkspaceFocusDock(
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onRestore = { visible = true }
            )
        }
    }

    if (menu) {
        ModalBottomSheet(
            onDismissRequest = { menu = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.customize_workspace), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    WorkspaceMenuTile(Icons.Rounded.Brush, stringResource(R.string.brush_studio), Modifier.weight(1f)) { menu = false; onBrushStudio() }
                    WorkspaceMenuTile(Icons.Rounded.Palette, stringResource(R.string.color_studio), Modifier.weight(1f)) { menu = false; onColorStudio() }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    WorkspaceMenuTile(Icons.Rounded.Layers, stringResource(R.string.layers), Modifier.weight(1f)) { menu = false; panel = ChromePanelMode.LAYERS }
                    WorkspaceMenuTile(Icons.Rounded.Print, stringResource(R.string.print), Modifier.weight(1f)) { menu = false; onPrint() }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    WorkspaceMenuTile(Icons.Rounded.Tune, stringResource(R.string.customize_workspace), Modifier.weight(1f)) { menu = false; onSettings() }
                    WorkspaceMenuTile(Icons.Rounded.DeleteSweep, stringResource(R.string.clear_canvas), Modifier.weight(1f), destructive = true) { menu = false; onClear() }
                }
                WorkspaceMenuTile(Icons.Rounded.CloseFullscreen, stringResource(R.string.hide_interface), Modifier.fillMaxWidth()) {
                    menu = false
                    visible = false
                }
            }
        }
    }
}

@Composable
private fun WorkspaceMenuTile(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val container = if (destructive) MaterialTheme.colorScheme.errorContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)
    val content = if (destructive) MaterialTheme.colorScheme.onErrorContainer
        else MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = modifier.heightIn(min = 66.dp).clip(shape).clickable(onClick = onClick),
        shape = shape,
        color = container,
        tonalElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = content.copy(alpha = 0.08f), modifier = Modifier.size(38.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
                }
            }
            Text(title, color = content, style = MaterialTheme.typography.labelLarge, maxLines = 2)
        }
    }
}

internal fun toggleWorkspaceSymmetry(current: SymmetryMode): SymmetryMode =
    if (current == SymmetryMode.NONE) SymmetryMode.MIRROR_H else SymmetryMode.NONE

@Composable
internal fun WorkspaceFocusDock(
    canUndo: Boolean,
    canRedo: Boolean,
    largeTouchTargets: Boolean = false,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onRestore: () -> Unit
) {
    val targetSize = if (largeTouchTargets) 48 else 44
    val iconSize = if (largeTouchTargets) 24 else 22
    val shape = RoundedCornerShape(26.dp)
    Surface(
        modifier = Modifier.border(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
            shape
        ),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onUndo, enabled = canUndo, modifier = Modifier.size(targetSize.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.undo), modifier = Modifier.size(iconSize.dp))
            }
            IconButton(onClick = onRedo, enabled = canRedo, modifier = Modifier.size(targetSize.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = stringResource(R.string.redo), modifier = Modifier.size(iconSize.dp))
            }
            IconButton(onClick = onRestore, modifier = Modifier.size(targetSize.dp)) {
                Icon(Icons.Rounded.FullscreenExit, contentDescription = stringResource(R.string.show_interface), modifier = Modifier.size(iconSize.dp))
            }
        }
    }
}


@Composable
internal fun WorkspaceFocusRecoveryDock(
    canUndo: Boolean,
    canRedo: Boolean,
    largeTouchTargets: Boolean = false,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onRestore: () -> Unit
) {
    WorkspaceFocusDock(
        canUndo = canUndo,
        canRedo = canRedo,
        largeTouchTargets = largeTouchTargets,
        onUndo = onUndo,
        onRedo = onRedo,
        onRestore = onRestore
    )
}

// --- Helper composables ---

@Composable
private fun WSurface(modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(20.dp), content: @Composable () -> Unit) {
    val themeColors = LocalEvoThemeColors.current
    Surface(
        Modifier.shadow(10.dp, shape).then(modifier)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), shape),
        shape = shape,
        color = themeColors.toolbarContainer,
        contentColor = themeColors.toolbarContent,
        tonalElevation = 3.dp,
        content = content
    )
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
    val themeColors = LocalEvoThemeColors.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) themeColors.chipSelectedContainer else Color.Transparent)
            .clickable(enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            label,
            Modifier.size(imageSize.dp),
            tint = if (!enabled) muted.copy(alpha = .35f) else if (selected) themeColors.accent else muted
        )
    }
}

@Composable
private fun WTool(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    size: Int = 44,
    imageSize: Int = 22,
    onClick: () -> Unit
) = WIcon(icon, label, onClick, size = size, imageSize = imageSize, enabled = enabled, selected = selected)

@Composable
private fun WSlider(label: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val themeColors = LocalEvoThemeColors.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = themeColors.toolbarContent, style = MaterialTheme.typography.labelMedium)
            Text(valueLabel, color = muted, style = MaterialTheme.typography.labelMedium)
        }
        Slider(value.coerceIn(range.start, range.endInclusive), onChange, valueRange = range,
            colors = SliderDefaults.colors(thumbColor = themeColors.accent, activeTrackColor = themeColors.accent,
                inactiveTrackColor = muted.copy(alpha = .35f)))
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

private fun workspaceSymmetryLabel(mode: SymmetryMode): Int = when (mode) {
    SymmetryMode.NONE -> R.string.sym_none
    SymmetryMode.MIRROR_H -> R.string.sym_mirror_h
    SymmetryMode.MIRROR_V -> R.string.sym_mirror_v
    SymmetryMode.QUAD -> R.string.sym_quad
    SymmetryMode.RADIAL -> R.string.sym_radial
}
