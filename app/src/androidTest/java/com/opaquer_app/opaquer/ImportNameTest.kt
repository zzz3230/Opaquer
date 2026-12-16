package com.opaquer_app.opaquer

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportNameTest {
    @Test
    fun usesDisplayNameInsteadOfNumericDocumentId() {
        val provider = object : ContentProvider() {
            override fun onCreate() = true
            override fun getType(uri: Uri) = "application/octet-stream"
            override fun query(
                uri: Uri, projection: Array<out String>?, selection: String?,
                selectionArgs: Array<out String>?, sortOrder: String?
            ) = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME)).apply {
                addRow(arrayOf("Отчёт 2026.PDF"))
            }

            override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
                val (reader, writer) = ParcelFileDescriptor.createPipe()
                writer.close()
                return reader
            }

            override fun insert(uri: Uri, values: ContentValues?) = null
            override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
            override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
        }
        val uri = Uri.parse("content://example/document/100042")
        val file = ContentResolver.wrap(provider).readImport(uri, 1024)
        assertEquals("Отчёт 2026.PDF", file.name)
        assertEquals("application/pdf", file.type)
        assertNull(file.preview)
    }
}
