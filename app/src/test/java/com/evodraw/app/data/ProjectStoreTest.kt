package com.evodraw.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.evodraw.app.io.EvoProjectSerializer
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.DrawStroke
import com.evodraw.app.model.Layer
import com.evodraw.app.model.EvoProjectData
import com.evodraw.app.model.ShapeTool
import com.evodraw.app.model.StrokePoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectStoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var dir: File

    @Before
    fun setUp() {
        dir = tmp.newFolder("projects")
    }

    private fun project(name: String = "demo", strokes: Int = 5) = EvoProjectData(
        version = EvoProjectSerializer.CURRENT_VERSION,
        canvasBackgroundArgb = 0xFFFFFFFFL,
        canvasPattern = com.evodraw.app.model.CanvasPattern.SOLID,
        layers = listOf(
            Layer(
                id = 1L,
                strokes = listOf(
                    DrawStroke(
                        id = 1L,
                        points = (0 until strokes).map { StrokePoint(it * 10f, it * 10f, 1f) },
                        colorArgb = 0xFF0000FFL,
                        strokeWidth = 6f,
                        alpha = 1f,
                        brushType = BrushType.PEN,
                        shapeTool = ShapeTool.FREEHAND
                    )
                )
            )
        ),
        canvasWidth = 1080,
        canvasHeight = 1920
    )

    @Test
    fun saveThenListShowsProjectWithName() {
        val meta = ProjectStore.saveProject(dir, "Sketch A", project())
        val list = ProjectStore.listProjects(dir)
        assertEquals(1, list.size)
        assertEquals("Sketch A", list[0].name)
        assertEquals(meta.id, list[0].id)
        assertTrue(list[0].file.isFile)
    }

    @Test
    fun listIsSortedMostRecentFirst() {
        val a = ProjectStore.saveProject(dir, "A", project(), id = "a")
        val b = ProjectStore.saveProject(dir, "B", project(), id = "b")
        // force distinct mtimes
        a.file.setLastModified(1000)
        b.file.setLastModified(2000)
        val list = ProjectStore.listProjects(dir)
        assertEquals(listOf("b", "a"), list.map { it.id })
    }

    @Test
    fun loadRoundtripsExactProject() {
        val saved = ProjectStore.saveProject(dir, "RT", project(strokes = 42), id = "rt")
        val loaded = ProjectStore.loadProject(dir, saved.id).getOrThrow()
        assertEquals(1080, loaded.canvasWidth)
        assertEquals(1, loaded.layers.size)
        assertEquals(42, loaded.layers[0].strokes.single().points.size)
    }

    @Test
    fun loadMissingProjectFails() {
        assertTrue(ProjectStore.loadProject(dir, "nope").isFailure)
    }

    @Test
    fun renamePersistsNewName() {
        val meta = ProjectStore.saveProject(dir, "Old", project(), id = "r1")
        assertTrue(ProjectStore.renameProject(dir, "r1", "New Name"))
        val list = ProjectStore.listProjects(dir)
        assertEquals("New Name", list.single().name)
        assertFalse(ProjectStore.renameProject(dir, "missing", "x"))
    }

    @Test
    fun deleteRemovesProjectAndSidecars() {
        val meta = ProjectStore.saveProject(dir, "Gone", project(), id = "d1")
        assertTrue(ProjectStore.deleteProject(dir, "d1"))
        assertTrue(ProjectStore.listProjects(dir).isEmpty())
        assertFalse(ProjectStore.deleteProject(dir, "d1"))
        assertNull(meta.thumbnailFile?.takeIf { it.exists() })
    }

    @Test
    fun corruptProjectFileDoesNotBreakListing() {
        ProjectStore.saveProject(dir, "Good", project(), id = "g1")
        File(dir, "bad.evodraw").writeText("{not json")
        File(dir, "bad.name").writeText("Bad")
        val list = ProjectStore.listProjects(dir)
        assertEquals(2, list.size)
        assertTrue(ProjectStore.loadProject(dir, "bad").isFailure)
        assertEquals("Bad", list.first { it.id == "bad" }.name)
    }

    @Test
    fun tmpFilesAreNotListedAsProjects() {
        ProjectStore.saveProject(dir, "Real", project(), id = "r")
        File(dir, "half.evodraw.tmp").writeText("partial")
        assertEquals(1, ProjectStore.listProjects(dir).size)
    }

    @Test
    fun projectsDirLivesUnderAppFiles() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val d = ProjectStore.projectsDir(ctx)
        assertTrue(d.path.contains("projects"))
        assertNotNull(d)
    }
}
