package com.opaquer_app.opaquerlib.store

import com.opaquer_app.opaquerlib.core.BlockIndex
import java.util.concurrent.ConcurrentHashMap

/**
 * The untrusted storage: a flat pool of equal-length blobs keyed by identifier.
 * Calls block; run them off the main thread.
 */
interface BlobStore {
    /**
     * Stores [data] under [id]. With [ifAbsent] the write must be atomic create-if-absent and returns
     * false when [id] already exists; the concurrency story of the archive rests on it.
     */
    fun put(id: BlockIndex, data: ByteArray, ifAbsent: Boolean = false): Boolean

    /** The blob, or null if it does not exist. */
    fun get(id: BlockIndex): ByteArray?

    /** Idempotent: deleting a missing blob succeeds. */
    fun delete(id: BlockIndex)

    fun exists(id: BlockIndex): Boolean

    /** Which of [ids] exist. Override when the backend can answer many at once. */
    fun existing(ids: Collection<BlockIndex>): Set<BlockIndex> = ids.filterTo(HashSet()) { exists(it) }

    fun blobsCount(): Int

    fun totalSize(): Long
}

class InMemoryBlobStore : BlobStore {
    private val blobs = ConcurrentHashMap<BlockIndex, ByteArray>()

    val ids: Set<BlockIndex> get() = blobs.keys.toSet()

    private var totalSize = 0L

    override fun put(id: BlockIndex, data: ByteArray, ifAbsent: Boolean): Boolean {
        println("blob store put $id, ${data.size} bytes")
        val copy = data.copyOf()
        if (ifAbsent) {
            val inserted = blobs.putIfAbsent(id, copy) == null
            if (inserted) {
                totalSize += copy.size
            }
            return inserted
        }
        val previous = blobs.put(id, copy)
        totalSize += copy.size - (previous?.size ?: 0)
        return true
    }

    override fun get(id: BlockIndex): ByteArray? = blobs[id]?.copyOf()

    override fun delete(id: BlockIndex) {
        println("blob store delete $id")
        val removed = blobs.remove(id)
        if (removed != null) {
            totalSize -= removed.size
        }
    }

    override fun exists(id: BlockIndex): Boolean = blobs.containsKey(id)

    override fun blobsCount(): Int {
        return blobs.size
    }

    override fun totalSize(): Long {
        return totalSize
    }
}
