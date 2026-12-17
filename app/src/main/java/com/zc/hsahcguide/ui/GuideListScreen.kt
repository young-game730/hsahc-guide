package com.zc.hsahcguide.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zc.hsahcguide.content.Search
import com.zc.hsahcguide.data.Guide
import com.zc.hsahcguide.data.GuideFolder
import com.zc.hsahcguide.vm.AppViewModel
import kotlinx.coroutines.launch

@Composable
fun GuideBrowserScreen(
    vm: AppViewModel,
    folderId: String?,
    onBack: (() -> Unit)?,
    onGuide: (String) -> Unit,
    onSearch: () -> Unit,
    onNewGuide: (String?) -> Unit,
    onFolder: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val folder = vm.folder(folderId)
    val isRoot = folderId == null
    val childFolders = remember(folderId, vm.folders) {
        if (isRoot) vm.rootFolders() else vm.childFolders(folderId)
    }
    var query by rememberSaveable(folderId) { mutableStateOf("") }
    var filter by rememberSaveable(folderId) { mutableStateOf("全部") }
    val filtering = query.isNotBlank() || filter != "全部"
    val guides = remember(folderId, vm.guides, vm.folders, query, filter) {
        val source = if (isRoot) vm.guides.filterNot { it.draft }.sortedByDescending { it.updatedAt }
            else vm.guidesInFolder(folderId, includeChildren = false)
        val filtered = when (filter) {
            "已收藏" -> source.filter { it.favorite }
            "我的" -> source.filterNot { it.origin == "seed" }
            "内置" -> source.filter { it.origin == "seed" }
            else -> source
        }
        if (query.isBlank()) filtered else Search.search(
            query = query, guides = filtered, terms = emptyList(), folderNameOf = vm::folderPath
        ).guides.map { it.guide }.sortedByDescending { it.updatedAt }
    }
    val columns = if (LocalConfiguration.current.screenWidthDp < 320 * LocalDensity.current.fontScale) 1 else 2
    var showNewFolder by rememberSaveable(folderId) { mutableStateOf(false) }
    var showRename by rememberSaveable(folderId) { mutableStateOf(false) }
    var showDelete by remember(folderId) { mutableStateOf(false) }
    var menuOpen by remember(folderId) { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(contentPadding = PaddingValues(bottom = 100.dp)) {
            item("header") {
                DemoHeader(
                    title = if (isRoot) "攻略" else (folder?.name ?: "文件夹"),
                    subtitle = if (folderId == null) "${vm.guides.count { !it.draft }} 篇攻略 · ${vm.folders.size} 个文件夹"
                        else "${vm.folderPath(folderId)} · ${vm.guideCountInFolder(folderId)} 篇（含子文件夹）",
                    onBack = onBack,
                    actions = {
                        IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "全局搜索") }
                        if (isRoot) {
                            IconButton(onClick = { showNewFolder = true }) {
                                Icon(Icons.Rounded.CreateNewFolder, "新建文件夹")
                            }
                        } else {
                            Box {
                                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, "文件夹操作") }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(text = { Text("新建子文件夹") },
                                        leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null) },
                                        onClick = { menuOpen = false; showNewFolder = true })
                                    DropdownMenuItem(text = { Text("重命名文件夹") },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                        onClick = { menuOpen = false; showRename = true })
                                    DropdownMenuItem(text = { Text("写攻略到这里") },
                                        leadingIcon = { Icon(Icons.Rounded.Add, null) },
                                        onClick = { menuOpen = false; onNewGuide(folderId) })
                                    DropdownMenuItem(text = { Text("删除文件夹", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                        onClick = { menuOpen = false; showDelete = true })
                                }
                            }
                        }
                    }
                )
                HandbookSearchField(query, { query = it }, if (isRoot) "筛选攻略标题、正文、标签" else "筛选本文件夹的攻略")
                ChipRow(listOf("全部", "我的", "已收藏", "内置"), filter) { filter = it }
            }
            if (!filtering && childFolders.isNotEmpty()) {
                item("folders") { SectionTitle(if (isRoot) "文件夹" else "子文件夹") }
                items(childFolders.chunked(columns), key = { "folder-${it.first().id}" }) { row ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = PageInset, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { child -> FolderCard(vm, child, Modifier.weight(1f)) { onFolder(child.id) } }
                        if (row.size < columns) Spacer(Modifier.weight(1f))
                    }
                }
            }
            item("guides") {
                SectionTitle(if (filtering) "筛选结果" else if (isRoot) "全部攻略" else "本文件夹的攻略",
                    "${guides.size} 篇 · 最近更新优先")
            }
            if (guides.isEmpty()) {
                item("empty") {
                    if (filtering) {
                        EmptyState("没有匹配的攻略", "试试更短的关键词，或查看全部正式稿。") {
                            TextButton(onClick = { query = ""; filter = "全部" }) { Text("清除筛选") }
                        }
                    } else {
                        EmptyState("还没有正式攻略", if (isRoot) "点右下角加号写第一篇，草稿可在首页续写。"
                            else "点右下角加号在这里写攻略，或查看子文件夹。")
                    }
                }
            }
            items(guides, key = { "guide-${it.id}" }) { guide ->
                GuideCard(vm, guide, onClick = { onGuide(guide.id) }, onFavorite = { vm.toggleFavorite(guide.id) })
            }
        }
        FloatingActionButton(
            onClick = { onNewGuide(folderId) }, modifier = Modifier.align(Alignment.BottomEnd).padding(PageInset),
            containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary
        ) { Icon(Icons.Rounded.Add, "写攻略") }
    }

    if (showNewFolder || (showRename && folder != null)) {
        val editing = if (showRename) folder else null
        FolderNameDialog(
            title = if (editing == null) "新建文件夹" else "重命名文件夹",
            initial = editing?.name.orEmpty(),
            onDismiss = { showNewFolder = false; showRename = false },
            onConfirm = { name ->
                scope.launch {
                    runCatching { vm.saveFolder(editing?.id, name, if (editing == null) folderId else editing.parentId) }
                        .onSuccess { showNewFolder = false; showRename = false }
                        .onFailure { Toast.makeText(context, it.message ?: "保存失败，请重试", Toast.LENGTH_SHORT).show() }
                }
            }
        )
    }
    if (showDelete && folder != null) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("删除“${folder.name}”？") },
            text = { Text("里面的攻略和子文件夹会移到上一级，不会被删除。") },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    scope.launch {
                        runCatching { vm.deleteFolder(folder.id) }
                            .onSuccess { onBack?.invoke() }
                            .onFailure { Toast.makeText(context, it.message ?: "删除失败，请重试", Toast.LENGTH_SHORT).show() }
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("取消") } }
        )
    }
}

@Composable
internal fun FolderCard(vm: AppViewModel, folder: GuideFolder, modifier: Modifier, onClick: () -> Unit) {
    val count = remember(folder.id, vm.guides, vm.folders) { vm.guideCountInFolder(folder.id) }
    val children = remember(folder.id, vm.folders) { vm.subfolderCount(folder.id) }
    HandbookCard(onClick, modifier) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Rounded.Folder, null, tint = categoryColor(folder.name), modifier = Modifier.size(22.dp))
                Text(folder.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(if (children == 0) "$count 篇" else "$count 篇 · $children 个子目录",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FolderNameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var value by rememberSaveable(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(value = value, onValueChange = { value = it.take(20) },
                label = { Text("文件夹名") }, singleLine = true)
        },
        confirmButton = {
            TextButton(enabled = value.isNotBlank(), onClick = { onConfirm(value.trim()) }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun GuideCollectionScreen(vm: AppViewModel, title: String, guides: List<Guide>, onBack: () -> Unit, onGuide: (String) -> Unit) {
    val published = guides.filterNot { it.draft }
    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
        item { DemoHeader(title = title, subtitle = "${published.size} 篇", onBack = onBack) }
        if (published.isEmpty()) {
            item { EmptyState("这里还是空的", "先打开一篇攻略阅读，或在详情中收藏。") }
        }
        items(published, key = { it.id }) { guide -> GuideCard(vm, guide, onClick = { onGuide(guide.id) }) }
    }
}

internal data class WritingEntry(val id: String, val title: String, val updatedAt: Long, val revision: Boolean) {
    val status get() = if (revision) "待提交修订" else "草稿"
}

@Composable
internal fun rememberWritingEntries(vm: AppViewModel): List<WritingEntry> = remember(vm.guides, vm.revisions) {
    val originals = vm.guides.filterNot { it.draft }.associateBy { it.id }
    val drafts = vm.drafts.filter { it.id.isNotBlank() }.map {
        WritingEntry(it.id, it.title.ifBlank { "未命名草稿" }, it.updatedAt, false)
    }
    val revisions = vm.revisions.mapNotNull { revision ->
        val id = revision.form.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val original = originals[id] ?: return@mapNotNull null
        val title = revision.form.title.ifBlank { original.title }.ifBlank { "未命名修订" }
        WritingEntry(id, title, revision.updatedAt, true)
    }
    (drafts + revisions).sortedByDescending { it.updatedAt }.distinctBy { it.id }
}

internal fun LazyListScope.personalGuideSections(
    vm: AppViewModel,
    writing: List<WritingEntry>,
    published: List<Guide>,
    onGuide: (String) -> Unit,
    onResumeDraft: (String) -> Unit
) {
    if (writing.isEmpty() && published.isEmpty()) {
        item { EmptyState("还没有自己的攻略", "新建攻略后，草稿与正式稿会分别保存在这里。") }
        return
    }
    if (writing.isNotEmpty()) {
        item("writing") { SectionTitle("草稿与修订 · ${writing.size}") }
        items(writing, key = { "writing-${it.id}" }) { entry ->
            HandbookCard({ onResumeDraft(entry.id) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        GuideStatus(entry.status, pending = true)
                        Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(if (entry.updatedAt > 0) "更新 ${vm.formatDateTime(entry.updatedAt)}" else "更新时间未记录",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.Edit, "继续写作", tint = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
    if (published.isNotEmpty()) {
        item("published") { SectionTitle("正式稿 · ${published.size}") }
        items(published, key = { "published-${it.id}" }) { guide ->
            GuideCard(vm, guide, onClick = { onGuide(guide.id) })
        }
    }
}

@Composable
fun MyGuidesScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onGuide: (String) -> Unit,
    onNew: () -> Unit,
    onResumeDraft: (String) -> Unit
) {
    val writing = rememberWritingEntries(vm)
    val published = remember(vm.guides) { vm.myGuides.filterNot { it.draft }.sortedByDescending { it.updatedAt } }
    LazyColumn(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentPadding = PaddingValues(bottom = 28.dp)) {
        item("header") {
            DemoHeader("我的攻略", onBack = onBack, actions = {
                TextButton(onClick = onNew) { Icon(Icons.Rounded.Add, null); Text("写攻略") }
            })
        }
        personalGuideSections(vm, writing, published, onGuide, onResumeDraft)
    }
}
