package com.opaquer_app.opaquer.model

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.lifecycle.ViewModel
import com.opaquer_app.opaquer.createThumbnail
import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.archive.PreviewInput
import com.opaquer_app.opaquerlib.crypto.CryptoSuite
import com.opaquer_app.opaquerlib.crypto.JdkChaCha20Poly1305
import com.opaquer_app.opaquerlib.store.BlobStore
import com.opaquer_app.opaquerlib.store.InMemoryBlobStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class ArchiveViewModel : ViewModel() {

    private var _archive: Archive? = null

    private val _files = MutableStateFlow<List<ArchiveFile>>(emptyList())
    val files = _files.asStateFlow()

    val demoBlobStore: BlobStore = InMemoryBlobStore()

    val crypto = CryptoSuite(
        aead = JdkChaCha20Poly1305(),
        passwordKdf = { password, salt, length ->
            val spec = PBEKeySpec(password, salt, 10_000, length * 8)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        }
    )


    private fun updateFiles() {
        val archive = if (_archive == null) {
            throw Exception("Archive is not open")
        } else {
            _archive!!
        }


        _files.value = archive.list().files.map {

            val preview = if (it.preview == null) null
            else {
                val bytes = archive.readPreview(it.path, it.name)!!
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?.asImageBitmap()

                if (bitmap != null)
                    ArchiveFilePreview(BitmapPainter(bitmap))
                else
                    null
            }


            ArchiveFile(
                fileName = it.name,
                preview = preview,
                type = it.type,
                size = it.size.toLong()
            )
        }
    }

    fun getStats(): String {
        return "Blobs: ${demoBlobStore.blobsCount()}\n Size: ${demoBlobStore.totalSize()}"
    }

    fun openArchive(password: CharArray, coldKey: ByteArray) {
        val rootKey = Archive.deriveRootKey(crypto, coldKey, password)
        _archive = Archive.open(demoBlobStore, crypto, rootKey)

        updateFiles()
    }

    fun createArchive(password: CharArray) {
        val coldKey = ByteArray(32) // Archive.newKey(crypto.random)
        val rootKey = Archive.deriveRootKey(crypto, coldKey, password)
        _archive = Archive.create(demoBlobStore, crypto, rootKey)

        updateFiles()
    }

    fun addFile(fileName: String, bytes: ByteArray) {
        val archive = if (_archive == null) {
            throw Exception("Archive is not open")
        } else {
            _archive!!
        }

        val preview = PreviewInput("image/jpeg", createThumbnail(bytes))

        archive.put(
            "/", fileName, "image/png",
            content = bytes,
            preview = preview
        )

        println("Added file $fileName")

        updateFiles()
    }

    fun getFile(fileName: String): ByteArray {
        val archive = if (_archive == null) {
            throw Exception("Archive is not open")
        } else {
            _archive!!
        }

        return archive.read("/", fileName)
    }

    fun isArchiveOpen(): Boolean {
        return _archive != null
    }

    fun getArchiveName(): String {
        return _archive!!.containerName
    }

    fun closeArchive(): Long {
        val ver = _archive!!.publish()
        _archive = null
        return ver.sequenceNumber
    }
}