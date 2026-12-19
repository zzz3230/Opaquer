package com.opaquer_app.opaquer.model

import android.app.Activity
import com.opaquer_app.opaquerlib.core.ArchivePaths
import android.content.ContentResolver
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.currentCompositionContext
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opaquer_app.opaquer.ArchiveSession
import com.opaquer_app.opaquer.ColdKeySecurity
import com.opaquer_app.opaquer.EncryptedColdKey
import com.opaquer_app.opaquer.readImport
import com.opaquer_app.opaquer.service.ArchiveService
import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.archive.ArchiveStats
import com.opaquer_app.opaquerlib.core.ArchiveNotFoundException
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
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class FolderState(
    val path: String = ArchivePaths.ROOT,
    val folders: List<ArchiveFolder> = emptyList(),
    val files: List<ArchiveFile> = emptyList()
) {
    val prefix get() = path.trimEnd('/') + "/"
    val parent get() = path.substringBeforeLast('/').ifEmpty { ArchivePaths.ROOT }
}

class ArchiveViewModel(
    val onStartArchiveService: () -> Unit,
    val onStopArchiveService: () -> Unit,
    private val noBackupFilesDir: File
) : ViewModel() {

    private var _archive: Archive? = null

    private val _folder = MutableStateFlow(FolderState())
    val folder = _folder.asStateFlow()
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

    init {
        _archive = ArchiveSession.archive
        if (_archive != null)
            updateFiles()

    }


    fun openFolder(name: String) {
        val current = _folder.value
        if (current.folders.any { it.folderName == name }) showFolder(current.prefix + name)
    }

    fun goUp() {
        val current = _folder.value
        if (current.path != ArchivePaths.ROOT) showFolder(current.parent)
    }

    /** Returns an inline validation error, or null on success. */
    fun createFolder(input: String): String? {
        val archive = checkNotNull(_archive)
        if (!input.startsWith('/')) return "Start the path with /"
        if (input.drop(1).split('/').any { it.isBlank() }) return "Enter a name after each /"
        val path = try {
            ArchivePaths.folder(input)
        } catch (_: IllegalArgumentException) {
            return "Invalid folder path"
        }
        var parent = ArchivePaths.ROOT
        for (segment in path.drop(1).split('/')) {
            if (archive.find(parent, segment) != null) return "A file already uses this path"
            parent = parent.trimEnd('/') + "/" + segment
        }
        val destination = path.substringBeforeLast('/').ifEmpty { ArchivePaths.ROOT }
        if (path.substringAfterLast('/') in archive.list(destination).folders) {
            return "This folder already exists"
        }
        archive.createFolder(path)
        updateFiles(destination)
        return null
    }

    private fun updateFiles(path: String = _folder.value.path) {
        _stats.value = checkNotNull(_archive).getStats()
        showFolder(path)

        controlArchiveService()
    }

    private fun controlArchiveService() {
        val archive = checkNotNull(_archive)
        if (archive.dirty) {
            onStartArchiveService()
        } else {
            onStopArchiveService()
        }
    }

    private fun showFolder(path: String) {
        val archive = checkNotNull(_archive)
        val listing = archive.list(path)
        val files = listing.files.map {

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
        _folder.value = FolderState(path, listing.folders.map(::ArchiveFolder), files)
    }

    fun storageSummary(): String {
        return "Blobs: ${demoBlobStore.blobsCount()}\n Size: ${demoBlobStore.totalSize()}"
    }

    fun openArchive(password: CharArray, coldKey: ByteArray): Boolean {
        val rootKey = Archive.deriveRootKey(crypto, coldKey, password)

        try {
            _archive = Archive.open(demoBlobStore, crypto, rootKey)
        } catch (ex: ArchiveNotFoundException) {
            return false
        }

        ArchiveSession.archive = _archive

        updateFiles()

        return true
    }

    fun createArchive(password: CharArray, coldKey: ByteArray) {
        val rootKey = Archive.deriveRootKey(crypto, coldKey, password)
        _archive = Archive.create(demoBlobStore, crypto, rootKey)

        ArchiveSession.archive = _archive

        updateFiles()
    }

    private val _importError = MutableStateFlow<String?>(null)
    val importError = _importError.asStateFlow()

    fun clearImportError() {
        _importError.value = null
    }

    fun importFiles(resolver: ContentResolver, uris: List<Uri>) {
        val archive = _archive ?: return
        val destination = _folder.value.path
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
                    require(file.name !in archive.list(destination).folders)
                    archive.put(destination, file.name, file.type, file.content, file.preview)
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

    fun getFileInfo(filePath: String): ArchiveFile? {
        val parent = filePath.substringBeforeLast('/', "").ifEmpty { ArchivePaths.ROOT }
        val file = _archive?.find(parent, filePath.substringAfterLast('/')) ?: return null
        return ArchiveFile(file.name, null, file.type, file.size.toLong())
    }

    fun getFile(filePath: String): ByteArray {
        val parent = filePath.substringBeforeLast('/', "").ifEmpty { ArchivePaths.ROOT }
        return checkNotNull(_archive).read(parent, filePath.substringAfterLast('/'))
    }

    fun isArchiveOpen(): Boolean {
        return _archive != null
    }

    fun getArchiveName(): String {
        return _archive!!.containerName
    }

    fun closeArchive(): Long {
        val ver = _archive!!.publish()
        controlArchiveService()
        _archive = null
        _stats.value = null
        _folder.value = FolderState()
        clearImportError()

        ArchiveSession.archive = null

        return ver.sequenceNumber
    }

    private val coldKeyFile = File(noBackupFilesDir, "cold_key.enc")

    suspend fun getEncryptedColdKey(): EncryptedColdKey? {
        return withContext(Dispatchers.IO) {
            synchronized(coldKeyFile) {
                if (!coldKeyFile.exists()) return@withContext null
                coldKeyFile.inputStream().buffered().use(EncryptedColdKey::deserialize)
            }
        }
    }

    suspend fun setEncryptedColdKey(key: EncryptedColdKey?) {
        withContext(Dispatchers.IO) {
            synchronized(coldKeyFile) {
                if (key == null) {
                    Files.deleteIfExists(coldKeyFile.toPath())
                } else {
                    val bytes = key.serialize()
                    val temp = Files.createTempFile(noBackupFilesDir.toPath(), "cold_key", ".tmp")
                    try {
                        Files.write(temp, bytes)
                        Files.move(temp, coldKeyFile.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
                    } finally {
                        Files.deleteIfExists(temp)
                    }
                }
            }
        }
    }

    suspend fun getColdKey(activity: FragmentActivity): ByteArray? {
        return getEncryptedColdKey()?.let { ColdKeySecurity.loadColdKeyAsync(activity, it) }
    }

    suspend fun setColdKey(
        activity: FragmentActivity,
        name: String,
        key: ByteArray
    ): EncryptedColdKey {
        return ColdKeySecurity.saveColdKeyAsync(activity, key, name)
    }

    suspend fun updateColdKey(activity: FragmentActivity, name: String?, key: ByteArray?) {
        if (name == null && key == null) {
            setEncryptedColdKey(null)
        } else if (name != null && key != null) {
            val enc = setColdKey(activity, name, key)
            setEncryptedColdKey(enc)
        } else {
            throw IllegalArgumentException("Provide both cold key and name or neither")
        }
    }
}
