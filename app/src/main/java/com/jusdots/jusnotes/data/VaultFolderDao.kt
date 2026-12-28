package com.jusdots.jusnotes.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultFolderDao {
    @Query("SELECT * FROM vault_folders ORDER BY sortOrder ASC, name COLLATE NOCASE ASC")
    fun observeFolders(): Flow<List<VaultFolder>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(folder: VaultFolder): Long

    @Delete
    suspend fun delete(folder: VaultFolder)

    @Query("UPDATE vault_folders SET name = :name, iconKey = :iconKey WHERE id = :id")
    suspend fun updateDetails(id: Int, name: String, iconKey: String)

    @Query("UPDATE vault_folders SET name = :name, parentId = :parentId WHERE id = :id")
    suspend fun updateLocation(id: Int, name: String, parentId: Int?)

    @Query("SELECT * FROM vault_folders WHERE id = :id")
    suspend fun getById(id: Int): VaultFolder?

    @Query("UPDATE notes SET folderId = :folderId, lastModified = :timestamp WHERE id = :noteId")
    suspend fun moveNote(noteId: Int, folderId: Int?, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE vault_folders SET parentId = :parentId WHERE id = :folderId")
    suspend fun moveFolder(folderId: Int, parentId: Int?)

    @Query("UPDATE vault_folders SET parentId = null WHERE parentId = :folderId")
    suspend fun detachChildren(folderId: Int)

    @Query("UPDATE notes SET folderId = null WHERE folderId = :folderId")
    suspend fun detachNotes(folderId: Int)
}
