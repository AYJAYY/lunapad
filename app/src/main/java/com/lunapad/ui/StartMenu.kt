package com.lunapad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lunapad.ui.theme.*

/**
 * The main menu, laid out like XP's Start menu: a title-coloured header with the logo, an orange rule,
 * a white column of actions beside a pale column of places, and a footer strip with Close.
 */
@Composable
fun StartMenu(
    onDismiss: () -> Unit,
    onNew: () -> Unit, onExport: () -> Unit, onImport: () -> Unit,
    onDisplay: () -> Unit, onAbout: () -> Unit, onSync: () -> Unit,
    syncLight: SyncLight = SyncLight.Ok,
) {
    val c = Luna.colors
    // Tapping outside closes it.
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)) {
        val shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp)
        Column(
            // It rises from the taskbar, as XP's does.
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(bottom = TaskbarHeight + 4.dp, start = 6.dp, end = 6.dp).widthIn(max = 380.dp).fillMaxWidth()
                .shadow(14.dp, shape).clip(shape)
                .background(titleBrush(c))
                .clickable(remember { MutableInteractionSource() }, null) {},
        ) {
            // Header
            Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x33FFFFFF)).border(1.5.dp, Color(0xCCFFFFFF), RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                    LunaLogo(38.dp)
                }
                Spacer(Modifier.width(10.dp))
                Text("Lunapad", style = titleTextStyle().copy(fontSize = 19.sp))
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(Brush.horizontalGradient(listOf(Color(0x00F7A949), Color(0xFFF7A949), Color(0x00F7A949)))))
            // Two columns
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 2.dp)) {
                Column(Modifier.weight(1.1f).fillMaxHeight().background(c.content).padding(vertical = 6.dp)) {
                    MenuItem("New note", bold = true, icon = ::iconNew) { onDismiss(); onNew() }
                    Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp).height(1.dp).background(Brush.horizontalGradient(listOf(Color(0x00D0D0BF), c.hairline, Color(0x00D0D0BF)))))
                    MenuItem("Export backup…", icon = ::iconExport) { onDismiss(); onExport() }
                    MenuItem("Import backup…", icon = ::iconImport) { onDismiss(); onImport() }
                }
                Column(Modifier.weight(1f).fillMaxHeight().background(c.startRight).border(width = 0.5.dp, color = c.fieldBorder.copy(alpha = 0.5f)).padding(vertical = 6.dp)) {
                    MenuItem("Synchronize…", textColor = c.startRightText, iconContent = { SyncGlyph(syncLight, 24.dp) }) { onDismiss(); onSync() }
                    MenuItem("Display Properties", textColor = c.startRightText, icon = ::iconDisplay) { onDismiss(); onDisplay() }
                    MenuItem("About Lunapad", textColor = c.startRightText, icon = ::iconAbout) { onDismiss(); onAbout() }
                }
            }
            // Footer
            Row(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.clip(RoundedCornerShape(3.dp)).clickable(onClick = onDismiss).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    XpCaptionButton(onDismiss, red = true, size = 26.dp, glyph = CloseGlyph)
                    Spacer(Modifier.width(6.dp))
                    Text("Close", style = titleTextStyle().copy(fontSize = 14.sp, fontWeight = FontWeight.Normal))
                }
            }
        }
    }
}

@Composable
private fun MenuItem(
    label: String, bold: Boolean = false, textColor: Color = Luna.colors.text,
    icon: (DrawScope.(LunaColors) -> Unit)? = null, iconContent: (@Composable () -> Unit)? = null, onClick: () -> Unit,
) {
    val c = Luna.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) {
            if (iconContent != null) iconContent() else Canvas(Modifier.fillMaxSize()) { icon?.invoke(this, c) }
        }
        Spacer(Modifier.width(10.dp))
        Text(label, style = TextStyle(color = textColor, fontSize = 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal), maxLines = 2)
    }
}

// Menu icons, small and glossy.

private fun iconNew(d: DrawScope, c: LunaColors) = with(d) {
    page(c)
    val ctr = Offset(size.width * 0.72f, size.height * 0.72f); val r = size.width * 0.24f
    drawCircle(Brush.radialGradient(listOf(Color(0xFF9BE07A), Color(0xFF2E8B2E)), ctr - Offset(r * 0.3f, r * 0.4f), r * 1.5f), r, ctr)
    drawLine(Color.White, ctr - Offset(r * 0.55f, 0f), ctr + Offset(r * 0.55f, 0f), r * 0.32f)
    drawLine(Color.White, ctr - Offset(0f, r * 0.55f), ctr + Offset(0f, r * 0.55f), r * 0.32f)
}

private fun iconExport(d: DrawScope, c: LunaColors) = with(d) { disk(c); arrow(up = true) }
private fun iconImport(d: DrawScope, c: LunaColors) = with(d) { disk(c); arrow(up = false) }

private fun iconDisplay(d: DrawScope, c: LunaColors) = with(d) {
    val w = size.width; val h = size.height
    drawRoundRect(Color(0xFF9DA3B0), Offset(w * 0.05f, h * 0.08f), Size(w * 0.9f, h * 0.66f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF3F86E2), Color(0xFFA9CFF6), Color(0xFF55AE27)), startY = h * 0.14f, endY = h * 0.66f), Offset(w * 0.12f, h * 0.14f), Size(w * 0.76f, h * 0.52f))
    drawRect(Color(0xFF7C8396), Offset(w * 0.42f, h * 0.74f), Size(w * 0.16f, h * 0.1f))
    drawRoundRect(Color(0xFF9DA3B0), Offset(w * 0.25f, h * 0.84f), Size(w * 0.5f, h * 0.08f), androidx.compose.ui.geometry.CornerRadius(w * 0.03f))
}

private fun iconAbout(d: DrawScope, c: LunaColors) = with(d) {
    val ctr = center; val r = size.width * 0.42f
    drawCircle(Brush.radialGradient(listOf(Color(0xFF8DC0FF), Color(0xFF1E55C8)), ctr - Offset(r * 0.3f, r * 0.4f), r * 1.4f), r, ctr)
    drawCircle(Color.White, r, ctr, style = Stroke(size.width * 0.05f))
    drawCircle(Color.White, r * 0.13f, ctr - Offset(0f, r * 0.42f))
    drawLine(Color.White, ctr - Offset(0f, r * 0.12f), ctr + Offset(0f, r * 0.5f), r * 0.24f, StrokeCap.Round)
}

private fun DrawScope.page(c: LunaColors) {
    val w = size.width; val h = size.height
    drawRect(Color.White, Offset(w * 0.15f, h * 0.06f), Size(w * 0.58f, h * 0.78f))
    drawRect(Color(0xFF7C8396), Offset(w * 0.15f, h * 0.06f), Size(w * 0.58f, h * 0.78f), style = Stroke(w * 0.04f))
    for (i in 0 until 3) drawLine(c.accent.copy(alpha = 0.7f), Offset(w * 0.25f, h * (0.25f + i * 0.15f)), Offset(w * 0.6f, h * (0.25f + i * 0.15f)), w * 0.05f)
}

private fun DrawScope.disk(c: LunaColors) {
    val w = size.width; val h = size.height
    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF6E8FCF), Color(0xFF2D4F98))), Offset(w * 0.08f, h * 0.12f), Size(w * 0.68f, h * 0.76f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f))
    drawRect(Color(0xFFE9EDF5), Offset(w * 0.2f, h * 0.12f), Size(w * 0.44f, h * 0.26f))
    drawRect(Color(0xFFF7F7F2), Offset(w * 0.18f, h * 0.52f), Size(w * 0.48f, h * 0.32f))
}

private fun DrawScope.arrow(up: Boolean) {
    val w = size.width; val h = size.height
    val x = w * 0.8f; val top = h * 0.3f; val bot = h * 0.78f
    val green = Color(0xFF2E9B2E)
    drawLine(green, Offset(x, top), Offset(x, bot), w * 0.1f)
    val tip = if (up) top else bot; val dir = if (up) 1 else -1
    val head = Path().apply { moveTo(x, tip - dir * h * 0.06f); lineTo(x - w * 0.14f, tip + dir * h * 0.14f); lineTo(x + w * 0.14f, tip + dir * h * 0.14f); close() }
    drawPath(head, green)
}
