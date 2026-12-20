package com.opaquer_app.opaquer

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri

internal data class SharedFiles(val uris: List<Uri>, val note: String?)

internal fun Intent.sharedFilesOrNull(): SharedFiles? = try {
    sharedFiles()
} catch (_: RuntimeException) {
    // Exported activities can receive malformed parcelables.
    null
}

@Suppress("DEPRECATION")
internal fun Intent.sharedFiles(): SharedFiles? {
    if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return null

    // Senders may mirror extras in ClipData or supply only ClipData.
    val items = clipData?.let { clip -> List(clip.itemCount) { clip.getItemAt(it) } }.orEmpty()
    val streams = when (val value = extras?.get(Intent.EXTRA_STREAM)) {
        is Uri -> listOf(value)
        is List<*> -> value.filterIsInstance<Uri>()
        else -> emptyList()
    }.ifEmpty { items.mapNotNull { it.uri } }
    if (streams.isEmpty() || streams.any { it.scheme != ContentResolver.SCHEME_CONTENT }) return null

    val note = if (streams.size == 1) {
        val texts = when (val value = extras?.get(Intent.EXTRA_TEXT)) {
            is CharSequence -> listOf(value)
            is List<*> -> value.filterIsInstance<CharSequence>()
            else -> emptyList()
        }
        val clipTexts = items.mapNotNull { it.text }
        val candidates = texts.ifEmpty { clipTexts }
        candidates.singleOrNull()?.toString()?.takeIf { text ->
            text.isNotBlank() && clipTexts.size <= 1 && clipTexts.all { it.toString() == text }
        }
    } else null
    return SharedFiles(streams, note)
}
