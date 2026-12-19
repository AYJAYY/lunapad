package com.lunapad.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * An XP window as a modal dialog: the scheme's title bar with a red Close button, a cream body,
 * and a row of push buttons at the bottom right.
 */
@Composable
fun XpDialog(
    title: String,
    onClose: () -> Unit,
    buttons: @Composable RowScope.() -> Unit,
    icon: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Luna.colors
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        val shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 2.dp, bottomEnd = 2.dp)
        Column(
            Modifier.padding(16.dp).widthIn(max = 440.dp).fillMaxWidth()
                .shadow(12.dp, shape).clip(shape)
                .background(titleBrush(c))
                .padding(start = 3.dp, end = 3.dp, bottom = 3.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(40.dp).padding(start = 6.dp, end = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) { icon(); Spacer(Modifier.width(6.dp)) }
                Text(title, style = titleTextStyle().copy(fontSize = 15.sp), modifier = Modifier.weight(1f), maxLines = 1)
                XpCaptionButton(onClose, red = true, size = 28.dp, glyph = CloseGlyph)
            }
            Column(Modifier.fillMaxWidth().background(c.window).padding(14.dp)) {
                content()
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), content = buttons)
            }
        }
    }
}

enum class MessageKind { Info, Warning, Error }

/** XP's message-box icons, drawn: blue "i", yellow warning triangle, red error circle. */
@Composable
fun XpMessageIcon(kind: MessageKind, size: Dp = 36.dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension; val ctr = Offset(s / 2, s / 2)
        when (kind) {
            MessageKind.Info, MessageKind.Error -> {
                val (light, deep) = if (kind == MessageKind.Info) Color(0xFF8DC0FF) to Color(0xFF1E55C8) else Color(0xFFFF9A8A) to Color(0xFFC21B0B)
                drawCircle(Color(0x40000000), s * 0.45f, ctr + Offset(s * 0.03f, s * 0.04f))
                drawCircle(Brush.radialGradient(listOf(light, deep), ctr - Offset(s * 0.15f, s * 0.18f), s * 0.6f), s * 0.45f, ctr)
                drawCircle(Color.White, s * 0.45f, ctr, style = Stroke(s * 0.04f))
                if (kind == MessageKind.Info) {
                    drawCircle(Color.White, s * 0.06f, ctr - Offset(0f, s * 0.2f))
                    drawLine(Color.White, ctr - Offset(0f, s * 0.06f), ctr + Offset(0f, s * 0.24f), s * 0.11f, StrokeCap.Round)
                } else {
                    val a = s * 0.17f
                    drawLine(Color.White, ctr - Offset(a, a), ctr + Offset(a, a), s * 0.1f, StrokeCap.Round)
                    drawLine(Color.White, ctr + Offset(a, -a), ctr + Offset(-a, a), s * 0.1f, StrokeCap.Round)
                }
                drawOval(Color(0x66FFFFFF), Offset(s * 0.22f, s * 0.1f), androidx.compose.ui.geometry.Size(s * 0.5f, s * 0.25f))
            }
            MessageKind.Warning -> {
                val tri = Path().apply { moveTo(s * 0.5f, s * 0.06f); lineTo(s * 0.96f, s * 0.9f); lineTo(s * 0.04f, s * 0.9f); close() }
                drawPath(tri, Brush.verticalGradient(listOf(Color(0xFFFFF1A0), Color(0xFFF5C400))))
                drawPath(tri, Color(0xFF8A6A00), style = Stroke(s * 0.04f, join = StrokeJoin.Round))
                drawLine(Color.Black, Offset(s * 0.5f, s * 0.34f), Offset(s * 0.5f, s * 0.6f), s * 0.09f, StrokeCap.Round)
                drawCircle(Color.Black, s * 0.05f, Offset(s * 0.5f, s * 0.75f))
            }
        }
    }
}

/** XP option button: a white circle with a navy edge and the green dot. */
@Composable
fun XpRadio(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Luna.colors
    Row(
        modifier.clip(RoundedCornerShape(3.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val r = size.minDimension / 2f
            val fill = if (c.dark) listOf(Color(0xFF2A2C30), Color(0xFF45484E)) else listOf(Color(0xFFDCDCD7), Color.White)
            drawCircle(Brush.linearGradient(fill, Offset.Zero, Offset(size.width, size.height)), r)
            drawCircle(if (c.dark) Color(0xFF7FA8FF) else Color(0xFF1C5180), r - 0.5f * density, style = Stroke(1f * density))
            if (selected) drawCircle(Brush.radialGradient(listOf(Color(0xFF8DE28D), Color(0xFF21A121)), center - Offset(r * 0.15f, r * 0.2f), r * 0.6f), r * 0.42f)
        }
        Spacer(Modifier.width(8.dp))
        Text(label, style = TextStyle(color = c.text, fontSize = 14.sp))
    }
}

/** XP property-sheet tabs: the chosen tab is raised and carries an orange stripe on top. */
@Composable
fun XpTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = Luna.colors
    val edge = if (c.dark) Color(0xFF555A63) else Color(0xFF919B9C)
    val page = if (c.dark) Color(0xFF26282C) else Color(0xFFFCFCFE)
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            tabs.forEachIndexed { i, t ->
                val on = i == selected
                val shape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)
                Column(
                    Modifier.padding(start = if (i == 0) 0.dp else 1.dp).width(IntrinsicSize.Max).offset(y = if (on) 1.dp else 0.dp)
                        .clip(shape)
                        .background(if (on) Brush.verticalGradient(listOf(page, page)) else Brush.verticalGradient(listOf(if (c.dark) Color(0xFF3A3D44) else Color.White, if (c.dark) Color(0xFF2C2F35) else Color(0xFFECEBE6))))
                        .border(1.dp, edge, shape)
                        .clickable { onSelect(i) },
                ) {
                    Box(Modifier.fillMaxWidth().height(3.dp).background(if (on) Brush.verticalGradient(listOf(Color(0xFFFFC73C), Color(0xFFE6A100))) else Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))))
                    Text(t, style = TextStyle(color = c.text, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = if (on) 7.dp else 5.dp))
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(page).border(1.dp, edge).padding(12.dp), content = content)
    }
}

/** XP group box: a thin etched frame with its caption sitting on the top edge. */
@Composable
fun XpGroupBox(caption: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = Luna.colors
    Box(modifier.padding(top = 8.dp)) {
        Column(Modifier.fillMaxWidth().border(1.dp, if (c.dark) Color(0xFF555A63) else Color(0xFFD0D0BF), RoundedCornerShape(3.dp)).padding(start = 10.dp, end = 10.dp, top = 12.dp, bottom = 8.dp), content = content)
        Text(caption, style = TextStyle(color = c.link, fontSize = 13.sp), modifier = Modifier.padding(start = 8.dp).offset(y = (-9).dp).background(if (c.dark) Color(0xFF26282C) else Color(0xFFFCFCFE)).padding(horizontal = 3.dp))
    }
}
