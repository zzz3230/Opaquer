package com.opaquer_app.opaquer

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import com.opaquer_app.opaquerlib.archive.PreviewInput
import com.opaquer_app.opaquerlib.core.CapacityException
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.UUID

internal data class ImportedFile(
    val name: String,
    val type: String,
    val content: ByteArray,
    val preview: PreviewInput?
)

private const val BINARY = "application/octet-stream"

internal fun resolveMimeType(
    reported: String?,
    name: String?,
    lookup: (String) -> String?
): String {
    val type = reported?.substringBefore(';')?.trim()?.lowercase()
    if (type != null && '/' in type && '*' !in type && type != BINARY) return type
    val extension = name?.substringAfterLast('.', "")?.lowercase()
    return if (extension.isNullOrBlank()) BINARY else lookup(extension) ?: BINARY
}

internal fun InputStream.readLimited(limit: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = read(buffer, 0, minOf(buffer.size, limit - output.size() + 1))
        if (count < 0) return output.toByteArray()
        if (count > limit - output.size()) throw CapacityException("File exceeds archive limit")
        output.write(buffer, 0, count)
    }
}

internal fun ContentResolver.readImport(uri: Uri, limit: Int): ImportedFile {
    // A content URI may end in an opaque database ID, even for a named document.
    val displayName = query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }?.takeIf { it.isNotBlank() }
    val mimeMap = MimeTypeMap.getSingleton()
    val type = resolveMimeType(getType(uri), displayName, mimeMap::getMimeTypeFromExtension)
    val name = displayName ?: run {
        val extension = mimeMap.getExtensionFromMimeType(type)
        "File-${UUID.randomUUID().toString().take(12)}" + (extension?.let { ".$it" } ?: "")
    }
    val bytes = openInputStream(uri)?.use { it.readLimited(limit) }
        ?: throw IOException("Cannot open file")
    val preview = if (type.startsWith("image/")) {
        createThumbnail(bytes)?.let { PreviewInput("image/jpeg", it) }
    } else null
    return ImportedFile(name, type, bytes, preview)
}
