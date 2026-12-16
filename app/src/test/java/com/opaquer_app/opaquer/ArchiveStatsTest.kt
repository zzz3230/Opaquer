package com.opaquer_app.opaquer

import com.opaquer_app.opaquerlib.archive.*
import com.opaquer_app.opaquerlib.crypto.KeySchedule
import com.opaquer_app.opaquerlib.crypto.BlobSealer
import com.opaquer_app.opaquerlib.crypto.CryptoSuite
import com.opaquer_app.opaquerlib.crypto.JdkChaCha20Poly1305
import com.opaquer_app.opaquerlib.store.InMemoryBlobStore
import org.junit.Assert.*
import org.junit.Test

class ArchiveStatsTest {
    private val store = InMemoryBlobStore()
    private val crypto = CryptoSuite(JdkChaCha20Poly1305(), { _, _, _ -> error("unused") })
    private val config = ArchiveConfig(blockSize = 1024, maxSequenceNumber = 128)
    private val key = ByteArray(32)
    private val archive = Archive.create(store, crypto, key, config = config)

    @Test fun emptyAndNestedFolders() {
        val empty = archive.getStats()
        assertEquals(0, empty.fileCount)
        assertEquals(0, empty.folderCount)
        assertEquals(empty.capacity.toLong(), empty.usedBytes + empty.freeBytes)
        assertFalse(empty.unsaved)
        archive.createFolder("/a/b")
        archive.createFolder("/a/empty")
        archive.put("/a/b/c", "тест", "application/pdf", ByteArray(12))
        archive.put("/", "music", "audio/mp4", ByteArray(10))
        val stats = archive.getStats()
        assertEquals(4, stats.folderCount)
        assertEquals(2, stats.fileCount)
        assertEquals(22L, stats.fileBytes)
        assertEquals(FileTotals(1, 12), stats.categories[FileCategory.DOCUMENTS])
        assertEquals(0, stats.previewCount)
        assertTrue(stats.unsaved)
        archive.publish()
        assertEquals(stats.usedBytes, archive.getStats().usedBytes)
        assertEquals(22L, archive.getStats().publishedFileBytes)
    }

    @Test fun previewRelocationDoesNotRunDuringMeasurement() {
        val preview = PreviewInput("image/jpeg", ByteArray(420))
        repeat(2) { archive.put("/", "photo$it", "image/png", ByteArray(8), preview) }
        val stats = archive.getStats()
        assertEquals(840L, stats.inlineBytes)
        assertEquals(0L, stats.freeBytes)
        assertTrue(stats.overflowBytes > 0)
        assertEquals(1, store.blobsCount())
        assertEquals(stats, archive.getStats())
        archive.publish()
        val saved = Archive.open(store, crypto, key, config = config).getStats()
        val keys = KeySchedule(key)
        val id = keys.userdataId(saved.version)
        val sealer = BlobSealer(crypto.aead, crypto.random, config.blockSize)
        val decoded = sealer.open(id, keys.userdataBlobKey(id), store.get(id)!!)
        assertEquals(decoded.payload.size.toLong(), saved.usedBytes)
        assertEquals(420L, saved.inlineBytes)
        assertEquals(420L, saved.externalBytes)
        assertEquals(2, saved.previewCount)
        assertEquals(0L, saved.overflowBytes)
        assertFalse(saved.unsaved)
        archive.delete("/", "photo1")
        archive.delete("/", "photo0")
        assertEquals(0L, archive.getStats().inlineBytes)
        assertEquals(1, archive.getStats().pendingDeletes)
    }
}
