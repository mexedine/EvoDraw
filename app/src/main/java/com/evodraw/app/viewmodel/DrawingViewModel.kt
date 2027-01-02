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
import com.evodraw.app.data.ColorBrand
import com.evodraw.app.data.ColorBrandStore
import com.evodraw.app.model.ImagePalette
import com.evodraw.app.model.ImagePlacement
import com.evodraw.app.model.ImageTransform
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
    val favoriteColors: List<Long> = emptyList(),
    val favoriteBrushIds: List<String> = emptyList(),
    val uiCustomization: UiCustomization = UiCustomization(),
    val soundSettings: SoundAndTouchSettings = SoundAndTouchSettings(),
    val printOptions: PrintOptions = PrintOptions(),
    val backgroundBitmap: Bitmap? = null,
    val backgroundImageAlpha: Float = 0.85f,
    val zoom: Float = 1f,
    val panOffset: Offset = Offset.Zero,
    // Viewport-only rotation: strokes, document pixels, and exported artwork remain unrotated.
    val rotationDegrees: Float = 0f,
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
    val memoryPressureTick: Int = 0,
    // Reference image placement (format v6): move/scale/rotate the imported picture freely
    val referenceTransform: ImageTransform = ImageTransform.IDENTITY,
    // True while fingers grab the reference image instead of drawing on it
    val referenceEditing: Boolean = false,
    // User-saved colour bundles, usable app-wide
    val colorBrands: List<ColorBrand> = emptyList()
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
    private val brandStore = ColorBrandStore.forDirectory(application.filesDir)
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
    private val initialFavoriteColors = prefsRepo.loadFavoriteColors()
    private val initialFavoriteBrushes = prefsRepo.loadFavoriteBrushes()
    private val initialDocSize = prefsRepo.loadDocumentSize()

    private val _uiState = MutableStateFlow(
        DrawingUiState(
            recentColors = initialColors,
            colorBrands = brandStore.list(),
            recentBrushIds = initialRecentBrushes,
            favoriteColors = initialFavoriteColors,
            favoriteBrushIds = initialFavoriteBrushes,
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
    private val encodeLock = Any()
    // JPEG+Base64 of the reference image is expensive and the bitmap is replaced (never mutated)
    // when the user imports a new one, so cache the encoding by identity
    private var cachedBackgroundBitmap: Bitmap? = null
    private var cachedBackgroundBase64: String? = null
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
            val updatedUi = state.uiCustomization.copy(
                canvasBackgroundArgb = project.canvasBackgroundArgb,
                canvasPattern = project.canvasPattern
            )
            prefsRepo.saveUiCustomization(updatedUi)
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
        val effectiveBrush = brushOverride ?: state.selectedBrush
        val stroke = DrawStroke(
            id = strokeIdGen.getAndIncrement(),
            // Immutable buffer: every appended point replaces the list, which is what makes
            // StateFlow emit and the in-progress stroke render in real time
            points = listOf(StrokePoint(point.x, point.y, pressure.coerceIn(0f, 1f))),
            colorArgb = state.selectedColorArgb,
            strokeWidth = state.brushSize,
            alpha = state.brushAlpha,
            brushType = effectiveBrush,
            brushId = state.selectedBrushId,
            shapeTool = state.selectedShapeTool,
            spraySeed = Random.nextInt(),
            gradientColorArgb = if (effectiveBrush == BrushType.GRADIENT) state.gradientColorArgb else null
        )
        val rippleColor = if (effectiveBrush == BrushType.ERASER) {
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
        soundEngine.playStrokeDown(effectiveBrush)
        _uiState.update { it.copy(activeStroke = stroke, touchRipple = ripple) }
    }

    fun appendStrokePoint(point: Offset, screenDistancePx: Float, pressure: Float = 1f) {
        val state = _uiState.value
        val current = state.activeStroke ?: return
        // Pressure response curve is applied at input time, so every renderer
        // (canvas, bitmap, SVG) honors it without knowing about the setting
        val p = applyPressureCurve(pressure, state.uiCustomization.pressureCurveExponent)
        val snap = state.uiCustomization.snapEnabled
        val grid = snapGridPx(state)
        val updatedPoints = if (current.shapeTool == ShapeTool.FREEHAND) {
            val (sx, sy) = strokeSmoother.next(point.x, point.y)
            val (nx, ny) = if (snap) snapToGrid(sx, sy, grid) else sx to sy
            val pts = current.points
            if (pts.size >= MAX_POINTS_PER_STROKE) {
                // Soft cap keeps pathological strokes from growing without bound
                pts
            } else {
                // Always a NEW list (PR #4's live-preview fix and ours agree here): mutating
                // in place would make the new state equal to the old one, StateFlow would
                // conflate it, Compose would skip recomposition, and the live stroke preview
                // would never redraw (the stroke would pop in only on pointer-up). O(n) copy
                // per event is fine against the 20k-point cap.
                pts + StrokePoint(nx, ny, p)
            }
        } else {
            val first = current.points.first()
            val (ex, ey) = if (snap) {
                snapShapeEnd(first.x, first.y, point.x, point.y, grid, 15f)
            } else {
                point.x to point.y
            }
            listOf(first, StrokePoint(ex, ey, p))
        }
        soundEngine.playDrawingMotion(screenDistancePx, current.brushType)
        _uiState.update { it.copy(activeStroke = current.copy(points = updatedPoints)) }
    }

    fun finishStroke() {
        val state = _uiState.value
        val finished = state.activeStroke ?: return
        history.push(snapshotOf(state))
        val committed = finished.copy(points = simplifyPoints(finished).toList())
        // Symmetry: commit the mirrored/rotated copies as real strokes (undo/exports just work)
        val variants = symmetricStrokeVariants(
            committed,
            state.uiCustomization.symmetryMode,
            state.documentSize.width / 2f,
            state.documentSize.height / 2f,
            idAllocator = { strokeIdGen.getAndIncrement() }
        )
        // The pre-stroke snapshot is already on the history stack, so trimming older strokes
        // here stays undoable as the same step
        val nextLayers = state.layers.map { layer ->
            if (layer.id == state.activeLayerId) layer.copy(strokes = layer.strokes + variants) else layer
        }
        val budgeted = enforceDocumentPointBudget(nextLayers, maxDocumentPoints)
        if (budgeted !== nextLayers) {
            _uiEvents.tryEmit(getApplication<Application>().getString(R.string.memory_budget_trimmed))
        }
        _uiState.update {
            it.copy(
                layers = budgeted,
                activeStroke = null,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    private fun simplifyPoints(stroke: DrawStroke): List<StrokePoint> {
        if (stroke.shapeTool != ShapeTool.FREEHAND) return stroke.points
        if (stroke.points.size <= 64) return stroke.points
        return simplifyRdp(stroke.points, epsilon = 1.5f)
    }

    fun cancelActiveStroke() {
        _uiState.update { it.copy(activeStroke = null) }
    }

    fun undo() {
        val state = _uiState.value
        val previous = history.undo(snapshotOf(state)) ?: return
        soundEngine.playUndo()
        _uiState.update {
            it.copy(
                layers = previous.layers,
                activeLayerId = previous.layers.firstOrNull()?.id ?: it.activeLayerId,
                // Restoring the background image too: Clear must be fully undoable
                backgroundBitmap = previous.background,
                documentSize = previous.documentSize ?: it.documentSize,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun redo() {
        val state = _uiState.value
        val next = history.redo(snapshotOf(state)) ?: return
        soundEngine.playRedo()
        _uiState.update {
            it.copy(
                layers = next.layers,
                activeLayerId = next.layers.firstOrNull()?.id ?: it.activeLayerId,
                backgroundBitmap = next.background,
                documentSize = next.documentSize ?: it.documentSize,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun clearCanvas() {
        val state = _uiState.value
        if (!state.hasAnyContent && state.backgroundBitmap == null) return
        soundEngine.playClear()
        // Always push a snapshot — even with no strokes, the background image must be undoable
        history.push(snapshotOf(state))
        _uiState.update {
            it.copy(
                layers = it.layers.map { layer ->
                    layer.copy(strokes = emptyList(), texts = emptyList(), opacity = it.uiCustomization.layerOpacity)
                },
                activeStroke = null,
                activeLayerId = it.layers.lastOrNull()?.id ?: it.activeLayerId,
                selectedStrokeIds = emptySet(),
                backgroundBitmap = null,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    /** Selects a library brush (or null for the legacy brushType path). */
    fun selectLibraryBrush(specId: String?) {
        _uiState.update { it.copy(selectedBrushId = specId) }
    }


    fun addRecentBrush(brushId: String) {
        prefsRepo.addRecentBrush(brushId)
        _uiState.update {
            val current = it.recentBrushIds
            val updated = (listOf(brushId) + current.filter { it != brushId }).take(5)
            it.copy(recentBrushIds = updated)
        }
    }

    fun toggleFavoriteBrush(brushId: String) {
        if (brushId.isBlank()) return
        val updated = _uiState.value.favoriteBrushIds.let { current ->
            if (brushId in current) current - brushId else (current + brushId).takeLast(MAX_FAVORITE_ITEMS)
        }
        prefsRepo.saveFavoriteBrushes(updated)
        _uiState.update { it.copy(favoriteBrushIds = updated) }
    }

    fun toggleFavoriteColor(colorArgb: Long) {
        val updated = _uiState.value.favoriteColors.let { current ->
            if (colorArgb in current) current - colorArgb else (current + colorArgb).takeLast(MAX_FAVORITE_ITEMS)
        }
        prefsRepo.saveFavoriteColors(updated)
        _uiState.update { it.copy(favoriteColors = updated) }
    }

    fun saveCustomBrush(spec: BrushSpec) {
        viewModelScope.launch {
            val result = brushRepository.save(spec)
            refreshBrushGeneration()
            result.onSuccess { _uiEvents.emit("Brush saved") }
                .onFailure { error -> _uiEvents.emit(error.message ?: "Could not save brush") }
        }
    }

    fun deleteCustomBrush(id: String) {
        viewModelScope.launch {
            brushRepository.delete(id)
            refreshBrushGeneration()
            val favorites = _uiState.value.favoriteBrushIds
            if (id in favorites) {
                val updatedFavorites = favorites - id
                prefsRepo.saveFavoriteBrushes(updatedFavorites)
                _uiState.update { it.copy(favoriteBrushIds = updatedFavorites) }
            }
            if (_uiState.value.selectedBrushId == id) selectLibraryBrush(null)
        }
    }

    fun selectBrush(brush: BrushType) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            state.copy(
                selectedBrush = brush,
                lastNonEraserBrush = if (brush != BrushType.ERASER) brush else state.lastNonEraserBrush
            )
        }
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

    fun selectGradientColor(colorArgb: Long) {
        _uiState.update { it.copy(gradientColorArgb = colorArgb) }
    }

    fun selectBrushColor(colorArgb: Long) {
        soundEngine.playTouchPress()
        val currentRecent = _uiState.value.recentColors
        val updatedRecent = (listOf(colorArgb) + currentRecent.filter { it != colorArgb }).take(8)
        prefsRepo.saveRecentColors(updatedRecent)
        _uiState.update {
            val nextBrush = if (it.selectedBrush == BrushType.ERASER) it.lastNonEraserBrush else it.selectedBrush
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
        scheduleAutoSave()
    }

    fun updateCanvasPattern(pattern: CanvasPattern) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            val updated = state.uiCustomization.copy(canvasPattern = pattern)
            prefsRepo.saveUiCustomization(updated)
            state.copy(uiCustomization = updated)
        }
        scheduleAutoSave()
    }

    fun toggleCompactFloatingBars(compact: Boolean) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            val updated = state.uiCustomization.copy(compactFloatingBars = compact)
            prefsRepo.saveUiCustomization(updated)
            state.copy(uiCustomization = updated)
        }
    }

    fun updateUiCustomization(transform: (UiCustomization) -> UiCustomization) {
        _uiState.update { state ->
            val updated = transform(state.uiCustomization)
            prefsRepo.saveUiCustomization(updated)
            state.copy(uiCustomization = updated)
        }
    }

    fun toggleSnap(enabled: Boolean) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            val updated = state.uiCustomization.copy(snapEnabled = enabled)
            prefsRepo.saveUiCustomization(updated)
            state.copy(uiCustomization = updated)
        }
    }

    /** Guide-grid cell in document px: 48 cells across the longer document side. */
    private fun snapGridPx(state: DrawingUiState): Float =
        maxOf(state.documentSize.width, state.documentSize.height) / 48f

    fun selectSymmetry(mode: SymmetryMode) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            val updated = state.uiCustomization.copy(symmetryMode = mode)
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

    // Viewport pan is measured from the view center, so zoom and rotation share one pivot.
    private fun baseScaleOf(state: DrawingUiState): Float = ViewportMath.fitScale(
        state.canvasSize.width, state.canvasSize.height,
        state.documentSize.width, state.documentSize.height
    )

    fun applyTransformGesture(
        zoomDelta: Float, panDelta: Offset, rotationDeltaDegrees: Float, centroid: Offset
    ) {
        _uiState.update { state ->
            val base = baseScaleOf(state)
            val result = ViewportMath.transformAt(
                oldZoom = base * state.zoom,
                panX = state.panOffset.x,
                panY = state.panOffset.y,
                rotationDegrees = state.rotationDegrees,
                zoomDelta = zoomDelta,
                rotationDeltaDegrees = rotationDeltaDegrees,
                panDX = panDelta.x,
                panDY = panDelta.y,
                centroidX = centroid.x,
                centroidY = centroid.y,
                viewCenterX = state.canvasSize.width / 2f,
                viewCenterY = state.canvasSize.height / 2f,
                hasCentroid = centroid != Offset.Unspecified,
                minZoom = base * MIN_ZOOM,
                maxZoom = base * MAX_ZOOM
            )
            state.copy(
                zoom = result.zoom / base,
                panOffset = Offset(result.panX, result.panY),
                rotationDegrees = result.rotationDegrees
            )
        }
    }

    fun zoomByFactor(factor: Float) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            val base = baseScaleOf(state)
            val cx = state.canvasSize.width / 2f
            val cy = state.canvasSize.height / 2f
            val result = ViewportMath.transformAt(
                oldZoom = base * state.zoom,
                panX = state.panOffset.x,
                panY = state.panOffset.y,
                rotationDegrees = state.rotationDegrees,
                zoomDelta = factor,
                rotationDeltaDegrees = 0f,
                panDX = 0f,
                panDY = 0f,
                centroidX = cx,
                centroidY = cy,
                viewCenterX = cx,
                viewCenterY = cy,
                hasCentroid = true,
                minZoom = base * MIN_ZOOM,
                maxZoom = base * MAX_ZOOM
            )
            state.copy(
                zoom = result.zoom / base,
                panOffset = Offset(result.panX, result.panY)
            )
        }
    }

    fun resetViewport() {
        soundEngine.playTouchPress()
        _uiState.update { it.copy(zoom = 1f, panOffset = Offset.Zero, rotationDegrees = 0f) }
    }

    /** Levels the canvas without changing its zoom or pan position. */
    fun resetCanvasRotation() {
        soundEngine.playTouchPress()
        _uiState.update { it.copy(rotationDegrees = 0f) }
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
        history.push(snapshotOf(state))
        // Projects know the document size they were drawn on; rescale so they land
        // correctly on the current document instead of clipping/misaligning
        // Stroke and text ids are kept so imported brush strokes keep their stamp seeds (see
        // BrushStamper.seedAt); only ids already taken by the merged document get re-minted.
        // Layer ids are always fresh because they are the merge key.
        val keptLayers = if (mergeWithExisting) state.layers else emptyList()
        val takenStrokes = keptLayers.flatMap { it.strokes }.mapTo(HashSet()) { it.id }
        val takenTexts = keptLayers.flatMap { it.texts }.mapTo(HashSet()) { it.id }
        val importedLayers = project.layers.map { layer ->
            val strokes = rescaleStrokes(
                layer.strokes,
                project.canvasWidth, project.canvasHeight,
                state.documentSize.width, state.documentSize.height
            ).map { stroke ->
                if (takenStrokes.add(stroke.id)) stroke else stroke.copy(id = freshStrokeId(takenStrokes))
            }
            layer.copy(
                id = layerIdGen.getAndIncrement(),
                strokes = strokes,
                texts = rescaleTexts(
                    layer.texts,
                    project.canvasWidth, project.canvasHeight,
                    state.documentSize.width, state.documentSize.height
                ).map { text ->
                    if (takenTexts.add(text.id)) text else text.copy(id = freshTextId(takenTexts))
                }
            )
        }.ifEmpty { listOf(Layer(id = layerIdGen.getAndIncrement(), name = "Layer 1")) }
        val merged = if (mergeWithExisting) {
            state.layers + importedLayers
        } else {
            importedLayers
        }
        // Opening a huge file must not blow the point budget; the pre-import snapshot is already
        // on the history stack, so any trimming is undoable
        val newLayers = enforceDocumentPointBudget(merged, maxDocumentPoints)
        bumpIdGens(newLayers)
        val updatedUi = if (mergeWithExisting) state.uiCustomization else state.uiCustomization.copy(
            canvasBackgroundArgb = project.canvasBackgroundArgb,
            canvasPattern = project.canvasPattern
        )
        prefsRepo.saveUiCustomization(updatedUi)
        soundEngine.playSuccessChime()
        val bgBitmap = project.backgroundImageBase64?.let { EvoFileManager.decodeBitmapImage(it) }
        _uiState.update {
            it.copy(
                layers = newLayers,
                activeLayerId = newLayers.last().id,
                backgroundBitmap = bgBitmap ?: it.backgroundBitmap,
                referenceTransform = project.imageTransform,
                uiCustomization = updatedUi,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun toProjectData(): EvoProjectData {
        val state = _uiState.value
        return projectDataOf(state, backgroundImageBase64(state.backgroundBitmap))
    }

    private fun projectDataOf(state: DrawingUiState, backgroundImageBase64: String?): EvoProjectData =
        EvoProjectData(
            // Single source of truth for the format version
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = state.uiCustomization.canvasBackgroundArgb,
            canvasPattern = state.uiCustomization.canvasPattern,
            layers = state.layers,
            canvasWidth = state.documentSize.width,
            canvasHeight = state.documentSize.height,
            // Embed the reference image (downscaled) so projects keep it across save/reopen
            backgroundImageBase64 = backgroundImageBase64,
            imageTransform = state.referenceTransform
        )

    /**
     * Snapshot + encode + write, with everything expensive on [ioDispatcher]. The state itself
     * is snapshotted synchronously so the save reflects exactly what was on screen.
     */
    private suspend fun persistAutoSave() {
        val state = _uiState.value
        saveMutex.withLock {
            withContext(ioDispatcher) {
                autoSaveRepo.save(projectDataOf(state, backgroundImageBase64(state.backgroundBitmap)))
            }
        }
    }

    /** Cached JPEG+Base64 of the reference image; re-encodes only when the bitmap changes. */
    private fun backgroundImageBase64(bitmap: Bitmap?): String? {
        if (bitmap == null) return null
        synchronized(encodeLock) {
            if (cachedBackgroundBitmap === bitmap) return cachedBackgroundBase64
        }
        val encoded = EvoFileManager.encodeBitmapImage(bitmap)
        synchronized(encodeLock) {
            cachedBackgroundBitmap = bitmap
            cachedBackgroundBase64 = encoded
        }
        return encoded
    }

    /**
     * Changes the document size (the coordinate space strokes live in) and rescales
     * existing strokes so the drawing keeps its proportions. Persisted + auto-saved.
     */
    fun updateDocumentSize(size: IntSize) {
        if (size.width < 64 || size.height < 64 || size.width > 8192 || size.height > 8192) return
        val state = _uiState.value
        if (size == state.documentSize) return
        // Resizing rescales every stroke, so it must be undoable as one step — which is why the
        // snapshot carries the document size and not just the layers.
        history.push(snapshotOf(state))
        _uiState.update { current ->
            current.copy(
                documentSize = size,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                layers = current.layers.map { layer ->
                    layer.copy(
                        strokes = rescaleStrokes(
                            layer.strokes,
                            current.documentSize.width, current.documentSize.height,
                            size.width, size.height
                        ),
                        texts = rescaleTexts(
                            layer.texts,
                            current.documentSize.width, current.documentSize.height,
                            size.width, size.height
                        )
                    )
                }
            )
        }
        prefsRepo.saveDocumentSize(size.width, size.height)
        scheduleAutoSave()
    }

    private fun rescaleTexts(
        texts: List<CanvasText>,
        fromWidth: Int,
        fromHeight: Int,
        toWidth: Int,
        toHeight: Int
    ): List<CanvasText> {
        if (fromWidth <= 0 || fromHeight <= 0 || toWidth <= 0 || toHeight <= 0) return texts
        val sx = toWidth.toFloat() / fromWidth
        val sy = toHeight.toFloat() / fromHeight
        if (abs(sx - 1f) < 0.01f && abs(sy - 1f) < 0.01f) return texts
        val s = sqrt(sx * sy)
        return texts.map { t ->
            t.copy(
                x = t.x * sx,
                y = t.y * sy,
                sizePx = (t.sizePx * s).coerceIn(8f, 400f)
            )
        }
    }

    private fun rescaleStrokes(
        strokes: List<DrawStroke>,
        fromWidth: Int,
        fromHeight: Int,
        toWidth: Int,
        toHeight: Int
    ): List<DrawStroke> {
        if (fromWidth <= 0 || fromHeight <= 0) return strokes // legacy v1 file: keep as-is
        if (toWidth <= 0 || toHeight <= 0) return strokes
        val sx = toWidth.toFloat() / fromWidth
        val sy = toHeight.toFloat() / fromHeight
        if (abs(sx - 1f) < 0.01f && abs(sy - 1f) < 0.01f) return strokes
        val widthScale = sqrt(sx * sy)
        return strokes.map { stroke ->
            stroke.copy(
                points = stroke.points.map { StrokePoint(it.x * sx, it.y * sy, it.pressure) },
                strokeWidth = (stroke.strokeWidth * widthScale).coerceIn(1f, 200f)
            )
        }
    }

    // ---------- Layers ----------

    fun addLayer() {
        soundEngine.playTouchPress()
        val state = _uiState.value
        history.push(snapshotOf(state))
        val id = layerIdGen.getAndIncrement()
        _uiState.update {
            it.copy(
                layers = it.layers + Layer(
                    id = id,
                    name = "Layer ${it.layers.size + 1}",
                    opacity = it.uiCustomization.layerOpacity.coerceIn(0f, 1f)
                ),
                activeLayerId = id,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun removeLayer(layerId: Long) {
        val state = _uiState.value
        if (state.layers.size <= 1) return
        history.push(snapshotOf(state))
        soundEngine.playTouchPress()
        _uiState.update {
            val remaining = it.layers.filter { layer -> layer.id != layerId }
            it.copy(
                layers = remaining,
                activeLayerId = if (it.activeLayerId == layerId) remaining.first().id else it.activeLayerId,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun duplicateLayer(layerId: Long) {
        val state = _uiState.value
        val index = state.layers.indexOfFirst { it.id == layerId }
        if (index < 0) return
        history.push(snapshotOf(state))
        soundEngine.playTouchPress()
        val newId = layerIdGen.getAndIncrement()
        _uiState.update {
            val original = it.layers[index]
            val copy = original.copy(
                id = newId,
                name = original.name + " copy",
                strokes = original.strokes.map { s -> s.copy(id = strokeIdGen.getAndIncrement()) },
                texts = original.texts.map { t -> t.copy(id = textIdGen.getAndIncrement()) }
            )
            it.copy(
                layers = it.layers.toMutableList().apply { add(index + 1, copy) },
                activeLayerId = newId,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun moveLayer(layerId: Long, delta: Int) {
        val state = _uiState.value
        val index = state.layers.indexOfFirst { it.id == layerId }
        val target = index + delta
        if (index < 0 || target < 0 || target >= state.layers.size) return
        history.push(snapshotOf(state))
        _uiState.update {
            it.copy(
                layers = it.layers.toMutableList().apply { add(target, removeAt(index)) },
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun setLayerVisible(layerId: Long, visible: Boolean) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            state.copy(layers = state.layers.map { if (it.id == layerId) it.copy(visible = visible) else it })
        }
        scheduleAutoSave()
    }

    fun setLayerOpacity(layerId: Long, opacity: Float) {
        val clamped = opacity.coerceIn(0f, 1f)
        _uiState.update { state ->
            val ui = state.uiCustomization.copy(layerOpacity = clamped)
            prefsRepo.saveUiCustomization(ui)
            state.copy(
                uiCustomization = ui,
                layers = state.layers.map { if (it.id == layerId) it.copy(opacity = clamped) else it }
            )
        }
        scheduleAutoSave()
    }

    fun setLayerBlendMode(layerId: Long, mode: BlendMode) {
        soundEngine.playTouchPress()
        _uiState.update { state ->
            state.copy(layers = state.layers.map { if (it.id == layerId) it.copy(blendMode = mode) else it })
        }
        scheduleAutoSave()
    }

    fun selectLayer(layerId: Long) {
        if (_uiState.value.layers.none { it.id == layerId }) return
        soundEngine.playTouchPress()
        _uiState.update { it.copy(activeLayerId = layerId) }
    }

    // ---------- Selection (marquee select, move, delete, duplicate) ----------

    private var selectionDragStart: Offset? = null
    private var movingSelection = false

    fun setDrawMode(mode: DrawMode) {
        if (_uiState.value.drawMode == mode) return
        cancelActiveStroke()
        soundEngine.playTouchPress()
        _uiState.update { it.copy(drawMode = mode, selectedStrokeIds = emptySet(), selectionRect = null) }
    }

    /** Tap in select mode: select the topmost stroke under the point, or clear the selection. */
    fun onSelectTap(at: Offset) {
        val id = strokeAtPoint(_uiState.value.layers, at.x, at.y)
        _uiState.update { it.copy(selectedStrokeIds = if (id != null) setOf(id) else emptySet()) }
    }

    fun beginSelectionDrag(start: Offset) {
        val state = _uiState.value
        // Drag starting inside the current selection moves it (one undo step for the whole move)
        movingSelection = state.hasSelection &&
            state.selectionBounds?.containsPadded(start.x, start.y, 8f) == true
        selectionDragStart = start
        if (movingSelection) {
            history.push(snapshotOf(state))
        } else {
            _uiState.update { it.copy(selectionRect = Bounds(start.x, start.y, start.x, start.y)) }
        }
    }

    fun updateSelectionDrag(current: Offset) {
        val start = selectionDragStart ?: return
        if (movingSelection) {
            val dx = current.x - start.x
            val dy = current.y - start.y
            selectionDragStart = current
            if (dx != 0f || dy != 0f) moveSelectedBy(dx, dy)
        } else {
            _uiState.update { it.copy(selectionRect = rectFromPoints(start.x, start.y, current.x, current.y)) }
        }
    }

    fun endSelectionDrag(end: Offset) {
        val rect = _uiState.value.selectionRect
        selectionDragStart = null
        if (movingSelection) {
            movingSelection = false
            _uiState.update { it.copy(canUndo = history.canUndo, canRedo = history.canRedo) }
            scheduleAutoSave()
            return
        }
        _uiState.update { it.copy(selectionRect = null) }
        if (rect != null && rect.area() > 36f) {
            // Real marquee drag: select everything the rect touches
            _uiState.update { it.copy(selectedStrokeIds = selectStrokeIdsInRect(it.layers, rect)) }
        } else {
            // Barely moved: treat as a tap
            onSelectTap(end)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedStrokeIds = emptySet()) }
    }

    // ---------- Selection transform (corner scale handles + rotate handle) ----------
    // The gesture reports TOTAL scale/rotation since it began, so we always recompute
    // from the strokes captured at gesture start — updates stay idempotent.
    private var transformBase: Map<Long, DrawStroke>? = null
    private var transformCenter: Offset? = null

    /** Begins a scale/rotate gesture on the current selection (one undo step overall). */
    fun beginSelectionTransform() {
        val state = _uiState.value
        val bounds = state.selectionBounds ?: return
        if (state.selectedStrokeIds.isEmpty()) return
        transformCenter = Offset((bounds.minX + bounds.maxX) / 2f, (bounds.minY + bounds.maxY) / 2f)
        transformBase = state.layers
            .flatMap { it.strokes }
            .filter { it.id in state.selectedStrokeIds }
            .associateBy { it.id }
        history.push(snapshotOf(state))
    }

    /** Applies [scale] and [rotationDeg] (degrees, clockwise) around the selection center. */
    fun applySelectionTransform(scale: Float, rotationDeg: Float) {
        val base = transformBase ?: return
        val center = transformCenter ?: return
        val s = scale.coerceIn(0.05f, 20f)
        val rot = Math.toRadians(rotationDeg.toDouble()).toFloat()
        _uiState.update { state ->
            state.copy(
                layers = state.layers.map { layer ->
                    layer.copy(strokes = layer.strokes.map { st ->
                        base[st.id]?.let { transformStroke(it, center.x, center.y, s, rot) } ?: st
                    })
                }
            )
        }
    }

    /** Commits the transform gesture: updates undo/redo flags and autosaves. */
    fun endSelectionTransform() {
        if (transformBase == null) return
        transformBase = null
        transformCenter = null
        soundEngine.playTouchPress()
        _uiState.update { it.copy(canUndo = history.canUndo, canRedo = history.canRedo) }
        scheduleAutoSave()
    }

    private fun moveSelectedBy(dx: Float, dy: Float) {
        val selected = _uiState.value.selectedStrokeIds
        if (selected.isEmpty()) return
        _uiState.update { state ->
            state.copy(
                layers = state.layers.map { layer ->
                    layer.copy(strokes = layer.strokes.map { st ->
                        if (st.id in selected) translateStroke(st, dx, dy) else st
                    })
                }
            )
        }
    }

    /**
     * Samples the rendered canvas color at [point] (document coordinates), including
     * paper, pattern and reference image. Runs off the main thread; returns an
     * opaque ARGB color, or null when the point is fully transparent.
     */
    suspend fun pickColorAt(point: Offset): Long? = withContext(Dispatchers.Default) {
        val state = _uiState.value
        val docW = state.documentSize.width
        val docH = state.documentSize.height
        val bmp = EvoBitmapRenderer.renderArtworkBitmap(
            context = getApplication(),
            width = docW, height = docH,
            layers = state.layers,
            canvasBackgroundArgb = state.uiCustomization.canvasBackgroundArgb,
            canvasPattern = state.uiCustomization.canvasPattern,
            backgroundBitmap = state.backgroundBitmap,
            backgroundImageAlpha = state.backgroundImageAlpha,
            imageTransform = state.referenceTransform,
            includeBackground = true,
            maxEdgePx = maxOf(docW, docH),
            guideSpacingPx = state.uiCustomization.guideSpacingPx
        )
        // renderArtworkBitmap may downscale to maxEdgePx; map the point into bitmap space
        val safeW = docW.coerceAtLeast(320)
        val safeH = docH.coerceAtLeast(320)
        val maxEdge = maxOf(docW, docH)
        val scale = if (maxOf(safeW, safeH) > maxEdge) maxEdge.toFloat() / maxOf(safeW, safeH) else 1f
        val x = (point.x * scale).toInt().coerceIn(0, bmp.width - 1)
        val y = (point.y * scale).toInt().coerceIn(0, bmp.height - 1)
        val px = bmp.getPixel(x, y)
        bmp.recycle()
        if (px == 0) null else 0xFF000000L or (px.toLong() and 0xFFFFFFL)
    }

    /** JSON of the current selection (null when nothing is selected) — used for the clipboard. */
    fun serializeSelectionToJson(): String? {
        val state = _uiState.value
        if (state.selectedStrokeIds.isEmpty()) return null
        return EvoProjectSerializer.serializeStrokesToJson(
            state.allStrokes.filter { it.id in state.selectedStrokeIds }
        )
    }

    /**
     * Pastes strokes from a clipboard JSON payload onto the active layer, offset by
     * [offset] so pastes don't land exactly on top of the original. Returns false when
     * the payload isn't valid EvoDraw data. The pasted strokes become the selection.
     */
    fun pasteStrokesFromJson(json: String, offset: Offset = Offset(24f, 24f)): Boolean {
        val parsed = EvoProjectSerializer.parseStrokesFromJson(json).getOrNull() ?: return false
        if (parsed.isEmpty()) return false
        history.push(snapshotOf(_uiState.value))
        soundEngine.playTouchPress()
        val newIds = mutableSetOf<Long>()
        _uiState.update { state ->
            val active = state.layers.firstOrNull { it.id == state.activeLayerId }
                ?: state.layers.lastOrNull()
                ?: return@update state
            val pasted = parsed.map { st ->
                val id = strokeIdGen.getAndIncrement()
                newIds.add(id)
                translateStroke(st, offset.x, offset.y).copy(id = id)
            }
            state.copy(
                layers = state.layers.map { layer ->
                    if (layer.id == active.id) layer.copy(strokes = layer.strokes + pasted) else layer
                },
                selectedStrokeIds = newIds,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
        return true
    }

    /** Mirrors the selection horizontally or vertically around its bounds center (one undo step). */
    fun flipSelectedStrokes(horizontal: Boolean) {
        val state = _uiState.value
        val bounds = state.selectionBounds
        if (state.selectedStrokeIds.isEmpty() || bounds == null) return
        history.push(snapshotOf(state))
        val cx = (bounds.minX + bounds.maxX) / 2f
        val cy = (bounds.minY + bounds.maxY) / 2f
        val selected = state.selectedStrokeIds
        _uiState.update { st ->
            st.copy(
                layers = st.layers.map { layer ->
                    layer.copy(
                        strokes = layer.strokes.map { s ->
                            if (s.id in selected) {
                                val pts = if (horizontal) {
                                    s.points.map { it.copy(x = 2f * cx - it.x) }
                                } else {
                                    s.points.map { it.copy(y = 2f * cy - it.y) }
                                }
                                s.copy(points = pts)
                            } else s
                        },
                        texts = layer.texts.map { t ->
                            if (horizontal) t.copy(x = 2f * cx - t.x)
                            else t.copy(y = 2f * cy - t.y)
                        }
                    )
                },
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        soundEngine.playTouchPress()
        scheduleAutoSave()
    }

    /** Nudges the selection by (dx, dy) — arrow keys; bursts coalesce into one undo step. */
    private var lastNudgeMs = 0L
    fun nudgeSelectedStrokes(dx: Float, dy: Float) {
        if (!_uiState.value.hasSelection) return
        val now = System.currentTimeMillis()
        if (now - lastNudgeMs > 800L) history.push(snapshotOf(_uiState.value))
        lastNudgeMs = now
        moveSelectedBy(dx, dy)
        _uiState.update { it.copy(canUndo = history.canUndo, canRedo = history.canRedo) }
        scheduleAutoSave()
    }

    /** Selects every stroke on every layer (Ctrl+A). */
    fun selectAllStrokes() {
        val ids = _uiState.value.allStrokes.map { it.id }.toSet()
        if (ids.isEmpty()) return
        soundEngine.playTouchPress()
        _uiState.update { it.copy(selectedStrokeIds = ids) }
    }

    fun deleteSelectedStrokes() {
        val state = _uiState.value
        if (!state.hasSelection) return
        history.push(snapshotOf(state))
        soundEngine.playTouchPress()
        val selected = state.selectedStrokeIds
        _uiState.update {
            it.copy(
                layers = it.layers.map { layer ->
                    layer.copy(strokes = layer.strokes.filter { s -> s.id !in selected })
                },
                selectedStrokeIds = emptySet(),
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun duplicateSelectedStrokes() {
        val state = _uiState.value
        if (!state.hasSelection) return
        history.push(snapshotOf(state))
        soundEngine.playTouchPress()
        val selected = state.selectedStrokeIds
        _uiState.update { cur ->
            val newIds = mutableSetOf<Long>()
            val layers = cur.layers.map { layer ->
                val out = ArrayList<DrawStroke>(layer.strokes.size + selected.size)
                for (st in layer.strokes) {
                    out.add(st)
                    if (st.id in selected) {
                        val copy = st.copy(id = strokeIdGen.getAndIncrement())
                        newIds.add(copy.id)
                        out.add(copy) // copy sits right above the original in z-order
                    }
                }
                layer.copy(strokes = out)
            }
            cur.copy(
                layers = layers,
                selectedStrokeIds = newIds,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    // ---------- Flood fill (paint bucket) ----------

    private var fillRasterEdge = 480

    /**
     * Tap in fill mode: rasterize the canvas, flood-fill from the tap point, trace the
     * filled region's boundary and commit it as a filled polygon stroke on the active layer.
     * Heavy work runs off the main thread.
     */
    fun onFillTap(at: Offset) {
        viewModelScope.launch(Dispatchers.Default) {
            val state = _uiState.value
            val docW = state.documentSize.width
            val docH = state.documentSize.height
            val scale = minOf(1f, fillRasterEdge / maxOf(docW, docH).toFloat())
            val w = maxOf(8, (docW * scale).roundToInt())
            val h = maxOf(8, (docH * scale).roundToInt())
            val bmp = EvoBitmapRenderer.renderArtworkBitmap(
                context = getApplication(),
                width = w,
                height = h,
                layers = state.layers,
                canvasBackgroundArgb = state.uiCustomization.canvasBackgroundArgb,
                canvasPattern = state.uiCustomization.canvasPattern,
                backgroundBitmap = null,
                backgroundImageAlpha = 1f,
                includeBackground = true,
                maxEdgePx = maxOf(w, h),
                guideSpacingPx = state.uiCustomization.guideSpacingPx
            )
            val pixels = IntArray(w * h)
            bmp.getPixels(pixels, 0, w, 0, 0, w, h)
            bmp.recycle()

            val sx = (at.x * scale).roundToInt().coerceIn(0, w - 1)
            val sy = (at.y * scale).roundToInt().coerceIn(0, h - 1)
            val fillColor = state.selectedColorArgb.toInt()
            val mask = FloodFill.floodFillMask(pixels, w, h, sx, sy, fillColor, tolerance = 48f)
            if (mask.count { it } < 4) {
                withContext(Dispatchers.Main) {
                    _uiEvents.tryEmit(getApplication<Application>().getString(R.string.nothing_to_fill))
                }
                return@launch
            }
            val loop = FloodFill.outerBoundary(mask, w, h) ?: return@launch
            // Crack corners -> document coordinates; drop the duplicated closing point
            val invScaleX = docW / w.toFloat()
            val invScaleY = docH / h.toFloat()
            var pts = loop.dropLast(1).map { StrokePoint(it.first * invScaleX, it.second * invScaleY) }
            if (pts.size < 3) return@launch
            // Simplify the closed loop (RDP on loop + first point appended, then drop it again)
            val closed = pts + pts.first()
            pts = simplifyRdp(closed, epsilon = 1.5f * maxOf(invScaleX, invScaleY)).dropLast(1)
            if (pts.size < 3) return@launch

            withContext(Dispatchers.Main) {
                val cur = _uiState.value
                history.push(snapshotOf(cur))
                val stroke = DrawStroke(
                    id = strokeIdGen.getAndIncrement(),
                    points = pts,
                    colorArgb = cur.selectedColorArgb,
                    strokeWidth = 1f,
                    alpha = cur.brushAlpha,
                    brushType = BrushType.PEN,
                    shapeTool = ShapeTool.FREEHAND,
                    spraySeed = 0,
                    filled = true
                )
                _uiState.update {
                    it.copy(
                        layers = it.layers.map { layer ->
                            if (layer.id == it.activeLayerId) layer.copy(strokes = layer.strokes + stroke) else layer
                        },
                        canUndo = history.canUndo,
                        canRedo = history.canRedo
                    )
                }
                soundEngine.playTouchPress()
                scheduleAutoSave()
            }
        }
    }

    // ---------- Text stamps ----------

    /** Topmost text stamp under a point (searches top layers first), or null. */
    fun findTextAt(at: Offset): CanvasText? {
        for (layer in _uiState.value.layers.asReversed()) {
            if (!layer.visible) continue
            textAtPoint(layer.texts, at.x, at.y)?.let { return it }
        }
        return null
    }

    fun addText(at: Offset, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val state = _uiState.value
        history.push(snapshotOf(state))
        soundEngine.playTouchPress()
        val stamp = CanvasText(
            id = textIdGen.getAndIncrement(),
            text = trimmed,
            x = at.x,
            y = at.y,
            sizePx = (state.brushSize * 4f).coerceIn(16f, 200f),
            colorArgb = state.selectedColorArgb,
            alpha = state.brushAlpha,
            fontStyle = state.uiCustomization.fontOption.name
        )
        _uiState.update {
            it.copy(
                layers = it.layers.map { layer ->
                    if (layer.id == it.activeLayerId) layer.copy(texts = layer.texts + stamp) else layer
                },
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun updateText(id: Long, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            removeText(id)
            return
        }
        val state = _uiState.value
        if (state.layers.none { l -> l.texts.any { it.id == id } }) return
        history.push(snapshotOf(state))
        _uiState.update {
            it.copy(
                layers = it.layers.map { layer ->
                    layer.copy(texts = layer.texts.map { t -> if (t.id == id) t.copy(text = trimmed) else t })
                },
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun removeText(id: Long) {
        val state = _uiState.value
        if (state.layers.none { l -> l.texts.any { it.id == id } }) return
        history.push(snapshotOf(state))
        soundEngine.playTouchPress()
        _uiState.update {
            it.copy(
                layers = it.layers.map { layer ->
                    layer.copy(texts = layer.texts.filter { t -> t.id != id })
                },
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    // ---------- External intents (share image into EvoDraw, open .evodraw files) ----------

    fun handleExternalIntent(intent: Intent) {
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri: Uri? = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?: intent.data
                if (uri != null && intent.type?.startsWith("image/") == true) {
                    viewModelScope.launch(Dispatchers.IO) {
                        val result = EvoFileManager.loadDownsampledBitmap(getApplication(), uri)
                        withContext(Dispatchers.Main) {
                            result.onSuccess { bmp ->
                                setImportedBackgroundBitmap(bmp)
                                _uiEvents.tryEmit(getApplication<Application>().getString(R.string.image_opened_as_reference))
                            }.onFailure {
                                _uiEvents.tryEmit(getApplication<Application>().getString(R.string.could_not_open_file, it.message ?: ""))
                            }
                        }
                    }
                }
            }
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                viewModelScope.launch(Dispatchers.IO) {
                    val result = EvoFileManager.readProjectFromUri(getApplication(), uri)
                    withContext(Dispatchers.Main) {
                        result.onSuccess { project ->
                            importProjectData(project, mergeWithExisting = false)
                            _uiEvents.tryEmit(getApplication<Application>().getString(R.string.project_opened, project.strokes.size))
                        }.onFailure {
                            _uiEvents.tryEmit(getApplication<Application>().getString(R.string.could_not_open_file, it.message ?: ""))
                        }
                    }
                }
            }
        }
    }

    override fun onCleared() {
        // Covers ViewModel teardown (back navigation, activity finishing). Not a safety net for
        // process death: Android does not call onCleared() when it kills the process.
        autoSaveJob?.cancel()
        runCatching { autoSaveRepo.save(toProjectData()) }
        soundEngine.release()
        super.onCleared()
    }

    // ---- Reference image placement (v6) ----

    fun setReferenceEditing(enabled: Boolean) {
        _uiState.update { it.copy(referenceEditing = enabled && it.backgroundBitmap != null) }
    }

    fun setReferenceTransform(transform: ImageTransform) {
        _uiState.update { it.copy(referenceTransform = transform.sanitized()) }
        scheduleAutoSave()
    }

    fun moveReferenceBy(dx: Float, dy: Float) {
        _uiState.update { it.copy(referenceTransform = it.referenceTransform.translated(dx, dy)) }
        scheduleAutoSave()
    }

    fun scaleReferenceBy(factor: Float) {
        _uiState.update { it.copy(referenceTransform = it.referenceTransform.scaledBy(factor)) }
        scheduleAutoSave()
    }

    fun rotateReferenceBy(deltaDeg: Float) {
        _uiState.update { it.copy(referenceTransform = it.referenceTransform.rotatedBy(deltaDeg)) }
        scheduleAutoSave()
    }

    fun resetReferenceTransform() {
        _uiState.update { it.copy(referenceTransform = ImageTransform.IDENTITY) }
        scheduleAutoSave()
    }

    /** Ink colour under a document-space point of the reference image, or null when nothing is there. */
    fun colorFromReferenceAt(docX: Float, docY: Float): Long? {
        val state = _uiState.value
        val bitmap = state.backgroundBitmap ?: return null
        if (bitmap.isRecycled) return null
        val placement = ImagePlacement.placement(
            state.documentSize.width.toFloat(),
            state.documentSize.height.toFloat(),
            bitmap.width,
            bitmap.height,
            state.referenceTransform
        ) ?: return null
        if (placement.width <= 0f || placement.height <= 0f) return null
        val (rx, ry) = ViewportMath.unrotateAround(
            docX, docY, placement.centerX, placement.centerY, placement.rotationDeg
        )
        val u = (rx - placement.left) / placement.width
        val v = (ry - placement.top) / placement.height
        if (u < 0f || u > 1f || v < 0f || v > 1f) return null
        val px = (u * (bitmap.width - 1)).roundToInt().coerceIn(0, bitmap.width - 1)
        val py = (v * (bitmap.height - 1)).roundToInt().coerceIn(0, bitmap.height - 1)
        val argb = bitmap.getPixel(px, py)
        val alpha = (argb ushr 24) and 0xFF
        return if (alpha < 8) null else argb.toLong() and 0xFFFFFFFFL
    }

    // ---- Canvas angle (view-only paper tilt) ----
    // Unified with the live viewport rotation: two-finger gestures, tilt presets, the
    // angle chip and resetCanvasRotation all read/write the single `rotationDegrees`
    // state, so presets and gestures can never drift apart again.

    fun setCanvasAngle(degrees: Float) {
        _uiState.update { it.copy(rotationDegrees = ViewportMath.normalizeRotation(degrees)) }
    }

    fun rotateCanvasBy(deltaDegrees: Float) {
        setCanvasAngle(_uiState.value.rotationDegrees + deltaDegrees)
    }

    fun resetCanvasAngle() = setCanvasAngle(0f)

    // ---- Layers: identity and destructive edits ----

    fun renameLayer(id: Long, name: String) {
        val trimmed = name.trim().take(MAX_LAYER_NAME)
        if (trimmed.isEmpty()) return
        val state = _uiState.value
        val layer = state.layers.firstOrNull { it.id == id } ?: return
        if (layer.name == trimmed) return
        history.push(snapshotOf(state))
        _uiState.update {
            it.copy(
                layers = it.layers.map { l -> if (l.id == id) l.copy(name = trimmed) else l },
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun mergeLayerDown(id: Long) {
        val state = _uiState.value
        val index = state.layers.indexOfFirst { it.id == id }
        if (index <= 0) return
        history.push(snapshotOf(state))
        val upper = state.layers[index]
        val lower = state.layers[index - 1]
        val merged = lower.copy(
            strokes = lower.strokes + upper.strokes,
            texts = lower.texts + upper.texts
        )
        val layers = state.layers.toMutableList().apply {
            removeAt(index)
            this[index - 1] = merged
        }
        _uiState.update {
            it.copy(
                layers = layers,
                activeLayerId = merged.id,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    fun clearLayer(id: Long) {
        val state = _uiState.value
        val layer = state.layers.firstOrNull { it.id == id } ?: return
        if (layer.strokes.isEmpty() && layer.texts.isEmpty()) return
        history.push(snapshotOf(state))
        val clearedIds = layer.strokes.mapTo(mutableSetOf()) { it.id }
        _uiState.update {
            it.copy(
                layers = it.layers.map { l ->
                    if (l.id == id) l.copy(strokes = emptyList(), texts = emptyList()) else l
                },
                selectedStrokeIds = it.selectedStrokeIds - clearedIds,
                canUndo = history.canUndo,
                canRedo = history.canRedo
            )
        }
        scheduleAutoSave()
    }

    // ---- Colour brands (user palettes) ----

    fun refreshColorBrands() {
        _uiState.update { it.copy(colorBrands = brandStore.list()) }
    }

    fun saveColorBrand(name: String, colors: List<Long>): ColorBrand? {
        val clean = colors.map { it and 0xFFFFFFFFL }.distinct()
        if (clean.isEmpty()) return null
        val brand = brandStore.save(
            ColorBrand(
                id = ColorBrand.newId(),
                name = name,
                colors = clean,
                createdMs = System.currentTimeMillis()
            )
        )
        refreshColorBrands()
        return brand
    }

    fun deleteColorBrand(id: String) {
        brandStore.delete(id)
        refreshColorBrands()
    }

    /** Saves a brand lifted from the reference image's palette. */
    fun saveBrandFromReference(name: String, maxColors: Int = 8, onSaved: (ColorBrand?) -> Unit = {}) {
        val bitmap = _uiState.value.backgroundBitmap
        if (bitmap == null || bitmap.isRecycled) {
            onSaved(null)
            return
        }
        viewModelScope.launch {
            val colors = withContext(ioDispatcher) { sampleReferencePalette(bitmap, maxColors) }
            onSaved(if (colors.isEmpty()) null else saveColorBrand(name, colors))
        }
    }

    private fun sampleReferencePalette(bitmap: Bitmap, maxColors: Int): List<Long> {
        val maxEdge = 160
        val factor = minOf(1f, maxEdge / maxOf(bitmap.width, bitmap.height).toFloat())
        val w = maxOf(1, (bitmap.width * factor).roundToInt())
        val h = maxOf(1, (bitmap.height * factor).roundToInt())
        val small = if (w == bitmap.width && h == bitmap.height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, w, h, true)
        }
        val pixels = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)
        if (small !== bitmap) small.recycle()
        return ImagePalette.extract(pixels, maxColors)
    }

    /** Loads a saved palette as the recent swatches and selects its first colour. */
    fun applyColorPalette(colors: List<Long>) {
        if (colors.isEmpty()) return
        val merged = (colors + _uiState.value.recentColors).distinct().take(MAX_RECENT_COLORS)
        prefsRepo.saveRecentColors(merged)
        _uiState.update { it.copy(recentColors = merged, selectedColorArgb = colors.first()) }
        scheduleAutoSave()
    }

    companion object {
        private const val MAX_FAVORITE_ITEMS = 24
        private const val MAX_HISTORY = 60
        private const val MAX_LAYER_NAME = 40
        private const val MAX_RECENT_COLORS = 8
        private const val MAX_POINTS_PER_STROKE = 20_000
        private const val AUTO_SAVE_DELAY_MS = 300L
        const val MIN_ZOOM = 0.4f
        const val MAX_ZOOM = 6.0f
    }
}
