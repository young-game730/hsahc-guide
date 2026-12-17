package com.zc.hsahcguide.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zc.hsahcguide.content.Calculators
import com.zc.hsahcguide.content.MergeRule
import com.zc.hsahcguide.vm.AppViewModel

@Composable
fun ToolsHomeScreen(
    onItemCalc: () -> Unit,
    onBeastCalc: () -> Unit,
    onIceCalc: () -> Unit,
    onBuildCalc: () -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(contentPadding = PaddingValues(bottom = 30.dp)) {
        item {
            DemoHeader(
                title = "小工具",
                subtitle = "合成、卡冰、建筑，参数由你填写，不内置游戏数值",
                onBack = onBack
            )
        }
        item {
            NoticeCard(
                title = "计算口径",
                body = "所有计算器只做数学换算：合成按 3 合 1 或 5 合 2；卡冰按你填的单价和预算；建筑按你设置的成长倍率。结果不保证与当前版本完全一致。"
            )
        }
        item {
            ToolCard(
                title = "物品合成计算器",
                desc = "目标等级或库存，换算基础物品与最高等级",
                icon = Icons.Rounded.GridView,
                onClick = onItemCalc
            )
        }
        item {
            ToolCard(
                title = "幻兽合成计算器",
                desc = "同样的合成引擎，按幻兽链的等级数计算",
                icon = Icons.Rounded.Pets,
                onClick = onBeastCalc
            )
        }
        item {
            ToolCard(
                title = "卡冰成本计算器",
                desc = "冰块单价 × 数量，或按预算反算可买数量",
                icon = Icons.Rounded.AcUnit,
                onClick = onIceCalc
            )
        }
        item {
            ToolCard(
                title = "建筑升级计算器",
                desc = "按基础消耗和成长倍率，累加当前等级到目标等级",
                icon = Icons.Rounded.Business,
                onClick = onBuildCalc
            )
        }
    }
}

@Composable
private fun ToolCard(title: String, desc: String, icon: ImageVector, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 5.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    desc,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("打开", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun MergeCalculatorScreen(
    vm: AppViewModel,
    kind: String,
    onBack: () -> Unit
) {
    val isBeast = kind == "beast"
    val maxLevelDefault = if (isBeast) 10 else 12
    var mode by remember { mutableStateOf("target") }
    var rule by remember { mutableStateOf(if (vm.prefs.mergeRule == "3") MergeRule.THREE else MergeRule.FIVE) }
    var maxLevel by remember { mutableStateOf(maxLevelDefault) }
    var targetLevel by remember { mutableStateOf(if (isBeast) 10 else 12) }
    var targetQty by remember { mutableStateOf("1") }
    var inventory by remember { mutableStateOf(List(maxLevelDefault) { "" }) }
    var mixedTargets by remember {
        mutableStateOf(listOf(LevelQtyRow(if (isBeast) 10 else 12, "1")))
    }
    var mixedOwned by remember { mutableStateOf(listOf(LevelQtyRow(1, ""))) }

    val plan = remember(targetLevel, targetQty, rule) {
        Calculators.plan(targetLevel, targetQty.toLongOrNull() ?: 1L, rule)
    }
    val counts = remember(inventory, rule) {
        Calculators.forward(inventory.map { it.toLongOrNull() ?: 0L }, rule)
    }
    val mixed = remember(mixedTargets, mixedOwned, rule, maxLevel) {
        val targets = mixedTargets.groupBy { it.level.coerceIn(1, maxLevel) }
            .mapValues { (_, rows) -> rows.sumOf { it.qty.toLongOrNull() ?: 0L } }
        val owned = mixedOwned.groupBy { it.level.coerceIn(1, maxLevel) }
            .mapValues { (_, rows) -> rows.sumOf { it.qty.toLongOrNull() ?: 0L } }
        Calculators.mixedPlan(targets, owned, rule)
    }

    LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            DemoHeader(
                title = if (isBeast) "幻兽合成计算器" else "物品合成计算器",
                subtitle = "按等级和合成规则换算，不内置具体幻兽/物品数据",
                onBack = onBack
            )
        }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryChip("合成目标", selected = mode == "target") { mode = "target" }
                CategoryChip("混合计算", selected = mode == "mixed") { mode = "mixed" }
                CategoryChip("库存换算", selected = mode == "forward") { mode = "forward" }
            }
        }
        item {
            SectionTitle("合成规则", "选你游戏里实际使用的合成规则")
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryChip("3 合 1", selected = rule == MergeRule.THREE) { rule = MergeRule.THREE }
                CategoryChip("5 合 2", selected = rule == MergeRule.FIVE) { rule = MergeRule.FIVE }
            }
            Text(
                if (rule == MergeRule.FIVE) "5 合 2：成对用 5 合，零头用 3 合 1 补齐，接近实际合成。"
                else "3 合 1：每 3 个合成 1 个，不额外产出。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
        item { SectionTitle("最高等级", "$maxLevel 级") }
        item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = {
                    if (maxLevel > 2) {
                        maxLevel--
                        if (targetLevel > maxLevel) targetLevel = maxLevel
                        inventory = List(maxLevel) { inventory.getOrElse(it) { "" } }
                    }
                }) { Text("－") }
                Text("$maxLevel", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 18.dp))
                TextButton(onClick = {
                    if (maxLevel < 20) {
                        maxLevel++
                        inventory = List(maxLevel) { inventory.getOrElse(it) { "" } }
                    }
                }) { Text("＋") }
                Spacer(Modifier.weight(1f))
                Text(
                    "Lv1 → Lv$maxLevel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (mode == "target") {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = targetLevel.toString(),
                            onValueChange = {
                                targetLevel = (it.toIntOrNull() ?: targetLevel).coerceIn(2, maxLevel)
                            },
                            label = { Text("目标等级") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = targetQty,
                            onValueChange = { targetQty = it.filter { ch -> ch.isDigit() }.take(9) },
                            label = { Text("目标数量") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                "做 ${plan.targetQty} 个 Lv${plan.targetLevel}，至少需要 ${Calculators.formatInt(plan.baseNeeded)} 个 Lv1",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "规则：${rule.label}；下面每一级是“需要准备的数量”，不是剩余量。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { SectionTitle("逐级需求", "从目标等级往下算") }
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    plan.levels.reversed().forEach { level ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Lv${level.level}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(60.dp))
                            Text(
                                Calculators.formatInt(level.required),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            if (level.surplus > 0) {
                                Text(
                                    "会多出 ${level.surplus}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else if (mode == "forward") {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        "填入每一级现有数量；计算会从 Lv1 开始，按规则逐级向上合，不能整除的会留在原等级。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                    inventory.indices.chunked(3).forEach { indices ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            indices.forEach { i ->
                                OutlinedTextField(
                                    value = inventory[i],
                                    onValueChange = { value ->
                                        inventory = inventory.toMutableList().also {
                                            it[i] = value.filter { ch -> ch.isDigit() }.take(9)
                                        }
                                    },
                                    label = { Text("Lv${i + 1}") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - indices.size) { Spacer(Modifier.weight(1f)) }
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                "全部向上合成后，最高可到 Lv${counts.maxLevel.coerceAtLeast(1)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "规则：${rule.label}；下面是合成后的剩余数量和最终等级。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { SectionTitle("合成结果", "每级最终数量") }
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    counts.finalCounts.forEachIndexed { index, value ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                            Text("Lv${index + 1}", modifier = Modifier.width(60.dp), style = MaterialTheme.typography.labelLarge)
                            Text(
                                Calculators.formatInt(value),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (value > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        "同时填多个目标等级和多级库存：从最高等级往下扣库存，剩余需求再按合成规则推回低等级。适合“我要 Lv12×1 + Lv8×3，手上已有 Lv5×4”这种混合计算。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                SectionTitle("目标", "可以加多行，等级可重复") {
                    TextButton(onClick = {
                        mixedTargets = mixedTargets + LevelQtyRow(targetLevel.coerceIn(1, maxLevel), "1")
                    }) { Text("加目标") }
                }
            }
            item {
                LevelQtyEditor(
                    rows = mixedTargets,
                    maxLevel = maxLevel,
                    onChange = { index, row ->
                        mixedTargets = mixedTargets.toMutableList().also { it[index] = row }
                    },
                    onRemove = { index ->
                        mixedTargets = mixedTargets.toMutableList().also { it.removeAt(index) }
                    }
                )
            }
            item {
                SectionTitle("已有库存", "可以加多行；没有就留空") {
                    TextButton(onClick = {
                        mixedOwned = mixedOwned + LevelQtyRow(1, "")
                    }) { Text("加库存") }
                }
            }
            item {
                LevelQtyEditor(
                    rows = mixedOwned,
                    maxLevel = maxLevel,
                    onChange = { index, row ->
                        mixedOwned = mixedOwned.toMutableList().also { it[index] = row }
                    },
                    onRemove = { index ->
                        mixedOwned = mixedOwned.toMutableList().also { it.removeAt(index) }
                    }
                )
            }
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            val satisfied = mixed.levels.all { it.toMake == 0L }
                            Text(
                                if (satisfied) "现有库存已经满足所有目标"
                                else "按混合目标计算，还差 ${Calculators.formatInt(mixed.baseNeeded)} 个 Lv1",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "需求包含从高层下推的数量；零头按 ${rule.label} 规则补齐。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item { SectionTitle("逐级净需求", "需求 / 已有 / 还需 / 剩余") }
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    mixed.levels.reversed().filter { it.demand > 0 || it.owned > 0 }.forEach { level ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Lv${level.level}", style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(54.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "需求 ${Calculators.formatInt(level.demand)} · 已有 ${Calculators.formatInt(level.owned)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "还需 ${Calculators.formatInt(level.toMake)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (level.toMake > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (level.leftover > 0) {
                                Text(
                                    "余 ${Calculators.formatInt(level.leftover)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                    if (mixed.levels.none { it.demand > 0 || it.owned > 0 }) {
                        Text(
                            "先加一个目标和一行库存，结果会显示在这里。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }

        item {
            NoticeCard(
                title = "说明",
                body = if (isBeast) "幻兽只按等级数换算，不包含具体幻兽、概率、活动加成或特殊合成规则。"
                else "物品只按等级链换算，不区分具体物品类型；如果游戏里存在特殊合成（如 5 合 2 额外产出），以游戏内为准。"
            )
        }
    }
}

@Composable
fun IceCalculatorScreen(onBack: () -> Unit) {
    var price by remember { mutableStateOf("") }
    var need by remember { mutableStateOf("") }
    var owned by remember { mutableStateOf("") }
    var budget by remember { mutableStateOf("") }
    val result = remember(price, need, owned, budget) {
        Calculators.iceCost(
            unitPrice = price.toDoubleOrNull() ?: 0.0,
            need = need.toLongOrNull() ?: 0L,
            owned = owned.toLongOrNull() ?: 0L,
            budget = budget.toDoubleOrNull() ?: 0.0
        )
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            DemoHeader(
                title = "卡冰成本计算器",
                subtitle = "冰块单价和预算由你填写，不内置游戏价格",
                onBack = onBack
            )
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecimalField("冰块单价", price, Modifier.weight(1f)) { price = it }
                    DecimalField("预算", budget, Modifier.weight(1f)) { budget = it }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IntField("需要数量", need, Modifier.weight(1f)) { need = it }
                    IntField("已有数量", owned, Modifier.weight(1f)) { owned = it }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "还差 ${result.missing} 块，预计花费 ${Calculators.formatNumber(result.totalCost)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "按当前预算可买 ${result.budgetCanBuy} 块，剩余 ${Calculators.formatNumber(result.budgetRemain)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            NoticeCard(
                title = "怎么用",
                body = "把当前版本的冰块单价填进来，再填需要数量和已有数量；预算栏可以反算能买多少。价格变化时建议记到“数据表 → 冰块价格”。"
            )
        }
    }
}

@Composable
fun BuildCalculatorScreen(onBack: () -> Unit) {
    var baseCost by remember { mutableStateOf("") }
    var growth by remember { mutableStateOf("1.5") }
    var currentLevel by remember { mutableStateOf("1") }
    var targetLevel by remember { mutableStateOf("10") }
    var units by remember { mutableStateOf("1") }
    var baseMinutes by remember { mutableStateOf("0") }
    var timeGrowth by remember { mutableStateOf("1") }
    val result = remember(baseCost, growth, currentLevel, targetLevel, units, baseMinutes, timeGrowth) {
        Calculators.buildCost(
            baseCost = baseCost.toDoubleOrNull() ?: 0.0,
            growth = growth.toDoubleOrNull() ?: 1.0,
            currentLevel = currentLevel.toIntOrNull() ?: 1,
            targetLevel = targetLevel.toIntOrNull() ?: 1,
            unitsPerLevel = units.toDoubleOrNull() ?: 1.0,
            baseMinutes = baseMinutes.toDoubleOrNull() ?: 0.0,
            timeGrowth = timeGrowth.toDoubleOrNull() ?: 1.0
        )
    }
    LazyColumn(contentPadding = PaddingValues(bottom = 40.dp)) {
        item {
            DemoHeader(
                title = "建筑升级计算器",
                subtitle = "按你设置的成长曲线累加消耗与时间",
                onBack = onBack
            )
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecimalField("基础消耗", baseCost, Modifier.weight(1f)) { baseCost = it }
                    DecimalField("每级成长倍率", growth, Modifier.weight(1f)) { growth = it }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IntField("当前等级", currentLevel, Modifier.weight(1f)) { currentLevel = it }
                    IntField("目标等级", targetLevel, Modifier.weight(1f)) { targetLevel = it }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecimalField("每级数量", units, Modifier.weight(1f)) { units = it }
                    DecimalField("基础耗时(分)", baseMinutes, Modifier.weight(1f)) { baseMinutes = it }
                }
                Spacer(Modifier.height(8.dp))
                DecimalField("耗时成长倍率", timeGrowth, Modifier.fillMaxWidth()) { timeGrowth = it }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "总消耗 ${Calculators.formatNumber(result.totalCost)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "总耗时 ${Calculators.formatMinutes(result.totalMinutes)} · ${result.levels.size} 级",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { SectionTitle("逐级明细", "前 50 级") }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                result.levels.take(50).forEach { level ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text("Lv${level.level}→${level.level + 1}", modifier = Modifier.width(90.dp), style = MaterialTheme.typography.labelLarge)
                        Text(
                            Calculators.formatNumber(level.cost),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            Calculators.formatMinutes(level.minutes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            NoticeCard(
                title = "成长倍率怎么填",
                body = "如果每级消耗固定，倍率填 1；如果每级是上一级的 1.5 倍，填 1.5。计算结果只是按你填的曲线推算，不代表游戏真实数值。"
            )
        }
    }
}

private data class LevelQtyRow(val level: Int, val qty: String)

@Composable
private fun LevelQtyEditor(
    rows: List<LevelQtyRow>,
    maxLevel: Int,
    onChange: (Int, LevelQtyRow) -> Unit,
    onRemove: (Int) -> Unit
) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        rows.forEachIndexed { index, row ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IntField("等级", row.level.toString(), Modifier.width(110.dp)) { value ->
                    val level = (value.toIntOrNull() ?: row.level).coerceIn(1, maxLevel)
                    onChange(index, row.copy(level = level))
                }
                IntField("数量", row.qty, Modifier.weight(1f)) { value ->
                    onChange(index, row.copy(qty = value))
                }
                IconButton(onClick = { onRemove(index) }) {
                    Icon(Icons.Rounded.Delete, contentDescription = "删除这一行", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun DecimalField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() || ch == '.' }.take(12)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

@Composable
private fun IntField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.filter { ch -> ch.isDigit() }.take(9)) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}