package com.zc.hsahcguide.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.zc.hsahcguide.vm.AppViewModel

@Composable
fun ItemArchListScreen(
    vm: AppViewModel,
    onDetail: () -> Unit,
    onGuide: (String) -> Unit
) {
    val related = vm.guidesLinkingTo("item", "999001")
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            DemoHeader(title = "词条", subtitle = "物品与图鉴链：只有架构，没有数据")
        }
        item {
            NoticeCard(
                title = "Demo 约束：物品只给架构",
                body = "没有导入幻兽小百科的 2554 件物品、2864 张图标或任何物品详情。这里展示正式版的页面结构、字段和跳转路由，点进示例词条能看到占位效果。"
            )
        }
        item { SectionTitle("已经就位的结构", "正式版接入数据后，这些字段会直接填充") }
        item {
            ArchCard(
                icon = Icons.Rounded.GridView,
                title = "物品索引（ItemLite）",
                fields = listOf("id", "名称", "包内名", "类型", "等级", "稀有度", "所属链", "章节"),
                note = "计划来源：items_index.json，全量 2554 件"
            )
        }
        item {
            ArchCard(
                icon = Icons.Rounded.AccountTree,
                title = "物品详情（ItemDetail）",
                fields = listOf("游戏描述", "百科释义", "来源 / 用途", "相关词条", "图标"),
                note = "计划来源：items_detail.json，精选约 800–900 件"
            )
        }
        item {
            ArchCard(
                icon = Icons.Rounded.AccountTree,
                title = "图鉴链（Chain）",
                fields = listOf("链 ID", "链名", "成员", "等级顺序", "章节"),
                note = "计划来源：chains.json，212 条链"
            )
        }
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                TextButton(onClick = onDetail) {
                    Text("打开物品词条架构示例 →", color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        item { SectionTitle("从攻略跳进来", "链接语法已通：[[item:999001|示例物品]]") }
        if (related.isEmpty()) {
            item {
                Text(
                    "示例攻略里已经放了物品链接，点进“Demo 导览”就能看到跳转。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
        items(related, key = { it.id }) { g ->
            GuideCard(vm, g, onClick = { onGuide(g.id) })
        }
    }
}

@Composable
fun ItemArchDetailScreen(
    vm: AppViewModel,
    id: String,
    label: String,
    onBack: () -> Unit,
    onGuide: (String) -> Unit
) {
    val related = vm.guidesLinkingTo("item", id)
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DemoHeader(title = "物品词条", subtitle = "架构占位 · 未接入数据", onBack = onBack) }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(label, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(6.dp))
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        "架构占位 · Demo 不填充小百科数据",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
        }
        item {
            ArchTable(
                rows = listOf(
                    "词条 ID" to id,
                    "名称" to label,
                    "包内名" to "—",
                    "类型" to "—",
                    "等级 / 稀有度" to "—",
                    "所属链 / 章节" to "—",
                    "游戏描述" to "—",
                    "百科释义" to "—",
                    "来源 / 用途" to "—"
                )
            )
        }
        item {
            NoticeCard(
                title = "正式版会接什么",
                body = "items_index.json（全量索引）→ ItemRepo → 列表/搜索；items_detail.json + icons → 详情页。现在只保留这条数据链路的页面骨架。"
            )
        }
        item { SectionTitle("提到这个物品的攻略", "${related.size} 篇") }
        if (related.isEmpty()) {
            item {
                Text(
                    "在编辑器里插入 [[item:$id|$label]]，保存后这里会出现反向链接。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
        items(related, key = { it.id }) { g ->
            GuideCard(vm, g, onClick = { onGuide(g.id) })
        }
    }
}

@Composable
fun ChainArchDetailScreen(
    vm: AppViewModel,
    id: String,
    label: String,
    onBack: () -> Unit,
    onGuide: (String) -> Unit
) {
    val related = vm.guidesLinkingTo("chain", id)
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DemoHeader(title = "图鉴链", subtitle = "架构占位 · 未接入数据", onBack = onBack) }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(label, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(10.dp))
            }
        }
        item {
            ArchTable(
                rows = listOf(
                    "链 ID" to id,
                    "链名" to label,
                    "成员" to "—（正式版按等级排列）",
                    "章节" to "—",
                    "成员图标" to "—"
                )
            )
        }
        item {
            NoticeCard(
                title = "为什么只有架构",
                body = "Demo 不导入 chains.json。正式版从这里点成员会进入物品详情，并显示“相关攻略”。"
            )
        }
        item { SectionTitle("提到这条链的攻略", "${related.size} 篇") }
        items(related, key = { it.id }) { g ->
            GuideCard(vm, g, onClick = { onGuide(g.id) })
        }
    }
}

@Composable
fun TableArchListScreen(vm: AppViewModel, onDetail: () -> Unit) {
    val categories = listOf(
        "物品与产出" to 7,
        "幻兽" to 4,
        "建筑与地图" to 2,
        "活动与宝箱" to 4,
        "商店" to 2,
        "系统" to 1
    )
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DemoHeader(title = "数据表", subtitle = "20 张常用表：只有架构，没有行数据") }
        item {
            NoticeCard(
                title = "Demo 约束：配置表不填充",
                body = "没有导入物品主表、幻兽属性、掉落池等任何配置表行。这里只展示分类、字段和行详情的页面骨架。"
            )
        }
        item { SectionTitle("规划中的六类", "正式版按 20 张表组织") }
        items(categories, key = { it.first }) { (name, count) ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text("$count 张", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                TextButton(onClick = onDetail) {
                    Text("打开示例表架构 →", color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        item {
            Text(
                "正式版会按需加载表 JSON，支持字段中文名、行搜索、复制值和物品快捷跳转；Demo 只保留这些入口。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun TableArchDetailScreen(
    vm: AppViewModel,
    name: String,
    onBack: () -> Unit,
    onGuide: (String) -> Unit
) {
    val fields = listOf("id", "name", "type", "level", "rarity")
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item { DemoHeader(title = "数据表详情", subtitle = "$name · 架构占位", onBack = onBack) }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("示例表（架构占位）", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    "表内部名：$name · 0 行数据",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
            }
        }
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column {
                    Row(Modifier.background(MaterialTheme.colorScheme.surfaceVariant).padding(10.dp)) {
                        fields.forEach { f ->
                            Text(f, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    EmptyState(
                        title = "暂无数据行",
                        hint = "Demo 不导入配置表；正式版这里会显示行列表和字段值。"
                    )
                }
            }
        }
        item {
            NoticeCard(
                title = "字段架构",
                body = fields.joinToString(" · ") + "。正式版会优先显示中文名，值支持复制；数字 id 能匹配物品时显示快捷跳转。"
            )
        }
        item { SectionTitle("相关攻略", "用 [[table:$name|示例表]] 插入链接") }
        val related = vm.guidesLinkingTo("table", name)
        items(related, key = { it.id }) { g ->
            GuideCard(vm, g, onClick = { onGuide(g.id) })
        }
    }
}

@Composable
private fun ArchCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    fields: List<String>,
    note: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(3.dp))
                Text(
                    fields.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(3.dp))
                Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun ArchTable(rows: List<Pair<String, String>>) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(vertical = 4.dp)) {
            rows.forEach { (key, value) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        key,
                        modifier = Modifier.width(110.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(value, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}