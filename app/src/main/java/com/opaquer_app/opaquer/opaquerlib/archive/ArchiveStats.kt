package com.opaquer_app.opaquerlib.archive

import com.opaquer_app.opaquerlib.core.BlobRef
import com.opaquer_app.opaquerlib.core.DataBlock
import com.opaquer_app.opaquerlib.core.UserdataBlock
import com.opaquer_app.opaquerlib.core.UserdataCodec

enum class FileCategory { IMAGES, VIDEOS, AUDIO, DOCUMENTS, OTHER }

private fun category(type: String): FileCategory {
    val mime = type.substringBefore(';').trim().lowercase()
    return when (mime.substringBefore('/')) {
        "image" -> FileCategory.IMAGES
        "video" -> FileCategory.VIDEOS
        "audio" -> FileCategory.AUDIO
        "text" -> FileCategory.DOCUMENTS
        else -> if (mime in setOf("application/pdf", "application/rtf", "application/msword",
                "application/epub+zip", "application/vnd.ms-excel", "application/vnd.ms-powerpoint") ||
            mime.startsWith("application/vnd.openxmlformats-officedocument.") ||
            mime.startsWith("application/vnd.oasis.opendocument.")) FileCategory.DOCUMENTS
        else FileCategory.OTHER
    }
}

data class FileTotals(val count: Int, val bytes: Long)

data class ArchiveStats(
    val capacity: Int,
    val metadataBytes: Long,
    val inlineBytes: Long,
    val externalBytes: Long,
    val previewCount: Int,
    val folderCount: Int,
    val categories: Map<FileCategory, FileTotals>,
    val blockSize: Int,
    val maxFileSize: Int,
    val version: Long,
    val unsaved: Boolean,
    val pendingDeletes: Int,
    val blobCount: Int,
    val storedBytes: Long,
    val publishedFileBytes: Long
) {
    val fileCount = categories.values.sumOf { it.count }
    val fileBytes = categories.values.sumOf { it.bytes }
    val usedBytes = metadataBytes + inlineBytes
    val freeBytes = (capacity - usedBytes).coerceAtLeast(0)
    val overflowBytes = (usedBytes - capacity).coerceAtLeast(0)
}

internal fun archiveStats(
    block: UserdataBlock, capacity: Int, blockSize: Int, maxFileSize: Int,
    version: Long, unsaved: Boolean, pendingDeletes: Int, blobCount: Int,
    storedBytes: Long, publishedFileBytes: Long
): ArchiveStats {
    val folders = mutableSetOf<String>()
    fun includeParents(path: String) {
        var current = path
        while (current.length > 1 && folders.add(current)) {
            current = current.substringBeforeLast('/')
        }
    }
    block.folders.forEach(::includeParents)
    val previews = block.files.mapNotNull { it.preview?.blobRef }
    val inline = previews.filterIsInstance<BlobRef.Local>().distinctBy { it.objectId }
    val categories = block.files.groupBy {
        includeParents(it.path)
        category(it.type)
    }.mapValues { (_, files) -> FileTotals(files.size, files.sumOf { it.size.toLong() }) }

    // The empty object table already includes its header. Each live preview adds one entry.
    val metadata = UserdataCodec.encode(block).size + inline.size.toLong() * DataBlock.ENTRY_BYTES
    return ArchiveStats(
        capacity, metadata, inline.sumOf { it.length.toLong() },
        previews.filterIsInstance<BlobRef.Remote>().sumOf { it.length.toLong() },
        previews.size, folders.size, categories, blockSize, maxFileSize, version,
        unsaved, pendingDeletes, blobCount, storedBytes, publishedFileBytes
    )
}
