package com.zc.hsahcguide.data

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import com.zc.hsahcguide.content.MarkdownLite
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipFile

internal const val MB = 1024L * 1024
internal const val MAX_TOTAL = 1536 * MB
internal const val MAX_ENTRIES = 5000
private val imageName = Regex("[a-f0-9]{64}\\.(webp|jpg)")
private val videoName = Regex("[A-Za-z0-9_-]{1,180}\\.(mp4|webm|3gp|mov)")
private val jsonNames = setOf("manifest.json", "guides.json", "folders.json", "items.json",
    "tables.json", "glossary.json", "user_state.json", "settings.json")

internal data class ReadingState(val ratio: Float = 0f, val at: Long = 0)

// 旧包只有 checks，收藏、阅读和材料勾选直接在内容里。
internal data class BackupState(
    val checks: Map<String, Map<String, Boolean>> = emptyMap(),
    val favoriteGuides: Set<String> = emptySet(),
    val favoriteItems: Set<String> = emptySet(),
    val favoriteTables: Set<String> = emptySet(),
    val reading: Map<String, ReadingState> = emptyMap(),
    val checkedMaterials: Map<String, List<Int>> = emptyMap(),
    val drafts: List<BackupGuide> = emptyList()
)

internal data class BackupData(
    val guides: List<BackupGuide>,
    val revisions: List<GuideRevision>,
    val folders: List<GuideFolder>,
    val series: List<ItemSeries>,
    val items: List<ItemEntry>,
    val tables: List<TableDef>,
    val terms: List<GlossaryTerm>,
    val state: BackupState,
    val settings: SettingsFile?
) {
    val videos = guides.flatMap { it.videos }
    val imageIds = buildSet {
        guides.forEach { addAll(it.guide.imageIds()) }
        revisions.forEach {
            addAll(MarkdownLite.extractImageIds(it.form.body))
            it.form.coverImageId?.let(::add)
        }
        items.forEach {
            addAll(MarkdownLite.extractImageIds(it.body))
            it.iconImageId?.let(::add)
        }
        settings?.backgroundImageId?.let(::add)
    }
    val counts = BackupCounts(guides.size, imageIds.size, terms.size, folders.size,
        items.size, series.size, tables.size, videos.size)

    fun validate() {
        fun ids(label: String, values: List<String>): Set<String> {
            val unique = values.toSet()
            require(unique.size == values.size && unique.all { it.isNotBlank() && '\u0000' !in it }) {
                "$label ID 为空或重复"
            }
            return unique
        }
        val guideIds = ids("攻略", guides.map { it.guide.id })
        val itemIds = ids("词条", items.map { it.id })
        val tableIds = ids("数据表", tables.map { it.id })
        val seriesIds = ids("系列", series.map { it.id })
        ids("文件夹", folders.map { it.id })
        ids("术语", terms.map { it.id })
        ids("视频", videos.map { it.id })
        ids("视频文件", videos.map { it.file })
        ids("修订", revisions.map { it.form.id.orEmpty() })
        require(folders.all { it.name.isNotBlank() } && terms.all { it.term.isNotBlank() } &&
            series.all { it.name.isNotBlank() } && items.all { it.name.isNotBlank() } &&
            tables.all { it.name.isNotBlank() }) { "备份存在空名称" }
        val parents = folders.associate { it.id to it.parentId }
        val visited = hashSetOf<String>()
        for (folder in folders) {
            val path = hashSetOf<String>()
            var id: String? = folder.id
            while (id != null && id !in visited) {
                require(id in parents && path.add(id)) { "文件夹上级缺失或循环引用" }
                id = parents[id]
            }
            visited.addAll(path)
        }
        require(items.all { it.seriesId == null || it.seriesId in seriesIds }) { "词条引用的系列不存在" }
        require(tables.all { t -> t.columns.isNotEmpty() && t.rows.all { it.size == t.columns.size } }) {
            "数据表列数与行内容不符"
        }
        require(imageIds.all { it.length == 64 && imageName.matches("$it.webp") }) { "图片 ID 无效" }
        val byId = guides.associateBy { it.guide.id }
        fun checkBody(id: String, folder: String?, body: String) {
            require(folder == null || folder in parents) { "攻略 $id 的文件夹不存在" }
            val available = byId.getValue(id).videos.map { it.id }.toSet()
            require(available.containsAll(MarkdownLite.extractVideoIds(body))) { "攻略 $id 缺少视频记录" }
        }
        for (entry in guides) {
            val g = entry.guide
            checkBody(g.id, g.folderId, g.body)
            require(g.readRatio in 0f..1f && g.readAt >= 0) { "阅读进度无效" }
            require(entry.materials.all { it.guideId.isEmpty() || it.guideId == g.id }) { "材料所属攻略不符" }
            require(entry.videos.all { it.guideId == g.id && videoName.matches(it.file) &&
                it.mime.startsWith("video/") && it.bytes in 1..600 * MB }) { "攻略 ${g.id} 的视频信息无效" }
        }
        revisions.forEach {
            val id = requireNotNull(it.form.id)
            require(byId[id]?.guide?.draft == false) { "修订缺少对应正式稿：$id" }
            checkBody(id, it.form.folderId, it.form.body)
        }
        require(guideIds.containsAll(state.checks.keys) && guideIds.containsAll(state.favoriteGuides) &&
            itemIds.containsAll(state.favoriteItems) && tableIds.containsAll(state.favoriteTables) &&
            state.reading.all { (id, r) -> id in guideIds && r.ratio in 0f..1f && r.at >= 0 } &&
            state.checkedMaterials.all { (id, indexes) -> id in guideIds &&
                indexes.all { it in byId.getValue(id).materials.indices } }) { "个人状态与资料不匹配" }
        settings?.let {
            require(it.schema == 1 && it.themeMode in setOf("system", "light", "dark") &&
                it.readingFont in 14f..22f && it.backgroundDim in 0..80) { "外观设置格式不支持" }
        }
    }
}

internal fun Guide.imageIds() = (MarkdownLite.extractImageIds(body) + listOfNotNull(coverImageId)).distinct()

internal fun File.sha256(): String {
    val digest = MessageDigest.getInstance("SHA-256")
    inputStream().use { input ->
        val buf = ByteArray(16384)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            digest.update(buf, 0, n)
        }
    }
    return digest.digest().joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
}

internal fun validateImage(file: File, id: String): GuideImage {
    require(file.isFile && file.length() in 1..40 * MB && file.sha256() == id) { "图片缺失或校验失败：$id" }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    val mime = if (file.extension == "jpg") "image/jpeg" else "image/webp"
    require(bounds.outMimeType == mime && bounds.outWidth > 0 && bounds.outHeight > 0 &&
        bounds.outWidth.toLong() * bounds.outHeight <= 80_000_000L) { "图片格式或尺寸无效：$id" }
    return GuideImage(id, mime, bounds.outWidth, bounds.outHeight, file.length(), System.currentTimeMillis())
}

internal fun validateVideo(file: File, video: GuideVideo) {
    require(file.isFile && file.length() == video.bytes) { "视频缺失或大小不符：${video.file}" }
    val reader = MediaMetadataRetriever()
    try {
        reader.setDataSource(file.path)
        require(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes")
    } catch (e: RuntimeException) {
        throw IllegalArgumentException("视频损坏或本机不支持：${video.file}", e)
    } finally {
        reader.release()
    }
}

internal class StagedBackup private constructor(val root: File) : java.io.Closeable {
    private val gson = Gson()
    lateinit var manifest: BackupManifest
        private set
    lateinit var data: BackupData
        private set
    val images = mutableMapOf<String, Pair<GuideImage, File>>()
    val videoHashes = mutableMapOf<String, String>()
    fun videoFile(video: GuideVideo) = File(root, "videos/${video.file}")
    override fun close() { root.deleteRecursively() }

    companion object {
        fun open(context: Context, uri: Uri): StagedBackup {
            val stage = StagedBackup(Files.createTempDirectory(context.cacheDir.toPath(), "restore-").toFile())
            try {
                val archive = File(stage.root, "source.zip")
                val input = context.contentResolver.openInputStream(uri) ?: error("无法读取所选文件")
                input.use { src -> archive.outputStream().use { src.copyLimited(it, MAX_TOTAL + 16 * MB) } }
                // ZipFile 要求存在中央目录，拒绝仅能读出前若干条目的截断包。
                ZipFile(archive).use { stage.unpack(it) }
                archive.delete()
                stage.inspect()
                return stage
            } catch (e: Throwable) {
                stage.close()
                throw e
            }
        }
    }

    private fun unpack(zip: ZipFile) {
        require(zip.size() in 1..MAX_ENTRIES) { "ZIP 为空或条目过多" }
        val names = hashSetOf<String>()
        var remaining = MAX_TOTAL
        var jsonRemaining = 32 * MB
        for (entry in zip.entries()) {
            val name = entry.name
            require(names.add(name)) { "ZIP 条目重复：$name" }
            if (name == "images/" || name == "videos/") {
                require(entry.size == 0L) { "目录格式无效" }
                continue
            }
            val limit = when {
                name in jsonNames -> minOf(16 * MB, jsonRemaining)
                name.startsWith("images/") && imageName.matches(name.removePrefix("images/")) -> 40 * MB
                name.startsWith("videos/") && videoName.matches(name.removePrefix("videos/")) -> 600 * MB
                else -> error("不支持的 ZIP 路径：${name.take(100)}")
            }
            require(entry.size in 1..minOf(limit, remaining)) { "条目为空或备份过大：$name" }
            require(root.usableSpace > entry.size + 4 * MB) { "本机空间不足，请清理后重试" }
            val file = File(root, name)
            file.parentFile?.mkdirs()
            val crc = CRC32()
            zip.getInputStream(entry).use { src ->
                file.outputStream().use { src.copyLimited(it, entry.size, crc) }
            }
            require(file.length() == entry.size && crc.value == entry.crc) { "ZIP 数据损坏：$name" }
            remaining -= entry.size
            if (name in jsonNames) jsonRemaining -= entry.size
        }
    }

    private fun inspect() {
        val header = json("manifest.json", "app", "schema", "counts")
        require(header["schema"].asJsonPrimitive.isNumber && header["schema"].asString in listOf("1", "2", "3")) {
            "不支持的备份格式版本，请使用对应版本的幻兽攻略"
        }
        manifest = gson.fromJson(header, BackupManifest::class.java)
        require(manifest.app.startsWith("幻兽攻略")) { "不是幻兽攻略的备份" }
        val schema = manifest.schema
        if (schema >= 2) require(jsonNames.all { File(root, it).isFile }) { "全量备份文件不完整" }
        val guideJson = json("guides.json", "guides")
        val guideSchema = guideJson["schema"]?.asInt ?: 1
        require(guideSchema in 1..schema) { "不支持的攻略格式" }
        if (schema >= 2) {
            require(header.has("version") && header.has("exportedAt") && manifest.exportedAt > 0 &&
                manifest.version.isNotBlank()) { "备份版本或导出时间缺失" }
            val counts = header.getAsJsonObject("counts")
            require(listOf("guides", "folders", "items", "series", "tables", "terms", "images", "videos")
                .all { counts.has(it) }) { "备份清单不完整" }
        }
        if (schema == 3) require(guideJson.has("revisions")) { "备份缺少修订列表" }
        val guides = gson.fromJson(guideJson, GuidesFile::class.java)
        val folders = optional("folders.json", FoldersFile::class.java, "folders") ?: FoldersFile()
        val items = optional("items.json", ItemsFile::class.java, "series", "items") ?: ItemsFile()
        val tables = optional("tables.json", TablesFile::class.java, "tables") ?: TablesFile()
        val glossary = optional("glossary.json", GlossaryBundle::class.java, "terms") ?: GlossaryBundle()
        val state = optional("user_state.json", BackupState::class.java, "checks") ?: BackupState()
        val settings = optional("settings.json", SettingsFile::class.java)
        require(folders.schema == 1 && items.schema == 1 && tables.schema == 1 &&
            state.drafts.all { it.guide.draft }) { "不支持的资料格式" }
        val restored = (guides.guides + state.drafts).map { entry ->
            val g = entry.guide
            val reading = state.reading[g.id]
            val checked = state.checkedMaterials[g.id].orEmpty().toSet()
            entry.copy(guide = g.copy(favorite = g.favorite || g.id in state.favoriteGuides,
                readAt = reading?.at ?: g.readAt, readRatio = reading?.ratio ?: g.readRatio),
                materials = entry.materials.mapIndexed { index, m -> m.copy(checked = m.checked || index in checked) })
        }
        val revisions = guides.revisions.orEmpty().map { revision ->
            val form = revision.form
            revision.copy(form = form.copy(
                source = form.source.orEmpty(), gameVersion = form.gameVersion.orEmpty(),
                author = form.author.orEmpty(), summary = form.summary.orEmpty(), body = form.body.orEmpty()
            ))
        }
        val normalizedItems = items.items.map { wrapped ->
            val item = wrapped.item
            wrapped.copy(item = item.copy(
                source = item.source.orEmpty(), gameVersion = item.gameVersion.orEmpty(), recordedOn = item.recordedOn.orEmpty()
            ))
        }
        val normalizedTables = tables.tables.map { table ->
            table.copy(source = table.source.orEmpty(), gameVersion = table.gameVersion.orEmpty(),
                recordedOn = table.recordedOn.orEmpty(), unit = table.unit.orEmpty())
        }
        data = BackupData(restored, revisions, folders.folders, items.series,
            normalizedItems.map { it.item.copy(favorite = it.item.favorite || it.item.id in state.favoriteItems) },
            normalizedTables.map { it.copy(favorite = it.favorite || it.id in state.favoriteTables) },
            glossary.terms, state, settings)
        data.validate()
        require(manifest.counts == data.counts) { "清单数量与实际资料或媒体引用不符" }
        val files = File(root, "images").listFiles().orEmpty()
        require(files.size == data.imageIds.size && files.map { it.nameWithoutExtension }.toSet() == data.imageIds) {
            "图片缺失、重复或未被引用"
        }
        files.forEach { file ->
            val id = file.nameWithoutExtension
            images[id] = validateImage(file, id) to file
        }
        require(File(root, "videos").listFiles().orEmpty().size == data.videos.size) { "视频文件数量不符" }
        data.videos.forEach { video ->
            val file = videoFile(video)
            validateVideo(file, video)
            videoHashes[video.id] = file.sha256()
        }
    }

    private fun <T> optional(name: String, type: Class<T>, vararg keys: String): T? =
        if (File(root, name).isFile) gson.fromJson(json(name, *keys), type) else null

    private fun json(name: String, vararg keys: String): JsonObject {
        val file = File(root, name)
        require(file.isFile) { "缺少 $name" }
        try {
            // Gson.fromJson 默认宽松，会接受重复键、注释，或给缺失的 schema 填入当前版本。
            file.bufferedReader().use { reader ->
                val input = JsonReader(reader)
                input.checkValue(0)
                require(input.peek() == JsonToken.END_DOCUMENT)
            }
            val obj = file.bufferedReader().use { gson.fromJson(it, JsonObject::class.java) }
            require(keys.all { obj.has(it) })
            fun JsonObject.requireText(key: String) {
                require(has(key) && get(key).asJsonPrimitive.isString)
            }
            fun JsonObject.checkEntries(key: String, check: (JsonObject) -> Unit) {
                if (has(key)) get(key).asJsonArray.forEach { check(it.asJsonObject) }
            }
            fun checkGuide(guide: JsonObject) {
                guide.requireText("id")
                guide.requireText("title")
                guide.requireText("body")
            }
            when (name) {
                "guides.json", "user_state.json" -> {
                    obj.checkEntries("guides") { checkGuide(it.getAsJsonObject("guide")) }
                    obj.checkEntries("drafts") { checkGuide(it.getAsJsonObject("guide")) }
                    obj.checkEntries("revisions") { checkGuide(it.getAsJsonObject("form")) }
                }
                "items.json" -> obj.checkEntries("items") {
                    val item = it.getAsJsonObject("item")
                    item.requireText("id")
                    item.requireText("name")
                    item.requireText("body")
                }
                "tables.json" -> obj.checkEntries("tables") {
                    it.requireText("id")
                    it.requireText("name")
                    require(it["columns"].isJsonArray && it["rows"].isJsonArray)
                }
            }
            return obj
        } catch (e: Exception) {
            throw IllegalArgumentException("$name 格式错误或缺少必要字段", e)
        }
    }
}

private fun JsonReader.checkValue(depth: Int) {
    require(depth < 32)
    when (peek()) {
        JsonToken.BEGIN_OBJECT -> {
            beginObject()
            val keys = hashSetOf<String>()
            while (hasNext()) {
                val key = nextName()
                require(keys.add(key))
                if (peek() == JsonToken.NULL && key in setOf("folderId", "parentId", "seriesId", "qty", "coverImageId", "iconImageId", "backgroundImageId")) nextNull()
                else checkValue(depth + 1)
            }
            endObject()
        }
        JsonToken.BEGIN_ARRAY -> {
            beginArray()
            while (hasNext()) checkValue(depth + 1)
            endArray()
        }
        JsonToken.STRING, JsonToken.NUMBER, JsonToken.BOOLEAN -> skipValue()
        else -> error("无效数据")
    }
}

private fun InputStream.copyLimited(out: OutputStream, limit: Long, crc: CRC32? = null) {
    val buffer = ByteArray(32 * 1024)
    var total = 0L
    while (true) {
        val n = read(buffer)
        if (n < 0) break
        total += n
        require(total <= limit) { "ZIP 数据超过大小限制" }
        crc?.update(buffer, 0, n)
        out.write(buffer, 0, n)
    }
}
