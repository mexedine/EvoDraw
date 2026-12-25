package com.evodraw.app.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.AndroidViewModel
import com.evodraw.app.audio.EvoSoundEngine
import com.evodraw.app.data.PreferencesRepository
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.EvoFontOption
import com.evodraw.app.model.EvoProjectData
import com.evodraw.app.model.EvoThemePreset
import com.evodraw.app.model.PrintOptions
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.SoundAndTouchSettings
import com.evodraw.app.model.StrokePoint
import com.evodraw.app.model.TouchRippleEvent
import com.evodraw.app.model.UiCustomization
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

data class DrawingUiState(
    val strokes: List<DrawStroke> = emptyList(),
    val redoStack: List<List<DrawStroke>> = emptyList(),
    val undoSnapshots: List<List<DrawStroke>> = emptyList(),
    val activeStroke: DrawStroke? = null,
    val selectedBrush: BrushType = BrushType.PEN,
    val selectedShapeTool: ShapeTool = ShapeTool.FREEHAND,
    val selectedColorArgb: Long = 0xFF111827L,
    val brushSize: Float = 12f,
    val brushAlpha: Float = 1f,
    val recentColors: List<Long> = PreferencesRepository.DEFAULT_SWATCHES,
    val uiCustomization: UiCustomization = UiCustomization(),
    val soundSettings: SoundAndTouchSettings = SoundAndTouchSettings(),
    val printOptions: PrintOptions = PrintOptions(),
    val backgroundBitmap: Bitmap? = null,
    val backgroundImageAlpha: Float = 0.85f,
    val zoom: Float = 1f,
    val panOffset: Offset = Offset.Zero,
    val canvasSize: IntSize = IntSize(1080, 1920),
    val touchRipple: TouchRippleEvent? = null
) {
    val canUndo: Boolean get() = undoSnapshots.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
}

class DrawingViewModel(application: Application) : AndroidViewModel(application) {
    private val prefsRepo = PreferencesRepository(application)
    val soundEngine = EvoSoundEngine(application)

    private val strokeIdGen = AtomicLong(1L)
    private val rippleIdGen = AtomicLong(1L)

    // Synchronous initial state load so app enters directly onto canvas with zero loading screen
    private val initialUi = prefsRepo.loadUiCustomization()
    private val initialSound = prefsRepo.loadSoundAndTouchSettings().also {
        soundEngine.settings = it
    }
    private val initialColors = prefsRepo.loadRecentColors()

    private val _uiState = MutableStateFlow(
        DrawingUiState(
            recentColors = initialColors,
            selectedColorArgb = initialColors.firstOrNull() ?: 0xFF111827L,
            uiCustomization = initialUi,
            soundSettings = initialSound
        )
    )
    val uiState: StateFlow<DrawingUiState> = _uiState.asStateFlow()

    fun updateCanvasSize(size: IntSize) {
        if (size.width > 0 && size.height > 0) {
            _uiState.update { it.copy(canvasSize = size) }
        }
    }

    fun startStroke(point: Offset) {
        val state = _uiState.value
        val stroke = DrawStroke(
            id = strokeIdGen.getAndIncrement(),
            points = listOf(StrokePoint(point.x, point.y)),
            colorArgb = state.selectedColorArgb,
            strokeWidth = state.brushSize,
            alpha = state.brushAlpha,
            brushType = state.selectedBrush,
            shapeTool = state.selectedShapeTool,
            spraySeed = Random.nextInt()
        )
        val rippleColor = if (state.selectedBrush == BrushType.ERASER) {
            0xFF94A3B8L
        } else {
            state.selectedColorArgb
        }
        val ripple = TouchRippleEvent(
            id = rippleIdGen.getAndIncrement(),
            x = point.x,
            y = point.y,
            colorArgb = rippleColor
        )
        soundEngine.playStrokeDown(state.selectedBrush)
        _uiState.update { it.copy(activeStroke = stroke, touchRipple = ripple) }
    }

    fun appendStrokePoint(point: Offset, screenDistancePx: Float) {
        val state = _uiState.value
        val current = state.activeStroke ?: return
        val updatedPoints = if (current.shapeTool == ShapeTool.FREEHAND) {
            current.points + StrokePoint(point.x, point.y)
        } else {
            listOf(current.points.first(), StrokePoint(point.x, point.y))
        }
        soundEngine.playDrawingMotion(screenDistancePx, current.brushType)
        _uiState.update { it.copy(activeStroke = current.copy(points = updatedPoints)) }
    }

    fun finishStroke() {
        val state = _uiState.value
        val finished = state.activeStroke ?: return
        val newUndo = (state.undoSnapshots + listOf(state.strokes)).takeLast(MAX_HISTORY)
        _uiState.update {
            it.copy(
                strokes = it.strokes + finished,
                undoSnapshots = newUndo,
                redoStack = emptyList(),
                activeStroke = null
            )
        }
    }

    fun cancelActiveStroke() {
        _uiState.update { it.copy(activeStroke = null) }
    }

    fun undo() {
        val state = _uiState.value
        if (state.undoSnapshots.isEmpty()) return
        val previous = state.undoSnapshots.last()
        soundEngine.playUndo()
        _uiState.update {
            it.copy(
                strokes = previous,
                undoSnapshots = it.undoSnapshots.dropLast(1),
                redoStack = it.redoStack + listOf(state.strokes)
            )
        }
    }

    fun redo() {
        val state = _uiState.value
        if (state.redoStack.isEmpty()) return
        val next = state.redoStack.last()
        soundEngine.playRedo()
        _uiState.update {
            it.copy(
                strokes = next,
                undoSnapshots = (it.undoSnapshots + listOf(state.strokes)).takeLast(MAX_HISTORY),
                redoStack = it.redoStack.dropLast(1)
            )
        }
    }

    fun clearCanvas() {
        val state = _uiState.value
        if (state.strokes.isEmpty() && state.backgroundBitmap == null) return
        soundEngine.playClear()
        val newUndo = if (state.strokes.isNotEmpty()) {
            (state.undoSnapshots + listOf(state.strokes)).takeLast(MAX_HISTORY)
        } else {
            state.undoSnapshots
        }
        _uiState.update {
            it.copy(
                strokes = emptyList(),
                undoSnapshots = newUndo,
                redoStack = emptyList(),
                activeStroke = null,
                backgroundBitmap = null
            )
        }
    }

    fun selectBrush(brush: BrushType) {
        soundEngine.playTouchPress()
        _uiState.update { it.copy(selectedBrush = brush) }
    }

    fun selectShapeTool(shapeTool: ShapeTool) {
        soundEngine.playTouchPress()
        _uiState.update { it.copy(selectedShapeTool = shapeTool) }
    }

    fun updateBrushSize(size: Float) {
        _uiState.update { it.copy(brushSize = size.coerceIn(2f, 96f)) }
    }

    fun updateBrushAlpha(alpha: Float) {
        _uiState.update { it.copy(brushAlpha = alpha.coerceIn(0.05f, 1f)) }
    }

    fun selectBrushColor(colorArgb: Long) {
        soundEngine.playTouchPress()
        val currentRecent = _uiState.value.recentColors
        val updatedRecent = (listOf(colorArgb) + currentRecent.filter { it != colorArgb }).take(8)
        prefsRepo.saveRecentColors(updatedRecent)
        _uiState.update {
            val nextBrush = if (it.selectedBrush == BrushType.ERASER) BrushType.PEN else it.selectedBrush
            it.copy(
                selectedColorArgb = colorArgb,
                recentColors = updatedRecent,
                selectedBrush = nextBrush
            )
        }
    }

    fun selectThemePreset(preset: EvoThemePreset) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            val updated = state.uiCustomization.copy(themePreset = preset)
            prefsRepo.saveUiCustomization(updated)
            state.copy(uiCustomization = updated)
        }
    }

    fun selectFontOption(font: EvoFontOption) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            val updated = state.uiCustomization.copy(fontOption = font)
            prefsRepo.saveUiCustomization(updated)
            state.copy(uiCustomization = updated)
        }
    }

    fun updateAccentColor(useCustom: Boolean, customArgb: Long) {
        _uiState.update { state ->
            val updated = state.uiCustomization.copy(
                useCustomAccent = useCustom,
                customAccentArgb = customArgb
            )
            prefsRepo.saveUiCustomization(updated)
            state.copy(uiCustomization = updated)
        }
    }

    fun updateCanvasBackground(colorArgb: Long, pattern: CanvasPattern? = null) {
        _uiState.update { state ->
            val updated = state.uiCustomization.copy(
                canvasBackgroundArgb = colorArgb,
                canvasPattern = pattern ?: state.uiCustomization.canvasPattern
            )
            prefsRepo.saveUiCustomization(updated)
            state.copy(uiCustomization = updated)
        }
    }

    fun updateCanvasPattern(pattern: CanvasPattern) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            val updated = state.uiCustomization.copy(canvasPattern = pattern)
            prefsRepo.saveUiCustomization(updated)
            state.copy(uiCustomization = updated)
        }
    }

    fun toggleCompactFloatingBars(compact: Boolean) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            val updated = state.uiCustomization.copy(compactFloatingBars = compact)
            prefsRepo.saveUiCustomization(updated)
            state.copy(uiCustomization = updated)
        }
    }

    fun updateSoundAndTouchSettings(transform: (SoundAndTouchSettings) -> SoundAndTouchSettings) {
        _uiState.update { state ->
            val updated = transform(state.soundSettings)
            soundEngine.settings = updated
            prefsRepo.saveSoundAndTouchSettings(updated)
            state.copy(soundSettings = updated)
        }
    }

    fun updatePrintOptions(transform: (PrintOptions) -> PrintOptions) {
        _uiState.update { it.copy(printOptions = transform(it.printOptions)) }
    }

    fun applyTransformGesture(zoomDelta: Float, panDelta: Offset, centroid: Offset) {
        _uiState.update { state ->
            val oldZoom = state.zoom
            val nextZoom = (oldZoom * zoomDelta).coerceIn(MIN_ZOOM, MAX_ZOOM)
            val scaleRatio = nextZoom / oldZoom
            val nextPan = if (centroid != Offset.Unspecified) {
                centroid * (1f - scaleRatio) + state.panOffset * scaleRatio + panDelta
            } else {
                state.panOffset + panDelta
            }
            state.copy(zoom = nextZoom, panOffset = nextPan)
        }
    }

    fun zoomByFactor(factor: Float) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            val center = Offset(
                state.canvasSize.width / 2f,
                state.canvasSize.height / 2f
            )
            val oldZoom = state.zoom
            val nextZoom = (oldZoom * factor).coerceIn(MIN_ZOOM, MAX_ZOOM)
            val scaleRatio = nextZoom / oldZoom
            val nextPan = center * (1f - scaleRatio) + state.panOffset * scaleRatio
            state.copy(zoom = nextZoom, panOffset = nextPan)
        }
    }

    fun resetViewport() {
        soundEngine.playTouchPress()
        _uiState.update { it.copy(zoom = 1f, panOffset = Offset.Zero) }
    }

    fun setImportedBackgroundBitmap(bitmap: Bitmap?) {
        soundEngine.playSuccessChime()
        _uiState.update { it.copy(backgroundBitmap = bitmap) }
    }

    fun updateBackgroundImageAlpha(alpha: Float) {
        _uiState.update { it.copy(backgroundImageAlpha = alpha.coerceIn(0.1f, 1f)) }
    }

    fun importProjectData(project: EvoProjectData, mergeWithExisting: Boolean) {
        val state = _uiState.value
        val newUndo = (state.undoSnapshots + listOf(state.strokes)).takeLast(MAX_HISTORY)
        val mergedStrokes = if (mergeWithExisting) {
            state.strokes + project.strokes.map { it.copy(id = strokeIdGen.getAndIncrement()) }
        } else {
            project.strokes.map { it.copy(id = strokeIdGen.getAndIncrement()) }
        }
        val updatedUi = state.uiCustomization.copy(
            canvasBackgroundArgb = project.canvasBackgroundArgb,
            canvasPattern = project.canvasPattern
        )
        prefsRepo.saveUiCustomization(updatedUi)
        soundEngine.playSuccessChime()
        _uiState.update {
            it.copy(
                strokes = mergedStrokes,
                undoSnapshots = newUndo,
                redoStack = emptyList(),
                uiCustomization = updatedUi
            )
        }
    }

    fun toProjectData(): EvoProjectData {
        val state = _uiState.value
        return EvoProjectData(
            version = 1,
            canvasBackgroundArgb = state.uiCustomization.canvasBackgroundArgb,
            canvasPattern = state.uiCustomization.canvasPattern,
            strokes = state.strokes
        )
    }

    override fun onCleared() {
        soundEngine.release()
        super.onCleared()
    }

    companion object {
        private const val MAX_HISTORY = 60
        const val MIN_ZOOM = 0.4f
        const val MAX_ZOOM = 6.0f
    }
}
