package com.evodraw.app.io

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.evodraw.app.R
import com.evodraw.app.model.EvoProjectData
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object EvoFileManager {

    /** Upper bound for a user-picked .evodraw file read fully into memory. */
    const val MAX_PROJECT_FILE_BYTES = 10 * 1024 * 1024

    /**
     * True when saving into the public Pictures gallery needs no runtime permission
     * (Android 10+ uses MediaStore) or the legacy WRITE_EXTERNAL_STORAGE permission
     * (API 26–28) has already been granted.
     */
    fun hasGalleryWritePermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun timestampName(prefix: String, ext: String): String {
        val fmt = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "${prefix}_$fmt.$ext"
    }

    fun savePngToGallery(context: Context, bitmap: Bitmap): Result<String> {
        return runCatching {
            val filename = timestampName("EvoDraw", "png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/EvoDraw")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore entry")
                resolver.openOutputStream(uri)?.use { out ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compression failed" }
                } ?: error("Could not open output stream")

                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                context.getString(R.string.saved_to_pictures, filename)
            } else if (hasGalleryWritePermission(context)) {
                // API 26–28: write to the public Pictures dir (needs WRITE_EXTERNAL_STORAGE,
                // requested at runtime by the caller) and make it visible to gallery apps
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "EvoDraw"
                ).apply { mkdirs() }
                val file = File(dir, filename)
                FileOutputStream(file).use { out ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compression failed" }
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(file.absolutePath),
                    arrayOf("image/png"),
                    null
                )
                context.getString(R.string.saved_to_pictures, filename)
            } else {
                // Permission denied: fall back to the app-private external dir (no permission
                // needed, but the file is not in the gallery and disappears on uninstall)
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                    "EvoDraw"
                ).apply { mkdirs() }
                val file = File(dir, filename)
                FileOutputStream(file).use { out ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compression failed" }
                }
                context.getString(R.string.saved_to_app_folder, file.absolutePath)
            }
        }
    }

    fun writeBitmapToUri(
        context: Context,
        uri: Uri,
        bitmap: Bitmap,
        format: Bitmap.CompressFormat
    ): Result<Unit> {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                check(bitmap.compress(format, 95, out)) { "Image encoding failed" }
            } ?: error("Unable to open destination file")
        }
    }

    fun shareBitmap(context: Context, bitmap: Bitmap): Result<Intent> {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, timestampName("EvoDraw_Share", "png"))
            FileOutputStream(file).use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compression failed" }
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, context.getString(R.string.share_evodraw_artwork))
        }
    }

    /** Writes the project to the cache and returns a share Intent for the .evodraw file. */
    fun shareProjectFile(context: Context, project: EvoProjectData): Result<Intent> {
        return runCatching {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(exportDir, timestampName("EvoDraw_Share", "evodraw"))
            FileOutputStream(file).use { out ->
                out.write(EvoProjectSerializer.serialize(project).toByteArray(Charsets.UTF_8))
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/x-evodraw"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, context.getString(R.string.share_evodraw_project))
        }
    }

    fun writeTextToUri(context: Context, uri: Uri, text: String): Result<Unit> {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open destination file")
        }
    }

    fun writeProjectToUri(context: Context, uri: Uri, project: EvoProjectData): Result<Unit> {
        return runCatching {
            val json = EvoProjectSerializer.serialize(project)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to write .evodraw file")
        }
    }

    /**
     * Reads at most [maxBytes] from [input]; throws when the stream is larger, so an
     * oversized file is never pulled fully into memory (pure JVM — unit-testable).
     */
    fun readBytesBounded(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            total += n
            if (total > maxBytes) {
                throw IllegalArgumentException("File exceeds the $maxBytes byte limit")
            }
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    fun readProjectFromUri(context: Context, uri: Uri): Result<EvoProjectData> {
        return runCatching {
            // Reject oversized projects before reading them into memory: fast path via
            // the declared size, then a hard bound while streaming (SIZE may be missing)
            val declaredSize = context.contentResolver.query(
                uri, arrayOf(OpenableColumns.SIZE), null, null, null
            )?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else -1L } ?: -1L
            if (declaredSize > MAX_PROJECT_FILE_BYTES) {
                error("Project file too large (max ${MAX_PROJECT_FILE_BYTES / (1024 * 1024)} MB)")
            }
            val text = context.contentResolver.openInputStream(uri)?.use { input ->
                readBytesBounded(input, MAX_PROJECT_FILE_BYTES).toString(Charsets.UTF_8)
            } ?: error("Unable to read selected file")
            EvoProjectSerializer.deserialize(text).getOrThrow()
        }
    }

    /**
     * Encodes a bitmap as a base64 JPEG (downscaled to [maxEdge]) so it can be embedded
     * in a .evodraw project file. Returns null on failure. Uses java.util.Base64 so the
     * codec stays unit-testable on the JVM (minSdk 26 has it).
     */
    fun encodeBitmapImage(source: Bitmap, maxEdge: Int = 1024, quality: Int = 85): String? {
        return runCatching {
            val scale = if (maxOf(source.width, source.height) > maxEdge) {
                maxEdge.toFloat() / maxOf(source.width, source.height)
            } else 1f
            val bmp = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    source,
                    (source.width * scale).coerceAtLeast(1f).roundToInt(),
                    (source.height * scale).coerceAtLeast(1f).roundToInt(),
                    true
                )
            } else source
            val bytes = java.io.ByteArrayOutputStream().use { out ->
                check(bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)) { "JPEG encode failed" }
                out.toByteArray()
            }
            if (bmp !== source) bmp.recycle()
            Base64.getEncoder().encodeToString(bytes)
        }.getOrNull()
    }

    fun decodeBitmapImage(base64: String): Bitmap? {
        return runCatching {
            val bytes = Base64.getDecoder().decode(base64)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    fun loadDownsampledBitmap(context: Context, uri: Uri, maxEdge: Int = 2048): Result<Bitmap> {
        return runCatching {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: error("Unable to open image")

            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            require(srcW > 0 && srcH > 0) { "Invalid image dimensions" }

            var sampleSize = 1
            while (max(srcW / sampleSize, srcH / sampleSize) > maxEdge) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: error("Failed to decode image")
        }
    }
}
