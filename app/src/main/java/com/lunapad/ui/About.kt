package com.lunapad.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lunapad.ui.theme.*

private const val REPO = "https://github.com/AYJAYY/lunapad"

/** The wordmark: white "Luna" and an orange "pad". */
@Composable
fun Wordmark(size: Int, modifier: Modifier = Modifier) {
    val shadow = Shadow(Color(0x99000000), Offset(2f, 2f), 4f)
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = Color.White)) { append("Luna") }
            withStyle(SpanStyle(color = Color(0xFFFF9A1F), fontStyle = FontStyle.Italic)) { append("pad") }
        },
        style = TextStyle(fontSize = size.sp, fontWeight = FontWeight.Bold, shadow = shadow),
        modifier = modifier,
    )
}

@Composable
fun AboutBox(wallpaper: Wallpaper, onClose: () -> Unit) {
    val c = Luna.colors
    val ctx = LocalContext.current
    val version = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "1.0"
    XpDialog(
        title = "About Lunapad",
        onClose = onClose,
        icon = { LunaLogo(20.dp) },
        buttons = { XpButton("OK", onClose, default = true) },
    ) {
        Box(Modifier.fillMaxWidth().height(96.dp)) {
            WallpaperView(if (wallpaper == Wallpaper.None) Wallpaper.Hill else wallpaper, Modifier.fillMaxSize(), alignment = androidx.compose.ui.BiasAlignment(0f, 0.12f))
            Row(Modifier.align(Alignment.CenterStart).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                LunaLogo(64.dp)
                Spacer(Modifier.width(10.dp))
                Wordmark(30)
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFFF7A949)))
        Spacer(Modifier.height(12.dp))
        val body = TextStyle(color = c.text, fontSize = 14.sp)
        Text("Lunapad", style = body.copy(fontWeight = FontWeight.Bold))
        Text("Version $version", style = body)
        Spacer(Modifier.height(8.dp))
        Text("A fast, simple notes app, dressed in the Windows XP look.", style = body)
        Spacer(Modifier.height(8.dp))
        Text(
            REPO.removePrefix("https://"), style = body.copy(color = c.link, textDecoration = TextDecoration.Underline),
            modifier = Modifier.clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(REPO))) } },
        )
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
        Spacer(Modifier.height(8.dp))
        Text(
            "Windows XP is a trademark of Microsoft. Lunapad is an independent project inspired by its look; it contains no Microsoft code or assets.",
            style = TextStyle(color = c.textSecondary, fontSize = 11.sp),
        )
    }
}
