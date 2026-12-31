package com.evodraw.app.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.AutoFixOff
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import kotlin.OptIn
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.evodraw.app.io.EvoBitmapRenderer
import com.evodraw.app.io.EvoFileManager
import com.evodraw.app.io.EvoUpdateChecker
import com.evodraw.app.io.AppRelease
import com.evodraw.app.io.EvoGifEncoder
import com.evodraw.app.io.EvoGifExport
import com.evodraw.app.io.EvoPdfExporter
import com.evodraw.app.io.EvoPrintHelper
import com.evodraw.app.io.SvgExporter
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.brush.BrushCategory
import com.evodraw.app.model.brush.TipShape
import com.evodraw.app.model.PrintOrientationMode
import com.evodraw.app.model.ShakeDetector
import com.evodraw.app.model.DrawMode
import com.evodraw.app.model.EvoProjectData
import com.evodraw.app.ui.theme.LocalEvoThemeColors
import com.evodraw.app.viewmodel.DrawingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.evodraw.app.R

@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
fun DrawingScreen(
    viewModel: DrawingViewModel
) {
    val state by viewModel.uiState.collectAsState()
    val libraryBrushes by viewModel.brushRepository.brushes.collectAsState()
    val evoColors = LocalEvoThemeColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showBrushSheet by remember { mutableStateOf(false) }
    var makerBrush by remember { mutableStateOf<BrushSpec?>(null) }
    var showColorSheet by remember { mutableStateOf(false) }
    var showCustomizeSheet by remember { mutableStateOf(false) }
    var showExportImportSheet by remember { mutableStateOf(false) }
    var showLayersSheet by remember { mutableStateOf(false) }
    var pendingTextTap by remember { mutableStateOf<Offset?>(null) }
    var editingTextId by remember { mutableStateOf<Long?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showPrintDialog by remember { mutableStateOf(false) }
    var pendingImportedProject by remember { mutableStateOf<EvoProjectData?>(null) }
    var updateRelease by remember { mutableStateOf<AppRelease?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    // Immersive mode: the canvas keeps the whole screen, one tap brings the chrome back
    var chromeVisible by rememberSaveable { mutableStateOf(true) }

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

    // Tell the user their previous session was restored after a process death
    LaunchedEffect(Unit) {
        if (viewModel.consumeRestoredSession()) {
            showMessage(context.getString(R.string.restored_last_drawing))
        }
    }

    // Silent update check once per app start (manual check from the settings sheet)
    fun appVersionName(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    fun checkForUpdates(manual: Boolean = false) {
        scope.launch {
            val release = withContext(Dispatchers.IO) { EvoUpdateChecker.fetchLatestRelease() }
            when {
                release == null -> if (manual) showMessage(context.getString(R.string.update_check_failed))
                EvoUpdateChecker.isNewerVersion(appVersionName(), release.tag) -> {
                    updateRelease = release
                    showUpdateDialog = true
                }
                manual -> showMessage(context.getString(R.string.update_up_to_date))
            }
        }
    }

    LaunchedEffect(Unit) { checkForUpdates(manual = false) }

    // ViewModel one-shot messages (external intents, import results, ...)
    LaunchedEffect(Unit) {
        viewModel.uiEvents.collect { msg -> showMessage(msg) }
    }

    // Shake-to-undo: accelerometer listener active only while the setting is on
    DisposableEffect(state.soundSettings.shakeToUndoEnabled) {
        if (!state.soundSettings.shakeToUndoEnabled) {
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val detector = ShakeDetector()
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
                    val v = event.values
                    val now = SystemClock.elapsedRealtime()
                    if (detector.onAcceleration(v[0], v[1], v[2], now)) {
                        scope.launch {
                            if (state.canUndo) {
                                triggerHaptic(strong = true)
                                viewModel.undo()
                                showMessage(context.getString(R.string.shake_undo_done))
                            }
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }
            val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (accelerometer != null) {
                sensorManager?.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose {
                sensorManager?.unregisterListener(listener)
            }
        }
    }

    // Renders at the document's own resolution (not the screen's), so exports are
    // deterministic across devices. maxEdge = 0 means "no downscale".
    fun renderCurrentBitmap(includeBackground: Boolean = true, maxEdge: Int = 0): Bitmap {
        val docW = state.documentSize.width
        val docH = state.documentSize.height
        val cap = if (maxEdge > 0) maxEdge else maxOf(docW, docH)
        return EvoBitmapRenderer.renderArtworkBitmap(
            width = docW,
            height = docH,
            layers = state.layers,
            canvasBackgroundArgb = state.uiCustomization.canvasBackgroundArgb,
            canvasPattern = state.uiCustomization.canvasPattern,
            guideSpacingPx = state.uiCustomization.guideSpacingPx,
            backgroundBitmap = state.backgroundBitmap,
            backgroundImageAlpha = state.backgroundImageAlpha,
            includeBackground = includeBackground,
            context = context,
            maxEdgePx = cap
        )
    }

    // Heavy bitmap rendering never runs on the UI thread — worker dispatcher, Main callback
    fun renderOffMain(
        includeBackground: Boolean = true,
        maxEdge: Int = 0,
        onDone: (Bitmap) -> Unit
    ) {
        scope.launch(Dispatchers.Default) {
            val bmp = renderCurrentBitmap(includeBackground, maxEdge)
            withContext(Dispatchers.Main) { onDone(bmp) }
        }
    }

    fun savePngToGalleryNow() {
        renderOffMain { bmp ->
            scope.launch(Dispatchers.IO) {
                val result = EvoFileManager.savePngToGallery(context, bmp)
                bmp.recycle()
                withContext(Dispatchers.Main) {
                    result.onSuccess {
                        viewModel.soundEngine.playSuccessChime()
                        showMessage(it)
                    }.onFailure { showMessage(context.getString(R.string.save_failed, it.message)) }
                }
            }
        }
    }

    fun systemClipboard(): ClipboardManager =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    fun copySelectionToClipboard() {
        val json = viewModel.serializeSelectionToJson()
        if (json == null) {
            showMessage(context.getString(R.string.nothing_selected))
            return
        }
        systemClipboard().setPrimaryClip(ClipData.newPlainText("EvoDraw strokes", json))
        triggerHaptic()
        showMessage(context.getString(R.string.copied_count, viewModel.uiState.value.selectedStrokeIds.size))
    }

    fun pasteFromClipboard() {
        val clip = systemClipboard().primaryClip
        val text = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(context)?.toString()
        } else null
        if (text.isNullOrBlank() || !viewModel.pasteStrokesFromJson(text)) {
            showMessage(context.getString(R.string.clipboard_not_evodraw))
            return
        }
        triggerHaptic()
        showMessage(context.getString(R.string.pasted_count, viewModel.uiState.value.selectedStrokeIds.size))
    }

    // External keyboard shortcuts (Ctrl/Cmd+Z/Y, Ctrl+S, [/], B/E/S/F/T, -/=, Del)
    fun handleKeyEvent(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        val ctrl = event.isCtrlPressed || event.isMetaPressed
        val key = event.key
        return when {
            ctrl && key == Key.Z && event.isShiftPressed -> { viewModel.redo(); true }
            ctrl && key == Key.Z -> { viewModel.undo(); true }
            ctrl && key == Key.Y -> { viewModel.redo(); true }
            ctrl && key == Key.S -> { savePngToGalleryNow(); true }
            ctrl && key == Key.A -> { viewModel.selectAllStrokes(); true }
            ctrl && key == Key.C -> { copySelectionToClipboard(); true }
            ctrl && key == Key.V -> { pasteFromClipboard(); true }
            key == Key.LeftBracket -> { viewModel.updateBrushSize(state.brushSize - 2f); true }
            key == Key.RightBracket -> { viewModel.updateBrushSize(state.brushSize + 2f); true }
            key == Key.B -> { viewModel.selectBrush(BrushType.PEN); true }
            key == Key.E -> { viewModel.selectBrush(BrushType.ERASER); true }
            key == Key.S -> {
                viewModel.setDrawMode(if (state.drawMode == DrawMode.SELECT) DrawMode.DRAW else DrawMode.SELECT)
                true
            }
            key == Key.F -> {
                viewModel.setDrawMode(if (state.drawMode == DrawMode.FILL) DrawMode.DRAW else DrawMode.FILL)
                true
            }
            key == Key.T -> {
                viewModel.setDrawMode(if (state.drawMode == DrawMode.TEXT) DrawMode.DRAW else DrawMode.TEXT)
                true
            }
            key == Key.Minus -> { viewModel.zoomByFactor(1f / 1.25f); true }
            key == Key.Equals -> { viewModel.zoomByFactor(1.25f); true }
            (key == Key.Delete || key == Key.Backspace) && state.hasSelection -> {
                viewModel.deleteSelectedStrokes()
                true
            }
            key == Key.DirectionLeft && state.hasSelection -> {
                viewModel.nudgeSelectedStrokes(if (event.isShiftPressed) -10f else -1f, 0f); true
            }
            key == Key.DirectionRight && state.hasSelection -> {
                viewModel.nudgeSelectedStrokes(if (event.isShiftPressed) 10f else 1f, 0f); true
            }
            key == Key.DirectionUp && state.hasSelection -> {
                viewModel.nudgeSelectedStrokes(0f, if (event.isShiftPressed) -10f else -1f); true
            }
            key == Key.DirectionDown && state.hasSelection -> {
                viewModel.nudgeSelectedStrokes(0f, if (event.isShiftPressed) 10f else 1f); true
            }
            else -> false
        }
    }

    // Storage Access Framework launchers
    val exportPngLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            renderOffMain { bmp ->
                scope.launch(Dispatchers.IO) {
                    val result = EvoFileManager.writeBitmapToUri(context, uri, bmp, Bitmap.CompressFormat.PNG)
                    bmp.recycle()
                    withContext(Dispatchers.Main) {
                        result.onSuccess {
                            viewModel.soundEngine.playSuccessChime()
                            showMessage(context.getString(R.string.exported_png_successfully))
                        }.onFailure { showMessage(context.getString(R.string.png_export_failed, it.message)) }
                    }
                }
            }
        }
    }

    val exportJpegLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/jpeg")
    ) { uri ->
        if (uri != null) {
            renderOffMain { bmp ->
                scope.launch(Dispatchers.IO) {
                    val result = EvoFileManager.writeBitmapToUri(context, uri, bmp, Bitmap.CompressFormat.JPEG)
                    bmp.recycle()
                    withContext(Dispatchers.Main) {
                        result.onSuccess {
                            viewModel.soundEngine.playSuccessChime()
                            showMessage(context.getString(R.string.exported_jpeg_successfully))
                        }.onFailure { showMessage(context.getString(R.string.jpeg_export_failed, it.message)) }
                    }
                }
            }
        }
    }

    val exportSvgLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/svg+xml")
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.Default) {
                val bgB64 = state.backgroundBitmap?.let {
                    EvoFileManager.encodeBitmapImage(it, maxEdge = 1600, quality = 80)
                }
                val svg = SvgExporter.exportSvg(
                    context = context,
                    width = state.documentSize.width,
                    height = state.documentSize.height,
                    layers = state.layers,
                    canvasBackgroundArgb = state.uiCustomization.canvasBackgroundArgb,
                    canvasPattern = state.uiCustomization.canvasPattern,
                    guideSpacingPx = state.uiCustomization.guideSpacingPx,
                    backgroundImageBase64Jpeg = bgB64,
                    backgroundImageAlpha = state.backgroundImageAlpha
                )
                val result = EvoFileManager.writeTextToUri(context, uri, svg)
                withContext(Dispatchers.Main) {
                    result.onSuccess {
                        viewModel.soundEngine.playSuccessChime()
                        showMessage(context.getString(R.string.exported_svg_successfully))
                    }.onFailure { showMessage(context.getString(R.string.svg_export_failed, it.message)) }
                }
            }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            renderOffMain { bmp ->
                scope.launch(Dispatchers.IO) {
                    val result = EvoPdfExporter.writePdfToUri(
                        context, uri, bmp,
                        state.documentSize.width, state.documentSize.height,
                        paperSize = state.printOptions.paperSize,
                        landscape = state.printOptions.orientation == PrintOrientationMode.LANDSCAPE
                    )
                    bmp.recycle()
                    withContext(Dispatchers.Main) {
                        result.onSuccess {
                            viewModel.soundEngine.playSuccessChime()
                            showMessage(context.getString(R.string.exported_pdf_successfully))
                        }.onFailure { showMessage(context.getString(R.string.pdf_export_failed, it.message)) }
                    }
                }
            }
        }
    }

    val exportGifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/gif")
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.Default) {
                val result = runCatching {
                    val frames = EvoGifExport.buildFrames(
                        context = context,
                        layers = state.layers,
                        canvasBackgroundArgb = state.uiCustomization.canvasBackgroundArgb,
                        canvasPattern = state.uiCustomization.canvasPattern,
                        guideSpacingPx = state.uiCustomization.guideSpacingPx,
                        docW = state.documentSize.width,
                        docH = state.documentSize.height
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        EvoGifEncoder.encode(frames, delayCentiseconds = 8, loop = true, out = out)
                    } ?: error("Unable to open destination file")
                }
                withContext(Dispatchers.Main) {
                    result.onSuccess {
                        viewModel.soundEngine.playSuccessChime()
                        showMessage(context.getString(R.string.exported_gif_successfully))
                    }.onFailure {
                        showMessage(context.getString(R.string.gif_export_failed, it.message))
                    }
                }
            }
        }
    }

    val exportProjectLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val result = EvoFileManager.writeProjectToUri(context, uri, viewModel.toProjectData())
                withContext(Dispatchers.Main) {
                    result.onSuccess {
                        viewModel.soundEngine.playSuccessChime()
                        showMessage(context.getString(R.string.exported_evodraw_project))
                    }.onFailure { showMessage(context.getString(R.string.project_export_failed, it.message)) }
                }
            }
        }
    }

    val importProjectLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val result = EvoFileManager.readProjectFromUri(context, uri)
                withContext(Dispatchers.Main) {
                    result.onSuccess { project ->
                        if (!state.hasAnyContent) {
                            viewModel.importProjectData(project, mergeWithExisting = false)
                            showMessage(context.getString(R.string.imported_strokes, project.strokes.size))
                        } else {
                            pendingImportedProject = project
                        }
                    }.onFailure { showMessage(context.getString(R.string.invalid_project_file, it.message)) }
                }
            }
        }
    }

    val importImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val result = EvoFileManager.loadDownsampledBitmap(context, uri)
                withContext(Dispatchers.Main) {
                    result.onSuccess { bmp ->
                        viewModel.setImportedBackgroundBitmap(bmp)
                        showMessage(context.getString(R.string.background_image_imported))
                    }.onFailure { showMessage(context.getString(R.string.image_import_failed, it.message)) }
                }
            }
        }
    }

    // API 26–28 needs the runtime WRITE_EXTERNAL_STORAGE permission to write into public Pictures
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            showMessage(context.getString(R.string.storage_permission_denied_saving_to_the_app_folder_instead))
        }
        savePngToGalleryNow()
    }

    // Large mode uses the M3-recommended 48dp minimum touch target (icons 24dp)
    val toolbarButtonSize = if (state.uiCustomization.largeTouchTargets) 48.dp else 34.dp
    val toolbarIconSize = if (state.uiCustomization.largeTouchTargets) 24.dp else 18.dp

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
                .onPreviewKeyEvent { handleKeyEvent(it) }
        ) {
            // Instant Canvas on Entry (No loading screen!)
            val modeLabel = when (state.drawMode) {
                DrawMode.DRAW -> stringResource(R.string.draw_mode)
                DrawMode.SELECT -> stringResource(R.string.select_mode)
                DrawMode.FILL -> stringResource(R.string.fill_mode)
                DrawMode.TEXT -> stringResource(R.string.text_mode)
                DrawMode.EYEDROPPER -> stringResource(R.string.eyedropper_mode)
            }
            val undoLabel = stringResource(R.string.undo)
            val redoLabel = stringResource(R.string.redo)
            val deleteSelectionLabel = stringResource(R.string.delete_selected)
            val canvasTalkbackDescription = stringResource(
                R.string.canvas_talkback_description,
                modeLabel,
                state.allStrokes.size,
                (state.zoom * 100).roundToInt()
            )
            DrawingCanvas(
                modifier = Modifier.semantics(mergeDescendants = true) {
                    contentDescription = canvasTalkbackDescription
                    // Spoken state (custom actions need Compose 1.8; stateDescription works everywhere)
                    stateDescription = buildList {
                        if (state.canUndo) add(undoLabel)
                        if (state.canRedo) add(redoLabel)
                        if (state.hasSelection) add(deleteSelectionLabel)
                    }.joinToString(separator = ", ")
                },
                layers = state.layers,
                activeStroke = state.activeStroke,
                activeLayerId = state.activeLayerId,
                memoryPressureTick = state.memoryPressureTick,
                brushGeneration = state.brushGeneration,
                onionSkinEnabled = state.uiCustomization.onionSkinEnabled,
                onionSkinOpacity = state.uiCustomization.onionSkinOpacity,
                canvasBackgroundColor = Color(state.uiCustomization.canvasBackgroundArgb.toInt()),
                canvasPattern = state.uiCustomization.canvasPattern,
                guideSpacingPx = state.uiCustomization.guideSpacingPx,
                backgroundBitmap = state.backgroundBitmap,
                backgroundImageAlpha = state.backgroundImageAlpha,
                zoom = state.zoom,
                panOffset = state.panOffset,
                viewSize = state.canvasSize,
                documentSize = state.documentSize,
                touchRipple = state.touchRipple,
                touchRippleEnabled = state.soundSettings.touchRippleEnabled,
                onCanvasSizeChanged = { viewModel.updateCanvasSize(it) },
                onStrokeStart = { pos, pressure, eraserTip ->
                    triggerHaptic(strong = false)
                    viewModel.startStroke(
                        pos, pressure,
                        brushOverride = if (eraserTip) BrushType.ERASER else null
                    )
                },
                onStrokeMove = { pos, dist, pressure ->
                    viewModel.appendStrokePoint(pos, dist, pressure)
                },
                onStrokeEnd = {
                    triggerHaptic(strong = true)
                    viewModel.finishStroke()
                },
                onStrokeCancel = { viewModel.cancelActiveStroke() },
                onTransformGesture = { zoomDelta, panDelta, centroid ->
                    viewModel.applyTransformGesture(zoomDelta, panDelta, centroid)
                },
                drawMode = state.drawMode,
                symmetryMode = state.uiCustomization.symmetryMode,
                selectionColor = evoColors.accent,
                selectionRect = state.selectionRect,
                selectionBounds = state.selectionBounds,
                onSelectionDragStart = { viewModel.beginSelectionDrag(it) },
                onSelectionDragMove = { viewModel.updateSelectionDrag(it) },
                onSelectionDragEnd = { viewModel.endSelectionDrag(it) },
                onSelectionTransformStart = { viewModel.beginSelectionTransform() },
                onSelectionTransformUpdate = { scale, rot -> viewModel.applySelectionTransform(scale, rot) },
                onSelectionTransformEnd = { viewModel.endSelectionTransform() },
                onFillTap = { viewModel.onFillTap(it) },
                onColorPickTap = { pos ->
                    scope.launch {
                        val picked = viewModel.pickColorAt(pos)
                        if (picked != null) {
                            viewModel.selectBrushColor(picked)
                            viewModel.setDrawMode(DrawMode.DRAW)
                            triggerHaptic()
                            val hex = String.format("#%06X", picked and 0xFFFFFFL)
                            showMessage(context.getString(R.string.picked_color, hex))
                        }
                    }
                },
                onTextTap = { pos ->
                    val existing = viewModel.findTextAt(pos)
                    editingTextId = existing?.id
                    pendingTextTap = pos
                }
            )

            // Empty-canvas hint (draw mode, nothing on canvas yet)
            if (state.drawMode == DrawMode.DRAW && !state.hasAnyContent &&
                state.backgroundBitmap == null && !state.onboardingVisible
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.welcome_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 48.dp)
                    )
                }
            }

            // Top Toolbar
            if (chromeVisible) Surface(
                color = evoColors.toolbarContainer,
                contentColor = evoColors.toolbarContent,
                tonalElevation = 4.dp,
                shadowElevation = 6.dp,
                shape = barShape,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    // Floating style: a centred pill instead of an edge-to-edge bar
                    .then(
                        if (state.uiCustomization.compactFloatingBars) Modifier.widthIn(max = 680.dp) else Modifier
                    )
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
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = evoColors.accent
                    )

                    // FlowRow: in large-target mode the 48dp buttons wrap to a second
                    // line on narrow screens instead of overflowing the bar
                    FlowRow(
                        modifier = Modifier.weight(1f, fill = false),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.showHome()
                            }
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = stringResource(R.string.projects_home))
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic(strong = true)
                                viewModel.undo()
                            },
                            enabled = state.canUndo
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = stringResource(R.string.undo))
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic(strong = true)
                                viewModel.redo()
                            },
                            enabled = state.canRedo
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = stringResource(R.string.redo))
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.soundEngine.playTouchPress()
                                showLayersSheet = true
                            }
                        ) {
                            Icon(Icons.Rounded.Layers, contentDescription = stringResource(R.string.layers))
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic(strong = true)
                                viewModel.soundEngine.playTouchPress()
                                showClearConfirm = true
                            },
                            enabled = state.hasAnyContent || state.backgroundBitmap != null
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = stringResource(R.string.clear))
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.soundEngine.playTouchPress()
                                if (EvoPrintHelper.isPrintSupported()) {
                                    showPrintDialog = true
                                } else {
                                    showMessage(context.getString(R.string.printing_is_not_supported_on_this_device))
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = stringResource(R.string.print))
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.soundEngine.playTouchPress()
                                showExportImportSheet = true
                            }
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = stringResource(R.string.export_and_import))
                        }
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.soundEngine.playTouchPress()
                                showCustomizeSheet = true
                            }
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = stringResource(R.string.customize_ui_and_sounds))
                        }
                    }
                }
            }

            // Selection action pill (select mode with an active selection)
            if (state.drawMode == DrawMode.SELECT && state.hasSelection) {
                if (chromeVisible) Surface(
                    color = evoColors.toolbarContainer.copy(alpha = 0.95f),
                    contentColor = evoColors.toolbarContent,
                    tonalElevation = 3.dp,
                    shadowElevation = 4.dp,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = if (state.uiCustomization.compactFloatingBars) 84.dp else 72.dp)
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
                        Text(
                            text = stringResource(R.string.selected_count, state.selectedStrokeIds.size),
                            style = MaterialTheme.typography.labelLarge,
                            color = evoColors.accent,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(onClick = { copySelectionToClipboard() }, modifier = Modifier.size(toolbarButtonSize)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.copy_selection), modifier = Modifier.size(toolbarIconSize))
                        }
                        IconButton(onClick = { pasteFromClipboard() }, modifier = Modifier.size(toolbarButtonSize)) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = stringResource(R.string.paste), modifier = Modifier.size(toolbarIconSize))
                        }
                        IconButton(onClick = { triggerHaptic(); viewModel.flipSelectedStrokes(horizontal = true) }, modifier = Modifier.size(toolbarButtonSize)) {
                            Icon(Icons.Rounded.Flip, contentDescription = stringResource(R.string.flip_horizontal), modifier = Modifier.size(toolbarIconSize))
                        }
                        IconButton(onClick = { triggerHaptic(); viewModel.flipSelectedStrokes(horizontal = false) }, modifier = Modifier.size(toolbarButtonSize)) {
                            Icon(Icons.Rounded.Flip, contentDescription = stringResource(R.string.flip_vertical), modifier = Modifier.size(toolbarIconSize).graphicsLayer(scaleY = -1f))
                        }
                        IconButton(onClick = { triggerHaptic(); viewModel.duplicateSelectedStrokes() }, modifier = Modifier.size(toolbarButtonSize)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.duplicate_selected), modifier = Modifier.size(toolbarIconSize))
                        }
                        IconButton(onClick = { triggerHaptic(strong = true); viewModel.deleteSelectedStrokes() }, modifier = Modifier.size(toolbarButtonSize)) {
                            Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete_selected), modifier = Modifier.size(toolbarIconSize))
                        }
                        IconButton(onClick = { triggerHaptic(); viewModel.clearSelection() }, modifier = Modifier.size(toolbarButtonSize)) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.clear_selection), modifier = Modifier.size(toolbarIconSize))
                        }
                    }
                }
            }

            // Floating Zoom Control Pill (right side above bottom bar)
            val isTransformed = state.zoom != 1f || state.panOffset != Offset.Zero
            if (chromeVisible) Surface(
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
                        modifier = Modifier.size(toolbarButtonSize)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = stringResource(R.string.zoom_out),
                            modifier = Modifier.size(toolbarIconSize)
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
                            text = stringResource(R.string.zoom_percent, (state.zoom * 100).roundToInt()),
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
                        modifier = Modifier.size(toolbarButtonSize)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.zoom_in),
                            modifier = Modifier.size(toolbarIconSize)
                        )
                    }

                    AnimatedVisibility(visible = isTransformed) {
                        IconButton(
                            onClick = {
                                triggerHaptic()
                                viewModel.resetViewport()
                            },
                            modifier = Modifier.size(toolbarButtonSize)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusWeak,
                                contentDescription = stringResource(R.string.reset_view),
                                tint = evoColors.accent,
                                modifier = Modifier.size(toolbarIconSize)
                            )
                        }
                    }
                }
            }

            // Bottom Studio Toolbar
            if (chromeVisible) Surface(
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
                // FlowRow (never horizontalScroll): on narrow screens the bar wraps to a
                // second line instead of sliding sideways and cutting off the brush pill
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                contentDescription = stringResource(R.string.brush_options),
                                modifier = Modifier.size(toolbarIconSize)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.brush_pill_format, stringResource(state.selectedBrush.label), state.brushSize.roundToInt()),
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
                            Icon(Icons.Rounded.Palette, contentDescription = stringResource(R.string.colors), modifier = Modifier.size(toolbarIconSize))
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
                                    viewModel.selectBrush(state.lastNonEraserBrush)
                                } else {
                                    viewModel.selectBrush(BrushType.ERASER)
                                }
                            }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 15.dp)) {
                            Icon(Icons.Rounded.AutoFixOff, contentDescription = stringResource(R.string.toggle_eraser), modifier = Modifier.size(toolbarIconSize))
                        }
                    }

                    // Select Mode Toggle (marquee select / move / delete / duplicate)
                    val isSelect = state.drawMode == DrawMode.SELECT
                    Surface(
                        color = if (isSelect) evoColors.chipSelectedContainer else Color.Transparent,
                        contentColor = if (isSelect) evoColors.chipSelectedContent else evoColors.toolbarContent,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (isSelect) evoColors.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                triggerHaptic()
                                viewModel.setDrawMode(
                                    if (isSelect) DrawMode.DRAW
                                    else DrawMode.SELECT
                                )
                            }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 15.dp)) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = stringResource(R.string.select_mode), modifier = Modifier.size(toolbarIconSize))
                        }
                    }

                    // Fill (paint bucket) toggle
                    val isFill = state.drawMode == DrawMode.FILL
                    Surface(
                        color = if (isFill) evoColors.chipSelectedContainer else Color.Transparent,
                        contentColor = if (isFill) evoColors.chipSelectedContent else evoColors.toolbarContent,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (isFill) evoColors.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                triggerHaptic()
                                viewModel.setDrawMode(
                                    if (isFill) DrawMode.DRAW else DrawMode.FILL
                                )
                            }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 15.dp)) {
                            Icon(Icons.Rounded.FormatColorFill, contentDescription = stringResource(R.string.fill_mode), modifier = Modifier.size(toolbarIconSize))
                        }
                    }

                    // Text tool toggle
                    val isText = state.drawMode == DrawMode.TEXT
                    Surface(
                        color = if (isText) evoColors.chipSelectedContainer else Color.Transparent,
                        contentColor = if (isText) evoColors.chipSelectedContent else evoColors.toolbarContent,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (isText) evoColors.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                triggerHaptic()
                                viewModel.setDrawMode(
                                    if (isText) DrawMode.DRAW else DrawMode.TEXT
                                )
                            }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 15.dp)) {
                            Icon(Icons.Rounded.TextFields, contentDescription = stringResource(R.string.text_mode), modifier = Modifier.size(toolbarIconSize))
                        }
                    }

                    // Eyedropper (pick a color from the canvas)
                    val isPicker = state.drawMode == DrawMode.EYEDROPPER
                    Surface(
                        color = if (isPicker) evoColors.chipSelectedContainer else Color.Transparent,
                        contentColor = if (isPicker) evoColors.chipSelectedContent else evoColors.toolbarContent,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (isPicker) evoColors.accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                triggerHaptic()
                                viewModel.setDrawMode(
                                    if (isPicker) DrawMode.DRAW else DrawMode.EYEDROPPER
                                )
                            }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 15.dp)) {
                            Icon(Icons.Rounded.ColorLens, contentDescription = stringResource(R.string.eyedropper_mode), modifier = Modifier.size(toolbarIconSize))
                        }
                    }

                    // Quick 1-Tap Ink Swatches (a few basics here; the full palette is in Color Studio)
                    state.recentColors.take(3).forEach { colorArgb ->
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
                            contentDescription = stringResource(R.string.toggle_sounds)
                        )
                    }
                    // Immersive mode toggle: full-bleed canvas, chrome comes back on tap
                    IconButton(onClick = { triggerHaptic(); chromeVisible = false }) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = stringResource(R.string.hide_ui)
                        )
                    }
                }
            }

            // Chrome hidden: one floating button brings the interface back
            if (!chromeVisible) {
                Surface(
                    color = evoColors.toolbarContainer.copy(alpha = 0.85f),
                    contentColor = evoColors.toolbarContent,
                    tonalElevation = 3.dp,
                    shadowElevation = 4.dp,
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp)
                ) {
                    IconButton(onClick = { triggerHaptic(); chromeVisible = true }) {
                        Icon(
                            imageVector = Icons.Rounded.FullscreenExit,
                            contentDescription = stringResource(R.string.show_ui)
                        )
                    }
                }
            }
        }
    }

    if (makerBrush != null) {
        BrushMakerSheet(
            initial = makerBrush!!,
            strokeColorArgb = state.selectedColorArgb,
            brushSize = state.brushSize,
            brushAlpha = state.brushAlpha,
            onSave = { spec ->
                viewModel.saveCustomBrush(spec)
                viewModel.selectLibraryBrush(spec.id)
                makerBrush = null
            },
            onDelete = { id ->
                viewModel.deleteCustomBrush(id)
                makerBrush = null
            },
            onDismiss = { makerBrush = null }
        )
    }

    if (showBrushSheet) {
        BrushStudioSheet(
            selectedBrush = state.selectedBrush,
            selectedBrushId = state.selectedBrushId,
            libraryBrushes = libraryBrushes,
            onSelectLibraryBrush = { viewModel.selectLibraryBrush(it) },
            onEditBrush = { makerBrush = it },
            onCreateBrush = { makerBrush = defaultNewBrush() },
            selectedShapeTool = state.selectedShapeTool,
            brushSize = state.brushSize,
            brushAlpha = state.brushAlpha,
            selectedColorArgb = state.selectedColorArgb,
            gradientColorArgb = state.gradientColorArgb,
            recentColors = state.recentColors,
            canvasBgColor = Color(state.uiCustomization.canvasBackgroundArgb.toInt()),
            canvasPattern = state.uiCustomization.canvasPattern,
            onSelectBrush = { viewModel.selectBrush(it) },
            onSelectGradientColor = { viewModel.selectGradientColor(it) },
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
            documentSize = state.documentSize,
            onSelectTheme = { viewModel.selectThemePreset(it) },
            onSelectFont = { viewModel.selectFontOption(it) },
            onToggleCustomAccent = { enabled ->
                viewModel.updateAccentColor(enabled, state.uiCustomization.customAccentArgb)
            },
            onSelectAccentColor = { viewModel.updateAccentColor(true, it) },
            onSelectCanvasBg = { viewModel.updateCanvasBackground(it) },
            onSelectCanvasPattern = { viewModel.updateCanvasPattern(it) },
            onSelectDocumentSize = { viewModel.updateDocumentSize(it) },
            onToggleCompactBars = { viewModel.toggleCompactFloatingBars(it) },
            onToggleSnap = { viewModel.toggleSnap(it) },
            onSelectSymmetry = { viewModel.selectSymmetry(it) },
            onUpdateUiCustomization = { viewModel.updateUiCustomization(it) },
            onUpdateSoundSettings = { viewModel.updateSoundAndTouchSettings(it) },
            onOpenColorMixer = {
                showCustomizeSheet = false
                showColorSheet = true
            },
            onTestSound = { viewModel.soundEngine.playSuccessChime() },
            onShowOnboarding = { viewModel.showOnboarding() },
            appVersion = appVersionName(),
            onCheckForUpdates = { checkForUpdates(manual = true) },
            onHapticTap = { triggerHaptic() },
            onDismiss = { showCustomizeSheet = false }
        )
    }

    // First-run welcome dialog
    if (state.onboardingVisible) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissOnboarding() },
            // M3 dialogs have a spec minimum height; wrap content instead so a short
            // body doesn't leave a large empty area below the "Get started" button
            modifier = Modifier.wrapContentHeight(),
            title = { Text(stringResource(R.string.welcome_title)) },
            text = {
                // One-screen "how to use" cheat sheet: gestures, layers, selection,
                // studios, exports — the features hidden behind the toolbars
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        stringResource(R.string.welcome_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OnboardingHintRow(Icons.Rounded.Gesture, R.string.hint_draw)
                    OnboardingHintRow(Icons.Rounded.CenterFocusWeak, R.string.hint_zoom_pan)
                    OnboardingHintRow(Icons.AutoMirrored.Rounded.Undo, R.string.hint_undo)
                    OnboardingHintRow(Icons.Rounded.Layers, R.string.hint_layers)
                    OnboardingHintRow(Icons.Rounded.SelectAll, R.string.hint_select)
                    OnboardingHintRow(Icons.Rounded.Tune, R.string.hint_studio)
                    OnboardingHintRow(Icons.Rounded.FormatColorFill, R.string.hint_fill_text)
                    OnboardingHintRow(Icons.Rounded.FolderOpen, R.string.hint_export)
                }
            },
            confirmButton = {
                TextButton(onClick = { triggerHaptic(); viewModel.dismissOnboarding() }) {
                    Text(stringResource(R.string.get_started))
                }
            }
        )
    }

    // Text input dialog (text mode tap; edits existing stamp when one is under the tap)
    pendingTextTap?.let { tapPos ->
        var textValue by remember(tapPos, editingTextId) {
            mutableStateOf(editingTextId?.let { id -> viewModel.uiState.value.layers.flatMap { l -> l.texts }.firstOrNull { it.id == id }?.text } ?: "")
        }
        AlertDialog(
            onDismissRequest = {
                pendingTextTap = null
                editingTextId = null
            },
            title = {
                Text(stringResource(if (editingTextId != null) R.string.edit_text else R.string.add_text))
            },
            text = {
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { textValue = it },
                    placeholder = { Text(stringResource(R.string.text_placeholder)) },
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = editingTextId
                        if (id != null) viewModel.updateText(id, textValue)
                        else viewModel.addText(tapPos, textValue)
                        pendingTextTap = null
                        editingTextId = null
                    }
                ) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                Row {
                    if (editingTextId != null) {
                        TextButton(
                            onClick = {
                                viewModel.removeText(editingTextId!!)
                                pendingTextTap = null
                                editingTextId = null
                            }
                        ) {
                            Text(stringResource(R.string.delete_text))
                        }
                    }
                    TextButton(
                        onClick = {
                            pendingTextTap = null
                            editingTextId = null
                        }
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
        )
    }

    if (showLayersSheet) {
        LayersSheet(
            layers = state.layers,
            activeLayerId = state.activeLayerId,
            documentSize = state.documentSize,
            touchTargetSize = toolbarButtonSize,
            onSelectLayer = { viewModel.selectLayer(it) },
            onToggleVisible = { id, visible -> viewModel.setLayerVisible(id, visible) },
            onSetOpacity = { id, opacity -> viewModel.setLayerOpacity(id, opacity) },
            onSetBlendMode = { id, mode -> viewModel.setLayerBlendMode(id, mode) },
            onMoveLayer = { id, delta -> viewModel.moveLayer(id, delta) },
            onDuplicateLayer = { viewModel.duplicateLayer(it) },
            onRemoveLayer = { viewModel.removeLayer(it) },
            onAddLayer = { viewModel.addLayer() },
            onHapticTap = { triggerHaptic() },
            onDismiss = { showLayersSheet = false }
        )
    }

    if (showExportImportSheet) {
        ExportImportSheet(
            hasBackgroundBitmap = state.backgroundBitmap != null,
            backgroundImageAlpha = state.backgroundImageAlpha,
            onSavePngGallery = {
                showExportImportSheet = false
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                    !EvoFileManager.hasGalleryWritePermission(context)
                ) {
                    storagePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                } else {
                    savePngToGalleryNow()
                }
            },
            onSharePng = {
                showExportImportSheet = false
                renderOffMain { bmp ->
                    scope.launch(Dispatchers.IO) {
                        val result = EvoFileManager.shareBitmap(context, bmp)
                        // The PNG is already written to cache; the bitmap itself is no longer needed
                        bmp.recycle()
                        withContext(Dispatchers.Main) {
                            result.onSuccess { intent ->
                                viewModel.soundEngine.playSuccessChime()
                                context.startActivity(intent)
                            }.onFailure { showMessage(context.getString(R.string.share_failed, it.message)) }
                        }
                    }
                }
            },
            onExportPngAs = {
                showExportImportSheet = false
                exportPngLauncher.launch(EvoFileManager.timestampName("EvoDraw", "png"))
            },
            onExportJpegAs = {
                showExportImportSheet = false
                exportJpegLauncher.launch(EvoFileManager.timestampName("EvoDraw", "jpg"))
            },
            onExportSvg = {
                showExportImportSheet = false
                exportSvgLauncher.launch(EvoFileManager.timestampName("EvoDraw", "svg"))
            },
            onExportPdf = {
                showExportImportSheet = false
                exportPdfLauncher.launch(EvoFileManager.timestampName("EvoDraw", "pdf"))
            },
            onExportGif = {
                showExportImportSheet = false
                exportGifLauncher.launch(EvoFileManager.timestampName("EvoDraw", "gif"))
            },
            onExportProjectJson = {
                showExportImportSheet = false
                exportProjectLauncher.launch(EvoFileManager.timestampName("EvoDraw", "evodraw"))
            },
            onShareProject = {
                showExportImportSheet = false
                triggerHaptic()
                scope.launch(Dispatchers.IO) {
                    val result = EvoFileManager.shareProjectFile(context, viewModel.toProjectData())
                    withContext(Dispatchers.Main) {
                        result.onSuccess { intent ->
                            viewModel.soundEngine.playSuccessChime()
                            context.startActivity(intent)
                        }.onFailure { showMessage(context.getString(R.string.share_failed, it.message)) }
                    }
                }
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

    if (showUpdateDialog) {
        val release = updateRelease
        AlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            title = { Text(stringResource(R.string.update_available)) },
            text = {
                Text(
                    if (release != null) {
                        stringResource(R.string.update_available_msg, release.tag, release.name)
                    } else {
                        stringResource(R.string.update_available)
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showUpdateDialog = false
                    triggerHaptic()
                    val url = release?.htmlUrl ?: EvoUpdateChecker.RELEASES_PAGE_URL
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                }) {
                    Text(stringResource(R.string.update_download))
                }
            },
            dismissButton = {
                TextButton(onClick = { showUpdateDialog = false }) {
                    Text(stringResource(R.string.update_later))
                }
            }
        )
    }

    if (showPrintDialog) {
        var previewBmp by remember { mutableStateOf<Bitmap?>(null) }
        LaunchedEffect(
            state.layers,
            state.printOptions.includeCanvasBackground,
            state.uiCustomization.canvasBackgroundArgb,
            state.uiCustomization.canvasPattern,
            state.backgroundBitmap,
            state.backgroundImageAlpha
        ) {
            val previous = previewBmp
            previewBmp = withContext(Dispatchers.Default) {
                renderCurrentBitmap(
                    includeBackground = state.printOptions.includeCanvasBackground,
                    maxEdge = 720
                )
            }
            previous?.recycle()
        }
        PrintOptionsDialog(
            printOptions = state.printOptions,
            previewBitmap = previewBmp,
            onUpdateOptions = { viewModel.updatePrintOptions(it) },
            onConfirmPrint = {
                showPrintDialog = false
                renderOffMain(
                    includeBackground = state.printOptions.includeCanvasBackground
                ) { printBitmap ->
                    EvoPrintHelper.printArtwork(context, printBitmap, state.printOptions)
                        .onFailure { showMessage(context.getString(R.string.print_failed, it.message)) }
                    // Not recycled here: the system print service may still read the bitmap
                }
            },
            onHapticTap = { triggerHaptic() },
            onDismiss = { showPrintDialog = false }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.clear_canvas)) },
            text = { Text(stringResource(R.string.this_clears_all_strokes_and_any_imported_background_image_you_can_still_undo_cleared_strokes)) },
            confirmButton = {
                Button(onClick = {
                    triggerHaptic(strong = true)
                    viewModel.clearCanvas()
                    showClearConfirm = false
                }) {
                    Text(stringResource(R.string.clear))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    triggerHaptic()
                    showClearConfirm = false
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    pendingImportedProject?.let { project ->
        AlertDialog(
            onDismissRequest = { pendingImportedProject = null },
            title = { Text(stringResource(R.string.import_evodraw_project)) },
            text = { Text(stringResource(R.string.import_dialog_body, project.strokes.size)) },
            confirmButton = {
                Button(onClick = {
                    triggerHaptic()
                    viewModel.importProjectData(project, mergeWithExisting = false)
                    pendingImportedProject = null
                    showMessage(context.getString(R.string.replaced_canvas_strokes, project.strokes.size))
                }) {
                    Text(stringResource(R.string.replace))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        triggerHaptic()
                        pendingImportedProject = null
                    }) {
                        Text(stringResource(R.string.cancel))
                    }
                    TextButton(onClick = {
                        triggerHaptic()
                        viewModel.importProjectData(project, mergeWithExisting = true)
                        pendingImportedProject = null
                        showMessage(context.getString(R.string.merged_strokes, project.strokes.size))
                    }) {
                        Text(stringResource(R.string.merge))
                    }
                }
            }
        )
    }
}

/** Blank brush used when the user taps "New brush…": a plain round pen they can tune. */
internal fun defaultNewBrush(): BrushSpec = BrushSpec(
    id = "user.new",
    name = "New brush",
    category = BrushCategory.INK,
    tip = TipShape.CIRCLE.let { com.evodraw.app.model.brush.TipSpec(shape = it) }
)

@Composable
private fun OnboardingHintRow(icon: ImageVector, textRes: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(stringResource(textRes), style = MaterialTheme.typography.bodyMedium)
    }
}
