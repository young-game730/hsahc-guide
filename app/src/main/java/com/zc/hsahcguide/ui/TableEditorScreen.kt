package com.zc.hsahcguide.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zc.hsahcguide.data.TableDef
import com.zc.hsahcguide.data.TableForm
import com.zc.hsahcguide.vm.AppViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal data class TableEditKey(val id: String?, val template: String?)

internal class TableEditState(private val initial: TableForm) {
    var form by mutableStateOf(initial)
    val reader = TableReader()
    var showInfo by mutableStateOf(initial.id == null)
    var showColumns by mutableStateOf(false)
    var entry by mutableStateOf<TableEntry?>(null)
    val dirty get() = form != initial || entry?.changed == true
    var finished = false

    fun removeColumn(index: Int) {
        if (form.columns.size <= 1) return
        form = form.copy(
            columns = form.columns.filterIndexed { i, _ -> i != index },
            rows = form.rows.map { row -> row.filterIndexed { i, _ -> i != index } }
        )
        when {
            reader.sortColumn == index -> reader.sortColumn = -1
            reader.sortColumn > index -> reader.sortColumn--
        }
    }
}

private fun initialForm(table: TableDef?, template: TableTemplate): TableForm {
    if (table == null) return TableForm(
        name = if (template.id == "blank" || template.id == "custom") "" else template.name,
        category = template.category, columns = template.columns
    )
    // 旧表行宽可能不一致，补齐缺失的表头或单元格，不截断已有值。
    val width = maxOf(1, table.columns.size, table.rows.maxOfOrNull { it.size } ?: 0)
    return TableForm(
        id = table.id, name = table.name, category = table.category, description = table.description,
        columns = List(width) { table.columns.columnName(it) },
        rows = table.rows.map { row -> if (row.size == width) row else row + List(width - row.size) { "" } },
        favorite = table.favorite, origin = table.origin, createdAt = table.createdAt,
        source = table.source, gameVersion = table.gameVersion, recordedOn = table.recordedOn, unit = table.unit
    )
}

@Composable
fun TableEditorScreen(
    vm: AppViewModel,
    tableId: String?,
    templateId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit
) {
    val ui = viewModel<TableUiState>()
    val table = vm.table(tableId)
    if (tableId != null && table == null) {
        DemoHeader("数据表不存在", "可能已被删除", onBack)
        return
    }
    val template = TABLE_TEMPLATES.firstOrNull { it.id == templateId } ?: TABLE_TEMPLATES.first()
    val key = TableEditKey(tableId, if (tableId == null) template.id else null)
    val state = remember(key) { ui.interrupted[key] ?: TableEditState(initialForm(table, template)) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var saving by remember(key) { mutableStateOf(false) }
    var confirmExit by remember(key) { mutableStateOf(false) }
    var deleteColumn by remember(key) { mutableIntStateOf(-1) }
    val form = state.form
    val reader = state.reader
    val order = rememberRowOrder(reader, form.columns, form.rows)

    DisposableEffect(state) {
        onDispose {
            if (!state.finished && state.dirty) ui.interrupted[key] = state
            else ui.interrupted.remove(key)
        }
    }
    fun finish() {
        state.finished = true
        ui.interrupted.remove(key)
        focus.clearFocus()
    }
    fun requestExit() {
        if (saving) return
        if (state.dirty) confirmExit = true else { finish(); onBack() }
    }
    fun save() {
        if (saving || state.finished) return
        val snapshot = state.form
        val error = when {
            snapshot.name.isBlank() -> "请填写表名"
            snapshot.columns.any { it.isBlank() } -> "请填写所有列名"
            snapshot.rows.any { it.size != snapshot.columns.size } -> "有行的列数与表头不符"
            else -> null
        }
        if (error != null) {
            state.showInfo = snapshot.name.isBlank()
            state.showColumns = !state.showInfo
            scope.launch { reader.list.scrollToItem(0) }
            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
            return
        }
        focus.clearFocus()
        saving = true
        scope.launch {
            try {
                val id = vm.saveTable(snapshot.copy(columns = snapshot.columns.map { it.trim() }))
                finish()
                onSaved(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(context, "保存失败：${e.message ?: "请重试"}", Toast.LENGTH_LONG).show()
            } finally {
                saving = false
            }
        }
    }
    BackHandler { requestExit() }
    Column(Modifier.fillMaxSize().imePadding()) {
        DemoHeader(if (tableId == null) "新建数据表" else "编辑数据表",
            "${form.rows.size} 行 × ${form.columns.size} 列" + if (state.dirty) " · 未保存" else "", ::requestExit) {
            IconButton(onClick = { scope.launch { reader.list.scrollToItem(0) } }) {
                Icon(Icons.Rounded.Search, "回到表内搜索")
            }
            TextButton(onClick = ::save, enabled = !saving) { Text(if (saving) "保存中" else "保存") }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { focus.clearFocus(); state.entry = TableEntry.Row(null, List(form.columns.size) { "" }) }) {
                Icon(Icons.Rounded.Add, null); Text("录入一行")
            }
            TextButton(onClick = { focus.clearFocus(); state.entry = TableEntry.Paste() }) { Text("粘贴多行") }
            TextButton(onClick = {
                focus.clearFocus()
                state.showInfo = !state.showInfo
                if (state.showInfo) {
                    state.showColumns = false
                    scope.launch { reader.list.scrollToItem(0) }
                }
            }) { Text(if (state.showInfo) "收起资料" else "表格资料") }
            TextButton(onClick = {
                focus.clearFocus()
                state.showColumns = !state.showColumns
                if (state.showColumns) {
                    state.showInfo = false
                    scope.launch { reader.list.scrollToItem(0) }
                }
            }) { Text(if (state.showColumns) "收起列" else "管理列") }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = reader.list, contentPadding = PaddingValues(bottom = 40.dp)) {
            item { TableSearch(reader, form.columns, order.size, form.rows.size) }
            if (state.showInfo) {
                item { TableFormFields(state, if (tableId == null) template.unitHint else "按需注明各列单位") }
            }
            if (state.showColumns) {
                itemsIndexed(form.columns) { index, name ->
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = name, singleLine = true, modifier = Modifier.weight(1f),
                            onValueChange = { value ->
                                val current = state.form
                                state.form = current.copy(columns = current.columns.toMutableList().apply { set(index, value) })
                            }, label = { Text("第 ${index + 1} 列") }, isError = name.isBlank())
                        IconButton(enabled = form.columns.size > 1, onClick = { deleteColumn = index }) {
                            Icon(Icons.Rounded.Delete, "删除第 ${index + 1} 列")
                        }
                    }
                }
                item {
                    TextButton(modifier = Modifier.padding(horizontal = 16.dp), onClick = {
                        val current = state.form
                        state.form = current.copy(columns = current.columns + "列 ${current.columns.size + 1}",
                            rows = current.rows.map { it + "" })
                    }) { Icon(Icons.Rounded.Add, null); Text("添加列") }
                }
            }
            tableRows(reader, form.columns, form.rows, order, editing = true) { index ->
                focus.clearFocus()
                state.entry = TableEntry.Row(index, form.rows[index])
            }
        }
    }
    state.entry?.let { TableEntryDialog(state, it) }
    if (deleteColumn in form.columns.indices) {
        AlertDialog(onDismissRequest = { deleteColumn = -1 }, title = { Text("删除第 ${deleteColumn + 1} 列？") },
            text = { Text("“${form.columns.columnName(deleteColumn)}”及该列所有数据都会移除。") },
            confirmButton = { TextButton(onClick = {
                state.removeColumn(deleteColumn); deleteColumn = -1
            }) { Text("删除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleteColumn = -1 }) { Text("取消") } })
    }
    if (confirmExit) {
        AlertDialog(onDismissRequest = { confirmExit = false }, title = { Text("修改尚未保存") },
            text = { Text("退出会丢失这次修改。") },
            confirmButton = { TextButton(onClick = { confirmExit = false; save() }) { Text("保存并退出") } },
            dismissButton = {
                TextButton(onClick = { confirmExit = false; finish(); onBack() }) { Text("放弃修改", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = { confirmExit = false }) { Text("继续编辑") }
            })
    }
    if (saving) {
        AlertDialog(onDismissRequest = {}, title = { Text("正在保存") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) }, confirmButton = {})
    }
}

@Composable
private fun TableFormFields(state: TableEditState, hint: String) {
    val form = state.form
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(form.name, { state.form = state.form.copy(name = it) }, Modifier.fillMaxWidth(),
            label = { Text("表名（必填）") }, singleLine = true)
        OutlinedTextField(form.category, { state.form = state.form.copy(category = it) }, Modifier.fillMaxWidth(),
            label = { Text("分类") }, singleLine = true)
        OutlinedTextField(form.source, { state.form = state.form.copy(source = it) }, Modifier.fillMaxWidth(),
            label = { Text("来源") }, maxLines = 3)
        OutlinedTextField(form.unit, { state.form = state.form.copy(unit = it) }, Modifier.fillMaxWidth(),
            label = { Text("单位") }, supportingText = { Text(hint) }, maxLines = 3)
        OutlinedTextField(form.gameVersion, { state.form = state.form.copy(gameVersion = it) }, Modifier.fillMaxWidth(),
            label = { Text("版本 / 场景") }, singleLine = true)
        OutlinedTextField(form.recordedOn, { state.form = state.form.copy(recordedOn = it) }, Modifier.fillMaxWidth(),
            label = { Text("记录日期") }, placeholder = { Text("YYYY-MM-DD") }, singleLine = true)
        OutlinedTextField(form.description, { state.form = state.form.copy(description = it) }, Modifier.fillMaxWidth(),
            label = { Text("用途与备注") }, maxLines = 5)
    }
}
