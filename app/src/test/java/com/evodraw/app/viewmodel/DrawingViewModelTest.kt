package com.evodraw.app.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.brush.BrushRegistry
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.DrawMode
import com.evodraw.app.model.EvoProjectData
import com.evodraw.app.model.Layer
import com.evodraw.app.model.totalStrokePoints
import com.evodraw.app.model.StrokePoint
import com.evodraw.app.data.AutoSaveRepository
import com.evodraw.app.io.EvoProjectSerializer
import com.evodraw.app.data.PreferencesRepository
import com.evodraw.app.model.SymmetryMode
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DrawingViewModelTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        // Keep tests hermetic: a previous test's debounced autosave must not be
        // restored as this test's starting canvas
        AutoSaveRepository(app).clear()
    }

    private fun newViewModel(ioDispatcher: CoroutineDispatcher? = null) =
        (if (ioDispatcher == null) DrawingViewModel(app) else DrawingViewModel(app, ioDispatcher)).apply {
            // Tests assert exact coordinates — disable input smoothing for them
            updateUiCustomization { it.copy(strokeSmoothing = 0f) }
        }

    @Test
    fun strokeLifecycleUndoRedo() {
        val vm = newViewModel()
        vm.updateCanvasSize(IntSize(1080, 1920))
        vm.startStroke(Offset(10f, 10f))
        vm.appendStrokePoint(Offset(30f, 40f), 30f)
        vm.finishStroke()

        assertEquals(1, vm.uiState.value.strokes.size)
        assertEquals(2, vm.uiState.value.strokes[0].points.size)
        assertTrue(vm.uiState.value.canUndo)
        assertFalse(vm.uiState.value.canRedo)

        vm.undo()
        assertTrue(vm.uiState.value.strokes.isEmpty())
        assertTrue(vm.uiState.value.canRedo)

        vm.redo()
        assertEquals(1, vm.uiState.value.strokes.size)
        assertFalse(vm.uiState.value.canRedo)
    }

    @Test
    fun appendedPointsEmitStateSoStrokePreviewsLive() {
        val vm = newViewModel()
        vm.startStroke(Offset(10f, 10f))
        val before = vm.uiState.value

        vm.appendStrokePoint(Offset(40f, 60f), 50f)
        val after = vm.uiState.value

        // StateFlow conflates equals-equal values; if the old stroke shares its point list with
        // the new one, nothing is emitted mid-stroke and the canvas stays blank until lift-off.
        assertNotEquals(before, after)
        assertEquals(2, after.activeStroke!!.points.size)
        assertEquals(1, before.activeStroke!!.points.size)
    }

    @Test
    fun clearCanvasThenUndoRestoresStrokesAndBackgroundImage() {
        val vm = newViewModel()
        vm.updateCanvasSize(IntSize(1080, 1920))
        vm.setImportedBackgroundBitmap(Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888))
        vm.startStroke(Offset(5f, 5f))
        vm.finishStroke()

        vm.clearCanvas()
        assertTrue(vm.uiState.value.strokes.isEmpty())
        assertNull(vm.uiState.value.backgroundBitmap)

        // Regression: Clear must be fully undoable, including the reference image
        vm.undo()
        assertEquals(1, vm.uiState.value.strokes.size)
        assertNotNull(vm.uiState.value.backgroundBitmap)
    }

    @Test
    fun importProjectRescalesStrokesToCurrentDocumentSize() {
        val vm = newViewModel()
        vm.updateDocumentSize(IntSize(2000, 1000))
        val project = EvoProjectData(
            version = 2,
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID,
            layers = listOf(
                Layer(
                    id = 1L,
                    strokes = listOf(
                        DrawStroke(
                            id = 1L,
                            points = listOf(StrokePoint(100f, 50f)),
                            colorArgb = 0xFF111827L,
                            strokeWidth = 10f,
                            alpha = 1f,
                            brushType = BrushType.PEN
                        )
                    )
                )
            ),
            canvasWidth = 1000,
            canvasHeight = 500
        )
        vm.importProjectData(project, mergeWithExisting = false)

        val s = vm.uiState.value.strokes.single()
        assertEquals(200f, s.points.single().x, 0.01f)
        assertEquals(100f, s.points.single().y, 0.01f)
        assertEquals(2000, vm.uiState.value.documentSize.width)
    }

    @Test
    fun documentSizeChangeRescalesExistingStrokes() {
        val vm = newViewModel()
        vm.updateDocumentSize(IntSize(1080, 1920))
        vm.startStroke(Offset(540f, 960f))
        vm.finishStroke()

        vm.updateDocumentSize(IntSize(2160, 3840))
        val p = vm.uiState.value.strokes.single().points.single()
        assertEquals(1080f, p.x, 0.01f)
        assertEquals(1920f, p.y, 0.01f)
    }

    @Test
    fun layerCrudAndOrdering() {
        val vm = newViewModel()
        assertEquals(1, vm.uiState.value.layers.size)

        vm.addLayer()
        vm.addLayer()
        assertEquals(3, vm.uiState.value.layers.size)
        // New layers become active
        assertEquals(vm.uiState.value.layers.last().id, vm.uiState.value.activeLayerId)

        val topId = vm.uiState.value.layers.last().id
        vm.moveLayer(topId, -1)
        assertEquals(topId, vm.uiState.value.layers[1].id)

        vm.duplicateLayer(topId)
        val dupId = vm.uiState.value.layers[2].id
        assertEquals(4, vm.uiState.value.layers.size)

        vm.setLayerVisible(dupId, false)
        assertEquals(false, vm.uiState.value.layers[2].visible)
        vm.setLayerOpacity(dupId, 0.4f)
        assertEquals(0.4f, vm.uiState.value.layers[2].opacity, 0.001f)

        vm.selectLayer(dupId)
        assertEquals(dupId, vm.uiState.value.activeLayerId)

        // Cannot delete the last remaining layer
        vm.removeLayer(vm.uiState.value.layers[0].id)
        vm.removeLayer(vm.uiState.value.layers[0].id)
        vm.removeLayer(vm.uiState.value.layers[0].id)
        assertEquals(1, vm.uiState.value.layers.size)
    }

    @Test
    fun structuralLayerChangesAreUndoableButVisibilityIsNot() {
        val vm = newViewModel()
        vm.addLayer()
        assertEquals(2, vm.uiState.value.layers.size)
        assertTrue(vm.uiState.value.canUndo)
        vm.undo()
        assertEquals(1, vm.uiState.value.layers.size)

        // Visibility/opacity tweaks must not push history snapshots
        val id = vm.uiState.value.layers[0].id
        val canUndoBefore = vm.uiState.value.canUndo
        vm.setLayerVisible(id, false)
        vm.setLayerOpacity(id, 0.5f)
        assertEquals(canUndoBefore, vm.uiState.value.canUndo)
        assertEquals(false, vm.uiState.value.layers[0].visible)
        assertEquals(0.5f, vm.uiState.value.layers[0].opacity, 0.001f)
    }

    @Test
    fun strokesLandOnTheActiveLayer() {
        val vm = newViewModel()
        vm.addLayer()
        val activeId = vm.uiState.value.activeLayerId
        vm.startStroke(Offset(10f, 10f))
        vm.appendStrokePoint(Offset(50f, 50f), 100f)
        vm.finishStroke()

        val active = vm.uiState.value.layers.first { it.id == activeId }
        assertEquals(1, active.strokes.size)
        val other = vm.uiState.value.layers.first { it.id != activeId }
        assertEquals(0, other.strokes.size)
        assertTrue(vm.uiState.value.hasAnyContent)
    }

    @Test
    fun marqueeSelectMoveDeleteUndo() {
        val vm = newViewModel()
        vm.startStroke(Offset(10f, 10f))
        vm.appendStrokePoint(Offset(100f, 100f), 200f)
        vm.finishStroke()
        vm.startStroke(Offset(500f, 500f))
        vm.appendStrokePoint(Offset(600f, 600f), 200f)
        vm.finishStroke()
        assertEquals(2, vm.uiState.value.allStrokes.size)

        // Marquee around the first stroke only
        vm.beginSelectionDrag(Offset(0f, 0f))
        vm.updateSelectionDrag(Offset(200f, 200f))
        vm.endSelectionDrag(Offset(200f, 200f))
        assertEquals(1, vm.uiState.value.selectedStrokeIds.size)
        val selectedId = vm.uiState.value.selectedStrokeIds.single()

        // Drag starting inside the selection moves it (10, 20)
        vm.beginSelectionDrag(Offset(50f, 50f))
        vm.updateSelectionDrag(Offset(60f, 70f))
        vm.endSelectionDrag(Offset(60f, 70f))
        val moved = vm.uiState.value.allStrokes.first { it.id == selectedId }
        assertEquals(20f, moved.points[0].x, 0.01f)
        assertEquals(30f, moved.points[0].y, 0.01f)
        assertEquals(110f, moved.points[1].x, 0.01f)

        // Delete selection -> one stroke left; undo brings it back
        vm.deleteSelectedStrokes()
        assertEquals(1, vm.uiState.value.allStrokes.size)
        assertTrue(vm.uiState.value.selectedStrokeIds.isEmpty())
        vm.undo()
        assertEquals(2, vm.uiState.value.allStrokes.size)
    }

    @Test
    fun tapSelectsTopmostStrokeAndClearsOnEmptyTap() {
        val vm = newViewModel()
        vm.startStroke(Offset(10f, 10f))
        vm.appendStrokePoint(Offset(100f, 100f), 200f)
        vm.finishStroke()
        vm.setDrawMode(DrawMode.SELECT)
        vm.onSelectTap(Offset(50f, 50f))
        assertEquals(1, vm.uiState.value.selectedStrokeIds.size)
        vm.onSelectTap(Offset(999f, 999f))
        assertTrue(vm.uiState.value.selectedStrokeIds.isEmpty())
    }

    @Test
    fun duplicateSelectedStrokesCopiesAndReselectsCopies() {
        val vm = newViewModel()
        vm.startStroke(Offset(10f, 10f))
        vm.appendStrokePoint(Offset(100f, 100f), 200f)
        vm.finishStroke()
        val originalId = vm.uiState.value.allStrokes.single().id
        vm.setDrawMode(DrawMode.SELECT)
        vm.onSelectTap(Offset(50f, 50f))
        vm.duplicateSelectedStrokes()
        assertEquals(2, vm.uiState.value.allStrokes.size)
        val newIds = vm.uiState.value.selectedStrokeIds
        assertEquals(1, newIds.size)
        assertTrue(originalId !in newIds)
        // duplicate sits right after the original (same layer, z-order preserved)
        assertEquals(newIds.single(), vm.uiState.value.layers[0].strokes[1].id)
        vm.undo()
        assertEquals(1, vm.uiState.value.allStrokes.size)
    }

    @Test
    fun textStampsAddEditRemoveWithHistory() {
        val vm = newViewModel()
        vm.addText(Offset(100f, 200f), "Hello")
        var layer = vm.uiState.value.layers.single()
        assertEquals(1, layer.texts.size)
        assertEquals("Hello", layer.texts[0].text)
        assertEquals(100f, layer.texts[0].x, 0.001f)
        val id = layer.texts[0].id

        // edit
        vm.updateText(id, "World")
        assertEquals("World", vm.uiState.value.layers.single().texts[0].text)

        // find by point
        assertEquals(id, vm.findTextAt(Offset(105f, 210f))?.id)
        assertNull(vm.findTextAt(Offset(900f, 900f)))

        // empty edit removes the stamp
        vm.updateText(id, "   ")
        assertTrue(vm.uiState.value.layers.single().texts.isEmpty())

        // undo restores it
        vm.undo()
        assertEquals(1, vm.uiState.value.layers.single().texts.size)

        vm.removeText(vm.uiState.value.layers.single().texts[0].id)
        assertTrue(vm.uiState.value.layers.single().texts.isEmpty())
    }

    @Test
    fun symmetryModeCommitsMirroredCopies() {
        val vm = newViewModel()
        vm.selectSymmetry(SymmetryMode.MIRROR_H)
        vm.startStroke(Offset(100f, 100f))
        vm.appendStrokePoint(Offset(200f, 200f), 200f)
        vm.finishStroke()
        // default doc 1080x1920 -> centerX 540 -> mirrored x = 1080 - x
        val strokes = vm.uiState.value.layers.single().strokes
        assertEquals(2, strokes.size)
        val xs = strokes.flatMap { st -> st.points.map { it.x } }.sorted()
        assertEquals(listOf(100f, 200f, 880f, 980f), xs)
        // undo removes both copies at once
        vm.undo()
        assertEquals(0, vm.uiState.value.layers.single().strokes.size)
    }

    @Test
    fun autoSaveRoundTripsAcrossViewModelInstances() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val io = StandardTestDispatcher(testScheduler)
            val vm1 = newViewModel(io)
            vm1.updateCanvasSize(IntSize(1080, 1920))
            vm1.startStroke(Offset(10f, 10f))
            vm1.appendStrokePoint(Offset(100f, 200f), 200f)
            vm1.finishStroke()
            advanceUntilIdle() // flush the debounced autosave

            val vm2 = newViewModel(io)
            assertTrue(vm2.consumeRestoredSession())
            assertEquals(1, vm2.uiState.value.strokes.size)
            assertEquals(1080, vm2.uiState.value.documentSize.width)
            assertEquals(1920, vm2.uiState.value.documentSize.height)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun pickColorAtSamplesStrokeAndBackgroundColors() = runTest {
        val vm = newViewModel()
        vm.updateDocumentSize(IntSize(400, 400))
        vm.updateUiCustomization { it.copy(canvasBackgroundArgb = 0xFFFFFFFFL, strokeSmoothing = 0f) }
        vm.selectBrushColor(0xFF112233L)
        vm.updateBrushSize(24f)
        vm.updateBrushAlpha(1f)
        vm.startStroke(Offset(200f, 200f))
        vm.appendStrokePoint(Offset(200f, 200f), 0f)
        vm.finishStroke()

        // Center of the fat dot is pure stroke color
        assertEquals(0xFF112233L, vm.pickColorAt(Offset(200f, 200f)))
        // Far corner is the paper color
        assertEquals(0xFFFFFFFFL, vm.pickColorAt(Offset(10f, 10f)))
    }

    @Test
    fun selectionTransformScalesAndRotatesAroundCenterWithSingleUndo() {
        val vm = newViewModel()
        vm.startStroke(Offset(100f, 100f))
        vm.appendStrokePoint(Offset(200f, 100f), 100f)
        vm.finishStroke()
        val originalWidth = vm.uiState.value.allStrokes.single().strokeWidth

        // Tap-select the stroke in select mode
        vm.setDrawMode(DrawMode.SELECT)
        vm.beginSelectionDrag(Offset(150f, 100f))
        vm.endSelectionDrag(Offset(150f, 100f))
        assertEquals(1, vm.uiState.value.selectedStrokeIds.size)

        // Scale x2 + rotate 90 deg clockwise around the selection center (150, 100)
        vm.beginSelectionTransform()
        vm.applySelectionTransform(2f, 90f)
        vm.applySelectionTransform(2f, 90f) // idempotent: same totals must not compound
        vm.endSelectionTransform()

        val st = vm.uiState.value.allStrokes.single()
        // (100,100) rel (-50,0) -> scale2 (-100,0) -> rot90cw (0,-100) -> (150, 0)
        assertEquals(150f, st.points[0].x, 0.01f)
        assertEquals(0f, st.points[0].y, 0.01f)
        // (200,100) rel (50,0) -> (100,0) -> rot90cw (0,100) -> (150, 200)
        assertEquals(150f, st.points[1].x, 0.01f)
        assertEquals(200f, st.points[1].y, 0.01f)
        assertEquals(originalWidth * 2f, st.strokeWidth, 0.01f)

        // The whole gesture is a single undo step
        vm.undo()
        val restored = vm.uiState.value.allStrokes.single()
        assertEquals(100f, restored.points[0].x, 0.01f)
        assertEquals(100f, restored.points[0].y, 0.01f)
        assertEquals(originalWidth, restored.strokeWidth, 0.01f)
    }

    @Test
    fun appendStrokePointEmitsDistinctStateOnEveryMove() = runTest {
        val vm = newViewModel()
        val activePointCounts = mutableListOf<Int>()
        val job = vm.uiState
            .onEach { activePointCounts.add(it.activeStroke?.points?.size ?: -1) }
            .launchIn(this)
        vm.startStroke(Offset(10f, 10f))
        advanceUntilIdle() // let the collector observe this emission
        vm.appendStrokePoint(Offset(20f, 20f), 10f)
        advanceUntilIdle()
        vm.appendStrokePoint(Offset(30f, 30f), 10f)
        advanceUntilIdle()
        job.cancel()
        // start + each move must emit (in-place list mutation would conflate these
        // and the on-canvas live preview would never redraw during the drag)
        assertEquals(listOf(1, 2, 3), activePointCounts)
    }

    @Test
    fun copyPasteFlipNudgeAndSelectAllWorkOnSelection() {
        val vm = newViewModel()
        vm.startStroke(Offset(100f, 100f))
        vm.appendStrokePoint(Offset(200f, 100f), 100f)
        vm.finishStroke()

        // Select all, copy to JSON, clear selection, paste -> new stroke offset by (24, 24)
        vm.setDrawMode(DrawMode.SELECT)
        vm.selectAllStrokes()
        assertEquals(1, vm.uiState.value.selectedStrokeIds.size)
        val json = vm.serializeSelectionToJson()!!
        vm.clearSelection()
        assertTrue(vm.pasteStrokesFromJson(json))
        assertEquals(2, vm.uiState.value.allStrokes.size)
        // the pasted stroke becomes the selection, offset by (24, 24)
        val pastedId = vm.uiState.value.selectedStrokeIds.single()
        val pastedStroke = vm.uiState.value.allStrokes.single { it.id == pastedId }
        assertEquals(124f, pastedStroke.points[0].x, 0.01f)
        assertEquals(124f, pastedStroke.points[0].y, 0.01f)
        assertEquals(224f, pastedStroke.points[1].x, 0.01f)

        // Flip horizontally around the selection bounds center (x center = 174)
        vm.flipSelectedStrokes(horizontal = true)
        val flipped = vm.uiState.value.allStrokes.single { it.id == pastedId }
        assertEquals(224f, flipped.points[0].x, 0.01f) // 2*174 - 124
        assertEquals(124f, flipped.points[1].x, 0.01f) // 2*174 - 224

        // Nudge by (10, 0)
        vm.nudgeSelectedStrokes(10f, 0f)
        val nudged = vm.uiState.value.allStrokes.single { it.id == pastedId }
        assertEquals(234f, nudged.points[0].x, 0.01f)

        // Bad payload is rejected
        assertFalse(vm.pasteStrokesFromJson("hello"))
        assertEquals(2, vm.uiState.value.allStrokes.size)
    }

    @Test
    fun flushAutoSaveWritesWithoutWaitingForTheDebounce() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val io = StandardTestDispatcher(testScheduler)
            val vm = newViewModel(io)
            vm.startStroke(Offset(10f, 10f))
            vm.appendStrokePoint(Offset(30f, 40f), 30f)
            vm.finishStroke()

            // The debounce (300 ms) has not elapsed; backgrounding the app flushes immediately
            vm.flushAutoSave().join()
            advanceUntilIdle()

            val saved = AutoSaveRepository(app).load()
            assertNotNull(saved)
            assertEquals(1, saved!!.strokes.size)
            assertEquals(2, saved.strokes.single().points.size)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun newStrokesCarryTheSelectedLibraryBrush() {
        val spec = BrushSpec(
            id = "test.engine",
            name = "Engine",
            tip = com.evodraw.app.model.brush.TipSpec(shape = com.evodraw.app.model.brush.TipShape.CIRCLE)
        )
        BrushRegistry.register(spec)
        val vm = newViewModel()

        vm.selectLibraryBrush(spec.id)
        vm.startStroke(Offset(10f, 10f))
        vm.finishStroke()

        assertEquals(spec.id, vm.uiState.value.allStrokes.single().brushId)

        // Back to legacy: new strokes must stop carrying the id
        vm.selectLibraryBrush(null)
        vm.startStroke(Offset(20f, 20f))
        vm.finishStroke()
        assertNull(vm.uiState.value.allStrokes.last().brushId)
        BrushRegistry.clear()
    }

    // ---------- Prerequisite correctness fixes (1.5.0 plan Step 0b) ----------

    @Test
    fun clearCanvasAlsoClearsTextStamps() {
        val vm = newViewModel()
        vm.addText(Offset(40f, 40f), "Caption")

        vm.clearCanvas()

        assertTrue(vm.uiState.value.layers.single().texts.isEmpty())
        vm.undo()
        assertEquals("Clear must be undoable for text too", 1, vm.uiState.value.layers.single().texts.size)
    }

    @Test
    fun clearCanvasRunsWhenOnlyTextIsPresent() {
        val vm = newViewModel()
        vm.addText(Offset(40f, 40f), "Caption")

        // Regression: the guard only counted strokes, so Clear did nothing on a text-only canvas
        assertTrue(vm.uiState.value.hasAnyContent)
        vm.clearCanvas()
        assertTrue(vm.uiState.value.layers.single().texts.isEmpty())
    }

    @Test
    fun duplicateLayerReidentifiesTextStamps() {
        val vm = newViewModel()
        vm.addText(Offset(40f, 40f), "Caption")
        val source = vm.uiState.value.layers.single()

        vm.duplicateLayer(source.id)

        val texts = vm.uiState.value.layers.flatMap { it.texts }
        assertEquals(2, texts.size)
        assertEquals("text ids must be unique across layers", 2, texts.map { it.id }.toSet().size)
    }

    @Test
    fun resizingTheDocumentIsUndoableAndRestoresTheSize() {
        val vm = newViewModel()
        vm.updateDocumentSize(IntSize(1080, 1920))
        vm.startStroke(Offset(100f, 100f))
        vm.appendStrokePoint(Offset(200f, 200f), 20f)
        vm.finishStroke()

        vm.updateDocumentSize(IntSize(2160, 3840))
        assertEquals(2160, vm.uiState.value.documentSize.width)

        vm.undo()

        // The snapshot carries the document size, so the artwork is not left scaled for a
        // canvas the user just undid
        assertEquals(IntSize(1080, 1920), vm.uiState.value.documentSize)
        val point = vm.uiState.value.allStrokes.single().points.first()
        assertEquals(100f, point.x, 0.01f)
        assertEquals(100f, point.y, 0.01f)
    }

    @Test
    fun resizingPreservesPointPressure() {
        val vm = newViewModel()
        vm.updateDocumentSize(IntSize(1080, 1920))
        vm.startStroke(Offset(100f, 100f), pressure = 0.35f)
        vm.appendStrokePoint(Offset(200f, 200f), screenDistancePx = 20f, pressure = 0.4f)
        vm.finishStroke()

        vm.updateDocumentSize(IntSize(2160, 3840))

        val pressures = vm.uiState.value.allStrokes.single().points.map { it.pressure }
        assertEquals(listOf(0.35f, 0.4f), pressures.map { Math.round(it * 100) / 100f })
    }

    @Test
    fun autoSaveRestoreAdoptsTheSavedDocumentSizeInsteadOfRescaling() {
        val savedStroke = DrawStroke(
            id = 5L,
            points = listOf(StrokePoint(100f, 150f), StrokePoint(300f, 400f)),
            colorArgb = 0xFF000000L,
            strokeWidth = 12f,
            alpha = 1f,
            brushType = BrushType.PEN
        )
        AutoSaveRepository(app).save(
            EvoProjectData(
                version = 4,
                canvasBackgroundArgb = 0xFFFFFFFFL,
                canvasPattern = CanvasPattern.SOLID,
                layers = listOf(Layer(id = 9L, strokes = listOf(savedStroke))),
                canvasWidth = 1080,
                canvasHeight = 1920
            )
        )
        // The preference disagrees with the file: restore used to rescale the art to fit it
        PreferencesRepository(app).saveDocumentSize(2160, 3840)

        val vm = newViewModel()

        assertEquals(IntSize(1080, 1920), vm.uiState.value.documentSize)
        val point = vm.uiState.value.allStrokes.single().points.first()
        assertEquals(100f, point.x, 0.01f)
        assertEquals(150f, point.y, 0.01f)
    }

    @Test
    fun undoIsPerStrokeAndLayerOpsNeverWipeStrokeHistory() = runTest {
        val vm = newViewModel()
        vm.updateCanvasSize(IntSize(1080, 1920))
        vm.startStroke(Offset(10f, 10f))
        vm.appendStrokePoint(Offset(50f, 50f), 40f)
        vm.finishStroke()
        assertEquals(1, vm.uiState.value.allStrokes.size)

        // a layer-structure change is its own undo step and must not touch strokes
        vm.addLayer()
        assertEquals(2, vm.uiState.value.layers.size)
        vm.undo()
        assertEquals(1, vm.uiState.value.layers.size)
        assertEquals(1, vm.uiState.value.allStrokes.size)

        // stroke undo is per-stroke
        vm.undo()
        assertEquals(0, vm.uiState.value.allStrokes.size)
        vm.redo()
        assertEquals(1, vm.uiState.value.allStrokes.size)
        // the restored stroke is the same one
        assertEquals(2, vm.uiState.value.allStrokes.single().points.size)
    }

    @Test
    fun restoringAutoSaveKeepsStrokeIdsSoStampSeedsSurvive() {
        val saved = DrawStroke(
            id = 4242L,
            points = listOf(StrokePoint(100f, 150f), StrokePoint(200f, 250f)),
            colorArgb = 0xFF111827L,
            strokeWidth = 8f,
            alpha = 1f,
            brushType = BrushType.PEN
        )
        AutoSaveRepository(app).save(
            EvoProjectData(
                version = EvoProjectSerializer.CURRENT_VERSION,
                canvasBackgroundArgb = 0xFFFFFFFFL,
                canvasPattern = CanvasPattern.SOLID,
                layers = listOf(Layer(id = 7L, strokes = listOf(saved))),
                canvasWidth = 1080,
                canvasHeight = 1920
            )
        ).getOrThrow()

        val vm = newViewModel()

        // BrushStamper seeds jitter/scatter from the stroke id: a re-minted id repaints the art
        assertEquals(4242L, vm.uiState.value.allStrokes.single().id)

        // ...and the generators still have to stay ahead of the restored ids
        vm.startStroke(Offset(10f, 10f))
        vm.finishStroke()
        assertNotEquals(4242L, vm.uiState.value.allStrokes.last().id)
    }

    @Test
    fun importingKeepsFreeStrokeIdsAndOnlyRerollsCollisions() {
        val vm = newViewModel()
        vm.updateDocumentSize(IntSize(1080, 1920))
        vm.startStroke(Offset(10f, 10f))
        vm.finishStroke()
        val takenId = vm.uiState.value.allStrokes.single().id

        fun stroke(id: Long) = DrawStroke(
            id = id,
            points = listOf(StrokePoint(100f, 150f)),
            colorArgb = 0xFF111827L,
            strokeWidth = 8f,
            alpha = 1f,
            brushType = BrushType.PEN
        )
        val project = EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFFFFFFFFL,
            canvasPattern = CanvasPattern.SOLID,
            layers = listOf(Layer(id = 1L, strokes = listOf(stroke(takenId), stroke(9999L)))),
            canvasWidth = 1080,
            canvasHeight = 1920
        )

        vm.importProjectData(project, mergeWithExisting = true)

        val ids = vm.uiState.value.allStrokes.map { it.id }
        assertEquals("imported ids must stay unique", ids.size, ids.toSet().size)
        assertTrue("an unused id must survive import", 9999L in ids)
    }

    @Test
    fun committingAStrokeEnforcesTheDocumentPointBudget() {
        val vm = DrawingViewModel(app, maxDocumentPoints = 40)
        vm.updateCanvasSize(IntSize(1080, 1920))
        vm.updateUiCustomization { it.copy(strokeSmoothing = 0f) }

        repeat(5) { stroke ->
            vm.startStroke(Offset(10f, 10f + stroke * 40f))
            for (point in 1 until 30) {
                vm.appendStrokePoint(Offset(10f + point * 20f, 10f + stroke * 40f), 1f)
            }
            vm.finishStroke()
        }

        val layers = vm.uiState.value.layers
        assertTrue(
            "the 400k budget was never wired up; commit must enforce it",
            totalStrokePoints(layers) <= 40
        )
        assertTrue(vm.uiState.value.allStrokes.isNotEmpty())
    }
}
