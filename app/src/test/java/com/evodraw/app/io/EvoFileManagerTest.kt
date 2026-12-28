package com.evodraw.app.io

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class EvoFileManagerTest {

    @Test
    fun readBytesBoundedReadsSmallStreamsFully() {
        val data = "hello evodraw".toByteArray(Charsets.UTF_8)
        assertArrayEquals(data, EvoFileManager.readBytesBounded(ByteArrayInputStream(data), maxBytes = 1024))
    }

    @Test
    fun readBytesBoundedAcceptsExactlyTheLimit() {
        val data = ByteArray(100) { 65 }
        assertEquals(100, EvoFileManager.readBytesBounded(ByteArrayInputStream(data), maxBytes = 100).size)
    }

    @Test
    fun readBytesBoundedRejectsStreamsOverTheLimit() {
        val data = ByteArray(101) { 65 }
        val e = runCatching { EvoFileManager.readBytesBounded(ByteArrayInputStream(data), maxBytes = 100) }
            .exceptionOrNull()
        assertTrue(e is IllegalArgumentException)
        assertTrue(e!!.message!!.contains("100"))
    }

    @Test
    fun readBytesBoundedHandlesEmptyStream() {
        assertEquals(0, EvoFileManager.readBytesBounded(ByteArrayInputStream(ByteArray(0)), maxBytes = 10).size)
    }

    @Test
    fun maxProjectFileSizeIsTenMegabytes() {
        assertEquals(10 * 1024 * 1024, EvoFileManager.MAX_PROJECT_FILE_BYTES)
    }
}
