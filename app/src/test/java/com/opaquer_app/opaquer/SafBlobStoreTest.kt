package com.opaquer_app.opaquer

import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.storage.DocumentFolder
import com.opaquer_app.opaquer.storage.Entry
import com.opaquer_app.opaquer.storage.SafBlobStore
import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.archive.ArchiveConfig
import com.opaquer_app.opaquerlib.core.BlockIndex
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.nio.file.Files

class SafBlobStoreTest {
    @get:Rule val temp = TemporaryFolder()

    // Local files stand in for the provider. Renaming changes the document ID.
    private class Folder(val dir: File) : DocumentFolder {
        var truncate = false
        var changeName = false
        private fun File.entry() = Entry(name, name, length())
        override fun list() = dir.listFiles()!!.map { it.entry() }
        override fun read(id: String, limit: Int) = File(dir, id).inputStream().use { it.readLimited(limit) }
        override fun create(name: String): String {
            check(File(dir, name).createNewFile())
            return name
        }
        override fun write(id: String, data: ByteArray) =
            File(dir, id).writeBytes(if (truncate) data.copyOf(1) else data)
        override fun rename(id: String, name: String): Entry {
            val target = File(dir, if (changeName) "$name (1)" else name)
            Files.move(File(dir, id).toPath(), target.toPath())
            return target.entry()
        }
        override fun delete(id: String) = Files.delete(File(dir, id).toPath())
    }

    private val id = BlockIndex(1, 2, 3, 4)
    private val bytes = ByteArray(4096) { it.toByte() }

    @Test fun preservesExistingBlocksAndIgnoresUnrelatedFiles() {
        val folder = Folder(temp.newFolder())
        val other = File(folder.dir, "notes.txt").apply { writeText("keep") }
        val store = SafBlobStore(folder, bytes.size)
        assertTrue(store.put(id, bytes, true))
        assertFalse(store.put(id, ByteArray(bytes.size), true))
        assertArrayEquals(bytes, store.get(id))
        assertEquals(1, store.blobsCount())
        assertEquals(bytes.size.toLong(), store.totalSize())
        assertTrue(store.exists(id))
        store.delete(id)
        store.delete(id)
        assertNull(store.get(id))
        assertEquals("keep", other.readText())
    }

    @Test fun interruptedWriteDoesNotPublishPartialBlock() {
        val folder = Folder(temp.newFolder()).apply { truncate = true }
        val store = SafBlobStore(folder, bytes.size)
        assertThrows(IOException::class.java) { store.put(id, bytes, true) }
        assertTrue(folder.list().isEmpty())
        folder.truncate = false
        assertTrue(store.put(id, bytes, true))
    }

    @Test fun providerCannotSilentlyChangeName() {
        val folder = Folder(temp.newFolder()).apply { changeName = true }
        val store = SafBlobStore(folder, bytes.size)
        assertThrows(IOException::class.java) { store.put(id, bytes, true) }
        assertTrue(folder.list().isEmpty())
    }

    @Test fun opensCopiedFolderWithFreshIndex() {
        val config = ArchiveConfig(blockSize = bytes.size, maxSequenceNumber = 256)
        val crypto = ArchiveViewModel({}, {}, temp.root).crypto
        val root = Archive.deriveRootKey(crypto, ByteArray(32) { it.toByte() }, "test".toCharArray())
        val source = temp.newFolder()
        val store = SafBlobStore(Folder(source), config.blockSize)
        val archive = Archive.create(store, crypto, root, config = config)
        val payload = bytes.copyOf(2048)
        archive.put("/", "sample", "application/octet-stream", payload)
        archive.publish()
        val copy = temp.newFolder()
        source.listFiles()!!.forEach {
            assertTrue(it.name.matches(Regex("[0-9A-F]{64}")))
            it.copyTo(File(copy, it.name))
        }
        val restored = SafBlobStore(Folder(copy), config.blockSize)
        val reopened = Archive.open(restored, crypto, root, config = config)
        assertArrayEquals(payload, reopened.read("/", "sample"))
    }
}
