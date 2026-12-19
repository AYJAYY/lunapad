package com.lunapad

import com.lunapad.doc.*
import com.lunapad.doc.InlineStyle.*
import org.junit.Assert.*
import org.junit.Test

class RichEditTest {
    private fun rt(md: String) = (MarkdownCodec.parse(md).blocks.single() as TextBlock).rt
    private fun md(r: RichText) = MarkdownCodec.serialize(Doc(listOf(TextBlock(r))))
    private fun roundTrip(s: String) = assertEquals(s, MarkdownCodec.serialize(MarkdownCodec.parse(s)))

    /** Types [ins] at the cursor [at] (replacing [del] characters before it, for backspace). */
    private fun type(r: RichText, at: Int, ins: String, pending: Set<InlineStyle>? = null): Edited {
        val t = r.text.substring(0, at) + ins + r.text.substring(at)
        return RichEdit.applyChange(r, at, at, t, at + ins.length, at + ins.length, pending).also { assertTrue(it.rt.isValid) }
    }
    private fun backspace(r: RichText, at: Int): Edited {
        val t = r.text.removeRange(at - 1, at)
        return RichEdit.applyChange(r, at, at, t, at - 1, at - 1).also { assertTrue(it.rt.isValid) }
    }

    // ---------- Codec ----------

    @Test fun roundTripsEveryConstruct() {
        roundTrip("Title\n# Head\n## Sub\n### Small\n- bullet\n1. one\n2. two\n☐ todo\n☑ done\n> quote\nplain")
        roundTrip("a **bold** *it* <u>under</u> ~~gone~~ `co*de` [site](https://x.y/a_b)")
        roundTrip("**bold *both*** after")
        roundTrip("Trip\n| A | B |\n| --- | --- |\n| 1 | **2** |\nafter")
    }

    @Test fun literalSymbolsStayLiteral() {
        val r = RichText("2*3 = 6, snake_case, # not a heading, - not a list, 1. not numbered, a|b, ~~x~~", listOf(Para()))
        val back = rt(md(r))
        assertEquals(r.text, back.text)
        assertTrue(back.runs.isEmpty())
        assertEquals(ParaKind.Body, back.paras[0].kind)
        for (s in listOf("# x", "- x", "1. x", "> x", "☐ x", "| x")) {
            val b = rt(md(RichText(s)))
            assertEquals(s, b.text); assertEquals(ParaKind.Body, b.paras[0].kind)
        }
    }

    @Test fun readsOlderNotes() {
        val r = rt("**Trip** plan\nPick up _gear_ and the `cabin`\n☑ done\n- [ ] gfm task")
        assertEquals("Trip plan\nPick up gear and the cabin\ndone\ngfm task", r.text)
        assertEquals(listOf(Bold, Italic, Code), r.runs.map { it.style })
        assertEquals(Para(ParaKind.Check, true), r.paras[2])
        assertEquals(Para(ParaKind.Check, false), r.paras[3])
        assertEquals("snake_case_name", rt("snake_case_name").text)
    }

    @Test fun tablesParseAndEscapePipes() {
        val doc = MarkdownCodec.parse("T\n| a | b\\|c |\n|---|:-:|\n| `x\\|y` |\nend")
        val t = doc.blocks[1] as TableBlock
        assertEquals(listOf("a", "b|c"), t.rows[0].map { it.text })
        assertEquals(listOf("x|y", ""), t.rows[1].map { it.text })   // short rows are padded
        assertEquals("end", (doc.blocks[2] as TextBlock).rt.text)
        assertEquals(doc, MarkdownCodec.parse(MarkdownCodec.serialize(doc)))
    }

    @Test fun tableEdits() {
        var t = TableBlock(List(2) { List(2) { RichText() } })
        t = RichEdit.addRow(t, 0); assertEquals(3, t.rows.size)
        t = RichEdit.addColumn(t, 1); assertEquals(3, t.cols)
        t = RichEdit.removeColumn(t, 0)!!; assertEquals(2, t.cols)
        assertNull(RichEdit.removeRow(TableBlock(listOf(listOf(RichText()))), 0))
        val (doc, idx) = RichEdit.insertTable(MarkdownCodec.parse("Title\nline"), 0, 2)
        assertEquals(1, idx)
        assertEquals("Title", (doc.blocks[0] as TextBlock).rt.text)
        assertEquals("line", (doc.blocks[2] as TextBlock).rt.text)
        assertEquals("Title\nline", (RichEdit.deleteTable(doc, 1).first.blocks.single() as TextBlock).rt.text)
    }

    // ---------- Editing ----------

    @Test fun typingInsideAndAtEndOfBoldStaysBold() {
        val r = rt("a **bc** d")                        // text "a bc d", bold 2..4
        assertEquals("a **bxc** d", md(type(r, 3, "x").rt))
        assertEquals("a **bcx** d", md(type(r, 4, "x").rt))
        assertEquals("a x**bc** d", md(type(r, 2, "x").rt))   // before the bold word: plain
    }

    @Test fun codeDoesNotContinueAtItsEnd() {
        val r = rt("`ab` c")
        assertEquals("`ab`x c", md(type(r, 2, "x").rt))
    }

    @Test fun pendingBoldLikeAWordProcessor() {
        val r = rt("ab")
        val on = RichEdit.activeStyles(r, 1, 1, null) + Bold
        val e = type(r, 1, "X", pending = on)
        assertEquals("a**X**b", md(e.rt))
        // Continue typing: inherits bold from the character before.
        assertEquals("a**XY**b", md(type(e.rt, 2, "Y").rt))
        // Turn bold off again, then type.
        assertEquals("a**X**Zb", md(type(e.rt, 2, "Z", pending = emptySet()).rt))
    }

    @Test fun backspaceNeverExposesSyntax() {
        var r = rt("a **bc** d")
        r = backspace(r, 4).rt                          // remove 'c'
        assertEquals("a **b** d", md(r))
        r = backspace(r, 3).rt                          // remove 'b': the bold disappears entirely
        assertEquals("a  d", md(r)); assertTrue(r.runs.isEmpty())
        // Deleting a selection across styles.
        val s = rt("x **bo**_ld_ y")
        val t = s.text.removeRange(2, 5)
        val e = RichEdit.applyChange(s, 2, 5, t, 2, 2)
        assertEquals("x *d* y", md(e.rt))
    }

    @Test fun enterContinuesAndEndsLists() {
        var r = rt("☐ milk")
        var e = type(r, 4, "\n")
        assertEquals("☐ milk\n☐ ", md(e.rt))
        e = type(e.rt, 5, "\n")                          // Enter on the empty item ends the list
        assertEquals("☐ milk\n", md(e.rt)); assertEquals(5, e.selStart)
        r = rt("# Head")
        assertEquals("# Head\n", md(type(r, 4, "\n").rt))   // after a heading: normal text
        assertEquals("# He\n# ad", md(type(r, 2, "\n").rt)) // splitting a heading keeps both
        assertEquals("☑ a\n☐ b", md(type(rt("☑ ab"), 1, "\n").rt))
    }

    @Test fun backspaceAtListStartRemovesTheMarkerFirst() {
        val r = rt("x\n- item")
        val e = backspace(r, 2)
        assertEquals("x\nitem", md(e.rt)); assertEquals(2, e.selStart)
        assertEquals("xitem", md(backspace(e.rt, 2).rt))
    }

    @Test fun backspaceOnAnEmptyLineBetweenItemsKeepsTheNextItem() {
        // "bread", an empty line, then a ticked item: deleting the empty line must not touch "Bananas".
        val r = rt("☐ bread\n\n☑ Bananas")
        val e = backspace(r, 6)
        assertEquals("☐ bread\n☑ Bananas", md(e.rt)); assertEquals(5, e.selStart)
        val r2 = rt("☐ bread\n☐ \n☑ Bananas")
        val e2 = backspace(r2, 6)                           // first press only clears the empty item's box
        assertEquals("☐ bread\n\n☑ Bananas", md(e2.rt))
        assertEquals("☐ bread\n☑ Bananas", md(backspace(e2.rt, 6).rt))
    }

    @Test fun numberedListsRenumber() {
        val r = rt("1. a\n2. b\n3. c")
        assertEquals("1. a\nb\n1. c", md(backspace(r, 2).rt))   // "b" leaves the list; "c" becomes 1 again
        val t = r.text.removeRange(1, 2)                         // forward-delete at the end of "a" joins the lines
        assertEquals("1. ab\n2. c", md(RichEdit.applyChange(r, 1, 1, t, 1, 1).rt))
    }

    @Test fun styleToggleOnSelection() {
        val r = RichText("hello world")
        val b = RichEdit.toggleStyle(r, 0, 5, Bold)
        assertEquals("**hello** world", md(b))
        assertEquals("hello world", md(RichEdit.toggleStyle(b, 0, 5, Bold)))
        assertEquals("**hello wo**rld", md(RichEdit.toggleStyle(b, 3, 8, Bold)))
        assertEquals("**he**llo world", md(RichEdit.toggleStyle(b, 2, 5, Bold)))
    }

    @Test fun headingCycleAndKinds() {
        var r = rt("t\nx")
        for (want in listOf("# x", "## x", "### x", "x")) { r = RichEdit.cycleHeading(r, 3, 3); assertEquals("t\n$want", md(r)) }
        r = RichEdit.toggleKind(rt("a\nb\nc"), 0, 5, ParaKind.Bullet)
        assertEquals("- a\n- b\n- c", md(r))
        assertEquals("a\nb\nc", md(RichEdit.toggleKind(r, 0, 5, ParaKind.Bullet)))
        assertEquals("☑ x", md(RichEdit.toggleCheck(rt("☐ x"), 0)))
    }

    @Test fun linksAreFound() {
        val r = rt("see [docs](https://a.b) or www.c.com.")
        assertEquals("https://a.b", RichEdit.linkAt(r, 5))
        assertEquals("https://www.c.com", RichEdit.linkAt(r, r.text.length - 3))
        assertNull(RichEdit.linkAt(r, 0))
    }
}
