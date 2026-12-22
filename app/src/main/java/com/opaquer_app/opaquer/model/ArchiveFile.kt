package com.opaquer_app.opaquer.model

import androidx.compose.ui.graphics.painter.Painter
import com.opaquer_app.opaquerlib.core.BlobType

data class ArchiveFile (
    val fileName: String,
    val preview: ArchiveFilePreview?,
    val type: BlobType,
    val size: Long,
    val note: String? = null,
)

data class ArchiveFilePreview(
    val painter: Painter
)
