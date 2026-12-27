package com.evodraw.app.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.evodraw.app.model.PrintPaperSize
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Exports the rendered artwork as a single-page PDF via the built-in PdfDocument
 * (no extra dependencies). The page size comes from [paperSize] (in mm, converted to
 * PDF points) unless [paperSize] is null, in which case the document pixel size at
 * 96 dpi is used. The artwork is scaled to FIT the page and centered.
 */
object EvoPdfExporter {

    fun writePdfToUri(
        context: Context,
        uri: Uri,
        bitmap: Bitmap,
        docWidthPx: Int,
        docHeightPx: Int,
        paperSize: PrintPaperSize? = null,
        landscape: Boolean = false
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        try {
            val (pageW, pageH) = if (paperSize != null) {
                val (mmW, mmH) = paperSize.pageMm(landscape)
                (mmW * 72f / 25.4f).roundToInt() to (mmH * 72f / 25.4f).roundToInt()
            } else {
                (docWidthPx * 72f / 96f).roundToInt().coerceAtLeast(72) to
                    (docHeightPx * 72f / 96f).roundToInt().coerceAtLeast(72)
            }
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            // Fit the artwork inside the page, centered (preserve aspect ratio)
            val scale = min(
                pageW.toFloat() / bitmap.width.coerceAtLeast(1),
                pageH.toFloat() / bitmap.height.coerceAtLeast(1)
            )
            val dstW = bitmap.width * scale
            val dstH = bitmap.height * scale
            page.canvas.drawBitmap(
                bitmap,
                null,
                RectF(
                    (pageW - dstW) / 2f,
                    (pageH - dstH) / 2f,
                    (pageW - dstW) / 2f + dstW,
                    (pageH - dstH) / 2f + dstH
                ),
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
