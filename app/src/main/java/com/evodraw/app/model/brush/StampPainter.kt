package com.evodraw.app.model.brush

import android.content.Context
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.DrawStroke

/** Turns one [Stamp] into the dabs a backend actually fills: the feather rings plus the combined
 * alpha. Kept backend-free so Compose, Android Canvas and SVG all paint identical geometry. */
object StampPainter {

    data class Dab(
        val draw: StampGeometry.TipDraw,
        val colorArgb: Long,
        val alpha: Float
    )

    fun isEraser(stroke: DrawStroke, spec: BrushSpec): Boolean =
        spec.eraser || stroke.brushType == BrushType.ERASER

    /** Rings come back softest-first so later dabs build up toward the hard core. */
    fun dabs(
        context: Context,
        stroke: DrawStroke,
        spec: BrushSpec,
        stamp: Stamp
    ): List<Dab> {
        val rings = StampGeometry.rings(spec.tip)
        val baseRadius = stroke.strokeWidth * 0.5f * spec.tip.size * stamp.scale
        if (baseRadius <= 0f) return emptyList()
        val flow = spec.composite.flow.coerceIn(0f, 1f) * spec.tip.alpha
        return rings.mapNotNull { (ringScale, ringAlpha) ->
            val alpha = (stamp.alpha * ringAlpha * flow).coerceIn(0f, 1f)
            if (alpha <= 0.004f) {
                null
            } else {
                Dab(
                    StampGeometry.tipDraw(context, spec.tip, stamp.x, stamp.y, baseRadius * ringScale, stamp.angleDeg),
                    stamp.colorArgb,
                    alpha
                )
            }
        }
    }
}