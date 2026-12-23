package com.opaquer_app.opaquer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.SecureRandom

class ColdKeyGeneratorTest {
    private fun fixedRandom(value: Byte) = object : SecureRandom() {
        override fun nextBytes(bytes: ByteArray) {
            assertEquals(32, bytes.size)
            bytes.fill(value)
        }
    }

    @Test fun requiresFreshMovementForEachKey() {
        val generator = ColdKeyGenerator()
        repeat(319) { generator.record(it.toFloat(), 10f, it.toLong()) }
        assertThrows(IllegalStateException::class.java) { generator.generate() }
        generator.record(320f, 10f, 320L)
        assertEquals(32, generator.generate().size)
        assertThrows(IllegalStateException::class.java) { generator.generate() }
    }

    @Test fun combinesCoordinatesTimingAndSystemRandomness() {
        fun key(x: Float = 0f, time: Long = 0L, random: Byte = 1): ByteArray {
            val generator = ColdKeyGenerator()
            repeat(320) { generator.record(x + it, 1f, time + it) }
            return generator.generate(fixedRandom(random))
        }
        val reference = key()
        assertArrayEquals(reference, key())
        assertFalse(reference.contentEquals(key(x = 1f)))
        assertFalse(reference.contentEquals(key(time = 1L)))
        assertFalse(reference.contentEquals(key(random = 2)))
    }
}
