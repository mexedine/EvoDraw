package com.evodraw.app.io

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.evodraw.app.model.EvoProjectData
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

object EvoFileManager {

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
                "Saved to Pictures/EvoDraw/$filename"
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                    "EvoDraw"
                ).apply { mkdirs() }
                val file = File(dir, filename)
                FileOutputStream(file).use { out ->
                    check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) { "PNG compression failed" }
                }
                "Saved to ${file.absolutePath}"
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
            Intent.createChooser(sendIntent, "Share EvoDraw Artwork")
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

    fun readProjectFromUri(context: Context, uri: Uri): Result<EvoProjectData> {
        return runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read selected file")
            EvoProjectSerializer.deserialize(text).getOrThrow()
        }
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
