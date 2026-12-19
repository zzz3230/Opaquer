package com.opaquer_app.opaquer

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.archive.PreviewInput
import com.opaquer_app.opaquerlib.core.BlobType
import com.opaquer_app.opaquerlib.crypto.CryptoSuite
import com.opaquer_app.opaquerlib.crypto.JdkChaCha20Poly1305
import com.opaquer_app.opaquerlib.store.BlobStore
import com.opaquer_app.opaquerlib.store.InMemoryBlobStore
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec


object ArchiveSession {
    var archive: Archive? = null
}
