package com.zc.hsahcguide.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zc.hsahcguide.content.Block
import com.zc.hsahcguide.content.MarkdownLite
import com.zc.hsahcguide.data.*
import com.zc.hsahcguide.vm.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GuideDetailScreen(
    vm: AppViewModel,
    guideId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onLink: (String, String, String) -> Unit,
    onGuide: (String) -> Unit,
    onTerm: (String) -> Unit
) {
    val guide = vm.guide(guideId)
    if (guide == null) {
        DemoHeader("攻略不存在或已删除", onBack = onBack)
        return
    }
    GuideReader(vm, guide, vm.materialsFor(guideId), vm.publishedVideos(guideId), false, onBack, onEdit,
        { type, id, label -> if (type == "term") onTerm(id) else onLink(type, id, label) }, onGuide)
}

@Composable
internal fun GuidePreview(vm: AppViewModel, form: GuideForm, videos: List<GuideVideo>) {
    val guide = Guide(id = form.id.orEmpty(), title = form.title, summary = form.summary, body = form.body,
        author = form.author, source = form.source, gameVersion = form.gameVersion, folderId = form.folderId,
        tags = form.tags, coverImageId = form.coverImageId)
    val ids = remember(form.body) { MarkdownLite.extractVideoIds(form.body) }
    GuideReader(vm, guide, form.materials, videos.filter { it.id in ids }, true, {}, {}, { _, _, _ -> }, {})
}

private fun AppViewModel.hasTarget(type: String, id: String) = when (type) {
    "item" -> item(id) != null
    "series", "chain" -> series(id) != null
    "table" -> table(id) != null
    "guide" -> guide(id)?.draft == false
    "term" -> term(id) != null
    else -> false
}

private fun warnings(vm: AppViewModel, g: Guide, materials: List<GuideMaterial>, videos: List<GuideVideo>, preview: Boolean) = buildList {
    val lines = MarkdownLite.sourceLines(g.body)
    if (preview) {
        if (g.title.isBlank()) add("尚未填写标题")
        if (g.body.isBlank()) add("正文为空")
        lines.forEachIndexed { i, line ->
            if (line.value.trim() == "待填写" || (line.kind == "标题" && lines.getOrNull(i + 1)?.kind in listOf(null, "标题"))) {
                add("第 ${i + 1} 块尚未完成：${line.kind}")
            }
            if (line.kind == "材料清单" && materials.isEmpty()) add("材料清单为空")
            if (line.kind in listOf("清单", "步骤") && line.value.isBlank() || line.raw.trim().matches(Regex("""\d+\."""))) add("第 ${i + 1} 块有空步骤")
        }
    }
    val refs = MarkdownLite.extractLinks(g.body) + materials.flatMap { MarkdownLite.extractLinks(it.name) }
    refs.distinctBy { it.type to it.id }.filterNot { vm.hasTarget(it.type, it.id) }.forEach {
        add("引用缺失：${it.label.ifBlank { it.type }} (${it.id})")
    }
    lines.filter { it.kind != "图片" && it.kind != "视频" && "[[" in MarkdownLite.LINK.replace(it.raw, "") }.forEach {
        add("引用格式无法解析：${it.raw.take(48)}")
    }
    g.coverImageId?.let { if (!vm.imageAvailable(it)) add("封面文件缺失") }
    MarkdownLite.extractImageIds(g.body).filterNot { vm.imageAvailable(it) }.forEach { add("图片缺失：${it.take(10)}") }
    val byId = videos.associateBy { it.id }
    (MarkdownLite.extractVideoIds(g.body) + byId.keys).distinct().forEach { id ->
        val v = byId[id]
        if (v == null || vm.videoFile(v)?.isFile != true) add("视频缺失：${v?.title ?: id}")
    }
}

@Composable
private fun GuideReader(
    vm: AppViewModel, guide: Guide, materials: List<GuideMaterial>, videos: List<GuideVideo>, preview: Boolean,
    onBack: () -> Unit, onEdit: () -> Unit, navigate: (String, String, String) -> Unit, onGuide: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val blocks = remember(guide.body) { MarkdownLite.parse(guide.body) }
    val headings = remember(blocks) { MarkdownLite.headings(blocks) }
    val materialAt = remember(blocks) { blocks.indexOf(Block.Paragraph(MarkdownLite.MATERIALS)) }
    val rawChecks = vm.checksFor(guide.id)
    val checks = remember(guide.body, rawChecks, preview) { if (preview) emptyMap() else MarkdownLite.stableChecks(guide.body, rawChecks) }
    val hasRevision = !preview && vm.revisions.any { it.form.id == guide.id }
    val issues by produceState<List<String>>(emptyList(), guide.body, materials, videos, guide.coverImageId) {
        value = withContext(Dispatchers.IO) { warnings(vm, guide, materials, videos, preview) }
    }
    val linked = remember(guide.id, vm.guides) { if (preview) emptyList() else vm.guidesLinkingTo("guide", guide.id).filterNot { it.id == guide.id } }
    val related = remember(guide.id, vm.guides) { if (preview) emptyList() else vm.relatedGuides(guide).filterNot { it in linked } }
    val loose = remember(videos, blocks) { videos.filterNot { video -> blocks.any { it is Block.Video && it.videoId == video.id } } }
    var toc by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var image by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf<GuideVideo?>(null) }
    val state = rememberLazyListState()
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    val link: (String, String, String) -> Unit = { type, id, label ->
        when {
            !vm.hasTarget(type, id) -> message("引用目标已缺失：$id")
            preview -> message("预览引用：${label.ifBlank { id }}")
            type == "guide" && id == guide.id -> message("这是当前攻略")
            else -> navigate(type, id, label)
        }
    }
    // Exactly two list items precede the body; optional metadata lives inside the second one.
    val bodyStart = 2
    if (!preview) {
        LaunchedEffect(guide.id, guide.updatedAt) {
            val pos = vm.readingPosition(guide)
            val count = state.layoutInfo.totalItemsCount.coerceAtLeast(blocks.size + bodyStart + 1)
            if (pos != null) state.scrollToItem(pos.second.coerceIn(0, count - 1), pos.third)
            else if (guide.readRatio > 0f) {
                val scaled = guide.readRatio * count
                val index = scaled.toInt().coerceIn(0, count - 1)
                state.scrollToItem(index)
                val size = state.layoutInfo.visibleItemsInfo.find { it.index == index }?.size ?: 0
                if (size > 0) state.scrollToItem(index, (size * (scaled - index)).toInt())
            }
            fun record(flush: Boolean) {
                val layout = state.layoutInfo
                val index = state.firstVisibleItemIndex
                val offset = state.firstVisibleItemScrollOffset
                val size = layout.visibleItemsInfo.firstOrNull { it.index == index }?.size?.coerceAtLeast(1) ?: return
                val ratio = if (!state.canScrollForward && state.canScrollBackward) 1f
                    else (index + offset.toFloat() / size) / layout.totalItemsCount.coerceAtLeast(1)
                vm.setProgress(guide.id, ratio, index, offset, flush)
            }
            try {
                snapshotFlow { Triple(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset / 64, state.isScrollInProgress) }
                    .collect { record(!it.third) }
            } finally { record(true) }
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (!preview) DemoHeader(if (guide.draft) "草稿" else "攻略", onBack = onBack, actions = {
            if (headings.isNotEmpty()) IconButton(onClick = { toc = true }) { Icon(Icons.Rounded.List, "目录") }
            if (!guide.draft) IconButton(onClick = { vm.toggleFavorite(guide.id) }) {
                Icon(if (guide.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "收藏")
            }
            IconButton(onClick = { sharing = true }) { Icon(Icons.Rounded.Share, "导出长图") }
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, if (guide.origin == "seed") "复制编辑" else "编辑") }
            if (guide.origin != "seed") IconButton(onClick = { delete = true }) { Icon(Icons.Rounded.Delete, "删除") }
        })
        LazyColumn(state = state, modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = 44.dp)) {
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(guide.title.ifBlank { "未命名攻略" }, style = MaterialTheme.typography.headlineMedium)
                    if (guide.summary.isNotBlank()) Text(guide.summary, style = MaterialTheme.typography.titleMedium)
                    if (guide.gameVersion.isNotBlank()) Text("适用：${guide.gameVersion}", color = MaterialTheme.colorScheme.primary)
                    if (hasRevision) TextButton(onClick = onEdit) { Text("当前为正式稿 · 继续待提交修改") }
                    if (guide.draft) TextButton(onClick = onEdit) { Text("本机草稿 · 继续写作") }
                    if (guide.origin == "seed") Text("内置说明 · 编辑将创建副本", style = MaterialTheme.typography.labelMedium)
                    if (issues.isNotEmpty()) Text(issues.joinToString("\n"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Text(listOf(vm.folderPath(guide.folderId).ifBlank { "未分类" }, guide.author, guide.source, vm.formatDate(guide.updatedAt))
                        .filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (guide.tags.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        guide.tags.forEach { TagChip(it) }
                    }
                    guide.coverImageId?.let { id -> GuideImageBox(vm, id, Modifier.fillMaxWidth().height(172.dp).clickable { image = id }) }
                }
            }
            item {
                if (headings.isNotEmpty()) TextButton(onClick = { toc = true }, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Icon(Icons.Rounded.List, null); Text("目录 · ${headings.size} 个标题")
                } else Spacer(Modifier.height(4.dp))
            }
            itemsIndexed(blocks) { index, block ->
                val style = MaterialTheme.typography.bodyLarge.copy(fontSize = vm.readingFont.sp, lineHeight = (vm.readingFont * 1.65f).sp, color = MaterialTheme.colorScheme.onSurface)
                val pad = Modifier.padding(horizontal = 20.dp, vertical = 5.dp)
                when (block) {
                    is Block.Heading -> {
                        val size = vm.readingFont + 11 - block.level * 3
                        InlineText(block.text, Modifier.padding(start = 20.dp, top = 18.dp, end = 20.dp, bottom = 6.dp),
                            style.copy(fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = (size * 1.4f).sp), link)
                    }
                    is Block.Paragraph -> if (block.text == MarkdownLite.MATERIALS) {
                        if (index == materialAt) ReaderMaterials(vm, materials, preview, link)
                    } else InlineText(block.text, pad, style, link)
                    is Block.Bullets -> Column(pad) { block.items.forEach { InlineText("•  $it", style = style, onLink = link) } }
                    is Block.Quote -> Surface(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
                        InlineText(block.text, Modifier.padding(12.dp), style.copy(color = MaterialTheme.colorScheme.onSurfaceVariant), link)
                    }
                    Block.Divider -> HorizontalDivider(pad)
                    is Block.Image -> Column(pad) {
                        GuideImageBox(vm, block.imageId, Modifier.fillMaxWidth().height(210.dp).clickable { image = block.imageId }, 1200, ContentScale.Fit)
                        block.caption?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                    is Block.Video -> {
                        val v = videos.firstOrNull { it.id == block.videoId }
                        if (v == null) Text("视频缺失：${block.title ?: block.videoId}", pad, color = MaterialTheme.colorScheme.error)
                        else VideoAttachmentCard(v.copy(title = block.title ?: v.title)) { playing = v }
                    }
                    is Block.Checklist, is Block.Ordered -> Column(Modifier.padding(horizontal = 12.dp)) {
                        val rows = when (block) {
                            is Block.Checklist -> block.items
                            is Block.Ordered -> block.items.mapIndexed { i, text -> com.zc.hsahcguide.content.CheckItem(block.keys[i], "${i + 1}.  $text") }
                            else -> emptyList()
                        }
                        rows.forEach { row ->
                            Row(Modifier.fillMaxWidth().clickable(enabled = !preview) { vm.toggleCheck(guide.id, row.key) }, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checks[row.key] == true, { vm.toggleCheck(guide.id, row.key) }, enabled = !preview)
                                InlineText(row.text, Modifier.weight(1f), style, link)
                            }
                        }
                    }
                }
            }
            if (materialAt < 0 && materials.isNotEmpty()) item { ReaderMaterials(vm, materials, preview, link) }
            itemsIndexed(loose) { _, v -> VideoAttachmentCard(v) { playing = v } }
            if (linked.isNotEmpty()) {
                item { SectionTitle("引用本篇的攻略") }
                itemsIndexed(linked) { _, g -> GuideCard(vm, g, onClick = { onGuide(g.id) }) }
            }
            if (related.isNotEmpty()) {
                item { SectionTitle("关联攻略", "文件夹或标签相近") }
                itemsIndexed(related) { _, g -> GuideCard(vm, g, onClick = { onGuide(g.id) }) }
            }
            item { Text(if (preview) "预览 · 未提交" else "已保存到本机", Modifier.padding(20.dp), style = MaterialTheme.typography.labelSmall) }
        }
    }
    if (toc) AlertDialog(onDismissRequest = { toc = false }, title = { Text("目录") }, text = {
        LazyColumn {
            items(headings.size) { i ->
                val h = headings[i]
                Text(h.text, Modifier.fillMaxWidth().clickable {
                    toc = false
                    scope.launch { state.animateScrollToItem(bodyStart + h.blockIndex) }
                }.padding(start = (h.level * 6).dp, top = 12.dp, bottom = 12.dp))
            }
        }
    }, confirmButton = { TextButton(onClick = { toc = false }) { Text("关闭") } })
    if (sharing) ShareExportDialog(vm = vm, target = ShareTarget.GUIDE, id = guide.id, onDismiss = { sharing = false })
    if (delete) AlertDialog(onDismissRequest = { delete = false }, title = { Text("删除这篇攻略？") },
        text = { Text("将同时删除本篇的修订、材料、勾选与附件关联，文件保留在本机。") },
        confirmButton = { TextButton(onClick = {
            delete = false
            scope.launch { runCatching { vm.deleteGuide(guide.id) }.onSuccess { onBack() }.onFailure { message("删除失败：${it.message}") } }
        }) { Text("删除", color = MaterialTheme.colorScheme.error) } }, dismissButton = { TextButton(onClick = { delete = false }) { Text("取消") } })
    playing?.let { v ->
        val file = vm.videoFile(v)
        if (file != null) VideoPlayerDialog(v, file) { playing = null }
        else LaunchedEffect(v.id) { message("视频文件不存在，请重新添加"); playing = null }
    }
    image?.let { id ->
        Dialog(onDismissRequest = { image = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            GuideImageBox(vm, id, Modifier.fillMaxSize().background(Color.Black).clickable { image = null }, 1600, ContentScale.Fit)
        }
    }
}

@Composable
private fun ReaderMaterials(vm: AppViewModel, list: List<GuideMaterial>, preview: Boolean, link: (String, String, String) -> Unit) {
    SectionTitle("材料清单")
    list.forEach { m ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).clickable(enabled = !preview) { vm.toggleMaterial(m) }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(!preview && m.checked, { vm.toggleMaterial(m) }, enabled = !preview)
            Column(Modifier.weight(1f)) {
                InlineText(m.name, style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface), onLink = link)
                if (m.note.isNotBlank()) Text(m.note.trimEnd(), style = MaterialTheme.typography.bodySmall)
            }
            m.qty?.let { Text("×$it", color = MaterialTheme.colorScheme.primary) }
        }
    }
}
