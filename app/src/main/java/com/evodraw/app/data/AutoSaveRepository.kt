package com.evodraw.app.data

import android.content.Context
import com.evodraw.app.io.EvoFileManager
import com.evodraw.app.io.EvoProjectSerializer
import com.evodraw.app.model.EvoProjectData
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Session persistence: the current drawing is debounce-saved to an app-internal
 * .evodraw file and restored when the ViewModel is created. Written atomically
 * (tmp + fsync + rename), so a kill mid-write loses the newest edits but never
 * corrupts or removes the previously saved drawing.
 */
class AutoSaveRepository(context: Context) {

    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, FILE_NAME)
    private val tmpFile = File(appContext.filesDir, "$FILE_NAME.tmp")

    fun save(project: EvoProjectData): Result<Unit> = runCatching {
        val json = EvoProjectSerializer.serialize(project)
        // fsync the temp file, then replace atomically: a crash mid-save must never leave the
        // previous autosave deleted or a half-written file in its place
        FileOutputStream(tmpFile).use { out ->
            out.write(json.toByteArray(StandardCharsets.UTF_8))
            out.fd.sync()
        }
        Files.move(
            tmpFile.toPath(),
            file.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE
        )
    }

    fun load(): EvoProjectData? = runCatching {
        if (!file.exists() || file.length() > EvoFileManager.MAX_PROJECT_FILE_BYTES) return null
        val text = file.readText(StandardCharsets.UTF_8)
        EvoProjectSerializer.deserialize(text).getOrThrow()
    }.getOrNull()

    fun clear(): Result<Unit> = runCatching {
        if (file.exists()) file.delete()
        if (tmpFile.exists()) tmpFile.delete()
    }

    companion object {
        private const val FILE_NAME = "autosave.evodraw"
    }
}