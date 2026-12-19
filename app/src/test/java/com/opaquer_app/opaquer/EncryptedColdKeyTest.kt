package com.opaquer_app.opaquer

import com.opaquer_app.opaquer.model.ArchiveViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.EOFException

class EncryptedColdKeyTest {
    @get:Rule val files = TemporaryFolder()

    @Test fun savesReplacesAndDeletesAcrossInstances() = runBlocking {
        fun newModel() = ArchiveViewModel({}, {}, files.root)
        val vm = newModel()
        assertNull(vm.getEncryptedColdKey())
        vm.setEncryptedColdKey(key)
        assertArrayEquals(key.ciphertext, newModel().getEncryptedColdKey()!!.ciphertext)
        vm.setEncryptedColdKey(key.copy(name = "Updated"))
        assertEquals("Updated", newModel().getEncryptedColdKey()?.name)
        vm.setEncryptedColdKey(null)
        assertNull(newModel().getEncryptedColdKey())
    }

    private val key = EncryptedColdKey(
        ciphertext = ByteArray(48) { (it * 17).toByte() },
        iv = ByteArray(12) { (-it).toByte() },
        name = "Ключ 🔑"
    )

    @Test fun roundTrip() {
        val restored = EncryptedColdKey.deserialize(key.serialize().inputStream())
        assertEquals(key.name, restored.name)
        assertArrayEquals(key.iv, restored.iv)
        assertArrayEquals(key.ciphertext, restored.ciphertext)
    }

    @Test fun rejectsTruncatedFile() {
        val bytes = key.serialize()
        for (size in bytes.indices) {
            assertThrows(EOFException::class.java) {
                EncryptedColdKey.deserialize(bytes.inputStream(0, size))
            }
        }
    }

    @Test fun rejectsUnknownVersionAndTrailingBytes() {
        val bytes = key.serialize()
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedColdKey.deserialize((bytes + 0.toByte()).inputStream())
        }
        bytes[3] = 2
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedColdKey.deserialize(bytes.inputStream())
        }
    }
}
