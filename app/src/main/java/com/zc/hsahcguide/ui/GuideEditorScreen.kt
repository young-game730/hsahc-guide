package com.zc.hsahcguide.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.viewModelScope
import com.zc.hsahcguide.content.GuideLine
import com.zc.hsahcguide.content.MarkdownLite
import com.zc.hsahcguide.data.*
import com.zc.hsahcguide.vm.AppViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val templates = linkedMapOf(
    "流程/开图" to listOf("目标", "前置条件", "分步操作", "注意事项"),
    "养成/合成" to listOf("目标", "已有库存", "推荐操作", "材料与计算依据"),
    "活动经验" to listOf("活动/记录时期", "当期目标", "行动顺序", "奖励记录", "复盘"),
    "问题与踩坑" to listOf("现象", "一句话结论", "判断方法", "处理步骤"),
    "空白随记" to emptyList()
)

private fun templateBody(name: String) = templates.getValue(name).joinToString("\n\n") { heading ->
    val field = when (heading) {
        "分步操作", "推荐操作", "行动顺序", "处理步骤" -> "1. 待填写${MarkdownLite.stepMarker()}"
        "活动/记录时期" -> "未记录"
        "注意事项" -> "> 待填写"
        "材料与计算依据" -> "待填写\n${MarkdownLite.MATERIALS}"
        else -> "待填写"
    }
    "## $heading\n$field"
}

private fun AppViewModel.originalForm(guide: Guide?, id: String, folder: String?): GuideForm {
    if (guide == null) return GuideForm(id = id, folderId = folder, author = "我", source = "本机创作")
    val copy = guide.origin == "seed"
    val referenced = MarkdownLite.extractVideoIds(guide.body)
    val loose = if (copy) emptyList() else publishedVideos(id).filterNot { it.id in referenced }
    val body = guide.body + loose.joinToString("") { "\n![[vid:${it.id}|${MarkdownLite.label(it.title)}]]" }
    return GuideForm(id = id, title = guide.title, summary = guide.summary, body = body,
        author = if (copy) "我" else guide.author, source = if (copy) "基于内置说明：${guide.title} (${guide.id})" else guide.source,
        gameVersion = guide.gameVersion, category = guide.category, tags = guide.tags, coverImageId = guide.coverImageId,
        materials = materialsFor(guide.id).map { if (copy) it.copy(id = 0, guideId = id, checked = false) else it },
        origin = if (copy) "user" else guide.origin, createdAt = if (copy) 0 else guide.createdAt,
        folderId = guide.folderId, featured = guide.featured)
}

@Composable
fun GuideEditorScreen(
    vm: AppViewModel,
    guideId: String?,
    initialFolderId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val original = remember(guideId) { vm.guide(guideId) }
    val copying = original?.origin == "seed"
    val id = rememberSaveable(guideId) { if (guideId == null || copying) vm.newGuideId() else guideId }
    val revision = original != null && !original.draft && !copying
    val base = remember(id) { vm.originalForm(original, id, initialFolderId) }
    val initial = remember(id) { vm.revisions.find { it.form.id == id }?.form ?: vm.guide(id)?.takeIf { it.draft }?.let { vm.originalForm(it, id, initialFolderId) } ?: base }
    var form by remember(id) { mutableStateOf(initial) }
    var saved by remember(id) { mutableStateOf(initial) }
    var savedAt by remember(id) { mutableLongStateOf(vm.revisions.find { it.form.id == id }?.updatedAt ?: vm.guide(id)?.takeIf { it.draft }?.updatedAt ?: 0L) }
    var selection by remember { mutableStateOf(TextRange(initial.body.length)) }
    var tab by remember { mutableIntStateOf(0) }
    var extra by remember { mutableStateOf(false) }
    var template by remember { mutableStateOf(guideId == null && initial.body.isEmpty()) }
    var editor by remember { mutableStateOf<GuideLine?>(null) }
    var picker by remember { mutableStateOf("") }
    var materialIndex by remember { mutableIntStateOf(-1) }
    var confirm by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf<(() -> Unit)?>(null) }
    var active by remember { mutableStateOf(true) }
    val videos = remember(id) { mutableStateListOf<GuideVideo>().apply { addAll(vm.videosFor(id)) } }
    val lines = remember(form.body) { MarkdownLite.sourceLines(form.body) }
    val listState = rememberLazyListState()
    val dirty = form != saved
    val hasWork = dirty || savedAt != 0L
    fun notify(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    fun body(text: String, cursor: Int = text.length) {
        form = form.copy(body = text)
        selection = TextRange(cursor.coerceIn(0, text.length))
    }
    fun insert(text: String, inline: Boolean = false) {
        val old = form.body
        if (tab == 1) {
            val start = selection.min.coerceIn(0, old.length)
            val end = selection.max.coerceIn(start, old.length)
            val part = if (inline) text else "\n$text\n"
            body(old.replaceRange(start, end, part), start + part.length)
        } else {
            body(if (old.isEmpty()) text else "$old\n$text")
            scope.launch { listState.animateScrollToItem(MarkdownLite.sourceLines(form.body).size + 1) }
        }
    }
    fun persist(publish: Boolean = false, leave: Boolean = false, discard: Boolean = false) {
        if (closing || importing) return
        if (saving && !leave) return
        if (publish && (form.title.isBlank() || form.body.isBlank())) return notify("请填写标题和正文")
        if (!publish && !discard && form == saved && !saving) {
            if (leave) onBack()
            return
        }
        val snapshot = form
        val attachments = videos.filter { it.id.startsWith("rev_") }
        val reset = discard || (!publish && snapshot == base && (revision || (original == null || copying)))
        closing = leave
        saving = true
        failure = null
        retry = null
        // Keep the transaction alive across rotation. A queued exit owns the final result.
        vm.viewModelScope.launch {
            val result = runCatching {
                if (reset) {
                    if (revision) vm.discardRevision(id) else vm.deleteGuide(id, draftOnly = true)
                } else vm.saveGuide(snapshot, !publish, attachments)
            }
            if (closing && !leave) return@launch
            saving = false
            result.onFailure {
                closing = false
                failure = it.message ?: "请检查本机空间后重试"
                retry = { if (discard) confirm = true else persist(publish, leave) }
            }.onSuccess {
                saved = snapshot
                savedAt = if (reset) 0 else System.currentTimeMillis()
                if (leave && active) {
                    if (publish) onSaved(id) else onBack()
                } else if (!active && form != snapshot) {
                    persist()
                }
            }
        }
    }
    fun back() {
        when {
            tab == 2 -> tab = 0
            importing -> notify("正在导入附件")
            failure != null -> confirm = true
            else -> persist(leave = true)
        }
    }
    BackHandler { back() }
    LaunchedEffect(form, saved, saving, importing, closing) {
        if (dirty && !saving && !importing && !closing && failure == null) {
            delay(850)
            persist()
        }
    }
    val flush by rememberUpdatedState(newValue = { if (form != saved && !closing && failure == null && !importing) persist() })
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { flush() }
    DisposableEffect(id) { onDispose { active = false; flush() } }

    val images = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(9)) { uris ->
        if (uris.isNotEmpty()) {
            importing = true
            scope.launch {
                val added = runCatching { vm.importImages(uris) }.getOrDefault(emptyList())
                if (added.isNotEmpty()) {
                    insert(added.joinToString("\n") { "![[img:${it.id}|]]" })
                    if (form.coverImageId == null) form = form.copy(coverImageId = added.first().id)
                }
                if (added.size < uris.size) notify("部分图片导入失败，请重新选择")
                importing = false
            }
        }
    }
    val cover = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            importing = true
            scope.launch {
                val image = runCatching { vm.importImages(listOf(uri)).firstOrNull() }.getOrNull()
                if (image == null) notify("封面导入失败") else form = form.copy(coverImageId = image.id)
                importing = false
            }
        }
    }
    val video = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing = true
            scope.launch {
                val added = runCatching { vm.addVideo(id, uri) }.getOrNull()
                if (added == null) notify("视频导入失败，请选择不超过 512 MB 的视频") else {
                    videos.add(added)
                    insert("![[vid:${added.id}|${MarkdownLite.label(added.title)}]]")
                }
                importing = false
            }
        }
    }
    fun editMaterial(index: Int) { materialIndex = index }
    fun choose(kind: String) {
        when (kind) {
            "图片" -> images.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            "视频" -> video.launch(arrayOf("video/*"))
            "资料引用" -> picker = "资料引用"
            "材料清单" -> editMaterial(form.materials.size)
            "分割线" -> insert("---")
            "粗体" -> insert("**重点**", true)
            else -> editor = GuideLine(-1, "", kind, "", when (kind) {
                "标题" -> "## "
                "步骤" -> "1. "
                "提示" -> "> "
                "清单" -> "- [ ] "
                "列表" -> "- "
                else -> ""
            }, if (kind == "步骤" || kind == "清单") MarkdownLite.stepMarker() else "")
        }
    }
    val state = when {
        importing -> "正在复制附件…"
        saving || closing -> "保存中…"
        failure != null -> "保存失败：$failure"
        dirty -> "尚未保存"
        savedAt > 0L -> (if (revision) "修订已暂存" else "草稿已保存") + " · ${vm.formatDateTime(savedAt)}"
        copying -> "复制内置说明，原文不变"
        else -> "尚无修改"
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        DemoHeader(if (revision) "修改攻略" else "写攻略", onBack = ::back, actions = {
            TextButton(enabled = hasWork && !importing && !closing, onClick = { persist(leave = true) }) { Text(if (revision) "暂存" else "存草稿") }
            Button(enabled = !saving && !closing && !importing && (hasWork || copying), onClick = { persist(publish = true, leave = true) }) { Text(if (revision) "提交" else "完成") }
        })
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(state, Modifier.weight(1f), color = if (failure == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (failure != null) TextButton(onClick = { retry?.invoke() }) { Text("重试") }
            if (hasWork) TextButton(enabled = !closing && !importing, onClick = { confirm = true }) { Text("放弃") }
        }
        TabRow(selectedTabIndex = tab) {
            listOf("内容块", "原文", "预览").forEachIndexed { i, name ->
                Tab(selected = i == tab, onClick = { tab = i }, text = { Text(name) })
            }
        }
        if (tab == 2) {
            GuidePreview(vm, form, videos.toList())
        } else LazyColumn(Modifier.weight(1f), state = if (tab == 0) listState else rememberLazyListState(), contentPadding = PaddingValues(bottom = 60.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (revision) Text("待提交修改 · 正式稿仍可阅读", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    if (form.body.isEmpty()) {
                        TextButton(onClick = { template = !template }) { Text(if (template) "选择起稿模板" else "更换模板") }
                        if (template) templates.keys.forEach { name ->
                            Row(Modifier.fillMaxWidth().clickable { body(templateBody(name)); template = false }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(name, style = MaterialTheme.typography.titleSmall)
                                    Text(templates.getValue(name).joinToString(" · ").ifBlank { "仅标题与正文" }, style = MaterialTheme.typography.bodySmall)
                                }
                                Icon(Icons.Rounded.Add, null)
                            }
                        }
                    }
                    Field("标题", form.title) { form = form.copy(title = it) }
                    Field("一句话结论 / 摘要（选填）", form.summary) { form = form.copy(summary = it) }
                    TextButton(onClick = { extra = !extra }) { Text(if (extra) "收起信息" else "文件夹、封面与更多信息") }
                    if (extra) {
                        TextButton(onClick = { picker = "文件夹" }) { Text("文件夹 · ${vm.folderPath(form.folderId).ifBlank { "未分类" }}") }
                        Field("作者", form.author) { form = form.copy(author = it) }
                        Field("适用版本 / 时期", form.gameVersion) { form = form.copy(gameVersion = it) }
                        Field("来源 / 授权说明", form.source) { form = form.copy(source = it) }
                        var tags by rememberSaveable(id) { mutableStateOf(form.tags.joinToString("、")) }
                        Field("标签（逗号分隔，最多 8 个）", tags) { value ->
                            val parts = value.split(',', '，', '、').map { it.trim() }.filter { it.isNotEmpty() }
                            if (parts.size <= 8) { tags = value; form = form.copy(tags = parts) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("首页推荐", Modifier.weight(1f))
                            Switch(form.featured, { form = form.copy(featured = it) })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            form.coverImageId?.let { GuideImageBox(vm, it, Modifier.size(64.dp), maxPx = 200) }
                            TextButton(enabled = !importing, onClick = { cover.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("选择封面") }
                            if (form.coverImageId != null) TextButton(onClick = { form = form.copy(coverImageId = null) }) { Text("移除") }
                        }
                    }
                }
            }
            item { BlockTools(tab, !importing, ::choose) }
            if (tab == 1) item {
                OutlinedTextField(TextFieldValue(form.body, selection), { form = form.copy(body = it.text); selection = it.selection },
                    Modifier.fillMaxWidth().padding(16.dp), label = { Text("Markdown 原文") }, minLines = 10)
            } else itemsIndexed(lines) { i, line ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1} · ${line.kind}", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        IconButton(enabled = i > 0, onClick = { body(line.swap(form.body, lines[i - 1])) }) { Icon(Icons.Rounded.ArrowUpward, "上移") }
                        IconButton(enabled = i < lines.lastIndex, onClick = { body(line.swap(form.body, lines[i + 1])) }) { Icon(Icons.Rounded.ArrowDownward, "下移") }
                        if (line.kind != "分割线") IconButton(onClick = {
                            if (line.kind == "材料清单") editMaterial(form.materials.size) else editor = line
                        }) { Icon(if (line.kind == "材料清单") Icons.Rounded.Add else Icons.Rounded.Edit, "编辑${line.kind}") }
                        IconButton(onClick = {
                            if (line.kind == "材料清单") editor = line else body(line.edit(form.body, ""))
                        }) { Icon(Icons.Rounded.Delete, "删除${line.kind}") }
                    }
                    when (line.kind) {
                        "材料清单" -> MaterialEditorRows(form.materials, ::editMaterial) { form = form.copy(materials = it) }
                        "图片" -> {
                            val imageId = line.prefix.substringAfter(':').removeSuffix("|")
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GuideImageBox(vm, imageId, Modifier.size(88.dp), maxPx = 300)
                                TextButton(onClick = { form = form.copy(coverImageId = imageId) }) { Text(if (imageId == form.coverImageId) "当前封面" else "设为封面") }
                            }
                            Text(line.value, style = MaterialTheme.typography.bodySmall)
                        }
                        "分割线" -> HorizontalDivider()
                        else -> Text(line.value.ifBlank { "未填写" }, Modifier.fillMaxWidth().clickable { editor = line }.padding(bottom = 12.dp), style = if (line.kind == "标题") MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (tab == 0 && lines.isNotEmpty()) item { BlockTools(tab, !importing, ::choose) }
            if (tab == 1 || lines.none { it.kind == "材料清单" }) item {
                SectionTitle("材料清单") { TextButton(onClick = { editMaterial(form.materials.size) }) { Text("添加") } }
                Column(Modifier.padding(horizontal = 16.dp)) { MaterialEditorRows(form.materials, ::editMaterial) { form = form.copy(materials = it) } }
                if (form.materials.isNotEmpty() && lines.none { it.kind == "材料清单" }) TextButton(onClick = { insert(MarkdownLite.MATERIALS) }) { Text("插入材料清单块") }
            }
        }
    }
    if (closing) androidx.compose.ui.window.Dialog(onDismissRequest = {}) { CircularProgressIndicator() }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text(if (revision) "放弃全部修订？" else "删除草稿？") },
        text = { Text(if (revision) "包括此前暂存的修改。正式稿、勾选和原附件不变。" else "将删除本篇草稿及其材料和附件关联，不影响其他攻略。") },
        confirmButton = { TextButton(onClick = { confirm = false; persist(leave = true, discard = true) }) { Text("确认放弃") } },
        dismissButton = {
            if (failure != null) TextButton(onClick = { closing = true; onBack() }) { Text("仅返回，丢弃未保存更改") }
            TextButton(onClick = { confirm = false }) { Text("继续编辑") }
        })
    editor?.let { row ->
        val remove = row.kind == "材料清单"
        val label = row.kind in listOf("图片", "视频", "资料引用")
        var value by remember(row) { mutableStateOf(row.value) }
        AlertDialog(onDismissRequest = { editor = null }, title = { Text(if (remove) "删除材料清单及全部材料？" else row.kind) },
            text = {
                if (!remove) Column {
                    OutlinedTextField(value, { value = it }, label = { Text(if (label) "显示说明" else row.kind) }, singleLine = row.kind != "段落")
                    if (row.kind == "资料引用") TextButton(onClick = { picker = "更换引用" }) { Text("更换引用目标") }
                }
            }, confirmButton = { TextButton(enabled = remove || label || value.isNotBlank(), onClick = {
                if (remove) form = form.copy(body = row.edit(form.body, ""), materials = emptyList()) else {
                    val raw = row.prefix + (if (label) MarkdownLite.label(value) else value) + row.suffix
                    if (row.start < 0) insert(raw) else body(row.edit(form.body, raw))
                }
                editor = null
            }) { Text(if (remove) "删除" else "确定") } }, dismissButton = { TextButton(onClick = { editor = null }) { Text("取消") } })
    }
    if (materialIndex >= 0) MaterialDialog(vm, form.materials.getOrNull(materialIndex) ?: GuideMaterial(), { materialIndex = -1 }) { m ->
        val list = form.materials.toMutableList()
        if (materialIndex == list.size) list.add(m) else list[materialIndex] = m
        form = form.copy(materials = list)
        if (lines.none { it.kind == "材料清单" }) insert(MarkdownLite.MATERIALS)
        materialIndex = -1
    }
    if (picker.isNotEmpty()) GuidePicker(vm, picker, { picker = "" }) { type, target, name ->
        if (type == "folder") form = form.copy(folderId = target.ifBlank { null }) else {
            val ref = "[[$type:$target|${MarkdownLite.label(name)}]]"
            val replace = editor
            if (replace != null) { body(replace.edit(form.body, ref)); editor = null } else insert(ref, true)
        }
        picker = ""
    }
}

@Composable
private fun Field(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, change, Modifier.fillMaxWidth(), singleLine = true, label = { Text(label) })
}

@Composable
private fun BlockTools(tab: Int, enabled: Boolean, choose: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            FilledTonalButton(enabled = enabled, onClick = { open = true }) { Icon(Icons.Rounded.Add, null); Text("添加块") }
            DropdownMenu(open, { open = false }) {
                listOf("标题", "段落", "步骤", "图片", "清单", "提示", "资料引用", "材料清单", "视频", "列表", "分割线").forEach { kind ->
                    DropdownMenuItem(text = { Text(kind) }, onClick = { open = false; choose(kind) })
                }
            }
        }
        if (tab == 1) IconButton(onClick = { choose("粗体") }) { Icon(Icons.Rounded.FormatBold, "粗体") }
        TextButton(onClick = { choose("段落") }) { Text("段落") }
        TextButton(onClick = { choose("步骤") }) { Text("步骤") }
        IconButton(enabled = enabled, onClick = { choose("图片") }) { Icon(Icons.Rounded.AddPhotoAlternate, "图片") }
        IconButton(onClick = { choose("资料引用") }) { Icon(Icons.Rounded.Link, "资料引用") }
    }
}

@Composable
private fun MaterialEditorRows(list: List<GuideMaterial>, edit: (Int) -> Unit, update: (List<GuideMaterial>) -> Unit) {
    list.forEachIndexed { i, m ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(MarkdownLite.plainInline(m.name) + (m.qty?.let { " ×$it" } ?: "") + " " + m.note, Modifier.weight(1f).clickable { edit(i) })
            IconButton(onClick = { edit(i) }) { Icon(Icons.Rounded.Edit, "编辑材料") }
            IconButton(enabled = i > 0, onClick = { update(list.toMutableList().apply { add(i - 1, removeAt(i)) }) }) { Icon(Icons.Rounded.ArrowUpward, "上移材料") }
            IconButton(onClick = { update(list.filterIndexed { n, _ -> i != n }) }) { Icon(Icons.Rounded.Delete, "移除材料") }
        }
    }
}

@Composable
private fun MaterialDialog(vm: AppViewModel, old: GuideMaterial, close: () -> Unit, save: (GuideMaterial) -> Unit) {
    val ref = MarkdownLite.LINK.matchEntire(old.name)?.takeIf { it.groupValues[1] == "item" }
    var target by remember { mutableStateOf(ref?.groupValues?.get(2)) }
    var name by remember { mutableStateOf(ref?.groupValues?.get(3) ?: old.name) }
    var qty by remember { mutableStateOf(old.qty?.toString().orEmpty()) }
    val hasUnit = old.note.startsWith("单位：")
    var unit by remember { mutableStateOf(if (hasUnit) old.note.substringAfter("单位：").substringBefore('\n') else "") }
    var note by remember { mutableStateOf(if (hasUnit) old.note.substringAfter('\n', "") else old.note) }
    var select by remember { mutableStateOf(false) }
    val valid = qty.isBlank() || (qty.toIntOrNull() ?: -1) >= 0
    AlertDialog(onDismissRequest = close, title = { Text("材料") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Field("名称", name) { name = it }
            TextButton(onClick = { if (target == null) select = true else target = null }) { Text(if (target == null) "关联图鉴" else "取消关联 · ${vm.item(target)?.name ?: "词条缺失"}") }
            Field("数量（可空）", qty) { qty = it }
            if (!valid) Text("请填写非负整数", color = MaterialTheme.colorScheme.error)
            Field("单位（可空）", unit) { unit = it }
            Field("备注", note) { note = it }
        }
    }, confirmButton = { TextButton(enabled = valid && name.isNotBlank(), onClick = {
        val title = target?.let { "[[item:$it|${MarkdownLite.label(name)}]]" } ?: name
        save(old.copy(name = title, qty = qty.toIntOrNull(), note = if (unit.isBlank()) note else "单位：$unit\n$note"))
    }) { Text("确定") } }, dismissButton = { TextButton(onClick = close) { Text("取消") } })
    if (select) GuidePicker(vm, "关联图鉴", { select = false }) { _, id, label -> target = id; name = label; select = false }
}

@Composable
private fun GuidePicker(vm: AppViewModel, title: String, close: () -> Unit, pick: (String, String, String) -> Unit) {
    val types = when (title) {
        "文件夹" -> mapOf("folder" to title)
        "关联图鉴" -> mapOf("item" to "图鉴")
        else -> linkedMapOf("item" to "图鉴", "guide" to "攻略", "table" to "数据表", "series" to "系列", "term" to "术语")
    }
    var type by remember { mutableStateOf(types.keys.first()) }
    var query by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val list = remember(type, vm.items, vm.tables, vm.folders, vm.guides, vm.glossary, vm.seriesList) {
        when (type) {
            "folder" -> listOf(Triple("", "未分类", "")) + vm.allFolderOptions().map { Triple(it.first.id, vm.folderPath(it.first.id), "") }
            "item" -> vm.items.map { Triple(it.id, it.name, listOfNotNull(vm.series(it.seriesId)?.name, it.level).joinToString(" · ")) }
            "guide" -> vm.guides.filterNot { it.draft }.map { Triple(it.id, it.title, vm.folderPath(it.folderId)) }
            "table" -> vm.tables.map { Triple(it.id, it.name, it.category) }
            "series" -> vm.seriesList.map { Triple(it.id, it.name, it.group) }
            else -> vm.glossary.map { Triple(it.id, it.term, it.aliases.joinToString()) }
        }
    }
    val results = list.filter { "${it.second} ${it.third} ${it.first}".contains(query.trim(), true) }
    AlertDialog(onDismissRequest = close, title = { Text(title) }, text = {
        Column {
            if (types.size > 1) Row(Modifier.horizontalScroll(rememberScrollState())) {
                types.forEach { (id, name) -> CategoryChip(name, type == id) { type = id; query = "" } }
            }
            Field("搜索名称或编号", query) { query = it }
            if (type == "folder" && query.isNotBlank()) TextButton(onClick = {
                scope.launch {
                    runCatching { vm.saveFolder(null, query.trim(), null) }.onSuccess { pick(type, it, query) }
                        .onFailure { Toast.makeText(context, "创建文件夹失败", Toast.LENGTH_SHORT).show() }
                }
            }) { Text("新建顶层文件夹：$query") }
            if (results.isEmpty()) Text("没有匹配内容，请更换关键词")
            LazyColumn(Modifier.heightIn(max = 330.dp)) {
                items(results.size) { index ->
                    val (id, name, sub) = results[index]
                    Column(Modifier.fillMaxWidth().clickable { pick(type, id, name) }.padding(vertical = 10.dp)) {
                        Text(name); Text(sub.ifBlank { id }, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = close) { Text("关闭") } })
}
