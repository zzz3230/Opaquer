package com.opaquer_app.opaquer.storage

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract as Documents
import android.provider.DocumentsContract.Document
import com.opaquer_app.opaquer.readLimited
import java.io.IOException

internal class SafFolder(private val resolver: ContentResolver, private val tree: Uri) : DocumentFolder {
    private val rootId = Documents.getTreeDocumentId(tree)
    private fun document(id: String) = Documents.buildDocumentUriUsingTree(tree, id)
    private val root = document(rootId)

    fun displayName(): String {
        val columns = arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_FLAGS)
        return resolver.query(root, columns, null, null, null)?.use {
            if (!it.moveToFirst()) throw IOException("Folder not found")
            if (it.getInt(1) and Document.FLAG_DIR_SUPPORTS_CREATE == 0) {
                throw IOException("Choose a writable folder")
            }
            it.getString(0)
        } ?: throw IOException("Cannot access storage folder")
    }

    override fun list(): List<Entry> {
        val children = Documents.buildChildDocumentsUriUsingTree(tree, rootId)
        val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_SIZE, Document.COLUMN_MIME_TYPE)
        val cursor = resolver.query(children, columns, null, null, null)
            ?: throw IOException("Cannot list storage folder")
        return cursor.use {
            if (it.extras.getBoolean(Documents.EXTRA_LOADING) ||
                it.extras.getString(Documents.EXTRA_ERROR) != null) {
                throw IOException("Incomplete folder listing. Try again.")
            }
            val files = mutableListOf<Entry>()
            while (it.moveToNext()) {
                if (it.getString(3) == Document.MIME_TYPE_DIR) continue
                files += Entry(it.getString(0), it.getString(1), if (it.isNull(2)) null else it.getLong(2))
            }
            files
        }
    }

    override fun read(id: String, limit: Int) =
        resolver.openInputStream(document(id))?.use { it.readLimited(limit) }
            ?: throw IOException("Cannot read block")

    override fun create(name: String): String {
        val uri = Documents.createDocument(resolver, root, "application/octet-stream", name)
            ?: throw IOException("Cannot create block")
        return Documents.getDocumentId(uri)
    }

    override fun write(id: String, data: ByteArray) {
        val output = resolver.openOutputStream(document(id), "wt")
            ?: throw IOException("Cannot write block")
        output.use { it.write(data) }
    }

    override fun rename(id: String, name: String): Entry {
        val uri = Documents.renameDocument(resolver, document(id), name)
            ?: throw IOException("Storage provider does not support rename")
        val columns = arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_SIZE)
        return resolver.query(uri, columns, null, null, null)?.use {
            if (!it.moveToFirst()) throw IOException("Saved block not found")
            Entry(Documents.getDocumentId(uri), it.getString(0), if (it.isNull(1)) null else it.getLong(1))
        } ?: throw IOException("Cannot verify saved block")
    }

    override fun delete(id: String) {
        if (!Documents.deleteDocument(resolver, document(id))) throw IOException("Cannot delete block")
    }
}
