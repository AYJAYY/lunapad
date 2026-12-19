package com.lunapad.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size

/**
 * Lunapad's mark: a glossy orb in the scheme's colours with a crescent moon, and a little spiral
 * notepad leaning in front of it. Entirely our own design.
 */
@Composable
fun LunaLogo(size: Dp = 28.dp, modifier: Modifier = Modifier, colors: LunaColors = Luna.colors) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val r = s * 0.36f
        val c = Offset(s * 0.42f, s * 0.42f)

        // Soft shadow under the orb.
        drawOval(Brush.radialGradient(listOf(Color(0x55000000), Color(0x00000000)), Offset(c.x + s * 0.04f, s * 0.86f), s * 0.36f),
            topLeft = Offset(c.x - s * 0.32f, s * 0.78f), size = Size(s * 0.72f, s * 0.16f))

        // The orb: lighter at the top-left, deep at the bottom-right, with a thin dark rim.
        val orbColors = if (colors.statusBarDark) listOf(colors.title[0], colors.title[2], colors.title[4]) else listOf(Color(0xFFFFFFFF), Color(0xFFB9B9CF), Color(0xFF6E6E8E))
        drawCircle(Brush.radialGradient(orbColors, c - Offset(r * 0.4f, r * 0.5f), r * 1.7f), r, c)
        drawCircle(colors.titleEdge.copy(alpha = 0.8f), r, c, style = Stroke(s * 0.025f))

        // Crescent moon inside the orb.
        val mr = r * 0.55f; val mc = c + Offset(-r * 0.08f, r * 0.02f)
        val moon = Path().apply {
            op(Path().apply { addOval(Rect(mc, mr)) }, Path().apply { addOval(Rect(mc + Offset(mr * 0.5f, -mr * 0.25f), mr * 0.85f)) }, PathOperation.Difference)
        }
        drawPath(moon, Brush.linearGradient(listOf(Color(0xFFFFFCE8), Color(0xFFF5D86A)), mc - Offset(mr, mr), mc + Offset(mr, mr)))

        // Gloss across the top of the orb.
        drawOval(
            Brush.verticalGradient(listOf(Color(0xB3FFFFFF), Color(0x00FFFFFF)), startY = c.y - r * 0.95f, endY = c.y),
            topLeft = Offset(c.x - r * 0.7f, c.y - r * 0.92f), size = Size(r * 1.4f, r * 0.9f),
        )

        // The notepad, tilted, in front at the bottom right.
        val pw = s * 0.36f; val ph = s * 0.44f
        val tl = Offset(s * 0.56f, s * 0.5f)
        rotate(12f, pivot = tl + Offset(pw / 2, ph / 2)) {
            drawRoundRect(Color(0x40000000), tl + Offset(s * 0.02f, s * 0.025f), Size(pw, ph), CornerRadius(s * 0.03f))
            drawRoundRect(Brush.verticalGradient(listOf(Color.White, Color(0xFFF0F2F8)), startY = tl.y, endY = tl.y + ph), tl, Size(pw, ph), CornerRadius(s * 0.03f))
            drawRoundRect(Color(0xFF7C8396), tl, Size(pw, ph), CornerRadius(s * 0.03f), style = Stroke(s * 0.018f))
            // Blue header band and ruled lines.
            drawRect(colors.accent, tl + Offset(0f, ph * 0.12f), Size(pw, ph * 0.1f))
            for (i in 0 until 3) {
                val y = tl.y + ph * (0.4f + i * 0.17f)
                drawLine(Color(0xFF9DB3D9), Offset(tl.x + pw * 0.15f, y), Offset(tl.x + pw * (if (i == 2) 0.6f else 0.85f), y), s * 0.02f)
            }
            // Spiral rings across the top edge.
            for (i in 0 until 3) {
                val x = tl.x + pw * (0.22f + i * 0.28f)
                drawCircle(Color(0xFF9A9FAD), s * 0.03f, Offset(x, tl.y), style = Stroke(s * 0.016f))
            }
        }
    }
}
