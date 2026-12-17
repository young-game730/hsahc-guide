package com.zc.hsahcguide.data

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.zc.hsahcguide.content.MarkdownLite
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** 只在确认后把已校验的私有暂存区交给 VM，避免二次打开可变的 SAF 文档。 */
internal class BackupPreview(
    internal val archive: StagedBackup,
    internal val plan: RestorePlan
) : Closeable {
    val manifest get() = archive.manifest
    val hasSettings get() = archive.data.settings != null
    val drafts = archive.data.guides.count { it.guide.draft }
    val revisions = archive.data.revisions.size
    val result get() = plan.result
    val restoredRevisions get() = plan.revisions.size
    val restoredSeries get() = plan.series.size
    val stateUpdates get() = plan.stateUpdates
    internal var restoreSettings = false
    private var transferred = false

    fun confirm(settings: Boolean): Uri {
        check(!transferred)
        restoreSettings = settings
        val ticket = Uri.parse("guide-restore:${UUID.randomUUID()}")
        pending[ticket] = this
        transferred = true
        return ticket
    }

    override fun close() { if (!transferred) archive.close() }

    companion object {
        private val pending = ConcurrentHashMap<Uri, BackupPreview>()
        fun take(ticket: Uri) = pending.remove(ticket) ?: error("预览已失效，请重新选择备份")
    }
}

internal data class RestorePlan(
    val guides: List<BackupGuide>,
    val checks: Map<String, Map<String, Boolean>>,
    val revisions: List<GuideRevision>,
    val folders: List<GuideFolder>,
    val series: List<ItemSeries>,
    val items: List<ItemEntry>,
    val tables: List<TableDef>,
    val terms: List<GlossaryTerm>,
    val images: List<GuideImage>,
    val videos: List<GuideVideo>,
    val files: Map<File, File>,
    val stateUpdates: Int,
    val result: ImportResult
)

class BackupManager(
    private val context: Context,
    private val db: DemoDb,
    private val imageStore: ImageStore,
    private val videoStore: VideoStore,
    private val prefs: Prefs
) {
    private val gson = Gson()

    companion object {
        internal fun preview(context: Context, uri: Uri): BackupPreview {
            val app = context.applicationContext
            val archive = StagedBackup.open(app, uri)
            try {
                return DemoDb(app).use { db ->
                    val manager = BackupManager(app, db, ImageStore(app, db), VideoStore(app), Prefs(app))
                    BackupPreview(archive, manager.plan(archive))
                }
            } catch (e: Throwable) {
                archive.close()
                throw e
            }
        }
    }

    private fun snapshot(): BackupData {
        val materials = db.allMaterials()
        val videos = db.allVideos()
        val guides = db.guides().map { BackupGuide(it, materials[it.id].orEmpty(), videos[it.id].orEmpty()) }
        val items = db.items()
        val tables = db.tables()
        val state = BackupState(
            checks = db.allChecks(),
            favoriteGuides = guides.filter { it.guide.favorite }.map { it.guide.id }.toSet(),
            favoriteItems = items.filter { it.favorite }.map { it.id }.toSet(),
            favoriteTables = tables.filter { it.favorite }.map { it.id }.toSet(),
            reading = guides.map { it.guide }.filter { it.readAt > 0 || it.readRatio > 0f }
                .associate { it.id to ReadingState(it.readRatio, it.readAt) },
            checkedMaterials = materials.mapValues { (_, list) -> list.indices.filter { list[it].checked } }
                .filterValues { it.isNotEmpty() },
            drafts = guides.filter { it.guide.draft }
        )
        return BackupData(guides, db.listRevisions(), db.folders(), db.series(), items, tables,
            db.glossary(), state, prefs.toSettingsFile())
    }

    fun export(uri: Uri): BackupCounts {
        val data = transaction { snapshot() }
        data.validate()
        val counts = data.counts
        require(8 + counts.images + counts.videos <= MAX_ENTRIES) { "媒体条目过多，无法生成可恢复的备份" }
        val images = data.imageIds.map { id ->
            val file = imageStore.fileFor(id) ?: error("本机图片缺失：$id")
            validateImage(file, id)
            file
        }
        val videos = data.videos.map { video ->
            val file = videoStore.fileFor(video.file) ?: error("本机视频缺失：${video.file}")
            validateVideo(file, video)
            file
        }
        val published = data.guides.filterNot { it.guide.draft }.map { entry ->
            entry.copy(guide = entry.guide.copy(favorite = false, readAt = 0, readRatio = 0f),
                materials = entry.materials.map { it.copy(checked = false) })
        }
        val documents = linkedMapOf(
            "manifest.json" to BackupManifest(exportedAt = System.currentTimeMillis(), counts = counts),
            "guides.json" to GuidesFile(guides = published, revisions = data.revisions),
            "folders.json" to FoldersFile(folders = data.folders),
            "glossary.json" to GlossaryBundle(terms = data.terms),
            "items.json" to ItemsFile(series = data.series, items = data.items.map { BackupItem(it.copy(favorite = false)) }),
            "tables.json" to TablesFile(tables = data.tables.map { it.copy(favorite = false) }),
            "user_state.json" to data.state,
            "settings.json" to requireNotNull(data.settings)
        ).mapValues { gson.toJson(it.value).toByteArray(Charsets.UTF_8) }
        val jsonSize = documents.values.sumOf { it.size.toLong() }
        require(documents.values.all { it.size <= 16 * MB } && jsonSize <= 32 * MB &&
            jsonSize + images.sumOf { it.length() } + videos.sumOf { it.length() } <= MAX_TOTAL) {
            "资料超过可恢复的 ZIP 大小限制"
        }
        val output = context.contentResolver.openOutputStream(uri, "wt") ?: error("无法写入备份文件")
        ZipOutputStream(output.buffered()).use { zip ->
            documents.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            fun media(dir: String, file: File) {
                zip.putNextEntry(ZipEntry("$dir/${file.name}"))
                val length = file.length()
                check(file.inputStream().use { it.copyTo(zip) } == length) { "备份期间媒体发生变化，请重试" }
                zip.closeEntry()
            }
            images.forEach { media("images", it) }
            videos.forEach { media("videos", it) }
        }
        return counts
    }

    fun import(uri: Uri): ImportResult {
        val preview = if (uri.scheme == "guide-restore") BackupPreview.take(uri) else null
        val archive = preview?.archive ?: StagedBackup.open(context, uri)
        return archive.use {
            val created = mutableListOf<File>()
            val result = try {
                transaction {
                    val changes = plan(archive)
                    check(preview == null || changes == preview.plan) { "本机资料已变化，请重新预览" }
                    check(context.filesDir.usableSpace > 4 * MB) { "本机剩余空间不足，请清理后重试" }
                    write(changes)
                    // 不覆盖任何已有文件；数据库提交前才发布已校验的完整文件。
                    changes.files.forEach { (src, dest) ->
                        dest.parentFile?.mkdirs()
                        Files.move(src.toPath(), dest.toPath())
                        created.add(dest)
                    }
                    changes.result
                }
            } catch (e: Throwable) {
                created.asReversed().forEach { it.delete() }
                throw e
            }
            // SharedPreferences 不属于 SQLite 事务，不在提交前改动，也不切换启动器组件。
            if (preview?.restoreSettings != false) archive.data.settings?.let {
                prefs.applySettings(it.copy(iconAlias = ""))
            }
            result
        }
    }

    private inline fun <T> transaction(block: () -> T): T {
        val sql = db.writableDatabase
        sql.beginTransaction()
        try {
            val value = block()
            sql.setTransactionSuccessful()
            return value
        } finally {
            sql.endTransaction()
        }
    }

    private fun plan(archive: StagedBackup): RestorePlan {
        val data = archive.data
        val old = snapshot()
        val localGuides = old.guides.associateBy { it.guide.id }
        val localRevisions = old.revisions.associateBy { it.form.id }
        val guides = mutableListOf<BackupGuide>()
        val checks = mutableMapOf<String, Map<String, Boolean>>()
        val accepted = hashSetOf<String>()
        var inserted = 0
        var updated = 0
        var stateUpdates = 0
        for (entry in data.guides) {
            val remote = entry.guide
            val id = remote.id
            val local = localGuides[id]
            val g = local?.guide
            // 草稿与正式稿不能相互替换。已有待提交修改时保留其本机底稿。
            val apply = g == null || (remote.draft == g.draft && remote.updatedAt > g.updatedAt && id !in localRevisions)
            if (apply) {
                accepted.add(id)
                if (g == null) inserted++ else updated++
            }
            if (g != null && g.draft != remote.draft) continue
            val base = if (apply) entry else requireNotNull(local)
            val progress = if (g != null && g.readAt >= remote.readAt) g else remote
            val merged = base.guide.copy(favorite = remote.favorite || g?.favorite == true,
                readAt = progress.readAt, readRatio = progress.readRatio)
            val other = if (apply) local?.materials.orEmpty() else entry.materials
            val materials = mergeMaterials(base.materials, other, preferOther = apply)
            val localChecks = old.state.checks[id].orEmpty()
            val mergedChecks = data.state.checks[id].orEmpty() + localChecks
            if (mergedChecks != localChecks) checks[id] = mergedChecks
            val changed = apply || merged != g || materials != local?.materials
            if (changed) guides.add(base.copy(guide = merged, materials = materials))
            if (!apply && (changed || id in checks)) stateUpdates++
        }
        val revisions = data.revisions.filter { revision ->
            val id = requireNotNull(revision.form.id)
            id !in localRevisions && (id in accepted || localGuides[id]?.guide?.draft == false)
        }
        val folderIds = old.folders.map { it.id }.toSet()
        val termIds = old.terms.map { it.id }.toSet()
        val folders = data.folders.filterNot { it.id in folderIds }
        val terms = data.terms.filterNot { it.id in termIds }
        val localSeries = old.series.associateBy { it.id }
        val series = data.series.filter { it.updatedAt > (localSeries[it.id]?.updatedAt ?: Long.MIN_VALUE) }
        val legacy = archive.manifest.schema < 3
        val localItems = old.items.associateBy { it.id }
        val items = data.items.mapNotNull { incoming ->
            val local = localItems[incoming.id] ?: return@mapNotNull incoming
            if (incoming.updatedAt <= local.updatedAt) {
                if (incoming.favorite && !local.favorite) local.copy(favorite = true) else null
            } else {
                val item = incoming.copy(favorite = local.favorite || incoming.favorite)
                if (!legacy) item else item.copy(source = local.source, recordedOn = local.recordedOn,
                    gameVersion = local.gameVersion, needsReview = local.needsReview)
            }
        }
        val localTables = old.tables.associateBy { it.id }
        val tables = data.tables.mapNotNull { incoming ->
            val local = localTables[incoming.id] ?: return@mapNotNull incoming
            if (incoming.updatedAt <= local.updatedAt) {
                if (incoming.favorite && !local.favorite) local.copy(favorite = true) else null
            } else {
                val table = incoming.copy(favorite = local.favorite || incoming.favorite)
                if (!legacy) table else table.copy(source = local.source, recordedOn = local.recordedOn,
                    gameVersion = local.gameVersion, unit = local.unit)
            }
        }

        val files = linkedMapOf<File, File>()
        val existingImages = db.images().map { it.id }.toSet()
        val images = mutableListOf<GuideImage>()
        for ((id, pair) in archive.images) {
            val (meta, src) = pair
            val dest = imageStore.fileFor(id)
            if (dest == null) files[src] = File(context.filesDir, "images/${src.name}")
            else require(dest.length() == meta.bytes && dest.sha256() == id) { "本机存在内容不符的同名图片：$id" }
            if (id !in existingImages || dest == null) images.add(meta)
        }
        val localVideos = old.videos.associateBy { it.id }
        val owners = old.videos.associateBy { it.file }
        val revisionIds = revisions.map { it.form.id }.toSet()
        val videos = mutableListOf<GuideVideo>()
        for (video in data.videos) {
            val local = localVideos[video.id]
            if (video.guideId !in accepted && video.guideId !in revisionIds && local == null) continue
            require((local == null || local.file == video.file && local.guideId == video.guideId) &&
                (owners[video.file]?.id ?: video.id) == video.id) { "视频 ID 或文件名冲突：${video.file}" }
            val dest = videoStore.fileFor(video.file)
            if (dest == null) files[archive.videoFile(video)] = File(context.filesDir, "videos/${video.file}")
            else require(dest.length() == video.bytes && dest.sha256() == archive.videoHashes[video.id]) {
                "本机存在内容不符的同名视频：${video.file}"
            }
            if (local == null || dest == null) videos.add(video)
        }
        return RestorePlan(guides, checks, revisions, folders, series, items, tables, terms, images, videos,
            files, stateUpdates, ImportResult(inserted, updated, data.guides.size - inserted - updated,
                images.size, terms.size, items.size, tables.size, folders.size, videos.size))
    }

    private fun mergeMaterials(base: List<GuideMaterial>, other: List<GuideMaterial>, preferOther: Boolean): List<GuideMaterial> {
        fun key(m: GuideMaterial) = Triple(m.name, m.qty, m.note)
        val byKey = other.groupBy(::key).mapValues { ArrayDeque(it.value) }
        return base.map { m ->
            val match = byKey[key(m)]?.removeFirstOrNull()
            if (match?.checked == true && !m.checked) m.copy(checked = true) else m
        }
    }

    private fun write(plan: RestorePlan) {
        plan.folders.forEach(db::upsertFolder)
        plan.series.forEach(db::upsertSeries)
        plan.images.forEach(db::insertImage)
        plan.guides.forEach { entry ->
            val id = entry.guide.id
            db.upsertGuide(entry.guide, entry.materials)
            check(db.materials(id).size == entry.materials.size) { "材料写入不完整" }
            db.replaceGuideImages(id, entry.guide.imageIds())
        }
        plan.checks.forEach { (id, values) ->
            db.replaceChecks(id, values)
            check(db.checks(id) == values) { "勾选状态写入不完整" }
        }
        plan.videos.forEach(db::upsertVideo)
        plan.revisions.forEach(db::upsertRevision)
        plan.items.forEach(db::upsertItem)
        plan.tables.forEach(db::upsertTable)
        plan.terms.forEach(db::upsertGlossary)
    }
}
