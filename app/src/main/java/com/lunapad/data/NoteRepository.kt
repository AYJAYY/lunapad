package com.lunapad.data

import kotlinx.coroutines.flow.Flow
import java.util.UUID

class NoteRepository(private val dao: NoteDao, private val onLocalChange: () -> Unit = {}) {

    fun notes(query: String): Flow<List<Note>> {
        val match = toFtsMatch(query)
        return if (match == null) dao.observeAll() else dao.search(match)
    }

    suspend fun get(uuid: String) = dao.get(uuid)
    fun observe(uuid: String) = dao.observe(uuid)

    /** Creates or updates a note's body. Returns without saving if blank and new. */
    suspend fun save(uuid: String, body: String) {
        val now = System.currentTimeMillis()
        val existing = dao.get(uuid)
        if (existing == null) {
            if (body.isBlank()) return
            dao.upsert(Note(uuid = uuid, body = body, createdAt = now, updatedAt = now))
        } else if (existing.body != body) {
            if (body.isBlank()) dao.softDelete(uuid, now)
            else dao.upsert(existing.copy(body = body, updatedAt = now, deleted = false, dirty = true))
        } else return
        onLocalChange()
    }

    suspend fun all() = dao.all()

    /** Merges notes from a backup: new ids are added, existing ones are replaced if the backup is newer, and deleted ones are brought back. */
    suspend fun importNotes(notes: List<Note>): Int {
        var changed = 0
        for (n in notes) {
            val existing = dao.get(n.uuid)
            when {
                existing == null -> { dao.upsert(n.copy(rowId = 0, deleted = false, syncRev = 0, dirty = true)); changed++ }
                existing.deleted || n.updatedAt > existing.updatedAt -> {
                    dao.upsert(n.copy(rowId = existing.rowId, deleted = false, syncRev = existing.syncRev, dirty = true)); changed++
                }
            }
        }
        if (changed > 0) onLocalChange()
        return changed
    }

    suspend fun togglePin(uuid: String) { dao.togglePin(uuid, System.currentTimeMillis()); onLocalChange() }
    suspend fun delete(uuid: String) { dao.softDelete(uuid, System.currentTimeMillis()); onLocalChange() }
    suspend fun restore(uuid: String) { dao.restore(uuid, System.currentTimeMillis()); onLocalChange() }

    companion object {
        fun newId(): String = UUID.randomUUID().toString()

        /** Turns "foo bar" into `foo* bar*` (prefix search, every term must match). */
        fun toFtsMatch(query: String): String? {
            val terms = query.split(Regex("\\s+")).map { t -> t.filter { it.isLetterOrDigit() } }.filter { it.isNotEmpty() }
            return if (terms.isEmpty()) null else terms.joinToString(" ") { "$it*" }
        }
    }
}
