package com.missngoc.mobile.core.designsystem.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.missngoc.mobile.core.designsystem.theme.Dimens
import com.missngoc.mobile.core.designsystem.theme.MissNgocTheme

/** A column of a [FrozenTable]: its key and width (at least [TableCellMinWidth]). */
data class TableColumn(val key: String, val width: Dp)

val TableCellMinWidth = 48.dp
val TableRowHeight = 48.dp // at least 44dp, the size of a cell target
val TableHeaderHeight = 56.dp

/**
 * A table whose header row and first columns stay in place while the rest scrolls both ways (web: antd Table with
 * `sticky` and `fixed: 'left'`). Rows are composed lazily as they scroll in; every row shares one horizontal scroll,
 * so the columns stay lined up. [top] and [bottom] scroll with the rows (period controls, legend); the header sticks
 * under [top]. The cells draw themselves with [TableCell] or [TableHeader].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun <R> FrozenTable(
    rows: List<R>,
    rowKey: (R) -> Any,
    frozen: List<TableColumn>,
    scrolling: List<TableColumn>,
    header: @Composable (TableColumn) -> Unit,
    cell: @Composable (R, TableColumn) -> Unit,
    modifier: Modifier = Modifier,
    top: (@Composable () -> Unit)? = null,
    bottom: (@Composable () -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    horizontal: ScrollState = rememberScrollState(),
    contentPadding: PaddingValues = PaddingValues(bottom = Dimens.space24 + LocalFabSpace.current),
) {
    val colors = MissNgocTheme.colors
    LazyColumn(modifier.fillMaxSize(), state = listState, contentPadding = contentPadding) {
        if (top != null) item(key = "top", contentType = "top") { top() }
        stickyHeader(key = "header", contentType = "header") {
            TableLine(frozen, scrolling, horizontal, TableHeaderHeight, Modifier.background(colors.tableHead)) { header(it) }
        }
        items(rows, key = rowKey, contentType = { "row" }) { row ->
            TableLine(frozen, scrolling, horizontal, TableRowHeight, Modifier.background(colors.surface)) { cell(row, it) }
        }
        if (bottom != null) item(key = "bottom", contentType = "bottom") { bottom() }
    }
}

@Composable
private fun TableLine(
    frozen: List<TableColumn>,
    scrolling: List<TableColumn>,
    horizontal: ScrollState,
    height: Dp,
    modifier: Modifier,
    content: @Composable (TableColumn) -> Unit,
) {
    val line = MissNgocTheme.colors.border
    Row(modifier.fillMaxWidth().height(height)) {
        // The frozen part ends with a stronger line, as the web's shadow under fixed columns
        Row(Modifier.drawBehind { drawLine(line, Offset(size.width - 1.dp.toPx(), 0f), Offset(size.width - 1.dp.toPx(), size.height), 2.dp.toPx()) }) {
            frozen.forEach { col -> Box(Modifier.width(col.width).height(height)) { content(col) } }
        }
        Row(Modifier.weight(1f).horizontalScroll(horizontal)) {
            scrolling.forEach { col -> Box(Modifier.width(col.width).height(height)) { content(col) } }
        }
    }
}

/**
 * One body cell: [text] on the server's [fill] and [font], tabular numbers, thin grid lines. With [onClick] it is a
 * button of the cell's whole size. [description] is what TalkBack reads ("An · 01/09: X").
 */
@Composable
fun TableCell(
    text: String,
    description: String,
    modifier: Modifier = Modifier,
    fill: Color? = null,
    font: Color? = null,
    bold: Boolean = false,
    alignStart: Boolean = false,
    secondLine: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = MissNgocTheme.colors
    val clickable = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Box(
        modifier
            .fillMaxSize()
            .background(fill ?: Color.Transparent)
            .gridLines(colors.divider)
            .then(clickable)
            .clearAndSetSemantics {
                contentDescription = description
                if (onClick != null) {
                    role = Role.Button
                    onClick { onClick(); true }
                }
            }
            .padding(horizontal = Dimens.space6),
        contentAlignment = if (alignStart) Alignment.CenterStart else Alignment.Center,
    ) {
        Column(horizontalAlignment = if (alignStart) Alignment.Start else Alignment.CenterHorizontally) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum", fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal),
                color = font ?: colors.text,
                maxLines = if (secondLine == null) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (alignStart) TextAlign.Start else TextAlign.Center,
            )
            if (secondLine != null) {
                Text(secondLine, style = MaterialTheme.typography.labelSmall, color = colors.muted, maxLines = 1)
            }
        }
    }
}

/** A header cell: title and subtitle on the server's colors; with [onClick] a button ("Mở bài kiểm tra …"). */
@Composable
fun TableHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    fill: Color? = null,
    font: Color? = null,
    description: String = listOfNotNull(title, subtitle).joinToString(", "),
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = MissNgocTheme.colors
    val clickable = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    Box(
        modifier
            .fillMaxSize()
            .background(fill ?: colors.tableHead)
            .gridLines(colors.border)
            .then(clickable)
            .semantics(mergeDescendants = true) {
                contentDescription = description
                if (onClick != null) role = Role.Button
            }
            .padding(horizontal = Dimens.space4),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = font ?: colors.heading,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                trailing?.invoke()
            }
            if (!subtitle.isNullOrEmpty()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = font ?: colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Right and bottom hairlines, so neighbouring cells share one line. */
private fun Modifier.gridLines(color: Color): Modifier = drawBehind {
    val w = 1.dp.toPx()
    drawLine(color, Offset(size.width - w / 2, 0f), Offset(size.width - w / 2, size.height), w)
    drawLine(color, Offset(0f, size.height - w / 2), Offset(size.width, size.height - w / 2), w)
}

@Preview(widthDp = 360, heightDp = 320)
@Composable
private fun FrozenTablePreview() = MissNgocTheme {
    val names = listOf("Nguyễn Văn An", "Trần Thị Bình", "Lê Minh Châu")
    FrozenTable(
        rows = names,
        rowKey = { it },
        frozen = listOf(TableColumn("name", 140.dp)),
        scrolling = (1..8).map { TableColumn("c$it", 56.dp) },
        header = { col -> if (col.key == "name") TableHeader("Họ tên") else TableHeader("0${col.key.drop(1)}/09", subtitle = "T3") },
        cell = { name, col ->
            if (col.key == "name") TableCell(name, name, alignStart = true) else TableCell("P", "$name · ${col.key}: P", fill = Color(0xFFD9F7BE), onClick = {})
        },
    )
}
