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
}
