package com.lunapad.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE deleted = 0 ORDER BY pinned DESC, updatedAt DESC")
    fun observeAll(): Flow<List<Note>>

    @Query(
        """SELECT notes.* FROM notes JOIN notes_fts ON notes.rowId = notes_fts.rowid
           WHERE notes_fts MATCH :match AND notes.deleted = 0
           ORDER BY notes.pinned DESC, notes.updatedAt DESC"""
    )
    fun search(match: String): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE uuid = :uuid LIMIT 1")
    suspend fun get(uuid: String): Note?

    @Query("SELECT * FROM notes WHERE deleted = 0 ORDER BY createdAt")
    suspend fun all(): List<Note>

    @Upsert
    suspend fun upsert(note: Note): Long

    @Query("UPDATE notes SET deleted = 1, updatedAt = :now WHERE uuid = :uuid")
    suspend fun softDelete(uuid: String, now: Long)

    @Query("UPDATE notes SET pinned = NOT pinned, updatedAt = :now WHERE uuid = :uuid")
    suspend fun togglePin(uuid: String, now: Long)

    @Query("UPDATE notes SET deleted = 0, updatedAt = :now WHERE uuid = :uuid")
    suspend fun restore(uuid: String, now: Long)
}
