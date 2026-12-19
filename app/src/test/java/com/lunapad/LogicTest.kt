package com.lunapad

import com.lunapad.data.Backup
import com.lunapad.data.Note
import com.lunapad.data.NoteRepository
import com.lunapad.ui.editor.*
import org.junit.Assert.*
import org.junit.Test

class LogicTest {
    @Test fun enterContinuesChecklist() {
        val r = continueList("☐ milk", "☐ milk\n", 7)
        assertEquals("☐ milk\n☐ ", r!!.first); assertEquals(9, r.second)
    }
    @Test fun enterOnEmptyItemEndsList() {
        val r = continueList("☐ milk\n☐ ", "☐ milk\n☐ \n", 10)
        assertEquals("☐ milk\n", r!!.first); assertEquals(7, r.second)
    }
    @Test fun enterContinuesBullet() {
        assertEquals("- a\n- ", continueList("- a", "- a\n", 4)!!.first)
    }
    @Test fun enterWithComposingWordFlushed() {
        assertEquals("- tent\n- ", continueList("- ten", "- tent\n", 7)!!.first)
    }
    @Test fun enterOnPlainLineUntouched() { assertNull(continueList("hi", "hi\n", 3)) }
    @Test fun toggleCheckboxFlips() {
        assertEquals("a\n☑ b", toggleCheckbox("a\n☐ b", 2))
        assertNull(toggleCheckbox("a\n☐ b", 4))
        assertNull(toggleCheckbox("plain", 0))
    }
    @Test fun toggleChecklistLine() {
        assertEquals("☐ x" to 3, toggleChecklistLine("x", 1))
        assertEquals("x" to 1, toggleChecklistLine("☐ x", 3))
    }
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
    @Test fun wrapAndUnwrap() {
        val w = wrapSelection("hello world", 0, 5, "**")
        assertEquals(Edit("**hello** world", 2, 7), w)
        assertEquals(Edit("hello world", 0, 5), wrapSelection(w.text, w.start, w.end, "**"))
        assertEquals(Edit("a**b", 3, 3).let { Edit("a****b", 3, 3) }, wrapSelection("ab", 1, 1, "**").let { Edit("a****b", it.start, it.end) })
    }
    @Test fun linePrefixToggle() {
        val e = toggleLinePrefix("one\ntwo", 0, 8, "- ")
        assertEquals("- one\n- two", e.text)
        assertEquals("one\ntwo", toggleLinePrefix(e.text, e.start, e.end, "- ").text)
        assertEquals("☐ one", toggleLinePrefix("- one", 2, 2, "☐ ").text)
        assertEquals("one", toggleLinePrefix("☑ one", 0, 0, "☐ ").text)
    }
    @Test fun headingCycle() {
        var e = cycleHeading("title", 5); assertEquals("# title", e.text)
        e = cycleHeading(e.text, e.start); assertEquals("## title", e.text)
        e = cycleHeading(e.text, e.start); assertEquals("### title", e.text)
        e = cycleHeading(e.text, e.start); assertEquals("title", e.text); assertEquals(5, e.start)
    }
    @Test fun backupRoundTripAndMerge() {
        val notes = listOf(Note(uuid = "a", body = "Hi\nthere", pinned = true, createdAt = 1, updatedAt = 2))
        assertEquals(notes.map { it.copy(rowId = 0) }, Backup.fromJson(Backup.toJson(notes)))
        assertThrows(IllegalArgumentException::class.java) { Backup.fromJson("nope") }
        assertThrows(IllegalArgumentException::class.java) { Backup.fromJson("{\"app\":\"Other\"}") }
    }
    @Test fun visualModeHidesSyntaxAndMapsCursor() {
        val text = "a **bc** d"
        val k = Markup.kinds(text)
        val shown = text.indices.filter { k[it] == Markup.VISIBLE }.map { text[it] }.joinToString("")
        assertEquals("a bc d", shown)
        val m = MarkupMapping(k)
        assertEquals(2, m.originalToTransformed(4))   // 'b' is the 3rd visible character
        assertEquals(2, m.transformedToOriginal(2))   // tap before "bc": typing stays outside the bold
        assertEquals(6, m.transformedToOriginal(4))   // tap after "bc": typing continues the bold
        // Heading syntax is skipped, so typing at the line start stays inside the heading.
        assertEquals(5, MarkupMapping(Markup.kinds("x\n## y")).transformedToOriginal(2))
        // An empty pair is invisible: that's the "type bold here" spot.
        assertEquals("ab", "a****b".let { t -> val kk = Markup.kinds(t); t.indices.filter { kk[it] == Markup.VISIBLE }.map { t[it] }.joinToString("") })
        // Nothing inside code counts as formatting.
        assertEquals(listOf(Kind.Code), Markup.parse("`a *b* c`").map { it.kind })
    }
    @Test fun boldButtonWithoutSelectionTogglesLikeAWordProcessor() {
        val on = wrapSelection("ab", 1, 1, "**")
        assertEquals(Edit("a****b", 3, 3), on)
        assertEquals(Edit("ab", 1, 1), wrapSelection(on.text, 3, 3, "**"))            // pressed again before typing: pair removed
        assertEquals(Edit("a**x**b", 6, 6), wrapSelection("a**x**b", 4, 4, "**"))      // after typing: step out of the bold
    }
    @Test fun selectingABoldWordAndPressingBoldUnbolds() {
        val text = "a **bc** d"
        val (s, e) = Markup.trimSelection(Markup.kinds(text), 2, 6)               // tap-selection covers "**bc"
        assertEquals(Edit("a bc d", 2, 4), wrapSelection(text, s, e, "**"))
    }
    @Test fun backspaceSkipsHiddenSyntax() {
        val k = { t: String -> Markup.kinds(t) }
        // After "**bc**|" backspace removes 'c', not a '*'.
        assertEquals(Edit("**b**", 3, 3), Markup.fixBackspace("**bc**", 6, "**bc*", 5, k("**bc**")))
        // In an empty pair, backspace removes the pair.
        assertEquals(Edit("ab", 1, 1), Markup.fixBackspace("a****b", 3, "a***b", 2, k("a****b")))
        // At the start of a heading, backspace turns it back into a normal line.
        assertEquals(Edit("x\ny", 2, 2), Markup.fixBackspace("x\n# y", 4, "x\n#y", 3, k("x\n# y")))
        // Ordinary backspace is left alone.
        assertNull(Markup.fixBackspace("abc", 3, "ab", 2, k("abc")))
    }
    @Test fun listShowsPlainText() {
        val n = Note(uuid = "1", body = "**Trip** plan\nPick up _gear_ and **book** the `cabin`", createdAt = 0, updatedAt = 0)
        assertEquals("Trip plan", n.title)
        assertEquals("Pick up gear and book the cabin", n.preview)
    }
    @Test fun importsOlderAquaPadBackups() {
        val json = Backup.toJson(listOf(Note(uuid = "a", body = "Old", createdAt = 1, updatedAt = 2)))
        assert(json.contains("\"Lunapad\""))
        assertEquals("Old", Backup.fromJson(json.replace("\"Lunapad\"", "\"AquaPad\"")).single().body)
    }
}
