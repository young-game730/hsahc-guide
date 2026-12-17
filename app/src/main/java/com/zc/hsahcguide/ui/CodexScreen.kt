package com.zc.hsahcguide.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zc.hsahcguide.data.ItemEntry
import com.zc.hsahcguide.data.ItemForm
import com.zc.hsahcguide.data.ItemSeries
import com.zc.hsahcguide.data.ShareTarget
import com.zc.hsahcguide.vm.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun CodexHomeScreen(
    vm: AppViewModel,
    onItem: (String) -> Unit,
    onSeries: (String) -> Unit,
    onNewItem: () -> Unit,
    onSearch: () -> Unit
) {
    var tab by rememberSaveable { mutableStateOf("series") }
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf("全部") }
    var missingBody by rememberSaveable { mutableStateOf(false) }
    var missingSource by rememberSaveable { mutableStateOf(false) }
    var reviewOnly by rememberSaveable { mutableStateOf(false) }
    var categoryFilter by rememberSaveable { mutableStateOf("") }
    var tagFilter by rememberSaveable { mutableStateOf("") }
    var seriesFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var picker by remember { mutableStateOf<String?>(null) }
    var showNewSeries by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val q = query.trim().lowercase()

    val groups = remember(vm.seriesList) {
        listOf("全部") + vm.seriesList.map { it.group.ifBlank { "未分组" } }.distinct()
    }
    val itemsBySeries = remember(vm.items) { vm.items.groupBy { it.seriesId } }
    val filteredSeries = remember(q, group, vm.seriesList, itemsBySeries) {
        vm.seriesList.filter { series ->
            (group == "全部" || series.group.ifBlank { "未分组" } == group) &&
                (q.isBlank() || series.name.lowercase().contains(q) || series.group.lowercase().contains(q))
        }
    }
    val filteredItems = remember(
        q, vm.items, vm.seriesList, missingBody, missingSource, reviewOnly,
        categoryFilter, tagFilter, seriesFilter
    ) {
        vm.items.filter { item ->
            (!missingBody || item.body.isBlank()) &&
                (!missingSource || item.source.isBlank()) &&
                (!reviewOnly || item.needsReview) &&
                (categoryFilter.isEmpty() || item.category == categoryFilter) &&
                (tagFilter.isEmpty() || tagFilter in item.tags) &&
                (seriesFilter == null || item.seriesId.orEmpty() == seriesFilter) &&
                (q.isBlank() || item.name.contains(q, ignoreCase = true) ||
                    item.aliases.any { it.contains(q, ignoreCase = true) } ||
                    item.tags.any { it.contains(q, ignoreCase = true) } ||
                    item.source.contains(q, ignoreCase = true) ||
                    vm.series(item.seriesId)?.name?.contains(q, ignoreCase = true) == true)
        }.sortedWith(compareByDescending<ItemEntry> { it.favorite }.thenByDescending { it.updatedAt }.thenBy { it.name })
    }

    Column(Modifier.fillMaxSize()) {
        DemoHeader(
            title = "图鉴",
            subtitle = "${vm.items.size} 条词条 · ${vm.seriesList.size} 个系列 · 内置名称/图标/结构可编辑",
            actions = {
                IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, contentDescription = "搜索") }
                IconButton(onClick = onNewItem) { Icon(Icons.Rounded.Add, contentDescription = "新建词条") }
            }
        )
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CategoryChip("系列", selected = tab == "series") { tab = "series" }
            CategoryChip("词条", selected = tab == "items") { tab = "items" }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showNewSeries = true }) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                Text("新建系列")
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            placeholder = { Text(if (tab == "series") "筛选系列名、分组…" else "搜索名称、别名、系列…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true
        )

        if (tab == "series") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                groups.forEach { g ->
                    CategoryChip(g, selected = group == g) { group = g }
                }
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
                item {
                    Text(
                        "${filteredSeries.size} 个系列 · 点开看词条或整组导出",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }
                items(filteredSeries.chunked(2), key = { row -> "srow-${row.joinToString { it.id }}" }) { row ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { series ->
                            val members = itemsBySeries[series.id].orEmpty()
                            SeriesCard(
                                vm = vm,
                                series = series,
                                members = members,
                                modifier = Modifier.weight(1f),
                                onClick = { onSeries(series.id) }
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                CategoryChip("缺说明", selected = missingBody) { missingBody = !missingBody }
                CategoryChip("缺来源", selected = missingSource) { missingSource = !missingSource }
                CategoryChip("待核实", selected = reviewOnly) { reviewOnly = !reviewOnly }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategoryChip(categoryFilter.ifEmpty { "类型" }, selected = categoryFilter.isNotEmpty()) { picker = "类型" }
                CategoryChip(tagFilter.ifEmpty { "标签" }, selected = tagFilter.isNotEmpty()) { picker = "标签" }
                val seriesLabel = seriesFilter?.let { vm.series(it)?.name ?: "未分类" } ?: "系列"
                CategoryChip(seriesLabel, selected = seriesFilter != null) { picker = "系列" }
                TextButton(onClick = {
                    missingBody = false
                    missingSource = false
                    reviewOnly = false
                    categoryFilter = ""
                    tagFilter = ""
                    seriesFilter = null
                }) { Text("清空筛选") }
            }
            picker?.let { kind ->
                val options = remember(kind, vm.items, vm.seriesList) {
                    when (kind) {
                        "系列" -> listOf("" to "未分类") + vm.seriesList.map { it.id to it.name }
                        "类型" -> vm.items.map { it.category }.filter { it.isNotBlank() }.distinct().sorted().map { it to it }
                        else -> vm.items.flatMap { it.tags }.filter { it.isNotBlank() }.distinct().sorted().map { it to it }
                    }
                }
                val selected = when (kind) {
                    "系列" -> seriesFilter
                    "类型" -> categoryFilter
                    else -> tagFilter
                }
                AlertDialog(
                    onDismissRequest = { picker = null },
                    title = { Text("选择$kind") },
                    text = {
                        LazyColumn(Modifier.heightIn(max = 360.dp)) {
                            items(options) { (value, label) ->
                                Text(
                                    label,
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        when (kind) {
                                            "系列" -> seriesFilter = value
                                            "类型" -> categoryFilter = value
                                            else -> tagFilter = value
                                        }
                                        picker = null
                                    }.padding(vertical = 12.dp),
                                    color = if (value == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            when (kind) {
                                "系列" -> seriesFilter = null
                                "类型" -> categoryFilter = ""
                                else -> tagFilter = ""
                            }
                            picker = null
                        }) { Text("全部$kind") }
                    },
                    dismissButton = { TextButton(onClick = { picker = null }) { Text("取消") } }
                )
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
                item {
                    Text(
                        "共 ${filteredItems.size} 条${if (q.isBlank()) " · 最近编辑/收藏优先" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                    )
                }
                items(filteredItems, key = { it.id }) { item ->
                    ItemRow(vm, item, onClick = { onItem(item.id) }, onFavorite = { vm.toggleItemFavorite(item.id) })
                }
            }
        }
    }

    if (showNewSeries) {
        SeriesEditDialog(
            title = "新建系列",
            initialName = "",
            initialNote = "",
            onDismiss = { showNewSeries = false },
            onSave = { name, note ->
                showNewSeries = false
                scope.launch {
                    runCatching { vm.saveSeries(null, name, note) }
                        .onFailure { Toast.makeText(context, it.message ?: "创建失败", Toast.LENGTH_SHORT).show() }
                }
            }
        )
    }
}

@Composable
private fun SeriesCard(
    vm: AppViewModel,
    series: ItemSeries,
    members: List<ItemEntry>,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val first = members.minWithOrNull(compareBy({ vm.levelOrder(it.level) }, { it.name }))
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (first?.iconImageId != null) {
                    GuideImageBox(
                        vm = vm,
                        imageId = first.iconImageId,
                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)),
                        maxPx = 200
                    )
                } else {
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(series.name.take(1), color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(series.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${series.group.ifBlank { "未分组" }} · ${members.size} 条",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            if (series.note.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    series.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ItemRow(
    vm: AppViewModel,
    item: ItemEntry,
    onClick: () -> Unit,
    onFavorite: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (item.iconImageId != null) {
                GuideImageBox(
                    vm = vm,
                    imageId = item.iconImageId,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                    maxPx = 220
                )
            } else {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Text(item.name.take(1), color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (item.origin == "wiki") {
                        Text(
                            "内置",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    listOfNotNull(
                        vm.series(item.seriesId)?.name,
                        item.level.ifBlank { null }?.let { "Lv$it" },
                        item.category.ifBlank { null }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                if (item.summary.isNotBlank()) {
                    Text(
                        item.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onFavorite != null) {
                IconButton(onClick = onFavorite, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (item.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "收藏",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ItemSeriesDetailScreen(
    vm: AppViewModel,
    seriesId: String,
    onBack: () -> Unit,
    onItem: (String) -> Unit,
    onAddItem: () -> Unit
) {
    val series = vm.series(seriesId)
    if (series == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onBack() }
        return
    }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val items = remember(seriesId, vm.items) { vm.itemsInSeries(seriesId) }
    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showShare by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
            item {
                DemoHeader(
                    title = series.name,
                    subtitle = "${series.group.ifBlank { "系列" }} · ${items.size} 条词条",
                    onBack = onBack,
                    actions = {
                        IconButton(onClick = { showShare = true }) {
                            Icon(Icons.Rounded.Share, contentDescription = "导出系列长图")
                        }
                        IconButton(onClick = { showEdit = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "编辑系列")
                        }
                        IconButton(onClick = { showDelete = true }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "删除系列")
                        }
                    }
                )
            }
            if (series.note.isNotBlank()) {
                item {
                    NoticeCard(title = "系列说明", body = series.note)
                }
            }
            item {
                SectionTitle("词条", "按等级排序；点开可编辑") {
                    TextButton(onClick = onAddItem) { Text("添加词条") }
                }
            }
            if (items.isEmpty()) {
                item { EmptyState("这个系列还没有词条", "点右下角添加，只填名称也能保存。") }
            }
            items(items, key = { it.id }) { item ->
                ItemRow(vm, item, onClick = { onItem(item.id) }, onFavorite = { vm.toggleItemFavorite(item.id) })
            }
        }
        FloatingActionButton(
            onClick = onAddItem,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "添加词条")
        }
    }

    if (showEdit) {
        SeriesEditDialog(
            title = "编辑系列",
            initialName = series.name,
            initialNote = series.note,
            onDismiss = { showEdit = false },
            onSave = { name, note ->
                showEdit = false
                scope.launch {
                    runCatching { vm.saveSeries(series.id, name, note) }
                        .onFailure { Toast.makeText(context, it.message ?: "保存失败", Toast.LENGTH_SHORT).show() }
                }
            }
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("删除系列“${series.name}”？") },
            text = { Text("系列里的词条不会删除，会变成“未分类”。") },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    scope.launch {
                        vm.deleteSeries(series.id)
                        onBack()
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("取消") } }
        )
    }
    if (showShare) {
        ShareExportDialog(vm = vm, target = ShareTarget.SERIES, id = series.id, onDismiss = { showShare = false })
    }
}

@Composable
fun ItemDetailScreen(
    vm: AppViewModel,
    itemId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onLink: (String, String, String) -> Unit,
    onSeries: (String) -> Unit,
    onGuide: (String) -> Unit
) {
    val item = vm.item(itemId)
    if (item == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onBack() }
        return
    }
    val scope = rememberCoroutineScope()
    val series = vm.series(item.seriesId)
    val related = remember(item.id, item.seriesId, vm.guides) {
        (vm.guidesLinkingTo("item", item.id) +
            (item.seriesId?.let { vm.guidesLinkingTo("series", it) } ?: emptyList()))
            .distinctBy { it.id }
    }
    var showShare by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            DemoHeader(
                title = "图鉴词条",
                subtitle = series?.name ?: "未分类",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { vm.toggleItemFavorite(item.id) }) {
                        Icon(
                            if (item.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "收藏",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = { showShare = true }) {
                        Icon(Icons.Rounded.Share, contentDescription = "导出长图")
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = "编辑")
                    }
                    IconButton(onClick = { showDelete = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "删除")
                    }
                }
            )
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (item.iconImageId != null) {
                    GuideImageBox(
                        vm = vm,
                        imageId = item.iconImageId,
                        modifier = Modifier.size(180.dp).clip(RoundedCornerShape(26.dp)),
                        maxPx = 600,
                        contentScale = androidx.compose.ui.layout.ContentScale.Fit
                    )
                } else {
                    Box(
                        Modifier
                            .size(140.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(item.name.take(1), style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(item.name, style = MaterialTheme.typography.headlineMedium, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                if (item.aliases.isNotEmpty()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "别名：${item.aliases.joinToString(" / ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    CategoryChip(item.category.ifBlank { "物品" }, selected = true) {}
                    if (item.level.isNotBlank()) {
                        Text("Lv${item.level}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (series != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "所属系列：${series.name}（${series.group.ifBlank { "未分组" }}）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onSeries(series.id) }
                    )
                }
                if (item.summary.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(item.summary, style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(Modifier.height(8.dp))
                Text("来源：${item.source.ifBlank { "未填写" }}", style = MaterialTheme.typography.bodySmall)
                Text("游戏版本：${item.gameVersion.ifBlank { "未填写" }}", style = MaterialTheme.typography.bodySmall)
                Text("记录日期：${item.recordedOn.ifBlank { "未填写" }}", style = MaterialTheme.typography.bodySmall)
                if (item.needsReview) {
                    Text("待核实", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
                if (item.tags.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        item.tags.forEach { TagChip(it) }
                    }
                }
            }
        }
        if (item.body.isNotBlank()) {
            item {
                SectionTitle("说明", "由本机编辑")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        MarkdownBody(vm = vm, text = item.body, onLink = onLink)
                    }
                }
            }
        } else {
            item {
                NoticeCard(
                    title = if (item.origin == "wiki") "内置词条" else "还没有说明",
                    body = "名称和图标来自内置资源，描述/数值没有导入。点右上角编辑，可以补上你的获取途径、用途和注意事项。"
                )
            }
        }
        item {
            SectionTitle("提到这个词条的攻略", "${related.size} 篇")
        }
        if (related.isEmpty()) {
            item {
                Text(
                    "在攻略编辑器里点“链接 → 图鉴”，选中这条词条，这里就会出现反向链接。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
        items(related, key = { it.id }) { guide ->
            GuideCard(vm, guide, onClick = { onGuide(guide.id) })
        }
    }

    if (showShare) {
        ShareExportDialog(
            vm = vm,
            target = ShareTarget.ITEM,
            id = item.id,
            defaultWholeSeries = false,
            onDismiss = { showShare = false }
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("删除“${item.name}”？") },
            text = { Text(if (item.origin == "wiki") "这是内置词条，删除后可以通过“我的 → 恢复初始内容”找回名称和图标。" else "删除后不可撤销，但会进入备份之外的本地删除状态。") },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    scope.launch {
                        vm.deleteItem(item.id)
                        onBack()
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("取消") } }
        )
    }
}

@Composable
fun ItemEditorScreen(
    vm: AppViewModel,
    itemId: String?,
    initialSeriesId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val existing = remember(itemId) { vm.item(itemId) }
    var currentId by remember(itemId) { mutableStateOf(itemId) }
    var name by remember(itemId) { mutableStateOf(existing?.name ?: "") }
    var aliasesText by remember(itemId) { mutableStateOf(existing?.aliases?.joinToString("、") ?: "") }
    var seriesId by remember(itemId) { mutableStateOf(existing?.seriesId ?: initialSeriesId) }
    var level by remember(itemId) { mutableStateOf(existing?.level ?: "") }
    var category by remember(itemId) { mutableStateOf(existing?.category ?: "物品") }
    var summary by remember(itemId) { mutableStateOf(existing?.summary ?: "") }
    var body by remember(itemId) { mutableStateOf(existing?.body ?: "") }
    var tagsText by remember(itemId) { mutableStateOf(existing?.tags?.joinToString("、") ?: "") }
    var source by remember(itemId) { mutableStateOf(existing?.source.orEmpty()) }
    var gameVersion by remember(itemId) { mutableStateOf(existing?.gameVersion.orEmpty()) }
    var recordedOn by remember(itemId) { mutableStateOf(existing?.recordedOn.orEmpty()) }
    var needsReview by remember(itemId) { mutableStateOf(existing?.needsReview ?: false) }
    var iconId by remember(itemId) { mutableStateOf(existing?.iconImageId) }
    var showSeriesPicker by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val pickIcon = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            scope.launch {
                val id = vm.importItemIcon(it)
                if (id == null) Toast.makeText(context, "图标导入失败", Toast.LENGTH_SHORT).show() else iconId = id
            }
        }
    }

    var duplicateAction by remember(itemId) { mutableStateOf<Boolean?>(null) }
    fun save(continueAfter: Boolean = false, confirmed: Boolean = false) {
        if (saving) return
        if (name.isBlank()) {
            Toast.makeText(context, "先写名称", Toast.LENGTH_SHORT).show()
            return
        }
        val title = name.trim()
        if (!confirmed && vm.items.any { other ->
                other.id != currentId && other.seriesId == seriesId &&
                    other.name.trim().equals(title, ignoreCase = true) && other.level.trim() == level.trim()
            }) {
            duplicateAction = continueAfter
            return
        }
        saving = true
        scope.launch {
            val result = runCatching {
                vm.saveItem(
                    ItemForm(
                        id = currentId,
                        name = name,
                        aliases = aliasesText.split(',', '，', '、', ' ').map { it.trim() }.filter { it.isNotEmpty() }.take(10),
                        seriesId = seriesId,
                        level = level,
                        category = category,
                        summary = summary,
                        body = body,
                        iconImageId = iconId,
                        tags = tagsText.split(',', '，', '、', ' ').map { it.trim() }.filter { it.isNotEmpty() }.take(8),
                        source = source.trim(),
                        gameVersion = gameVersion.trim(),
                        recordedOn = recordedOn.trim(),
                        needsReview = needsReview,
                        origin = existing?.origin ?: "user",
                        createdAt = existing?.createdAt ?: 0
                    )
                )
            }
            saving = false
            result.onSuccess { id ->
                currentId = id
                Toast.makeText(context, "已保存", Toast.LENGTH_SHORT).show()
                if (continueAfter) {
                    currentId = null
                    name = ""
                    aliasesText = ""
                    level = ""
                    summary = ""
                    body = ""
                    tagsText = ""
                    iconId = null
                    source = ""
                    gameVersion = ""
                    recordedOn = ""
                    needsReview = false
                } else {
                    onSaved(id)
                }
            }.onFailure {
                Toast.makeText(context, "保存失败：${it.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    duplicateAction?.let { continueAfter ->
        AlertDialog(
            onDismissRequest = { duplicateAction = null },
            title = { Text("可能重复的词条") },
            text = { Text("当前系列已有同名且同等级的「${name.trim()}」，仍要保存吗？") },
            confirmButton = {
                TextButton(onClick = {
                    duplicateAction = null
                    save(continueAfter, confirmed = true)
                }) { Text("仍然保存") }
            },
            dismissButton = {
                TextButton(onClick = { duplicateAction = null }) { Text("返回修改") }
            }
        )
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            DemoHeader(
                title = if (itemId == null) "新建词条" else "编辑词条",
                subtitle = "只填名称也能保存；名称/图标/系列是内置结构，其余由你补充",
                onBack = onBack,
                actions = {
                    TextButton(onClick = { save() }, enabled = !saving) {
                        Text(if (saving) "保存中…" else "保存")
                    }
                }
            )
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val shownIcon = iconId
                    if (shownIcon != null) {
                        GuideImageBox(
                            vm = vm,
                            imageId = shownIcon,
                            modifier = Modifier.size(92.dp).clip(RoundedCornerShape(18.dp)),
                            maxPx = 400,
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit
                        )
                    } else {
                        Box(
                            Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        TextButton(onClick = {
                            pickIcon.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) { Text(if (iconId == null) "选择图标" else "更换图标") }
                        if (iconId != null) {
                            TextButton(onClick = { iconId = null }) { Text("清除图标") }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名称（必填）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = aliasesText,
                    onValueChange = { aliasesText = it },
                    label = { Text("别名（逗号分隔，搜索和链接都能用）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showSeriesPicker = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("所属系列", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(vm.series(seriesId)?.name ?: "未分类", style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("选择", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = level,
                        onValueChange = { level = it },
                        label = { Text("等级/顺序") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("类型") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("物品", "幻兽", "建筑", "活动", "其他").forEach { c ->
                        CategoryChip(c, selected = category == c) { category = c }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("一句话摘要") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("详细说明（获取途径、用途、注意事项）") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp),
                    minLines = 5
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("标签（逗号分隔）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = source, onValueChange = { source = it },
                    label = { Text("资料来源") }, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = gameVersion, onValueChange = { gameVersion = it },
                    label = { Text("游戏版本") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = recordedOn, onValueChange = { recordedOn = it },
                    label = { Text("记录日期（YYYY-MM-DD）") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Checkbox(checked = needsReview, onCheckedChange = { needsReview = it })
                    Text("待核实")
                }
            }
        }
        item {
            NoticeCard(
                title = "从内置词条开始",
                body = "内置图鉴只带入小百科的名称、图标和系列结构；描述和数值都是空的。你补的内容只保存在本机，编辑后可继续导出长图。"
            )
        }
        if (itemId == null) {
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(onClick = { save(continueAfter = true) }, enabled = !saving) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("保存并继续录入")
                    }
                }
            }
        }
    }

    if (showSeriesPicker) {
        SeriesPickerDialog(
            vm = vm,
            selected = seriesId,
            onDismiss = { showSeriesPicker = false },
            onSelect = { seriesId = it; showSeriesPicker = false }
        )
    }
}

@Composable
private fun SeriesEditDialog(
    title: String,
    initialName: String,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var note by remember { mutableStateOf(initialNote) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(30) },
                    label = { Text("系列名") },
                    singleLine = true
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("说明（可留空）") },
                    minLines = 2
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.trim().isNotEmpty(), onClick = { onSave(name.trim(), note.trim()) }) {
                Text("保存")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun SeriesPickerDialog(
    vm: AppViewModel,
    selected: String?,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择系列") },
        text = {
            Column {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(null) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected == null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                ) {
                    Text("未分类", modifier = Modifier.padding(12.dp))
                }
                Spacer(Modifier.height(4.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(vm.seriesList, key = { it.id }) { series ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(series.id) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected == series.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                        ) {
                            Column(Modifier.padding(vertical = 9.dp, horizontal = 10.dp)) {
                                Text(series.name, style = MaterialTheme.typography.bodyMedium)
                                if (series.group.isNotBlank()) {
                                    Text(
                                        series.group,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}