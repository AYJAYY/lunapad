package com.lunapad.ui.list

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lunapad.data.Note
import com.lunapad.ui.AboutBox
import com.lunapad.ui.DisplayProperties
import com.lunapad.ui.StartMenu
import com.lunapad.ui.SyncDialog
import com.lunapad.ui.SyncGlyph
import com.lunapad.ui.light
import com.lunapad.LunapadApp
import androidx.compose.ui.platform.LocalContext
import com.lunapad.ui.theme.*
import java.time.*
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    vm: ListViewModel,
    appearance: Appearance,
    onPreviewAppearance: (Appearance) -> Unit,
    onSaveAppearance: (Appearance) -> Unit,
    onOpen: (String) -> Unit,
    onNew: () -> Unit,
) {
    val c = Luna.colors
    val notes by vm.notes.collectAsState()
    val query by vm.query.collectAsState()
    val lastDeleted by vm.lastDeleted.collectAsState()
    val message by vm.message.collectAsState()
    val error by vm.error.collectAsState()
    var menu by remember { mutableStateOf(false) }
    var display by remember { mutableStateOf<Appearance?>(null) }
    var about by remember { mutableStateOf(false) }
    var syncDialog by remember { mutableStateOf(false) }
    val syncManager = (LocalContext.current.applicationContext as LunapadApp).sync
    val syncStatus by syncManager.status.collectAsState()
    val syncNotice by syncManager.notice.collectAsState()
    LaunchedEffect(syncNotice) { syncNotice?.let { vm.message.value = it; syncManager.notice.value = null } }
    val listState = rememberLazyListState()
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::exportTo) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::importFrom) }

    Box(Modifier.fillMaxSize()) {
        // The desktop.
        WallpaperView(appearance.wallpaper, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize()) {
            LunaStatusStrip()

            SearchField(query, vm::setQuery, Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 4.dp))

            val list = notes
            val searching = query.isNotBlank()
            Box(Modifier.weight(1f).fillMaxWidth()) { when {
                list == null -> Unit
                list.isEmpty() -> EmptyState(searching)
                else -> Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        state = listState,
                        contentPadding = PaddingValues(bottom = 80.dp),
                    ) {
                        itemsIndexed(list, key = { _, n -> n.uuid }) { index, note ->
                            val first = index == 0 || (!searching && list[index - 1].pinned != note.pinned)
                            val last = index == list.lastIndex || (!searching && list[index + 1].pinned != note.pinned)
                            if (first) XpTaskHeader(
                                if (searching) "Results" else if (note.pinned) "Pinned" else "Notes",
                                Modifier.padding(start = 10.dp, end = 14.dp, top = 12.dp),
                            )
                            SwipeRow(note, index, last, onOpen, vm)
                        }
                    }
                    XpScrollbar(listState, Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 1.dp, bottom = 8.dp))
                }
            } }

            // The taskbar, along the bottom like XP's, with the green button at the right.
            LunaTaskbar {
                LunaLogo(30.dp)
                TitleText("Lunapad")
                // Notification area: the sync light, once signed in.
                if (syncStatus.signedIn) SyncGlyph(syncStatus.light(), 22.dp, Modifier.clip(CircleShape).clickable { syncDialog = true })
                XpCaptionButton({ menu = true }, glyph = MenuGlyph)
                StartButton(onNew)
            }
        }

        val balloonPos = Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 12.dp, end = 12.dp, bottom = TaskbarHeight + 12.dp)
        if (message != null) {
            LaunchedEffect(message) { kotlinx.coroutines.delay(3000); vm.message.value = null }
            XpBalloon(message.orEmpty(), balloonPos)
        } else if (lastDeleted != null) {
            LaunchedEffect(lastDeleted) { kotlinx.coroutines.delay(5000); vm.dismissUndo() }
            XpBalloon("Note deleted", balloonPos) {
                Text(
                    "Undo", color = c.link, fontSize = 14.sp, textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { vm.undoDelete() }.padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }

        if (menu) StartMenu(
            onDismiss = { menu = false },
            onNew = onNew,
            onExport = { exporter.launch("lunapad-backup-${LocalDate.now()}.json") },
            onImport = { importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
            onDisplay = { display = appearance },
            onAbout = { about = true },
            onSync = { syncDialog = true },
            syncLight = syncStatus.light().let { if (it == com.lunapad.ui.SyncLight.Off) com.lunapad.ui.SyncLight.Ok else it },
        )
    }

    display?.let { start ->
        DisplayProperties(start, onPreviewAppearance) { onSaveAppearance(it); display = null }
    }
    if (about) AboutBox(appearance.wallpaper) { about = false }
    if (syncDialog) SyncDialog { syncDialog = false }
    error?.let { text ->
        XpDialog("Lunapad", onClose = { vm.error.value = null }, buttons = { XpButton("OK", { vm.error.value = null }, default = true) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                XpMessageIcon(MessageKind.Error)
                Spacer(Modifier.width(14.dp))
                Text(text, color = c.text, fontSize = 14.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeRow(note: Note, index: Int, last: Boolean, onOpen: (String) -> Unit, vm: ListViewModel) {
    val c = Luna.colors
    val state = rememberSwipeToDismissBoxState(confirmValueChange = {
        when (it) {
            // Don't keep the row "dismissed": the list drops it once deleted, and an Undo must bring it back clean.
            SwipeToDismissBoxValue.EndToStart -> { vm.delete(note.uuid); false }
            SwipeToDismissBoxValue.StartToEnd -> { vm.togglePin(note.uuid); false }
            else -> false
        }
    })
    SwipeToDismissBox(
        state = state,
        modifier = Modifier.padding(start = 10.dp, end = 14.dp)
            .then(if (last) Modifier.shadow(3.dp, RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)).clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp)) else Modifier),
        backgroundContent = {
            val toStart = state.dismissDirection == SwipeToDismissBoxValue.EndToStart
            Box(
                Modifier.fillMaxSize().background(if (toStart) Color(0xFFD9453B) else c.selection).padding(horizontal = 20.dp),
                contentAlignment = if (toStart) Alignment.CenterEnd else Alignment.CenterStart,
            ) { Text(if (toStart) "Delete" else if (note.pinned) "Unpin" else "Pin", color = Color.White, fontWeight = FontWeight.Bold) }
        },
    ) {
        Column(Modifier.background(if (index % 2 == 0) c.content else c.stripe)) {
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(note.uuid) }.padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NoteGlyph()
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(note.title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (note.preview.isNotEmpty())
                        Text(note.preview, color = c.textSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(10.dp))
                Text(formatDate(note.updatedAt), color = c.textSecondary, fontSize = 12.sp)
                if (note.pinned) { Spacer(Modifier.width(6.dp)); PinGlyph() }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline.copy(alpha = 0.35f)))
        }
    }
}

/** Tiny XP-style document icon for each row: white page, folded corner, blue lines. */
@Composable
private fun NoteGlyph() {
    val c = Luna.colors
    val edge = if (c.dark) Color(0xFF7A8190) else Color(0xFF8C93A4)
    Canvas(Modifier.size(width = 22.dp, height = 26.dp)) {
        val w = size.width; val h = size.height; val f = w * 0.32f; val sw = 1.dp.toPx()
        val page = Path().apply { moveTo(1f, 1f); lineTo(w - f, 1f); lineTo(w - 1, f); lineTo(w - 1, h - 1); lineTo(1f, h - 1); close() }
        drawPath(page, if (c.dark) Color(0xFF3A3D44) else Color(0xFFFDFDF7))
        drawPath(page, edge, style = Stroke(sw))
        drawPath(Path().apply { moveTo(w - f, 1f); lineTo(w - f, f); lineTo(w - 1, f) }, edge, style = Stroke(sw))
        val lw = 1.5.dp.toPx()
        listOf(0.42f, 0.58f, 0.74f).forEachIndexed { i, y ->
            drawLine(
                if (i == 0) c.accent else c.accent.copy(alpha = 0.45f),
                Offset(w * 0.2f, h * y), Offset(w * (if (i == 2) 0.6f else 0.8f), h * y), lw,
            )
        }
    }
}

/** Small blue pushpin for pinned rows. */
@Composable
private fun PinGlyph() {
    val c = Luna.colors
    Canvas(Modifier.size(14.dp)) {
        val r = size.width * 0.3f
        drawLine(Color(0xFF6D6D6D), Offset(size.width * 0.5f, size.height * 0.5f), Offset(size.width * 0.5f, size.height), 1.5.dp.toPx(), StrokeCap.Round)
        drawCircle(c.accent, r, Offset(size.width * 0.5f, r + 1))
        drawCircle(Color(0x99FFFFFF), r * 0.35f, Offset(size.width * 0.42f, r * 0.75f + 1))
    }
}

/** XP text box: white, thin blue-grey border, with a magnifier. */
@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Luna.colors
    val shape = RoundedCornerShape(2.dp)
    Row(
        modifier.height(40.dp).shadow(3.dp, shape).clip(shape).background(c.content).border(1.dp, c.fieldBorder, shape).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(16.dp)) {
            val r = size.width * 0.32f
            drawCircle(c.accent, r, Offset(r + 1, r + 1), style = Stroke(1.8.dp.toPx()))
            drawLine(Color(0xFF8A6A3A), Offset(r * 1.75f + 1, r * 1.75f + 1), Offset(size.width - 1, size.height - 1), 2.6.dp.toPx(), StrokeCap.Round)
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("Search notes", color = c.textSecondary, fontSize = 15.sp)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = TextStyle(color = c.text, fontSize = 15.sp),
                cursorBrush = SolidColor(c.text),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty())
            Text("✕", color = c.textSecondary, fontSize = 14.sp, modifier = Modifier.clip(CircleShape).clickable { onChange("") }.padding(6.dp))
    }
}

@Composable
private fun EmptyState(searching: Boolean) {
    val c = Luna.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(top = 12.dp)) {
        XpTaskHeader(if (searching) "Results" else "Notes")
        Column(Modifier.fillMaxWidth().shadow(3.dp).background(c.content).padding(16.dp)) {
            Text(if (searching) "No matches" else "No notes yet", color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(if (searching) "Try a different word." else "Tap new to jot something down.", color = c.textSecondary, fontSize = 13.sp)
        }
    }
}

private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
private val dateFmt = DateTimeFormatter.ofPattern("MMM d")
private fun formatDate(millis: Long): String {
    val dt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val today = LocalDate.now()
    return when (dt.toLocalDate()) {
        today -> dt.format(timeFmt)
        today.minusDays(1) -> "Yesterday"
        else -> dt.format(dateFmt)
    }
}
