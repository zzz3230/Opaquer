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
//
//object ArchiveSession {
//
//    private var archive: Archive? = null
//
//    fun createArchive(password: CharArray) {
//        val coldKey = ByteArray(32) // Archive.newKey(crypto.random)
//        val rootKey = Archive.deriveRootKey(crypto, coldKey, password)
//        archive = Archive.create(demoBlobStore, crypto, rootKey)
//    }
//
//    fun openArchive(password: CharArray, coldKey: ByteArray) {
//        val rootKey = Archive.deriveRootKey(crypto, coldKey, password)
//        archive = Archive.open(demoBlobStore, crypto, rootKey)
//    }
//
//    fun addFile(fileName: String, bytes: ByteArray) {
//        val archive = if (archive == null) {
//            throw Exception("Archive is not open")
//        } else {
//            archive!!
//        }
//
//        val preview = PreviewInput("image/jpeg", createThumbnail(bytes))
//
//        archive.put(
//            "/", fileName, "image/png",
//            content = bytes,
//            preview = preview
//        )
//
//        println("Added file $fileName")
//    }
//
//    fun getFiles(): List<ArchiveFile> {
//        val archive = if (archive == null) {
//            throw Exception("Archive is not open")
//        } else {
//            archive!!
//        }
//
//
//        return archive.list().files.map {
//
//            val preview = if (it.preview == null) null
//            else {
//                val bytes = archive.readPreview(it.path, it.name)!!
//                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
//                    ?.asImageBitmap()
//
//                if(bitmap != null)
//                    ArchiveFilePreview(BitmapPainter(bitmap))
//                else
//                    null
//            }
//
//
//            ArchiveFile(
//                fileName = it.name,
//                preview = preview,
//                type = it.type,
//                size = it.size.toLong()
//            )
//        }
//    }
//
//    fun getFile(fileName: String): ByteArray {
//        val archive = if (archive == null) {
//            throw Exception("Archive is not open")
//        } else {
//            archive!!
//        }
//
//        return archive.read("/", fileName)
//    }
//
//
//    fun isArchiveOpen(): Boolean {
//        return archive != null
//    }
//
//    fun getArchiveName(): String {
//        return archive!!.containerName
//    }
//
//    fun closeArchive(): Long {
//        val ver = archive!!.publish()
//        archive = null
//        return ver.sequenceNumber
//    }
//}
