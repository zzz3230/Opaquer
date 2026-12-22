package com.opaquer_app.opaquer.model

import com.opaquer_app.opaquerlib.archive.Archive
import com.opaquer_app.opaquerlib.core.ArchivePaths
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EntryAction(val label: String) { Rename("Rename"), Move("Move"), Note("Edit note") }
data class EntryEdit(val parent: String, val name: String, val folder: Boolean, val action: EntryAction,
    val note: String? = null)

internal enum class Decision { Replace, Skip, KeepBoth, Create }
internal data class Answer(val decision: Decision, val applyToAll: Boolean = false)
internal class EntryPrompt(val path: String, val create: Boolean = false,
    val replace: Boolean = false, val batch: Boolean = false) {
    val result = CompletableDeferred<Answer>()
}

// All requests are serialized by the archive mutex. UI answers never acquire it.
internal class EntryOperations {
    private val current = MutableStateFlow<EntryPrompt?>(null)
    val prompt = current.asStateFlow()

    private suspend fun ask(request: EntryPrompt): Answer {
        current.value = request
        return try { request.result.await() } finally { current.value = null }
    }

    inner class Conflicts(private val batch: Boolean) {
        private var remembered: Decision? = null

        suspend fun resolve(archive: Archive, parent: String, name: String, folder: Boolean = false): String? {
            val folders = archive.list(parent).folders
            val fileExists = archive.find(parent, name) != null
            if (!fileExists && name !in folders) return name
            val replace = !folder && fileExists && name !in folders
            val decision = remembered?.takeUnless { it == Decision.Replace && !replace }
                ?: ask(EntryPrompt(child(parent, name), replace = replace, batch = batch))
                    .also { if (it.applyToAll) remembered = it.decision }.decision
            return when (decision) {
                Decision.Skip -> null
                Decision.Replace -> name
                Decision.KeepBoth -> {
                    val split = name.lastIndexOf('.').takeIf { !folder && it > 0 } ?: name.length
                    val base = name.take(split)
                    val extension = name.drop(split)
                    generateSequence(1) { it + 1 }.map { "$base ($it)$extension" }
                        .first { it !in folders && archive.find(parent, it) == null }
                }
                Decision.Create -> error("Unexpected folder creation")
            }
        }
    }

    suspend fun edit(archive: Archive, entry: EntryEdit, input: String): String? {
        val (parent, name, folder, action) = entry
        if (action == EntryAction.Note) {
            if (folder) return "Notes are available for files only"
            val file = archive.find(parent, name) ?: return "File not found"
            if (file.note != entry.note) return "Note changed. Reopen the editor."
            archive.updateNote(parent, name, input)
            return null
        }
        val source = child(parent, name)
        val moving = action == EntryAction.Move
        if (input.isBlank()) return "Enter a name or path"
        if (moving && (!input.startsWith('/') || (input != "/" && input.drop(1).split('/').any { it.isBlank() })))
            return "Enter an absolute path such as /Photos"
        val target = if (moving) ArchivePaths.folder(input) else parent
        val requested = if (moving) name else ArchivePaths.name(input)
        if (target == parent && requested == name) return "Choose a different name or folder"
        if (folder && (target == source || target.startsWith("$source/")))
            return "Cannot move a folder into itself"
        if (folder && name !in archive.list(parent).folders) return "Folder not found"
        if (!folder && archive.find(parent, name) == null) return "File not found"

        var path = "/"
        var missing = false
        if (moving && target != "/") {
            for (part in target.drop(1).split('/')) {
                if (archive.find(path, part) != null) return "A file blocks this path"
                if (part !in archive.list(path).folders) {
                    missing = true
                    break
                }
                path = child(path, part)
            }
        }
        if (missing && ask(EntryPrompt(target, create = true)).decision != Decision.Create)
            return "Choose an existing folder"
        val finalName = Conflicts(false).resolve(archive, target, requested, folder) ?: return null
        if (folder) archive.moveFolder(source, child(target, finalName))
        else archive.move(parent, name, target, finalName, replace = true)
        if (missing) archive.createFolder(target)
        return null
    }

    private fun child(parent: String, name: String) = parent.trimEnd('/') + "/" + name
}
