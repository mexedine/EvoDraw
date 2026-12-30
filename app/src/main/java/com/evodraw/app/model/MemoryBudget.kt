package com.evodraw.app.model

/** Document-wide point budget: bounds memory on long sessions (many layers x many strokes). */
const val DEFAULT_MAX_DOCUMENT_POINTS = 400_000

/** Total stroke points across all layers. */
fun totalStrokePoints(layers: List<Layer>): Int =
    layers.sumOf { layer -> layer.strokes.sumOf { it.points.size } }

private fun totalPointsOf(work: List<Pair<Layer, MutableList<DrawStroke>>>): Int =
    work.sumOf { (_, strokes) -> strokes.sumOf { it.points.size } }

/**
 * Graceful memory budget: while the document exceeds [maxPoints], the OLDEST freehand
 * strokes are re-simplified with a growing RDP epsilon; a stroke that cannot shrink
 * below 8 points is dropped (oldest first). Shape strokes are never touched, and the
 * newest stroke of each layer is always kept. Returns [layers] unchanged (same
 * instance) when already within budget. Callers push an undo snapshot first, so the
 * reduction is always recoverable.
 */
fun enforceDocumentPointBudget(
    layers: List<Layer>,
    maxPoints: Int = DEFAULT_MAX_DOCUMENT_POINTS
): List<Layer> {
    if (totalStrokePoints(layers) <= maxPoints) return layers
    val work = layers.map { layer -> layer to layer.strokes.toMutableList() }.toMutableList()
    var epsilon = 1.5f
    while (totalPointsOf(work) > maxPoints) {
        var acted = false
        // oldest first: earlier layers, earlier strokes within a layer — but always keep
        // the LAST stroke of every layer (that is the stroke just drawn)
        outer@ for (li in work.indices) {
            val strokes = work[li].second
            for (si in 0 until strokes.size - 1) {
                val st = strokes[si]
                if (st.shapeTool != ShapeTool.FREEHAND) continue
                if (st.points.size <= 8) continue
                strokes[si] = st.copy(points = simplifyRdp(st.points, epsilon))
                acted = true
                break@outer
            }
        }
        if (!acted) {
            // nothing left to simplify: drop the oldest droppable stroke (never the last)
            outer@ for (li in work.indices) {
                val strokes = work[li].second
                val idx = strokes.indexOfFirst { it.shapeTool == ShapeTool.FREEHAND }
                if (idx in 0 until strokes.size - 1) {
                    strokes.removeAt(idx)
                    acted = true
                    break@outer
                }
            }
        }
        if (!acted) break // only protected strokes remain
        epsilon = (epsilon * 2f).coerceAtMost(64f)
    }
    return work.map { (layer, strokes) -> layer.copy(strokes = strokes.toList()) }
}
