package com.lunapad.ui.editor

import com.lunapad.ui.theme.ToolIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lunapad.doc.TableBlock
import com.lunapad.ui.theme.Luna
import com.lunapad.ui.theme.XpButton

enum class TableOp { AddRow, AddColumn, RemoveRow, RemoveColumn, Delete }

/** A table drawn like an XP list view: blue-grey grid lines, a beige header row, editable cells. */
@Composable
fun TableView(
    table: TableBlock,
    focusedCell: Pair<Int, Int>?,
    valueOf: (row: Int, col: Int) -> TextFieldValue,
    requesterOf: (row: Int, col: Int) -> FocusRequester,
    onCellChange: (row: Int, col: Int, TextFieldValue) -> Unit,
    onCellFocused: (row: Int, col: Int) -> Unit,
    onOp: (TableOp) -> Unit,
) {
    val c = Luna.colors
    val cellStyle = TextStyle(color = c.text, fontSize = 15.sp, lineHeight = 22.sp, lineHeightStyle = CENTERED)
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        if (focusedCell != null) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                XpButton("Row", { onOp(TableOp.AddRow) }, compact = true, icon = ToolIcon.AddRow)
                XpButton("Column", { onOp(TableOp.AddColumn) }, compact = true, icon = ToolIcon.AddColumn)
                XpButton("Row", { onOp(TableOp.RemoveRow) }, compact = true, icon = ToolIcon.RemoveRow)
                XpButton("Column", { onOp(TableOp.RemoveColumn) }, compact = true, icon = ToolIcon.RemoveColumn)
                XpButton("Table", { onOp(TableOp.Delete) }, compact = true, danger = true, icon = ToolIcon.DeleteTable)
            }
        }
        Column(Modifier.fillMaxWidth().border(1.dp, c.fieldBorder)) {
            table.rows.forEachIndexed { r, cells ->
                if (r > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(c.fieldBorder.copy(alpha = 0.6f)))
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                        .then(if (r == 0) Modifier.background(Brush.verticalGradient(listOf(c.rebarTop, c.rebarBottom))) else Modifier),
                ) {
                    cells.forEachIndexed { col, cell ->
                        if (col > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(c.fieldBorder.copy(alpha = 0.6f)))
                        RichTextField(
                            rt = cell,
                            value = valueOf(r, col),
                            onValueChange = { onCellChange(r, col, it) },
                            colors = c,
                            textStyle = cellStyle,
                            header = r == 0,
                            focusRequester = requesterOf(r, col),
                            onFocused = { onCellFocused(r, col) },
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
