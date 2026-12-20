package com.opaquer_app.opaquer.model

import com.opaquer_app.opaquer.storage.StoragePreferences
import com.opaquer_app.opaquer.storage.SafBlobStore
import kotlinx.coroutines.sync.withLock
import com.opaquer_app.opaquerlib.core.ArchivePaths
import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.opaquer_app.opaquer.ArchiveSession
import com.opaquer_app.opaquer.ColdKeySecurity
import com.opaquer_app.opaquer.EncryptedColdKey
import com.opaquer_app.opaquer.SharedFiles
import com.opaquer_app.opaquer.readImport
import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.archive.ArchiveStats
import com.opaquer_app.opaquerlib.core.ArchiveNotFoundException
import com.opaquer_app.opaquerlib.core.CapacityException
import com.opaquer_app.opaquerlib.crypto.CryptoSuite
import com.opaquer_app.opaquerlib.crypto.JdkChaCha20Poly1305
import com.opaquer_app.opaquerlib.store.BlobStore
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
    private val noBackupFilesDir: File,
    private val storage: StoragePreferences? = null,
    @Volatile private var store: BlobStore? = null,
    private val contentResolver: ContentResolver? = null
) : ViewModel() {

    @Volatile private var _archive: Archive? = null
    private val operations = ArchiveSession.operations
    private val _storageName = MutableStateFlow<String?>(null)
    val storageName = _storageName.asStateFlow()

    suspend fun <T> archiveIO(action: () -> T): T = withContext(Dispatchers.IO) {
        operations.withLock { action() }
    }

    private val _folder = MutableStateFlow(FolderState())
    val folder = _folder.asStateFlow()
    private val _stats = MutableStateFlow<ArchiveStats?>(null)
    val stats = _stats.asStateFlow()

    private fun currentStore(): BlobStore {
        val selected = checkNotNull(store) { "Select a storage folder" }
        try {
            (selected as? SafBlobStore)?.refresh()
        } catch (e: Exception) {
            _storageName.value = null
            store = null
            throw IllegalStateException("Cannot access storage. Select the folder again.", e)
        }
        return selected
    }

    val crypto = CryptoSuite(
        aead = JdkChaCha20Poly1305(),
        passwordKdf = { password, salt, length ->
            val spec = PBEKeySpec(password, salt, 10_000, length * 8)
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            factory.generateSecret(spec).encoded
        }
    )

    init {
        if (storage != null) _archive = ArchiveSession.archive
        if (_archive != null) viewModelScope.launch {
            archiveIO { if (isArchiveOpen()) updateFiles() }
        }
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
                val bitmap = try {
                    val bytes = archive.readPreview(it.path, it.name)!!
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                } catch (_: Exception) {
                    _importError.value = "Cannot read file preview"
                    null
                }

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
        val selected = store ?: return "Select a storage folder"
        return "Blobs: ${selected.blobsCount()}\nSize: ${selected.totalSize()} bytes"
    }

    fun openArchive(password: CharArray, coldKey: ByteArray): Boolean {
        val rootKey = Archive.deriveRootKey(crypto, coldKey, password)

        try {
            _archive = Archive.open(currentStore(), crypto, rootKey)
        } catch (ex: ArchiveNotFoundException) {
            return false
        }

        if (storage != null) ArchiveSession.archive = _archive

        updateFiles()
        importPendingShares()

        return true
    }

    fun createArchive(password: CharArray, coldKey: ByteArray) {
        val rootKey = Archive.deriveRootKey(crypto, coldKey, password)
        _archive = Archive.create(currentStore(), crypto, rootKey)

        if (storage != null) ArchiveSession.archive = _archive

        updateFiles()
        importPendingShares()
    }

    // Access only under archiveIO, including when opening or creating the archive.
    private val pendingShares = ArrayDeque<SharedFiles>()

    internal fun importSharedFiles(files: SharedFiles) = viewModelScope.launch {
        val destination = _folder.value.path
        archiveIO {
            val archive = _archive
            if (archive == null) {
                pendingShares.addLast(files)
            } else {
                importBatch(archive, destination, archive.maxFileSize, files.uris, files)
            }
        }
    }

    private fun importPendingShares() {
        val archive = checkNotNull(_archive)
        while (pendingShares.isNotEmpty()) {
            val files = pendingShares.removeFirst()
            importBatch(archive, ArchivePaths.ROOT, archive.maxFileSize, files.uris, files)
        }
    }

    private val _importError = MutableStateFlow<String?>(null)
    val importError = _importError.asStateFlow()

    fun clearImportError() {
        _importError.value = null
    }

    fun importFiles(uris: List<Uri>) {
        val archive = _archive ?: return
        val destination = _folder.value.path
        val limit = archive.maxFileSize
        viewModelScope.launch(Dispatchers.IO) {
            operations.withLock {
                importBatch(archive, destination, limit, uris)
            }
        }
    }

    private fun importBatch(
        archive: Archive,
        destination: String,
        limit: Int,
        uris: List<Uri>,
        share: SharedFiles? = null
    ) {
        val resolver = checkNotNull(contentResolver) { "File import requires a ContentResolver" }
        var oversized = 0
        var failed = 0
        for (uri in uris) {
            if (_archive !== archive) return
            try {
                val file = resolver.readImport(uri, limit)
                val folders = archive.list(destination).folders
                val name = if (share == null) {
                    require(file.name !in folders)
                    file.name
                } else {
                    // Incoming shares must never silently replace an existing entry.
                    val original = ArchivePaths.name(file.name)
                    val split = original.lastIndexOf('.').takeIf { it > 0 } ?: original.length
                    var candidate = original
                    var suffix = 1
                    while (candidate in folders || archive.find(destination, candidate) != null) {
                        candidate = original.take(split) + " (${suffix++})" + original.drop(split)
                    }
                    candidate
                }
                archive.put(destination, name, file.type, file.content, file.preview, note = share?.note)
            } catch (e: CancellationException) {
                throw e
            } catch (_: CapacityException) {
                oversized++
            } catch (_: Exception) {
                failed++
            }
        }
        if (uris.size > oversized + failed) updateFiles()
        _importError.value = buildList {
            if (oversized > 0) add("Too large: $oversized (limit $limit bytes)")
            if (failed > 0) add("Failed to import: $failed")
        }.joinToString("\n").ifEmpty { null }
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
        return _archive?.containerName.orEmpty()
    }

    fun closeArchive(): Long {
        val ver = _archive!!.publish()
        controlArchiveService()
        _archive = null
        _stats.value = null
        _folder.value = FolderState()
        clearImportError()

        if (storage != null) ArchiveSession.archive = null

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

    suspend fun clearDataFolder() = withContext(Dispatchers.IO) {
        operations.withLock {
            check(!isArchiveOpen()) { "Close the archive before changing storage" }
            checkNotNull(storage).clear()
            store = null
            _storageName.value = null
        }
    }

    suspend fun dataFolder(uri: Uri? = null) = withContext(Dispatchers.IO) {
        operations.withLock {
            check(!isArchiveOpen()) { "Close the archive before changing storage" }
            val preferences = checkNotNull(storage)
            if (uri == null) {
                store = null
                _storageName.value = null
            }
            val selected = if (uri == null) preferences.restore() else preferences.select(uri)
            store = selected?.store
            _storageName.value = selected?.name
        }
    }
}
