package com.evodraw.app.data

import android.content.Context
import com.evodraw.app.io.EvoBrushJson
import com.evodraw.app.model.brush.BrushRegistry
import com.evodraw.app.model.brush.BrushSpec
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Brush library: the built-in catalog shipped as an asset plus the user's custom brushes on disk.
 *
 * Built-ins are data: `assets/brushes/catalog.json` is parsed at runtime, so presets can be
 * added or tuned without touching code. Custom brushes are one `.evobrush` file each, written
 * through a temp file + rename so a crash mid-write cannot leave a half-written brush that
 * fails to parse on the next launch.
 */
class BrushRepository(private val context: Context) {

    private val _brushes = MutableStateFlow<List<BrushSpec>>(emptyList())

    /** Built-ins followed by the user's brushes, in catalog order. */
    val brushes: StateFlow<List<BrushSpec>> = _brushes.asStateFlow()

    private val mutex = Mutex()

    @Volatile
    private var loaded = false

    private val userDir: File
        get() = File(context.filesDir, USER_DIR).apply { if (!exists()) mkdirs() }

    suspend fun load(): List<BrushSpec> = mutex.withLock {
        val builtIns = withContext(Dispatchers.IO) { readCatalog() }
        val customs = withContext(Dispatchers.IO) { readUserBrushes() }
        BrushRegistry.registerMissing(builtIns)
        BrushRegistry.registerProject(customs)
        val all = builtIns + customs
        _brushes.value = all
        loaded = true
        all
    }

    /** Loads once per process; safe to call from every screen. */
    suspend fun ensureLoaded() {
        if (!loaded) load()
    }

    /** Adds or replaces a custom brush. Built-in ids cannot be overwritten from the UI. */
    suspend fun save(spec: BrushSpec): Result<BrushSpec> = mutex.withLock {
        val clean = spec.sanitized()
        if (clean.id.isBlank()) return@withLock Result.failure(IllegalArgumentException("Brush id is blank"))
        if (clean.id.startsWith(BUILT_IN_PREFIX)) {
            return@withLock Result.failure(IllegalArgumentException("Built-in brushes cannot be overwritten"))
        }
        val existing = _brushes.value.filterNot { it.id.startsWith(BUILT_IN_PREFIX) }
        if (existing.none { it.id == clean.id } && existing.size >= MAX_USER_BRUSHES) {
            return@withLock Result.failure(IllegalStateException("Brush library is full ($MAX_USER_BRUSHES)"))
        }
        val text = EvoBrushJson.encodeDocument(clean)
        if (text.toByteArray().size > MAX_FILE_BYTES) {
            return@withLock Result.failure(IllegalStateException("Brush file is too large"))
        }
        withContext(Dispatchers.IO) { writeAtomically(fileFor(clean.id), text) }
        BrushRegistry.register(clean)
        val next = (_brushes.value.filterNot { it.id == clean.id } + clean).sortedWith(ORDER)
        _brushes.value = next
        Result.success(clean)
    }

    suspend fun delete(id: String): Boolean = mutex.withLock {
        if (id.startsWith(BUILT_IN_PREFIX)) return@withLock false
        val removed = withContext(Dispatchers.IO) { fileFor(id).delete() }
        _brushes.value = _brushes.value.filterNot { it.id == id }
        removed
    }

    fun find(id: String?): BrushSpec? = id?.let { spec -> _brushes.value.firstOrNull { it.id == spec } }

    /** `.evobrush` text for sharing one brush. */
    fun exportDocument(id: String): String? = find(id)?.let { EvoBrushJson.encodeDocument(it) }

    suspend fun importDocument(text: String): Result<BrushSpec> {
        if (text.length > MAX_FILE_BYTES) {
            return Result.failure(IllegalArgumentException("Brush file is too large"))
        }
        val parsed = EvoBrushJson.decodeDocument(text)
            ?: return Result.failure(IllegalArgumentException("Not a readable .evobrush file"))
        // Imports never collide with an existing id, and never land inside the built-in namespace
        // (save() refuses "builtin.*", so an exported preset must be re-identified on the way in)
        val collides = find(parsed.id) != null || parsed.id.startsWith(BUILT_IN_PREFIX)
        val imported = if (collides) {
            parsed.copy(id = "user." + safeFileName(parsed.id).removePrefix("builtin.") + "-" + System.currentTimeMillis())
        } else {
            parsed
        }
        return save(imported)
    }

    private fun fileFor(id: String): File = File(userDir, safeFileName(id) + ".evobrush")

    private fun readCatalog(): List<BrushSpec> = runCatching {
        val text = context.assets.open(CATALOG_ASSET).bufferedReader().use { it.readText() }
        val root = JSONObject(text)
        check(root.optString("format", CATALOG_FORMAT) == CATALOG_FORMAT) { "Unexpected catalog format" }
        EvoBrushJson.decodeArray(root.getJSONArray("brushes"))
    }.getOrDefault(emptyList())

    private fun readUserBrushes(): List<BrushSpec> {
        val files = userDir.listFiles { file -> file.isFile && file.name.endsWith(".evobrush") }
            ?: return emptyList()
        return files.sortedBy { it.name }.mapNotNull { file ->
            runCatching { EvoBrushJson.decodeDocument(file.readText()) }.getOrNull()
        }.sortedWith(ORDER)
    }

    private fun writeAtomically(target: File, text: String) {
        val temp = File(target.parentFile, target.name + ".tmp")
        FileOutputStream(temp).use { out ->
            out.write(text.toByteArray())
            out.flush()
            out.fd.sync()
        }
        if (!temp.renameTo(target)) {
            target.delete()
            check(temp.renameTo(target)) { "Could not replace ${target.name}" }
        }
    }

    private fun safeFileName(id: String): String = id.replace(Regex("[^A-Za-z0-9._-]"), "_")

    companion object {
        const val MAX_USER_BRUSHES = 500
        const val MAX_FILE_BYTES = 1_048_576
        const val BUILT_IN_PREFIX = "builtin."
        private const val USER_DIR = "brushes"
        private const val CATALOG_ASSET = "brushes/catalog.json"
        private const val CATALOG_FORMAT = "evobrush-catalog"
        private val ORDER: Comparator<BrushSpec> = compareBy({ it.category.ordinal }, { it.name })
    }
}
