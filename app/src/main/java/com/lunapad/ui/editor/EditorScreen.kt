package com.lunapad.ui.editor

import android.content.Intent
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.lunapad.LunapadApp
import com.lunapad.data.Note
import com.lunapad.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun EditorScreen(uuid: String, isNew: Boolean, onClose: () -> Unit, onDeleted: (String) -> Unit) {
    val c = Luna.colors
    val ctx = LocalContext.current
    val app = ctx.applicationContext as LunapadApp
    val repo = app.repository
    val scope = app.appScope
    val ui = rememberCoroutineScope()

    var loaded by remember { mutableStateOf(isNew) }
    var note by remember { mutableStateOf<Note?>(null) }
    var tfv by remember { mutableStateOf(TextFieldValue("")) }
    var lastSaved by remember { mutableStateOf("") }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // Where and when the last tap ended, to place the cursor correctly at the end of a title or heading.
    val tapY = remember { floatArrayOf(0f) }
    val tapAt = remember { longArrayOf(0L) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var showMd by remember { mutableStateOf(EditorPrefs.showMarkdown(ctx)) }
    val markdown = remember(c, showMd) { MarkdownTransformation(c, showMd) }
    val tapZone = with(LocalDensity.current) { 44.dp.toPx() }

    // Undo / redo. Typing is coalesced into bursts; toolbar actions are always their own step.
    val undo = remember { ArrayDeque<TextFieldValue>() }
    val redo = remember { ArrayDeque<TextFieldValue>() }
    var history by remember { mutableIntStateOf(0) }
    var lastPush by remember { mutableLongStateOf(0L) }

    fun commit(new: TextFieldValue, structural: Boolean = false) {
        if (new.text != tfv.text) {
            val now = SystemClock.uptimeMillis()
            if (structural || now - lastPush > 700) {
                undo.addLast(tfv); if (undo.size > 200) undo.removeFirst()
            }
            lastPush = if (structural) 0L else now
            redo.clear(); history++
        }
        tfv = new
    }
    fun applyEdit(e: Edit) = commit(TextFieldValue(e.text, TextRange(e.start, e.end)), structural = true)
    /** Formats the selection; in visual mode a selection never starts or ends on hidden syntax. */
    fun wrap(marker: String) {
        val (a, b) = if (showMd) tfv.selection.min to tfv.selection.max else Markup.trimSelection(Markup.kinds(tfv.text), tfv.selection.start, tfv.selection.end)
        applyEdit(wrapSelection(tfv.text, a, b, marker))
    }

    LaunchedEffect(uuid) {
        repo.get(uuid)?.let { note = it; tfv = TextFieldValue(it.body, TextRange(it.body.length)); lastSaved = it.body }
        loaded = true
    }
    // New notes: cursor blinking and keyboard up immediately.
    LaunchedEffect(loaded) { if (loaded && isNew) { focus.requestFocus(); keyboard?.show() } }

    fun saveNow() {
        val text = tfv.text
        if (text == lastSaved) return
        lastSaved = text
        scope.launch { repo.save(uuid, text) }
    }
    LaunchedEffect(tfv.text) { if (loaded) { delay(350); saveNow() } }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { saveNow() }
    DisposableEffect(Unit) { onDispose { saveNow() } }

    fun onType(new: TextFieldValue) {
        // A tap past the end of a title or heading reports the start of the next line (the two positions touch,
        // since that line break isn't drawn). If the tap was on the title's line, keep the cursor there.
        val p = new.selection.start
        if (new.text == tfv.text && new.selection.collapsed && p > 0 && new.text[p - 1] == '\n' &&
            SystemClock.uptimeMillis() - tapAt[0] < 500
        ) layout?.let { l ->
            val map = if (showMd) OffsetMapping.Identity else MarkupMapping(Markup.kinds(new.text))
            val tapLine = l.getLineForVerticalPosition(tapY[0])
            if (tapLine == l.getLineForOffset(map.originalToTransformed(p - 1)) && tapLine != l.getLineForOffset(map.originalToTransformed(p))) {
                tfv = new.copy(selection = TextRange(p - 1))
                return
            }
        }
        // Visual mode: backspace never eats invisible syntax on its own.
        if (!showMd && tfv.selection.collapsed && new.selection.collapsed) {
            Markup.fixBackspace(tfv.text, tfv.selection.start, new.text, new.selection.start, Markup.kinds(tfv.text))?.let {
                commit(TextFieldValue(it.text, TextRange(it.start)))
                return
            }
        }
        val cont = if (new.selection.collapsed) continueList(tfv.text, new.text, new.selection.start) else null
        commit(if (cont != null) TextFieldValue(cont.first, TextRange(cont.second)) else new)
    }

    val selColors = remember(c) { TextSelectionColors(c.selection, c.selection.copy(alpha = 0.3f)) }

    val windowTitle = Note.titleOf(tfv.text)

    Column(Modifier.fillMaxSize().background(c.window).imePadding()) {
        LunaTitleBar {
            XpBackButton({ saveNow(); onClose() })
            TitleText("$windowTitle - Lunapad")
        }
        // Command row on the cream window body, like a dialog's button strip.
        Row(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(c.rebarTop, c.rebarBottom))).padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            XpCheckBox("Markdown", showMd, { showMd = it; EditorPrefs.setShowMarkdown(ctx, it) })
            Spacer(Modifier.weight(1f))
            XpButton("Share", {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tfv.text)
                ctx.startActivity(Intent.createChooser(send, null))
            })
            XpButton(if (note?.pinned == true) "Pinned" else "Pin", {
                saveNow()
                scope.launch { repo.togglePin(uuid); note = repo.get(uuid) }
            }, active = note?.pinned == true)
            XpButton("Delete", {
                saveNow()
                scope.launch { repo.delete(uuid) }
                onDeleted(uuid)
            })
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))

        // The page: a white text area sunk into the window with XP's blue-grey edge.
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(8.dp)
                .border(1.dp, c.fieldBorder)
                .padding(1.dp)
                .background(c.content),
        ) {
            if (loaded) CompositionLocalProvider(LocalTextSelectionColors provides selColors) { BoxWithConstraints {
                // The text area fills the page exactly, so short notes don't scroll and tapping blank space focuses the text.
                val minText = maxHeight - 36.dp
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp)) {
                    if (tfv.text.isEmpty()) Text(
                        "Title", color = c.textSecondary.copy(alpha = 0.5f),
                        style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 46.sp, lineHeightStyle = CENTERED),
                    )
                    BasicTextField(
                        value = tfv,
                        onValueChange = ::onType,
                        textStyle = TextStyle(color = c.text, fontSize = 17.sp, lineHeight = 27.sp, lineHeightStyle = CENTERED),
                        cursorBrush = SolidColor(c.text),
                        visualTransformation = markdown,
                        onTextLayout = { layout = it },
                        modifier = Modifier.fillMaxWidth().heightIn(min = minText).focusRequester(focus)
                            .pointerInput(Unit) {
                                // Watch taps in the early pass (the text field consumes them later) so a tap on a ☐ toggles it.
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    val up = waitForUpOrCancellation(PointerEventPass.Initial)
                                    if (up != null) { tapY[0] = up.position.y; tapAt[0] = SystemClock.uptimeMillis() }
                                    if (up != null && down.position.x <= tapZone &&
                                        (up.position - down.position).getDistance() < viewConfiguration.touchSlop
                                    ) layout?.let { l ->
                                        // The layout is of the visible text; convert back to a position in the stored text.
                                        val shown = l.getOffsetForPosition(down.position)
                                        val offset = if (showMd) shown else MarkupMapping(Markup.kinds(tfv.text)).transformedToOriginal(shown)
                                        // The text field handles this same tap right after us with its old value,
                                        // so apply the toggle a beat later, to the latest text.
                                        ui.launch {
                                            delay(40)
                                            toggleCheckbox(tfv.text, offset)?.let { commit(tfv.copy(text = it), structural = true) }
                                        }
                                    }
                                }
                            },
                    )
                }
            } }
        }

        FormatBar(
            canUndo = history >= 0 && undo.isNotEmpty(), canRedo = history >= 0 && redo.isNotEmpty(),
            onUndo = { undo.removeLastOrNull()?.let { redo.addLast(tfv); tfv = it; history++ } },
            onRedo = { redo.removeLastOrNull()?.let { undo.addLast(tfv); tfv = it; history++ } },
            onBold = { wrap("**") },
            onItalic = { wrap("_") },
            onStrike = { wrap("~~") },
            onCode = { wrap("`") },
            onHeading = { cycleHeading(tfv.text, tfv.selection.start).let(::applyEdit) },
            onBullet = { applyEdit(toggleLinePrefix(tfv.text, tfv.selection.start, tfv.selection.end, "- ")) },
            onCheck = { applyEdit(toggleLinePrefix(tfv.text, tfv.selection.start, tfv.selection.end, "$UNCHECKED ")) },
            onQuote = { applyEdit(toggleLinePrefix(tfv.text, tfv.selection.start, tfv.selection.end, "> ")) },
        )
    }
}

/** XP toolbar (rebar) above the keyboard: grip, flat buttons that light up blue when pressed, etched separators. */
@Composable
private fun FormatBar(
    canUndo: Boolean, canRedo: Boolean, onUndo: () -> Unit, onRedo: () -> Unit,
    onBold: () -> Unit, onItalic: () -> Unit, onStrike: () -> Unit, onCode: () -> Unit,
    onHeading: () -> Unit, onBullet: () -> Unit, onCheck: () -> Unit, onQuote: () -> Unit,
) {
    val c = Luna.colors
    Column {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
        Box(Modifier.fillMaxWidth().height(1.dp).background(if (c.dark) Color(0xFF444444) else Color.White))
        Row(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(c.rebarTop, c.rebarBottom)))
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            XpGrip()
            XpToolbarButton("↶", onUndo, enabled = canUndo)
            XpToolbarButton("↷", onRedo, enabled = canRedo)
            XpSeparator()
            XpToolbarButton("B", onBold, TextStyle(fontWeight = FontWeight.Bold))
            XpToolbarButton("I", onItalic, TextStyle(fontStyle = FontStyle.Italic, fontFamily = FontFamily.Serif))
            XpToolbarButton("S", onStrike, TextStyle(textDecoration = TextDecoration.LineThrough))
            XpToolbarButton("‹›", onCode, TextStyle(fontFamily = FontFamily.Monospace))
            XpSeparator()
            XpToolbarButton("H", onHeading, TextStyle(fontWeight = FontWeight.Bold))
            XpToolbarButton("•", onBullet)
            XpToolbarButton("☐", onCheck)
            XpToolbarButton("❝", onQuote)
        }
    }
}
