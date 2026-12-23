package com.opaquer_app.opaquerlib.crypto

import org.bouncycastle.crypto.PasswordConverter
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.params.Argon2Parameters

/** Archive profile v1 (RFC 9106, second recommendation). Changes alter archive addresses. */
object Argon2idKdf : PasswordKdf {
    override fun derive(password: CharArray, salt: ByteArray, length: Int): ByteArray {
        require(salt.size == 16 && length == KEY_BYTES)
        val parameters = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withMemoryAsKB(65_536)
            .withIterations(3)
            .withParallelism(4)
            .withSalt(salt)
            .build()
        val generator = Argon2BytesGenerator()
        generator.init(parameters)
        val bytes = PasswordConverter.UTF8.convert(password)
        return try {
            ByteArray(length).also { generator.generateBytes(bytes, it) }
        } finally {
            bytes.fill(0)
        }
    }
}
