package com.opaquer_app.opaquer

import android.content.ClipData
import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Intent
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import com.opaquer_app.opaquer.model.ArchiveViewModel
import com.opaquer_app.opaquer.model.Answer
import com.opaquer_app.opaquer.model.Decision
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.store.InMemoryBlobStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ShareImportTest {
    @get:Rule val temp = TemporaryFolder()
    private val first = Uri.parse("content://example/a.txt")
    private val second = Uri.parse("content://example/b.txt")
    private val caption = "Подпись\nк файлу"

    @Test fun clipAndExtrasDoNotDuplicateFilesOrNotes() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            clipData = ClipData.newUri(resolver, "file", first).apply {
                addItem(ClipData.Item(caption))
            }
        }
        assertEquals(SharedFiles(listOf(first), caption), intent.sharedFiles())
        intent.putExtra(Intent.EXTRA_STREAM, first).putExtra(Intent.EXTRA_TEXT, caption)
        assertEquals(SharedFiles(listOf(first), caption), intent.sharedFiles())
        intent.clipData!!.addItem(ClipData.Item("another text"))
        assertNull(intent.sharedFiles()!!.note)
        assertNull(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, caption).sharedFiles())
        assertNull(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, Uri.parse("file:///file")).sharedFiles())
    }

    @Test fun waitsForLoginThenImportsIntoOpenFolderAndPersistsNotes() = runBlocking {
        val store = InMemoryBlobStore()
        val vm = ArchiveViewModel({}, {}, temp.root, store = store, contentResolver = resolver)
        val password = "test".toCharArray()
        val key = ByteArray(32)
        vm.createArchive(password, key)
        vm.closeArchive()
        val single = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, first)
            .putExtra(Intent.EXTRA_TEXT, caption)
        vm.importSharedFiles(single.sharedFiles()!!).join()
        assertFalse(vm.openArchive("wrong".toCharArray(), key))
        assertTrue(vm.folder.value.files.isEmpty())
        assertTrue(vm.openArchive(password, key))
        withTimeout(15000) { vm.folder.first { it.files.isNotEmpty() } }
        assertEquals("a.txt", vm.folder.value.files.single().fileName)
        assertNull(vm.createFolder("/photos"))
        vm.openFolder("photos")
        val multiple = Intent(Intent.ACTION_SEND_MULTIPLE)
            .putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(first, second))
            .putExtra(Intent.EXTRA_TEXT, caption)
        vm.importSharedFiles(multiple.sharedFiles()!!).join()
        val duplicate = vm.importSharedFiles(single.sharedFiles()!!)
        withTimeout(15000) {
            vm.entryPrompt.filterNotNull().first().result.complete(Answer(Decision.KeepBoth))
            duplicate.join()
        }
        assertEquals(3, vm.folder.value.files.size)
        withTimeout(15000) {
            val skip = vm.importFiles(listOf(first, second))
            vm.entryPrompt.filterNotNull().first().result.complete(Answer(Decision.Skip, true))
            skip.join()
            val copies = vm.importFiles(listOf(first, second))
            vm.entryPrompt.filterNotNull().first().result.complete(Answer(Decision.KeepBoth, true))
            copies.join()
            val replace = vm.importSharedFiles(single.sharedFiles()!!)
            vm.entryPrompt.filterNotNull().first().result.complete(Answer(Decision.Replace))
            replace.join()
        }
        assertEquals(5, vm.folder.value.files.size)
        vm.closeArchive()
        val archive = Archive.open(store, vm.crypto, Archive.deriveRootKey(vm.crypto, key, password))
        assertEquals(caption, archive.find("/", "a.txt")!!.note)
        assertEquals(caption, archive.find("/photos", "a.txt")!!.note)
        assertNull(archive.find("/photos", "a (2).txt")!!.note)
        assertNull(archive.find("/photos", "b.txt")!!.note)
        assertEquals(caption, archive.find("/photos", "a (1).txt")!!.note)
        assertArrayEquals("b.txt".encodeToByteArray(), archive.read("/photos", "b.txt"))
    }

    private val resolver = ContentResolver.wrap(object : ContentProvider() {
        override fun onCreate() = true
        override fun getType(uri: Uri) = "text/plain"
        override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
            selectionArgs: Array<out String>?, sortOrder: String?) =
            MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME)).apply { addRow(arrayOf(uri.lastPathSegment)) }
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val (reader, writer) = ParcelFileDescriptor.createPipe()
            ParcelFileDescriptor.AutoCloseOutputStream(writer).use {
                it.write(uri.lastPathSegment!!.encodeToByteArray())
            }
            return reader
        }
        override fun insert(uri: Uri, values: ContentValues?) = null
        override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
    })
}
