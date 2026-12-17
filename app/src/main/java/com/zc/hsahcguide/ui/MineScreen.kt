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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zc.hsahcguide.data.Guide
import com.zc.hsahcguide.data.ItemEntry
import com.zc.hsahcguide.data.ShareStyle
import com.zc.hsahcguide.data.TableDef
import com.zc.hsahcguide.data.WikiSeed
import com.zc.hsahcguide.vm.AppViewModel
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.DisposableEffect
import com.zc.hsahcguide.data.BackupManager
import com.zc.hsahcguide.data.BackupPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MineScreen(
    vm: AppViewModel,
    onMyContent: () -> Unit,
    onFavorites: () -> Unit,
    onRecents: () -> Unit,
    onTools: () -> Unit,
    onBackup: () -> Unit,
    onAppearance: () -> Unit,
    onSettings: () -> Unit,
    onTerm: (String) -> Unit
) {
    val editedItems = remember(vm.items) {
        vm.items.count { it.origin != "wiki" || it.updatedAt > WikiSeed.SEED_TS }
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DemoHeader(title = "我的", subtitle = "内容只在本机 · 离线可用") }
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("幻兽攻略 1.1.1", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "图鉴内置名称/图标/系列结构，其余内容由你编写",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        MiniStat("攻略", vm.guides.count { !it.draft }.toString())
                        MiniStat("图鉴", vm.items.size.toString())
                        MiniStat("已编辑", editedItems.toString())
                        MiniStat("数据表", vm.tables.size.toString())
                        MiniStat("图片", vm.imageTotal.toString())
                    }
                }
            }
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                QuickTile("我的内容", Icons.Rounded.MenuBook, Modifier.weight(1f), onMyContent)
                QuickTile("收藏", Icons.Rounded.Favorite, Modifier.weight(1f), onFavorites)
                QuickTile("最近", Icons.Rounded.History, Modifier.weight(1f), onRecents)
            }
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                QuickTile("小工具", Icons.Rounded.Calculate, Modifier.weight(1f), onTools)
                QuickTile("数据备份", Icons.Rounded.Backup, Modifier.weight(1f), onBackup)
                QuickTile("外观", Icons.Rounded.Palette, Modifier.weight(1f), onAppearance)
                QuickTile("设置", Icons.Rounded.Settings, Modifier.weight(1f), onSettings)
            }
        }
        item { SectionTitle("术语速览", "黑话也能被搜索和跳转") }
        items(vm.glossary.take(5), key = { it.id }) { term ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 3.dp)
                    .clickable { onTerm(term.id) },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(term.term, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(72.dp))
                    Text(
                        term.aliases.joinToString(" / ").ifBlank { term.body },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        item {
            NoticeCard(
                title = "数据来源与边界",
                body = "图鉴内置数据只包含《幻兽小百科》的物品名称、图标和图鉴链结构，不含描述、属性、概率、商店等数据；导入后可在本机编辑。攻略、数据表、图片、视频全部由你维护。"
            )
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    "版本 1.1.1 · 无网络权限 · 内容只在本机",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun QuickTile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.height(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
fun MyContentScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onGuide: (String) -> Unit,
    onTable: (String) -> Unit,
    onItem: (String) -> Unit
) {
    var tab by remember { mutableStateOf("guides") }
    val myGuides = remember(vm.guides) { (vm.myGuides + vm.drafts).distinctBy { it.id }.sortedByDescending { it.updatedAt } }
    val myItems = remember(vm.items) {
        vm.items.filter { it.origin != "wiki" || it.updatedAt > WikiSeed.SEED_TS }.sortedByDescending { it.updatedAt }
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DemoHeader(title = "我的内容", subtitle = "本机创作、草稿与编辑过的内置词条", onBack = onBack) }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryChip("攻略 ${myGuides.size}", selected = tab == "guides") { tab = "guides" }
                CategoryChip("数据表 ${vm.tables.size}", selected = tab == "tables") { tab = "tables" }
                CategoryChip("图鉴 ${myItems.size}", selected = tab == "items") { tab = "items" }
            }
        }
        when (tab) {
            "guides" -> {
                if (myGuides.isEmpty()) {
                    item { EmptyState("还没有自己的攻略", "从“攻略”页右下角新建，或复制一篇内置说明。") }
                }
                items(myGuides, key = { it.id }) { guide ->
                    GuideCard(vm, guide, onClick = { onGuide(guide.id) })
                }
            }

            "tables" -> {
                if (vm.tables.isEmpty()) {
                    item { EmptyState("还没有数据表", "从“数据表”页新建一张，模板会帮你起好列名。") }
                }
                items(vm.tables, key = { it.id }) { table ->
                    TableCard(vm, table, onClick = { onTable(table.id) }, onFavorite = { vm.toggleTableFavorite(table.id) })
                }
            }

            else -> {
                if (myItems.isEmpty()) {
                    item {
                        EmptyState("还没有编辑过图鉴", "内置词条只有名称和图标；点开任意词条补一句说明，就会出现在这里。")
                    }
                }
                items(myItems, key = { it.id }) { item ->
                    ItemRow(vm, item, onClick = { onItem(item.id) }, onFavorite = { vm.toggleItemFavorite(item.id) })
                }
            }
        }
    }
}

@Composable
fun FavoritesScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onGuide: (String) -> Unit,
    onItem: (String) -> Unit,
    onTable: (String) -> Unit
) {
    var tab by remember { mutableStateOf("guides") }
    val guides = vm.favorites
    val items = vm.favoriteItems
    val tables = vm.favoriteTables
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DemoHeader(title = "我的收藏", subtitle = "攻略、图鉴、数据表", onBack = onBack) }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryChip("攻略 ${guides.size}", selected = tab == "guides") { tab = "guides" }
                CategoryChip("图鉴 ${items.size}", selected = tab == "items") { tab = "items" }
                CategoryChip("数据表 ${tables.size}", selected = tab == "tables") { tab = "tables" }
            }
        }
        when (tab) {
            "guides" -> {
                if (guides.isEmpty()) item { EmptyState("还没有收藏攻略", "攻略详情右上角的爱心就是收藏。") }
                items(guides, key = { it.id }) { guide ->
                    GuideCard(vm, guide, onClick = { onGuide(guide.id) }, onFavorite = { vm.toggleFavorite(guide.id) })
                }
            }

            "items" -> {
                if (items.isEmpty()) item { EmptyState("还没有收藏词条", "图鉴词条右上角的爱心就是收藏。") }
                items(items, key = { it.id }) { item ->
                    ItemRow(vm, item, onClick = { onItem(item.id) }, onFavorite = { vm.toggleItemFavorite(item.id) })
                }
            }

            else -> {
                if (tables.isEmpty()) item { EmptyState("还没有收藏数据表", "数据表卡片右侧的爱心就是收藏。") }
                items(tables, key = { it.id }) { table ->
                    TableCard(vm, table, onClick = { onTable(table.id) }, onFavorite = { vm.toggleTableFavorite(table.id) })
                }
            }
        }
    }
}

@Composable
fun BackupScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    val stamp = remember { SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA).format(Date()) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            vm.exportBackup(uri) { r ->
                message = r.fold(
                    { "已导出：${it.summary()}" },
                    { "导出失败：${it.message}" }
                )
            }
        }
    }
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<BackupPreview?>(null) }
    val busy = checking || vm.busy
    val available = !busy && preview == null
    DisposableEffect(Unit) {
        onDispose {
            val unused = preview
            if (unused != null) scope.launch(NonCancellable + Dispatchers.IO) { unused.close() }
        }
    }
    fun discard() {
        val unused = preview ?: return
        preview = null
        scope.launch(NonCancellable + Dispatchers.IO) { unused.close() }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && available) {
            checking = true
            scope.launch {
                var staged: BackupPreview? = null
                try {
                    withContext(Dispatchers.IO) { staged = BackupManager.preview(context, uri) }
                    preview = staged
                    staged = null
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    message = "无法导入：${e.message ?: "备份格式错误"}\n本机资料未改动。请检查文件是否完整、存储空间是否充足。"
                } finally {
                    checking = false
                    if (staged != null) withContext(NonCancellable + Dispatchers.IO) { staged?.close() }
                }
            }
        }
    }
    preview?.let { current ->
        var settings by remember(current) { mutableStateOf(false) }
        val manifest = current.manifest
        val counts = manifest.counts
        val time = if (manifest.exportedAt > 0) SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
            .format(Date(manifest.exportedAt)) else "时间未记录"
        AlertDialog(
            onDismissRequest = { discard() },
            title = { Text("导入预览") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${manifest.app} ${manifest.version} · 格式 ${manifest.schema}\n$time")
                    Text("备份内容", style = MaterialTheme.typography.titleSmall)
                    Text("${counts.summary()}\n含草稿 ${current.drafts} 篇，另有修订 ${current.revisions} 份\n文件夹 ${counts.folders} 个，系列 ${counts.series} 个，术语 ${counts.terms} 条")
                    Text("确认后将合并到本机", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text("${current.result.summary()}；系列 ${current.restoredSeries} 个，修订 ${current.restoredRevisions} 份。另有 ${current.stateUpdates} 篇只合并个人状态。")
                    Text("同 ID 优先保留较新正文，保留本机待提交修订及其原稿、同名 ID 的文件夹和术语。收藏合并，阅读进度取最近一次，步骤勾选冲突以本机为准。", style = MaterialTheme.typography.bodySmall)
                    if (current.hasSettings) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("覆盖本机主题、字号、背景和水印", Modifier.weight(1f))
                            Switch(checked = settings, onCheckedChange = { settings = it })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    if (preview === current && !vm.busy) {
                        val ticket = current.confirm(settings)
                        preview = null
                        vm.importBackup(ticket) { result ->
                            message = result.fold(
                                { "已导入：${it.summary()}；系列 ${current.restoredSeries} 个，修订 ${current.restoredRevisions} 份，另合并 ${current.stateUpdates} 篇个人状态。" },
                                { "导入失败：${it.message ?: "请检查剩余空间和备份文件后重试"}" }
                            )
                        }
                    }
                }) { Text("确认导入") }
            },
            dismissButton = { TextButton(onClick = { discard() }) { Text("取消") } }
        )
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DemoHeader(title = "数据备份", subtitle = "本机 ZIP · 支持 1.1 旧备份", onBack = onBack) }
        item {
            NoticeCard(
                title = "全量备份",
                body = "包含正式攻略、草稿、待提交修订、文件夹、材料、勾选、收藏、阅读进度、图鉴与系列、数据表、图片、视频、术语和外观设置。"
            )
        }
        item {
            BackupAction(Icons.Rounded.Backup, "导出全量备份", "选择 ZIP 保存位置", available) {
                export.launch("幻兽攻略_全量备份_$stamp.zip")
            }
        }
        item {
            BackupAction(Icons.Rounded.Restore, "选择备份并预览", "检查文件与媒体，确认后才合并", available) {
                importLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
            }
        }
        item {
            Text(
                "上次导出：${vm.formatDateTime(vm.lastBackupAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
        if (busy) {
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text(if (checking) "正在校验备份和媒体，尚未写入本机资料…" else "正在处理备份…", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        item {
            NoticeCard(
                title = "隐私与存储",
                body = "ZIP 未加密，可能含私密图片和视频，请妥善保管。预览需暂存压缩包及解压内容，请预留足够空间。"
            )
        }
    }

    message?.let { msg ->
        AlertDialog(
            onDismissRequest = { message = null },
            title = { Text("备份结果") },
            text = { Text(msg, Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("知道了") } }
        )
    }
}

@Composable
private fun BackupAction(icon: ImageVector, title: String, detail: String, enabled: Boolean, action: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
            .clickable(enabled = enabled, onClick = action),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun AppearanceScreen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showIconTip by remember { mutableStateOf(false) }
    val pickBackground = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = vm.setBackgroundFrom(uri)
                Toast.makeText(context, if (ok) "背景已更新" else "背景导入失败", Toast.LENGTH_SHORT).show()
            }
        }
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DemoHeader(title = "外观与图标", subtitle = "主题、字号、背景、桌面图标", onBack = onBack) }
        item { SectionTitle("主题", "跟随系统或手动切换") }
        item {
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryChip("跟随系统", vm.themeMode == "system") { vm.setTheme("system") }
                CategoryChip("浅色", vm.themeMode == "light") { vm.setTheme("light") }
                CategoryChip("深色", vm.themeMode == "dark") { vm.setTheme("dark") }
            }
        }
        item { SectionTitle("阅读字号", "${vm.readingFont.toInt()}sp") }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Slider(
                    value = vm.readingFont,
                    onValueChange = { vm.updateReadingFont(it) },
                    valueRange = 14f..22f,
                    steps = 7
                )
                Text(
                    "预览：攻略正文会按这个字号渲染，列表不受影响。",
                    fontSize = vm.readingFont.sp,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
        item { SectionTitle("软件背景", "从相册选一张图，调暗后保证文字可读") }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                if (vm.backgroundImageId != null) {
                    val bgId = vm.backgroundImageId
                    if (bgId != null) {
                        GuideImageBox(
                            vm = vm,
                            imageId = bgId,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(18.dp)),
                            maxPx = 700,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        pickBackground.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) { Text(if (vm.backgroundImageId == null) "选择背景图" else "更换背景图") }
                    if (vm.backgroundImageId != null) {
                        TextButton(onClick = { vm.clearBackground() }) { Text("清除背景") }
                    }
                }
                Text("背景遮罩：${vm.backgroundDim}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = vm.backgroundDim.toFloat(),
                    onValueChange = { vm.updateBackgroundDim(it.toInt()) },
                    valueRange = 0f..80f
                )
            }
        }
        item { SectionTitle("桌面图标", "安卓限制：只能在内置样式里切换") }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppViewModel.ICON_ALIASES.forEach { (alias, label) ->
                        CategoryChip(label, selected = vm.iconAlias == alias) {
                            vm.setIconAlias(alias) { result ->
                                if (result.isSuccess) showIconTip = true
                                else Toast.makeText(context, "切换失败：${result.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "切换后桌面图标可能需要几秒到一分钟刷新，个别启动器会重启 App。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item { SectionTitle("默认水印", "导出长图时预填，可在导出窗口里临时修改") }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("默认开启水印", modifier = Modifier.weight(1f))
                    Switch(checked = vm.watermarkOn, onCheckedChange = { vm.setWatermark(it) })
                }
                OutlinedTextField(
                    value = vm.watermarkText,
                    onValueChange = { vm.updateWatermarkText(it.take(20)) },
                    label = { Text("水印文字") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            NoticeCard(
                title = "导出风格",
                body = "分享长图提供青瓷、夜幕、羊皮纸三种风格，PNG/JPG 两种格式；水印会斜向平铺并带底部署名。"
            )
        }
    }

    if (showIconTip) {
        AlertDialog(
            onDismissRequest = { showIconTip = false },
            title = { Text("图标已切换") },
            text = { Text("如果桌面图标暂时没变，回桌面等几秒，或重启启动器。") },
            confirmButton = { TextButton(onClick = { showIconTip = false }) { Text("知道了") } }
        )
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel, onBack: () -> Unit) {
    var showReset by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DemoHeader(title = "设置", subtitle = "本机数据、搜索历史与关于", onBack = onBack) }
        item { SectionTitle("数据", "重置会重新导入内置内容") }
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .clickable { showReset = true },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("恢复初始内容", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                        Text(
                            "删除本机攻略/图鉴编辑/数据表/图片/视频，重新导入内置说明和 2554 条图鉴结构",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .clickable {
                        vm.clearSearchHistory()
                        Toast.makeText(context, "搜索历史已清空", Toast.LENGTH_SHORT).show()
                    },
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("清空搜索历史", style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        item { SectionTitle("关于", "版本与数据边界") }
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("幻兽攻略 1.1.1", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "离线 · 无 INTERNET 权限 · 内容只在本机",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "图鉴内置数据只来自《幻兽小百科》的物品名称、图标和图鉴链结构，不含描述、属性、概率、商店等数据；导入后可以逐条编辑。攻略、数据表和设置完全由本机维护。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "合成/卡冰/建筑计算器只做数学换算，不内置游戏数值。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text("versionCode 3 · versionName 1.1.1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            }
        }
    }

    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text("恢复初始内容？") },
            text = { Text("会删除本机所有攻略、图鉴编辑、数据表、图片和视频，并重新导入内置说明与 2554 条图鉴结构。此操作不可撤销，建议先导出备份。") },
            confirmButton = {
                TextButton(onClick = {
                    showReset = false
                    vm.resetAll { r ->
                        Toast.makeText(
                            context,
                            r.fold({ "已恢复初始内容" }, { "恢复失败：${it.message}" }),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }) { Text("恢复", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showReset = false }) { Text("取消") } }
        )
    }
}