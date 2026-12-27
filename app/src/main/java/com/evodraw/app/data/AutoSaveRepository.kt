package com.evodraw.app.data

import android.content.Context
import com.evodraw.app.io.EvoFileManager
import com.evodraw.app.io.EvoProjectSerializer
import com.evodraw.app.model.EvoProjectData
import java.io.File

/**
 * Crash-safe session persistence: the current drawing is debounce-saved to an
 * app-internal .evodraw file and restored when the ViewModel is created, so a
 * process death never loses the artwork. Written atomically (tmp + rename).
 */
class AutoSaveRepository(context: Context) {

    private val appContext = context.applicationContext
    private val file = File(appContext.filesDir, FILE_NAME)
    private val tmpFile = File(appContext.filesDir, "$FILE_NAME.tmp")

    fun save(project: EvoProjectData): Result<Unit> = runCatching {
        val json = EvoProjectSerializer.serialize(project)
        tmpFile.writeText(json, Charsets.UTF_8)
        if (file.exists()) file.delete()
        check(tmpFile.renameTo(file)) { "Could not finalize autosave file" }
    }

    fun load(): EvoProjectData? = runCatching {
        if (!file.exists() || file.length() > EvoFileManager.MAX_PROJECT_FILE_BYTES) return null
        val text = file.readText(Charsets.UTF_8)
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
