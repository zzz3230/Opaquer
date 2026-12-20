package com.opaquer_app.opaquer

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

class ShareReceiverActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val files = intent.sharedFilesOrNull()
            if (files == null) {
                Toast.makeText(this, "No supported files to import", Toast.LENGTH_SHORT).show()
                return
            }

            // Start our own task without inheriting the sender's document or task flags.
            val target = Intent(this, MainActivity::class.java).apply {
                action = if (files.uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION
                // Attach every URI to the receiving activity's grant before this one finishes.
                clipData = ClipData.newRawUri("Shared files", files.uris.first()).apply {
                    for (i in 1 until files.uris.size) addItem(ClipData.Item(files.uris[i]))
                }
                files.note?.let { putExtra(Intent.EXTRA_TEXT, it) }
            }
            startActivity(target)
        } catch (_: SecurityException) {
            Toast.makeText(this, "Cannot access shared files", Toast.LENGTH_SHORT).show()
        } finally {
            finish()
        }
    }
}
