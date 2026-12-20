package com.opaquer_app.opaquer.storage

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.io.IOException

private val Context.archiveSettings by preferencesDataStore(name = "archive_settings")
private val folderKey = stringPreferencesKey("storage_tree_uri")
private const val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION

internal data class SelectedFolder(val name: String, val store: SafBlobStore)

class StoragePreferences(context: Context) {
    private val resolver = context.applicationContext.contentResolver
    private val settings = context.applicationContext.archiveSettings

    private suspend fun savedUri() = settings.data.first()[folderKey]?.let(Uri::parse)

    internal suspend fun restore(): SelectedFolder? = savedUri()?.let { open(it) }

    internal suspend fun clear() {
        val old = savedUri() ?: return
        settings.edit { it.remove(folderKey) }
        release(old)
    }

    private fun open(uri: Uri): SelectedFolder {
        if (resolver.persistedUriPermissions.none { it.uri == uri && it.isReadPermission && it.isWritePermission }) {
            throw IOException("Storage access lost. Select the folder again.")
        }
        val folder = SafFolder(resolver, uri)
        return SelectedFolder(folder.displayName(), SafBlobStore(folder))
    }

    internal suspend fun select(uri: Uri): SelectedFolder {
        val old = savedUri()
        val alreadyGranted = resolver.persistedUriPermissions.any { it.uri == uri }
        resolver.takePersistableUriPermission(uri, flags)
        val selected = try {
            val folder = open(uri)
            settings.edit { it[folderKey] = uri.toString() }
            folder
        } catch (e: Exception) {
            if (!alreadyGranted) release(uri)
            throw e
        }
        if (old != null && old != uri) release(old)
        return selected
    }

    private fun release(uri: Uri) {
        try {
            resolver.releasePersistableUriPermission(uri, flags)
        } catch (_: SecurityException) {
            // Access was already revoked.
        }
    }
}
