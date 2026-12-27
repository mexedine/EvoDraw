package com.evodraw.app.io

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.evodraw.app.model.EvoProjectData
import java.io.File

/**
 * Crash-safe autosave for the current drawing.
 *
 * The project is stored as `.evodraw` JSON in internal storage. Writes go to a
 * temporary file first and are renamed into place, so a crash in the middle of
 * a save can never corrupt the previous autosave. A corrupt or unsupported
 * autosave is reported as "no autosave" instead of crashing the app.
 *
 * The optional reference (tracing) image is stored next to the project file as
 * a PNG and is only written when the image changes, not on every stroke.
 */
class EvoAutosaveManager(private val directory: File) {

    private val projectFile: File get() = File(directory, PROJECT_FILE_NAME)
    private val projectTempFile: File get() = File(directory, "$PROJECT_FILE_NAME$TEMP_SUFFIX")
    private val backgroundFile: File get() = File(directory, BACKGROUND_FILE_NAME)
    private val backgroundTempFile: File get() = File(directory, "$BACKGROUND_FILE_NAME$TEMP_SUFFIX")

    fun save(project: EvoProjectData) {
        runCatching {
            directory.mkdirs()
            projectTempFile.writeText(EvoProjectSerializer.serialize(project))
            if (!projectTempFile.renameTo(projectFile)) {
                // Some filesystems refuse to rename over an existing file.
                projectFile.delete()
                projectTempFile.renameTo(projectFile)
            }
        }
    }

    fun load(): EvoProjectData? {
        val file = projectFile
        if (!file.exists()) return null
        return runCatching {
            EvoProjectSerializer.deserialize(file.readText()).getOrThrow()
        }.getOrNull()
    }

    fun hasBackgroundBitmap(): Boolean = backgroundFile.exists()

    fun saveBackgroundBitmap(bitmap: Bitmap): Boolean {
        return runCatching {
            directory.mkdirs()
            if (backgroundFile.exists()) backgroundFile.delete()
            backgroundTempFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            backgroundTempFile.renameTo(backgroundFile)
        }.getOrDefault(false)
    }

    fun loadBackgroundBitmap(): Bitmap? {
        if (!backgroundFile.exists()) return null
        return runCatching {
            BitmapFactory.decodeFile(backgroundFile.absolutePath)
        }.getOrNull()
    }

    fun deleteBackgroundBitmap() {
        backgroundFile.delete()
        backgroundTempFile.delete()
    }

    fun clear() {
        projectFile.delete()
        projectTempFile.delete()
        deleteBackgroundBitmap()
    }

    companion object {
        private const val PROJECT_FILE_NAME = "autosave.evodraw"
        private const val BACKGROUND_FILE_NAME = "background.png"
        private const val TEMP_SUFFIX = ".tmp"
    }
}
