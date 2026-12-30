package com.evodraw.app.data

import android.app.Application
import com.evodraw.app.model.brush.BrushCategory
import com.evodraw.app.model.brush.BrushRegistry
import com.evodraw.app.model.brush.BrushSpec
import com.evodraw.app.model.brush.TipShape
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BrushRepositoryTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        File(app.filesDir, "brushes").deleteRecursively()
        BrushRegistry.clear()
    }

    private fun repo() = BrushRepository(app)

    @Test
    fun builtInCatalogLoadsFromAssets() = runBlocking {
        val brushes = repo().load()

        assertTrue("catalog must ship 64+ presets, was ${brushes.size}", brushes.size >= 64)
        assertEquals("ids must be unique", brushes.size, brushes.map { it.id }.toSet().size)
        assertTrue("built-ins must be namespaced", brushes.all { it.id.startsWith("builtin.") })
    }

    @Test
    fun everyCategoryHasAPresetFamily() = runBlocking {
        val brushes = repo().load()

        for (category in BrushCategory.entries) {
            val count = brushes.count { it.category == category }
            assertTrue("category $category has only $count presets", count >= 8)
        }
    }

    @Test
    fun loadedPresetsAreResolvableByRenderers() = runBlocking {
        val first = repo().load().first()

        val resolved = BrushRegistry.find(first.id)

        assertNotNull("the registry must carry every loaded preset", resolved)
        assertEquals(first.id, resolved!!.id)
    }

    @Test
    fun unknownIdsResolveToTheFallbackInsteadOfNull() {
        assertNull(BrushRegistry.find("nope"))
        assertEquals(BrushSpec.PEN_FALLBACK, BrushRegistry.resolve("nope"))
    }

    @Test
    fun userBrushesSurviveARestart() = runBlocking {
        val spec = customSpec("user.mine")
        assertTrue(repo().save(spec).isSuccess)

        // Fresh instance: this is what a relaunch does
        val reloaded = repo().load()

        assertNotNull(reloaded.firstOrNull { it.id == "user.mine" })
    }

    @Test
    fun savingABuiltInIsRefused() = runBlocking {
        val builtIn = repo().load().first()

        val result = repo().save(builtIn.copy(name = "hijacked"))

        assertTrue("built-ins must stay immutable", result.isFailure)
    }

    @Test
    fun deletingAUserBrushRemovesItFromDiskAndTheFlow() = runBlocking {
        val repository = repo()
        repository.load()
        repository.save(customSpec("user.deleteme"))

        assertTrue(repository.delete("user.deleteme"))

        assertNull(repository.find("user.deleteme"))
        assertNull(repo().load().firstOrNull { it.id == "user.deleteme" })
        assertTrue("built-ins cannot be deleted", !repository.delete("builtin.ink.fine"))
    }

    @Test
    fun importRejectsGarbageAndRenamesCollisions() = runBlocking {
        val repository = repo()
        repository.load()

        assertTrue(repository.importDocument("{ not json").isFailure)

        val exported = repository.exportDocument("builtin.ink.fine")
        assertNotNull(exported)
        val imported = repository.importDocument(exported!!)

        assertTrue(imported.isSuccess)
        assertTrue("an imported preset must not overwrite the built-in", imported.getOrNull()!!.id != "builtin.ink.fine")
    }

    private fun customSpec(id: String) = BrushSpec(
        id = id,
        name = "Mine",
        tip = TipShape.ELLIPSE.let { com.evodraw.app.model.brush.TipSpec(shape = it, hardness = 0.5f) }
    )
}
