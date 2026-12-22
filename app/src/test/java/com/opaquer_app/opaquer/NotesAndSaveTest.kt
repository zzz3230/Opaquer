package com.opaquer_app.opaquer

import com.opaquer_app.opaquer.model.*
import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.archive.ArchiveConfig
import com.opaquer_app.opaquerlib.core.BlockIndex
import com.opaquer_app.opaquerlib.store.BlobStore
import com.opaquer_app.opaquerlib.store.InMemoryBlobStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class NotesAndSaveTest {
    @get:Rule val temp = TemporaryFolder()
    private val store = InMemoryBlobStore()
    private var service = false
    private val vm by lazy { ArchiveViewModel({ service = true }, { service = false }, temp.root, store = store) }
    private val password = "test".toCharArray()
    private val cold = ByteArray(32)

    @Test fun saveInPlaceThenDiscardOnlyLaterChanges() = runBlocking {
        val root = Archive.deriveRootKey(vm.crypto, cold, password)
        val archive = Archive.create(store, vm.crypto, root)
        val original = archive.put("/sub", "doc", "text/plain", byteArrayOf(42))
        archive.publish()
        assertTrue(vm.openArchive(password, cold))
        vm.openFolder("sub")
        val edit = EntryEdit("/sub", "doc", false, EntryAction.Note)
        val text = "Первая строка\nВторая строка"
        assertNull(vm.editEntry(edit, text))
        assertTrue(service)
        assertEquals(text, vm.folder.value.files.single().note)
        assertEquals(2L, vm.saveArchive())
        assertFalse(service)
        assertTrue(vm.isArchiveOpen())
        assertEquals("/sub", vm.folder.value.path)
        assertFalse(vm.stats.value!!.unsaved)
        assertEquals(2L, vm.saveArchive())
        assertNull(vm.editEntry(edit.copy(note = text), "  "))
        assertNull(vm.getFileInfo("/sub/doc")!!.note)
        assertNull(vm.createFolder("/discard"))
        assertEquals(2L, vm.closeArchive(save = false))
        assertFalse(service)
        assertFalse(vm.isArchiveOpen())
        val saved = Archive.open(store, vm.crypto, root)
        assertEquals(listOf("sub"), saved.list().folders)
        assertEquals(text, saved.find("/sub", "doc")!!.note)
        assertEquals(original.blobRef, saved.find("/sub", "doc")!!.blobRef)
        assertArrayEquals(byteArrayOf(42), saved.read("/sub", "doc"))
    }

    @Test fun discardRemovesOnlyUnpublishedPacks() {
        val archive = Archive.create(store, vm.crypto, cold, config = ArchiveConfig(blockSize = 4096))
        archive.put("/", "saved", "text/plain", byteArrayOf(1))
        archive.publish()
        val savedIds = store.ids.toSet()
        repeat(3) { archive.put("/", "pending$it", "text/plain", ByteArray(3000)) }
        assertTrue(store.ids.size > savedIds.size)
        archive.discardChanges()
        assertEquals(savedIds, store.ids)
        assertFalse(archive.dirty)
        assertEquals("saved", archive.files().single().name)
        assertArrayEquals(byteArrayOf(1), archive.read("/", "saved"))
    }

    @Test fun discardAfterLostWriteResponsePreservesPublishedData() {
        var writes = 0
        val uncertain = object : BlobStore by store {
            override fun put(id: BlockIndex, data: ByteArray, ifAbsent: Boolean): Boolean {
                val result = store.put(id, data, ifAbsent)
                if (++writes == 3) throw IOException("Lost index confirmation")
                return result
            }
        }
        val config = ArchiveConfig(blockSize = 4096)
        val archive = Archive.create(uncertain, vm.crypto, cold, config = config)
        archive.put("/", "doc", "text/plain", byteArrayOf(7))
        assertThrows(IOException::class.java) { archive.publish() }
        archive.discardChanges()
        val reopened = Archive.open(store, vm.crypto, cold, config = config)
        assertArrayEquals(byteArrayOf(7), reopened.read("/", "doc"))
    }
}
