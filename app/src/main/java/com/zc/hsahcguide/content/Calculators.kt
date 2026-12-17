package com.zc.hsahcguide.content

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow

enum class MergeRule(val label: String, val inputs: Int, val outputs: Int) {
    THREE("3 合 1", 3, 1),
    FIVE("5 合 2", 5, 2)
}

data class LevelNeed(
    val level: Int,
    val required: Long,
    val surplus: Long = 0
)

data class MergePlan(
    val rule: MergeRule,
    val targetLevel: Int,
    val targetQty: Long,
    val levels: List<LevelNeed>
) {
    val baseNeeded: Long get() = levels.firstOrNull { it.level == 1 }?.required ?: 0
}

data class MergeForward(
    val rule: MergeRule,
    val finalCounts: List<Long>,
    val leftover: List<Long>
) {
    val maxLevel: Int get() = finalCounts.indexOfLast { it > 0 } + 1
}

data class IceCostResult(
    val missing: Long,
    val totalCost: Double,
    val budgetCanBuy: Long,
    val budgetRemain: Double
)

data class BuildLevelCost(
    val level: Int,
    val cost: Double,
    val minutes: Double
)

data class BuildCostResult(
    val levels: List<BuildLevelCost>,
    val totalCost: Double,
    val totalMinutes: Double
)

data class MixedLevel(
    val level: Int,
    val demand: Long,
    val owned: Long,
    val toMake: Long,
    val leftover: Long
)

data class MixedPlan(
    val levels: List<MixedLevel>,
    val baseNeeded: Long
) {
    val maxLevel: Int get() = levels.lastOrNull()?.level ?: 1
}

object Calculators {

    /** 目标合成：要做出 targetQty 个 targetLevel，逐级需要多少。 */
    fun plan(targetLevel: Int, targetQty: Long, rule: MergeRule): MergePlan {
        val level = targetLevel.coerceIn(2, 30)
        val qty = targetQty.coerceAtLeast(1)
        val needs = LongArray(level + 1)
        val surplus = LongArray(level + 1)
        needs[level] = qty
        for (l in level downTo 2) {
            needs[l - 1] = when (rule) {
                MergeRule.THREE -> needs[l] * 3
                // 5 合 2 的零头用 3 合 1 补齐，避免为了 1 个零头多合 5 个。
                MergeRule.FIVE -> if (needs[l] % 2 == 0L) {
                    needs[l] / 2 * 5
                } else {
                    (needs[l] - 1) / 2 * 5 + 3
                }
            }
        }
        return MergePlan(
            rule = rule,
            targetLevel = level,
            targetQty = qty,
            levels = (1..level).map { LevelNeed(it, needs[it], surplus[it]) }
        )
    }

    /** 库存向上合成：把每一级的库存都尽量往上合，返回每一级剩余和最终数量。 */
    fun forward(counts: List<Long>, rule: MergeRule): MergeForward {
        val work = counts.map { it.coerceAtLeast(0) }.toMutableList()
        val leftover = MutableList(work.size) { 0L }
        for (l in 0 until work.size - 1) {
            when (rule) {
                MergeRule.THREE -> {
                    val merges = work[l] / 3
                    if (merges > 0) {
                        work[l] -= merges * 3
                        work[l + 1] += merges
                    }
                }

                MergeRule.FIVE -> {
                    val merges = work[l] / 5
                    if (merges > 0) {
                        work[l] -= merges * 5
                        work[l + 1] += merges * 2
                    }
                    // 零头 3 个再合 1 个，和上面的目标合成口径一致。
                    if (work[l] >= 3) {
                        work[l] -= 3
                        work[l + 1] += 1
                    }
                }
            }
            leftover[l] = work[l]
        }
        if (work.isNotEmpty()) leftover[work.lastIndex] = work.last()
        return MergeForward(rule = rule, finalCounts = work, leftover = leftover)
    }

    /**
 * 混合运算：多个目标等级 + 多级库存。
 * 从最高等级往下扣库存，剩余需求按合并规则推回低等级，最后得到仍需的基础物品。
 */
    fun mixedPlan(targets: Map<Int, Long>, owned: Map<Int, Long>, rule: MergeRule): MixedPlan {
        val maxLevel = maxOf(
            targets.keys.maxOrNull() ?: 2,
            owned.keys.maxOrNull() ?: 2
        ).coerceIn(2, 30)
        val need = LongArray(maxLevel + 1)
        val have = LongArray(maxLevel + 1)
        targets.forEach { (level, qty) ->
            if (level in 1..maxLevel && qty > 0) need[level] += qty
        }
        owned.forEach { (level, qty) ->
            if (level in 1..maxLevel && qty > 0) have[level] += qty
        }
        val rows = arrayOfNulls<MixedLevel>(maxLevel + 1)
        for (level in maxLevel downTo 1) {
            val used = minOf(need[level], have[level])
            val toMake = need[level] - used
            rows[level] = MixedLevel(
                level = level,
                demand = need[level],
                owned = have[level],
                toMake = toMake,
                leftover = have[level] - used
            )
            if (level >= 2 && toMake > 0) {
                need[level - 1] += mergeInput(toMake, rule)
            }
        }
        val levels = (1..maxLevel).mapNotNull { rows[it] }
        return MixedPlan(levels = levels, baseNeeded = levels.firstOrNull { it.level == 1 }?.toMake ?: 0)
    }

    private fun mergeInput(count: Long, rule: MergeRule): Long = when (rule) {
        MergeRule.THREE -> count * 3
        MergeRule.FIVE -> if (count % 2 == 0L) count / 2 * 5 else (count - 1) / 2 * 5 + 3
    }

    fun iceCost(unitPrice: Double, need: Long, owned: Long, budget: Double): IceCostResult {
        val missing = (need - owned).coerceAtLeast(0)
        val price = unitPrice.coerceAtLeast(0.0)
        val total = missing * price
        val canBuy = if (price <= 0.0) 0L else floor(budget.coerceAtLeast(0.0) / price).toLong()
        return IceCostResult(
            missing = missing,
            totalCost = total,
            budgetCanBuy = canBuy,
            budgetRemain = (budget - canBuy * price).coerceAtLeast(0.0)
        )
    }

    fun buildCost(
        baseCost: Double,
        growth: Double,
        currentLevel: Int,
        targetLevel: Int,
        unitsPerLevel: Double,
        baseMinutes: Double,
        timeGrowth: Double
    ): BuildCostResult {
        val from = currentLevel.coerceIn(1, 200)
        val to = targetLevel.coerceIn(1, 200)
        if (to <= from) return BuildCostResult(emptyList(), 0.0, 0.0)
        val g = growth.coerceIn(0.01, 10.0)
        val tg = timeGrowth.coerceIn(0.01, 10.0)
        val levels = (from until to).map { lv ->
            BuildLevelCost(
                level = lv,
                cost = baseCost.coerceAtLeast(0.0) * g.pow((lv - 1).toDouble()) * unitsPerLevel.coerceAtLeast(0.0),
                minutes = baseMinutes.coerceAtLeast(0.0) * tg.pow((lv - 1).toDouble())
            )
        }
        return BuildCostResult(
            levels = levels,
            totalCost = levels.sumOf { it.cost },
            totalMinutes = levels.sumOf { it.minutes }
        )
    }

    fun formatNumber(value: Double): String = when {
        value.isNaN() || value.isInfinite() -> "—"
        value >= 100_000_000 -> String.format("%.2f 亿", value / 100_000_000)
        value >= 10_000 -> String.format("%.2f 万", value / 10_000)
        value >= 100 -> String.format("%.0f", value)
        value >= 10 -> String.format("%.1f", value)
        else -> String.format("%.2f", value)
    }

    fun formatInt(value: Long): String = when {
        value >= 100_000_000 -> String.format("%.2f 亿", value / 100_000_000.0)
        value >= 10_000 -> String.format("%.2f 万", value / 10_000.0)
        else -> value.toString()
    }

    fun formatMinutes(minutes: Double): String = when {
        minutes >= 1440 -> String.format("%.1f 天", minutes / 1440)
        minutes >= 60 -> String.format("%.1f 小时", minutes / 60)
        else -> String.format("%.0f 分钟", minutes)
    }
}