package com.evodraw.app.data

import android.app.Application
import com.evodraw.app.io.EvoProjectSerializer
import com.evodraw.app.model.CanvasPattern
import com.evodraw.app.model.EvoProjectData
import com.evodraw.app.model.Layer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import com.evodraw.app.io.EvoFileManager
import com.evodraw.app.model.BlendMode
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.CanvasText
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.StrokePoint

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutoSaveRepositoryTest {

    private lateinit var app: Application
    private lateinit var repo: AutoSaveRepository

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        repo = AutoSaveRepository(app)
        repo.clear()
    }

    private fun project(layerName: String) = EvoProjectData(
        version = EvoProjectSerializer.CURRENT_VERSION,
        canvasBackgroundArgb = 0xFFFFFFFFL,
        canvasPattern = CanvasPattern.SOLID,
        layers = listOf(Layer(id = 1L, name = layerName)),
        canvasWidth = 1080,
        canvasHeight = 1920
    )

    @Test
    fun saveReplacesThePreviousAutosaveAndLeavesNoTempFile() {
        assertTrue(repo.save(project("First")).isSuccess)
        assertTrue(repo.save(project("Second")).isSuccess)

        assertEquals("Second", repo.load()?.layers?.single()?.name)
        assertFalse(File(app.filesDir, "autosave.evodraw.tmp").exists())
    }

    @Test
    fun loadReturnsNullAfterClear() {
        assertTrue(repo.save(project("Only")).isSuccess)
        repo.clear()
        assertNull(repo.load())
    }

    @Test
    fun crashMidWriteNeverCorruptsThePreviousAutosave() {
        assertTrue(repo.save(project("Good")).isSuccess)
        // Simulate a force-kill mid-save: garbage is left in the .tmp file but the
        // atomic move never happened, so the previous autosave must still load
        File(app.filesDir, "autosave.evodraw.tmp").writeBytes(byteArrayOf(0x7F, 0x45, 0x4C, 0x46, 0x00))
        val loaded = repo.load()
        assertEquals("Good", loaded?.layers?.single()?.name)
    }

    @Test
    fun oversizedAutosaveIsRejectedOnLoad() {
        assertTrue(repo.save(project("Good")).isSuccess)
        // a corrupted/oversized autosave (> 10 MB cap) is refused, not crash-looped
        File(app.filesDir, "autosave.evodraw").writeBytes(ByteArray(EvoFileManager.MAX_PROJECT_FILE_BYTES + 1))
        assertNull(repo.load())
    }

    @Test
    fun recoveryRestoresExactStateAcrossLayersBrushesAndBlendModes() {
        val original = EvoProjectData(
            version = EvoProjectSerializer.CURRENT_VERSION,
            canvasBackgroundArgb = 0xFFFDF6E3L,
            canvasPattern = CanvasPattern.DOT_GRID,
            canvasWidth = 1080,
            canvasHeight = 1920,
            layers = listOf(
                Layer(
                    id = 1L, name = "Sketch", opacity = 0.8f, blendMode = BlendMode.MULTIPLY,
                    strokes = listOf(
                        DrawStroke(
                            id = 1L,
                            points = listOf(StrokePoint(10.5f, 20.25f, 0.5f), StrokePoint(45f, 99f)),
                            colorArgb = 0xFFEF4444L, strokeWidth = 18f, alpha = 0.8f,
                            brushType = BrushType.GLOW, shapeTool = ShapeTool.FREEHAND, spraySeed = 42
                        ),
                        DrawStroke(
                            id = 2L,
                            points = listOf(StrokePoint(0f, 0f), StrokePoint(100f, 80f)),
                            colorArgb = 0xFF3B82F6L, strokeWidth = 6f, alpha = 1f,
                            brushType = BrushType.GRADIENT, shapeTool = ShapeTool.RECTANGLE,
                            gradientColorArgb = 0xFFFF0000L
                        ),
                        DrawStroke(
                            id = 3L,
                            points = listOf(StrokePoint(5f, 5f), StrokePoint(6f, 6f), StrokePoint(7f, 5f)),
                            colorArgb = 0xFF10B981L, strokeWidth = 4f, alpha = 1f,
                            brushType = BrushType.PEN, shapeTool = ShapeTool.POLYGON, filled = true
                        )
                    ),
                    texts = listOf(CanvasText(id = 1L, text = "Note", x = 12f, y = 30f, sizePx = 48f, colorArgb = 0xFF111827L, alpha = 0.9f, fontStyle = "SERIF"))
                ),
                Layer(id = 2L, name = "Ink", strokes = listOf(
                    DrawStroke(
                        id = 4L, points = listOf(StrokePoint(1f, 2f), StrokePoint(3f, 4f)),
                        colorArgb = 0xFF111827L, strokeWidth = 2f, alpha = 1f, brushType = BrushType.ERASER
                    )
                ))
            )
        )
        assertTrue(repo.save(original).isSuccess)
        assertEquals(original, repo.load())
    }
}
