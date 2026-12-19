package com.lunapad.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Windows XP "Luna" palette (and its black sibling, Royale Noir, for dark mode). */
class LunaColors(
    val dark: Boolean,
    /** Classic XP window body (cream). */
    val window: Color,
    /** Text areas, list panels. */
    val content: Color,
    val stripe: Color,
    val text: Color,
    val textSecondary: Color,
    /** XP's warm grey separator line. */
    val hairline: Color,
    /** Text box border. */
    val fieldBorder: Color,
    val selection: Color,
    val link: Color,
    /** Title bar gradient stops, top to bottom. */
    val title: List<Color>,
    val titleEdge: Color,
    /** Explorer task pane background, top to bottom. */
    val pane: List<Color>,
    val taskHeaderStart: Color, val taskHeaderEnd: Color, val taskHeaderText: Color,
    val balloon: Color, val balloonBorder: Color, val balloonText: Color,
    val buttonTop: Color, val buttonMid: Color, val buttonBottom: Color, val buttonBorder: Color, val buttonText: Color,
    val rebarTop: Color, val rebarBottom: Color,
    val toolHotFill: Color, val toolHotBorder: Color,
)

val LunaBlue = LunaColors(
    dark = false,
    window = Color(0xFFECE9D8), content = Color(0xFFFFFFFF), stripe = Color(0xFFF1F5FB),
    text = Color(0xFF151515), textSecondary = Color(0xFF6D6D6D),
    hairline = Color(0xFFACA899), fieldBorder = Color(0xFF7F9DB9),
    selection = Color(0xFF316AC5), link = Color(0xFF0033CC),
    title = listOf(Color(0xFF3D95FF), Color(0xFF0A6AF5), Color(0xFF0058EE), Color(0xFF0054E3), Color(0xFF0044D0)),
    titleEdge = Color(0xFF0031A8),
    pane = listOf(Color(0xFF7BA2E7), Color(0xFF6375D6)),
    taskHeaderStart = Color(0xFFFFFFFF), taskHeaderEnd = Color(0xFFC6D3F7), taskHeaderText = Color(0xFF215DC6),
    balloon = Color(0xFFFFFFE1), balloonBorder = Color(0xFF000000), balloonText = Color(0xFF000000),
    buttonTop = Color(0xFFFFFFFF), buttonMid = Color(0xFFECEBE6), buttonBottom = Color(0xFFD6D0C5),
    buttonBorder = Color(0xFF003C74), buttonText = Color(0xFF000000),
    rebarTop = Color(0xFFF7F6F1), rebarBottom = Color(0xFFE3E0D2),
    toolHotFill = Color(0xFFC1D2EE), toolHotBorder = Color(0xFF316AC5),
)

/** Royale Noir: the black XP theme that never shipped. */
val RoyaleNoir = LunaColors(
    dark = true,
    window = Color(0xFF2B2B2B), content = Color(0xFF1E1E1E), stripe = Color(0xFF25272B),
    text = Color(0xFFECECEC), textSecondary = Color(0xFFA0A0A0),
    hairline = Color(0xFF474747), fieldBorder = Color(0xFF5A6578),
    selection = Color(0xFF3A6FD8), link = Color(0xFF7FA8FF),
    title = listOf(Color(0xFF6A6A6A), Color(0xFF353535), Color(0xFF1C1C1C), Color(0xFF121212), Color(0xFF050505)),
    titleEdge = Color(0xFF000000),
    pane = listOf(Color(0xFF2A2D33), Color(0xFF1B1D21)),
    taskHeaderStart = Color(0xFF454A54), taskHeaderEnd = Color(0xFF2C3038), taskHeaderText = Color(0xFF9DBBF5),
    balloon = Color(0xFF3A3720), balloonBorder = Color(0xFF8A8350), balloonText = Color(0xFFF2EFD0),
    buttonTop = Color(0xFF5E6168), buttonMid = Color(0xFF46494F), buttonBottom = Color(0xFF34363B),
    buttonBorder = Color(0xFF0D0D0D), buttonText = Color(0xFFEEEEEE),
    rebarTop = Color(0xFF38393D), rebarBottom = Color(0xFF2A2B2E),
    toolHotFill = Color(0xFF2E4A80), toolHotBorder = Color(0xFF5D8BE0),
)

val LocalLuna = staticCompositionLocalOf { LunaBlue }
object Luna { val colors: LunaColors @Composable get() = LocalLuna.current }

@Composable
fun LunaTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val c = if (dark) RoyaleNoir else LunaBlue
    val scheme = if (dark) darkColorScheme(primary = c.selection, background = c.window, surface = c.content, onSurface = c.text, onBackground = c.text)
    else lightColorScheme(primary = c.selection, background = c.window, surface = c.content, onSurface = c.text, onBackground = c.text)
    CompositionLocalProvider(LocalLuna provides c) { MaterialTheme(colorScheme = scheme, content = content) }
}

/** Explorer task-pane background (blue-violet in Luna). */
fun Modifier.lunaPane(c: LunaColors) = background(Brush.verticalGradient(c.pane))

/** XP title-bar text: bold white with a hard dark shadow. */
val TitleTextStyle = TextStyle(
    color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
    shadow = Shadow(Color(0xAA0A1A4A), Offset(1.5f, 1.5f), 1.5f),
)

/**
 * The XP title bar: Luna's blue gradient, drawn behind the status bar too, with a darker bottom edge.
 */
@Composable
fun LunaTitleBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = Luna.colors
    Column(modifier.fillMaxWidth().background(Brush.verticalGradient(0f to c.title[0], 0.06f to c.title[1], 0.45f to c.title[2], 0.9f to c.title[3], 1f to c.title[4]))) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.titleEdge))
    }
}

@Composable
fun RowScope.TitleText(text: String) {
    Text(text, style = TitleTextStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
}
