package com.evodraw.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextStampTest {

    private fun stamp(id: Long, text: String, x: Float, y: Float, size: Float = 40f) = CanvasText(
        id = id, text = text, x = x, y = y, sizePx = size,
        colorArgb = 0xFF000000L, alpha = 1f, fontStyle = "SANS"
    )

    @Test
    fun textBoundsApproximatesGlyphBox() {
        val t = stamp(1L, "Hello", 100f, 200f, size = 40f)
        val b = textBounds(t)
        assertEquals(100f, b.minX, 0.001f)
        assertEquals(200f, b.minY, 0.001f)
        // 5 chars * 40px * 0.55 = 110 wide, 40 * 1.25 = 50 tall
        assertEquals(210f, b.maxX, 0.001f)
        assertEquals(250f, b.maxY, 0.001f)
    }

    @Test
    fun textAtPointPicksTopmostStamp() {
        val texts = listOf(stamp(1L, "A", 0f, 0f), stamp(2L, "B", 10f, 10f))
        assertEquals(2L, textAtPoint(texts, 15f, 15f)?.id)
        assertEquals(1L, textAtPoint(texts, 5f, 5f)?.id)
        assertNull(textAtPoint(texts, 500f, 500f))
    }

    @Test
    fun escapeXmlTextEscapesMarkup() {
        assertEquals("a&amp;b&lt;c&gt;&quot;d&quot;", escapeXmlText("""a&b<c>"d"""))
    }
}
