package com.lunapad.ui.editor

const val UNCHECKED = '☐'
const val CHECKED = '☑'

/**
 * Called after the user typed. If they just pressed Enter at the end of a list line
 * ("☐ " checklist or "- " bullet), continue the list on the new line, or end the list
 * if the previous item was empty. Returns the new text and cursor, or null for no change.
 */
fun continueList(old: String, new: String, cursor: Int): Pair<String, Int>? {
    // The user typed something ending in Enter: text after the cursor is unchanged, and the cursor follows a '\n'.
    // (Keyboards may flush a composing word in the same edit, so more than one character can arrive at once.)
    val added = new.length - old.length
    if (added < 1 || added > 32 || cursor < 1 || cursor > new.length || new[cursor - 1] != '\n') return null
    if (new.substring(cursor) != old.takeLast(new.length - cursor)) return null
    val prevStart = new.lastIndexOf('\n', cursor - 2).let { if (it < 0) 0 else it + 1 }
    val prev = new.substring(prevStart, cursor - 1)
    val marker = when {
        prev.startsWith("$UNCHECKED ") || prev.startsWith("$CHECKED ") -> "$UNCHECKED "
        prev.startsWith("- ") -> "- "
        else -> return null
    }
    val isEmptyItem = prev.length <= 2 || prev.drop(2).isBlank()
    return if (isEmptyItem) {
        // Pressing Enter on an empty item ends the list: strip the marker and the newline.
        (new.substring(0, prevStart) + new.substring(cursor)) to prevStart
    } else {
        (new.substring(0, cursor) + marker + new.substring(cursor)) to cursor + marker.length
    }
}

/** Toggles ☐/☑ at the start of the line containing [offset]. Returns null if the line isn't a checklist item. */
fun toggleCheckbox(text: String, offset: Int): String? {
    val lineStart = text.lastIndexOf('\n', (offset - 1).coerceAtLeast(0)).let { if (it < 0 || offset == 0) 0 else it + 1 }
    if (lineStart >= text.length || offset > lineStart + 1) return null
    val flipped = when (text[lineStart]) {
        UNCHECKED -> CHECKED
        CHECKED -> UNCHECKED
        else -> return null
    }
    return text.substring(0, lineStart) + flipped + text.substring(lineStart + 1)
}

/** Adds or removes the checklist marker on the line containing [cursor]. Returns new text and cursor. */
fun toggleChecklistLine(text: String, cursor: Int): Pair<String, Int> {
    val c = cursor.coerceIn(0, text.length)
    val lineStart = text.lastIndexOf('\n', c - 1).let { if (it < 0 || c == 0) 0 else it + 1 }
    return if (text.startsWith("$UNCHECKED ", lineStart) || text.startsWith("$CHECKED ", lineStart)) {
        (text.substring(0, lineStart) + text.substring(lineStart + 2)) to (c - 2).coerceAtLeast(lineStart)
    } else {
        (text.substring(0, lineStart) + "$UNCHECKED " + text.substring(lineStart)) to c + 2
    }
}

/** Result of a formatting action: new text plus the selection to restore. */
data class Edit(val text: String, val start: Int, val end: Int)

private val LIST_PREFIXES = listOf("$UNCHECKED ", "$CHECKED ", "- ", "> ")
private val HEADINGS = listOf("", "# ", "## ", "### ")

private fun lineStartOf(text: String, i: Int): Int =
    if (i <= 0) 0 else text.lastIndexOf('\n', i - 1).let { if (it < 0) 0 else it + 1 }

/**
 * Wraps the selection in [marker] (e.g. "**"), or unwraps it if already wrapped.
 * With no selection it works like a word processor's B button: the first press inserts an (invisible) pair to
 * type into; pressing again removes the pair if it's still empty, or steps out past the closing marker.
 */
fun wrapSelection(text: String, start: Int, end: Int, marker: String): Edit {
    val s = minOf(start, end); val e = maxOf(start, end); val m = marker.length
    val wrapped = s >= m && text.startsWith(marker, s - m) && text.startsWith(marker, e)
    if (s == e && text.startsWith(marker, s)) {
        if (wrapped) return Edit(text.removeRange(s - m, s + m), s - m, s - m)
        // Inside a span when an odd number of markers precede the cursor on this line.
        val before = text.substring(lineStartOf(text, s), s)
        if (countMarkers(before, marker) % 2 == 1) return Edit(text, s + m, s + m)
    }
    return when {
        wrapped -> Edit(text.removeRange(e, e + m).removeRange(s - m, s), s - m, e - m)
        else -> Edit(text.substring(0, s) + marker + text.substring(s, e) + marker + text.substring(e), s + m, e + m)
    }
}

private fun countMarkers(s: String, marker: String): Int {
    var n = 0; var i = s.indexOf(marker)
    while (i >= 0) { n++; i = s.indexOf(marker, i + marker.length) }
    return n
}

/** Toggles a list-style [prefix] ("- ", "☐ ", "> ") on every line touched by the selection. */
fun toggleLinePrefix(text: String, start: Int, end: Int, prefix: String): Edit {
    val s = minOf(start, end); val e = maxOf(start, end)
    val from = lineStartOf(text, s)
    val to = text.indexOf('\n', e).let { if (it < 0) text.length else it }
    val lines = text.substring(from, to).split('\n')
    fun current(l: String) = LIST_PREFIXES.firstOrNull { l.startsWith(it) }
    fun has(l: String) = current(l) == prefix || (prefix == "$UNCHECKED " && current(l) == "$CHECKED ")
    val remove = lines.all(::has)
    var firstDelta = 0; var total = 0
    val out = lines.mapIndexed { i, l ->
        val cur = current(l)
        val body = if (cur != null) l.removePrefix(cur) else l
        val new = if (remove) body else prefix + body
        val delta = new.length - l.length
        if (i == 0) firstDelta = delta
        total += delta
        new
    }
    val newText = text.substring(0, from) + out.joinToString("\n") + text.substring(to)
    return Edit(newText, (s + firstDelta).coerceAtLeast(from), (e + total).coerceAtLeast(from))
}

/** Cycles the current line through body → # → ## → ### → body. */
fun cycleHeading(text: String, cursor: Int): Edit {
    val from = lineStartOf(text, cursor)
    val to = text.indexOf('\n', from).let { if (it < 0) text.length else it }
    val line = text.substring(from, to)
    val level = HEADINGS.indexOfLast { it.isNotEmpty() && line.startsWith(it) }.coerceAtLeast(0)
    val body = line.removePrefix(HEADINGS[level])
    val next = HEADINGS[(level + 1) % HEADINGS.size]
    val delta = next.length - HEADINGS[level].length
    val c = (cursor + delta).coerceAtLeast(from)
    return Edit(text.substring(0, from) + next + body + text.substring(to), c, c)
}
