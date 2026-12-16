package com.opaquer_app.opaquer

import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquerlib.archive.Archive
import org.junit.Assert.*
import org.junit.Test

class FolderBrowserTest {
    private val vm = ArchiveViewModel()
    private val password = "test".toCharArray()

    @Test fun createNavigateAndReopen() {
        vm.createArchive(password)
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
        vm.openArchive(password, ByteArray(32))
        vm.goUp()
        assertTrue(vm.isArchiveOpen())
        assertEquals("/", vm.folder.value.path)
        assertEquals(listOf("one", "other"), vm.folder.value.folders.map { it.folderName })
        vm.openFolder("other")
        assertEquals("three", vm.folder.value.folders.single().folderName)
    }

    @Test fun rejectInvalidPathsAndReadByFullPath() {
        val key = Archive.deriveRootKey(vm.crypto, ByteArray(32), password)
        val archive = Archive.create(vm.demoBlobStore, vm.crypto, key)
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
