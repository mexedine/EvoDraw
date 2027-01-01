package com.evodraw.app.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.core.content.IntentCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.evodraw.app.R
import com.evodraw.app.audio.EvoSoundEngine
import com.evodraw.app.data.AutoSaveRepository
import com.evodraw.app.data.ProjectStore
import com.evodraw.app.data.ProjectMeta
import com.evodraw.app.data.BrushRepository
import com.evodraw.app.data.PreferencesRepository
import com.evodraw.app.io.EvoBitmapRenderer
import com.evodraw.app.io.EvoFileManager
import com.evodraw.app.io.EvoProjectSerializer
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.brush.BrushRegistry
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.CanvasHistory
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.DEFAULT_MAX_DOCUMENT_POINTS
import com.evodraw.app.model.enforceDocumentPointBudget
import com.evodraw.app.model.CanvasText
import com.evodraw.app.model.CanvasSnapshot
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.EvoFontOption
import com.evodraw.app.model.EvoProjectData
import com.evodraw.app.model.EvoThemePreset
import com.evodraw.app.model.BlendMode
import com.evodraw.app.model.Bounds
import com.evodraw.app.model.DrawMode
import com.evodraw.app.model.FloodFill
import com.evodraw.app.model.Layer
import com.evodraw.app.model.PrintOptions
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.area
import com.evodraw.app.model.containsPadded
import com.evodraw.app.model.rectFromPoints
import com.evodraw.app.model.selectStrokeIdsInRect
import com.evodraw.app.model.snapShapeEnd
import com.evodraw.app.model.snapToGrid
import com.evodraw.app.model.StrokeSmoother
import com.evodraw.app.model.SymmetryMode
import com.evodraw.app.model.applyPressureCurve
import com.evodraw.app.model.symmetricStrokeVariants
import com.evodraw.app.model.strokeAtPoint
import com.evodraw.app.model.textAtPoint
import com.evodraw.app.model.translateStroke
import com.evodraw.app.model.transformStroke
import com.evodraw.app.model.unionBounds
import com.evodraw.app.model.SoundAndTouchSettings
import com.evodraw.app.model.StrokePoint
import com.evodraw.app.model.TouchRippleEvent
import com.evodraw.app.model.UiCustomization
import com.evodraw.app.model.ViewportMath
import com.evodraw.app.model.simplifyRdp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

data class DrawingUiState(
    val layers: List<Layer> = listOf(Layer(id = 1L, name = "Layer 1")),
    val activeLayerId: Long = 1L,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val activeStroke: DrawStroke? = null,
    val selectedBrush: BrushType = BrushType.PEN,
    // v5 library brush; when set, new strokes carry it and the stamp engine draws them
    val selectedBrushId: String? = null,
    // BrushRegistry.generation: bumps whenever a brush definition changes, so the canvas can
    // invalidate its cached layer bitmaps
    val brushGeneration: Int = 0,
    val lastNonEraserBrush: BrushType = BrushType.PEN,
    val selectedShapeTool: ShapeTool = ShapeTool.FREEHAND,
    val selectedColorArgb: Long = 0xFF111827L,
    // End color of the gradient brush (start color is selectedColorArgb)
    val gradientColorArgb: Long = 0xFFFFFFFFL,
    val brushSize: Float = 12f,
    val brushAlpha: Float = 1f,
    val recentColors: List<Long> = PreferencesRepository.DEFAULT_SWATCHES,
    val recentBrushIds: List<String> = emptyList(),
    val uiCustomization: UiCustomization = UiCustomization(),
    val soundSettings: SoundAndTouchSettings = SoundAndTouchSettings(),
    val printOptions: PrintOptions = PrintOptions(),
    val backgroundBitmap: Bitmap? = null,
    val backgroundImageAlpha: Float = 0.85f,
    val zoom: Float = 1f,
    val panOffset: Offset = Offset.Zero,
    val canvasSize: IntSize = IntSize(1080, 1920),
    // Document size in px — the coordinate space strokes live in and exports render at
    val documentSize: IntSize = IntSize(1080, 1920),
    val touchRipple: TouchRippleEvent? = null,
    // Selection mode (marquee select / move / delete / duplicate strokes)
    val drawMode: DrawMode = DrawMode.DRAW,
    val selectedStrokeIds: Set<Long> = emptySet(),
    val selectionRect: Bounds? = null,
    // First-run welcome dialog (until dismissed once)
    val onboardingVisible: Boolean = false,
    // Projects home screen shown instead of the canvas until the user picks a drawing
    val homeVisible: Boolean = true,
    // Bumped on system memory pressure; the canvas observes it to drop its render cache
    val memoryPressureTick: Int = 0
) {
    val activeLayer: Layer? get() = layers.firstOrNull { it.id == activeLayerId }
    /** Strokes of the active layer (what the canvas draws/commits into). */
    val strokes: List<DrawStroke> get() = activeLayer?.strokes ?: emptyList()
    /** True when anything would be lost by clearing: freehand strokes or text stamps. */
    val hasAnyContent: Boolean get() = layers.any { it.strokes.isNotEmpty() || it.texts.isNotEmpty() }
    /** All strokes across layers (selection works across layers). */
    val allStrokes: List<DrawStroke> get() = layers.flatMap { it.strokes }
    val selectedStrokes: List<DrawStroke> get() = allStrokes.filter { it.id in selectedStrokeIds }
    /** Union bounds of the current selection, in document coordinates. */
    val selectionBounds: Bounds? get() = unionBounds(selectedStrokes)
    val hasSelection: Boolean get() = selectedStrokeIds.isNotEmpty()
}

class DrawingViewModel @JvmOverloads constructor(
    application: Application,
    // Injected so unit tests can keep autosave on the test dispatcher
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    // Injectable so tests can exercise the eviction path with a handful of points
    private val maxDocumentPoints: Int = DEFAULT_MAX_DOCUMENT_POINTS
) : AndroidViewModel(application) {
    private val prefsRepo = PreferencesRepository(application)
    private val autoSaveRepo = AutoSaveRepository(application)

    /** Built-in catalog + user brushes; the picker and the maker both talk to this. */
    val brushRepository = BrushRepository(application)
    val soundEngine = EvoSoundEngine(application)

    private val strokeIdGen = AtomicLong(1L)
    private val rippleIdGen = AtomicLong(1L)
    // The default state's first layer is hardcoded to id 1, so the generator starts
    // at 2 — otherwise addLayer() would mint a duplicate layer id
    private val layerIdGen = AtomicLong(2L)
    private val textIdGen = AtomicLong(1L)

    // Undo/redo history lives outside the StateFlow; canUndo/canRedo mirror its state
    private val history = CanvasHistory<Bitmap?>(MAX_HISTORY)

    // One-shot UI messages (import results, external intents, ...) for the snackbar
    private val _uiEvents = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val uiEvents: SharedFlow<String> = _uiEvents.asSharedFlow()

    private fun snapshotOf(state: DrawingUiState): CanvasSnapshot<Bitmap?> =
        CanvasSnapshot(
            layers = state.layers,
            background = state.backgroundBitmap,
            documentSize = state.documentSize
        )

    // Synchronous initial state load so app enters directly onto canvas with zero loading screen
    private val initialUi = prefsRepo.loadUiCustomization()
    private val initialOnboardingVisible = !prefsRepo.loadSeenOnboarding()
    private val initialSound = prefsRepo.loadSoundAndTouchSettings().also {
        soundEngine.settings = it
    }
    private val initialColors = prefsRepo.loadRecentColors()
    private val initialRecentBrushes = prefsRepo.loadRecentBrushes()
    private val initialDocSize = prefsRepo.loadDocumentSize()

    private val _uiState = MutableStateFlow(
        DrawingUiState(
            recentColors = initialColors,
            recentBrushIds = initialRecentBrushes,
            selectedColorArgb = initialColors.firstOrNull() ?: 0xFF111827L,
            uiCustomization = initialUi,
            soundSettings = initialSound,
            documentSize = initialDocSize
        )
    )
    val uiState: StateFlow<DrawingUiState> = _uiState.asStateFlow()

    private var autoSaveJob: Job? = null
    // Serializes autosave writes so a flush and a debounced save can never interleave
    private val saveMutex = Mutex()
    private var restoredSession = false

    init {
        viewModelScope.launch {
            // Built-in presets are data (assets/brushes/catalog.json), loaded off the main thread
            brushRepository.ensureLoaded()
            refreshBrushGeneration()
        }
        restoreAutoSave()
        // Don't greet users who came back to an existing drawing
        _uiState.update {
            it.copy(
                onboardingVisible = initialOnboardingVisible &&
                    !it.hasAnyContent && it.backgroundBitmap == null
            )
        }
    }

    /** Re-opens the one-screen how-to-use sheet (from the customize sheet's Help entry). */
    fun showOnboarding() {
        _uiState.update { it.copy(onboardingVisible = true) }
    }

    fun dismissOnboarding() {
        prefsRepo.markSeenOnboarding()
        _uiState.update { it.copy(onboardingVisible = false) }
    }

    // ---- Projects home screen / on-device library ----

    private val _libraryProjects = MutableStateFlow<List<ProjectMeta>>(emptyList())
    val libraryProjects: StateFlow<List<ProjectMeta>> = _libraryProjects

    fun showHome() {
        refreshLibrary()
        _uiState.update { it.copy(homeVisible = true) }
    }

    fun hideHome() {
        _uiState.update { it.copy(homeVisible = false) }
    }

    fun refreshLibrary() {
        viewModelScope.launch(ioDispatcher) {
            _libraryProjects.value = ProjectStore.listProjects(ProjectStore.projectsDir(getApplication()))
        }
    }

    /** Starts a blank drawing from the home screen (autosave keeps the current one recoverable). */
    fun newDrawingFromHome() {
        clearCanvas()
        hideHome()
    }

    /** Creates a blank document using the size selected in the New Canvas dialog. */
    fun newDrawingFromHome(size: IntSize) {
        if (size.width !in 64..8192 || size.height !in 64..8192) return
        val state = _uiState.value
        if (state.hasAnyContent || state.backgroundBitmap != null) {
            history.push(snapshotOf(state))
        }
        soundEngine.playClear()
        val layerOpacity = state.uiCustomization.layerOpacity.coerceIn(0f, 1f)
        _uiState.update {
            it.copy(
                layers = it.layers.map { layer ->
                    layer.copy(strokes = emptyList(), texts = emptyList(), opacity = layerOpacity)
                },
                activeLayerId = it.layers.lastOrNull()?.id ?: it.activeLayerId,
                activeStroke = null,
                selectedStrokeIds = emptySet(),
                selectionRect = null,
                backgroundBitmap = null,
                documentSize = size,
                zoom = 1f,
                panOffset = Offset.Zero,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        prefsRepo.saveDocumentSize(size.width, size.height)
        hideHome()
        scheduleAutoSave()
    }

    /** Saves the current canvas into the on-device library with a thumbnail. */
    fun saveCurrentToLibrary(name: String, onSaved: (Boolean) -> Unit = {}) {
        viewModelScope.launch(ioDispatcher) {
            val dir = ProjectStore.projectsDir(getApplication())
            val project = toProjectData()
            val thumb = runCatching {
                EvoBitmapRenderer.renderArtworkBitmap(
                    context = getApplication(),
                    width = project.canvasWidth.coerceAtLeast(1),
                    height = project.canvasHeight.coerceAtLeast(1),
                    layers = project.layers,
                    canvasBackgroundArgb = project.canvasBackgroundArgb,
                    canvasPattern = project.canvasPattern,
                    backgroundBitmap = null,
                    backgroundImageAlpha = 1f,
                    includeBackground = true,
                    maxEdgePx = 256
                )
            }.getOrNull()
            val ok = runCatching { ProjectStore.saveProject(dir, name, project, thumbnail = thumb) }.isSuccess
            refreshLibrary()
            onSaved(ok)
        }
    }

    /** Opens a library project, replacing the current canvas. */
    fun openLibraryProject(meta: ProjectMeta, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = withContext(ioDispatcher) {
                ProjectStore.loadProject(ProjectStore.projectsDir(getApplication()), meta.id)
            }
            result.onSuccess { project ->
                importProjectData(project, mergeWithExisting = false)
                hideHome()
                onResult(true)
            }.onFailure {
                onResult(false)
            }
        }
    }

    fun renameLibraryProject(meta: ProjectMeta, newName: String) {
        viewModelScope.launch(ioDispatcher) {
            ProjectStore.renameProject(ProjectStore.projectsDir(getApplication()), meta.id, newName)
            refreshLibrary()
        }
    }

    fun deleteLibraryProject(meta: ProjectMeta) {
        viewModelScope.launch(ioDispatcher) {
            ProjectStore.deleteProject(ProjectStore.projectsDir(getApplication()), meta.id)
            refreshLibrary()
        }
    }

    /** One-shot flag: true when this ViewModel restored a previous session's drawing. */
    fun consumeRestoredSession(): Boolean {
        val r = restoredSession
        restoredSession = false
        return r
    }

    private fun restoreAutoSave() {
        val project = autoSaveRepo.load() ?: return
        val restoredBackground = project.backgroundImageBase64
        _uiState.update { state ->
            val doc = if (project.canvasWidth > 0 && project.canvasHeight > 0) {
                IntSize(project.canvasWidth, project.canvasHeight)
            } else {
                state.documentSize
            }
            // The autosave carries the document size its strokes were drawn on, so the drawing
            // is adopted as-is. Rescaling here used to distort art whenever the preference
            // (which restore reads before the file) disagreed with the saved document.
            // Ids are adopted as-is: BrushStamper seeds every jitter/scatter/texture sample from
            // the stroke id, so re-minting them would repaint brush strokes on every launch
            val layers = project.layers.ifEmpty {
                listOf(Layer(id = layerIdGen.getAndIncrement(), name = "Layer 1"))
            }
            // Only restore canvas background/pattern from autosave — NOT the entire UI customization
            val updatedUi = state.uiCustomization.copy(
                canvasBackgroundArgb = project.canvasBackgroundArgb,
                canvasPattern = project.canvasPattern
            )
            prefsRepo.saveDocumentSize(doc.width, doc.height)
            state.copy(
                documentSize = doc,
                layers = layers,
                activeLayerId = layers.last().id,
                backgroundBitmap = null,
                uiCustomization = updatedUi,
                canUndo = false,
                canRedo = false
            )
        }
        // Decoding the embedded JPEG is the expensive part of restore; keep it off the first frame
        if (restoredBackground != null) {
            viewModelScope.launch {
                val bitmap = withContext(ioDispatcher) {
                    EvoFileManager.decodeBitmapImage(restoredBackground)
                }
                if (bitmap != null) {
                    _uiState.update {
                        // Don't clobber a reference image the user imported before the decode landed
                        if (it.backgroundBitmap == null) it.copy(backgroundBitmap = bitmap) else it
                    }
                }
            }
        }
        restoredSession = _uiState.value.hasAnyContent || restoredBackground != null
        // Restored layers keep their original ids — move the generator past them so
        // addLayer() can never mint a duplicate layer id
        bumpIdGens(_uiState.value.layers)
        refreshBrushGeneration()
    }

    private fun bumpLayerIdGen(layers: List<Layer>) {
        bumpPast(layerIdGen, layers.maxOfOrNull { it.id } ?: 0L)
    }

    /** Moves every id generator past the ids in [layers] so new content cannot collide. */
    private fun bumpIdGens(layers: List<Layer>) {
        bumpLayerIdGen(layers)
        bumpPast(strokeIdGen, layers.flatMap { it.strokes }.maxOfOrNull { it.id } ?: 0L)
        bumpPast(textIdGen, layers.flatMap { it.texts }.maxOfOrNull { it.id } ?: 0L)
    }

    private fun bumpPast(gen: AtomicLong, maxId: Long) {
        while (gen.get() <= maxId) gen.incrementAndGet()
    }

    private fun freshStrokeId(taken: MutableSet<Long>): Long {
        var id = strokeIdGen.getAndIncrement()
        while (!taken.add(id)) id = strokeIdGen.getAndIncrement()
        return id
    }

    private fun freshTextId(taken: MutableSet<Long>): Long {
        var id = textIdGen.getAndIncrement()
        while (!taken.add(id)) id = textIdGen.getAndIncrement()
        return id
    }

    /**
     * Mirrors BrushRegistry.generation into the UI state so the canvas can key its layer bitmap
     * cache on brush definitions: editing a brush, or the built-in catalog arriving after the
     * first frame, must repaint strokes that already exist.
     */
    private fun refreshBrushGeneration() {
        val generation = BrushRegistry.generation
        _uiState.update { if (it.brushGeneration == generation) it else it.copy(brushGeneration = generation) }
    }

    /** Debounced write of the whole session; cancelled and rescheduled on each change. */
    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(AUTO_SAVE_DELAY_MS)
            persistAutoSave()
        }
    }

    /**
     * Writes the drawing right away instead of waiting for the debounce, e.g. when the app
     * leaves the foreground. Best-effort only: the write happens in [viewModelScope], so a
     * process kill can still land before it completes (and onCleared() does not run on process
     * death). It just narrows the window from one debounce interval to one write.
     */
    fun flushAutoSave(): Job {
        autoSaveJob?.cancel()
        return viewModelScope.launch { persistAutoSave() }.also { autoSaveJob = it }
    }

    /**
     * Hardware/system memory pressure (Activity.onTrimMemory at RUNNING_LOW or worse):
     * flush the autosave immediately so nothing is lost, and bump [DrawingUiState.memoryPressureTick]
     * so the canvas drops its cached layer bitmaps (they re-rasterize on demand).
     */
    fun onMemoryPressure() {
        flushAutoSave()
        _uiState.update { it.copy(memoryPressureTick = it.memoryPressureTick + 1) }
    }

    fun updateCanvasSize(size: IntSize) {
        if (size.width > 0 && size.height > 0) {
            _uiState.update { it.copy(canvasSize = size) }
        }
    }

    private val strokeSmoother = StrokeSmoother()

    fun startStroke(point: Offset, pressure: Float = 1f, brushOverride: BrushType? = null) {
        val state = _uiState.value
        strokeSmoother.strength = state.uiCustomization.strokeSmoothing
        strokeSmoother.reset()
        // Stylus eraser tip: draw with the eraser for this stroke only, without
        // changing the user's selected brush