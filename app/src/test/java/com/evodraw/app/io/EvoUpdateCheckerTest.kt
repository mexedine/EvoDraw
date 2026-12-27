package com.evodraw.app.io

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EvoUpdateCheckerTest {

    @Test
    fun parseReleaseReadsTagNameAndUrl() {
        val json = """
            {
              "tag_name": "v1.4.0",
              "name": "EvoDraw 1.4.0",
              "html_url": "https://github.com/mexedine/EvoDraw/releases/tag/v1.4.0"
            }
        """.trimIndent()
        val release = EvoUpdateChecker.parseRelease(json)
        assertEquals("v1.4.0", release?.tag)
        assertEquals("EvoDraw 1.4.0", release?.name)
        assertEquals("https://github.com/mexedine/EvoDraw/releases/tag/v1.4.0", release?.htmlUrl)
    }

    @Test
    fun parseReleaseFallsBackWhenNameOrUrlMissing() {
        val release = EvoUpdateChecker.parseRelease("""{"tag_name":"v2.0.0"}""")
        assertEquals("v2.0.0", release?.tag)
        assertEquals("v2.0.0", release?.name)
        assertEquals(EvoUpdateChecker.RELEASES_PAGE_URL, release?.htmlUrl)
    }

    @Test
    fun parseReleaseReturnsNullForMalformedOrTaglessJson() {
        assertNull(EvoUpdateChecker.parseRelease("not json at all"))
        assertNull(EvoUpdateChecker.parseRelease("""{"name":"no tag here"}"""))
        assertNull(EvoUpdateChecker.parseRelease(""))
    }

    @Test
    fun isNewerVersionComparesNumericallyNotLexically() {
        // Lexical comparison would say "1.10.0" < "1.9.9" — numeric must not
        assertTrue(EvoUpdateChecker.isNewerVersion("1.9.9", "v1.10.0"))
        assertFalse(EvoUpdateChecker.isNewerVersion("1.10.0", "v1.9.9"))
    }

    @Test
    fun isNewerVersionHandlesVPrefixEqualAndSuffixes() {
        assertTrue(EvoUpdateChecker.isNewerVersion("v1.3.0", "1.4.0"))
        assertTrue(EvoUpdateChecker.isNewerVersion("1.3.0", "v1.3.1"))
        assertFalse(EvoUpdateChecker.isNewerVersion("1.3.0", "v1.3.0"))
        assertFalse(EvoUpdateChecker.isNewerVersion("1.4.0", "v1.3.0"))
        // "-beta2" suffix is dropped, so v1.3.0-beta2 compares equal to 1.3.0
        assertFalse(EvoUpdateChecker.isNewerVersion("1.3.0", "v1.3.0-beta2"))
    }

    @Test
    fun isNewerVersionTreatsMissingSegmentsAsZero() {
        assertTrue(EvoUpdateChecker.isNewerVersion("1.3", "1.3.1"))
        assertFalse(EvoUpdateChecker.isNewerVersion("1.3.1", "1.3"))
        assertFalse(EvoUpdateChecker.isNewerVersion("1.3.0", "1.3"))
    }

    @Test
    fun isNewerVersionIgnoresGarbage() {
        assertFalse(EvoUpdateChecker.isNewerVersion("banana", "also-banana"))
        assertFalse(EvoUpdateChecker.isNewerVersion("", ""))
    }
}
