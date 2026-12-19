package com.lunapad.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import com.lunapad.doc.MarkdownCodec

/** A note. The title is simply the first line of [body]. */
@Entity(tableName = "notes", indices = [Index(value = ["uuid"], unique = true)])
data class Note(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    /** Stable global id, used later for sync. */
    val uuid: String,
    val body: String = "",
    val pinned: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    /** Tombstone, so deletes can sync. */
    val deleted: Boolean = false,
    /** The server revision this copy is based on (0 = never synced). */
    @ColumnInfo(defaultValue = "0") val syncRev: Long = 0,
    /** Changed here since the last sync. Every local write sets it. */
    @ColumnInfo(defaultValue = "1") val dirty: Boolean = true,
) {
    /** First line of the note, shown larger in the editor and as the row title in the list. */
    val title: String get() = titleOf(body)
    /** The next couple of lines, as plain text (no Markdown symbols). */
    val preview: String
        get() = body.lineSequence().drop(1).map { MarkdownCodec.plainLine(it).trim() }
            .filter { it.isNotBlank() }.take(2).joinToString("  ")

    companion object {
        fun titleOf(body: String) = MarkdownCodec.plainLine(body.lineSequence().first()).trim().ifBlank { "New note" }
    }
}

@Fts4(contentEntity = Note::class)
@Entity(tableName = "notes_fts")
data class NoteFts(val body: String)
