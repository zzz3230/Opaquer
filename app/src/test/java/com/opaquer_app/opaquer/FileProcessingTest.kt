package com.opaquer_app.opaquer

import com.opaquer_app.opaquerlib.core.CapacityException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FileProcessingTest {
    @Test
    fun concreteProviderTypeWins() {
        assertEquals("image/jpeg", resolveMimeType("IMAGE/JPEG", "photo.png") { error("lookup") })
    }

    @Test
    fun missingAndGenericTypesUseExtension() {
        for (type in listOf(null, "", "*/*", "application/octet-stream")) {
            assertEquals("application/pdf", resolveMimeType(type, "Report.PDF") {
                assertEquals("pdf", it)
                "application/pdf"
            })
        }
        assertEquals("application/octet-stream", resolveMimeType(null, "unknown.xyz123") { null })
    }

    @Test
    fun acceptsEmptyAndExactLimitFiles() {
        for (size in listOf(0, 9000)) {
            val data = ByteArray(size) { it.toByte() }
            assertArrayEquals(data, data.inputStream().readLimited(9000))
        }
    }

    @Test
    fun stopsAtFirstExcessByte() {
        val stream = ByteArray(10000).inputStream()
        assertThrows(CapacityException::class.java) { stream.readLimited(100) }
        assertEquals(9899, stream.available())
    }
}
