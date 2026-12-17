package com.zc.hsahcguide.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zc.hsahcguide.data.TableDef
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal class TableReader {
    val list = LazyListState()
    val horizontal = ScrollState(0)
    var query by mutableStateOf("")
    var sortColumn by mutableIntStateOf(-1)
    var descending by mutableStateOf(false)
    var expanded by mutableStateOf(false)
}

internal fun List<String>.columnName(index: Int) = getOrNull(index).orEmpty().ifBlank { "列 ${index + 1}" }

// 只改变展示顺序，原下标始终对应真实行。按数值、文本分组比较，空值始终排在最后。
private fun rowOrder(rows: List<List<String>>, query: String, column: Int, descending: Boolean): List<Int> {
    val indices = if (query.isEmpty()) rows.indices.toList() else rows.indices.filter { index ->
        rows[index].any { it.contains(query, ignoreCase = true) }
    }
    if (column < 0) return indices
    data class Key(val index: Int, val text: String, val number: java.math.BigDecimal?)
    return indices.map { index ->
        val text = rows[index].getOrNull(column).orEmpty().trim()
        Key(index, text, text.toBigDecimalOrNull())
    }.sortedWith { a, b ->
        when {
            a.text.isEmpty() || b.text.isEmpty() -> a.text.isEmpty().compareTo(b.text.isEmpty())
            a.number != null && b.number != null -> if (descending) b.number.compareTo(a.number) else a.number.compareTo(b.number)
            a.number != null -> if (descending) 1 else -1
            b.number != null -> if (descending) -1 else 1
            descending -> b.text.compareTo(a.text, ignoreCase = true)
            else -> a.text.compareTo(b.text, ignoreCase = true)
        }
    }.map { it.index }
}

@Composable
internal fun rememberRowOrder(reader: TableReader, columns: List<String>, rows: List<List<String>>): List<Int> {
    val query = reader.query.trim()
    val sort = reader.sortColumn.takeIf { it in columns.indices } ?: -1
    val descending = reader.descending
    return remember(rows, query, sort, descending) { rowOrder(rows, query, sort, descending) }
}

@Composable
fun TableGridView(table: TableDef) {
    TableReadingList(table, remember(table.id) { TableReader() }, Modifier.heightIn(max = 520.dp))
}

@Composable
internal fun TableReadingList(
    table: TableDef,
    reader: TableReader,
    modifier: Modifier,
    footer: LazyListScope.() -> Unit = {}
) {
    val order = rememberRowOrder(reader, table.columns, table.rows)
    var selected by remember(table.id) { mutableIntStateOf(-1) }
    LazyColumn(modifier.fillMaxWidth(), state = reader.list, contentPadding = PaddingValues(bottom = 32.dp)) {
        item { TableSearch(reader, table.columns, order.size, table.rows.size) }
        item {
            Surface(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(table.category.ifBlank { "未分类" }, Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        TextButton(onClick = { reader.expanded = !reader.expanded }) {
                            Text(if (reader.expanded) "收起资料" else "表格资料")
                        }
                    }
                    TableInfo("来源", table.source)
                    TableInfo("单位", table.unit)
                    if (reader.expanded) {
                        TableInfo("表名", table.name)
                        TableInfo("用途与备注", table.description)
                        TableInfo("版本 / 场景", table.gameVersion)
                        TableInfo("记录日期", table.recordedOn)
                        TableInfo("本机更新", remember(table.updatedAt) {
                            if (table.updatedAt > 0) SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date(table.updatedAt)) else ""
                        })
                    }
                }
            }
        }
        tableRows(reader, table.columns, table.rows, order) { selected = it }
        footer()
    }
    if (selected in table.rows.indices) {
        val clipboard = LocalClipboardManager.current
        val row = table.rows[selected]
        AlertDialog(
            onDismissRequest = { selected = -1 },
            title = { Text("原表第 ${selected + 1} 行") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (table.unit.isNotBlank()) item { TableInfo("单位", table.unit) }
                    itemsIndexed(table.columns) { index, _ ->
                        Column {
                            Text("${index + 1} · ${table.columns.columnName(index)}", color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge)
                            SelectionContainer { Text(row.getOrNull(index).orEmpty().ifBlank { "未记录" }) }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { clipboard.setText(AnnotatedString(row.toTabSeparatedText())) }) { Text("复制此行") }
            },
            confirmButton = { TextButton(onClick = { selected = -1 }) { Text("关闭") } }
        )
    }
}

@Composable
private fun TableInfo(label: String, value: String) {
    Text("$label：${value.ifBlank { "未记录" }}", style = MaterialTheme.typography.bodyMedium,
        color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
}

@Composable
internal fun TableSearch(reader: TableReader, columns: List<String>, count: Int, total: Int) {
    var sortMenu by remember { mutableStateOf(false) }
    val sorted = reader.sortColumn in columns.indices
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = reader.query, onValueChange = { reader.query = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
            label = { Text("表内搜索") }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (reader.query.isNotEmpty()) {
                    IconButton(onClick = { reader.query = "" }) { Icon(Icons.Rounded.Close, "清空搜索") }
                }
            }
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (reader.query.isBlank()) "共 $total 行" else "匹配 $count / $total 行", Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.widthIn(max = 150.dp)) {
                TextButton(onClick = { sortMenu = true }) {
                    Text(if (sorted) columns.columnName(reader.sortColumn) else "排序 · 原顺序", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    DropdownMenuItem(text = { Text("恢复原顺序") }, onClick = {
                        reader.sortColumn = -1; reader.descending = false; sortMenu = false
                    })
                    columns.indices.forEach { index ->
                        DropdownMenuItem(text = { Text("${index + 1} · ${columns.columnName(index)}") }, onClick = {
                            reader.sortColumn = index; reader.descending = false; sortMenu = false
                        })
                    }
                }
            }
            if (sorted) {
                TextButton(onClick = { reader.descending = !reader.descending }) {
                    Text(if (reader.descending) "降序" else "升序")
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
internal fun LazyListScope.tableRows(
    reader: TableReader,
    columns: List<String>,
    rows: List<List<String>>,
    order: List<Int>,
    editing: Boolean = false,
    onRow: (Int) -> Unit
) {
    val query = reader.query.trim()
    stickyHeader {
        GridLine(columns, reader.horizontal, null, header = true)
    }
    if (order.isEmpty()) {
        item {
            if (rows.isEmpty()) EmptyState("尚未录入数据", if (editing) "选择“录入一行”或“粘贴多行”。" else "这里只包含表结构，点编辑开始录入。")
            else EmptyState("表内没有匹配项", "请更换关键词或清空搜索。")
        }
    }
    items(order, key = { "row:$it" }) { index ->
        val row = rows[index]
        val colors = MaterialTheme.colorScheme
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .background(if (index % 2 == 0) colors.surface else colors.surfaceContainerLow)
            .clickable(onClickLabel = if (editing) "编辑第 ${index + 1} 行" else "查看第 ${index + 1} 行") { onRow(index) }) {
            if (query.isNotEmpty()) {
                val hits = columns.indices.filter { row.getOrNull(it).orEmpty().contains(query, ignoreCase = true) }
                Text("第 ${index + 1} 行 · 命中 ${hits.joinToString("、") { columns.columnName(it) }}",
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp),
                    style = MaterialTheme.typography.labelMedium, color = colors.primary)
            }
            GridLine(columns, reader.horizontal, index, row = row)
            HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.55f))
        }
    }
}

@Composable
private fun GridLine(columns: List<String>, scroll: ScrollState, index: Int?, header: Boolean = false, row: List<String> = emptyList()) {
    val colors = MaterialTheme.colorScheme
    val frame = if (header) Modifier.background(colors.surface).padding(horizontal = 12.dp)
        .background(colors.primaryContainer, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)) else Modifier
    Row(frame.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (index == null) "原行" else "${index + 1}", Modifier.width(62.dp).padding(8.dp),
            style = MaterialTheme.typography.labelLarge, color = if (header) colors.onPrimaryContainer else colors.primary)
        Row(Modifier.weight(1f).horizontalScroll(scroll)) {
            columns.indices.forEach { c ->
                val value = if (header) columns.columnName(c) else row.getOrNull(c).orEmpty()
                Text(value.ifBlank { "未记录" }, Modifier.width(144.dp).padding(10.dp),
                    style = if (header) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                    maxLines = if (header) 2 else 3, overflow = TextOverflow.Ellipsis,
                    color = when {
                        header -> colors.onPrimaryContainer
                        value.isBlank() -> colors.onSurfaceVariant
                        else -> colors.onSurface
                    })
            }
        }
    }
}
