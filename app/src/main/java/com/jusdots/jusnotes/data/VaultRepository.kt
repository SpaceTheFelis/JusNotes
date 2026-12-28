package com.jusdots.jusnotes.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class VaultRepository(private val folderDao: VaultFolderDao) {
    fun observeFolders(): Flow<List<VaultFolder>> = folderDao.observeFolders()
    suspend fun getFoldersSnapshot(): List<VaultFolder> = folderDao.observeFolders().first()
    suspend fun createFolder(name: String, parentId: Int?): Int {
        val uniqueName = uniqueName(name, parentId)
        return folderDao.insert(VaultFolder(name = uniqueName, parentId = parentId)).toInt()
    }

    suspend fun importFolder(folder: VaultFolder, parentId: Int?): Int {
        val uniqueName = uniqueName(folder.name, parentId)
        return folderDao.insert(folder.copy(id = 0, name = uniqueName, parentId = parentId)).toInt()
    }

    suspend fun moveNote(noteId: Int, folderId: Int?) = folderDao.moveNote(noteId, folderId)
    suspend fun moveFolder(folderId: Int, parentId: Int?) {
        val folder = folderDao.getById(folderId) ?: return
        val uniqueName = uniqueName(folder.name, parentId, folderId)
        folderDao.updateLocation(folderId, uniqueName, parentId)
    }
    suspend fun updateFolder(folder: VaultFolder) {
        val current = folderDao.getById(folder.id) ?: return
        val uniqueName = uniqueName(folder.name, current.parentId, folder.id)
        folderDao.updateDetails(folder.id, uniqueName, folder.iconKey)
    }
    suspend fun deleteFolder(folder: VaultFolder) {
        folderDao.detachChildren(folder.id)
        folderDao.detachNotes(folder.id)
        folderDao.delete(folder)
    }

    private suspend fun uniqueName(rawName: String, parentId: Int?, excludingId: Int? = null): String {
        val base = rawName.trim().ifBlank { "Untitled" }
        val siblings = getFoldersSnapshot()
            .filter { it.parentId == parentId && it.id != excludingId }
            .map { pathKey(it.name) }
            .toSet()
        if (pathKey(base) !in siblings) return base
        var suffix = 2
        while (pathKey("$base ($suffix)") in siblings) suffix++
        return "$base ($suffix)"
    }

    private fun pathKey(value: String): String = value
        .replace(Regex("[\\u0000-\\u001F<>:\"/\\\\|?*]"), "_")
        .trim().trimEnd('.')
        .ifBlank { "Untitled" }
        .lowercase()
}
