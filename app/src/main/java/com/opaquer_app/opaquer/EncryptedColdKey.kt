package com.opaquer_app.opaquer

import com.opaquer_app.opaquerlib.crypto.KEY_BYTES
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream

data class EncryptedColdKey(
    val ciphertext: ByteArray,
    val iv: ByteArray,
    val name: String
) {
    fun serialize(): ByteArray {
        require(iv.size == IV_BYTES && ciphertext.size == CIPHERTEXT_BYTES)
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use {
            it.writeInt(HEADER)
            it.writeUTF(name)
            it.write(iv)
            it.write(ciphertext)
        }
        return buffer.toByteArray()
    }

    companion object {
        private const val HEADER = 0x4F434B01 // OCK, version 1
        private const val IV_BYTES = 12
        private const val CIPHERTEXT_BYTES = KEY_BYTES + 16 // Includes the GCM tag

        fun deserialize(input: InputStream): EncryptedColdKey {
            val data = DataInputStream(input)
            require(data.readInt() == HEADER) { "Unknown cold key format" }
            val name = data.readUTF()
            val iv = ByteArray(IV_BYTES).also(data::readFully)
            val ciphertext = ByteArray(CIPHERTEXT_BYTES).also(data::readFully)
            require(data.read() == -1) { "Unexpected data after cold key" }
            return EncryptedColdKey(ciphertext, iv, name)
        }
    }
}
