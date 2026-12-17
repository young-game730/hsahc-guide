package com.zc.hsahcguide.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.zc.hsahcguide.content.Search
import com.zc.hsahcguide.vm.AppViewModel

private val searchScopes = listOf("全部", "攻略", "图鉴", "系列", "数据表", "术语")

@Composable
fun SearchScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onGuide: (String) -> Unit,
    onTerm: (String) -> Unit,
    onItem: (String) -> Unit,
    onSeries: (String) -> Unit,
    onTable: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableStateOf("全部") }
    var focusOnOpen by rememberSaveable { mutableStateOf(true) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyword = query.trim()
    val tokens = remember(keyword) { Search.tokenize(keyword) }
    val results = remember(keyword, vm.guides, vm.folders, vm.items, vm.tables, vm.seriesList, vm.glossary) {
        if (keyword.isEmpty()) null else vm.search(keyword)
    }

    fun choose(value: String) {
        query = value
        focusManager.clearFocus()
    }
    fun open(id: String, action: (String) -> Unit) {
        vm.addSearch(keyword)
        focusManager.clearFocus()
        action(id)
    }

    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item("query") {
            DemoHeader(title = "搜索", onBack = onBack)
            HandbookSearchField(
                query, { query = it }, "搜索本机资料", modifier = Modifier.focusRequester(focus),
                onSearch = { if (keyword.isNotEmpty()) vm.addSearch(keyword) }
            )
            if (focusOnOpen) {
                LaunchedEffect(Unit) {
                    if (keyword.isEmpty()) focus.requestFocus()
                    focusOnOpen = false
                }
            }
            ChipRow(searchScopes, scope) { scope = it }
        }
        if (results == null) {
            if (vm.searchHistory.isNotEmpty()) {
                item("history") {
                    SectionTitle("最近搜索") {
                        TextButton(onClick = { vm.clearSearchHistory() }) { Text("清空历史") }
                    }
                    ChipRow(vm.searchHistory.take(6), onSelect = ::choose)
                }
            }
            item("suggestions") {
                SectionTitle("试试这些")
                ChipRow(listOf("魔法结晶", "冰块", "开图", "主地图", "奇迹", "铺地"), onSelect = ::choose)
                NoticeCard("搜索提示", "多个关键词用空格隔开，结果需同时包含这些词。可搜索攻略正文、词条别名、系列、表格内容和术语。")
            }
            return@LazyColumn
        }

        val all = scope == "全部"
        val guides = if (all || scope == "攻略") results.guides.filterNot { it.guide.draft } else emptyList()
        val entries = if (all || scope == "图鉴") results.items else emptyList()
        val series = if (all || scope == "系列") results.series else emptyList()
        val tables = if (all || scope == "数据表") results.tables else emptyList()
        val terms = if (all || scope == "术语") results.terms else emptyList()
        if (guides.isEmpty() && entries.isEmpty() && series.isEmpty() && tables.isEmpty() && terms.isEmpty()) {
            item("no-results") {
                val otherMatches = !all && results.total > 0
                EmptyState(
                    if (otherMatches) "${scope}中没有匹配项" else "没有找到相关资料",
                    if (otherMatches) "其他分类有匹配的资料。" else "试试更短的名称、别名，或减少关键词。"
                ) {
                    TextButton(onClick = {
                        if (otherMatches) scope = "全部" else {
                            query = ""
                            focus.requestFocus()
                        }
                    }) { Text(if (otherMatches) "查看全部分类" else "重新搜索") }
                }
            }
            return@LazyColumn
        }
        if (guides.isNotEmpty()) {
            item("guides") { SectionTitle("攻略 · ${guides.size}") }
            items(guides, key = { "g-${it.guide.id}" }) { hit ->
                val guide = hit.guide
                SearchCard(
                    vm, guide.title.ifBlank { "未命名攻略" }, tokens,
                    listOf(vm.folderPath(guide.folderId).ifBlank { "未分类" }, guide.author,
                        vm.formatDate(guide.updatedAt)).filter { it.isNotBlank() }.joinToString(" · "),
                    hit.snippet.ifBlank { guide.summary }
                ) { open(guide.id, onGuide) }
            }
        }
        if (entries.isNotEmpty()) {
            item("items") { SectionTitle("图鉴 · ${entries.size}") }
            items(entries, key = { "i-${it.item.id}" }) { hit ->
                val entry = hit.item
                val seriesName = vm.series(entry.seriesId)?.name.orEmpty()
                val alias = entry.aliases.firstOrNull { name -> tokens.any { name.contains(it, ignoreCase = true) } }
                val meta = listOfNotNull(
                    seriesName.takeIf { it.isNotBlank() }, entry.level.takeIf { it.isNotBlank() }?.let { "Lv$it" },
                    alias?.let { "别名：$it" }
                ).joinToString(" · ").ifBlank { entry.category }
                SearchCard(vm, entry.name, tokens, meta, hit.snippet, entry.iconImageId) { open(entry.id, onItem) }
            }
        }
        if (series.isNotEmpty()) {
            item("series") { SectionTitle("图鉴系列 · ${series.size}") }
            items(series, key = { "s-${it.series.id}" }) { hit ->
                val entry = hit.series
                val count = remember(vm.items, entry.id) { vm.itemsInSeries(entry.id).size }
                SearchCard(vm, entry.name, tokens, "${entry.group.ifBlank { "系列" }} · $count 条", hit.snippet) {
                    open(entry.id, onSeries)
                }
            }
        }
        if (tables.isNotEmpty()) {
            item("tables") { SectionTitle("数据表 · ${tables.size}") }
            items(tables, key = { "t-${it.table.id}" }) { hit ->
                val table = hit.table
                val rows = if (table.rows.isEmpty()) "尚未录入数据" else "${table.rows.size} 行"
                SearchCard(vm, table.name, tokens,
                    "${table.category.ifBlank { "数据表" }} · $rows · ${table.columns.size} 列", hit.snippet) {
                    open(table.id, onTable)
                }
            }
        }
        if (terms.isNotEmpty()) {
            item("terms") { SectionTitle("术语 · ${terms.size}") }
            items(terms, key = { "term-${it.term.id}" }) { hit ->
                SearchCard(vm, hit.term.term, tokens, hit.term.aliases.joinToString(" / "), hit.snippet) {
                    open(hit.term.id, onTerm)
                }
            }
        }
    }
}

@Composable
private fun SearchCard(
    vm: AppViewModel,
    title: String,
    tokens: List<String>,
    metadata: String,
    snippet: String,
    imageId: String? = null,
    onClick: () -> Unit
) {
    HandbookCard(onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (imageId != null) {
                GuideImageBox(vm, imageId, Modifier.size(48.dp).clip(MaterialTheme.shapes.small), maxPx = 200)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HighlightedText(title, tokens, MaterialTheme.typography.titleMedium, maxLines = 2)
                if (metadata.isNotBlank()) {
                    HighlightedText(metadata, tokens,
                        MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant), maxLines = 2)
                }
                if (snippet.isNotBlank()) {
                    HighlightedText(snippet, tokens, MaterialTheme.typography.bodySmall, maxLines = 3)
                }
            }
        }
    }
}
