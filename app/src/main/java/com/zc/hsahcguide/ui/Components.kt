package com.zc.hsahcguide.ui

import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zc.hsahcguide.content.Block
import com.zc.hsahcguide.content.MarkdownLite
import com.zc.hsahcguide.content.Search
import com.zc.hsahcguide.data.Guide
import com.zc.hsahcguide.data.GuideVideo
import com.zc.hsahcguide.vm.AppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun DemoHeader(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
            .padding(start = if (onBack == null) PageInset else 6.dp, end = 8.dp, top = 8.dp, bottom = 8.dp)
    ) {
        val stackActions = maxWidth < (if (onBack == null) 260.dp else 336.dp) * LocalDensity.current.fontScale
        Column {
            Row(Modifier.fillMaxWidth().heightIn(min = TouchTarget), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                }
                Column(Modifier.weight(1f).padding(end = 6.dp)) {
                    Text(
                        title, style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() }, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            subtitle, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!stackActions) actions()
            }
            if (stackActions) {
                Row(
                    Modifier.align(Alignment.End).horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically, content = actions
                )
            }
        }
    }
}

@Composable
fun SectionTitle(title: String, subtitle: String? = null, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = PageInset).padding(top = 14.dp, bottom = 6.dp)
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f), MaterialTheme.shapes.small),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(4.dp, 18.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f).padding(vertical = 3.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        action?.invoke()
    }
}

@Composable
internal fun HandbookCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth().padding(horizontal = PageInset, vertical = 5.dp),
    content: @Composable () -> Unit
) {
    Surface(
        onClick = onClick, modifier = modifier.heightIn(min = TouchTarget), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        content = content
    )
}

@Composable
fun DemoSearchBar(hint: String = "搜索攻略、术语、编号…", onClick: () -> Unit) {
    HandbookCard(onClick, Modifier.fillMaxWidth().padding(horizontal = PageInset, vertical = 6.dp)) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun HandbookSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {}
) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = query, onValueChange = onQueryChange, singleLine = true,
        modifier = modifier.fillMaxWidth().padding(horizontal = PageInset, vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        ),
        placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = "清空关键词")
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch(); focus.clearFocus() })
    )
}

@Composable
fun CategoryChip(label: String, selected: Boolean = false, onClick: () -> Unit) {
    Surface(
        selected = selected, onClick = onClick, modifier = Modifier.sizeIn(minWidth = TouchTarget, minHeight = TouchTarget),
        shape = MaterialTheme.shapes.small,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun TagChip(label: String) {
    Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surfaceVariant) {
        Text("#$label", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun ChipRow(items: List<String>, selected: String? = null, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = PageInset, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item -> CategoryChip(item, selected == item) { onSelect(item) } }
    }
}

@Composable
internal fun GuideStatus(label: String, pending: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = if (pending) colors.secondaryContainer else colors.primaryContainer,
        contentColor = if (pending) colors.onSecondaryContainer else colors.onPrimaryContainer
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
    }
}

@Composable
fun GuideCard(
    vm: AppViewModel,
    guide: Guide,
    onClick: () -> Unit,
    onFavorite: (() -> Unit)? = null
) {
    val folder = remember(guide.folderId, vm.folders) { vm.folderPath(guide.folderId).ifBlank { "未分类" } }
    val date = remember(guide.updatedAt) { vm.formatDate(guide.updatedAt).ifBlank { "未记录" } }
    val pending = !guide.draft && vm.revisions.any { it.form.id == guide.id }
    val status = when {
        guide.draft -> "草稿"
        pending -> "正式稿 · 有修订"
        guide.origin == "seed" -> if (guide.featured) "内置推荐" else "内置说明"
        else -> "正式稿"
    }
    HandbookCard(onClick) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GuideStatus(status, pending = guide.draft || pending)
                Spacer(Modifier.width(10.dp))
                Text("更新 $date", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (onFavorite != null) {
                    IconButton(onClick = onFavorite, modifier = Modifier.size(TouchTarget)) {
                        Icon(
                            if (guide.favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (guide.favorite) "取消收藏" else "收藏",
                            tint = if (guide.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
            if (onFavorite == null) Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(guide.title.ifBlank { "未命名攻略" }, style = MaterialTheme.typography.titleMedium,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (guide.summary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(guide.summary, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                guide.coverImageId?.let { cover ->
                    GuideImageBox(vm, cover, Modifier.size(64.dp).clip(MaterialTheme.shapes.small), maxPx = 256)
                }
            }
            Spacer(Modifier.height(9.dp))
            Text(
                listOfNotNull(folder, guide.gameVersion.takeIf { it.isNotBlank() },
                    if (!guide.draft && guide.readRatio >= 0.95f) "已读完" else null).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            if (guide.tags.isNotEmpty()) {
                Text(guide.tags.take(3).joinToString("  ") { "#$it" }, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun GuideImageBox(
    vm: AppViewModel,
    imageId: String,
    modifier: Modifier = Modifier,
    maxPx: Int = 1000,
    contentScale: ContentScale = ContentScale.Crop
) {
    key(imageId, maxPx) {
        var loading by remember { mutableStateOf(true) }
        var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(Unit) {
            bitmap = withContext(Dispatchers.IO) { runCatching { vm.decodeImage(imageId, maxPx)?.asImageBitmap() }.getOrNull() }
            loading = false
        }
        val image = bitmap
        if (image != null) {
            Image(bitmap = image, contentDescription = null, modifier = modifier, contentScale = contentScale)
        } else {
            BoxWithConstraints(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                val showHint = maxWidth >= 168.dp && maxHeight >= 92.dp
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        if (showHint) Text("正在加载图片…", style = MaterialTheme.typography.labelSmall)
                    } else {
                        Icon(Icons.Rounded.BrokenImage, if (showHint) null else "图片不可用", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (showHint) Text("图片不可用，请重新选择或从备份恢复", Modifier.padding(8.dp),
                            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun InlineText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    onLink: (String, String, String) -> Unit
) {
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    val currentLink by rememberUpdatedState(onLink)
    val annotated = remember(text, linkColor, codeBg) {
        buildInline(text, linkColor, codeBg) { type, id, label -> currentLink(type, id, label) }
    }
    Text(annotated, modifier = modifier, style = style)
}

// 直接复用正文解析器的引用语法，系列的新旧写法 series / chain 都按原 ID 跳转。
private val INLINE = Regex(MarkdownLite.LINK.pattern + """|\*\*([^*]+)\*\*|\*([^*]+)\*|`([^`]+)`""")

private fun buildInline(
    text: String,
    linkColor: Color,
    codeBg: Color,
    onLink: (String, String, String) -> Unit
): AnnotatedString = buildAnnotatedString {
    var last = 0
    INLINE.findAll(text).forEach { m ->
        if (m.range.first > last) append(text.substring(last, m.range.first))
        val type = m.groupValues[1]
        val id = m.groupValues[2]
        when {
            type.isNotEmpty() -> {
                val label = m.groupValues[3].ifBlank { MarkdownLite.defaultLabel(type, id) }
                val styles = TextLinkStyles(style = SpanStyle(color = linkColor, fontWeight = FontWeight.Medium,
                    textDecoration = TextDecoration.Underline))
                withLink(LinkAnnotation.Clickable(tag = "$type:$id", styles = styles,
                    linkInteractionListener = { onLink(type, id, label) })) { append(label) }
            }
            m.groupValues[4].isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[4]) }
            m.groupValues[5].isNotEmpty() -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[5]) }
            else -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) { append(m.groupValues[6]) }
        }
        last = m.range.last + 1
    }
    if (last < text.length) append(text.substring(last))
}

@Composable
fun HighlightedText(
    text: String,
    tokens: List<String>,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    maxLines: Int = Int.MAX_VALUE
) {
    val bg = MaterialTheme.colorScheme.primaryContainer
    val fg = MaterialTheme.colorScheme.onPrimaryContainer
    val annotated = remember(text, tokens, bg, fg) {
        buildAnnotatedString {
            append(text)
            Search.highlightRanges(text, tokens).forEach { range ->
                addStyle(SpanStyle(color = fg, background = bg, fontWeight = FontWeight.SemiBold), range.first, range.last + 1)
            }
        }
    }
    Text(annotated, style = style, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun NoticeCard(title: String, body: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = PageInset, vertical = 8.dp),
        shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(21.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                Text(body, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    hint: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth().padding(horizontal = PageInset, vertical = 12.dp),
        shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(48.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(if (action == null) Icons.Rounded.FolderOpen else Icons.Rounded.SearchOff,
                    contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(5.dp))
            Text(hint, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (action != null) {
                Spacer(Modifier.height(8.dp))
                action()
            }
        }
    }
}

@Composable
fun LoadingScreen(text: String = "正在准备内容…") {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

@Composable
fun categoryColor(category: String): Color = when (category) {
    "活动与任务", "火锅岛", "资源与建造" -> MaterialTheme.colorScheme.secondary
    "合成与图鉴", "秘境与地图", "主地图", "奇迹与建筑" -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.primary
}

@Composable
fun VideoAttachmentCard(video: GuideVideo, onClick: () -> Unit) {
    HandbookCard(onClick) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(video.title.ifBlank { "手机视频" }, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("本机视频 · ${"%.1f".format(video.bytes / 1024.0 / 1024.0)} MB",
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("播放", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun VideoPlayerDialog(video: GuideVideo, file: File, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            var failed by remember(file) { mutableStateOf(!file.isFile) }
            if (failed) {
                Text("视频不可用，请检查文件或从备份恢复", Modifier.align(Alignment.Center).padding(24.dp),
                    textAlign = TextAlign.Center, color = Color.White)
            } else {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setOnPreparedListener { it.isLooping = true; start() }
                            setOnErrorListener { _, _, _ -> failed = true; true }
                            setVideoPath(file.absolutePath)
                        }
                    },
                    onReset = null,
                    onRelease = { it.stopPlayback() },
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp)
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                .background(Color.Black.copy(alpha = 0.6f), CircleShape)) {
                Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = Color.White)
            }
            Text(video.title.ifBlank { "手机视频" }, color = Color.White, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.BottomCenter).background(Color.Black.copy(alpha = 0.6f)).padding(14.dp))
        }
    }
}

@Composable
fun MarkdownBody(
    vm: AppViewModel,
    text: String,
    onLink: (String, String, String) -> Unit,
    fontSize: Float = 16f
) {
    val blocks = remember(text) { MarkdownLite.parse(text) }
    val bodyStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = fontSize.sp, lineHeight = (fontSize * 1.6f).sp)
    Column {
        blocks.forEach { block ->
            when (block) {
                is Block.Heading -> {
                    val size = fontSize + if (block.level <= 1) 8f else 4f
                    InlineText(block.text, Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() },
                        bodyStyle.copy(fontSize = size.sp, lineHeight = (size * 1.4f).sp, fontWeight = FontWeight.Bold), onLink)
                }
                is Block.Paragraph -> InlineText(block.text, Modifier.padding(vertical = 3.dp), bodyStyle, onLink)
                is Block.Bullets -> block.items.forEach { item ->
                    MarkdownLine("•", item, bodyStyle, onLink)
                }
                is Block.Ordered -> block.items.forEachIndexed { index, item ->
                    MarkdownLine("${index + 1}.", item, bodyStyle, onLink)
                }
                is Block.Checklist -> block.items.forEach { item ->
                    MarkdownLine("□", item.text, bodyStyle, onLink)
                }
                is Block.Quote -> Surface(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    InlineText(block.text, Modifier.padding(12.dp), bodyStyle, onLink)
                }
                Block.Divider -> HorizontalDivider(Modifier.padding(vertical = 10.dp), color = MaterialTheme.colorScheme.outlineVariant)
                is Block.Image -> GuideImageBox(vm, block.imageId,
                    Modifier.fillMaxWidth().height(200.dp).padding(vertical = 6.dp).clip(MaterialTheme.shapes.medium))
                is Block.Video -> Text("视频：${block.title ?: "手机视频"}（在攻略详情中播放）",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}

@Composable
private fun MarkdownLine(prefix: String, text: String, style: TextStyle, onLink: (String, String, String) -> Unit) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text(prefix, style = style, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(8.dp))
        InlineText(text, style = style, onLink = onLink)
    }
}
