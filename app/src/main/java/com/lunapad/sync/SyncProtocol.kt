package com.lunapad.sync

import com.lunapad.data.Note
import org.json.JSONArray
import org.json.JSONObject

/** A note as the server returns it. */
data class RemoteNote(
    val id: String, val body: String, val pinned: Boolean, val deleted: Boolean,
    val created: Long, val updated: Long, val rev: Long,
)

data class SyncResponse(val rev: Long, val notes: List<RemoteNote>, val accepted: Set<String>, val conflicts: Int)

/** What to do with one note the server sent back. */
sealed interface ApplyAction {
    /** Take the server's version as the local one (synced, not dirty). */
    data object Overwrite : ApplyAction
    /** Local edits made after sending were built on a version the server accepted: rebase them onto it. */
    data object Rebase : ApplyAction
    /** Keep the local edits as they are; they go out next time against their old base. */
    data object Keep : ApplyAction
}

/**
 * The /api/sync exchange (see server/src/sync.js): send changed notes with the revision each was based on,
 * receive everything newer than [since], including the outcome of what was sent.
 */
object SyncProtocol {
    fun request(since: Long, dirty: List<Note>): String = JSONObject()
        .put("since", since)
        .put("changes", JSONArray(dirty.map {
            JSONObject().put("id", it.uuid).put("body", it.body).put("pinned", it.pinned).put("deleted", it.deleted)
                .put("created", it.createdAt).put("updated", it.updatedAt).put("baseRev", it.syncRev)
        }))
        .toString()

    fun response(json: String): SyncResponse {
        val o = JSONObject(json)
        val notes = o.getJSONArray("notes").let { a ->
            (0 until a.length()).map { i ->
                val n = a.getJSONObject(i)
                RemoteNote(
                    n.getString("id"), n.getString("body"), n.optBoolean("pinned"), n.optBoolean("deleted"),
                    n.optLong("created"), n.optLong("updated"), n.getLong("rev"),
                )
            }
        }
        val results = o.optJSONArray("results") ?: JSONArray()
        val accepted = HashSet<String>(); var conflicts = 0
        for (i in 0 until results.length()) {
            val r = results.getJSONObject(i)
            when (r.optString("status")) { "accepted" -> accepted += r.getString("id"); "conflict" -> conflicts++ }
        }
        return SyncResponse(o.getLong("rev"), notes, accepted, conflicts)
    }

    /**
     * Decides how to apply a server note to the local copy.
     * [sentUpdated] is the local updatedAt at the moment it was sent (null if it wasn't sent).
     */
    fun decide(local: Note?, sentUpdated: Long?, accepted: Boolean): ApplyAction = when {
        local == null || !local.dirty -> ApplyAction.Overwrite
        sentUpdated != null && local.updatedAt == sentUpdated -> ApplyAction.Overwrite // unchanged since sending
        sentUpdated != null && accepted -> ApplyAction.Rebase // edited again while in flight
        else -> ApplyAction.Keep
    }

    fun toNote(r: RemoteNote, rowId: Long = 0) = Note(
        rowId = rowId, uuid = r.id, body = r.body, pinned = r.pinned, deleted = r.deleted,
        createdAt = r.created, updatedAt = r.updated, syncRev = r.rev, dirty = false,
    )
}
