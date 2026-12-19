package com.lunapad.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import com.lunapad.ui.theme.*
import kotlinx.coroutines.delay

/**
 * A short XP-style start-up screen: black, the logo and wordmark, and a track of three glowing blocks
 * sliding across. Shows for well under a second; a tap skips it.
 */
@Composable
fun BootScreen(onDone: () -> Unit) {
    val c = Luna.colors
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) { delay(850); done() }
    // Driven by the frame clock rather than an animation spec, so it still moves with system animations off.
    var x by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        while (true) withFrameMillis { now -> x = -0.25f + 1.35f * (((now - start) % 1100) / 1100f) }
    }
    val blocks = if (c.dark) listOf(Color(0xFFB4CDFF), c.link, c.selection) else listOf(c.caption[0], c.caption[1], c.caption[2])

    Box(
        Modifier.fillMaxSize().background(Color.Black).clickable(remember { MutableInteractionSource() }, null) { done() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LunaLogo(110.dp)
            Spacer(Modifier.height(14.dp))
            Wordmark(40)
            Spacer(Modifier.height(48.dp))
            Canvas(Modifier.size(width = 160.dp, height = 20.dp)) {
                val px = density
                drawRoundRect(Color(0xFF0C0C0C), cornerRadius = CornerRadius(4 * px))
                drawRoundRect(Color(0xFFB2B2B2), cornerRadius = CornerRadius(4 * px), style = Stroke(1.5f * px))
                val bw = 9 * px; val gap = 2.5f * px; val bh = size.height - 7 * px
                clipRect(2 * px, 2 * px, size.width - 2 * px, size.height - 2 * px) {
                    for (i in 0 until 3) {
                        val left = x * size.width + i * (bw + gap)
                        drawRoundRect(Brush.verticalGradient(blocks, startY = 3.5f * px, endY = 3.5f * px + bh), Offset(left, 3.5f * px), Size(bw, bh), CornerRadius(1.5f * px))
                    }
                }
            }
        }
    }
}
