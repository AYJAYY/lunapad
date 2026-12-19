package com.lunapad.ui.editor

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.sp
import com.lunapad.doc.InlineStyle
import com.lunapad.doc.ParaKind
import com.lunapad.doc.RichEdit
import com.lunapad.doc.RichText
import com.lunapad.ui.theme.LunaColors

val CENTERED = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private const val ZWSP = '​'
private val LIST_INDENT = 30.sp
private val QUOTE_INDENT = 18.sp

/**
 * One editable run of paragraphs. The field holds exactly the visible text; formatting is painted on top
 * ([RichStyling]) and list markers are drawn in the left margin, so the cursor can never land inside syntax.
 */
@Composable
fun RichTextField(
    rt: RichText,
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    colors: LunaColors,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    title: Boolean = false,
    header: Boolean = false,
    focusRequester: FocusRequester? = null,
    onFocused: () -> Unit = {},
    onToggleCheck: (line: Int) -> Unit = {},
) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val tapY = remember { floatArrayOf(0f) }
    val tapAt = remember { longArrayOf(0L) }
    val styling = remember(rt, colors, title, header) { RichStyling(rt, colors, title, header) }
    val measurer = rememberTextMeasurer()
    val listIndentPx = with(LocalDensity.current) { LIST_INDENT.toPx() }
    val current by rememberUpdatedState(rt)
    val toggle by rememberUpdatedState(onToggleCheck)

    // The field's text should always be the document's; if they briefly differ (undo, a structural edit), the document wins.
    val shown = if (value.text == rt.text) value else TextFieldValue(rt.text, TextRange(value.selection.start.coerceIn(0, rt.text.length)))

    BasicTextField(
        value = shown,
        onValueChange = { new ->
            // A tap past the end of a styled line reports the start of the next line, since the break between
            // them isn't drawn as a character. If the tap was on the first line, keep the cursor there.
            val p = new.selection.start
            val l = layout
            if (l != null && new.text == shown.text && new.selection.collapsed && p > 0 && new.text[p - 1] == '\n' &&
                SystemClock.uptimeMillis() - tapAt[0] < 500
            ) {
                val tapLine = l.getLineForVerticalPosition(tapY[0])
                if (tapLine == l.getLineForOffset(p - 1) && tapLine != l.getLineForOffset(p)) {
                    onValueChange(new.copy(selection = TextRange(p - 1))); return@BasicTextField
                }
            }
            onValueChange(new)
        },
        textStyle = textStyle,
        cursorBrush = SolidColor(colors.text),
        visualTransformation = styling,
        onTextLayout = { layout = it },
        modifier = modifier
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { if (it.isFocused) onFocused() }
            .pointerInput(Unit) {
                // Watch taps in the early pass (the text field consumes them later): a tap on a ☐ toggles it.
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val up = waitForUpOrCancellation(PointerEventPass.Initial)
                    if (up != null) { tapY[0] = up.position.y; tapAt[0] = SystemClock.uptimeMillis() }
                    if (up != null && down.position.x <= listIndentPx && (up.position - down.position).getDistance() < viewConfiguration.touchSlop) {
                        layout?.let { l ->
                            val r = current
                            val line = r.lineOf(l.getOffsetForPosition(down.position).coerceAtMost(r.text.length))
                            if (r.paras.getOrNull(line)?.kind == ParaKind.Check) toggle(line)
                        }
                    }
                }
            }
            .drawWithContent {
                drawContent()
                layout?.let { drawMarkers(it, rt, colors, measurer, textStyle) }
            },
    )
}

/** Bullets, numbers, check boxes and quote bars, in the margin beside each paragraph's first line. */
private fun DrawScope.drawMarkers(l: TextLayoutResult, rt: RichText, c: LunaColors, measurer: TextMeasurer, base: TextStyle) {
    if (l.layoutInput.text.length < rt.text.length) return
    val indent = LIST_INDENT.toPx()
    for (i in 0 until rt.lineCount) {
        val kind = rt.paras[i].kind
        if (!kind.isList) continue
        val first = l.getLineForOffset(rt.lineStart(i))
        val top = l.getLineTop(first); val bottom = l.getLineBottom(first)
        val cy = (top + bottom) / 2f
        when (kind) {
            ParaKind.Bullet -> drawCircle(c.link, 3.2.sp.toPx(), Offset(indent * 0.42f, cy))
            ParaKind.Numbered -> {
                val m = measurer.measure("${RichEdit.numberOf(rt, i)}.", base.copy(color = c.link, fontWeight = FontWeight.Bold, lineHeight = base.fontSize))
                drawText(m, topLeft = Offset(indent - 6.sp.toPx() - m.size.width, cy - m.size.height / 2f))
            }
            ParaKind.Check -> drawCheckBox(Offset(indent * 0.42f, cy), 17.sp.toPx(), rt.paras[i].checked, c)
            ParaKind.Quote -> {
                val last = l.getLineForOffset(rt.lineEnd(i))
                val w = 3.sp.toPx()
                drawRoundRect(c.link.copy(alpha = 0.7f), Offset(2.sp.toPx(), top + 4.sp.toPx()), Size(w, l.getLineBottom(last) - top - 8.sp.toPx()), CornerRadius(w / 2))
            }
            else -> Unit
        }
    }
}

/** XP check box: white-to-grey square, navy edge, green tick. */
private fun DrawScope.drawCheckBox(center: Offset, s: Float, checked: Boolean, c: LunaColors) {
    val tl = Offset(center.x - s / 2, center.y - s / 2)
    val fill = if (c.dark) listOf(Color(0xFF2A2C30), Color(0xFF45484E)) else listOf(Color(0xFFDCDCD7), Color.White)
    drawRect(Brush.linearGradient(fill, start = tl, end = tl + Offset(s, s)), tl, Size(s, s))
    val sw = density
    drawRect(if (c.dark) Color(0xFF7FA8FF) else Color(0xFF1C5180), tl + Offset(sw / 2, sw / 2), Size(s - sw, s - sw), style = Stroke(sw))
    if (checked) {
        val tick = Path().apply {
            moveTo(tl.x + s * 0.24f, tl.y + s * 0.5f)
            lineTo(tl.x + s * 0.43f, tl.y + s * 0.7f)
            lineTo(tl.x + s * 0.78f, tl.y + s * 0.3f)
        }
        drawPath(tick, Color(0xFF21A121), style = Stroke(s * 0.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}


/**
 * Paints the formatting onto the field's text. Lengths never change (cursor positions map 1:1); the only
 * trick is that a line break at a paragraph-style boundary is drawn as a zero-width space, because Compose
 * already starts a new line there and a real '\n' would add a blank one.
 */
class RichStyling(
    private val rt: RichText, private val c: LunaColors, private val title: Boolean, private val header: Boolean,
) : VisualTransformation {

    private val styled: TransformedText by lazy { build() }

    override fun filter(text: AnnotatedString): TransformedText =
        if (text.text == rt.text) styled else TransformedText(text, OffsetMapping.Identity)

    private fun build(): TransformedText {
        val s = rt.text
        val n = s.length
        // An empty last line has no character to carry its style; give it a zero-width one, past the end.
        val pad = n > 0 && s[n - 1] == '\n'
        val chars = (if (pad) s + ZWSP else s).toCharArray()
        val len = chars.size
        val b = AnnotatedString.Builder()

        // Paragraph styles, for consecutive lines that look alike.
        val paraRanges = ArrayList<Triple<ParagraphStyle, Int, Int>>()
        fun keyOf(line: Int): String? = when {
            title && line == 0 -> "title"
            else -> when (rt.paras[line].kind) {
                ParaKind.H1, ParaKind.H2, ParaKind.H3 -> rt.paras[line].kind.name
                ParaKind.Bullet, ParaKind.Numbered, ParaKind.Check -> "list"
                ParaKind.Quote -> "quote"
                ParaKind.Body -> null
            }
        }
        var line = 0
        while (line < rt.lineCount) {
            val key = keyOf(line)
            var end = line
            while (key != null && key != "title" && end + 1 < rt.lineCount && keyOf(end + 1) == key) end++
            if (key != null) {
                val a = rt.lineStart(line)
                var e = rt.lineEnd(end)
                if (a == e && a == n && pad) e = a + 1      // the padded empty last line
                if (e < len && chars[e] == '\n') { chars[e] = ZWSP; e++ }
                else if (e < len && chars[e] == ZWSP && e == n) e++
                if (a > 0 && chars[a - 1] == '\n') chars[a - 1] = ZWSP
                if (e > a) paraRanges += Triple(paragraphStyle(key), a, e)
            }
            line = end + 1
        }
        b.append(String(chars))
        paraRanges.forEach { (st, a, e) -> b.addStyle(st, a, e) }

        // Title and heading sizes.
        for (i in 0 until rt.lineCount) {
            val a = rt.lineStart(i); val e = rt.lineEnd(i)
            if (a == e) continue
            val size = when {
                title && i == 0 -> 28.sp
                rt.paras[i].kind == ParaKind.H1 -> 24.sp
                rt.paras[i].kind == ParaKind.H2 -> 21.sp
                rt.paras[i].kind == ParaKind.H3 -> 18.sp
                else -> null
            }
            if (size != null) b.addStyle(SpanStyle(fontSize = size, fontWeight = FontWeight.Bold), a, e)
        }

        // Character formatting: one combined style per stretch with the same flags, so decorations combine.
        val mask = IntArray(n)
        for (r in rt.runs) for (i in r.start until minOf(r.end, n)) mask[i] = mask[i] or (1 shl r.style.ordinal)
        for (range in RichEdit.detectedLinks(s)) for (i in range) mask[i] = mask[i] or (1 shl InlineStyle.Link.ordinal)
        for (i in 0 until rt.lineCount) {
            val flag = when {
                rt.paras[i].kind == ParaKind.Check && rt.paras[i].checked -> CHECKED
                rt.paras[i].kind == ParaKind.Quote -> QUOTE
                header -> HEADER
                else -> 0
            }
            if (flag != 0) for (j in rt.lineStart(i) until rt.lineEnd(i)) mask[j] = mask[j] or flag
        }
        var i = 0
        while (i < n) {
            var j = i + 1
            while (j < n && mask[j] == mask[i]) j++
            if (mask[i] != 0) b.addStyle(spanFor(mask[i]), i, j)
            i = j
        }
        val out = b.toAnnotatedString()
        val mapping = if (!pad) OffsetMapping.Identity else object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = offset
            override fun transformedToOriginal(offset: Int) = minOf(offset, n)
        }
        return TransformedText(out, mapping)
    }

    private fun paragraphStyle(key: String) = when (key) {
        "title" -> ParagraphStyle(lineHeight = 46.sp, lineHeightStyle = CENTERED)
        "H1" -> ParagraphStyle(lineHeight = 46.sp, lineHeightStyle = CENTERED)
        "H2" -> ParagraphStyle(lineHeight = 43.sp, lineHeightStyle = CENTERED)
        "H3" -> ParagraphStyle(lineHeight = 40.sp, lineHeightStyle = CENTERED)
        "list" -> ParagraphStyle(textIndent = TextIndent(LIST_INDENT, LIST_INDENT), lineHeight = 30.sp, lineHeightStyle = CENTERED)
        else -> ParagraphStyle(textIndent = TextIndent(QUOTE_INDENT, QUOTE_INDENT), lineHeightStyle = CENTERED)
    }

    private fun spanFor(m: Int): SpanStyle {
        fun has(st: InlineStyle) = m and (1 shl st.ordinal) != 0
        val decorations = buildList {
            if (has(InlineStyle.Underline) || has(InlineStyle.Link)) add(TextDecoration.Underline)
            if (has(InlineStyle.Strike) || m and CHECKED != 0) add(TextDecoration.LineThrough)
        }
        return SpanStyle(
            fontWeight = if (has(InlineStyle.Bold) || m and HEADER != 0) FontWeight.Bold else null,
            fontStyle = if (has(InlineStyle.Italic) || m and QUOTE != 0) FontStyle.Italic else null,
            textDecoration = if (decorations.isEmpty()) null else TextDecoration.combine(decorations),
            color = when {
                has(InlineStyle.Link) -> c.link
                m and (CHECKED or QUOTE) != 0 -> c.textSecondary
                else -> Color.Unspecified
            },
            fontFamily = if (has(InlineStyle.Code)) FontFamily.Monospace else null,
            background = if (has(InlineStyle.Code)) c.selection.copy(alpha = 0.12f) else Color.Unspecified,
        )
    }

    override fun equals(other: Any?) = other is RichStyling && other.rt == rt && other.c === c && other.title == title && other.header == header
    override fun hashCode() = rt.hashCode()

    private companion object {
        const val CHECKED = 1 shl 10
        const val QUOTE = 1 shl 11
        const val HEADER = 1 shl 12
    }
}
