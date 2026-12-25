package com.evodraw.app.ui

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.evodraw.app.io.EvoBitmapRenderer
import com.evodraw.app.io.EvoFileManager
import com.evodraw.app.io.EvoPrintHelper
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.EvoProjectData
import com.evodraw.app.ui.theme.LocalEvoThemeColors
import com.evodraw.app.viewmodel.DrawingViewModel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun DrawingScreen(
    viewModel: DrawingViewModel
) {
    val state by viewModel.uiState.collectAsState()
    val evoColors = LocalEvoThemeColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showBrushSheet by remember { mutableStateOf(false) }
    var showColorSheet by remember { mutableStateOf(false) }
    var showCustomizeSheet by remember { mutableStateOf(false) }
    var showExportImportSheet by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showPrintDialog by remember { mutableStateOf(false) }
    var pendingImportedProject by remember { mutableStateOf<EvoProjectData?>(null) }
    var lastNonEraserBrush by remember { mutableStateOf(BrushType.PEN) }

    fun triggerHaptic(strong: Boolean = false) {
        if (state.soundSettings.hapticsEnabled) {
            haptic.performHapticFeedback(
                if (strong) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun renderCurrentBitmap(includeBackground: Boolean = true, maxEdge: Int = 2048): Bitmap {
        return EvoBitmapRenderer.renderArtworkBitmap(
            width = state.canvasSize.width,
            height = state.canvasSize.height,
            strokes = state.strokes,
            canvasBackgroundArgb = state.uiCustomization.canvasBackgroundArgb,
            canvasPattern = state.uiCustomization.canvasPattern,
            backgroundBitmap = state.backgroundBitmap,
            backgroundImageAlpha = state.backgroundImageAlpha,
            includeBackground = includeBackground,
            maxEdgePx = maxEdge
        )
    }

    // Storage Access Framework launchers
    val exportPngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            val bmp = renderCurrentBitmap()
            EvoFileManager.writeBitmapToUri(context, uri, bmp, Bitmap.CompressFormat.PNG)
                .onSuccess {
                    viewModel.soundEngine.playSuccessChime()
                    showMessage("Exported PNG successfully")
                }
                .onFailure { showMessage("PNG export failed: ${it.message}") }
        }
    }

    val exportJpegLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/jpeg")
    ) { uri ->
        if (uri != null) {
            val bmp = renderCurrentBitmap()
            EvoFileManager.writeBitmapToUri(context, uri, bmp, Bitmap.CompressFormat.JPEG)
                .onSuccess {
                    viewModel.soundEngine.playSuccessChime()
                    showMessage("Exported JPEG successfully")
                }
                .onFailure { showMessage("JPEG export failed: ${it.message}") }
        }
    }

    val exportProjectLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            EvoFileManager.writeProjectToUri(context, uri, viewModel.toProjectData())
                .onSuccess {
                    viewModel.soundEngine.playSuccessChime()
                    showMessage("Exported .evodraw project")
                }
                .onFailure { showMessage("Project export failed: ${it.message}") }
        }
    }

    val importProjectLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            EvoFileManager.readProjectFromUri(context, uri)
                .onSuccess { project ->
                    if (state.strokes.isEmpty()) {
                        viewModel.importProjectData(project, mergeWithExisting = false)
                        showMessage("Imported ${project.strokes.size} strokes")
                    } else {
                        pendingImportedProject = project
                    }
                }
                .onFailure { showMessage("Invalid .evodraw file: ${it.message}") }
        }
    }

    val importImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            EvoFileManager.loadDownsampledBitmap(context, uri)
                .onSuccess { bmp ->
                    viewModel.setImportedBackgroundBitmap(bmp)
                    showMessage("Background image imported")
                }
                .onFailure { showMessage("Image import failed: ${it.message}") }
        }
    }

    val barShape = if (state.uiCustomization.compactFloatingBars) {
        RoundedCornerShape(24.dp)
    } else {
        RoundedCornerShape(0.dp)
    }
    val barHorizontalPadding = if (state.uiCustomization.compactFloatingBars) 12.dp else 0.dp
    val barVerticalPadding = if (state.uiCustomization.compactFloatingBars) 8.dp else 0.dp

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Instant Canvas on Entry (No loading screen!)
            DrawingCanvas(
                strokes = state.strokes,
                activeStroke = state.activeStroke,
                canvasBackgroundColor = Color(state.uiCustomization.canvasBackgroundArgb.toInt()),
                canvasPattern = state.uiCustomization.canvasPattern,
                backgroundBitmap = state.backgroundBitmap,
                backgroundImageAlpha = state.backgroundImageAlpha,
                zoom = state.zoom,
                panOffset = state.panOffset,
                touchRipple = state.touchRipple,
                touchRippleEnabled = state.soundSettings.touchRippleEnabled,
                onCanvasSizeChanged = { viewModel.updateCanvasSize(it) },
                onStrokeStart = { pos ->
                    triggerHaptic(strong = false)
                    viewModel.startStroke(pos)
                },
                onStrokeMove = { pos, dist ->
                    viewModel.appendStrokePoint(pos, dist)
                },
                onStrokeEnd = { viewModel.finishStroke() },
                onStrokeCancel = { viewModel.cancelActiveStroke() },
                onTransformGesture = { zoomDelta, panDelta, centroid ->
                    viewModel.applyTransformGesture(zoomDelta, panDelta, centroid)
                }
            )

            // Top Toolbar
            Surface(
                color = evoColors.toolbarContainer,
                contentColor = evoColors.toolbarContent,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                shape = barShape,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = barHorizontalPadding, vertical = barVerticalPadding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "EvoDraw",
                        style = MaterialTheme.typography.titleMedium,
                        color = evoColors.accent
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.undo()
                            },
                            enabled = state.canUndo
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.redo()
                            },
                            enabled = state.canRedo
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic(strong = true)
                                viewModel.soundEngine.playTouchPress()
                                showClearConfirm = true
                            },
                            enabled = state.strokes.isNotEmpty() || state.backgroundBitmap != null
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear")
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.soundEngine.playTouchPress()
                                showPrintDialog = true
                            }
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = "Print")
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.soundEngine.playTouchPress()
                                showExportImportSheet = true
                            }
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = "Export and Import")
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.soundEngine.playTouchPress()
                                showCustomizeSheet = true
                            }
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Customize UI and Sounds")
                        }
                    }
                }
            }

            // Floating Zoom Control Pill (right side above bottom bar)
            val isTransformed = state.zoom != 1f || state.panOffset != Offset.Zero
            Surface(
                color = evoColors.toolbarContainer.copy(alpha = 0.92f),
                contentColor = evoColors.toolbarContent,
                tonalElevation = 3.dp,
                shadowElevation = 4.dp,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 12.dp, bottom = if (state.uiCustomization.compactFloatingBars) 84.dp else 72.dp)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    IconButton(
                        onClick = {
                            triggerHaptic()
                            viewModel.zoomByFactor(0.8f)
                        },
                        enabled = state.zoom > DrawingViewModel.MIN_ZOOM + 0.01f,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Zoom out",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = isTransformed) {
                                triggerHaptic()
                                viewModel.resetViewport()
                            }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${(state.zoom * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isTransformed) evoColors.accent else evoColors.toolbarContent
                        )
                    }

                    IconButton(
                        onClick = {
                            triggerHaptic()
                            viewModel.zoomByFactor(1.25f)
                        },
                        enabled = state.zoom < DrawingViewModel.MAX_ZOOM - 0.01f,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Zoom in",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = isTransformed) {
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.resetViewport()
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusWeak,
                                contentDescription = "Reset view",
                                tint = evoColors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Bottom Studio Toolbar
            Surface(
                color = evoColors.toolbarContainer,
                contentColor = evoColors.toolbarContent,
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
                shape = barShape,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = barHorizontalPadding, vertical = barVerticalPadding)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Brush & Size Studio Pill
                    Surface(
                        color = evoColors.chipSelectedContainer,
                        contentColor = evoColors.chipSelectedContent,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                triggerHaptic()
                                viewModel.soundEngine.playTouchPress()
                                showBrushSheet = true
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = brushIcon(state.selectedBrush),
                                contentDescription = "Brush Options",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${state.selectedBrush.label} · ${state.brushSize.roundToInt()}",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // Active Color Studio Pill
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                triggerHaptic()
                                viewModel.soundEngine.playTouchPress()
                                showColorSheet = true
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(state.selectedColorArgb.toInt()))
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.Palette, contentDescription = "Colors", modifier = Modifier.size(18.dp))
                        }
                    }

                    // Quick Eraser Toggle
                    val isEraser = state.selectedBrush == BrushType.ERASER
                    Surface(
                        color = if (isEraser) evoColors.chipSelectedContainer else Color.Transparent,
                        contentColor = if (isEraser) evoColors.chipSelectedContent else evoColors.toolbarContent,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (isEraser) evoColors.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                triggerHaptic()
                                if (isEraser) {
                                    viewModel.selectBrush(lastNonEraserBrush)
                                } else {
                                    lastNonEraserBrush = state.selectedBrush
                                    viewModel.selectBrush(BrushType.ERASER)
                                }
                            }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Icon(Icons.Rounded.AutoFixOff, contentDescription = "Toggle Eraser", modifier = Modifier.size(18.dp))
                        }
                    }

                    // Quick 1-Tap Ink Swatches
                    state.recentColors.take(5).forEach { colorArgb ->
                        ColorSwatchCircle(
                            color = Color(colorArgb.toInt()),
                            selected = colorArgb == state.selectedColorArgb && !isEraser,
                            onClick = {
                                triggerHaptic()
                                viewModel.selectBrushColor(colorArgb)
                            },
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    // Quick Audio Mute Toggle
                    val anySoundOn = state.soundSettings.drawingSoundsEnabled || state.soundSettings.touchSoundsEnabled
                    IconButton(
                        onClick = {
                            triggerHaptic()
                            val enable = !anySoundOn
                            viewModel.updateSoundAndTouchSettings {
                                it.copy(drawingSoundsEnabled = enable, touchSoundsEnabled = enable)
                            }
                            if (enable) viewModel.soundEngine.playTouchPress()
                        }
                    ) {
                        Icon(
                            imageVector = if (anySoundOn) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = "Toggle Sounds"
                        )
                    }
                }
            }
        }
    }

    if (showBrushSheet) {
        BrushStudioSheet(
            selectedBrush = state.selectedBrush,
            selectedShapeTool = state.selectedShapeTool,
            brushSize = state.brushSize,
            brushAlpha = state.brushAlpha,
            selectedColorArgb = state.selectedColorArgb,
            canvasBgColor = Color(state.uiCustomization.canvasBackgroundArgb.toInt()),
            canvasPattern = state.uiCustomization.canvasPattern,
            onSelectBrush = {
                if (it != BrushType.ERASER) lastNonEraserBrush = it
                viewModel.selectBrush(it)
            },
            onSelectShape = { viewModel.selectShapeTool(it) },
            onSizeChange = { viewModel.updateBrushSize(it) },
            onAlphaChange = { viewModel.updateBrushAlpha(it) },
            onDismiss = { showBrushSheet = false },
            onHapticTap = { triggerHaptic() }
        )
    }

    if (showColorSheet) {
        ColorStudioSheet(
            selectedBrushColorArgb = state.selectedColorArgb,
            recentColors = state.recentColors,
            canvasBackgroundArgb = state.uiCustomization.canvasBackgroundArgb,
            uiAccentArgb = state.uiCustomization.customAccentArgb,
            onSelectBrushColor = { viewModel.selectBrushColor(it) },
            onSelectCanvasColor = { viewModel.updateCanvasBackground(it) },
            onSelectAccentColor = { viewModel.updateAccentColor(useCustom = true, customArgb = it) },
            onDismiss = { showColorSheet = false },
            onHapticTap = { triggerHaptic() }
        )
    }

    if (showCustomizeSheet) {
        CustomizeUiSheet(
            uiCustomization = state.uiCustomization,
            soundSettings = state.soundSettings,
            onSelectTheme = { viewModel.selectThemePreset(it) },
            onSelectFont = { viewModel.selectFontOption(it) },
            onToggleCustomAccent = { enabled ->
                viewModel.updateAccentColor(enabled, state.uiCustomization.customAccentArgb)
            },
            onSelectAccentColor = { viewModel.updateAccentColor(true, it) },
            onSelectCanvasBg = { viewModel.updateCanvasBackground(it) },
            onSelectCanvasPattern = { viewModel.updateCanvasPattern(it) },
            onToggleCompactBars = { viewModel.toggleCompactFloatingBars(it) },
            onUpdateSoundSettings = { viewModel.updateSoundAndTouchSettings(it) },
            onOpenColorMixer = {
                showCustomizeSheet = false
                showColorSheet = true
            },
            onTestSound = { viewModel.soundEngine.playSuccessChime() },
            onHapticTap = { triggerHaptic() },
            onDismiss = { showCustomizeSheet = false }
        )
    }

    if (showExportImportSheet) {
        ExportImportSheet(
            hasBackgroundBitmap = state.backgroundBitmap != null,
            backgroundImageAlpha = state.backgroundImageAlpha,
            onSavePngGallery = {
                showExportImportSheet = false
                val bmp = renderCurrentBitmap()
                EvoFileManager.savePngToGallery(context, bmp)
                    .onSuccess {
                        viewModel.soundEngine.playSuccessChime()
                        showMessage(it)
                    }
                    .onFailure { showMessage("Save failed: ${it.message}") }
            },
            onSharePng = {
                showExportImportSheet = false
                val bmp = renderCurrentBitmap()
                EvoFileManager.shareBitmap(context, bmp)
                    .onSuccess { intent ->
                        viewModel.soundEngine.playSuccessChime()
                        context.startActivity(intent)
                    }
                    .onFailure { showMessage("Share failed: ${it.message}") }
            },
            onExportPngAs = {
                showExportImportSheet = false
                exportPngLauncher.launch(EvoFileManager.timestampName("EvoDraw", "png"))
            },
            onExportJpegAs = {
                showExportImportSheet = false
                exportJpegLauncher.launch(EvoFileManager.timestampName("EvoDraw", "jpg"))
            },
            onExportProjectJson = {
                showExportImportSheet = false
                exportProjectLauncher.launch(EvoFileManager.timestampName("EvoDraw", "evodraw"))
            },
            onImportProjectJson = {
                showExportImportSheet = false
                importProjectLauncher.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
            },
            onImportBackgroundImage = {
                showExportImportSheet = false
                importImageLauncher.launch("image/*")
            },
            onBackgroundAlphaChange = { viewModel.updateBackgroundImageAlpha(it) },
            onRemoveBackgroundImage = { viewModel.setImportedBackgroundBitmap(null) },
            onHapticTap = { triggerHaptic() },
            onDismiss = { showExportImportSheet = false }
        )
    }

    if (showPrintDialog) {
        val previewBmp = remember(
            state.strokes,
            state.printOptions.includeCanvasBackground,
            state.uiCustomization.canvasBackgroundArgb,
            state.uiCustomization.canvasPattern,
            state.backgroundBitmap,
            state.backgroundImageAlpha
        ) {
            renderCurrentBitmap(
                includeBackground = state.printOptions.includeCanvasBackground,
                maxEdge = 720
            )
        }
        PrintOptionsDialog(
            printOptions = state.printOptions,
            previewBitmap = previewBmp,
            onUpdateOptions = { viewModel.updatePrintOptions(it) },
            onConfirmPrint = {
                showPrintDialog = false
                val printBitmap = renderCurrentBitmap(
                    includeBackground = state.printOptions.includeCanvasBackground,
                    maxEdge = 2048
                )
                EvoPrintHelper.printArtwork(context, printBitmap, state.printOptions)
                    .onFailure { showMessage("Print failed: ${it.message}") }
            },
            onHapticTap = { triggerHaptic() },
            onDismiss = { showPrintDialog = false }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Canvas?") },
            text = { Text("This clears all strokes and any imported background image. You can still Undo cleared strokes.") },
            confirmButton = {
                Button(onClick = {
                    triggerHaptic(strong = true)
                    viewModel.clearCanvas()
                    showClearConfirm = false
                }) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    triggerHaptic()
                    showClearConfirm = false
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingImportedProject?.let { project ->
        AlertDialog(
            onDismissRequest = { pendingImportedProject = null },
            title = { Text("Import EvoDraw Project") },
            text = { Text("Your canvas already has strokes. Replace current drawing or merge ${project.strokes.size} imported strokes on top?") },
            confirmButton = {
                Button(onClick = {
                    triggerHaptic()
                    viewModel.importProjectData(project, mergeWithExisting = false)
                    pendingImportedProject = null
                    showMessage("Replaced canvas with ${project.strokes.size} strokes")
                }) {
                    Text("Replace")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        triggerHaptic()
                        pendingImportedProject = null
                    }) {
                        Text("Cancel")
                    }
                    TextButton(onClick = {
                        triggerHaptic()
                        viewModel.importProjectData(project, mergeWithExisting = true)
                        pendingImportedProject = null
                        showMessage("Merged ${project.strokes.size} strokes")
                    }) {
                        Text("Merge")
                    }
                }
            }
        )
    }
}
