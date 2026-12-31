package com.evodraw.app.data

import android.content.Context
import android.graphics.Bitmap
import com.evodraw.app.io.EvoFileManager
import com.evodraw.app.io.EvoProjectSerializer
import com.evodraw.app.model.EvoProjectData
import java.io.File

/** A saved project in the on-device library (app-private [projectsDir]). */
data class ProjectMeta(
    val id: String,
    val name: String,
    val modifiedTimeMs: Long,
    val file: File,
    val thumbnailFile: File?
)

/**
 * On-device project library: each project is `<id>.evodraw` (the standard project file, so it
 * stays shareable/openable via SAF too) plus a `<id>.name` sidecar for the display name and a
 * `<id>.thumb.png` preview. All writes go through tmp-file + rename so a crash mid-save can never
 * corrupt an existing project (same policy as the autosave).
 */
object ProjectStore {
    const val DIR_NAME = "projects"
    private const val EXT = ".evodraw"
    private const val THUMB_EXT = ".thumb.png"
    private const val NAME_EXT = ".name"
    private const val TMP_EXT = ".tmp"

    fun projectsDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply { mkdirs() }

    private fun projectFile(dir: File, id: String) = File(dir, id + EXT)
    private fun thumbFile(dir: File, id: String) = File(dir, id + THUMB_EXT)
    private fun nameFile(dir: File, id: String) = File(dir, id + NAME_EXT)

    fun newId(): String = "p${System.currentTimeMillis()}_${(0..999_999).random()}"

    /** All saved projects, most recently modified first. Never throws on a corrupt sidecar. */
    fun listProjects(dir: File): List<ProjectMeta> {
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles { f -> f.isFile && f.name.endsWith(EXT) && !f.name.endsWith(TMP_EXT) }
            ?.mapNotNull { f ->
                val id = f.name.removeSuffix(EXT)
                val storedName = runCatching { nameFile(dir, id).takeIf { it.isFile }?.readText()?.trim() }
                    .getOrNull()?.ifEmpty { null }
                ProjectMeta(
                    id = id,
                    name = storedName ?: id,
                    modifiedTimeMs = f.lastModified(),
                    file = f,
                    thumbnailFile = thumbFile(dir, id).takeIf { it.isFile }
                )
            }
            ?.sortedByDescending { it.modifiedTimeMs }
            ?: emptyList()
    }

    /** Atomic write: tmp file + fsync-ish rename, so a crash never leaves a half-written project. */
    private fun atomicWrite(target: File, write: (File) -> Unit) {
        val tmp = File(target.parentFile, target.name + TMP_EXT)
        write(tmp)
        if (target.exists()) target.delete()
        tmp.renameTo(target)
    }

    /**
     * Saves [project] under [name] and returns its metadata. [thumbnail] (optional) is stored
     * as PNG next to the project. Callers should pass a fresh [id] or the default new one.
     */
    fun saveProject(
        dir: File,
        name: String,
        project: EvoProjectData,
        id: String = newId(),
        thumbnail: Bitmap? = null
    ): ProjectMeta {
        dir.mkdirs()
        atomicWrite(projectFile(dir, id)) { tmp -> tmp.writeText(EvoProjectSerializer.serialize(project)) }
        atomicWrite(nameFile(dir, id)) { tmp -> tmp.writeText(name.trim().ifEmpty { id }) }
        if (thumbnail != null) {
            atomicWrite(thumbFile(dir, id)) { tmp ->
                tmp.outputStream().use { out -> thumbnail.compress(Bitmap.CompressFormat.PNG, 100, out) }
            }
        } else {
            thumbFile(dir, id).delete()
        }
        return ProjectMeta(
            id = id,
            name = name.trim().ifEmpty { id },
            modifiedTimeMs = projectFile(dir, id).lastModified(),
            file = projectFile(dir, id),
            thumbnailFile = thumbFile(dir, id).takeIf { it.isFile }
        )
    }

    /** Loads a project, refusing files over the project size cap (same limit as SAF import). */
    fun loadProject(dir: File, id: String): Result<EvoProjectData> = runCatching {
        val file = projectFile(dir, id)
        require(file.isFile) { "no such project: $id" }
        require(file.length() <= EvoFileManager.MAX_PROJECT_FILE_BYTES) { "project file too large" }
        val bytes = file.inputStream().use { EvoFileManager.readBytesBounded(it, EvoFileManager.MAX_PROJECT_FILE_BYTES) }
        EvoProjectSerializer.deserialize(String(bytes)).getOrThrow()
    }

    fun renameProject(dir: File, id: String, newName: String): Boolean {
        val target = nameFile(dir, id)
        if (!projectFile(dir, id).isFile) return false
        atomicWrite(target) { tmp -> tmp.writeText(newName.trim().ifEmpty { id }) }
        projectFile(dir, id).setLastModified(System.currentTimeMillis())
        return true
    }

    /** Deletes the project file and all sidecars. Returns false when the project didn't exist. */
    fun deleteProject(dir: File, id: String): Boolean {
        if (!projectFile(dir, id).isFile) return false
        projectFile(dir, id).delete()
        thumbFile(dir, id).delete()
        nameFile(dir, id).delete()
        return true
    }
}
