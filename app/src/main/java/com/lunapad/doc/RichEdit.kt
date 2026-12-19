package com.lunapad.doc

import com.lunapad.doc.InlineStyle.*

/** Result of an edit: the new text plus the selection to show. */
data class Edited(val rt: RichText, val selStart: Int, val selEnd: Int = selStart)

/**
 * The editing engine. The text field reports plain text changes; this works out what was typed or deleted
 * and carries the formatting along, like a word processor.
 */
object RichEdit {

    /**
     * Styles that text typed at [at] picks up: those of the character before it (or after it, at the start of a
     * line). Code and links only continue when the character after the cursor has them too, so typing at
     * the end of a code word or a link leaves it.
     */
    fun typingStyles(rt: RichText, at: Int, after: Int = at): Set<InlineStyle> {
        val t = rt.text
        val next = if (after < t.length && t[after] != '\n') rt.stylesAt(after) else emptySet()
        if (at <= 0 || t[at - 1] == '\n') return next - setOf(Link, Code)
        return rt.stylesAt(at - 1).filterTo(HashSet()) { (it != Code && it != Link) || it in next }
    }

    fun applyChange(
        old: RichText, oldSelStart: Int, oldSelEnd: Int,
        newText: String, newSelStart: Int, newSelEnd: Int,
        pending: Set<InlineStyle>? = null,
    ): Edited {
        val ot = old.text
        if (newText == ot) return Edited(old, newSelStart, newSelEnd)

        // What changed: a deleted range [d0, d1) of the old text replaced by [ins].
        var p = 0
        val maxP = minOf(ot.length, newText.length)
        while (p < maxP && ot[p] == newText[p]) p++
        // Repeated characters make the change ambiguous ("\n\n" minus one "\n"); the cursor says where it happened.
        p = minOf(p, minOf(oldSelStart, oldSelEnd).coerceAtLeast(0), minOf(newSelStart, newSelEnd).coerceAtLeast(0))
        var s = 0
        val maxS = minOf(ot.length, newText.length) - p
        while (s < maxS && ot[ot.length - 1 - s] == newText[newText.length - 1 - s]) s++
        val d0 = p; val d1 = ot.length - s
        val ins = newText.substring(p, newText.length - s)
        val lineA = old.lineOf(d0); val lineB = old.lineOf(d1)

        // Enter on an empty list item ends the list instead of adding another empty item.
        if (ins == "\n" && d0 == d1 && old.paras[lineA].kind.isList && old.lineStart(lineA) == old.lineEnd(lineA)) {
            return Edited(old.copy(paras = old.paras.toMutableList().also { it[lineA] = Para() }), d0)
        }
        // Backspace at the start of a heading, list item or quote first turns it back into normal text.
        val sel0 = minOf(oldSelStart, oldSelEnd); val sel1 = maxOf(oldSelStart, oldSelEnd)
        if (ins.isEmpty() && d1 - d0 == 1 && ot[d0] == '\n' && sel0 == sel1 && sel0 == d1 && old.paras[lineA + 1].kind != ParaKind.Body) {
            return Edited(old.copy(paras = old.paras.toMutableList().also { it[lineA + 1] = Para() }), d1)
        }

        // Formatting: shift runs past the deletion and insertion, then style the inserted text.
        val typing = pending ?: typingStyles(old, d0, d1)
        val dl = d1 - d0; val il = ins.length
        fun afterDelete(pos: Int) = when { pos <= d0 -> pos; pos >= d1 -> pos - dl; else -> d0 }
        val runs = ArrayList<Run>()
        for (r in old.runs) {
            val a = afterDelete(r.start).let { if (it >= d0) it + il else it }
            val b = afterDelete(r.end).let { if (it > d0) it + il else it }
            // Inserted text sits at [d0, d0+il): cut it out of every run; typing styles are added back below.
            if (a < d0 && b > d0 + il - 0 && il > 0) {
                runs += r.copy(start = a, end = d0); runs += r.copy(start = d0 + il, end = b)
            } else runs += r.copy(start = a, end = b)
        }
        if (il > 0) for (st in typing) {
            val url = if (st == Link) old.runAt((d0 - 1).coerceAtLeast(0), Link)?.url else null
            runs += Run(d0, d0 + il, st, url)
        }

        // Paragraphs: old lines A..B merge into one (A's kind wins), then each inserted newline starts a new one.
        val k = ins.count { it == '\n' }
        val base = old.paras[lineA]
        val tailEmpty = d0 + il >= newText.length || newText[d0 + il] == '\n'
        val next = when {
            base.kind.isHeading && tailEmpty -> Para()
            base.kind == ParaKind.Check -> Para(ParaKind.Check)
            else -> base
        }
        val paras = ArrayList<Para>(old.paras.size + k)
        paras += old.paras.subList(0, lineA)
        paras += base
        repeat(k) { paras += next }
        paras += old.paras.subList(lineB + 1, old.paras.size)

        return Edited(RichText(newText, paras, RichText.normalize(runs, newText)), newSelStart, newSelEnd)
    }

    /** Styles shown as "on" in the toolbar for this selection. */
    fun activeStyles(rt: RichText, a: Int, b: Int, pending: Set<InlineStyle>?): Set<InlineStyle> {
        val s = minOf(a, b); val e = maxOf(a, b)
        if (s == e) return pending ?: typingStyles(rt, s)
        val idx = (s until e).filter { rt.text[it] != '\n' }
        if (idx.isEmpty()) return emptySet()
        return InlineStyle.entries.filterTo(HashSet()) { st -> idx.all { i -> rt.runs.any { it.style == st && i >= it.start && i < it.end } } }
    }

    /** Adds [style] to the selection, or removes it if the whole selection already has it. */
    fun toggleStyle(rt: RichText, a: Int, b: Int, style: InlineStyle): RichText {
        val s = minOf(a, b); val e = maxOf(a, b)
        if (s == e) return rt
        val on = style in activeStyles(rt, s, e, null)
        val runs = ArrayList<Run>()
        for (r in rt.runs) {
            if (r.style != style || r.end <= s || r.start >= e) { runs += r; continue }
            if (r.start < s) runs += r.copy(end = s)
            if (r.end > e) runs += r.copy(start = e)
        }
        if (!on) runs += Run(s, e, style)
        return rt.copy(runs = RichText.normalize(runs, rt.text))
    }

    private fun touchedLines(rt: RichText, a: Int, b: Int): IntRange {
        val s = minOf(a, b); val e = maxOf(a, b)
        val first = rt.lineOf(s)
        var last = rt.lineOf(e)
        if (e > s && last > first && rt.lineStart(last) == e) last--
        return first..last
    }

    /** Toggles a list kind (bullet, numbered, checklist, quote) on every line the selection touches. */
    fun toggleKind(rt: RichText, a: Int, b: Int, kind: ParaKind): RichText {
        val lines = touchedLines(rt, a, b)
        val all = lines.all { rt.paras[it].kind == kind }
        val paras = rt.paras.toMutableList()
        for (i in lines) paras[i] = if (all) Para() else Para(kind)
        return rt.copy(paras = paras)
    }

    /** H button: body → H1 → H2 → H3 → body, following the first touched line. */
    fun cycleHeading(rt: RichText, a: Int, b: Int): RichText {
        val lines = touchedLines(rt, a, b)
        val nextKind = when (rt.paras[lines.first].kind) {
            ParaKind.H1 -> ParaKind.H2
            ParaKind.H2 -> ParaKind.H3
            ParaKind.H3 -> ParaKind.Body
            else -> ParaKind.H1
        }
        val paras = rt.paras.toMutableList()
        for (i in lines) paras[i] = Para(nextKind)
        return rt.copy(paras = paras)
    }

    fun toggleCheck(rt: RichText, line: Int): RichText {
        val p = rt.paras.getOrNull(line) ?: return rt
        if (p.kind != ParaKind.Check) return rt
        return rt.copy(paras = rt.paras.toMutableList().also { it[line] = p.copy(checked = !p.checked) })
    }

    /** Number shown for a numbered paragraph: its place among the numbered lines directly above it. */
    fun numberOf(rt: RichText, line: Int): Int {
        var n = 1; var i = line - 1
        while (i >= 0 && rt.paras[i].kind == ParaKind.Numbered) { n++; i-- }
        return n
    }

    private val URL = Regex("""\b(?:https?://|www\.)[^\s<>"]+[^\s<>".,;:!?)\]'"]""")
    /** Web addresses typed as plain text; they are shown as links but stored as-is. */
    fun detectedLinks(text: String): List<IntRange> = URL.findAll(text).map { it.range }.toList()

    /** The link under [offset], from a stored link or a typed web address. */
    fun linkAt(rt: RichText, offset: Int): String? {
        for (i in listOf(offset, offset - 1)) rt.runAt(i, Link)?.url?.let { return it }
        val r = detectedLinks(rt.text).firstOrNull { offset in it.first..it.last + 1 } ?: return null
        val u = rt.text.substring(r.first, r.last + 1)
        return if (u.startsWith("www.")) "https://$u" else u
    }

    // ---- Tables ----

    /** Inserts a 2×2 table after the cursor's line. Returns the new doc and the table's block index. */
    fun insertTable(doc: Doc, block: Int, cursor: Int): Pair<Doc, Int> {
        val rt = (doc.blocks[block] as TextBlock).rt
        val line = rt.lineOf(cursor)
        // An empty line (other than the title) is replaced by the table rather than kept above it.
        val keep = if (line > 0 && rt.lineStart(line) == rt.lineEnd(line)) line else line + 1
        val before = rt.lines(0, keep)
        val after = rt.lines(if (keep == line) line + 1 else keep, rt.lineCount)
        val table = TableBlock(List(2) { List(2) { RichText() } })
        val blocks = doc.blocks.toMutableList()
        blocks[block] = TextBlock(before)
        blocks.add(block + 1, table)
        blocks.add(block + 2, TextBlock(after))
        return Doc(blocks) to block + 1
    }

    /** Removes a table, joining the text around it. Returns the doc and where the cursor goes (block, offset). */
    fun deleteTable(doc: Doc, block: Int): Pair<Doc, Pair<Int, Int>> {
        val a = (doc.blocks[block - 1] as TextBlock).rt
        val b = (doc.blocks[block + 1] as TextBlock).rt
        val joined = when {
            b.text.isEmpty() && b.paras.size == 1 -> a
            a.text.isEmpty() && a.paras.size == 1 && block - 1 > 0 -> b
            else -> RichText.concat(a, b)
        }
        val blocks = doc.blocks.toMutableList()
        blocks[block - 1] = TextBlock(joined)
        blocks.removeAt(block); blocks.removeAt(block)
        return Doc(blocks) to (block - 1 to a.text.length.coerceAtMost(joined.text.length))
    }

    fun addRow(t: TableBlock, after: Int) = TableBlock(t.rows.toMutableList().also { it.add(after + 1, List(t.cols) { RichText() }) })
    fun addColumn(t: TableBlock, after: Int) = TableBlock(t.rows.map { it.toMutableList().also { r -> r.add(after + 1, RichText()) } })
    /** Null when it was the last row: the table should go. */
    fun removeRow(t: TableBlock, row: Int) = if (t.rows.size <= 1) null else TableBlock(t.rows.filterIndexed { i, _ -> i != row })
    fun removeColumn(t: TableBlock, col: Int) = if (t.cols <= 1) null else TableBlock(t.rows.map { r -> r.filterIndexed { i, _ -> i != col } })
    fun setCell(t: TableBlock, row: Int, col: Int, rt: RichText) =
        TableBlock(t.rows.mapIndexed { r, cells -> if (r != row) cells else cells.mapIndexed { c, x -> if (c == col) rt else x } })
}
