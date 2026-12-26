package com.evodraw.app.io

import android.content.Context
import android.graphics.Bitmap
import androidx.print.PrintHelper
import com.evodraw.app.R
import com.evodraw.app.model.PrintColorOption
import com.evodraw.app.model.PrintOptions
import com.evodraw.app.model.PrintOrientationMode
import com.evodraw.app.model.PrintScaleMode

object EvoPrintHelper {

    fun isPrintSupported(): Boolean = PrintHelper.systemSupportsPrint()

    fun printArtwork(
        context: Context,
        bitmap: Bitmap,
        options: PrintOptions,
        jobName: String = context.getString(R.string.print_job_name)
    ): Result<Unit> {
        return runCatching {
            check(PrintHelper.systemSupportsPrint()) { "Printing is not supported on this device" }
            val helper = PrintHelper(context).apply {
                scaleMode = when (options.scaleMode) {
                    PrintScaleMode.FIT -> PrintHelper.SCALE_MODE_FIT
                    PrintScaleMode.FILL -> PrintHelper.SCALE_MODE_FILL
                }
                orientation = when (options.orientation) {
                    PrintOrientationMode.PORTRAIT -> PrintHelper.ORIENTATION_PORTRAIT
                    PrintOrientationMode.LANDSCAPE -> PrintHelper.ORIENTATION_LANDSCAPE
                }
                colorMode = when (options.colorMode) {
                    PrintColorOption.COLOR -> PrintHelper.COLOR_MODE_COLOR
                    PrintColorOption.MONOCHROME -> PrintHelper.COLOR_MODE_MONOCHROME
                }
            }
            helper.printBitmap(jobName, bitmap)
        }
    }
}
