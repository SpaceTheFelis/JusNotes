package com.jusdots.jusnotes.utils

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.jusdots.jusnotes.data.Note
import com.jusdots.jusnotes.data.VaultFolder
import java.security.MessageDigest

/** Writes Room notes to a user-selected local SAF directory as ordinary Markdown files. */
class MarkdownVaultStore(private val context: Context) {
    data class ExternalEdit(val content: String, val modifiedAt: Long, val isEdited: Boolean)

    fun readExternalEdit(note: Note, rootUri: String): ExternalEdit? = runCatching {
        val relativePath = note.vaultFilePath ?: return null
        val root = DocumentFile.fromTreeUri(context, Uri.parse(rootUri)) ?: return null
        val parts = relativePath.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) return null
        var directory = root
        for (part in parts.dropLast(1)) {
            directory = directory.findFile(part)?.takeIf { it.isDirectory } ?: return null
        }
        val file = directory.findFile(parts.last()) ?: return null
        val modifiedAt = file.lastModified()
        val raw = context.contentResolver.openInputStream(file.uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: return null
        val marker = raw.indexOf("\n---\n")
        if (!raw.startsWith("---\n") || marker < 0) return null
        val content = raw.substring(marker + 5).removePrefix("\n")
        val storedHash = Regex("(?m)^jusnotes-content-sha256: ([a-f0-9]{64})$").find(raw)?.groupValues?.get(1)
        ExternalEdit(content, modifiedAt, storedHash != contentHash(content))
    }.getOrNull()

    fun ensureDirectories(rootUri: String, folders: List<VaultFolder>) {
        runCatching {
            val root = DocumentFile.fromTreeUri(context, Uri.parse(rootUri)) ?: return
            val byId = folders.associateBy { it.id }
            folders.forEach { folder ->
                val segments = mutableListOf<String>()
                val seen = mutableSetOf<Int>()
                var current: VaultFolder? = folder
                while (current != null && seen.add(current.id)) {
                    segments.add(safeSegment(current.name))
                    current = current.parentId?.let(byId::get)
                }
                var directory = root
                for (segment in segments.asReversed()) {
                    directory = directory.findFile(segment)?.takeIf { it.isDirectory }
                        ?: directory.createDirectory(segment)
                        ?: return
                }
            }
        }
    }

    fun delete(relativePath: String, rootUri: String) {
        runCatching {
            DocumentFile.fromTreeUri(context, Uri.parse(rootUri))?.let { deleteRelative(it, relativePath) }
        }
    }

    fun sync(note: Note, rootUri: String, folders: List<VaultFolder>): String? = runCatching {
        val root = DocumentFile.fromTreeUri(context, Uri.parse(rootUri)) ?: return null
        val folderById = folders.associateBy { it.id }
        val segments = mutableListOf<String>()
        val seen = mutableSetOf<Int>()
        var parent = note.folderId?.let(folderById::get)
        while (parent != null && seen.add(parent.id)) {
            segments.add(safeSegment(parent.name))
            parent = parent.parentId?.let(folderById::get)
        }
        var directory = root
        for (segment in segments.asReversed()) {
            directory = directory.findFile(segment)?.takeIf { it.isDirectory }
                ?: directory.createDirectory(segment)
                ?: return null
        }

        val title = note.title.trim().ifBlank { "Untitled" }
        val slug = safeSegment(title).take(72)
        var fileName = "$slug.md"
        var relativePath = (segments.asReversed() + fileName).joinToString("/")
        if (directory.findFile(fileName) != null && note.vaultFilePath != relativePath) {
            fileName = "$slug--${note.id}.md"
            relativePath = (segments.asReversed() + fileName).joinToString("/")
        }
        val file = directory.findFile(fileName) ?: directory.createFile("text/markdown", fileName) ?: return null
        val yamlTitle = title.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ")
        val yamlTags = note.tags.map { it.replace("\"", "").replace(",", "").replace("\n", " ") }
        val frontmatter = buildString {
            append("---\ntitle: \"").append(yamlTitle).append("\"\n")
            if (yamlTags.isNotEmpty()) append("tags: [").append(yamlTags.joinToString(", ") { "\"$it\"" }).append("]\n")
            append("jusnotes-id: ").append(note.id).append('\n')
            append("jusnotes-content-sha256: ").append(contentHash(note.content)).append("\n---\n\n")
        }
        context.contentResolver.openOutputStream(file.uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
            it.write(frontmatter)
            it.write(note.content)
        } ?: return null
        if (note.vaultFilePath != null && note.vaultFilePath != relativePath) {
            deleteRelative(root, note.vaultFilePath)
        }
        relativePath
    }.getOrNull()

    private fun deleteRelative(root: DocumentFile, relativePath: String) {
        val parts = relativePath.split('/').filter { it.isNotBlank() }
        if (parts.isEmpty()) return
        var directory = root
        for (part in parts.dropLast(1)) {
            directory = directory.findFile(part)?.takeIf { it.isDirectory } ?: return
        }
        directory.findFile(parts.last())?.delete()
    }

    private fun safeSegment(value: String): String = value
        .replace(Regex("[\\u0000-\\u001F<>:\"/\\\\|?*]"), "_")
        .trim().trimEnd('.')
        .ifBlank { "Untitled" }

    private fun contentHash(content: String): String = MessageDigest.getInstance("SHA-256")
        .digest(content.toByteArray(Charsets.UTF_8))
        .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }
}
