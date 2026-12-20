package com.opaquer_app.opaquer

import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquerlib.archive.Archive
import org.junit.Assert.*
import org.junit.Test

class FolderBrowserTest {
    @get:org.junit.Rule val files = org.junit.rules.TemporaryFolder()
    private val store = com.opaquer_app.opaquerlib.store.InMemoryBlobStore()
    private val vm by lazy { ArchiveViewModel({}, {}, files.root, store = store) }
    private val password = "test".toCharArray()

    @Test fun createNavigateAndReopen() {
        val coldKey = ColdKeySecurity.normalizeColdKey("my key".encodeToByteArray())
        vm.createArchive(password, coldKey)
        assertNull(vm.createFolder("/one"))
        vm.openFolder("one")
        assertEquals("/one/", vm.folder.value.prefix)
        assertNull(vm.createFolder("/one/two"))
        assertEquals("two", vm.folder.value.folders.single().folderName)
        vm.openFolder("two")
        vm.goUp()
        assertEquals("/one", vm.folder.value.path)
        assertNull(vm.createFolder("/other/three"))
        assertEquals("/other", vm.folder.value.path)
        assertEquals(4, vm.stats.value!!.folderCount)
        vm.closeArchive()
        assertFalse(vm.openArchive(password, ByteArray(32)))
        assertFalse(vm.isArchiveOpen())
        assertFalse(vm.openArchive("wrong".toCharArray(), coldKey))
        assertTrue(vm.openArchive(password, coldKey))
        vm.goUp()
        assertTrue(vm.isArchiveOpen())
        assertEquals("/", vm.folder.value.path)
        assertEquals(listOf("one", "other"), vm.folder.value.folders.map { it.folderName })
        vm.openFolder("other")
        assertEquals("three", vm.folder.value.folders.single().folderName)
    }

    @Test fun fileDetailsUseFullPathWithoutRequiringAPreview() {
        val key = Archive.deriveRootKey(vm.crypto, ByteArray(32), password)
        val archive = Archive.create(store, vm.crypto, key)
        archive.put("/", "data", "text/plain", byteArrayOf(1))
        archive.put("/child", "data", "application/octet-stream", byteArrayOf())
        archive.publish()
        vm.openArchive(password, ByteArray(32))
        val file = requireNotNull(vm.getFileInfo("/child/data"))
        assertEquals("data", file.fileName)
        assertEquals(0L, file.size)
        assertEquals("application/octet-stream", file.type)
        assertEquals("text/plain", vm.getFileInfo("/data")?.type)
        assertNull(vm.getFileInfo("/missing"))
        vm.closeArchive()
        assertNull(vm.getFileInfo("/data"))
    }

    @Test fun rejectInvalidPathsAndReadByFullPath() {
        val key = Archive.deriveRootKey(vm.crypto, ByteArray(32), password)
        val archive = Archive.create(store, vm.crypto, key)
        archive.put("/", "same", "text/plain", byteArrayOf(1))
        archive.put("/child", "same", "text/plain", byteArrayOf(2))
        archive.publish()
        vm.openArchive(password, ByteArray(32))
        for (path in listOf("/", "bad", "/child", "/same/sub", "/child/", "/../x", "/a//b", "/ ")) {
            assertNotNull(path, vm.createFolder(path))
        }
        assertFalse(vm.stats.value!!.unsaved)
        vm.openFolder("child")
        assertEquals("same", vm.folder.value.files.single().fileName)
        assertArrayEquals(byteArrayOf(2), vm.getFile("/child/same"))
        assertArrayEquals(byteArrayOf(1), vm.getFile("/same"))
    }
}
