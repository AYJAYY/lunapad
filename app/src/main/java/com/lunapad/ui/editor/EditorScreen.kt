package com.lunapad.ui.editor

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lunapad.LunapadApp
import com.lunapad.data.Note
import com.lunapad.doc.*
import com.lunapad.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Which text field: a text block, or one cell of a table block. */
private data class FieldId(val block: Int, val row: Int = -1, val col: Int = -1) {
    val isCell get() = row >= 0
}

/** An undo step: the document, plus where the cursor was. */
private data class Snapshot(val doc: Doc, val focus: FieldId?, val sel: TextRange)

@Composable
fun EditorScreen(uuid: String, isNew: Boolean, onClose: () -> Unit, onDeleted: (String) -> Unit) {
    val c = Luna.colors
    val ctx = LocalContext.current
    val app = ctx.applicationContext as LunapadApp
    val repo = app.repository
    val scope = app.appScope

    var loaded by remember { mutableStateOf(isNew) }
    var note by remember { mutableStateOf<Note?>(null) }
    var doc by remember { mutableStateOf(Doc.Empty) }
    var savedDoc by remember { mutableStateOf(Doc.Empty) }
    val values = remember { mutableStateMapOf<FieldId, TextFieldValue>() }
    var focused by remember { mutableStateOf<FieldId?>(null) }
    /** Styles for the next typed text after B/I/… with no selection; null = follow the text. */
    var pending by remember { mutableStateOf<Set<InlineStyle>?>(null) }
    var linkUrl by remember { mutableStateOf<String?>(null) }
    var shareMenu by remember { mutableStateOf(false) }
    val requesters = remember { HashMap<FieldId, FocusRequester>() }
    var focusTarget by remember { mutableStateOf<Pair<FieldId, Int>?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current

    fun requester(id: FieldId) = requesters.getOrPut(id) { FocusRequester() }
    fun focusLater(id: FieldId) { focusTarget = id to ((focusTarget?.second ?: 0) + 1) }

    fun rtOf(id: FieldId): RichText? = when (val b = doc.blocks.getOrNull(id.block)) {
        is TextBlock -> if (id.isCell) null else b.rt
        is TableBlock -> if (id.isCell) b.rows.getOrNull(id.row)?.getOrNull(id.col) else null
        null -> null
    }
    fun valueOf(id: FieldId): TextFieldValue {
        val rt = rtOf(id) ?: return TextFieldValue()
        val v = values[id]
        return if (v != null && v.text == rt.text) v
        else TextFieldValue(rt.text, TextRange((v?.selection?.start ?: rt.text.length).coerceIn(0, rt.text.length)))
    }
    fun withField(d: Doc, id: FieldId, rt: RichText): Doc = when (val b = d.blocks[id.block]) {
        is TextBlock -> d.replace(id.block, TextBlock(rt))
        is TableBlock -> d.replace(id.block, RichEdit.setCell(b, id.row, id.col, rt))
    }

    // Undo / redo. Typing is coalesced into bursts; toolbar actions are always their own step.
    val undo = remember { ArrayDeque<Snapshot>() }
    val redo = remember { ArrayDeque<Snapshot>() }
    var history by remember { mutableIntStateOf(0) }
    var lastPush by remember { mutableLongStateOf(0L) }

    fun snapshot() = Snapshot(doc, focused, focused?.let { valueOf(it).selection } ?: TextRange.Zero)
    fun commit(new: Doc, structural: Boolean = false) {
        if (new != doc) {
            val now = SystemClock.uptimeMillis()
            if (structural || now - lastPush > 700) { undo.addLast(snapshot()); if (undo.size > 200) undo.removeFirst() }
            lastPush = if (structural) 0L else now
            redo.clear(); history++
        }
        doc = new
    }
    fun restore(s: Snapshot) {
        doc = s.doc; values.clear(); pending = null; linkUrl = null; history++
        val f = s.focus
        if (f != null && rtOf(f) != null) {
            val len = rtOf(f)!!.text.length
            values[f] = TextFieldValue(rtOf(f)!!.text, TextRange(s.sel.start.coerceIn(0, len), s.sel.end.coerceIn(0, len)))
            focusLater(f)
        }
    }

    LaunchedEffect(uuid) {
        repo.get(uuid)?.let { note = it; doc = MarkdownCodec.parse(it.body); savedDoc = doc }
        loaded = true
        // Changes arriving from sync while the note is open: show them, unless there are edits not yet saved
        // (those win: they're saved on top and the server sorts it out).
        repo.observe(uuid).collect { n ->
            if (n == null) return@collect
            note = n
            val incoming = MarkdownCodec.parse(n.body)
            if (incoming != savedDoc && doc == savedDoc && !n.dirty) {
                doc = incoming; savedDoc = incoming; values.clear(); undo.clear(); redo.clear(); history++
            }
        }
    }
    // New notes: cursor blinking and keyboard up immediately.
    LaunchedEffect(loaded) { if (loaded && isNew) { focusLater(FieldId(0)); keyboard?.show() } }
    LaunchedEffect(focusTarget) {
        val id = focusTarget?.first ?: return@LaunchedEffect
        delay(30)
        runCatching { requester(id).requestFocus() }
    }

    fun saveNow() {
        val d = doc
        if (d == savedDoc) return
        savedDoc = d
        val body = MarkdownCodec.serialize(d)
        scope.launch { repo.save(uuid, body) }
    }
    LaunchedEffect(doc) { if (loaded) { delay(350); saveNow() } }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { saveNow() }
    DisposableEffect(Unit) { onDispose { saveNow() } }

    fun onField(id: FieldId, incoming: TextFieldValue) {
        val rt = rtOf(id) ?: return
        val old = valueOf(id)
        var new = incoming
        if (id.isCell && new.text.contains('\n')) {
            // Cells are single lines: Enter moves on to the next cell.
            val before = new.text.substring(0, new.selection.start.coerceAtMost(new.text.length)).count { it == '\n' }
            val stripped = new.text.replace("\n", "")
            new = TextFieldValue(stripped, TextRange((new.selection.start - before).coerceIn(0, stripped.length)))
            val t = doc.blocks[id.block] as TableBlock
            val next = if (id.col + 1 < t.cols) id.copy(col = id.col + 1) else if (id.row + 1 < t.rows.size) id.copy(row = id.row + 1, col = 0) else null
            next?.let(::focusLater)
        }
        if (new.text == rt.text) {
            if (new.selection != old.selection) pending = null
            values[id] = new
            linkUrl = if (new.selection.collapsed) RichEdit.linkAt(rt, new.selection.start) else null
            return
        }
        val e = RichEdit.applyChange(rt, old.selection.start, old.selection.end, new.text, new.selection.start, new.selection.end, pending)
        pending = null; linkUrl = null
        values[id] = if (e.rt.text == new.text && e.selStart == new.selection.start && e.selEnd == new.selection.end) new
        else TextFieldValue(e.rt.text, TextRange(e.selStart, e.selEnd))
        commit(withField(doc, id, e.rt))
    }

    /** B, I, U, S, code: format the selection, or (with none) switch the style for what's typed next. */
    fun inline(style: InlineStyle) {
        val id = focused ?: return
        val rt = rtOf(id) ?: return
        val sel = valueOf(id).selection
        if (sel.collapsed) {
            val base = pending ?: RichEdit.typingStyles(rt, sel.start)
            pending = if (style in base) base - style else base + style
        } else commit(withField(doc, id, RichEdit.toggleStyle(rt, sel.start, sel.end, style)), structural = true)
    }
    /** Paragraph buttons (heading, lists, quote): text blocks only. */
    fun paragraph(op: (RichText, Int, Int) -> RichText) {
        val id = focused?.takeIf { !it.isCell } ?: return
        val rt = rtOf(id) ?: return
        val sel = valueOf(id).selection
        commit(withField(doc, id, op(rt, sel.min, sel.max)), structural = true)
    }
    fun insertTable() {
        val id = focused?.takeIf { !it.isCell } ?: return
        val (d, t) = RichEdit.insertTable(doc, id.block, valueOf(id).selection.min)
        values.clear(); commit(d, structural = true)
        focusLater(FieldId(t, 0, 0))
    }
    fun tableOp(op: TableOp) {
        val id = focused?.takeIf { it.isCell } ?: return
        val t = doc.blocks[id.block] as? TableBlock ?: return
        fun deleteTable() {
            val (d, at) = RichEdit.deleteTable(doc, id.block)
            values.clear(); commit(d, structural = true)
            val f = FieldId(at.first)
            values[f] = TextFieldValue((d.blocks[at.first] as TextBlock).rt.text, TextRange(at.second))
            focusLater(f)
        }
        val changed = when (op) {
            TableOp.AddRow -> RichEdit.addRow(t, id.row)
            TableOp.AddColumn -> RichEdit.addColumn(t, id.col)
            TableOp.RemoveRow -> RichEdit.removeRow(t, id.row) ?: return deleteTable()
            TableOp.RemoveColumn -> RichEdit.removeColumn(t, id.col) ?: return deleteTable()
            TableOp.Delete -> return deleteTable()
        }
        values.keys.filter { it.block == id.block }.forEach { values.remove(it) }
        commit(doc.replace(id.block, changed), structural = true)
        val target = when (op) {
            TableOp.AddRow -> id.copy(row = id.row + 1)
            TableOp.AddColumn -> id.copy(col = id.col + 1)
            else -> FieldId(id.block, id.row.coerceAtMost(changed.rows.size - 1), id.col.coerceAtMost(changed.cols - 1))
        }
        focusLater(target)
    }

    val selColors = remember(c) { TextSelectionColors(c.selection, c.selection.copy(alpha = 0.3f)) }
    val windowTitle = doc.firstText.text.substringBefore('\n').trim().ifBlank { "New note" }

    // What the toolbar shows as "on".
    val focusedRt = focused?.let(::rtOf)
    val focusedSel = focused?.let { valueOf(it).selection } ?: TextRange.Zero
    val active = if (focusedRt != null) RichEdit.activeStyles(focusedRt, focusedSel.start, focusedSel.end, pending) else emptySet()
    val kind = if (focusedRt != null && focused?.isCell == false) focusedRt.paras[focusedRt.lineOf(focusedSel.min)].kind else null
    val inText = focused?.isCell == false && focusedRt != null

    Column(Modifier.fillMaxSize().background(c.window).imePadding()) {
        LunaTitleBar {
            XpBackButton({ saveNow(); onClose() })
            TitleText("$windowTitle - Lunapad")
        }
        // Command row on the cream window body, like a dialog's button strip.
        Row(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(c.rebarTop, c.rebarBottom))).padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                XpButton("Share", { shareMenu = true })
                DropdownMenu(
                    shareMenu, { shareMenu = false },
                    containerColor = c.content, shape = RoundedCornerShape(0.dp), tonalElevation = 0.dp, shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, c.hairline),
                ) {
                    @Composable fun Item(label: String, text: () -> String) = DropdownMenuItem(
                        text = { Text(label, color = c.text, fontSize = 14.sp) }, modifier = Modifier.height(40.dp),
                        onClick = {
                            shareMenu = false
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text())
                            ctx.startActivity(Intent.createChooser(send, null))
                        },
                    )
                    Item("Share as text") { MarkdownCodec.plainText(doc) }
                    Item("Share as Markdown") { MarkdownCodec.serialize(doc).trimEnd() }
                }
            }
            XpButton(if (note?.pinned == true) "Pinned" else "Pin", {
                saveNow()
                scope.launch { repo.togglePin(uuid); note = repo.get(uuid) }
            }, active = note?.pinned == true)
            XpButton("Delete", {
                saveNow()
                scope.launch { repo.delete(uuid) }
                onDeleted(uuid)
            }, danger = true)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))

        // The page: a white sheet sunk into the window with XP's blue-grey edge.
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(8.dp)
                .border(1.dp, c.fieldBorder)
                .padding(1.dp)
                .background(c.content),
        ) {
            if (loaded) CompositionLocalProvider(LocalTextSelectionColors provides selColors) {
                BoxWithConstraints {
                    val bodyStyle = TextStyle(color = c.text, fontSize = 17.sp, lineHeight = 27.sp, lineHeightStyle = CENTERED)
                    val single = doc.blocks.size == 1
                    val pageHeight = this.maxHeight
                    val pageScroll = rememberScrollState()
                    Column(Modifier.fillMaxSize().verticalScroll(pageScroll).padding(start = 18.dp, end = 22.dp, top = 18.dp, bottom = 18.dp)) {
                        doc.blocks.forEachIndexed { i, block ->
                            key(i, block is TableBlock) {
                                when (block) {
                                    is TextBlock -> {
                                        val id = FieldId(i)
                                        Box {
                                            if (i == 0 && single && block.rt.text.isEmpty()) Text(
                                                "Title", color = c.textSecondary.copy(alpha = 0.5f),
                                                style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 46.sp, lineHeightStyle = CENTERED),
                                            )
                                            RichTextField(
                                                rt = block.rt,
                                                value = valueOf(id),
                                                onValueChange = { onField(id, it) },
                                                colors = c,
                                                textStyle = bodyStyle,
                                                title = i == 0,
                                                focusRequester = requester(id),
                                                onFocused = { if (focused != id) { focused = id; pending = null } },
                                                onToggleCheck = { line -> rtOf(id)?.let { commit(withField(doc, id, RichEdit.toggleCheck(it, line)), structural = true) } },
                                                modifier = Modifier.fillMaxWidth().then(
                                                    when {
                                                        single -> Modifier.heightIn(min = pageHeight - 36.dp)
                                                        i == doc.blocks.lastIndex -> Modifier.heightIn(min = 160.dp)
                                                        else -> Modifier
                                                    }
                                                ),
                                            )
                                        }
                                    }
                                    is TableBlock -> TableView(
                                        table = block,
                                        focusedCell = focused?.takeIf { it.block == i && it.isCell }?.let { it.row to it.col },
                                        valueOf = { r, col -> valueOf(FieldId(i, r, col)) },
                                        requesterOf = { r, col -> requester(FieldId(i, r, col)) },
                                        onCellChange = { r, col, v -> onField(FieldId(i, r, col), v) },
                                        onCellFocused = { r, col -> val id = FieldId(i, r, col); if (focused != id) { focused = id; pending = null } },
                                        onOp = ::tableOp,
                                    )
                                }
                            }
                        }
                    }
                    XpScrollbar(pageScroll, Modifier.align(Alignment.TopEnd).padding(1.dp))
                }
            }
            // Tapping into a link offers to open it, in an XP balloon.
            linkUrl?.let { url ->
                XpBalloon(
                    url.removePrefix("https://").removePrefix("http://").let { if (it.length > 28) it.take(27) + "…" else it },
                    Modifier.align(Alignment.BottomStart).padding(12.dp),
                ) {
                    Text(
                        "Open link", color = c.link, fontSize = 14.sp, textDecoration = TextDecoration.Underline, maxLines = 1, overflow = TextOverflow.Clip,
                        modifier = Modifier.clickable {
                            linkUrl = null
                            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        },
                    )
                }
            }
        }

        FormatBar(
            canUndo = history >= 0 && undo.isNotEmpty(), canRedo = history >= 0 && redo.isNotEmpty(),
            onUndo = { undo.removeLastOrNull()?.let { redo.addLast(snapshot()); restore(it) } },
            onRedo = { redo.removeLastOrNull()?.let { undo.addLast(snapshot()); restore(it) } },
            active = active, kind = kind, inText = inText, hasFocus = focusedRt != null,
            onInline = ::inline,
            onHeading = { paragraph(RichEdit::cycleHeading) },
            onKind = { k -> paragraph { rt, a, b -> RichEdit.toggleKind(rt, a, b, k) } },
            onTable = ::insertTable,
        )
    }
}

/** XP toolbar (two rebar bands) above the keyboard: grip, flat buttons, etched separators. */
@Composable
private fun FormatBar(
    canUndo: Boolean, canRedo: Boolean, onUndo: () -> Unit, onRedo: () -> Unit,
    active: Set<InlineStyle>, kind: ParaKind?, inText: Boolean, hasFocus: Boolean,
    onInline: (InlineStyle) -> Unit, onHeading: () -> Unit, onKind: (ParaKind) -> Unit, onTable: () -> Unit,
) {
    val c = Luna.colors
    @Composable fun Band(content: @Composable RowScope.() -> Unit) = Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically, content = content,
    )
    Column(Modifier.background(Brush.verticalGradient(listOf(c.rebarTop, c.rebarBottom)))) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
        Box(Modifier.fillMaxWidth().height(1.dp).background(if (c.dark) Color(0xFF444444) else Color.White))
        Column(Modifier.navigationBarsPadding().padding(vertical = 3.dp)) {
            Band {
                XpGrip()
                XpToolbarButton(ToolIcon.Undo, "Undo", onUndo, enabled = canUndo)
                XpToolbarButton(ToolIcon.Redo, "Redo", onRedo, enabled = canRedo)
                XpSeparator()
                XpToolbarButton("B", { onInline(InlineStyle.Bold) }, TextStyle(fontWeight = FontWeight.Bold), hasFocus, InlineStyle.Bold in active)
                XpToolbarButton("I", { onInline(InlineStyle.Italic) }, TextStyle(fontStyle = FontStyle.Italic, fontFamily = FontFamily.Serif), hasFocus, InlineStyle.Italic in active)
                XpToolbarButton("U", { onInline(InlineStyle.Underline) }, TextStyle(textDecoration = TextDecoration.Underline), hasFocus, InlineStyle.Underline in active)
                XpToolbarButton("S", { onInline(InlineStyle.Strike) }, TextStyle(textDecoration = TextDecoration.LineThrough), hasFocus, InlineStyle.Strike in active)
                XpToolbarButton(ToolIcon.Code, "Code", { onInline(InlineStyle.Code) }, hasFocus, InlineStyle.Code in active)
            }
            Band {
                XpGrip()
                val level = when (kind) { ParaKind.H1 -> "H1"; ParaKind.H2 -> "H2"; ParaKind.H3 -> "H3"; else -> "H" }
                XpToolbarButton(level, onHeading, TextStyle(fontWeight = FontWeight.Bold), inText, kind?.isHeading == true)
                XpToolbarButton(ToolIcon.Bullet, "Bulleted list", { onKind(ParaKind.Bullet) }, inText, kind == ParaKind.Bullet)
                XpToolbarButton(ToolIcon.Numbered, "Numbered list", { onKind(ParaKind.Numbered) }, inText, kind == ParaKind.Numbered)
                XpToolbarButton(ToolIcon.Check, "Checklist", { onKind(ParaKind.Check) }, inText, kind == ParaKind.Check)
                XpToolbarButton(ToolIcon.Quote, "Quote", { onKind(ParaKind.Quote) }, inText, kind == ParaKind.Quote)
                XpSeparator()
                XpToolbarButton(ToolIcon.Table, "Insert table", onTable, enabled = inText)
            }
        }
    }
}
