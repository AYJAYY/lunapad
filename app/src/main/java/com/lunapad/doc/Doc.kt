package com.lunapad.doc

/** Character formatting. [Link] runs carry a URL. */
enum class InlineStyle { Bold, Italic, Underline, Strike, Code, Link }

/** [style] applies to characters [start, end). Runs never cover a '\n'. */
data class Run(val start: Int, val end: Int, val style: InlineStyle, val url: String? = null)

enum class ParaKind {
    Body, H1, H2, H3, Bullet, Numbered, Check, Quote;

    val isHeading get() = this == H1 || this == H2 || this == H3
    /** Kinds that continue onto the next line when Enter is pressed, and end on an empty line. */
    val isList get() = this == Bullet || this == Numbered || this == Check || this == Quote
}

data class Para(val kind: ParaKind = ParaKind.Body, val checked: Boolean = false)

/**
 * A run of paragraphs exactly as the user sees them: [text] holds only visible characters, one line per
 * paragraph, joined by '\n'. Formatting lives beside the text, never inside it, so no edit can expose syntax.
 */
data class RichText(val text: String = "", val paras: List<Para> = listOf(Para()), val runs: List<Run> = emptyList()) {
    private val starts: IntArray by lazy {
        val out = ArrayList<Int>(paras.size); out += 0
        text.forEachIndexed { i, ch -> if (ch == '\n') out += i + 1 }
        out.toIntArray()
    }

    val lineCount get() = starts.size
    fun lineStart(line: Int) = starts[line]
    fun lineEnd(line: Int) = if (line + 1 < starts.size) starts[line + 1] - 1 else text.length
    fun lineOf(offset: Int): Int {
        val o = offset.coerceIn(0, text.length)
        var lo = 0; var hi = starts.size - 1
        while (lo < hi) { val mid = (lo + hi + 1) / 2; if (starts[mid] <= o) lo = mid else hi = mid - 1 }
        return lo
    }
    fun lineText(line: Int) = text.substring(lineStart(line), lineEnd(line))

    fun stylesAt(i: Int): Set<InlineStyle> = runs.filter { i >= it.start && i < it.end }.mapTo(HashSet()) { it.style }
    fun runAt(i: Int, style: InlineStyle): Run? = runs.firstOrNull { it.style == style && i >= it.start && i < it.end }

    /** True when the paragraph count matches the text, so every line has formatting. */
    val isValid get() = paras.size == text.count { it == '\n' } + 1 && runs.all { it.start in 0 until it.end && it.end <= text.length }

    companion object {
        /** Sorts, clips, merges and splits runs so they are canonical: no overlaps per style, none across '\n'. */
        fun normalize(runs: List<Run>, text: String): List<Run> {
            val out = ArrayList<Run>()
            runs.map { it.copy(start = it.start.coerceIn(0, text.length), end = it.end.coerceIn(0, text.length)) }
                .filter { it.start < it.end }
                .groupBy { it.style to it.url }
                .forEach { (_, group) ->
                    var cur: Run? = null
                    for (r in group.sortedBy { it.start }) {
                        cur = if (cur != null && r.start <= cur.end) cur.copy(end = maxOf(cur.end, r.end)) else { cur?.let(out::add); r }
                    }
                    cur?.let(out::add)
                }
            // Split at newlines.
            val split = ArrayList<Run>()
            for (r in out) {
                var a = r.start
                while (a < r.end) {
                    val nl = text.indexOf('\n', a).let { if (it < 0 || it >= r.end) r.end else it }
                    if (nl > a) split += r.copy(start = a, end = nl)
                    a = nl + 1
                }
            }
            return split.sortedWith(compareBy({ it.start }, { it.style.ordinal }))
        }

        /** [a] then a newline then [b]. */
        fun concat(a: RichText, b: RichText): RichText {
            val shift = a.text.length + 1
            return RichText(a.text + "\n" + b.text, a.paras + b.paras, a.runs + b.runs.map { it.copy(start = it.start + shift, end = it.end + shift) })
        }
    }

    /** Lines [from, to) as their own RichText. */
    fun lines(from: Int, to: Int): RichText {
        if (from >= to) return RichText()
        val a = lineStart(from); val b = lineEnd(to - 1)
        val rs = runs.filter { it.end > a && it.start < b }.map { it.copy(start = maxOf(it.start, a) - a, end = minOf(it.end, b) - a) }
        return RichText(text.substring(a, b), paras.subList(from, to), normalize(rs, text.substring(a, b)))
    }
}

sealed interface Block
data class TextBlock(val rt: RichText) : Block
/** A grid of single-line cells; the first row is the header. */
data class TableBlock(val rows: List<List<RichText>>) : Block {
    val cols get() = rows.firstOrNull()?.size ?: 0
}

/** A note: text blocks and tables. It always starts and ends with a [TextBlock], and tables never touch. */
data class Doc(val blocks: List<Block>) {
    val firstText get() = (blocks.first() as TextBlock).rt

    fun replace(index: Int, block: Block) = Doc(blocks.toMutableList().also { it[index] = block })

    companion object {
        val Empty = Doc(listOf(TextBlock(RichText())))
    }
}
