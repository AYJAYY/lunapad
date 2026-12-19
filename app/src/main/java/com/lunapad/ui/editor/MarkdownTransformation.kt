package com.lunapad.ui.editor

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import com.lunapad.ui.theme.LunaColors

private const val ZWSP = '\u200B'

val CENTERED = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

/**
 * Live Markdown styling. The stored text never changes here.
 * Visual mode ([showMarks] false): syntax characters are hidden, bullets draw as •, quotes as a bar.
 * Markdown mode: everything is shown, with the syntax dimmed.
 */
class MarkdownTransformation(private val c: LunaColors, private val showMarks: Boolean) : VisualTransformation {
    private val mark = SpanStyle(color = c.textSecondary.copy(alpha = 0.55f))
    private val accent = SpanStyle(color = c.link, fontWeight = FontWeight.Bold)
    private val box = SpanStyle(color = c.link, fontSize = 21.sp)

    override fun filter(text: AnnotatedString): TransformedText {
        val s = text.text
        val tokens = Markup.parse(s)
        val spans = ArrayList<Triple<SpanStyle, Int, Int>>()
        val paras = ArrayList<Triple<ParagraphStyle, Int, Int>>()
        fun span(st: SpanStyle, a: Int, b: Int) { spans += Triple(st, a, b) }
        fun para(st: ParagraphStyle, a: Int, e: Int) { paras += Triple(st, a, e) }

        // The first line is always the title.
        val titleEnd = s.indexOf('\n').let { if (it < 0) s.length else it }
        if (titleEnd > 0) {
            para(ParagraphStyle(lineHeight = 46.sp, lineHeightStyle = CENTERED), 0, titleEnd)
            span(SpanStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold), 0, titleEnd)
        }
        for (t in tokens) when (t.kind) {
            Kind.Heading -> {
                if (t.start != 0) {
                    val size = when (t.level) { 1 -> 24.sp; 2 -> 21.sp; else -> 18.sp }
                    para(ParagraphStyle(lineHeight = (size.value + 22).sp, lineHeightStyle = CENTERED), t.start, t.end)
                    span(SpanStyle(fontSize = size, fontWeight = FontWeight.Bold), t.start, t.end)
                }
                if (showMarks) span(mark, t.start, t.start + t.mark)
            }
            Kind.Unchecked -> span(box, t.start, t.start + 1)
            Kind.Checked -> {
                span(box, t.start, t.start + 1)
                if (t.end > t.start + 2) span(SpanStyle(color = c.textSecondary, textDecoration = TextDecoration.LineThrough), t.start + 2, t.end)
            }
            Kind.Bullet -> span(accent, t.start, t.start + 1)
            Kind.Quote -> {
                span(accent, t.start, t.start + 1)
                span(SpanStyle(color = c.textSecondary, fontStyle = FontStyle.Italic), t.start + 2, t.end)
            }
            Kind.Bold -> inline(t, SpanStyle(fontWeight = FontWeight.Bold), ::span)
            Kind.Italic -> inline(t, SpanStyle(fontStyle = FontStyle.Italic), ::span)
            Kind.Strike -> inline(t, SpanStyle(textDecoration = TextDecoration.LineThrough), ::span)
            Kind.Code -> inline(t, SpanStyle(fontFamily = FontFamily.Monospace, background = c.selection.copy(alpha = 0.12f), color = c.text), ::span)
        }

        // Compose already breaks the line at every paragraph-style boundary, so a stored '\n' sitting on such a
        // boundary would add a second break (a phantom blank line under titles and around headings). Draw those
        // '\n's as zero-width spaces instead; the text keeps its length, so cursor positions don't move.
        val chars = s.toCharArray()
        for (i in paras.indices) {
            val (st, a, e) = paras[i]
            if (e < s.length && s[e] == '\n') {
                // The last character stays a real newline, so pressing Enter after a title still shows a new line.
                if (e + 1 < s.length) chars[e] = ZWSP
                paras[i] = Triple(st, a, e + 1)
            }
            if (a > 0 && s[a - 1] == '\n') chars[a - 1] = ZWSP
        }

        if (showMarks) {
            val b = AnnotatedString.Builder(String(chars))
            paras.forEach { (st, a, e) -> b.addStyle(st, a, e) }
            spans.forEach { (st, a, e) -> b.addStyle(st, a, e) }
            return TransformedText(b.toAnnotatedString(), OffsetMapping.Identity)
        }

        // Visual mode: drop the syntax characters and move every style onto the shorter text.
        val kinds = Markup.kinds(s, tokens)
        val map = MarkupMapping(kinds)
        tokens.forEach {
            when (it.kind) {
                Kind.Bullet -> chars[it.start] = '•'
                Kind.Quote -> chars[it.start] = '▍'
                else -> Unit
            }
        }
        val visible = StringBuilder(map.visibleLength)
        for (i in chars.indices) if (kinds[i] == Markup.VISIBLE) visible.append(chars[i])
        val b = AnnotatedString.Builder(visible.toString())
        fun mapped(a: Int, e: Int) = map.originalToTransformed(a) to map.originalToTransformed(e)
        paras.forEach { (st, a, e) -> val (x, y) = mapped(a, e); if (x < y) b.addStyle(st, x, y) }
        spans.forEach { (st, a, e) -> val (x, y) = mapped(a, e); if (x < y) b.addStyle(st, x, y) }
        return TransformedText(b.toAnnotatedString(), map)
    }

    private inline fun inline(t: Token, style: SpanStyle, span: (SpanStyle, Int, Int) -> Unit) {
        span(style, t.start, t.end)
        if (showMarks) { span(mark, t.start, t.start + t.mark); span(mark, t.end - t.mark, t.end) }
    }

    override fun equals(other: Any?) = other is MarkdownTransformation && other.c === c && other.showMarks == showMarks
    override fun hashCode() = c.hashCode() * 31 + showMarks.hashCode()
}
