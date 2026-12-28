package com.jusdots.jusnotes.utils

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.jusdots.jusnotes.data.ChecklistItem
import com.jusdots.jusnotes.data.Note
import com.jusdots.jusnotes.data.VaultFolder
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupUtils {

    private val gson = Gson()

    fun exportNotesToDirectory(
        context: Context,
        uriString: String,
        notes: List<Note>,
        folders: List<VaultFolder> = emptyList()
    ): Boolean {
        return try {
            val rootUri = Uri.parse(uriString)
            val rootDoc = DocumentFile.fromTreeUri(context, rootUri) ?: return false
            
            if (!rootDoc.exists() || !rootDoc.canWrite()) return false

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val backupDirName = "JusNotes_Backup_$timestamp"
            val backupDir = rootDoc.createDirectory(backupDirName) ?: return false

            // Export all notes to the root of the backup directory
            notes.forEach { note ->
                saveNoteToFile(context, backupDir, note)
            }

            // Also export a JSON manifest for full restore
            val jsonFileName = "backup_manifest.json"
            val jsonFile = backupDir.createFile("application/json", jsonFileName)
            jsonFile?.let { file ->
                val manifest = BackupManifest(notes = notes, folders = folders)
                context.contentResolver.openOutputStream(file.uri)?.use { outputStream ->
                    outputStream.write(gson.toJson(manifest).toByteArray())
                }
            }

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun saveNoteToFile(context: Context, parentDir: DocumentFile, note: Note) {
        val fileName = "${note.title.replace("/", "_").ifBlank { "Untitled" }}.txt"
        val file = parentDir.createFile("text/plain", fileName) ?: return
        
        val content = buildString {
            append("Title: ${note.title}\n")
            append("Date: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(note.timestamp))}\n")
            append("---------------------------\n\n")
            
            if (note.isChecklist) {
                note.checklist.forEach { item ->
                    append("${if (item.isChecked) "[x]" else "[ ]"} ${item.text}\n")
                }
            } else {
                append(note.content)
            }
        }

        context.contentResolver.openOutputStream(file.uri)?.use { outputStream ->
            outputStream.write(content.toByteArray())
        }
    }

    // ─── Import Logic ───────────────────────────────────────────

    /**
     * Import notes from a list of file URIs. Supports .txt, .md, and .json files.
     * Returns a list of Note objects ready for insertion.
     */
    fun importNotesFromUris(context: Context, uris: List<Uri>): ImportData {
        val notes = mutableListOf<Note>()
        val folders = linkedMapOf<Int, VaultFolder>()
        for (uri in uris) {
            try {
                val fileName = getFileName(context, uri) ?: "Untitled"
                val extension = fileName.substringAfterLast('.', "txt").lowercase()
                val content = readFileContent(context, uri)

                when (extension) {
                    "json" -> {
                        val imported = parseJsonBackup(content)
                        notes.addAll(imported.notes)
                        imported.folders.forEach { folders.putIfAbsent(it.id, it) }
                    }
                    "md", "txt" -> {
                        val title = fileName.substringBeforeLast('.')
                        // Detect checklist pattern
                        val lines = content.lines()
                        val isChecklist = lines.any { it.trimStart().startsWith("[ ]") || it.trimStart().startsWith("[x]") }
                        
                        if (isChecklist) {
                            val checklistItems = lines.filter { 
                                it.trimStart().startsWith("[ ]") || it.trimStart().startsWith("[x]")
                            }.map { line ->
                                val trimmed = line.trimStart()
                                val checked = trimmed.startsWith("[x]")
                                val text = trimmed.removePrefix("[x]").removePrefix("[ ]").trim()
                                ChecklistItem(text = text, isChecked = checked)
                            }
                            notes.add(Note(
                                title = title,
                                content = "",
                                isChecklist = true,
                                checklist = checklistItems
                            ))
                        } else {
                            notes.add(Note(
                                title = title,
                                content = content
                            ))
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return ImportData(notes, folders.values.toList())
    }

    private fun parseJsonBackup(json: String): ImportData {
        return try {
            // Try BackupManifest format first
            val manifest = gson.fromJson(json, BackupManifest::class.java)
            val importedNotes = manifest.notes.orEmpty().map { note ->
                note.copy(isDeleted = false, deletedTimestamp = null, vaultFilePath = null)
            }
            ImportData(importedNotes, manifest.folders.orEmpty())
        } catch (e: Exception) {
            try {
                // Try raw list of notes — R8-safe via getParameterized
                val listType = TypeToken.getParameterized(List::class.java, Note::class.java).type
                val notes: List<Note> = gson.fromJson(json, listType)
                ImportData(notes.map { it.copy(folderId = null, vaultFilePath = null) }, emptyList())
            } catch (e2: Exception) {
                ImportData(emptyList(), emptyList())
            }
        }
    }

    private fun readFileContent(context: Context, uri: Uri): String {
        return context.contentResolver.openInputStream(uri)?.use { inputStream ->
            BufferedReader(InputStreamReader(inputStream)).readText()
        } ?: ""
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var name: String? = null
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIndex >= 0) {
                name = cursor.getString(nameIndex)
            }
        }
        return name
    }

    data class BackupManifest(
        val notes: List<Note> = emptyList(),
        val folders: List<VaultFolder>? = emptyList()
    )

    data class ImportData(val notes: List<Note>, val folders: List<VaultFolder>)
}
