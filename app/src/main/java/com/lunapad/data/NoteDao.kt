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

    @Query("SELECT * FROM notes WHERE uuid = :uuid LIMIT 1")
    fun observe(uuid: String): Flow<Note?>

    // ---- Sync

    @Query("SELECT * FROM notes WHERE dirty = 1")
    suspend fun dirtyNotes(): List<Note>

    @Query("SELECT COUNT(*) FROM notes WHERE dirty = 1")
    fun observeDirtyCount(): Flow<Int>

    @Query("UPDATE notes SET syncRev = :rev WHERE uuid = :uuid")
    suspend fun setSyncRev(uuid: String, rev: Long)

    /** After signing out: everything is unsynced again, so a later sign-in uploads (and merges) it all. */
    @Query("UPDATE notes SET syncRev = 0, dirty = 1")
    suspend fun resetSync()

    @Query("UPDATE notes SET deleted = 1, updatedAt = :now, dirty = 1 WHERE uuid = :uuid")
    suspend fun softDelete(uuid: String, now: Long)

    @Query("UPDATE notes SET pinned = NOT pinned, updatedAt = :now, dirty = 1 WHERE uuid = :uuid")
    suspend fun togglePin(uuid: String, now: Long)

    @Query("UPDATE notes SET deleted = 0, updatedAt = :now, dirty = 1 WHERE uuid = :uuid")
    suspend fun restore(uuid: String, now: Long)
}
