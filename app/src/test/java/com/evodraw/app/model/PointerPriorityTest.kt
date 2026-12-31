package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PointerPriorityTest {

    @Test
    fun penPressedWhileFingerTrackedTakesOver() {
        val takeover = stylusTakeoverId(
            trackedId = 1L,
            trackedKind = PointerKind.TOUCH,
            pressed = listOf(1L to PointerKind.TOUCH, 7L to PointerKind.STYLUS)
        )
        assertEquals(7L, takeover)
    }

    @Test
    fun eraserTipAlsoTakesOverFromFinger() {
        val takeover = stylusTakeoverId(
            trackedId = 1L,
            trackedKind = PointerKind.TOUCH,
            pressed = listOf(1L to PointerKind.TOUCH, 9L to PointerKind.ERASER)
        )
        assertEquals(9L, takeover)
    }

    @Test
    fun penTrackedStrokeIsNeverHijacked() {
        assertNull(
            stylusTakeoverId(
                trackedId = 7L,
                trackedKind = PointerKind.STYLUS,
                pressed = listOf(7L to PointerKind.STYLUS, 1L to PointerKind.TOUCH)
            )
        )
    }

    @Test
    fun plainFingerGestureHasNoTakeover() {
        assertNull(
            stylusTakeoverId(
                trackedId = 1L,
                trackedKind = PointerKind.TOUCH,
                pressed = listOf(1L to PointerKind.TOUCH, 2L to PointerKind.TOUCH)
            )
        )
    }

    @Test
    fun takeoverIgnoresTheTrackedContactItself() {
        assertNull(
            stylusTakeoverId(
                trackedId = 5L,
                trackedKind = PointerKind.TOUCH,
                pressed = listOf(5L to PointerKind.TOUCH)
            )
        )
    }
}

class EraserTipRoutingTest {

    @Test
    fun eraserContactAlwaysErases() {
        assertTrue(eraserTipFor(isEraserContact = true, barrelSecondaryPressed = false))
        assertTrue(eraserTipFor(isEraserContact = true, barrelSecondaryPressed = true))
    }

    @Test
    fun barrelButtonTurnsStylusIntoEraser() {
        assertTrue(eraserTipFor(isEraserContact = false, barrelSecondaryPressed = true))
    }

    @Test
    fun plainStylusContactDoesNotErase() {
        assertFalse(eraserTipFor(isEraserContact = false, barrelSecondaryPressed = false))
    }
}
