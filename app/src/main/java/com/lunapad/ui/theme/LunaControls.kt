package com.lunapad.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * XP push button (the dialog "OK" button): 3dp corners, dark blue border, white-to-beige body.
 * Pressed shows XP's orange "hot" ring; [active] shows the blue default-button ring (used for Pinned).
 */
@Composable
fun XpButton(
    label: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    active: Boolean = false, compact: Boolean = false, default: Boolean = false, enabled: Boolean = true,
    /** Destructive action: red text, as on XP's warning prompts. */
    danger: Boolean = false,
    icon: ToolIcon? = null,
) {
    val c = Luna.colors
    val shape = RoundedCornerShape(3.dp)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val body = when {
        !enabled -> Brush.verticalGradient(listOf(c.buttonMid, c.buttonMid))
        pressed -> Brush.verticalGradient(0f to c.buttonBottom, 0.3f to c.buttonMid, 1f to c.buttonMid)
        else -> Brush.verticalGradient(0f to c.buttonTop, 0.75f to c.buttonMid, 1f to c.buttonBottom)
    }
    Box(
        modifier.height(if (compact) 28.dp else 32.dp).defaultMinSize(minWidth = if (compact) 0.dp else 72.dp)
            .clip(shape)
            .background(body)
            .drawBehind {
                val px = 1.dp.toPx()
                if (enabled && !pressed) {
                    // XP bevel: a bright inner edge at the top-left, a shaded one along the bottom.
                    drawLine(Color.White.copy(alpha = if (c.dark) 0.18f else 0.9f), Offset(2 * px, 1.5f * px), Offset(size.width - 2 * px, 1.5f * px), px)
                    drawLine(Color.Black.copy(alpha = if (c.dark) 0.35f else 0.12f), Offset(2 * px, size.height - 2 * px), Offset(size.width - 2 * px, size.height - 2 * px), 1.5f * px)
                }
                val ring = when {
                    !enabled -> null
                    pressed -> listOf(Color(0xFFFFF0CF), Color(0xFFF8B330), Color(0xFFE5A01A))
                    active || default -> listOf(Color(0xFFCEE7FF), Color(0xFF98B8EA), Color(0xFF6982EE))
                    else -> null
                }
                if (ring != null) {
                    val w = 2 * px; val i = px + w / 2
                    drawRoundRect(
                        Brush.verticalGradient(ring), topLeft = Offset(i, i), size = Size(size.width - 2 * i, size.height - 2 * i),
                        cornerRadius = CornerRadius(2 * px), style = Stroke(w),
                    )
                }
            }
            .border(1.dp, if (enabled) c.buttonBorder else c.hairline, shape)
            .clickable(source, null, enabled = enabled, onClick = onClick)
            .padding(horizontal = if (compact) 9.dp else 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        val textColor = when { !enabled -> c.textSecondary.copy(alpha = 0.6f); danger -> if (c.dark) Color(0xFFFF8A80) else Color(0xFFC0281B); else -> c.buttonText }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            if (icon != null) ToolIconGlyph(icon, c.buttonText, size = 18.dp)
            Text(label, style = TextStyle(color = textColor, fontWeight = if (danger) FontWeight.Bold else FontWeight.Normal, fontSize = if (compact) 12.sp else 14.sp), maxLines = 1)
        }
    }
}

/** XP check box: small white square with a navy edge and the green tick. */
@Composable
fun XpCheckBox(label: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = Luna.colors
    Row(
        modifier.clip(RoundedCornerShape(3.dp)).clickable { onChange(!checked) }.padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val fill = if (c.dark) listOf(Color(0xFF2A2C30), Color(0xFF45484E)) else listOf(Color(0xFFDCDCD7), Color.White)
            drawRect(Brush.linearGradient(fill, start = Offset.Zero, end = Offset(size.width, size.height)))
            val sw = 1.dp.toPx()
            drawRect(if (c.dark) Color(0xFF7FA8FF) else Color(0xFF1C5180), topLeft = Offset(sw / 2, sw / 2), size = Size(size.width - sw, size.height - sw), style = Stroke(sw))
            if (checked) {
                val tick = Path().apply {
                    moveTo(size.width * 0.24f, size.height * 0.5f)
                    lineTo(size.width * 0.43f, size.height * 0.7f)
                    lineTo(size.width * 0.78f, size.height * 0.3f)
                }
                drawPath(tick, Color(0xFF21A121), style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Spacer(Modifier.width(7.dp))
        Text(label, style = TextStyle(color = c.text, fontSize = 14.sp))
    }
}

/** The green Start button, as a "new" button: glossy green pill, white bold italic label. */
@Composable
fun StartButton(onClick: () -> Unit, modifier: Modifier = Modifier, label: String = "new") {
    val c = Luna.colors
    val shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 22.dp, bottomEnd = 22.dp)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier.height(40.dp)
            .shadow(4.dp, shape, ambientColor = Color(0xFF0A2A0A), spotColor = Color(0xFF0A2A0A))
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF8AD38A), 0.1f to Color(0xFF4CAE4C), 0.5f to Color(0xFF3A9A3A),
                    0.85f to Color(0xFF2E8B2E), 1f to Color(0xFF226F22),
                )
            )
            .drawBehind {
                // Soft gloss over the top third, plus a light left edge, like the real button.
                drawRect(Brush.verticalGradient(listOf(Color(0x66FFFFFF), Color(0x00FFFFFF)), endY = size.height * 0.45f))
                drawRect(Brush.horizontalGradient(listOf(Color(0x40FFFFFF), Color.Transparent), endX = 10.dp.toPx()))
                // Darker rounded right end, and a thin bright line under the top edge.
                drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color(0x33000000)), startX = size.width * 0.75f, endX = size.width))
                drawLine(Color(0x80FFFFFF), Offset(6.dp.toPx(), 1.5f * density), Offset(size.width - 16.dp.toPx(), 1.5f * density), 1f * density)
                if (pressed || c.dark) drawRect(Color(if (pressed) 0x38000000 else 0x1A000000))
            }
            .border(1.dp, Color(0xFF1C5E1C), shape)
            .clickable(source, null, onClick = onClick)
            .padding(start = 12.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shadow = Shadow(Color(0xB3123A12), Offset(1.5f, 1.5f), 2f)
        // A glossy round badge with a "+", where XP's button had its logo.
        Canvas(Modifier.size(24.dp)) {
            val r = size.minDimension / 2f
            drawCircle(Color(0x55000000), r, center + Offset(0.6f * density, 1f * density))
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE6F6D8), Color(0xFF9BD27A)), center - Offset(r * 0.35f, r * 0.45f), r * 1.6f), r)
            drawCircle(Color(0xFF2B7A20), r - 0.5f * density, style = Stroke(1f * density))
            val w = 3.2f * density; val a = r * 0.5f
            drawLine(Color(0xFF2E8B2E), center - Offset(a, 0f), center + Offset(a, 0f), w, StrokeCap.Round)
            drawLine(Color(0xFF2E8B2E), center - Offset(0f, a), center + Offset(0f, a), w, StrokeCap.Round)
            drawOval(Color(0x99FFFFFF), Offset(r * 0.45f, r * 0.15f), Size(r * 1.1f, r * 0.55f))
        }
        Spacer(Modifier.width(7.dp))
        Text(label, style = TextStyle(color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic, shadow = shadow))
    }
}

/**
 * Title-bar caption button (XP's minimise / maximise / close): a rounded square with a white edge, a glossy
 * inner gradient in the scheme's colours, and a glyph. [red] is the Close button's red-orange.
 */
@Composable
fun XpCaptionButton(onClick: () -> Unit, modifier: Modifier = Modifier, red: Boolean = false, size: Dp = 34.dp, glyph: DrawScopeGlyph) {
    val c = Luna.colors
    val shape = RoundedCornerShape(size * 0.14f)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val stops = if (red) listOf(Color(0xFFF2A58E), Color(0xFFE35B33), Color(0xFFC23A12)) else c.caption
    val glyphColor = if (red) Color.White else c.captionGlyph
    Box(
        modifier.size(size).clip(shape)
            .background(Brush.verticalGradient(if (pressed) stops.reversed() else stops))
            .drawBehind {
                // Gloss over the upper half, and a darker inner shade at the bottom right.
                drawRect(Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x00FFFFFF)), endY = this.size.height * 0.5f))
                drawRect(Brush.radialGradient(listOf(Color(0x00000000), Color(0x30000000)), Offset(this.size.width * 0.3f, this.size.height * 0.3f), this.size.width))
                glyph(this, glyphColor)
            }
            .border(1.5.dp, if (c.statusBarDark) Color.White else Color(0xFF8A89A0), shape)
            .clickable(source, null, onClick = onClick),
    )
}

/** Draws a caption-button glyph in the given colour. */
typealias DrawScopeGlyph = androidx.compose.ui.graphics.drawscope.DrawScope.(Color) -> Unit

/** Three-line menu glyph for [XpCaptionButton]. */
val MenuGlyph: DrawScopeGlyph = { currentGlyphColor ->
    val w = 2.2.dp.toPx(); val x0 = size.width * 0.28f; val x1 = size.width * 0.72f
    for (f in listOf(0.34f, 0.5f, 0.66f)) drawLine(currentGlyphColor, Offset(x0, size.height * f), Offset(x1, size.height * f), w, StrokeCap.Square)
}

/** Bold X, for the red Close button. */
val CloseGlyph: DrawScopeGlyph = { currentGlyphColor ->
    val w = 2.6.dp.toPx(); val a = size.width * 0.3f; val b = size.width * 0.7f
    drawLine(currentGlyphColor, Offset(a, a), Offset(b, b), w, StrokeCap.Square)
    drawLine(currentGlyphColor, Offset(b, a), Offset(a, b), w, StrokeCap.Square)
}

/** Explorer's round green Back button, with the word "Back". */
@Composable
fun XpBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        modifier.clip(RoundedCornerShape(6.dp)).clickable(source, null, onClick = onClick).padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(32.dp)) {
            val r = size.minDimension / 2f
            drawCircle(Color(0x55000000), r, center.copy(y = center.y + 1.dp.toPx()))
            drawCircle(
                Brush.verticalGradient(
                    if (pressed) listOf(Color(0xFF2E8E2E), Color(0xFF5BBF5B)) else listOf(Color(0xFF8DE08D), Color(0xFF3AA53A), Color(0xFF237D23)),
                ), r,
            )
            drawCircle(Color(0xFF1A631A), r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
            // Gloss
            drawOval(Color(0x66FFFFFF), topLeft = Offset(r * 0.45f, r * 0.12f), size = Size(r * 1.1f, r * 0.7f))
            // White left arrow
            val s = r * 0.55f
            val arrow = Path().apply {
                moveTo(center.x - s, center.y)
                lineTo(center.x - s * 0.05f, center.y - s * 0.85f)
                lineTo(center.x - s * 0.05f, center.y - s * 0.32f)
                lineTo(center.x + s * 0.9f, center.y - s * 0.32f)
                lineTo(center.x + s * 0.9f, center.y + s * 0.32f)
                lineTo(center.x - s * 0.05f, center.y + s * 0.32f)
                lineTo(center.x - s * 0.05f, center.y + s * 0.85f)
                close()
            }
            translate(left = 0.8.dp.toPx(), top = 1.dp.toPx()) { drawPath(arrow, Color(0x80123A12)) }
            drawPath(arrow, Color.White)
        }
        Spacer(Modifier.width(6.dp))
        Text("Back", style = titleTextStyle().copy(fontSize = 16.sp))
    }
}

/**
 * Flat XP toolbar button; shows the blue "hot" box while pressed. [active] is the latched "checked" state
 * (like Word's B lighting up inside bold text).
 */
@Composable
fun RowScope.XpToolbarButton(label: String, onClick: () -> Unit, style: TextStyle = TextStyle(), enabled: Boolean = true, active: Boolean = false) {
    val c = Luna.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = RoundedCornerShape(3.dp)
    Box(
        Modifier.weight(1f).height(36.dp).padding(horizontal = 1.dp, vertical = 2.dp)
            .clip(shape)
            .then(
                when {
                    pressed -> Modifier.background(c.toolHotFill).border(1.dp, c.toolHotBorder, shape)
                    active && enabled -> Modifier.background(c.toolHotFill.copy(alpha = if (c.dark) 0.55f else 0.6f)).border(1.dp, c.toolHotBorder, shape)
                    else -> Modifier
                }
            )
            .clickable(source, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = style.copy(fontSize = 18.sp, color = if (enabled) c.text else c.textSecondary.copy(alpha = 0.45f)))
    }
}

/** A toolbar button showing one of the drawn [ToolIcon]s. */
@Composable
fun RowScope.XpToolbarButton(icon: ToolIcon, description: String, onClick: () -> Unit, enabled: Boolean = true, active: Boolean = false) {
    val c = Luna.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = RoundedCornerShape(3.dp)
    Box(
        Modifier.weight(1f).height(36.dp).padding(horizontal = 1.dp, vertical = 2.dp)
            .clip(shape)
            .then(
                when {
                    pressed -> Modifier.background(c.toolHotFill).border(1.dp, c.toolHotBorder, shape)
                    active && enabled -> Modifier.background(c.toolHotFill.copy(alpha = if (c.dark) 0.55f else 0.6f)).border(1.dp, c.toolHotBorder, shape)
                    else -> Modifier
                }
            )
            .semantics { contentDescription = description; role = Role.Button }
            .clickable(source, null, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ToolIconGlyph(icon, if (enabled) c.text else c.textSecondary.copy(alpha = 0.45f), Modifier.alpha(if (enabled) 1f else 0.6f))
    }
}

/** Etched vertical separator between toolbar groups. */
@Composable
fun XpSeparator() {
    val c = Luna.colors
    Row(Modifier.height(24.dp).padding(horizontal = 3.dp)) {
        Box(Modifier.width(1.dp).fillMaxHeight().background(if (c.dark) Color(0xFF1A1A1A) else Color(0xFFC5C2B2)))
        Box(Modifier.width(1.dp).fillMaxHeight().background(if (c.dark) Color(0xFF4A4A4A) else Color.White))
    }
}

/** The dotted grip at the start of an XP toolbar. */
@Composable
fun XpGrip() {
    val c = Luna.colors
    Canvas(Modifier.width(8.dp).height(24.dp)) {
        val d = 2.dp.toPx(); val step = 4.dp.toPx(); val x = size.width / 2f - d / 2
        var y = 2.dp.toPx()
        while (y + d < size.height) {
            drawRect(if (c.dark) Color(0xFF555555) else Color.White, Offset(x + 1, y + 1), Size(d, d))
            drawRect(if (c.dark) Color(0xFF141414) else Color(0xFFC1BEB3), Offset(x, y), Size(d, d))
            y += step
        }
    }
}

/** Explorer task-pane group header: rounded top, white to pale-blue, bold blue text, round chevron. */
@Composable
fun XpTaskHeader(text: String, modifier: Modifier = Modifier) {
    val c = Luna.colors
    Row(
        modifier.fillMaxWidth().height(30.dp)
            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
            .background(Brush.horizontalGradient(listOf(c.taskHeaderStart, c.taskHeaderEnd)))
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = TextStyle(color = c.taskHeaderText, fontSize = 13.sp, fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
        Canvas(Modifier.size(18.dp)) {
            val r = size.minDimension / 2f
            drawCircle(if (c.dark) Color(0xFF3A3F48) else Color.White, r)
            drawCircle(if (c.dark) Color(0xFF6A7488) else Color(0xFFB6C6EA), r - 0.5.dp.toPx(), style = Stroke(1.dp.toPx()))
            val w = 1.6.dp.toPx(); val s = r * 0.34f
            for (dy in listOf(-s * 0.55f, s * 0.55f)) {
                val y = center.y + dy
                drawLine(c.taskHeaderText, Offset(center.x - s, y - s * 0.5f), Offset(center.x, y + s * 0.5f), w, StrokeCap.Round)
                drawLine(c.taskHeaderText, Offset(center.x, y + s * 0.5f), Offset(center.x + s, y - s * 0.5f), w, StrokeCap.Round)
            }
        }
    }
}

/** Speech-balloon shape with a tail at the bottom left (XP tray balloon). */
private class BalloonShape(private val tail: Dp, private val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val t = with(density) { tail.toPx() }; val r = with(density) { corner.toPx() }; val x = with(density) { 28.dp.toPx() }
        val body = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height - t, CornerRadius(r))) }
        val tri = Path().apply { moveTo(x, size.height - t - 1f); lineTo(x, size.height); lineTo(x + t * 1.6f, size.height - t - 1f); close() }
        return Outline.Generic(Path().apply { op(body, tri, PathOperation.Union) })
    }
}

/** XP tray balloon: pale yellow, black outline, blue info icon, bold title. */
@Composable
fun XpBalloon(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val c = Luna.colors
    val shape = remember { BalloonShape(tail = 12.dp, corner = 8.dp) }
    Row(
        modifier.shadow(6.dp, shape).clip(shape).background(c.balloon).border(1.dp, c.balloonBorder, shape)
            .padding(start = 12.dp, end = 14.dp, top = 10.dp, bottom = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(18.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(0xFF6FA8FF), Color(0xFF1F5FD6)))),
            contentAlignment = Alignment.Center,
        ) { Text("i", style = TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)) }
        Spacer(Modifier.width(8.dp))
        Text(title, style = TextStyle(color = c.balloonText, fontSize = 14.sp, fontWeight = FontWeight.Bold))
        if (action != null) { Spacer(Modifier.width(12.dp)); action() }
    }
}
