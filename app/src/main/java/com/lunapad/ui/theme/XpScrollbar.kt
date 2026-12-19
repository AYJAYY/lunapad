package com.lunapad.ui.theme

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** XP scrollbar for a scrolling column. Hidden when everything fits. */
@Composable
fun XpScrollbar(state: ScrollState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    var h by remember { mutableIntStateOf(0) }
    val max = state.maxValue
    if (max <= 0 || max == Int.MAX_VALUE) return
    XpScrollbarCore(
        position = state.value / max.toFloat(),
        visible = if (h == 0) 0.5f else h / (h + max).toFloat(),
        onSeek = { f -> scope.launch { state.scrollTo((f * max).toInt()) } },
        modifier = modifier.onSizeChanged { h = it.height },
    )
}

/** XP scrollbar for a lazy list (approximate, by item). Hidden when everything fits. */
@Composable
fun XpScrollbar(state: LazyListState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val info = state.layoutInfo
    val total = info.totalItemsCount
    val shown = info.visibleItemsInfo.size
    if (total == 0 || shown == 0) return
    val last = info.visibleItemsInfo.last()
    val fitsAll = state.firstVisibleItemIndex == 0 && state.firstVisibleItemScrollOffset == 0 && last.index == total - 1 && last.offset + last.size <= info.viewportEndOffset
    if (fitsAll) return
    val first = info.visibleItemsInfo.first()
    val partial = if (first.size > 0) state.firstVisibleItemScrollOffset / first.size.toFloat() else 0f
    val span = (total - shown + 1).coerceAtLeast(1)
    XpScrollbarCore(
        position = ((state.firstVisibleItemIndex + partial) / span).coerceIn(0f, 1f),
        visible = (shown / total.toFloat()).coerceIn(0.08f, 0.95f),
        onSeek = { f -> scope.launch { state.scrollToItem((f * span).toInt().coerceIn(0, total - 1)) } },
        modifier = modifier,
    )
}

@Composable
private fun XpScrollbarCore(position: Float, visible: Float, onSeek: (Float) -> Unit, modifier: Modifier) {
    val c = Luna.colors
    val pos by rememberUpdatedState(position)
    val vis by rememberUpdatedState(visible)
    val seek by rememberUpdatedState(onSeek)
    Box(
        modifier.width(11.dp).fillMaxHeight()
            .pointerInput(Unit) {
                // Drag the thumb, or tap the track to jump there.
                var grab = 0f
                detectVerticalDragGestures(
                    onDragStart = { o ->
                        val thumbH = (size.height * vis).coerceAtLeast(28.dp.toPx())
                        val top = (size.height - thumbH) * pos
                        grab = if (o.y in top..top + thumbH) o.y - top else thumbH / 2
                    },
                ) { change, _ ->
                    val thumbH = (size.height * vis).coerceAtLeast(28.dp.toPx())
                    val f = ((change.position.y - grab) / (size.height - thumbH)).coerceIn(0f, 1f)
                    seek(f)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { o ->
                    val thumbH = (size.height * vis).coerceAtLeast(28.dp.toPx())
                    seek(((o.y - thumbH / 2) / (size.height - thumbH)).coerceIn(0f, 1f))
                }
            }
            .drawBehind {
                val px = density
                drawRoundRect(c.scrollTrack.copy(alpha = 0.85f), cornerRadius = CornerRadius(3 * px))
                val thumbH = (size.height * visible).coerceAtLeast(28.dp.toPx())
                val top = (size.height - thumbH) * position
                val tl = Offset(1 * px, top); val sz = Size(size.width - 2 * px, thumbH)
                drawRoundRect(Brush.horizontalGradient(c.scrollThumb, startX = tl.x, endX = tl.x + sz.width), tl, sz, CornerRadius(3 * px))
                drawRoundRect(c.scrollBorder, tl, sz, CornerRadius(3 * px), style = Stroke(px))
                // Grip lines in the middle of the thumb.
                val mid = top + thumbH / 2
                for (k in -1..1) {
                    val y = mid + k * 3 * px
                    drawLine(c.scrollGrip, Offset(size.width * 0.3f, y), Offset(size.width * 0.7f, y), px)
                    drawLine(c.scrollBorder.copy(alpha = 0.6f), Offset(size.width * 0.3f, y + px), Offset(size.width * 0.7f, y + px), px)
                }
            },
    )
}
