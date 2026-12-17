package com.zc.hsahcguide.ui

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp

internal sealed class TableEntry {
    abstract val changed: Boolean

    class Row(val index: Int?, private val initial: List<String>) : TableEntry() {
        var cells by mutableStateOf(initial)
        override val changed get() = cells != initial
    }

    class Paste : TableEntry() {
        var text by mutableStateOf("")
        override val changed get() = text.isNotEmpty()
    }
}

@Composable
internal fun TableEntryDialog(state: TableEditState, entry: TableEntry) {
    var discard by remember(entry) { mutableStateOf(false) }
    val context = LocalContext.current
    fun cancel() {
        if (entry.changed) discard = true else state.entry = null
    }
    fun append(rows: List<List<String>>) {
        if (state.entry !== entry || rows.isEmpty() || rows.any { it.size != state.form.columns.size }) return
        state.form = state.form.copy(rows = state.form.rows + rows)
        state.entry = null
        Toast.makeText(context, "已追加 ${rows.size} 行，共 ${state.form.rows.size} 行", Toast.LENGTH_SHORT).show()
    }
    when (entry) {
        is TableEntry.Row -> RowInput(state, entry, ::cancel) { append(listOf(entry.cells)) }
        is TableEntry.Paste -> PasteInput(state.form.columns, entry, ::cancel, ::append)
    }
    if (discard) {
        AlertDialog(onDismissRequest = { discard = false }, title = { Text("放弃本次输入？") },
            text = { Text("这些内容还没有写入表格。") },
            confirmButton = { TextButton(onClick = { state.entry = null }) { Text("放弃输入", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { discard = false }) { Text("继续输入") } })
    }
}

@Composable
private fun RowInput(state: TableEditState, entry: TableEntry.Row, onCancel: () -> Unit, onAppend: () -> Unit) {
    val index = entry.index
    val clipboard = LocalClipboardManager.current
    var delete by remember(entry) { mutableStateOf(false) }
    val columns = state.form.columns
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(if (index == null) "录入一行" else "编辑原表第 ${index + 1} 行") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.form.unit.isNotBlank()) item { Text("单位：${state.form.unit}") }
                itemsIndexed(columns) { i, _ ->
                    OutlinedTextField(value = entry.cells[i], onValueChange = { value ->
                        entry.cells = entry.cells.toMutableList().apply { set(i, value) }
                    }, label = { Text("${i + 1} · ${columns.columnName(i)}") }, modifier = Modifier.fillMaxWidth(), maxLines = 4)
                }
                if (index != null) {
                    item {
                        Column {
                            TextButton(onClick = onAppend) { Text("复制为新行（保留原行）") }
                            TextButton(onClick = { clipboard.setText(AnnotatedString(entry.cells.toTabSeparatedText())) }) {
                                Text("复制到剪贴板")
                            }
                            TextButton(onClick = { delete = true }) { Text("删除此行", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (index == null) onAppend()
                else if (state.entry === entry) {
                    val rows = state.form.rows.toMutableList()
                    rows[index] = entry.cells
                    state.form = state.form.copy(rows = rows)
                    state.entry = null
                }
            }) { Text(if (index == null) "添加到表尾" else "应用修改") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("取消") } }
    )
    if (delete && index != null) {
        AlertDialog(onDismissRequest = { delete = false }, title = { Text("删除原表第 ${index + 1} 行？") },
            confirmButton = { TextButton(onClick = {
                if (state.entry === entry) {
                    state.form = state.form.copy(rows = state.form.rows.toMutableList().apply { removeAt(index) })
                    state.entry = null
                }
            }) { Text("删除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { delete = false }) { Text("取消") } })
    }
}

@Composable
private fun PasteInput(columns: List<String>, entry: TableEntry.Paste, onCancel: () -> Unit, onAppend: (List<List<String>>) -> Unit) {
    val clipboard = LocalClipboardManager.current
    val preview = remember(entry.text, columns.size) { parseTablePaste(entry.text, columns.size) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("粘贴多行") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text("${columns.size} 列 · ${columns.joinToString(" / ")}", style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(value = entry.text, onValueChange = { entry.text = it },
                        modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 5,
                        label = { Text("数据（不含表头）") },
                        supportingText = { Text("每行一条，按制表符或英文逗号分列。") })
                    TextButton(onClick = { clipboard.getText()?.text?.let { entry.text = it } }) { Text("从剪贴板粘贴") }
                    Text("预览 · ${preview.rows.size} 行", style = MaterialTheme.typography.titleSmall)
                    preview.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
                itemsIndexed(preview.rows) { index, row ->
                    val mismatch = row.size != columns.size
                    Text("${index + 1} · " + (if (mismatch) "${row.size} 列：" else "") +
                        row.joinToString("  |  ") { it.ifEmpty { "（空）" } },
                        color = if (mismatch) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {
            TextButton(enabled = preview.error == null && preview.rows.isNotEmpty(), onClick = {
                if (preview.error == null) onAppend(preview.rows)
            }) { Text("追加 ${preview.rows.size} 行") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("取消") } }
    )
}

internal fun List<String>.toTabSeparatedText(): String = joinToString("\t") { value ->
    if (value.any { it in "\t\r\n\"," }) "\"${value.replace("\"", "\"\"")}\"" else value
}

internal data class TablePastePreview(val rows: List<List<String>>, val error: String? = null)

// 保留连续分隔符和尾部空单元格。双引号内的换行属于单元格，不另起一行。
internal fun parseTablePaste(text: String, width: Int): TablePastePreview {
    if (text.isBlank()) return TablePastePreview(emptyList())
    val input = text.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
    val separator = if ('\t' in input) '\t' else ','
    val rows = mutableListOf<List<String>>()
    var row = mutableListOf<String>()
    val cell = StringBuilder()
    var quoted = false
    var closed = false
    var i = 0
    fun endCell() {
        row.add(cell.toString())
        cell.clear()
        closed = false
    }
    fun endRow() {
        endCell()
        rows.add(row)
        row = mutableListOf()
    }
    while (i < input.length) {
        val c = input[i++]
        when {
            quoted && c == '"' -> {
                if (input.getOrNull(i) == '"') { cell.append('"'); i++ }
                else { quoted = false; closed = true }
            }
            quoted -> cell.append(c)
            c == separator -> endCell()
            c == '\n' -> endRow()
            closed -> return TablePastePreview(rows, "第 ${rows.size + 1} 行引号后有多余字符，无法追加。")
            c == '"' && cell.isEmpty() -> quoted = true
            else -> cell.append(c)
        }
    }
    if (quoted) return TablePastePreview(rows, "第 ${rows.size + 1} 行缺少结束引号，无法追加。")
    if (!input.endsWith('\n')) endRow()
    val bad = rows.indexOfFirst { it.size != width }
    val error = if (bad < 0) null else "第 ${bad + 1} 行有 ${rows[bad].size} 列，应为 $width 列。列数不符，整批未追加。"
    return TablePastePreview(rows, error)
}
