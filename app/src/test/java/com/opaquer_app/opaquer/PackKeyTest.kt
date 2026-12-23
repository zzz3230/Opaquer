package com.opaquer_app.opaquer

import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.archive.ArchiveConfig
import com.opaquer_app.opaquerlib.core.BlockIndex
import com.opaquer_app.opaquerlib.core.ConflictException
import com.opaquer_app.opaquerlib.crypto.CryptoSuite
import com.opaquer_app.opaquerlib.crypto.JdkChaCha20Poly1305
import com.opaquer_app.opaquerlib.crypto.KeySchedule
import com.opaquer_app.opaquerlib.store.InMemoryBlobStore
import org.junit.Assert.*
import org.junit.Test
import java.security.SecureRandom

class PackKeyTest {
    // Control the 32-byte ID and key inputs, leaving AEAD nonces random.
    private class ScriptedRandom(vararg seeds: Byte) : SecureRandom() {
        private val inputs = seeds.iterator()
        override fun nextBytes(bytes: ByteArray) {
            if (bytes.size == 32) bytes.fill(inputs.nextByte()) else super.nextBytes(bytes)
        }
    }

    @Test fun blobIdDependsOnRootAndFreshRandomBytes() {
        val keys = KeySchedule(ByteArray(32))
        val id = keys.newBlobId(ScriptedRandom(1))
        assertEquals(id, keys.newBlobId(ScriptedRandom(1)))
        assertNotEquals(id, keys.newBlobId(ScriptedRandom(2)))
        assertNotEquals(id, KeySchedule(ByteArray(32) { 1 }).newBlobId(ScriptedRandom(1)))
    }

    @Test fun repeatedIdsNeverReplaceAnExistingPackKey() {
        val store = InMemoryBlobStore()
        val random = ScriptedRandom(
            1, 2, // First ID and key.
            1, 1, 1, 1, 1, 1, 1, 1, // Exhaust the attempt limit.
            1, 3, 4, // Collision, fresh ID, fresh key.
        )
        val crypto = CryptoSuite(JdkChaCha20Poly1305(), { _, _, _ -> error("unused") }, random)
        val config = ArchiveConfig(blockSize = 4096, maxSequenceNumber = 128)
        val root = ByteArray(32)
        val archive = Archive.create(store, crypto, root, config = config)
        archive.put("/", "a", "text/plain", byteArrayOf(1))
        archive.publish()
        assertThrows(ConflictException::class.java) {
            archive.put("/", "b", "text/plain", byteArrayOf(2))
        }
        assertNull(archive.find("/", "b"))
        archive.put("/", "b", "text/plain", byteArrayOf(2))
        archive.publish()
        val reopened = Archive.open(store, crypto, root, config = config)
        assertArrayEquals(byteArrayOf(1), reopened.read("/", "a"))
        assertArrayEquals(byteArrayOf(2), reopened.read("/", "b"))
    }

    @Test fun packKeyDependsOnRootIdAndFreshRandomBytes() {
        fun derive(root: Byte = 1, id: Byte = 2, seed: Byte = 3): ByteArray {
            val random = object : SecureRandom() {
                override fun nextBytes(bytes: ByteArray) {
                    assertEquals(32, bytes.size)
                    bytes.fill(seed)
                }
            }
            return KeySchedule(ByteArray(32) { root })
                .newPackKey(BlockIndex.fromBytes(ByteArray(32) { id }), random)
        }
        val key = derive()
        assertEquals(32, key.size)
        assertArrayEquals(key, derive())
        assertFalse(key.contentEquals(derive(root = 4)))
        assertFalse(key.contentEquals(derive(id = 4)))
        assertFalse(key.contentEquals(derive(seed = 4)))
    }

    @Test fun packsWrittenBeforeAndAfterRootChangeRemainReadable() {
        val store = InMemoryBlobStore()
        val crypto = CryptoSuite(JdkChaCha20Poly1305(), { _, _, _ -> error("unused") })
        val config = ArchiveConfig(blockSize = 4096, maxSequenceNumber = 128)
        val archive = Archive.create(store, crypto, ByteArray(32), config = config)
        val newRoot = ByteArray(32) { 1 }
        archive.put("/", "a", "text/plain", byteArrayOf(1))
        archive.publish()
        archive.changePassword(newRoot)
        archive.put("/", "b", "text/plain", byteArrayOf(2))
        archive.publish()

        val reopened = Archive.open(store, crypto, newRoot, config = config)
        assertArrayEquals(byteArrayOf(1), reopened.read("/", "a"))
        assertArrayEquals(byteArrayOf(2), reopened.read("/", "b"))
    }
}
