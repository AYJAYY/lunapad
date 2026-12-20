package com.lunapad.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Editor toolbar icons, drawn on a 24x24 grid from SVG path data. The same data is in shared/tool-icons.json and
 * web/js/icons.js, so the app and the web version look alike (ToolIconsTest checks they match).
 * Part kinds: s = stroke 2, t = stroke 1.5, f = fill, h = accent fill (translucent), g = green stroke, r = red stroke.
 */
enum class ToolIcon(val key: String, val parts: List<Pair<String, String>>) {
    Undo("undo", listOf(
        "s" to "M6 9.5h8.5a5 5 0 0 1 0 10H9",
        "f" to "M2.5 9.5 8 4.8v9.4z",
    )),
    Redo("redo", listOf(
        "s" to "M18 9.5H9.5a5 5 0 0 0 0 10H15",
        "f" to "M21.5 9.5 16 4.8v9.4z",
    )),
    Code("code", listOf(
        "s" to "M8 7l-5 5 5 5M16 7l5 5-5 5",
        "t" to "M13.6 5l-3.2 14",
    )),
    Link("link", listOf(
        "s" to "M10 14l4-4",
        "s" to "M8.3 11.7l-2.1 2.1a3.2 3.2 0 0 0 4.5 4.5l2.1-2.1",
        "s" to "M15.7 12.3l2.1-2.1a3.2 3.2 0 0 0-4.5-4.5l-2.1 2.1",
    )),
    Bullet("bullet", listOf(
        "f" to "M3.6 6a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0-3.6 0M3.6 12a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0-3.6 0M3.6 18a1.8 1.8 0 1 0 3.6 0a1.8 1.8 0 1 0-3.6 0",
        "s" to "M10.5 6H21M10.5 12H21M10.5 18H21",
    )),
    Numbered("numbered", listOf(
        "t" to "M4.4 4.6 5.9 3.6V8.4M4.6 8.4h2.6",
        "t" to "M4.2 10.5a1.5 1.5 0 0 1 2.9.5c0 1-2.9 2.6-2.9 2.6h3.1",
        "t" to "M4.3 15.9h2.8l-1.5 1.7a1.4 1.4 0 1 1-1.4 2.1",
        "s" to "M10.5 6H21M10.5 12H21M10.5 18H21",
    )),
    Check("check", listOf(
        "t" to "M3.5 4.5h5.5v5.5H3.5zM3.5 14h5.5v5.5H3.5z",
        "g" to "M4.6 7l1.7 1.8L10.6 3.6",
        "s" to "M12.5 7.2H21M12.5 16.8H21",
    )),
    Quote("quote", listOf(
        "f" to "M3 13.5c0-4.6 2.3-7.8 6.5-8.8v2.7c-2 .8-3 2.2-3.2 4.1h3.2V18H3zM13 13.5c0-4.6 2.3-7.8 6.5-8.8v2.7c-2 .8-3 2.2-3.2 4.1h3.2V18H13z",
    )),
    Table("table", listOf(
        "h" to "M3 4.5h18v5H3z",
        "t" to "M3 4.5h18v15H3zM3 9.5h18M3 14.5h18M9 4.5v15M15 4.5v15",
    )),
    AddRow("addRow", listOf(
        "t" to "M3 3.5h18v10H3zM3 8.5h18M9 3.5v10M15 3.5v10",
        "g" to "M12 15.5v6M9 18.5h6",
    )),
    AddColumn("addCol", listOf(
        "t" to "M2.5 3h11v18h-11zM2.5 9h11M2.5 15h11M8 3v18",
        "g" to "M19 9v6M16 12h6",
    )),
    RemoveRow("delRow", listOf(
        "t" to "M3 3.5h18v10H3zM3 8.5h18M9 3.5v10M15 3.5v10",
        "r" to "M9 18.5h6",
    )),
    RemoveColumn("delCol", listOf(
        "t" to "M2.5 3h11v18h-11zM2.5 9h11M2.5 15h11M8 3v18",
        "r" to "M16 12h6",
    )),
    DeleteTable("delTable", listOf(
        "t" to "M2.5 3.5h14v12h-14zM2.5 7.5h14M2.5 11.5h14M7.2 3.5v12M11.8 3.5v12",
        "r" to "M16 16l5.5 5.5M21.5 16 16 21.5",
    )),
}

private val Green = Color(0xFF2E9B2E)
private val Red = Color(0xFFC0281B)

@Composable
fun ToolIconGlyph(icon: ToolIcon, color: Color, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val accent = Luna.colors.accent
    val paths = remember(icon) { icon.parts.map { (kind, d) -> kind to PathParser().parsePathString(d).toPath() } }
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 24f
        scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            for ((kind, path) in paths) {
                fun stroke(w: Float) = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
                when (kind) {
                    "s" -> drawPath(path, color, style = stroke(2f))
                    "t" -> drawPath(path, color, style = stroke(1.5f))
                    "f" -> drawPath(path, color, style = Fill)
                    "h" -> drawPath(path, accent.copy(alpha = 0.35f), style = Fill)
                    "g" -> drawPath(path, Green, style = stroke(2.2f))
                    "r" -> drawPath(path, Red, style = stroke(2.2f))
                }
            }
        }
    }
}
