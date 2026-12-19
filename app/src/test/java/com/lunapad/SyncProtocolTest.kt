package com.lunapad

import com.lunapad.data.Note
import com.lunapad.sync.ApplyAction
import com.lunapad.sync.SyncProtocol
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class SyncProtocolTest {
    private fun note(updated: Long = 10, dirty: Boolean = true, rev: Long = 3) =
        Note(uuid = "aaaaaaaa-1", body = "Hi\n**there**", pinned = true, createdAt = 1, updatedAt = updated, syncRev = rev, dirty = dirty)

    @Test fun requestCarriesBaseRev() {
        val o = JSONObject(SyncProtocol.request(7, listOf(note())))
        assertEquals(7, o.getLong("since"))
        val c = o.getJSONArray("changes").getJSONObject(0)
        assertEquals("aaaaaaaa-1", c.getString("id"))
        assertEquals("Hi\n**there**", c.getString("body"))
        assertEquals(3, c.getLong("baseRev"))
        assertTrue(c.getBoolean("pinned"))
        assertFalse(c.getBoolean("deleted"))
    }

    @Test fun parsesResponse() {
        val r = SyncProtocol.response(
            """{"rev":9,"results":[{"id":"a","status":"accepted","rev":8},{"id":"b","status":"conflict","copyId":"c","rev":5}],
               "notes":[{"id":"a","body":"x","pinned":false,"deleted":true,"created":1,"updated":2,"rev":8}]}"""
        )
        assertEquals(9, r.rev)
        assertEquals(setOf("a"), r.accepted)
        assertEquals(1, r.conflicts)
        val n = SyncProtocol.toNote(r.notes.single(), rowId = 4)
        assertEquals(4, n.rowId); assertTrue(n.deleted); assertFalse(n.dirty); assertEquals(8, n.syncRev)
    }

    @Test fun applyRules() {
        // Clean or unknown: take the server's.
        assertEquals(ApplyAction.Overwrite, SyncProtocol.decide(null, null, false))
        assertEquals(ApplyAction.Overwrite, SyncProtocol.decide(note(dirty = false), null, false))
        // Sent and untouched since: the server's answer is the truth (accepted or conflict-resolved).
        assertEquals(ApplyAction.Overwrite, SyncProtocol.decide(note(updated = 10), 10, true))
        assertEquals(ApplyAction.Overwrite, SyncProtocol.decide(note(updated = 10), 10, false))
        // Edited again while the request was out.
        assertEquals(ApplyAction.Rebase, SyncProtocol.decide(note(updated = 11), 10, true))
        assertEquals(ApplyAction.Keep, SyncProtocol.decide(note(updated = 11), 10, false))
        // Changed here but not sent (it changed after the request was built): keep it.
        assertEquals(ApplyAction.Keep, SyncProtocol.decide(note(), null, false))
    }
}
