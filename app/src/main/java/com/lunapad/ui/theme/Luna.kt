package com.lunapad.ui.theme

import androidx.compose.foundation.background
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

/** One Windows XP colour scheme (Luna Blue, Olive Green, Silver) or its black sibling, Royale Noir. */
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
    /** Glyphs: list bullets, pins, document lines. */
    val accent: Color,
    /** Title bar gradient stops, top to bottom. */
    val title: List<Color>,
    val titleEdge: Color,
    val titleText: Color,
    val titleShadow: Color,
    /** Status bar icons drawn light (on a dark title bar). */
    val statusBarDark: Boolean,
    /** Explorer task pane background, top to bottom. */
    val pane: List<Color>,
    val taskHeaderStart: Color, val taskHeaderEnd: Color, val taskHeaderText: Color,
    val balloon: Color, val balloonBorder: Color, val balloonText: Color,
    val buttonTop: Color, val buttonMid: Color, val buttonBottom: Color, val buttonBorder: Color, val buttonText: Color,
    val rebarTop: Color, val rebarBottom: Color,
    val toolHotFill: Color, val toolHotBorder: Color,
    /** Title-bar caption buttons, top to bottom, and their glyph colour. */
    val caption: List<Color>, val captionGlyph: Color,
    val scrollTrack: Color, val scrollThumb: List<Color>, val scrollBorder: Color, val scrollGrip: Color,
    /** Start menu: right column and its link text. */
    val startRight: Color, val startRightText: Color,
)

val LunaBlue = LunaColors(
    dark = false,
    window = Color(0xFFECE9D8), content = Color(0xFFFFFFFF), stripe = Color(0xFFF1F5FB),
    text = Color(0xFF151515), textSecondary = Color(0xFF6D6D6D),
    hairline = Color(0xFFACA899), fieldBorder = Color(0xFF7F9DB9),
    selection = Color(0xFF316AC5), link = Color(0xFF0033CC), accent = Color(0xFF1F5FD6),
    title = listOf(Color(0xFF3D95FF), Color(0xFF0A6AF5), Color(0xFF0058EE), Color(0xFF0054E3), Color(0xFF0044D0)),
    titleEdge = Color(0xFF0031A8), titleText = Color.White, titleShadow = Color(0xAA0A1A4A), statusBarDark = true,
    pane = listOf(Color(0xFF7BA2E7), Color(0xFF6375D6)),
    taskHeaderStart = Color(0xFFFFFFFF), taskHeaderEnd = Color(0xFFC6D3F7), taskHeaderText = Color(0xFF215DC6),
    balloon = Color(0xFFFFFFE1), balloonBorder = Color(0xFF000000), balloonText = Color(0xFF000000),
    buttonTop = Color(0xFFFFFFFF), buttonMid = Color(0xFFECEBE6), buttonBottom = Color(0xFFD6D0C5),
    buttonBorder = Color(0xFF003C74), buttonText = Color(0xFF000000),
    rebarTop = Color(0xFFF7F6F1), rebarBottom = Color(0xFFE3E0D2),
    toolHotFill = Color(0xFFC1D2EE), toolHotBorder = Color(0xFF316AC5),
    caption = listOf(Color(0xFF5C9BFF), Color(0xFF2A6CF0), Color(0xFF1C55D8)), captionGlyph = Color.White,
    scrollTrack = Color(0xFFF3F1EC), scrollThumb = listOf(Color(0xFFCADAFC), Color(0xFFB4CAF6), Color(0xFFA4BEF4)),
    scrollBorder = Color(0xFF8DA8E0), scrollGrip = Color(0xFFEEF3FE),
    startRight = Color(0xFFD3E5FA), startRightText = Color(0xFF0A246A),
)

/** XP "Homestead": olive title bars, sage task panes. */
val OliveGreen = LunaColors(
    dark = false,
    window = Color(0xFFECE9D8), content = Color(0xFFFFFFFF), stripe = Color(0xFFF4F6EC),
    text = Color(0xFF151515), textSecondary = Color(0xFF6D6D6D),
    hairline = Color(0xFFACA899), fieldBorder = Color(0xFFA4B97F),
    selection = Color(0xFF93A070), link = Color(0xFF3E5A16), accent = Color(0xFF6B8E3A),
    title = listOf(Color(0xFFD7E3B6), Color(0xFFB2C68B), Color(0xFF95AC6D), Color(0xFF889F60), Color(0xFF768C4F)),
    titleEdge = Color(0xFF5E7A3A), titleText = Color.White, titleShadow = Color(0xAA3A4A1A), statusBarDark = true,
    pane = listOf(Color(0xFFCCD9AD), Color(0xFFA5BB7C)),
    taskHeaderStart = Color(0xFFFFFFF2), taskHeaderEnd = Color(0xFFE0E7B8), taskHeaderText = Color(0xFF56662D),
    balloon = Color(0xFFFFFFE1), balloonBorder = Color(0xFF000000), balloonText = Color(0xFF000000),
    buttonTop = Color(0xFFFFFFFF), buttonMid = Color(0xFFEDEEE4), buttonBottom = Color(0xFFD5D6C5),
    buttonBorder = Color(0xFF37622D), buttonText = Color(0xFF000000),
    rebarTop = Color(0xFFF7F6F1), rebarBottom = Color(0xFFE3E0D2),
    toolHotFill = Color(0xFFDCE4C4), toolHotBorder = Color(0xFF8BA169),
    caption = listOf(Color(0xFFCFDDB0), Color(0xFFA2B77A), Color(0xFF86A057)), captionGlyph = Color.White,
    scrollTrack = Color(0xFFF3F1EC), scrollThumb = listOf(Color(0xFFE6EDCF), Color(0xFFCFDCAA), Color(0xFFBCCE8E)),
    scrollBorder = Color(0xFFA0B47A), scrollGrip = Color(0xFFF6F9EC),
    startRight = Color(0xFFE6EDD2), startRightText = Color(0xFF3B4A1C),
)

/** XP "Metallic": silver title bars with dark text, lavender-grey panes. */
val Silver = LunaColors(
    dark = false,
    window = Color(0xFFECE9D8), content = Color(0xFFFFFFFF), stripe = Color(0xFFF4F4F8),
    text = Color(0xFF151515), textSecondary = Color(0xFF6D6D6D),
    hairline = Color(0xFFACA899), fieldBorder = Color(0xFFA5ACB5),
    selection = Color(0xFF7F86A5), link = Color(0xFF2B3C7A), accent = Color(0xFF5B6587),
    title = listOf(Color(0xFFFFFFFF), Color(0xFFEDEDF3), Color(0xFFD7D7E3), Color(0xFFC0C0D2), Color(0xFFA6A5BC)),
    titleEdge = Color(0xFF8A89A0), titleText = Color(0xFF151515), titleShadow = Color(0x88FFFFFF), statusBarDark = false,
    pane = listOf(Color(0xFFC4C8D4), Color(0xFFA9ABBE)),
    taskHeaderStart = Color(0xFFFFFFFF), taskHeaderEnd = Color(0xFFD6D7E0), taskHeaderText = Color(0xFF3F3D3D),
    balloon = Color(0xFFFFFFE1), balloonBorder = Color(0xFF000000), balloonText = Color(0xFF000000),
    buttonTop = Color(0xFFFFFFFF), buttonMid = Color(0xFFEEEEF2), buttonBottom = Color(0xFFD3D3DD),
    buttonBorder = Color(0xFF4C4C6C), buttonText = Color(0xFF000000),
    rebarTop = Color(0xFFF9F9FB), rebarBottom = Color(0xFFE2E2EA),
    toolHotFill = Color(0xFFE3E3EC), toolHotBorder = Color(0xFF8C8CA8),
    caption = listOf(Color(0xFFFFFFFF), Color(0xFFE1E1EA), Color(0xFFC3C3D3)), captionGlyph = Color(0xFF34344A),
    scrollTrack = Color(0xFFF5F5F8), scrollThumb = listOf(Color(0xFFFFFFFF), Color(0xFFE6E6EE), Color(0xFFD3D3DE)),
    scrollBorder = Color(0xFFA0A0B5), scrollGrip = Color(0xFF9C9CB0),
    startRight = Color(0xFFEDEDF3), startRightText = Color(0xFF2E2E44),
)

/** Royale Noir: the black XP theme that never shipped. */
val RoyaleNoir = LunaColors(
    dark = true,
    window = Color(0xFF2B2B2B), content = Color(0xFF1E1E1E), stripe = Color(0xFF25272B),
    text = Color(0xFFECECEC), textSecondary = Color(0xFFA0A0A0),
    hairline = Color(0xFF474747), fieldBorder = Color(0xFF5A6578),
    selection = Color(0xFF3A6FD8), link = Color(0xFF7FA8FF), accent = Color(0xFF7FA8FF),
    title = listOf(Color(0xFF6A6A6A), Color(0xFF353535), Color(0xFF1C1C1C), Color(0xFF121212), Color(0xFF050505)),
    titleEdge = Color(0xFF000000), titleText = Color.White, titleShadow = Color(0xAA000000), statusBarDark = true,
    pane = listOf(Color(0xFF2A2D33), Color(0xFF1B1D21)),
    taskHeaderStart = Color(0xFF454A54), taskHeaderEnd = Color(0xFF2C3038), taskHeaderText = Color(0xFF9DBBF5),
    balloon = Color(0xFF3A3720), balloonBorder = Color(0xFF8A8350), balloonText = Color(0xFFF2EFD0),
    buttonTop = Color(0xFF5E6168), buttonMid = Color(0xFF46494F), buttonBottom = Color(0xFF34363B),
    buttonBorder = Color(0xFF0D0D0D), buttonText = Color(0xFFEEEEEE),
    rebarTop = Color(0xFF38393D), rebarBottom = Color(0xFF2A2B2E),
    toolHotFill = Color(0xFF2E4A80), toolHotBorder = Color(0xFF5D8BE0),
    caption = listOf(Color(0xFF5A5A5A), Color(0xFF353535), Color(0xFF1E1E1E)), captionGlyph = Color.White,
    scrollTrack = Color(0xFF26272A), scrollThumb = listOf(Color(0xFF5E6168), Color(0xFF4A4D54), Color(0xFF3C3F45)),
    scrollBorder = Color(0xFF15161A), scrollGrip = Color(0xFF7A7E88),
    startRight = Color(0xFF2C3038), startRightText = Color(0xFFDCE6FA),
)

val LocalLuna = staticCompositionLocalOf { LunaBlue }
object Luna { val colors: LunaColors @Composable get() = LocalLuna.current }

@Composable
fun LunaTheme(scheme: Scheme = Scheme.Blue, content: @Composable () -> Unit) {
    val c = scheme.colors
    val scheme3 = if (c.dark) darkColorScheme(primary = c.selection, background = c.window, surface = c.content, onSurface = c.text, onBackground = c.text)
    else lightColorScheme(primary = c.selection, background = c.window, surface = c.content, onSurface = c.text, onBackground = c.text)
    CompositionLocalProvider(LocalLuna provides c) { MaterialTheme(colorScheme = scheme3, content = content) }
}

/** Explorer task-pane background. */
fun Modifier.lunaPane(c: LunaColors) = background(Brush.verticalGradient(c.pane))

/** XP title-bar text: bold, with a hard shadow (white in most schemes, dark on Silver). */
val TitleTextStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)

@Composable
fun titleTextStyle(c: LunaColors = Luna.colors) = TitleTextStyle.copy(color = c.titleText, shadow = Shadow(c.titleShadow, Offset(1.5f, 1.5f), 1.5f))

/** Title-bar gradient for any palette. */
fun titleBrush(c: LunaColors) = Brush.verticalGradient(0f to c.title[0], 0.06f to c.title[1], 0.45f to c.title[2], 0.9f to c.title[3], 1f to c.title[4])

/**
 * The XP title bar: the scheme's gradient, drawn behind the status bar too, with a darker bottom edge.
 */
@Composable
fun LunaTitleBar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = Luna.colors
    Column(modifier.fillMaxWidth().background(titleBrush(c))) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(56.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.titleEdge))
    }
}

/** Just the title gradient behind the status bar, for screens whose bar sits at the bottom. */
@Composable
fun LunaStatusStrip(modifier: Modifier = Modifier) {
    val c = Luna.colors
    Column(modifier.fillMaxWidth().background(titleBrush(c))) {
        Spacer(Modifier.fillMaxWidth().statusBarsPadding())
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.titleEdge))
    }
}

/** The XP taskbar along the bottom: the scheme's gradient with a bright top edge, behind the nav bar too. */
@Composable
fun LunaTaskbar(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val c = Luna.colors
    Column(modifier.fillMaxWidth().background(titleBrush(c))) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.titleEdge))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = if (c.dark) 0.25f else 0.55f)))
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
        Spacer(Modifier.fillMaxWidth().navigationBarsPadding())
    }
}

/** Height of [LunaTaskbar] above the nav bar, for things that float just over it. */
val TaskbarHeight = 58.dp

@Composable
fun RowScope.TitleText(text: String) {
    Text(text, style = titleTextStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
}
