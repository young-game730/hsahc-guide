package com.zc.hsahcguide.data

import android.content.Context
import com.google.gson.Gson

data class WikiSeriesSeed(
    val id: String = "",
    val name: String = "",
    val group: String = "",
    val sort: Int = 0
) {
    fun toSeries(): ItemSeries = ItemSeries(
        id = id,
        name = name,
        note = "",
        group = group,
        sort = sort,
        createdAt = WikiSeed.SEED_TS,
        updatedAt = WikiSeed.SEED_TS
    )
}

data class WikiItemSeed(
    val id: String = "",
    val name: String = "",
    val aliases: List<String> = emptyList(),
    val seriesId: String? = null,
    val level: String = "",
    val iconAsset: String = ""
) {
    fun toItem(iconImageId: String?): ItemEntry = ItemEntry(
        id = id,
        name = name,
        aliases = aliases,
        seriesId = seriesId,
        level = level,
        category = "物品",
        summary = "",
        body = "",
        iconImageId = iconImageId,
        tags = emptyList(),
        favorite = false,
        origin = "wiki",
        createdAt = WikiSeed.SEED_TS,
        updatedAt = WikiSeed.SEED_TS
    )
}

data class WikiSeedBundle(
    val schema: Int = 1,
    val source: String = "",
    val series: List<WikiSeriesSeed> = emptyList(),
    val items: List<WikiItemSeed> = emptyList()
)

/**
 * 幻兽小百科的“最小图鉴”种子：只带名称、图标和链结构。
 * 不含描述、属性、掉落、概率、商店等任何数据；导入后由用户在本机编辑。
 */
object WikiSeed {
    private val gson = Gson()
    const val SEED_TS = 1765000000000L

    fun load(context: Context): WikiSeedBundle? = runCatching {
        context.assets.open("wiki/items.json").bufferedReader(Charsets.UTF_8).use { reader ->
            gson.fromJson(reader, WikiSeedBundle::class.java)
        }
    }.getOrNull()
}