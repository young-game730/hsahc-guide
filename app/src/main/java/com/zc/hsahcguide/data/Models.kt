package com.zc.hsahcguide.data

data class GuideRevision(val form: GuideForm = GuideForm(), val updatedAt: Long = 0)

data class GuideFolder(
    val id: String = "",
    val name: String = "",
    val parentId: String? = null,
    val sort: Int = 0,
    val color: String = "",
    val createdAt: Long = 0
)

data class Guide(
    val id: String = "",
    val title: String = "",
    val summary: String = "",
    val body: String = "",
    val author: String = "",
    val source: String = "",
    val gameVersion: String = "",
    val category: String = "",
    val tags: List<String> = emptyList(),
    val coverImageId: String? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val favorite: Boolean = false,
    val readRatio: Float = 0f,
    val readAt: Long = 0,
    val draft: Boolean = false,
    val origin: String = "user",
    val folderId: String? = null,
    val featured: Boolean = false
)

data class GuideMaterial(
    val id: Long = 0,
    val guideId: String = "",
    val name: String = "",
    val qty: Int? = null,
    val note: String = "",
    val checked: Boolean = false,
    val pos: Int = 0
)

data class GuideImage(
    val id: String = "",
    val mime: String = "image/webp",
    val width: Int = 0,
    val height: Int = 0,
    val bytes: Long = 0,
    val createdAt: Long = 0
)

data class GuideVideo(
    val id: String = "",
    val guideId: String = "",
    val file: String = "",
    val mime: String = "video/mp4",
    val title: String = "",
    val bytes: Long = 0,
    val createdAt: Long = 0
)

data class GlossaryTerm(
    val id: String = "",
    val term: String = "",
    val aliases: List<String> = emptyList(),
    val body: String = "",
    val category: String = ""
)

data class GuideForm(
    val id: String? = null,
    val title: String = "",
    val summary: String = "",
    val body: String = "",
    val author: String = "",
    val source: String = "",
    val gameVersion: String = "",
    val category: String = "未分类",
    val tags: List<String> = emptyList(),
    val coverImageId: String? = null,
    val materials: List<GuideMaterial> = emptyList(),
    val origin: String = "user",
    val createdAt: Long = 0,
    val folderId: String? = null,
    val featured: Boolean = false
)

data class ItemSeries(
    val id: String = "",
    val name: String = "",
    val note: String = "",
    val group: String = "",
    val sort: Int = 0,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

data class ItemEntry(
    val id: String = "",
    val name: String = "",
    val aliases: List<String> = emptyList(),
    val seriesId: String? = null,
    val level: String = "",
    val category: String = "物品",
    val summary: String = "",
    val body: String = "",
    val iconImageId: String? = null,
    val tags: List<String> = emptyList(),
    val favorite: Boolean = false,
    val origin: String = "user",
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val source: String = "",
    val gameVersion: String = "",
    val recordedOn: String = "",
    val needsReview: Boolean = false
)

data class ItemForm(
    val id: String? = null,
    val name: String = "",
    val aliases: List<String> = emptyList(),
    val seriesId: String? = null,
    val level: String = "",
    val category: String = "物品",
    val summary: String = "",
    val body: String = "",
    val iconImageId: String? = null,
    val tags: List<String> = emptyList(),
    val favorite: Boolean = false,
    val origin: String = "user",
    val createdAt: Long = 0,
    val source: String = "",
    val gameVersion: String = "",
    val recordedOn: String = "",
    val needsReview: Boolean = false
)

data class TableDef(
    val id: String = "",
    val name: String = "",
    val category: String = "",
    val description: String = "",
    val columns: List<String> = listOf("列 1", "列 2"),
    val rows: List<List<String>> = emptyList(),
    val favorite: Boolean = false,
    val origin: String = "user",
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val source: String = "",
    val gameVersion: String = "",
    val recordedOn: String = "",
    val unit: String = ""
)

data class TableForm(
    val id: String? = null,
    val name: String = "",
    val category: String = "",
    val description: String = "",
    val columns: List<String> = listOf("列 1", "列 2"),
    val rows: List<List<String>> = emptyList(),
    val favorite: Boolean = false,
    val origin: String = "user",
    val createdAt: Long = 0,
    val source: String = "",
    val gameVersion: String = "",
    val recordedOn: String = "",
    val unit: String = ""
)

data class SeedBundle(
    val schema: Int = 0,
    val guides: List<SeedGuide> = emptyList()
)

data class SeedGuide(
    val id: String = "",
    val title: String = "",
    val summary: String = "",
    val body: String = "",
    val author: String = "",
    val source: String = "",
    val gameVersion: String = "",
    val category: String = "",
    val tags: List<String> = emptyList(),
    val coverImageId: String? = null,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val favorite: Boolean = false,
    val readRatio: Float = 0f,
    val readAt: Long = 0,
    val draft: Boolean = false,
    val origin: String = "seed",
    val materials: List<GuideMaterial> = emptyList(),
    val folderId: String? = null,
    val featured: Boolean = false
) {
    fun toGuide(): Guide = Guide(
        id = id, title = title, summary = summary, body = body, author = author,
        source = source, gameVersion = gameVersion, category = category, tags = tags,
        coverImageId = coverImageId, createdAt = createdAt, updatedAt = updatedAt,
        favorite = favorite, readRatio = readRatio, readAt = readAt, draft = draft,
        origin = origin, folderId = folderId, featured = featured
    )
}

data class FoldersFile(val schema: Int = 1, val folders: List<GuideFolder> = emptyList())

data class GlossaryBundle(val terms: List<GlossaryTerm> = emptyList())

data class GuideHit(val guide: Guide, val score: Int, val snippet: String)

data class TermHit(val term: GlossaryTerm, val score: Int, val snippet: String)

data class ItemHit(val item: ItemEntry, val score: Int, val snippet: String)

data class TableHit(val table: TableDef, val score: Int, val snippet: String)

data class SeriesHit(val series: ItemSeries, val score: Int, val snippet: String)

data class SearchResults(
    val query: String = "",
    val guides: List<GuideHit> = emptyList(),
    val terms: List<TermHit> = emptyList(),
    val items: List<ItemHit> = emptyList(),
    val tables: List<TableHit> = emptyList(),
    val series: List<SeriesHit> = emptyList()
) {
    val total: Int get() = guides.size + terms.size + items.size + tables.size + series.size
}

data class BackupCounts(
    val guides: Int = 0,
    val images: Int = 0,
    val terms: Int = 0,
    val folders: Int = 0,
    val items: Int = 0,
    val series: Int = 0,
    val tables: Int = 0,
    val videos: Int = 0
) {
    fun summary(): String =
        "$guides 篇攻略、$items 条图鉴、$tables 张表、$images 张图片、$videos 个视频"
}

data class BackupManifest(
    val schema: Int = 3,
    val app: String = "幻兽攻略",
    val version: String = "1.1.1",
    val exportedAt: Long = 0,
    val counts: BackupCounts = BackupCounts()
)

data class BackupGuide(
    val guide: Guide = Guide(),
    val materials: List<GuideMaterial> = emptyList(),
    val videos: List<GuideVideo> = emptyList()
)

data class BackupItem(
    val item: ItemEntry = ItemEntry()
)

data class ItemsFile(
    val schema: Int = 1,
    val series: List<ItemSeries> = emptyList(),
    val items: List<BackupItem> = emptyList()
)

data class TablesFile(val schema: Int = 1, val tables: List<TableDef> = emptyList())

data class SettingsFile(
    val schema: Int = 1,
    val themeMode: String = "system",
    val readingFont: Float = 16f,
    val backgroundImageId: String? = null,
    val backgroundDim: Int = 45,
    val iconAlias: String = "",
    val watermarkOn: Boolean = true,
    val watermarkText: String = "幻兽攻略"
)

data class UserStateFile(
    val checks: Map<String, Map<String, Boolean>> = emptyMap()
)

data class ImportResult(
    val inserted: Int = 0,
    val updated: Int = 0,
    val skipped: Int = 0,
    val images: Int = 0,
    val terms: Int = 0,
    val items: Int = 0,
    val tables: Int = 0,
    val folders: Int = 0,
    val videos: Int = 0
) {
    fun summary(): String =
        "新增 $inserted 篇、更新 $updated 篇、跳过 $skipped 篇；图鉴 $items 条，数据表 $tables 张，文件夹 $folders 个，图片 $images 张，视频 $videos 个，术语 $terms 条"
}

data class GuidesFile(
    val schema: Int = 3,
    val guides: List<BackupGuide> = emptyList(),
    val revisions: List<GuideRevision> = emptyList()
)

/** 攻略正文里抽出的链接，用于反查“相关攻略”。 */
data class LinkRef(val type: String, val id: String, val label: String)

data class ImageRef(val guideId: String, val image: GuideImage)

/** 分享长图的渲染目标。 */
enum class ShareTarget { GUIDE, ITEM, SERIES, TABLE }

enum class ShareStyle(val label: String) {
    QINGCI("青瓷"),
    NIGHT("夜幕"),
    PARCHMENT("羊皮纸")
}

enum class ShareFormat(val label: String, val mime: String, val ext: String) {
    PNG("PNG", "image/png", "png"),
    JPG("JPG", "image/jpeg", "jpg")
}

data class ShareRequest(
    val target: ShareTarget,
    val id: String,
    val style: ShareStyle = ShareStyle.QINGCI,
    val format: ShareFormat = ShareFormat.PNG,
    val watermark: Boolean = true,
    val watermarkText: String = "幻兽攻略",
    val wholeSeries: Boolean = false
)