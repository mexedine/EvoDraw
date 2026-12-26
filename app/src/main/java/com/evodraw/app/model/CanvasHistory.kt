package com.evodraw.app.model

/**
 * A snapshot of everything "Clear canvas" and friends can take away: the layers
 * (with their strokes) plus the optional imported background image.
 */
data class CanvasSnapshot<B>(
    val layers: List<Layer>,
    val background: B?
)

/**
 * Undo/redo history for the canvas.
 *
 * Deliberately pure Kotlin with no Android imports so the history semantics
 * (capping, redo invalidation, background restore) are unit-testable on the JVM.
 * The ViewModel instantiates this with `Bitmap` as the background type.
 */
class CanvasHistory<B>(private val maxHistory: Int = DEFAULT_MAX_HISTORY) {

    private val undoSnapshots = mutableListOf<CanvasSnapshot<B>>()
    private val redoStack = mutableListOf<CanvasSnapshot<B>>()

    val canUndo: Boolean get() = undoSnapshots.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    /**
     * Records [current] as an undoable step. Any redo branch is invalidated,
     * matching the behavior of every drawing app's history.
     */
    fun push(current: CanvasSnapshot<B>) {
        appendUndo(current)
        redoStack.clear()
    }

    /**
     * Moves [current] onto the redo stack and returns the snapshot to restore,
     * or null when there is nothing to undo.
     */
    fun undo(current: CanvasSnapshot<B>): CanvasSnapshot<B>? {
        if (undoSnapshots.isEmpty()) return null
        val previous = undoSnapshots.removeAt(undoSnapshots.lastIndex)
        redoStack.add(current)
        return previous
    }

    /**
     * Moves [current] back onto the undo stack and returns the redo snapshot,
     * or null when there is nothing to redo.
     */
    fun redo(current: CanvasSnapshot<B>): CanvasSnapshot<B>? {
        if (redoStack.isEmpty()) return null
        val next = redoStack.removeAt(redoStack.lastIndex)
        appendUndo(current)
        return next
    }

    private fun appendUndo(snapshot: CanvasSnapshot<B>) {
        undoSnapshots.add(snapshot)
        while (undoSnapshots.size > maxHistory) {
            undoSnapshots.removeAt(0)
        }
    }

    companion object {
        const val DEFAULT_MAX_HISTORY = 60
    }
}
