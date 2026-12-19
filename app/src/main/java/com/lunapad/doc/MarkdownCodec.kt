package com.lunapad.doc

import com.lunapad.doc.InlineStyle.*

/**
 * Notes are saved as Markdown (so they stay readable, searchable and portable) but never edited as Markdown:
 * this converts between the saved text and the [Doc] the editor works on. Characters that would read as
 * syntax are backslash-escaped, so whatever was typed comes back exactly.
 */
object MarkdownCodec {
    const val UNCHECKED = '☐'
    const val CHECKED = '☑'

    private const val ESCAPABLE = "\\`*_~<>[]()#+-.!|$UNCHECKED$CHECKED"
    private val NUMBERED = Regex("""^(\d{1,9})\. """)
    private val TASK = Regex("""^[-*] \[([ xX])] """)
    private val TABLE_SEPARATOR = Regex("""^\s*\|?\s*:?-+:?\s*(\|\s*:?-+:?\s*)*\|?\s*$""")

    // ---------- Reading ----------

    fun parse(md: String): Doc {
        val lines = md.replace("\r\n", "\n").split('\n')
        val blocks = ArrayList<Block>()
        var text = ArrayList<String>()
        var i = 0
        while (i < lines.size) {
            if (isTableStart(lines, i)) {
                blocks += TextBlock(textBlock(text)); text = ArrayList()
                val rows = ArrayList<List<RichText>>()
                rows += splitRow(lines[i]).map(::cell)
                i += 2
                while (i < lines.size && lines[i].trimStart().startsWith("|")) { rows += splitRow(lines[i]).map(::cell); i++ }
                val cols = rows.first().size
                blocks += TableBlock(rows.map { r -> List(cols) { c -> r.getOrElse(c) { RichText() } } })
            } else { text += lines[i]; i++ }
        }
        blocks += TextBlock(textBlock(text))
        return Doc(blocks)
    }

    private fun isTableStart(lines: List<String>, i: Int) =
        i + 1 < lines.size && lines[i].trimStart().startsWith("|") && lines[i + 1].contains('|') && TABLE_SEPARATOR.matches(lines[i + 1])

    private fun cell(md: String): RichText { val (t, r) = parseInline(md.trim()); return RichText(t, listOf(Para()), r) }

    private fun splitRow(line: String): List<String> {
        val cells = ArrayList<String>(); val cur = StringBuilder()
        var i = 0
        val s = line.trim()
        while (i < s.length) {
            val ch = s[i]
            when {
                ch == '\\' && i + 1 < s.length -> { cur.append(ch).append(s[i + 1]); i += 2; continue }
                ch == '|' -> { cells += cur.toString(); cur.clear() }
                else -> cur.append(ch)
            }
            i++
        }
        cells += cur.toString()
        if (s.startsWith("|")) cells.removeAt(0)
        if (s.endsWith("|") && !s.endsWith("\\|") && cells.isNotEmpty()) cells.removeAt(cells.size - 1)
        return cells.ifEmpty { listOf("") }
    }

    private fun textBlock(lines: List<String>): RichText {
        if (lines.isEmpty()) return RichText()
        val text = StringBuilder(); val paras = ArrayList<Para>(); val runs = ArrayList<Run>()
        lines.forEachIndexed { i, line ->
            if (i > 0) text.append('\n')
            val (para, t, r) = parseLine(line)
            val off = text.length
            text.append(t); paras += para
            r.forEach { runs += it.copy(start = it.start + off, end = it.end + off) }
        }
        return RichText(text.toString(), paras, RichText.normalize(runs, text.toString()))
    }

    /** One saved line: its paragraph kind and its visible text with formatting. */
    fun parseLine(line: String): Triple<Para, String, List<Run>> {
        val hashes = line.takeWhile { it == '#' }.length
        val (para, rest) = when {
            hashes in 1..3 && line.getOrNull(hashes) == ' ' -> Para(ParaKind.entries[hashes]) to line.substring(hashes + 1)
            line.startsWith("$UNCHECKED ") -> Para(ParaKind.Check) to line.substring(2)
            line.startsWith("$CHECKED ") -> Para(ParaKind.Check, true) to line.substring(2)
            TASK.containsMatchIn(line) -> Para(ParaKind.Check, line[3] != ' ') to line.substring(6)
            line.startsWith("- ") || line.startsWith("* ") || line.startsWith("+ ") -> Para(ParaKind.Bullet) to line.substring(2)
            line.startsWith("> ") -> Para(ParaKind.Quote) to line.substring(2)
            line == ">" -> Para(ParaKind.Quote) to ""
            NUMBERED.containsMatchIn(line) -> Para(ParaKind.Numbered) to line.substring(NUMBERED.find(line)!!.value.length)
            else -> Para() to line
        }
        val (t, r) = parseInline(rest)
        return Triple(para, t, r)
    }

    /** A saved line as plain text, without Markdown (for the note list). */
    fun plainLine(line: String): String =
        if (line.trimStart().startsWith("|")) {
            if (TABLE_SEPARATOR.matches(line)) "" else splitRow(line).joinToString("  ") { parseInline(it.trim()).first }.trim()
        } else parseLine(line).second

    private fun isWord(c: Char?) = c != null && c.isLetterOrDigit()

    /** Index of the next unescaped [d] at or after [from], or -1. */
    private fun find(s: String, d: String, from: Int, accept: (Int) -> Boolean = { true }): Int {
        var i = from
        while (i <= s.length - d.length) {
            if (s[i] == '\\' && i + 1 < s.length && s[i + 1] in ESCAPABLE) { i += 2; continue }
            if (s.startsWith(d, i) && accept(i)) return i
            i++
        }
        return -1
    }

    private fun unescape(s: String): String {
        val sb = StringBuilder(s.length); var i = 0
        while (i < s.length) {
            if (s[i] == '\\' && i + 1 < s.length && s[i + 1] in ESCAPABLE) { sb.append(s[i + 1]); i += 2 } else { sb.append(s[i]); i++ }
        }
        return sb.toString()
    }

    fun parseInline(s: String): Pair<String, List<Run>> {
        val out = StringBuilder(); val runs = ArrayList<Run>()
        val open = HashMap<String, Int>()
        fun styleOf(d: String) = when (d) { "**" -> Bold; "~~" -> Strike; "<u>" -> Underline; else -> Italic }
        fun close(d: String) { val st = open.remove(d)!!; if (out.length > st) runs += Run(st, out.length, styleOf(d)) }
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            when {
                ch == '\\' && i + 1 < s.length && s[i + 1] in ESCAPABLE -> { out.append(s[i + 1]); i += 2 }
                ch == '`' -> {
                    val j = find(s, "`", i + 1)
                    if (j < 0) { out.append(ch); i++ } else {
                        val st = out.length
                        out.append(unescape(s.substring(i + 1, j)))
                        if (out.length > st) runs += Run(st, out.length, Code)
                        i = j + 1
                    }
                }
                s.startsWith("**", i) || s.startsWith("~~", i) -> {
                    val d = s.substring(i, i + 2)
                    when {
                        d in open -> close(d)
                        find(s, d, i + 2) >= 0 -> open[d] = out.length
                        else -> out.append(d)
                    }
                    i += 2
                }
                s.startsWith("<u>", i) && "<u>" !in open && find(s, "</u>", i + 3) >= 0 -> { open["<u>"] = out.length; i += 3 }
                s.startsWith("</u>", i) && "<u>" in open -> { close("<u>"); i += 4 }
                ch == '*' -> {
                    when {
                        "*" in open -> close("*")
                        find(s, "*", i + 1) >= 0 -> open["*"] = out.length
                        else -> out.append(ch)
                    }
                    i++
                }
                // Underscores only count at word edges, so snake_case_names stay as typed.
                ch == '_' -> {
                    when {
                        "_" in open && !isWord(s.getOrNull(i + 1)) -> close("_")
                        "_" !in open && !isWord(s.getOrNull(i - 1)) && find(s, "_", i + 1) { !isWord(s.getOrNull(it + 1)) } >= 0 -> open["_"] = out.length
                        else -> out.append(ch)
                    }
                    i++
                }
                ch == '[' -> {
                    val mid = find(s, "](", i + 1)
                    val end = if (mid >= 0) find(s, ")", mid + 2) else -1
                    if (end < 0) { out.append(ch); i++ } else {
                        val (inner, innerRuns) = parseInline(s.substring(i + 1, mid))
                        val st = out.length
                        out.append(inner)
                        innerRuns.forEach { runs += it.copy(start = it.start + st, end = it.end + st) }
                        if (inner.isNotEmpty()) runs += Run(st, out.length, Link, unescape(s.substring(mid + 2, end)))
                        i = end + 1
                    }
                }
                else -> { out.append(ch); i++ }
            }
        }
        open.keys.toList().forEach(::close)
        val text = out.toString()
        return text to RichText.normalize(runs, text)
    }

    // ---------- Writing ----------

    fun serialize(doc: Doc): String = doc.blocks.joinToString("\n") { b ->
        when (b) {
            is TextBlock -> (0 until b.rt.lineCount).joinToString("\n") { line(b.rt, it) }
            is TableBlock -> buildString {
                b.rows.forEachIndexed { r, cells ->
                    if (r > 0) append('\n')
                    append("| ").append(cells.joinToString(" | ") { inline(it.text, it.runs, cell = true) }).append(" |")
                    if (r == 0) append('\n').append("|").append(" --- |".repeat(cells.size))
                }
            }
        }
    }

    private fun line(rt: RichText, i: Int): String {
        val a = rt.lineStart(i); val b = rt.lineEnd(i)
        val runs = rt.runs.filter { it.start >= a && it.end <= b }.map { it.copy(start = it.start - a, end = it.end - a) }
        val md = inline(rt.text.substring(a, b), runs, cell = false)
        val p = rt.paras[i]
        return when (p.kind) {
            ParaKind.Body -> escapeLineStart(md)
            ParaKind.H1 -> "# $md"
            ParaKind.H2 -> "## $md"
            ParaKind.H3 -> "### $md"
            ParaKind.Bullet -> "- $md"
            ParaKind.Numbered -> "${numberOf(rt, i)}. $md"
            ParaKind.Check -> "${if (p.checked) CHECKED else UNCHECKED} $md"
            ParaKind.Quote -> "> $md"
        }
    }

    private fun numberOf(rt: RichText, line: Int) = RichEdit.numberOf(rt, line)

    /** A normal line that happens to start like a list, heading or table gets a backslash so it stays normal. */
    private fun escapeLineStart(md: String): String {
        if (md.isEmpty()) return md
        NUMBERED.find(md)?.let { m -> return m.groupValues[1] + "\\" + md.substring(m.groupValues[1].length) }
        return if (parseLine(md).first.kind != ParaKind.Body || md[0] == '|' || md[0] == '>' || md[0] == '+') "\\" + md else md
    }

    private val ORDER = listOf(Link, Bold, Italic, Underline, Strike, Code)
    private fun opener(r: Run) = when (r.style) { Link -> "["; Bold -> "**"; Italic -> "*"; Underline -> "<u>"; Strike -> "~~"; Code -> "`" }
    private fun closer(r: Run) = when (r.style) {
        Link -> "](" + (r.url ?: "").replace("\\", "\\\\").replace(")", "\\)").replace(" ", "%20") + ")"
        Bold -> "**"; Italic -> "*"; Underline -> "</u>"; Strike -> "~~"; Code -> "`"
    }

    fun inline(text: String, runs: List<Run>, cell: Boolean): String {
        val sb = StringBuilder()
        val stack = ArrayList<Run>()
        fun key(r: Run) = r.style to r.url
        for (i in 0..text.length) {
            val want = if (i < text.length) runs.filter { i >= it.start && i < it.end }.sortedBy { ORDER.indexOf(it.style) } else emptyList()
            val wantKeys = want.map(::key)
            val opening = want.filter { w -> stack.none { key(it) == key(w) } }
            var k = stack.indexOfFirst { key(it) !in wantKeys }
            // Nothing can open inside code (it would be read literally), so close the code span first.
            val codeAt = stack.indexOfFirst { it.style == Code }
            if (codeAt >= 0 && opening.any { it.style != Code }) k = if (k < 0) codeAt else minOf(k, codeAt)
            if (k >= 0) { for (j in stack.size - 1 downTo k) sb.append(closer(stack[j])); while (stack.size > k) stack.removeAt(stack.size - 1) }
            for (w in want) if (stack.none { key(it) == key(w) }) { sb.append(opener(w)); stack += w }
            if (i == text.length) break
            val ch = text[i]
            val inCode = stack.any { it.style == Code }
            when {
                inCode && (ch == '`' || ch == '\\') -> sb.append('\\').append(ch)
                cell && ch == '|' -> sb.append("\\|")
                !inCode && ch in "\\*_~`[]<" -> sb.append('\\').append(ch)
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    // ---------- Plain text (for sharing) ----------

    fun plainText(doc: Doc): String = doc.blocks.joinToString("\n") { b ->
        when (b) {
            is TextBlock -> (0 until b.rt.lineCount).joinToString("\n") { i ->
                val t = b.rt.lineText(i); val p = b.rt.paras[i]
                when (p.kind) {
                    ParaKind.Bullet -> "• $t"
                    ParaKind.Numbered -> "${RichEdit.numberOf(b.rt, i)}. $t"
                    ParaKind.Check -> "${if (p.checked) CHECKED else UNCHECKED} $t"
                    ParaKind.Quote -> "“$t”"
                    else -> t
                }
            }
            is TableBlock -> b.rows.joinToString("\n") { r -> r.joinToString(" | ") { it.text } }
        }
    }.trimEnd()
}
