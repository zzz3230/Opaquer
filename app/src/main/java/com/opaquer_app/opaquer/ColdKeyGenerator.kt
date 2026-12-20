package com.opaquer_app.opaquer

import com.opaquer_app.opaquerlib.crypto.KEY_BYTES
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom

internal class ColdKeyGenerator {
    private val digest = MessageDigest.getInstance("SHA-256")
    private val sample = ByteBuffer.allocate(16)
    private var count = 0

    // A gesture requirement only. Never credit touch events with a number of random bits.
    val progress get() = count.coerceAtMost(320) / 320f

    fun record(x: Float, y: Float, uptimeMillis: Long) {
        sample.clear()
        sample.putFloat(x).putFloat(y).putLong(uptimeMillis)
        digest.update(sample.array())
        count++
    }

    fun generate(random: SecureRandom = SecureRandom()): ByteArray {
        check(progress == 1f)
        val bytes = ByteArray(KEY_BYTES)
        try {
            random.nextBytes(bytes)
            return digest.digest(bytes)
        } finally {
            bytes.fill(0)
            sample.array().fill(0)
            digest.reset()
            count = 0
        }
    }
}
