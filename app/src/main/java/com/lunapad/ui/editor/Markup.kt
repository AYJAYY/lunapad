package com.lunapad.ui.editor

import androidx.compose.ui.text.input.OffsetMapping

enum class Kind { Heading, Bullet, Quote, Unchecked, Checked, Bold, Italic, Strike, Code }

/**
 * A Markdown construct in the note. For inline kinds, [mark] characters at each end are syntax;
 * for a heading, its first [mark] characters ("## ") are. [level] is the heading level.
 */
data class Token(val kind: Kind, val start: Int, val end: Int, val mark: Int = 0, val level: Int = 0)

/**
 * The note is always stored as plain Markdown. In visual mode the syntax characters are hidden from view
 * (but kept in the text), so formatting looks like a word processor. This object finds the syntax and maps
 * cursor positions between the stored text and what's on screen.
 */
object Markup {
    const val VISIBLE: Byte = 0
    /** `**`, `_`, `~~`, `` ` `` around a span. */
    const val INLINE: Byte = 1
    /** `# ` at the start of a heading line. */
    const val PREFIX: Byte = 2

    /** Empty pairs are allowed so that pressing B with no selection gives an invisible "type bold here" spot. */
    private val code = Regex("""`([^`\n]*)`""")
    private val inlineRules = listOf(
        Triple(Regex("""\*\*(.*?)\*\*"""), Kind.Bold, 2),
        Triple(Regex("""~~(.*?)~~"""), Kind.Strike, 2),
        Triple(Regex("""(?<![*\w])\*(?!\*)(.+?)(?<!\*)\*(?![*\w])"""), Kind.Italic, 1),
        Triple(Regex("""(?<!\w)_([^_\n]*)_(?!\w)"""), Kind.Italic, 1),
    )
    /** Marker pairs the toolbar inserts; an empty pair is removed as a unit. */
    val PAIRS = listOf("**", "~~", "`", "_")

    fun parse(text: String): List<Token> {
        val out = ArrayList<Token>()
        var pos = 0
        for (line in text.split('\n')) {
            val end = pos + line.length
            val hashes = line.takeWhile { it == '#' }.length
            when {
                hashes in 1..3 && line.getOrNull(hashes) == ' ' -> out += Token(Kind.Heading, pos, end, hashes + 1, hashes)
                line.startsWith("$UNCHECKED ") -> out += Token(Kind.Unchecked, pos, end)
                line.startsWith("$CHECKED ") -> out += Token(Kind.Checked, pos, end)
                line.startsWith("- ") -> out += Token(Kind.Bullet, pos, end)
                line.startsWith("> ") -> out += Token(Kind.Quote, pos, end)
            }
            // Code spans first; nothing inside them is treated as formatting.
            val codes = code.findAll(line).map { it.range }.toList()
            codes.forEach { out += Token(Kind.Code, pos + it.first, pos + it.last + 1, 1) }
            for ((re, kind, m) in inlineRules) re.findAll(line).forEach { r ->
                if (codes.none { it.first <= r.range.last && r.range.first <= it.last })
                    out += Token(kind, pos + r.range.first, pos + r.range.last + 1, m)
            }
            pos = end + 1
        }
        return out
    }

    /** For each character: VISIBLE, or the kind of syntax it is. */
    fun kinds(text: String, tokens: List<Token> = parse(text)): ByteArray {
        val k = ByteArray(text.length)
        for (t in tokens) when (t.kind) {
            Kind.Heading -> for (i in t.start until t.start + t.mark) k[i] = PREFIX
            Kind.Bold, Kind.Italic, Kind.Strike, Kind.Code -> {
                for (i in t.start until t.start + t.mark) k[i] = INLINE
                for (i in t.end - t.mark until t.end) k[i] = INLINE
            }
            else -> Unit
        }
        return k
    }

    /** Shrinks a selection so it doesn't start or end on hidden syntax (so B on a bold word un-bolds it). */
    fun trimSelection(kinds: ByteArray, start: Int, end: Int): Pair<Int, Int> {
        var a = minOf(start, end); var b = maxOf(start, end)
        if (a == b) return a to b
        while (a < b && kinds[a] != VISIBLE) a++
        while (b > a && kinds[b - 1] != VISIBLE) b--
        return a to b
    }

    /**
     * In visual mode, a backspace that would delete an invisible syntax character instead:
     * removes an empty pair around the cursor, removes a whole heading prefix (un-heading the line),
     * or deletes the previous visible character. Returns null when the edit wasn't such a backspace.
     */
    fun fixBackspace(old: String, oldCursor: Int, new: String, newCursor: Int, kinds: ByteArray): Edit? {
        val k = newCursor
        if (new.length != old.length - 1 || k != oldCursor - 1 || k < 0) return null
        if (kinds[k] == VISIBLE || !old.regionMatches(0, new, 0, k) || !old.regionMatches(k + 1, new, k, new.length - k)) return null
        for (m in PAIRS) {
            val a = oldCursor - m.length
            if (a >= 0 && old.startsWith(m, a) && old.startsWith(m, oldCursor)) return Edit(old.removeRange(a, oldCursor + m.length), a, a)
        }
        if (kinds[k] == PREFIX) {
            var lo = k; var hi = k + 1
            while (lo > 0 && kinds[lo - 1] == PREFIX) lo--
            while (hi < old.length && kinds[hi] == PREFIX) hi++
            return Edit(old.removeRange(lo, hi), lo, lo)
        }
        var v = k - 1
        while (v >= 0 && kinds[v] != VISIBLE) v--
        return if (v < 0) Edit(old, oldCursor, oldCursor) else Edit(old.removeRange(v, v + 1), v, v)
    }
}

/**
 * Maps between the stored text and the visible text (syntax removed). A tap lands right after the previous
 * visible character, so typing continues that character's formatting, as in a word processor; but never
 * in front of a heading's hidden "# ".
 */
class MarkupMapping(private val kinds: ByteArray) : OffsetMapping {
    private val n = kinds.size
    private val o2t = IntArray(n + 1)
    private val t2o: IntArray

    init {
        var v = 0
        for (i in 0 until n) { o2t[i] = v; if (kinds[i] == Markup.VISIBLE) v++ }
        o2t[n] = v
        t2o = IntArray(v + 1)
        t2o[0] = skipPrefix(0)
        var j = 0
        for (i in 0 until n) if (kinds[i] == Markup.VISIBLE) { j++; t2o[j] = skipPrefix(i + 1) }
    }

    private fun skipPrefix(p0: Int): Int { var p = p0; while (p < n && kinds[p] == Markup.PREFIX) p++; return p }

    val visibleLength get() = o2t[n]
    override fun originalToTransformed(offset: Int) = o2t[offset.coerceIn(0, n)]
    override fun transformedToOriginal(offset: Int) = t2o[offset.coerceIn(0, t2o.size - 1)]
}
