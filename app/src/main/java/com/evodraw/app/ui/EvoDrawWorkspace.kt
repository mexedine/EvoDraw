package com.evodraw.app.ui

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.evodraw.app.R
import com.evodraw.app.model.BlendMode
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.DrawMode
import com.evodraw.app.model.Layer
import com.evodraw.app.model.SymmetryMode
import com.evodraw.app.ui.theme.LocalEvoThemeColors
import com.evodraw.app.viewmodel.DrawingUiState
import com.evodraw.app.viewmodel.DrawingViewModel
import kotlin.math.min
import kotlin.math.roundToInt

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

    val evoColors = LocalEvoThemeColors.current
    val cs = MaterialTheme.colorScheme
    val accent = evoColors.accent
    val contentPrimary = evoColors.toolbarContent
    val contentMuted = cs.onSurfaceVariant
    val selectedBg = evoColors.chipSelectedContainer
    val selectedFg = evoColors.chipSelectedContent
    val cardBorder = cs.outline.copy(alpha = if (evoColors.isDark) 0.55f else 0.45f)

    // Touch target sizes respecting largeTouchTargets setting
    val largeTargets = state.uiCustomization.largeTouchTargets
    val iconTouchSize = if (largeTargets) 48 else 44
    val iconImageSize = if (largeTargets) 24 else 21
    val toolTouchSize = if (largeTargets) 48 else 44
    val toolImageSize = if (largeTargets) 23 else 20
    val bottomBarTouchSize = if (largeTargets) 48 else 44

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val tablet = maxWidth >= 840.dp
        if (visible) {
            // --- Top Floating Command Bar (properly inset below status bar) ---
            AnimatedVisibility(
                visible = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 8.dp, start = 12.dp, end = 12.dp),
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
                WSurface(
                    modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Row(
                        modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WIcon(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            label = stringResource(R.string.back),
                            onClick = onBack,
                            size = iconTouchSize,
                            imageSize = iconImageSize
                        )

                        Column(
                            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.app_name),
                                color = contentPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = state.layers.firstOrNull { it.id == state.activeLayerId }?.name
                                    ?: stringResource(R.string.untitled),
                                color = contentMuted,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Clean zoom pill (properly sized, tap to fit/reset)
                        val isZoomed = kotlin.math.abs(state.zoom - 1f) > 0.01f
                        Surface(
                            color = if (isZoomed) selectedBg else cs.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .heightIn(min = 34.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    1.dp,
                                    if (isZoomed) accent.copy(alpha = 0.55f) else Color.Transparent,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { viewModel.resetViewport() }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.zoom_percent, (state.zoom * 100).roundToInt()),
                                    color = if (isZoomed) selectedFg else contentPrimary,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.SansSerif
                                    ),
                                    maxLines = 1
                                )
                            }
                        }

                        if (kotlin.math.abs(state.rotationDegrees) >= 0.5f) {
                            Surface(
                                color = selectedBg,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .heightIn(min = 34.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                                    .clickable { viewModel.resetCanvasRotation() }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.reset_canvas_rotation),
                                        modifier = Modifier.size(14.dp),
                                        tint = accent
                                    )
                                    Text(
                                        stringResource(R.string.canvas_rotation_degrees, state.rotationDegrees.roundToInt()),
                                        color = selectedFg,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }

                        WIcon(
                            icon = Icons.AutoMirrored.Rounded.Undo,
                            label = stringResource(R.string.undo),
                            onClick = viewModel::undo,
                            enabled = state.canUndo,
                            size = iconTouchSize,
                            imageSize = iconImageSize
                        )
                        WIcon(
                            icon = Icons.AutoMirrored.Rounded.Redo,
                            label = stringResource(R.string.redo),
                            onClick = viewModel::redo,
                            enabled = state.canRedo,
                            size = iconTouchSize,
                            imageSize = iconImageSize
                        )
                        WIcon(
                            icon = Icons.Rounded.IosShare,
                            label = stringResource(R.string.export),
                            onClick = onExport,
                            size = iconTouchSize,
                            imageSize = iconImageSize
                        )
                        Box {
                            WIcon(
                                icon = Icons.Rounded.MoreVert,
                                label = stringResource(R.string.more_options),
                                onClick = { menu = true },
                                selected = menu,
                                size = iconTouchSize,
                                imageSize = iconImageSize
                            )
                            MaterialTheme(
                                shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(18.dp))
                            ) {
                                DropdownMenu(
                                    expanded = menu,
                                    onDismissRequest = { menu = false },
                                    containerColor = cs.surface,
                                    modifier = Modifier
                                        .widthIn(min = 228.dp)
                                        .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                                ) {
                                    StudioMenuRow(Icons.Rounded.Brush, stringResource(R.string.brush_studio)) {
                                        menu = false
                                        onBrushStudio()
                                    }
                                    StudioMenuRow(Icons.Rounded.Palette, stringResource(R.string.color_studio)) {
                                        menu = false
                                        onColorStudio()
                                    }
                                    StudioMenuRow(Icons.Rounded.Layers, stringResource(R.string.layers)) {
                                        menu = false
                                        panel = ChromePanelMode.LAYERS
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 12.dp),
                                        color = cardBorder.copy(alpha = 0.5f)
                                    )
                                    StudioMenuRow(Icons.Rounded.Print, stringResource(R.string.print)) {
                                        menu = false
                                        onPrint()
                                    }
                                    StudioMenuRow(Icons.Rounded.Tune, stringResource(R.string.customize_workspace)) {
                                        menu = false
                                        onSettings()
                                    }
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 12.dp),
                                        color = cardBorder.copy(alpha = 0.5f)
                                    )
                                    StudioMenuRow(
                                        icon = Icons.Rounded.DeleteSweep,
                                        label = stringResource(R.string.clear_canvas),
                                        tint = cs.error
                                    ) {
                                        menu = false
                                        onClear()
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // --- Left Floating Tool Rail ---
            AnimatedVisibility(
                visible = true,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp),
                enter = slideInHorizontally { -it } + fadeIn(),
                exit = slideOutHorizontally { -it } + fadeOut()
            ) {
                WSurface(shape = RoundedCornerShape(22.dp)) {
                    Column(
                        modifier = Modifier.padding(6.dp).verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        WTool(
                            icon = Icons.Rounded.Brush,
                            label = stringResource(R.string.tool_brush),
                            selected = state.drawMode == DrawMode.DRAW && state.selectedBrush != BrushType.ERASER,
                            size = toolTouchSize,
                            imageSize = toolImageSize
                        ) {
                            if (state.selectedBrush == BrushType.ERASER) viewModel.selectBrush(state.lastNonEraserBrush)
                            viewModel.setDrawMode(DrawMode.DRAW)
                            panel = if (panel == ChromePanelMode.BRUSH) ChromePanelMode.NONE else ChromePanelMode.BRUSH
                        }
                        WTool(
                            icon = Icons.Rounded.AutoFixOff,
                            label = stringResource(R.string.brush_eraser),
                            selected = state.drawMode == DrawMode.DRAW && state.selectedBrush == BrushType.ERASER,
                            size = toolTouchSize,
                            imageSize = toolImageSize
                        ) {
                            if (state.selectedBrush != BrushType.ERASER) viewModel.selectBrush(BrushType.ERASER)
                            viewModel.setDrawMode(DrawMode.DRAW)
                            panel = if (panel == ChromePanelMode.BRUSH) ChromePanelMode.NONE else ChromePanelMode.BRUSH
                        }
                        WTool(
                            icon = Icons.Rounded.BlurOn,
                            label = stringResource(R.string.smudge_coming_soon),
                            selected = false,
                            enabled = false,
                            size = toolTouchSize,
                            imageSize = toolImageSize
                        ) {}
                        WTool(
                            icon = Icons.Rounded.FormatColorFill,
                            label = stringResource(R.string.tool_fill),
                            selected = state.drawMode == DrawMode.FILL,
                            size = toolTouchSize,
                            imageSize = toolImageSize
                        ) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.FILL) DrawMode.DRAW else DrawMode.FILL)
                            panel = ChromePanelMode.NONE
                        }
                        WTool(
                            icon = Icons.Rounded.Colorize,
                            label = stringResource(R.string.tool_eyedropper),
                            selected = state.drawMode == DrawMode.EYEDROPPER,
                            size = toolTouchSize,
                            imageSize = toolImageSize
                        ) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.EYEDROPPER) DrawMode.DRAW else DrawMode.EYEDROPPER)
                            panel = ChromePanelMode.NONE
                        }
                        WTool(
                            icon = Icons.Rounded.SelectAll,
                            label = stringResource(R.string.lasso_selection),
                            selected = state.drawMode == DrawMode.SELECT,
                            size = toolTouchSize,
                            imageSize = toolImageSize
                        ) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.SELECT) DrawMode.DRAW else DrawMode.SELECT)
                            panel = ChromePanelMode.NONE
                        }
                        WTool(
                            icon = Icons.Rounded.TextFields,
                            label = stringResource(R.string.tool_text),
                            selected = state.drawMode == DrawMode.TEXT,
                            size = toolTouchSize,
                            imageSize = toolImageSize
                        ) {
                            viewModel.setDrawMode(if (state.drawMode == DrawMode.TEXT) DrawMode.DRAW else DrawMode.TEXT)
                            panel = ChromePanelMode.NONE
                        }
                        WTool(
                            icon = Icons.Rounded.Category,
                            label = stringResource(R.string.tool_shapes),
                            selected = state.selectedShapeTool.name != "FREEHAND" && state.drawMode == DrawMode.DRAW,
                            size = toolTouchSize,
                            imageSize = toolImageSize
                        ) {
                            viewModel.setDrawMode(DrawMode.DRAW)
                            panel = ChromePanelMode.NONE
                            onBrushStudio()
                        }
                        HorizontalDivider(
                            modifier = Modifier.width(24.dp).padding(vertical = 4.dp),
                            color = contentMuted.copy(alpha = 0.25f)
                        )
                        val modes = SymmetryMode.entries
                        val idx = modes.indexOf(state.uiCustomization.symmetryMode).coerceAtLeast(0)
                        WTool(
                            icon = Icons.Rounded.Flip,
                            label = "${stringResource(R.string.symmetry)}: ${stringResource(workspaceSymmetryLabel(state.uiCustomization.symmetryMode))}",
                            selected = state.uiCustomization.symmetryMode != SymmetryMode.NONE,
                            size = toolTouchSize,
                            imageSize = toolImageSize
                        ) {
                            viewModel.selectSymmetry(modes[(idx + 1) % modes.size])
                        }
                    }
                }
            }

            // --- Floating Brush Quick-Settings Popover ---
            AnimatedVisibility(
                visible = panel == ChromePanelMode.BRUSH,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 78.dp, end = 16.dp),
                enter = slideInHorizontally { -it / 3 } + fadeIn(),
                exit = slideOutHorizontally { -it / 3 } + fadeOut()
            ) {
                WSurface(modifier = Modifier.width(264.dp), shape = RoundedCornerShape(22.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (state.selectedBrush == BrushType.ERASER) {
                                    stringResource(R.string.brush_eraser)
                                } else {
                                    stringResource(R.string.brush_settings)
                                },
                                color = contentPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            WIcon(Icons.Rounded.Close, stringResource(R.string.close), { panel = ChromePanelMode.NONE }, size = 36, imageSize = 18)
                        }

                        // Framed live brush size preview
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cs.surfaceVariant.copy(alpha = 0.45f))
                                .border(1.dp, cardBorder.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(state.brushSize.coerceIn(4f, 44f).dp)
                                    .clip(CircleShape)
                                    .background(Color(state.selectedColorArgb.toInt()).copy(alpha = state.brushAlpha))
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            )
                        }

                        // Quick brush size presets
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(4f, 12f, 24f, 48f).forEach { preset ->
                                val active = kotlin.math.abs(state.brushSize - preset) < 1.5f
                                Surface(
                                    color = if (active) selectedBg else cs.surfaceVariant.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(
                                            1.dp,
                                            if (active) accent else Color.Transparent,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { viewModel.updateBrushSize(preset) }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "${preset.roundToInt()}",
                                            color = if (active) selectedFg else contentPrimary,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }

                        WSlider(stringResource(R.string.brush_size), "${state.brushSize.roundToInt()} px", state.brushSize, 2f..96f, viewModel::updateBrushSize)
                        WSlider(stringResource(R.string.opacity), "${(state.brushAlpha * 100).roundToInt()}%", state.brushAlpha, 0.05f..1f, viewModel::updateBrushAlpha)
                        val smooth = (state.uiCustomization.strokeSmoothing / 0.95f * 10f).coerceIn(0f, 10f)
                        WSlider(stringResource(R.string.stabilizer), smooth.roundToInt().toString(), smooth, 0f..10f) { value ->
                            viewModel.updateUiCustomization { customization ->
                                customization.copy(strokeSmoothing = (value / 10f * 0.95f).coerceIn(0f, 0.95f))
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                panel = ChromePanelMode.NONE
                                onBrushStudio()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.open_brush_studio), color = contentPrimary)
                        }
                    }
                }
            }

            // --- Floating Color Quick-Picker Popover ---
            AnimatedVisibility(
                visible = panel == ChromePanelMode.COLOR,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 82.dp, start = 12.dp, end = 12.dp),
                enter = slideInVertically { it / 3 } + fadeIn(),
                exit = slideOutVertically { it / 3 } + fadeOut()
            ) {
                val hsv = remember(state.selectedColorArgb) {
                    FloatArray(3).also { AndroidColor.colorToHSV(state.selectedColorArgb.toInt(), it) }
                }
                fun makeColor(h: Float, s: Float, v: Float): Long =
                    AndroidColor.HSVToColor(floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
                        .toLong() and 0xFFFFFFFFL

                WSurface(modifier = Modifier.widthIn(max = 330.dp).fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(state.selectedColorArgb.toInt()))
                                    .border(1.5.dp, cardBorder, RoundedCornerShape(10.dp))
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = String.format("#%06X", 0xFFFFFF and state.selectedColorArgb.toInt()),
                                color = contentPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            WIcon(Icons.Rounded.Close, stringResource(R.string.close), { panel = ChromePanelMode.NONE }, size = 36, imageSize = 18)
                        }
                        WSlider(stringResource(R.string.hue), "${hsv[0].roundToInt()}°", hsv[0], 0f..360f) {
                            viewModel.selectBrushColor(makeColor(it, hsv[1], hsv[2]))
                        }
                        WSlider(stringResource(R.string.saturation), "${(hsv[1] * 100).roundToInt()}%", hsv[1], 0f..1f) {
                            viewModel.selectBrushColor(makeColor(hsv[0], it, hsv[2]))
                        }
                        WSlider(stringResource(R.string.value), "${(hsv[2] * 100).roundToInt()}%", hsv[2], 0f..1f) {
                            viewModel.selectBrushColor(makeColor(hsv[0], hsv[1], it))
                        }
                        WSlider(stringResource(R.string.brush_opacity), "${(state.brushAlpha * 100).roundToInt()}%", state.brushAlpha, 0.05f..1f, viewModel::updateBrushAlpha)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.recentColors.take(8).forEach { argb ->
                                val isCurrent = argb == state.selectedColorArgb
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb.toInt()))
                                        .border(
                                            width = if (isCurrent) 2.5.dp else 1.dp,
                                            color = if (isCurrent) accent else cardBorder,
                                            shape = CircleShape
                                        )
                                        .clickable { viewModel.selectBrushColor(argb) }
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                panel = ChromePanelMode.NONE
                                onColorStudio()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.open_color_studio), color = contentPrimary)
                        }
                    }
                }
            }

            // --- Floating Layers Dock ---
            AnimatedVisibility(
                visible = tablet || panel == ChromePanelMode.LAYERS,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(end = 12.dp, top = 74.dp, bottom = 78.dp),
                enter = slideInHorizontally { it / 3 } + fadeIn(),
                exit = slideOutHorizontally { it / 3 } + fadeOut()
            ) {
                val active = state.layers.firstOrNull { it.id == state.activeLayerId }
                WSurface(modifier = Modifier.width(296.dp).fillMaxHeight(0.86f), shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.layers),
                                color = contentPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = selectedBg,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = state.layers.size.toString(),
                                    color = selectedFg,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            if (!tablet) {
                                Spacer(Modifier.width(4.dp))
                                WIcon(Icons.Rounded.Close, stringResource(R.string.close_layers), { panel = ChromePanelMode.NONE }, size = 36, imageSize = 18)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.layers.asReversed().forEach { layer ->
                                val isActive = layer.id == state.activeLayerId
                                var blendMenu by rememberSaveable(layer.id) { mutableStateOf(false) }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(
                                            width = if (isActive) 1.5.dp else 1.dp,
                                            color = if (isActive) accent else cardBorder.copy(alpha = 0.35f),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { viewModel.selectLayer(layer.id) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isActive) selectedBg else cs.surfaceVariant.copy(alpha = 0.4f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        WLayerThumbnail(layer, state.documentSize.width, state.documentSize.height)
                                        Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                                            Text(
                                                text = layer.name,
                                                color = contentPrimary,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Box {
                                                Text(
                                                    text = stringResource(
                                                        R.string.layer_blend_opacity,
                                                        layer.blendMode.name.replace('_', ' '),
                                                        (layer.opacity * 100).roundToInt()
                                                    ),
                                                    color = contentMuted,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .clickable { blendMenu = true }
                                                        .padding(vertical = 2.dp)
                                                )
                                                DropdownMenu(
                                                    expanded = blendMenu,
                                                    onDismissRequest = { blendMenu = false },
                                                    containerColor = cs.surface,
                                                    modifier = Modifier.border(1.dp, cardBorder, RoundedCornerShape(14.dp))
                                                ) {
                                                    BlendMode.entries.forEach { mode ->
                                                        DropdownMenuItem(
                                                            text = {
                                                                Text(
                                                                    mode.name.replace('_', ' '),
                                                                    color = if (layer.blendMode == mode) accent else cs.onSurface
                                                                )
                                                            },
                                                            trailingIcon = if (layer.blendMode == mode) {
                                                                { Icon(Icons.Rounded.Check, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp)) }
                                                            } else null,
                                                            onClick = {
                                                                blendMenu = false
                                                                viewModel.setLayerBlendMode(layer.id, mode)
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        WIcon(
                                            icon = if (layer.visible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                            label = stringResource(R.string.toggle_layer_visibility),
                                            onClick = { viewModel.setLayerVisible(layer.id, !layer.visible) },
                                            size = 38,
                                            imageSize = 19,
                                            selected = layer.visible
                                        )
                                    }
                                }
                            }
                        }

                        if (active != null) {
                            Spacer(Modifier.height(6.dp))
                            WSlider(
                                stringResource(R.string.layer_opacity),
                                "${(active.opacity * 100).roundToInt()}%",
                                active.opacity,
                                0f..1f
                            ) {
                                viewModel.setLayerOpacity(active.id, it)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.duplicateLayer(active.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(stringResource(R.string.duplicate_layer), color = contentPrimary, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.removeLayer(active.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f),
                                    enabled = state.layers.size > 1
                                ) {
                                    Text(stringResource(R.string.delete_generic), color = if (state.layers.size > 1) cs.error else contentMuted, maxLines = 1)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                        }

                        Button(
                            onClick = viewModel::addLayer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.add_layer))
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                stringResource(R.string.onion_skin),
                                color = contentPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = state.uiCustomization.onionSkinEnabled,
                                onCheckedChange = { enabled ->
                                    viewModel.updateUiCustomization { it.copy(onionSkinEnabled = enabled) }
                                }
                            )
                        }

                        TextButton(onLayersAdvanced, Modifier.align(Alignment.CenterHorizontally)) {
                            Text(stringResource(R.string.advanced_layer_controls), color = contentMuted)
                        }
                    }
                }
            }

            // --- Bottom Floating Dock ---
            AnimatedVisibility(
                visible = true,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp),
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                WSurface(shape = RoundedCornerShape(28.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        WIcon(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo), viewModel::undo, size = bottomBarTouchSize, imageSize = iconImageSize, enabled = state.canUndo)
                        WIcon(Icons.AutoMirrored.Rounded.Redo, stringResource(R.string.redo), viewModel::redo, size = bottomBarTouchSize, imageSize = iconImageSize, enabled = state.canRedo)
                        WDivider()
                        WIcon(Icons.Rounded.FitScreen, stringResource(R.string.fit_canvas), viewModel::resetViewport, size = bottomBarTouchSize, imageSize = iconImageSize)
                        WIcon(Icons.Rounded.Flip, stringResource(R.string.flip_canvas_view), onFlipCanvas, size = bottomBarTouchSize, imageSize = iconImageSize)
                        WDivider()
                        Box(contentAlignment = Alignment.Center) {
                            WIcon(
                                icon = Icons.Rounded.Layers,
                                label = stringResource(R.string.layers),
                                onClick = { panel = if (panel == ChromePanelMode.LAYERS) ChromePanelMode.NONE else ChromePanelMode.LAYERS },
                                size = bottomBarTouchSize,
                                imageSize = iconImageSize,
                                selected = panel == ChromePanelMode.LAYERS
                            )
                            if (state.layers.size > 1) {
                                Surface(
                                    color = accent,
                                    shape = CircleShape,
                                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp)
                                ) {
                                    Text(
                                        text = state.layers.size.toString(),
                                        color = cs.onPrimary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 0.5.dp)
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(bottomBarTouchSize.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (panel == ChromePanelMode.COLOR) selectedBg else Color.Transparent)
                                .clickable { panel = if (panel == ChromePanelMode.COLOR) ChromePanelMode.NONE else ChromePanelMode.COLOR },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (largeTargets) 26.dp else 22.dp)
                                    .clip(CircleShape)
                                    .background(Color(state.selectedColorArgb.toInt()))
                                    .border(
                                        width = 2.dp,
                                        color = if (panel == ChromePanelMode.COLOR) accent else contentMuted.copy(alpha = 0.7f),
                                        shape = CircleShape
                                    )
                            )
                        }
                        WDivider()
                        WIcon(Icons.Rounded.CloseFullscreen, stringResource(R.string.hide_interface), { visible = false }, size = bottomBarTouchSize, imageSize = iconImageSize)
                    }
                }
            }
        }

        // A focused recovery dock keeps editing reversible without restoring the full chrome.
        AnimatedVisibility(
            visible = !visible,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(12.dp),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut()
        ) {
            WorkspaceFocusRecoveryDock(
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                largeTouchTargets = largeTargets,
                onUndo = viewModel::undo,
                onRedo = viewModel::redo,
                onRestore = { visible = true }
            )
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
    val targetSize = if (largeTouchTargets) 48 else 44
    val iconSize = if (largeTouchTargets) 24 else 22
    WSurface(shape = RoundedCornerShape(28.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WIcon(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.undo), onUndo, size = targetSize, imageSize = iconSize, enabled = canUndo)
            WIcon(Icons.AutoMirrored.Rounded.Redo, stringResource(R.string.redo), onRedo, size = targetSize, imageSize = iconSize, enabled = canRedo)
            WIcon(Icons.Rounded.FullscreenExit, stringResource(R.string.show_interface), onRestore, size = targetSize, imageSize = iconSize)
        }
    }
}

// --- Theme-aware studio helper composables ---

@Composable
private fun StudioMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = { Text(label, color = tint, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp)) },
        onClick = onClick
    )
}

@Composable
private fun WSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    content: @Composable () -> Unit
) {
    val evoColors = LocalEvoThemeColors.current
    val cs = MaterialTheme.colorScheme
    val borderColor = cs.outline.copy(alpha = if (evoColors.isDark) 0.5f else 0.4f)
    Surface(
        modifier = Modifier
            .shadow(elevation = if (evoColors.isDark) 14.dp else 8.dp, shape = shape)
            .then(modifier)
            .border(1.dp, borderColor, shape),
        shape = shape,
        color = evoColors.toolbarContainer,
        contentColor = evoColors.toolbarContent,
        tonalElevation = 0.dp,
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
    val evoColors = LocalEvoThemeColors.current
    val cs = MaterialTheme.colorScheme
    val tint = when {
        !enabled -> cs.onSurfaceVariant.copy(alpha = 0.35f)
        selected -> evoColors.chipSelectedContent
        else -> evoColors.toolbarContent.copy(alpha = 0.85f)
    }
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) evoColors.chipSelectedContainer else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) evoColors.accent.copy(alpha = 0.6f) else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(imageSize.dp), tint = tint)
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
private fun WDivider() {
    VerticalDivider(
        modifier = Modifier.height(26.dp).padding(horizontal = 3.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    )
}

@Composable
private fun WSlider(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    val evoColors = LocalEvoThemeColors.current
    val cs = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = evoColors.toolbarContent, style = MaterialTheme.typography.labelMedium)
            Text(valueLabel, color = cs.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = evoColors.accent,
                activeTrackColor = evoColors.accent,
                inactiveTrackColor = cs.onSurfaceVariant.copy(alpha = 0.28f)
            )
        )
    }
}

@Composable
private fun WLayerThumbnail(layer: Layer, documentWidth: Int, documentHeight: Int) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0xFFF3F4F6))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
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
