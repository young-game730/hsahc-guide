package com.zc.hsahcguide.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zc.hsahcguide.vm.AppViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: AppViewModel,
    onSearch: () -> Unit,
    onGuide: (String) -> Unit,
    onFolder: (String) -> Unit,
    onSeries: (String) -> Unit,
    onDataTables: () -> Unit,
    onCodex: () -> Unit,
    onTools: () -> Unit,
    onWriteGuide: () -> Unit,
    onNewTable: () -> Unit,
    onNewItem: () -> Unit,
    onMyContent: () -> Unit,
    onResumeDraft: (String) -> Unit
) {
    val reading = vm.continueGuide
    val writing = rememberWritingEntries(vm).firstOrNull()
    val published = remember(vm.guides) { vm.guides.filterNot { it.draft }.sortedByDescending { it.updatedAt } }
    val recent = remember(published, reading?.id) { published.filterNot { it.id == reading?.id }.take(3) }
    val folders = remember(vm.folders) { vm.rootFolders() }
    val series = remember(vm.seriesList) { vm.seriesList.take(6) }
    var showManuscripts by rememberSaveable { mutableStateOf(false) }

    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
        item("header") {
            DemoHeader("幻兽攻略", actions = {
                TextButton(onClick = onMyContent) { Text("我的内容") }
            })
            DemoSearchBar("搜索攻略、图鉴、数据表…", onSearch)
        }
        if (reading != null || writing != null) {
            item("continue") { SectionTitle("继续") }
            if (reading != null) {
                item("reading") {
                    val progress = reading.readRatio.coerceIn(0f, 1f)
                    ContinueEntry(
                        title = reading.title.ifBlank { "未命名攻略" },
                        label = "继续阅读 · ${(progress * 100).toInt()}%",
                        progress = progress, onClick = { onGuide(reading.id) }
                    )
                }
            }
            if (writing != null) {
                item("writing") {
                    ContinueEntry(
                        title = writing.title,
                        label = "继续写作 · ${writing.status}",
                        onClick = { onResumeDraft(writing.id) }
                    )
                }
            }
        }
        item("start") {
            SectionTitle("开始") {
                TextButton(onClick = { showManuscripts = true }) { Text("全部稿件") }
            }
            BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = PageInset)) {
                val compact = maxWidth < 252.dp * LocalDensity.current.fontScale
                if (compact) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StartAction("写攻略", Icons.Rounded.Edit, Modifier.fillMaxWidth(), true, onWriteGuide)
                        StartAction("查图鉴", Icons.Rounded.GridView, Modifier.fillMaxWidth(), false, onCodex)
                        StartAction("看数据表", Icons.Rounded.TableChart, Modifier.fillMaxWidth(), false, onDataTables)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StartAction("写攻略", Icons.Rounded.Edit, Modifier.weight(1f), true, onWriteGuide)
                        StartAction("查图鉴", Icons.Rounded.GridView, Modifier.weight(1f), false, onCodex)
                        StartAction("看数据表", Icons.Rounded.TableChart, Modifier.weight(1f), false, onDataTables)
                    }
                }
            }
            LazyRow(contentPadding = PaddingValues(horizontal = PageInset, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { ToolAction("建数据表", Icons.Rounded.AddChart, onNewTable) }
                item { ToolAction("录词条", Icons.Rounded.PostAdd, onNewItem) }
                item { ToolAction("小工具", Icons.Rounded.Calculate, onTools) }
            }
        }
        if (folders.isNotEmpty()) {
            item("folders") {
                SectionTitle("攻略文件夹")
                LazyRow(contentPadding = PaddingValues(horizontal = PageInset), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(folders, key = { it.id }) { folder ->
                        FolderCard(vm, folder, Modifier.width(156.dp)) { onFolder(folder.id) }
                    }
                }
            }
        }
        if (series.isNotEmpty()) {
            item("series") {
                SectionTitle("图鉴系列")
                LazyRow(contentPadding = PaddingValues(horizontal = PageInset), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(series, key = { it.id }) { entry ->
                        val members = remember(vm.items, entry.id) { vm.itemsInSeries(entry.id) }
                        HandbookCard({ onSeries(entry.id) }, Modifier.width(180.dp)) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                val imageId = members.firstOrNull()?.iconImageId
                                if (imageId != null) {
                                    GuideImageBox(vm, imageId, Modifier.size(44.dp).clip(MaterialTheme.shapes.small), maxPx = 180)
                                } else {
                                    Icon(Icons.Rounded.GridView, null, tint = MaterialTheme.colorScheme.tertiary)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(entry.name, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text("${members.size} 条", style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (recent.isNotEmpty()) {
            item("updates") {
                SectionTitle("最近更新") {
                    TextButton(onClick = { onGuide(published.random().id) }) {
                        Icon(Icons.Rounded.Shuffle, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("随便看看")
                    }
                }
            }
            items(recent, key = { "recent-${it.id}" }) { guide ->
                GuideCard(vm, guide, onClick = { onGuide(guide.id) })
            }
        }
        val intro = published.firstOrNull { it.id == "g_11_start" }
        if (intro != null && intro.id != reading?.id && intro !in recent) {
            item("intro") {
                TextButton(onClick = { onGuide(intro.id) }, modifier = Modifier.padding(horizontal = PageInset)) {
                    Text(intro.title.ifBlank { "新手必读" })
                }
            }
        }
    }

    if (showManuscripts) {
        ModalBottomSheet(
            onDismissRequest = { showManuscripts = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.background
        ) {
            MyGuidesScreen(
                vm = vm, onBack = { showManuscripts = false },
                onGuide = { showManuscripts = false; onGuide(it) },
                onNew = { showManuscripts = false; onWriteGuide() },
                onResumeDraft = { showManuscripts = false; onResumeDraft(it) }
            )
        }
    }
}

@Composable
private fun ContinueEntry(title: String, label: String, progress: Float? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val writing = progress == null
    HandbookCard(onClick) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).background(if (writing) colors.secondaryContainer else colors.primaryContainer,
                MaterialTheme.shapes.small), contentAlignment = Alignment.Center) {
                Icon(if (writing) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null, tint = if (writing) colors.onSecondaryContainer else colors.onPrimaryContainer)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = if (writing) colors.secondary else colors.primary)
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (progress != null) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 5.dp),
                        trackColor = colors.surfaceVariant)
                }
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun StartAction(title: String, icon: ImageVector, modifier: Modifier, primary: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.medium,
        color = if (primary) colors.primary else colors.primaryContainer,
        contentColor = if (primary) colors.onPrimary else colors.onPrimaryContainer) {
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            if (maxWidth >= 180.dp) {
                Row(Modifier.heightIn(min = 56.dp).padding(8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(icon, null)
                    Text(title, style = MaterialTheme.typography.titleSmall)
                }
            } else {
                Column(Modifier.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(icon, null)
                    Text(title, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun ToolAction(title: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.background) {
        Row(Modifier.heightIn(min = TouchTarget).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(5.dp))
            Text(title, style = MaterialTheme.typography.labelMedium)
        }
    }
}
