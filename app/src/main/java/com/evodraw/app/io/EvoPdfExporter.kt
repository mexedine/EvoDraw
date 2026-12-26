package com.evodraw.app.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import kotlin.math.roundToInt

/**
 * Exports the rendered artwork as a single-page PDF via the built-in PdfDocument
 * (no extra dependencies). Page size is derived from the document pixel size at 96 dpi.
 */
object EvoPdfExporter {

    fun writePdfToUri(
        context: Context,
        uri: Uri,
        bitmap: Bitmap,
        docWidthPx: Int,
        docHeightPx: Int
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        try {
            val pageW = (docWidthPx * 72f / 96f).roundToInt().coerceAtLeast(72)
            val pageH = (docHeightPx * 72f / 96f).roundToInt().coerceAtLeast(72)
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            page.canvas.drawBitmap(
                bitmap,
                null,
                RectF(0f, 0f, pageW.toFloat(), pageH.toFloat()),
                null
            )
            doc.finishPage(page)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                doc.writeTo(out)
            } ?: error("Unable to open destination file")
        } finally {
            doc.close()
        }
    }
}
