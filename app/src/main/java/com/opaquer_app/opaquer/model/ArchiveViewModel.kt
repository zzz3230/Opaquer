package com.opaquer_app.opaquer.model

import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opaquer_app.opaquer.readImport
import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.archive.ArchiveStats
import com.opaquer_app.opaquerlib.core.CapacityException
import com.opaquer_app.opaquerlib.crypto.CryptoSuite
import com.opaquer_app.opaquerlib.crypto.JdkChaCha20Poly1305
import com.opaquer_app.opaquerlib.store.BlobStore
import com.opaquer_app.opaquerlib.store.InMemoryBlobStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.asStateFlow
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class ArchiveViewModel : ViewModel() {

    private var _archive: Archive? = null

    private val _files = MutableStateFlow<List<ArchiveFile>>(emptyList())
    val files = _files.asStateFlow()
    private val _stats = MutableStateFlow<ArchiveStats?>(null)
    val stats = _stats.asStateFlow()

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


        _stats.value = archive.getStats()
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

    fun storageSummary(): String {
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

    private val _importError = MutableStateFlow<String?>(null)
    val importError = _importError.asStateFlow()

    fun clearImportError() {
        _importError.value = null
    }

    fun importFiles(resolver: ContentResolver, uris: List<Uri>) {
        val archive = _archive ?: return
        val limit = archive.maxFileSize
        viewModelScope.launch {
            var oversized = 0
            var failed = 0
            for (uri in uris) {
                if (_archive !== archive) return@launch
                try {
                    val file = withContext(Dispatchers.IO) { resolver.readImport(uri, limit) }
                    // Closing or switching archives while the provider is reading cancels this batch.
                    if (_archive !== archive) return@launch
                    archive.put("/", file.name, file.type, file.content, file.preview)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: CapacityException) {
                    oversized++
                } catch (_: Exception) {
                    failed++
                }
            }
            if (_archive !== archive) return@launch
            if (uris.size > oversized + failed) updateFiles()
            _importError.value = buildList {
                if (oversized > 0) add("Too large: $oversized (limit $limit bytes)")
                if (failed > 0) add("Failed to import: $failed")
            }.joinToString("\n").ifEmpty { null }
        }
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
        _stats.value = null
        _files.value = emptyList()
        clearImportError()
        return ver.sequenceNumber
    }
}
