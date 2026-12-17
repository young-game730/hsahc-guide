package com.zc.hsahcguide.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zc.hsahcguide.data.ShareTarget
import com.zc.hsahcguide.data.TableDef
import com.zc.hsahcguide.vm.AppViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

data class TableTemplate(
    val id: String,
    val name: String,
    val category: String,
    val columns: List<String>,
    val note: String,
    val unitHint: String = "按需注明各列单位"
)

val TABLE_TEMPLATES = listOf(
    TableTemplate("blank", "空白表", "", listOf("列 1", "列 2"), "从两列开始，自由增减"),
    TableTemplate("map", "地图格子数", "地图", listOf("区域", "格子数", "备注"), "记录不同区域的格子数", "格子数：格"),
    TableTemplate("ice", "冰块价格", "价格", listOf("冰块等级", "价格", "获取方式", "备注"), "按等级记录价格", "价格：注明货币种类"),
    TableTemplate("unlock", "开图顺序", "开图", listOf("顺序", "区域", "解锁条件", "消耗", "备注"), "按场景记录解锁步骤", "消耗：注明资源种类和单位"),
    TableTemplate("build", "建筑升级", "建筑", listOf("建筑", "等级", "消耗", "时间", "备注"), "记录升级消耗与时间", "时间：分钟或小时"),
    TableTemplate("beast", "幻兽养成", "幻兽", listOf("幻兽", "等级", "所需数量", "备注"), "记录合成与养成数量", "数量：只或个"),
    TableTemplate("custom", "自定义表", "其他", listOf("列 1", "列 2", "列 3"), "从三列开始，自由命名")
)

// Root 使用自建导航栈。仅在当前 Activity 生命周期内保留位置和中断的输入，避免把整表放入 Bundle。
internal class TableUiState : ViewModel() {
    val list = LazyListState()
    var category by mutableStateOf("全部")
    val readers = mutableMapOf<String, TableReader>()
    val interrupted = mutableMapOf<TableEditKey, TableEditState>()
}

@Composable
fun TableListScreen(
    vm: AppViewModel,
    onTable: (String) -> Unit,
    onNew: (String) -> Unit,
    onSearch: () -> Unit
) {
    val ui = viewModel<TableUiState>()
    var showTemplates by rememberSaveable { mutableStateOf(false) }
    val categories = remember(vm.tables) {
        (listOf("全部") + vm.tables.map { it.category.ifBlank { "未分类" } }).distinct()
    }
    val selected = ui.category.takeIf { it in categories } ?: "全部"
    val list = remember(selected, vm.tables) {
        vm.tables.filter { selected == "全部" || it.category.ifBlank { "未分类" } == selected }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = ui.list, contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                DemoHeader("数据表", "本机保存 · ${vm.tables.size} 张表", actions = {
                    IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "搜索全部资料") }
                })
            }
            ui.interrupted.forEach { (key, state) ->
                item {
                    TextButton(onClick = {
                        if (key.id != null) onTable(key.id) else onNew(key.template ?: "blank")
                    }, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text("未保存 · 继续编辑「${state.form.name.ifBlank { "未命名表" }}」")
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { c ->
                        FilterChip(selected = selected == c, onClick = { ui.category = c }, label = { Text(c) })
                    }
                }
            }
            if (list.isEmpty()) {
                item { EmptyState("还没有数据表", "点右下角选择模板或空白表，再录入自己的资料。") }
            }
            items(list, key = { it.id }) { table ->
                TableCard(vm, table, onClick = { onTable(table.id) }, onFavorite = { vm.toggleTableFavorite(table.id) })
            }
            item { NoticeCard("录入提示", "模板只提供表结构。保存自己的记录后，可以在攻略中链接这张表。") }
        }
        FloatingActionButton(
            onClick = { showTemplates = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) { Icon(Icons.Rounded.Add, "新建数据表") }
    }
    if (showTemplates) {
        TableTemplatePicker(onSelect = { showTemplates = false; onNew(it) }, onDismiss = { showTemplates = false })
    }
}

@Composable
fun TableTemplatePicker(onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择表格模板") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text("仅创建空表，单位建议不会自动写入。", style = MaterialTheme.typography.bodySmall) }
                items(TABLE_TEMPLATES, key = { it.id }) { template ->
                    Surface(
                        onClick = { onSelect(template.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(template.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Text(template.columns.joinToString(" / "), style = MaterialTheme.typography.bodyMedium)
                            Text("${template.note} · ${template.unitHint}", style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun TableCard(vm: AppViewModel, table: TableDef, onClick: () -> Unit, onFavorite: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(Icons.Rounded.TableChart, null, Modifier.padding(10.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(table.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${table.category.ifBlank { "未分类" }} · ${table.rows.size} 行 × ${table.columns.size} 列",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (table.description.isNotBlank()) {
                    Text(table.description, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(if (table.source.isBlank()) "来源未记录" else "来源：${table.source}",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onFavorite) {
                Icon(if (table.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (table.favorite) "取消收藏" else "收藏", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun TableDetailScreen(
    vm: AppViewModel,
    tableId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onGuide: (String) -> Unit,
    onDuplicate: (String) -> Unit
) {
    val table = vm.table(tableId)
    if (table == null) {
        DemoHeader("数据表不存在", "可能已被删除", onBack)
        return
    }
    val ui = viewModel<TableUiState>()
    val reader = remember(tableId) { ui.readers.getOrPut(tableId) { TableReader() } }
    val resume = ui.interrupted.containsKey(TableEditKey(tableId, null))
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val related = remember(table.id, vm.guides) { vm.guidesLinkingTo("table", table.id) }
    var showMenu by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(context, "操作失败：${e.message ?: "请重试"}", Toast.LENGTH_LONG).show()
            } finally {
                busy = false
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        DemoHeader(table.name, "只读 · ${table.rows.size} 行 × ${table.columns.size} 列", onBack) {
            IconButton(onClick = { scope.launch { reader.list.scrollToItem(0) } }) {
                Icon(Icons.Rounded.Search, "回到表内搜索")
            }
            IconButton(onClick = onEdit, enabled = !busy) { Icon(Icons.Rounded.Edit, "编辑数据表") }
            Box {
                IconButton(onClick = { showMenu = true }, enabled = !busy) { Icon(Icons.Rounded.MoreVert, "更多操作") }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(text = { Text(if (table.favorite) "取消收藏" else "收藏") }, onClick = {
                        showMenu = false; vm.toggleTableFavorite(table.id)
                    })
                    DropdownMenuItem(text = { Text("导出长图") }, onClick = { showMenu = false; showShare = true })
                    DropdownMenuItem(text = { Text("复制整表") }, onClick = {
                        showMenu = false
                        runAction {
                            val id = vm.duplicateTable(table.id) ?: error("原表不存在")
                            Toast.makeText(context, "已复制一张表", Toast.LENGTH_SHORT).show()
                            onDuplicate(id)
                        }
                    })
                    DropdownMenuItem(text = { Text("删除数据表", color = MaterialTheme.colorScheme.error) },
                        enabled = !resume, onClick = { showMenu = false; showDelete = true })
                }
            }
        }
        if (resume) {
            TextButton(onClick = onEdit, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text("有未保存的修改 · 继续编辑")
            }
        }
        TableReadingList(table, reader, Modifier.weight(1f)) {
            item { SectionTitle("引用这张表的攻略", "${related.size} 篇") }
            if (related.isEmpty()) {
                item {
                    Text("在攻略编辑器中选择“链接 → 数据表”即可引用。", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
                }
            }
            items(related, key = { "guide:${it.id}" }) { guide -> GuideCard(vm, guide, onClick = { onGuide(guide.id) }) }
        }
    }
    if (showShare) {
        ShareExportDialog(vm = vm, target = ShareTarget.TABLE, id = table.id, onDismiss = { showShare = false })
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("删除“${table.name}”？") },
            text = { Text("删除后不可撤销；攻略里指向它的链接会打不开。") },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    runAction {
                        vm.deleteTable(table.id)
                        ui.readers.remove(tableId)
                        onBack()
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("取消") } }
        )
    }
}
