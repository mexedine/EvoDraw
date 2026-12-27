package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasHistoryTest {

    private fun stroke(id: Long) = DrawStroke(
        id = id,
        points = listOf(StrokePoint(id.toFloat(), id.toFloat())),
        colorArgb = 0xFF111827L,
        strokeWidth = 10f,
        alpha = 1f,
        brushType = BrushType.PEN
    )

    private fun snap(vararg ids: Long, background: String? = null) = CanvasSnapshot(
        layers = listOf(Layer(id = 1L, name = "Layer 1", strokes = ids.map { stroke(it) })),
        background = background
    )

    private fun layerIds(snapshot: CanvasSnapshot<String>?): List<Long> =
        snapshot?.layers?.single()?.strokes?.map { it.id } ?: emptyList()

    @Test
    fun undoRedoRoundTripsLayersAndBackground() {
        // The ViewModel pushes the PRE-mutation state, then mutates
        val history = CanvasHistory<String>()
        history.push(snap(1, background = "ref-image")) // state before stroke 2 was added

        assertTrue(history.canUndo)
        val undone = history.undo(snap(1, 2, background = "ref-image"))
        assertEquals(listOf(1L), layerIds(undone))
        assertEquals("ref-image", undone?.background)
        assertTrue(history.canRedo)

        val redone = history.redo(snap(1, background = "ref-image"))
        assertEquals(listOf(1L, 2L), layerIds(redone))
        assertFalse(history.canRedo)
    }

    @Test
    fun undoAndRedoReturnNullWhenEmpty() {
        val history = CanvasHistory<String>()
        assertNull(history.undo(snap(1)))
        assertNull(history.redo(snap(1)))
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
    }

    @Test
    fun pushClearsRedoStack() {
        val history = CanvasHistory<String>()
        history.push(snap(1))
        history.undo(snap(1)) // now redoable
        assertTrue(history.canRedo)
        history.push(snap(2)) // new action invalidates the redo branch
        assertFalse(history.canRedo)
        assertNull(history.redo(snap(2)))
    }

    @Test
    fun historyIsCappedAtMaxEntriesEvictingOldest() {
        val history = CanvasHistory<String>(maxHistory = 3)
        for (i in 1..5) history.push(snap(i.toLong()))
        // Only the last 3 pushed pre-states survive the cap: 3, 4, 5 (LIFO undo)
        assertEquals(5L, layerIds(history.undo(snap(6))).first())
        assertEquals(4L, layerIds(history.undo(snap(5))).first())
        assertEquals(3L, layerIds(history.undo(snap(4))).first())
        assertNull(history.undo(snap(3)))
    }

    @Test
    fun clearWithOnlyBackgroundImageIsUndoable() {
        // Regression: Clear used to delete the imported background image with no way back
        val history = CanvasHistory<String>()
        history.push(snap(background = "ref-image")) // canvas had an image, no strokes
        // "clear": current becomes empty canvas
        val cleared = history.undo(snap(background = null))
        assertEquals("ref-image", cleared?.background)
        assertTrue(cleared!!.layers.single().strokes.isEmpty())
    }

    @Test
    fun undoRestoresBackgroundAfterClearAndRedoReappliesIt() {
        val history = CanvasHistory<String>()
        history.push(snap(1, background = "ref-image")) // pre-clear state
        val undone = history.undo(snap(background = null)) // "clear" happened
        assertEquals("ref-image", undone?.background)
        assertEquals(listOf(1L), layerIds(undone))

        // Redo re-applies the cleared state (background gone again)
        val redone = history.redo(snap(1, background = "ref-image"))
        assertNull(redone?.background)
        assertTrue(redone!!.layers.single().strokes.isEmpty())
    }
}
