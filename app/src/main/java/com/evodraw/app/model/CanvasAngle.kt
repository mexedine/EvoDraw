package com.evodraw.app.model

import androidx.annotation.StringRes
import com.evodraw.app.R

/**
 * View-level canvas rotation. The document never rotates: only how it is presented, so strokes,
 * guides and exports stay axis-aligned while hatching can be drawn along any angle.
 */
enum class CanvasAnglePreset(@StringRes val labelRes: Int, val degrees: Float) {
    FLAT(R.string.canvas_angle_flat, 0f),
    TILT_15(R.string.canvas_angle_15, 15f),
    TILT_30(R.string.canvas_angle_30, 30f),
    TILT_45(R.string.canvas_angle_45, 45f),
    TILT_MINUS_45(R.string.canvas_angle_minus_45, -45f),
    TILT_90(R.string.canvas_angle_90, 90f),
    FLIPPED(R.string.canvas_angle_180, 180f);

    companion object {
        /** Closest preset for [degrees], or null when the angle is a free value. */
        fun forDegrees(degrees: Float): CanvasAnglePreset? =
            entries.firstOrNull { kotlin.math.abs(it.degrees - normalize(degrees)) < 0.5f }

        /** Wraps any angle into -180..180 so the chrome can show something readable. */
        fun normalize(degrees: Float): Float {
            var wrapped = degrees % 360f
            if (wrapped > 180f) wrapped -= 360f
            if (wrapped < -180f) wrapped += 360f
            // -0f prints as "-0"; keep the display clean
            return if (kotlin.math.abs(wrapped) < 0.05f) 0f else wrapped
        }
    }
}
