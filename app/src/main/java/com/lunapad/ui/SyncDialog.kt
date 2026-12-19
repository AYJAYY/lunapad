package com.lunapad.ui

import android.app.Activity
import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lunapad.BuildConfig
import com.lunapad.LunapadApp
import com.lunapad.sync.SyncManager
import com.lunapad.sync.SyncStatus
import com.lunapad.ui.theme.*
import kotlinx.coroutines.launch

enum class SyncLight { Ok, Busy, Offline, Error, Off }

fun SyncStatus.light() = when {
    !signedIn -> SyncLight.Off
    busy -> SyncLight.Busy
    error != null -> SyncLight.Error
    offline -> SyncLight.Offline
    else -> SyncLight.Ok
}

/** The tray icon: two arrows chasing round a coloured disc (green synced, yellow working, grey offline, red trouble). */
@Composable
fun SyncGlyph(light: SyncLight, size: Dp = 20.dp, modifier: Modifier = Modifier) {
    val fill = when (light) {
        SyncLight.Ok -> Color(0xFF3FBF3F); SyncLight.Busy -> Color(0xFFF2B51E); SyncLight.Offline, SyncLight.Off -> Color(0xFF9A9A9A)
        SyncLight.Error -> Color(0xFFE35B33)
    }
    Canvas(modifier.size(size)) {
        val r = this.size.minDimension / 2
        drawCircle(Color(0x55000000), r - 0.3f * density, center + Offset(0f, 0.8f * density))
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), fill, fill.copy(red = fill.red * 0.7f, green = fill.green * 0.7f, blue = fill.blue * 0.7f)), center - Offset(r * 0.35f, r * 0.45f), r * 1.6f), r - 0.5f * density)
        drawCircle(Color(0x66000000), r - 0.5f * density, style = Stroke(1f * density))
        val a = r * 0.5f; val w = r * 0.17f
        val box = Size(a * 2, a * 2); val tl = center - Offset(a, a)
        // Each arrow sweeps 140° and ends in a solid head, pointing round the circle.
        for (startDeg in listOf(200f, 20f)) {
            drawArc(Color.White, startDeg, 125f, false, tl, box, style = Stroke(w, cap = StrokeCap.Butt))
            val end = Math.toRadians((startDeg + 125f).toDouble())
            val p = center + Offset(kotlin.math.cos(end).toFloat(), kotlin.math.sin(end).toFloat()) * a
            val tangent = Offset(-kotlin.math.sin(end).toFloat(), kotlin.math.cos(end).toFloat())
            val normal = Offset(kotlin.math.cos(end).toFloat(), kotlin.math.sin(end).toFloat())
            val head = Path().apply {
                moveTo((p + tangent * (r * 0.32f)).x, (p + tangent * (r * 0.32f)).y)
                lineTo((p + normal * (r * 0.26f)).x, (p + normal * (r * 0.26f)).y)
                lineTo((p - normal * (r * 0.26f)).x, (p - normal * (r * 0.26f)).y)
                close()
            }
            drawPath(head, Color.White)
        }
    }
}

/** Synchronize…: sign in with Google, see when notes last synced, sync now, or sign out. */
@Composable
fun SyncDialog(onClose: () -> Unit) {
    val c = Luna.colors
    val ctx = LocalContext.current
    val sync = (ctx.applicationContext as LunapadApp).sync
    val status by sync.status.collectAsState()
    val scope = rememberCoroutineScope()
    var problem by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    val body = androidx.compose.ui.text.TextStyle(color = c.text, fontSize = 14.sp)
    val server = BuildConfig.SYNC_URL.removePrefix("https://").removePrefix("http://").trimEnd('/')

    fun signIn(block: suspend () -> String?) {
        working = true; problem = null
        scope.launch { problem = block()?.ifBlank { null }; working = false }
    }

    XpDialog(
        "Synchronize", onClose,
        icon = { SyncGlyph(status.light().takeIf { it != SyncLight.Off } ?: SyncLight.Ok, 22.dp) },
        buttons = {
            if (status.signedIn) {
                XpButton("Sign out", { confirmSignOut = true })
                XpButton("Sync now", { scope.launch { sync.sync() } }, enabled = !status.busy)
            }
            XpButton(if (status.signedIn) "Close" else "Cancel", onClose, default = status.signedIn)
        },
    ) {
        if (!status.signedIn) {
            Text("Keep your notes the same on every device, and use them in a browser at $server.", style = body)
            Spacer(Modifier.height(8.dp))
            Text("Sign in with the Google account you use there. Your notes stay on this phone too, and work offline.", style = body.copy(color = c.textSecondary, fontSize = 13.sp))
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                XpButton(if (working) "Signing in…" else "Sign in with Google", {
                    signIn { sync.signInWithGoogle(ctx as Activity) }
                }, default = true, enabled = !working)
            }
            if (SyncManager.testSignIn) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    XpButton("Test sign-in ($server)", { signIn { sync.signInForTesting() } }, enabled = !working, compact = true)
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SyncGlyph(status.light(), 36.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(status.email.orEmpty(), style = body.copy(fontWeight = FontWeight.Bold))
                    Text(
                        when {
                            status.busy -> "Synchronizing…"
                            status.offline -> "Offline. Changes wait here until you're connected."
                            status.lastSynced == 0L -> "Not synchronized yet"
                            System.currentTimeMillis() - status.lastSynced < 60_000 -> "Last synchronized just now"
                            else -> "Last synchronized " + DateUtils.getRelativeTimeSpanString(status.lastSynced, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)
                        },
                        style = body.copy(color = c.textSecondary, fontSize = 13.sp),
                    )
                    Text("Server: $server", style = body.copy(color = c.textSecondary, fontSize = 12.sp))
                }
            }
        }
        (problem ?: status.error)?.let { msg ->
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Top) {
                XpMessageIcon(MessageKind.Error, 24.dp)
                Spacer(Modifier.width(8.dp))
                Text(msg, style = body.copy(fontSize = 13.sp))
            }
        }
    }

    if (confirmSignOut) XpDialog(
        "Sign out", { confirmSignOut = false },
        buttons = {
            XpButton("Sign out", { confirmSignOut = false; scope.launch { sync.signOut() } }, default = true)
            XpButton("Cancel", { confirmSignOut = false })
        },
    ) {
        Row {
            XpMessageIcon(MessageKind.Warning)
            Spacer(Modifier.width(14.dp))
            Text("Stop syncing this phone? Your notes stay here, and on the server.", style = body)
        }
    }
}
