package com.lunapad.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.random.Random

/**
 * Desktop wallpapers, drawn from scratch in the spirit of XP's (no photos are used).
 * Everything is computed once per size and cached, so scrolling over them is free.
 */
@Composable
fun WallpaperView(wallpaper: Wallpaper, modifier: Modifier = Modifier) {
    val pane = Luna.colors.pane
    Box(
        modifier.drawWithCache {
            val w = size.width; val h = size.height
            val draw: DrawScope.() -> Unit = when (wallpaper) {
                Wallpaper.Hill -> hill(w, h)
                Wallpaper.Autumn -> autumn(w, h)
                Wallpaper.Azure -> azure(w, h)
                Wallpaper.Night -> night(w, h)
                Wallpaper.None -> { { drawRect(Brush.verticalGradient(pane)) } }
            }
            onDrawBehind(draw)
        },
    )
}

private fun curve(w: Float, h: Float, y0: Float, c1: Offset, c2: Offset, y1: Float) = Path().apply {
    moveTo(0f, h * y0)
    cubicTo(w * c1.x, h * c1.y, w * c2.x, h * c2.y, w, h * y1)
    lineTo(w, h); lineTo(0f, h); close()
}

private fun DrawScope.cloud(cx: Float, cy: Float, rx: Float, alpha: Float) {
    // A cloud is a few overlapping soft puffs.
    val puffs = listOf(Offset(-0.55f, 0.15f) to 0.55f, Offset(0f, 0f) to 0.75f, Offset(0.6f, 0.12f) to 0.6f, Offset(0.2f, 0.25f) to 0.6f)
    for ((o, r) in puffs) {
        val c = Offset(cx + o.x * rx, cy + o.y * rx); val rad = r * rx
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = alpha), Color.White.copy(alpha = 0f)), c, rad), rad, c)
    }
}

/** Green Hill: a deep blue sky with soft clouds over one broad, bright green hill. */
private fun hill(w: Float, h: Float): DrawScope.() -> Unit {
    val back = curve(w, h, 0.66f, Offset(0.3f, 0.52f), Offset(0.62f, 0.50f), 0.63f)
    val front = curve(w, h, 0.88f, Offset(0.35f, 0.80f), Offset(0.7f, 0.93f), 0.84f)
    val crest = Path().apply { moveTo(0f, h * 0.66f); cubicTo(w * 0.3f, h * 0.52f, w * 0.62f, h * 0.50f, w, h * 0.63f) }
    return {
        drawRect(Brush.verticalGradient(0f to Color(0xFF0B47B8), 0.35f to Color(0xFF3F86E2), 0.62f to Color(0xFFA9CFF6), 1f to Color(0xFFD8EAFB)))
        cloud(w * 0.22f, h * 0.2f, w * 0.16f, 0.85f)
        cloud(w * 0.7f, h * 0.13f, w * 0.12f, 0.7f)
        cloud(w * 0.86f, h * 0.36f, w * 0.18f, 0.75f)
        cloud(w * 0.45f, h * 0.42f, w * 0.1f, 0.5f)
        drawPath(back, Brush.verticalGradient(0f to Color(0xFF8BD14A), 0.25f to Color(0xFF55AE27), 0.7f to Color(0xFF2F8A16), 1f to Color(0xFF1F6A0D), startY = h * 0.5f, endY = h))
        drawPath(crest, Brush.horizontalGradient(listOf(Color(0x00FFFFFF), Color(0x66E9FFB0), Color(0x00FFFFFF))), style = Stroke(h * 0.012f))
        drawPath(front, Brush.verticalGradient(listOf(Color(0xCC2B8414), Color(0xFF195C0A)), startY = h * 0.8f, endY = h))
    }
}

/** Harvest: a dusk sky with a low sun over olive and wheat fields. */
private fun autumn(w: Float, h: Float): DrawScope.() -> Unit {
    val far = curve(w, h, 0.6f, Offset(0.25f, 0.55f), Offset(0.6f, 0.62f), 0.57f)
    val mid = curve(w, h, 0.72f, Offset(0.3f, 0.64f), Offset(0.65f, 0.74f), 0.66f)
    val near = curve(w, h, 0.86f, Offset(0.4f, 0.78f), Offset(0.7f, 0.9f), 0.8f)
    return {
        drawRect(Brush.verticalGradient(0f to Color(0xFF5E6FA3), 0.3f to Color(0xFFC98E7A), 0.55f to Color(0xFFF2B872), 0.62f to Color(0xFFF8DDA0)))
        val sun = Offset(w * 0.72f, h * 0.56f)
        drawCircle(Brush.radialGradient(listOf(Color(0xCCFFF3C8), Color(0x00FFE9A0)), sun, w * 0.35f), w * 0.35f, sun)
        drawCircle(Color(0xFFFFF4D2), w * 0.05f, sun)
        cloud(w * 0.25f, h * 0.18f, w * 0.14f, 0.35f)
        drawPath(far, Brush.verticalGradient(listOf(Color(0xFF8F9A57), Color(0xFF77843F)), startY = h * 0.55f, endY = h * 0.75f))
        drawPath(mid, Brush.verticalGradient(listOf(Color(0xFFD4B65A), Color(0xFFB08E33)), startY = h * 0.64f, endY = h * 0.9f))
        drawPath(near, Brush.verticalGradient(listOf(Color(0xFF7A8B3A), Color(0xFF4E5E20)), startY = h * 0.78f, endY = h))
        // Furrows across the near field.
        for (i in 0 until 9) {
            val y = h * (0.84f + i * 0.02f)
            drawLine(Color(0x2A2C3410), Offset(0f, y + h * 0.01f), Offset(w, y - h * 0.02f), h * 0.004f)
        }
    }
}

/** Azure: cool silver-blue water with ripples spreading out. */
private fun azure(w: Float, h: Float): DrawScope.() -> Unit {
    val center = Offset(w * 0.62f, h * 0.6f)
    return {
        drawRect(Brush.linearGradient(listOf(Color(0xFFE4ECF6), Color(0xFF9FBDE3), Color(0xFF4E7FC0), Color(0xFF2A548F)), Offset.Zero, Offset(w * 0.6f, h)))
        drawCircle(Brush.radialGradient(listOf(Color(0x55FFFFFF), Color(0x00FFFFFF)), center, w * 0.5f), w * 0.5f, center)
        for (i in 1..9) {
            val rx = w * 0.07f * i; val ry = rx * 0.32f
            drawOval(
                Color.White.copy(alpha = (0.42f - i * 0.04f).coerceAtLeast(0.05f)),
                Offset(center.x - rx, center.y - ry), Size(rx * 2, ry * 2), style = Stroke(w * 0.006f),
            )
        }
        for (i in 0 until 6) {
            val y = h * (0.15f + i * 0.13f)
            drawLine(Color(0x22FFFFFF), Offset(-w * 0.1f, y + h * 0.08f), Offset(w * 1.1f, y - h * 0.08f), h * 0.01f)
        }
    }
}

/** Moonrise: a starry indigo sky, a glowing crescent moon and dark hills. */
private fun night(w: Float, h: Float): DrawScope.() -> Unit {
    val rnd = Random(7)
    val stars = List(140) { Triple(Offset(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.7f), rnd.nextFloat() * 1.8f + 0.5f, rnd.nextFloat() * 0.7f + 0.3f) }
    val moonC = Offset(w * 0.7f, h * 0.22f); val r = w * 0.08f
    val moon = Path().apply {
        op(Path().apply { addOval(androidx.compose.ui.geometry.Rect(moonC, r)) },
            Path().apply { addOval(androidx.compose.ui.geometry.Rect(moonC + Offset(r * 0.45f, -r * 0.2f), r * 0.88f)) }, PathOperation.Difference)
    }
    val back = curve(w, h, 0.74f, Offset(0.3f, 0.64f), Offset(0.6f, 0.7f), 0.68f)
    val front = curve(w, h, 0.86f, Offset(0.35f, 0.8f), Offset(0.65f, 0.92f), 0.82f)
    return {
        drawRect(Brush.verticalGradient(0f to Color(0xFF03081C), 0.45f to Color(0xFF0F1D4E), 0.72f to Color(0xFF283E86), 1f to Color(0xFF283E86)))
        for ((p, s, a) in stars) drawCircle(Color.White.copy(alpha = a), s * density / 2f, p)
        drawCircle(Brush.radialGradient(listOf(Color(0x55FFF6C8), Color(0x00FFF6C8)), moonC, r * 3.2f), r * 3.2f, moonC)
        drawPath(moon, Brush.linearGradient(listOf(Color(0xFFFFFBE6), Color(0xFFF1E6B0)), moonC - Offset(r, r), moonC + Offset(r, r)))
        drawPath(back, Brush.verticalGradient(listOf(Color(0xFF14204A), Color(0xFF0A1230)), startY = h * 0.64f, endY = h))
        drawPath(front, Color(0xFF060A1C))
    }
}
