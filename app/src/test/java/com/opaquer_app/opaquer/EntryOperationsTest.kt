package com.opaquer_app.opaquer

import com.opaquer_app.opaquer.model.*
import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.archive.PreviewInput
import com.opaquer_app.opaquerlib.store.InMemoryBlobStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EntryOperationsTest {
    @get:Rule val temp = TemporaryFolder()
    private val store = InMemoryBlobStore()
    private val crypto by lazy { ArchiveViewModel({}, {}, temp.root).crypto }
    private val archive by lazy { Archive.create(store, crypto, ByteArray(32)) }
    private val ops = EntryOperations()

    @Test fun moveImplicitTreeAndRenamePreserveMetadata() = runBlocking {
        archive.put("/a/b", "x", "image/jpeg", byteArrayOf(1), PreviewInput("image/jpeg", byteArrayOf(2)), "caption")
        archive.createFolder("/a/empty")
        archive.createFolder("/ab")
        val folder = EntryEdit("/", "a", true, EntryAction.Move)
        assertNotNull(ops.edit(archive, folder, "/a/b"))
        assertNotNull(ops.edit(archive, folder, "/a"))
        assertNotNull(ops.edit(archive, folder, "relative"))
        assertNull(ops.edit(archive, folder.copy(action = EntryAction.Rename), "renamed"))
        withTimeout(5000) {
            val move = async { ops.edit(archive, folder.copy(name = "renamed"), "/new/path") }
            val request = ops.prompt.filterNotNull().first()
            assertTrue(request.create)
            request.result.complete(Answer(Decision.Create))
            assertNull(move.await())
        }
        archive.publish()
        val saved = Archive.open(store, crypto, ByteArray(32))
        assertEquals(listOf("ab", "new"), saved.list().folders)
        assertEquals(listOf("b", "empty"), saved.list("/new/path/renamed").folders)
        val path = "/new/path/renamed/b"
        assertEquals("caption", saved.find(path, "x")!!.note)
        assertArrayEquals(byteArrayOf(1), saved.read(path, "x"))
        assertArrayEquals(byteArrayOf(2), saved.readPreview(path, "x"))
    }

    @Test fun conflictScopeAndFolderProtection() = runBlocking {
        archive.put("/", "a.txt", "text/plain", byteArrayOf(1))
        archive.put("/", "b.txt", "text/plain", byteArrayOf(2))
        archive.createFolder("/a (1).txt")
        val conflicts = ops.Conflicts(true)
        withTimeout(5000) {
            val first = async { conflicts.resolve(archive, "/", "a.txt") }
            ops.prompt.filterNotNull().first().result.complete(Answer(Decision.Replace, true))
            assertEquals("a.txt", first.await())
            assertEquals("b.txt", conflicts.resolve(archive, "/", "b.txt"))
            val folder = async { conflicts.resolve(archive, "/", "a (1).txt") }
            val request = ops.prompt.filterNotNull().first()
            assertFalse(request.replace)
            request.result.complete(Answer(Decision.Skip))
            assertNull(folder.await())
            val second = async { ops.Conflicts(true).resolve(archive, "/", "a.txt") }
            ops.prompt.filterNotNull().first().result.complete(Answer(Decision.KeepBoth, true))
            assertEquals("a (2).txt", second.await())
        }
    }

    @Test fun moveReplaceAndRenameKeepBoth() = runBlocking {
        archive.put("/a", "x", "text/plain", byteArrayOf(1), note = "keep")
        archive.put("/", "x", "text/plain", byteArrayOf(2))
        archive.put("/", "other", "text/plain", byteArrayOf(3))
        withTimeout(5000) {
            val move = async { ops.edit(archive, EntryEdit("/a", "x", false, EntryAction.Move), "/") }
            ops.prompt.filterNotNull().first().result.complete(Answer(Decision.Replace))
            assertNull(move.await())
            assertNull(archive.find("/a", "x"))
            assertTrue("a" in archive.list().folders)
            val rename = async { ops.edit(archive, EntryEdit("/", "x", false, EntryAction.Rename), "other") }
            ops.prompt.filterNotNull().first().result.complete(Answer(Decision.KeepBoth))
            assertNull(rename.await())
            assertEquals("keep", archive.find("/", "other (1)")!!.note)
            assertArrayEquals(byteArrayOf(3), archive.read("/", "other"))
        }
    }
}
