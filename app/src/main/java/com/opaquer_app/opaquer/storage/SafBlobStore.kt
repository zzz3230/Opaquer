package com.opaquer_app.opaquer.storage

import com.opaquer_app.opaquerlib.archive.ArchiveConfig
import com.opaquer_app.opaquerlib.core.BlockIndex
import com.opaquer_app.opaquerlib.store.BlobStore
import java.io.IOException
import java.util.UUID

internal data class Entry(val id: String, val name: String, val size: Long?)

internal interface DocumentFolder {
    fun list(): List<Entry>
    fun read(id: String, limit: Int): ByteArray
    fun create(name: String): String
    fun write(id: String, data: ByteArray)
    fun rename(id: String, name: String): Entry
    fun delete(id: String)
}

// One writer per directory. The index is refreshed on open and before mutations.
// SAF providers do not offer a portable cross-process create-if-absent operation.
internal class SafBlobStore(
    private val folder: DocumentFolder,
    private val blockSize: Int = ArchiveConfig().blockSize
) : BlobStore {
    private val pattern = Regex("[0-9A-F]{64}")
    @Volatile private var entries = emptyMap<String, Entry>()
    private fun BlockIndex.filename() = toBytes().toHexString(HexFormat.UpperCase)

    init { refresh() }

    @Synchronized
    fun refresh() {
        val next = mutableMapOf<String, Entry>()
        for (file in folder.list()) {
            if (!pattern.matches(file.name)) continue
            if (next.put(file.name, file) != null) throw IOException("Duplicate block names")
        }
        entries = next
    }

    @Synchronized override fun exists(id: BlockIndex) = id.filename() in entries
    override fun blobsCount() = entries.size
    override fun totalSize() = entries.values.sumOf { it.size ?: blockSize.toLong() }

    @Synchronized
    override fun get(id: BlockIndex): ByteArray? {
        val file = entries[id.filename()] ?: return null
        return folder.read(file.id, blockSize).also {
            if (it.size != blockSize) throw IOException("Incomplete archive block")
        }
    }

    @Synchronized
    override fun put(id: BlockIndex, data: ByteArray, ifAbsent: Boolean): Boolean {
        require(data.size == blockSize)
        refresh()
        val name = id.filename()
        val existing = entries[name]
        if (existing != null) {
            if (ifAbsent) return false
            // Archive publishes immutable blocks and always uses ifAbsent.
            folder.write(existing.id, data)
            refresh()
            return true
        }

        val temp = folder.create("opaquer-${UUID.randomUUID()}.tmp")
        var renamed = false
        try {
            folder.write(temp, data)
            if (!folder.read(temp, blockSize).contentEquals(data)) {
                throw IOException("Could not verify the written block")
            }
            val saved = folder.rename(temp, name)
            renamed = true
            if (saved.name != name) {
                folder.delete(saved.id)
                throw IOException("Storage provider changed the block name")
            }
            entries = entries + (name to saved)
            return true
        } finally {
            if (!renamed) runCatching { folder.delete(temp) }
        }
    }

    @Synchronized
    override fun delete(id: BlockIndex) {
        refresh()
        val file = entries[id.filename()] ?: return
        folder.delete(file.id)
        entries = entries - file.name
    }
}
