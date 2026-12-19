package com.lunapad.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lunapad.ui.theme.*

/**
 * XP's Display Properties: pick a colour scheme and a desktop wallpaper. Changes show live behind the
 * dialog; Cancel puts back what was there.
 */
@Composable
fun DisplayProperties(initial: Appearance, onPreview: (Appearance) -> Unit, onDone: (Appearance) -> Unit) {
    var draft by remember { mutableStateOf(initial) }
    var tab by remember { mutableIntStateOf(0) }
    fun set(a: Appearance) { draft = a; onPreview(a) }
    val cancel = { onPreview(initial); onDone(initial) }

    XpDialog(
        title = "Display Properties",
        onClose = cancel,
        icon = { LunaLogo(20.dp) },
        buttons = {
            XpButton("OK", { onDone(draft) }, default = true)
            XpButton("Cancel", cancel)
        },
    ) {
        XpTabs(listOf("Appearance", "Desktop"), tab, { tab = it }) {
            if (tab == 0) {
                WindowPreview()
                Spacer(Modifier.height(10.dp))
                XpGroupBox("Color scheme") {
                    Scheme.entries.forEach { s -> XpRadio(s.label, draft.scheme == s, { set(draft.withScheme(s)) }) }
                }
            } else {
                MonitorPreview(draft.wallpaper)
                Spacer(Modifier.height(10.dp))
                XpGroupBox("Background") {
                    Wallpaper.entries.forEach { w -> WallpaperRow(w, draft.wallpaper == w) { set(draft.copy(wallpaper = w)) } }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        XpCheckBox("Show the start-up screen", draft.bootScreen, { set(draft.copy(bootScreen = it)) })
    }
}

/** A miniature window in the current scheme, like XP's Appearance preview. */
@Composable
private fun WindowPreview() {
    val c = Luna.colors
    val shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
    Box(Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF3A6EA5)), contentAlignment = Alignment.Center) {
        Column(Modifier.width(220.dp).clip(shape).background(titleBrush(c)).padding(start = 2.dp, end = 2.dp, bottom = 2.dp)) {
            Row(Modifier.fillMaxWidth().height(26.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                LunaLogo(16.dp); Spacer(Modifier.width(5.dp))
                Text("Active Window", style = titleTextStyle().copy(fontSize = 12.sp), modifier = Modifier.weight(1f))
                XpCaptionButton({}, red = true, size = 18.dp, glyph = CloseGlyph)
            }
            Column(Modifier.fillMaxWidth().background(c.window).padding(8.dp)) {
                Text("Window Text", style = TextStyle(color = c.text, fontSize = 12.sp))
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    XpButton("OK", {}, compact = true, default = true)
                    Box(Modifier.height(28.dp).clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(Brush.horizontalGradient(listOf(c.taskHeaderStart, c.taskHeaderEnd))).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                        Text("Task", style = TextStyle(color = c.taskHeaderText, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                    }
                }
            }
        }
    }
}

/** The little monitor from XP's Desktop tab, showing the chosen wallpaper. */
@Composable
private fun MonitorPreview(w: Wallpaper) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(width = 190.dp, height = 128.dp).clip(RoundedCornerShape(8.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFF2F1EA), Color(0xFFC9C6B8))))
                .border(1.dp, Color(0xFF8E8B7E), RoundedCornerShape(8.dp)).padding(10.dp),
        ) {
            WallpaperView(w, Modifier.fillMaxSize().clip(RoundedCornerShape(2.dp)).border(1.dp, Color(0xFF55534A)))
        }
        Box(Modifier.size(width = 40.dp, height = 10.dp).background(Color(0xFFB9B6A8)))
        Box(Modifier.size(width = 100.dp, height = 8.dp).clip(RoundedCornerShape(4.dp)).background(Brush.verticalGradient(listOf(Color(0xFFDAD8CC), Color(0xFFA9A698)))))
    }
}

@Composable
private fun WallpaperRow(w: Wallpaper, selected: Boolean, onClick: () -> Unit) {
    val c = Luna.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(2.dp)).background(if (selected) c.selection else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WallpaperView(w, Modifier.size(width = 44.dp, height = 30.dp).border(1.dp, Color(0xFF7C8396)))
        Spacer(Modifier.width(10.dp))
        Text(w.label, style = TextStyle(color = if (selected) Color.White else c.text, fontSize = 14.sp))
    }
}
