package com.lunapad

import com.lunapad.data.Backup
import com.lunapad.data.Note
import com.lunapad.data.NoteRepository
import org.junit.Assert.*
import org.junit.Test

class LogicTest {
    @Test fun ftsMatch() {
        assertEquals("foo* bar*", NoteRepository.toFtsMatch("  foo  bar! "))
        assertNull(NoteRepository.toFtsMatch("  "))
        assertNull(NoteRepository.toFtsMatch("\"*"))
    }
    @Test fun titleAndPreview() {
        val n = Note(uuid = "1", body = "# Groceries\n☐ milk\n\n- eggs\nbread", createdAt = 0, updatedAt = 0)
        assertEquals("Groceries", n.title); assertEquals("milk  eggs", n.preview)
        assertEquals("New note", Note(uuid = "2", body = "", createdAt = 0, updatedAt = 0).title)
    }
    @Test fun previewSkipsTableSyntax() {
        val n = Note(uuid = "1", body = "Plan\n| Day | **Where** |\n| --- | --- |\n1. go", createdAt = 0, updatedAt = 0)
        assertEquals("Day  Where  go", n.preview)
    }
    @Test fun backupRoundTripAndMerge() {
        val notes = listOf(Note(uuid = "a", body = "Hi\nthere", pinned = true, createdAt = 1, updatedAt = 2))
        assertEquals(notes.map { it.copy(rowId = 0) }, Backup.fromJson(Backup.toJson(notes)))
        assertThrows(IllegalArgumentException::class.java) { Backup.fromJson("nope") }
        assertThrows(IllegalArgumentException::class.java) { Backup.fromJson("{\"app\":\"Other\"}") }
    }
    @Test fun listShowsPlainText() {
        val n = Note(uuid = "1", body = "**Trip** plan\nPick up _gear_ and **book** the `cabin`\nescaped \\*star\\*", createdAt = 0, updatedAt = 0)
        assertEquals("Trip plan", n.title)
        assertEquals("Pick up gear and book the cabin  escaped *star*", n.preview)
    }
    @Test fun importsOlderAquaPadBackups() {
        val json = Backup.toJson(listOf(Note(uuid = "a", body = "Old", createdAt = 1, updatedAt = 2)))
        assert(json.contains("\"Lunapad\""))
        assertEquals("Old", Backup.fromJson(json.replace("\"Lunapad\"", "\"AquaPad\"")).single().body)
    }
}
