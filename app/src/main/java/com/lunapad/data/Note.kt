package com.lunapad.data

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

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
) {
    /** First line of the note, shown larger in the editor and as the row title in the list. */
    val title: String get() = titleOf(body)
    /** The next couple of lines, as plain text (no Markdown symbols). */
    val preview: String
        get() = body.lineSequence().drop(1).map { plain(it.trim().replace(Regex("^([#>-]+ |[☐☑] )"), "")) }
            .filter { it.isNotBlank() }.take(2).joinToString("  ")

    companion object {
        fun titleOf(body: String) = plain(body.lineSequence().first().trim().trimStart('#', ' ')).trim().ifBlank { "New note" }

        private val inlineMarks = listOf(
            Regex("""\*\*(.*?)\*\*"""), Regex("""~~(.*?)~~"""), Regex("""`([^`]*)`"""),
            Regex("""(?<![*\w])\*(?!\*)(.+?)(?<!\*)\*(?![*\w])"""), Regex("""(?<!\w)_([^_]*)_(?!\w)"""),
        )
        /** Strips inline Markdown (bold, italic, strike, code) down to its text. */
        fun plain(s: String) = inlineMarks.fold(s) { acc, re -> re.replace(acc, "$1") }
    }
}

@Fts4(contentEntity = Note::class)
@Entity(tableName = "notes_fts")
data class NoteFts(val body: String)
