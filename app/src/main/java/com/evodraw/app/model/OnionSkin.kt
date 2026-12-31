package com.evodraw.app.model

/**
 * The layer shown as a translucent "onion skin" ghost while drawing: the layer directly
 * below the active one (layers are stored bottom-to-top). Null when there is no layer below
 * or the candidate is hidden — a hidden ghost would be confusing, not helpful.
 */
fun onionGhostLayer(layers: List<Layer>, activeLayerId: Long): Layer? {
    val index = layers.indexOfFirst { it.id == activeLayerId }
    if (index <= 0) return null
    val candidate = layers[index - 1]
    return candidate.takeIf { it.visible }
}
