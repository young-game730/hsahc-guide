package com.zc.hsahcguide.vm

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zc.hsahcguide.content.MarkdownLite
import com.zc.hsahcguide.content.Search
import com.zc.hsahcguide.data.BackupCounts
import com.zc.hsahcguide.data.BackupManager
import com.zc.hsahcguide.data.DemoDb
import com.zc.hsahcguide.data.Guide
import com.zc.hsahcguide.data.GuideFolder
import com.zc.hsahcguide.data.GuideForm
import com.zc.hsahcguide.data.GuideRevision
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.zc.hsahcguide.data.GuideImage
import com.zc.hsahcguide.data.GuideMaterial
import com.zc.hsahcguide.data.GuideVideo
import com.zc.hsahcguide.data.GlossaryTerm
import com.zc.hsahcguide.data.ImageStore
import com.zc.hsahcguide.data.ImportResult
import com.zc.hsahcguide.data.ItemEntry
import com.zc.hsahcguide.data.ItemForm
import com.zc.hsahcguide.data.ItemSeries
import com.zc.hsahcguide.data.Prefs
import com.zc.hsahcguide.data.SearchResults
import com.zc.hsahcguide.data.SeedData
import com.zc.hsahcguide.data.ShareRequest
import com.zc.hsahcguide.data.TableDef
import com.zc.hsahcguide.data.TableForm
import com.zc.hsahcguide.data.VideoStore
import com.zc.hsahcguide.data.WikiSeed
import com.zc.hsahcguide.export.ShareImageRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val db = DemoDb(app)
    private val imageStore = ImageStore(app, db)
    private val videoStore = VideoStore(app)
    val prefs = Prefs(app)
    private val backupManager = BackupManager(app, db, imageStore, videoStore, prefs)
    private val shareRenderer = ShareImageRenderer(app, db, imageStore)

    var loading by mutableStateOf(true)
        private set
    var loadingText by mutableStateOf("正在准备内容…")
        private set
    var revisions by mutableStateOf<List<GuideRevision>>(emptyList())
        private set
    var guides by mutableStateOf<List<Guide>>(emptyList())
        private set
    var folders by mutableStateOf<List<GuideFolder>>(emptyList())
        private set
    var seriesList by mutableStateOf<List<ItemSeries>>(emptyList())
        private set
    var items by mutableStateOf<List<ItemEntry>>(emptyList())
        private set
    var tables by mutableStateOf<List<TableDef>>(emptyList())
        private set
    var glossary by mutableStateOf<List<GlossaryTerm>>(emptyList())
        private set
    var materialsByGuide by mutableStateOf<Map<String, List<GuideMaterial>>>(emptyMap())
        private set
    var imagesByGuide by mutableStateOf<Map<String, List<GuideImage>>>(emptyMap())
        private set
    var checksByGuide by mutableStateOf<Map<String, Map<String, Boolean>>>(emptyMap())
        private set
    var videosByGuide by mutableStateOf<Map<String, List<GuideVideo>>>(emptyMap())
        private set
    var imageTotal by mutableStateOf(0)
        private set

    var themeMode by mutableStateOf(prefs.themeMode)
        private set
    var readingFont by mutableStateOf(prefs.readingFont)
        private set
    var backgroundImageId by mutableStateOf(prefs.backgroundImageId)
        private set
    var backgroundDim by mutableStateOf(prefs.backgroundDim)
        private set
    var iconAlias by mutableStateOf(prefs.iconAlias)
        private set
    var watermarkOn by mutableStateOf(prefs.watermarkOn)
        private set
    var watermarkText by mutableStateOf(prefs.watermarkText)
        private set
    var searchHistory by mutableStateOf(prefs.searches)
        private set
    var lastBackupAt by mutableStateOf(prefs.lastBackupAt)
        private set
    var busy by mutableStateOf(false)
        private set

    private val lastProgressSave = HashMap<String, Long>()

    init {
        viewModelScope.launch {
            if (prefs.wikiSeedVersion < 1) {
                loadingText = "首次启动：正在导入图鉴名称、图标与系列…"
            }
            seedInitial()
            applyIconAlias(prefs.iconAlias, silent = true)
            loadAll()
            loadingText = "正在准备内容…"
        }
    }

    private suspend fun seedInitial() = withContext(Dispatchers.IO) {
        if (db.folderCount() == 0) {
            val payload = SeedData.load(getApplication())
            if (db.guideCount() == 0) {
                db.insertSeed(payload.folders, payload.guides, payload.terms)
            } else {
                // 1.0 升级上来的库：只补文件夹和术语，不动已有攻略。
                db.insertSeed(payload.folders, emptyList(), payload.terms)
            }
        } else if (db.guideCount() == 0) {
            val payload = SeedData.load(getApplication())
            db.insertSeed(emptyList(), payload.guides, payload.terms)
        }
        if (prefs.wikiSeedVersion < 1) {
            val wiki = WikiSeed.load(getApplication()) ?: return@withContext
            val images = ArrayList<com.zc.hsahcguide.data.GuideImage>(wiki.items.size)
            val items = wiki.items.map { seed ->
                val image = seed.iconAsset.takeIf { it.isNotBlank() }?.let { imageStore.importAsset(it) }
                if (image != null) images.add(image)
                seed.toItem(image?.id)
            }
            db.insertImagesBulk(images)
            db.insertWikiSeed(wiki.series.map { it.toSeries() }, items)
            prefs.wikiSeedVersion = 1
        }
    }

    private suspend fun loadAll() {
        val snapshot = withContext(Dispatchers.IO) {
            Snapshot(
                guides = db.guides(),
                revisions = db.listRevisions(),
                folders = db.folders(),
                series = db.series(),
                items = db.items(),
                tables = db.tables(),
                glossary = db.glossary(),
                materials = db.allMaterials(),
                images = db.allGuideImages(),
                checks = db.allChecks(),
                videos = db.allVideos(),
                imageTotal = db.imageCount()
            )
        }
        withContext(Dispatchers.Main) {
            guides = snapshot.guides
            revisions = snapshot.revisions
            folders = snapshot.folders
            seriesList = snapshot.series
            items = snapshot.items
            tables = snapshot.tables
            glossary = snapshot.glossary
            materialsByGuide = snapshot.materials
            imagesByGuide = snapshot.images
            checksByGuide = snapshot.checks
            videosByGuide = snapshot.videos
            imageTotal = snapshot.imageTotal
            backgroundImageId = prefs.backgroundImageId
            loading = false
        }
    }

    private data class Snapshot(
        val revisions: List<GuideRevision>,
        val guides: List<Guide>,
        val folders: List<GuideFolder>,
        val series: List<ItemSeries>,
        val items: List<ItemEntry>,
        val tables: List<TableDef>,
        val glossary: List<GlossaryTerm>,
        val materials: Map<String, List<GuideMaterial>>,
        val images: Map<String, List<GuideImage>>,
        val checks: Map<String, Map<String, Boolean>>,
        val videos: Map<String, List<GuideVideo>>,
        val imageTotal: Int
    )

    // ---------------- 查询 ----------------

    fun guide(id: String?): Guide? = guides.firstOrNull { it.id == id }
    fun folder(id: String?): GuideFolder? = folders.firstOrNull { it.id == id }
    fun item(id: String?): ItemEntry? = items.firstOrNull { it.id == id }
    fun series(id: String?): ItemSeries? = seriesList.firstOrNull { it.id == id }
    fun table(id: String?): TableDef? = tables.firstOrNull { it.id == id }
    fun term(id: String?): GlossaryTerm? = glossary.firstOrNull { it.id == id }

    fun materialsFor(id: String): List<GuideMaterial> = materialsByGuide[id].orEmpty()
    fun imagesFor(id: String): List<GuideImage> = imagesByGuide[id].orEmpty()
    fun videosFor(id: String): List<GuideVideo> = videosByGuide[id].orEmpty()
    fun checksFor(id: String): Map<String, Boolean> = checksByGuide[id].orEmpty()

    fun decodeImage(imageId: String, maxPx: Int = 1000): android.graphics.Bitmap? =
        imageStore.decode(imageId, maxPx)

    fun videoFile(video: GuideVideo): File? = videoStore.fileFor(video.file)

    val favorites: List<Guide> get() = guides.filter { it.favorite && !it.draft }
    val favoriteItems: List<ItemEntry> get() = items.filter { it.favorite }
    val favoriteTables: List<TableDef> get() = tables.filter { it.favorite }
    val myGuides: List<Guide> get() = guides.filter { it.origin != "seed" && !it.draft }
    val drafts: List<Guide> get() = guides.filter { it.draft }
    val recents: List<Guide> get() = guides.filter { it.readAt > 0 && !it.draft }.sortedByDescending { it.readAt }
    val featuredGuides: List<Guide> get() = guides.filter { it.featured && !it.draft }
    val continueGuide: Guide?
        get() = guides.filter { !it.draft && it.readRatio in 0.02f..0.95f }.maxByOrNull { it.readAt }

    fun rootFolders(): List<GuideFolder> =
        folders.filter { it.parentId == null }.sortedBy { it.sort }

    fun childFolders(parentId: String?): List<GuideFolder> =
        folders.filter { it.parentId == parentId }.sortedBy { it.sort }

    fun folderPath(folderId: String?): String {
        if (folderId == null) return ""
        val map = folders.associateBy { it.id }
        val out = ArrayList<String>()
        var cur = map[folderId]
        var guard = 0
        while (cur != null && guard++ < 20) {
            out.add(cur.name)
            cur = cur.parentId?.let { map[it] }
        }
        return out.reversed().joinToString(" / ")
    }

    fun folderDepth(folderId: String?): Int {
        var depth = 0
        var cur = folder(folderId)
        while (cur?.parentId != null && depth < 20) {
            depth++
            cur = folder(cur.parentId)
        }
        return depth
    }

    fun allFolderOptions(): List<Pair<GuideFolder, Int>> =
        folders.sortedWith(compareBy({ folderPath(it.id).lowercase() })).map { it to folderDepth(it.id) }

    fun guideCountInFolder(folderId: String, includeChildren: Boolean = true): Int {
        val ids = if (includeChildren) descendantFolderIds(folderId) + folderId else setOf(folderId)
        return guides.count { !it.draft && it.folderId in ids }
    }

    fun subfolderCount(folderId: String): Int = childFolders(folderId).size

    fun guidesInFolder(folderId: String?, includeChildren: Boolean = false): List<Guide> {
        val ids = if (folderId == null) emptySet() else if (includeChildren) descendantFolderIds(folderId) + folderId else setOf(folderId)
        return guides.filter { !it.draft && it.folderId in ids }.sortedByDescending { it.updatedAt }
    }

    fun uncategorizedGuides(): List<Guide> = guides.filter { !it.draft && it.folderId == null }

    private fun descendantFolderIds(folderId: String): Set<String> {
        val out = LinkedHashSet<String>()
        val queue = ArrayDeque<String>()
        queue.add(folderId)
        var guard = 0
        while (queue.isNotEmpty() && guard++ < 2000) {
            val id = queue.removeFirst()
            childFolders(id).forEach {
                if (out.add(it.id)) queue.add(it.id)
            }
        }
        return out
    }

    fun itemsInSeries(seriesId: String?): List<ItemEntry> =
        items.filter { it.seriesId == seriesId }
            .sortedWith(compareBy({ levelOrder(it.level) }, { it.name }))

    fun levelOrder(level: String): Int = Regex("\\d+").find(level)?.value?.toIntOrNull() ?: 9999

    fun countByCategory(category: String): Int =
        guides.count { it.category == category && !it.draft }

    // ---------------- 文件夹 ----------------

    suspend fun saveFolder(id: String?, name: String, parentId: String?): String = withContext(Dispatchers.IO) {
        require(name.trim().isNotEmpty()) { "文件夹名不能为空" }
        val folderId = id ?: "f_u_${System.currentTimeMillis()}_${(100..999).random()}"
        val existing = db.folder(folderId)
        val sort = existing?.sort ?: (db.folders().filter { it.parentId == parentId }.maxOfOrNull { it.sort }?.plus(1) ?: 0)
        val palette = listOf("#2F7D6D", "#2D7F9A", "#C06B35", "#9A5B9E", "#7A7A2E", "#4C6FB1")
        db.upsertFolder(
            GuideFolder(
                id = folderId,
                name = name.trim(),
                parentId = parentId,
                sort = sort,
                color = existing?.color ?: palette[(folders.size) % palette.size],
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
        )
        loadAll()
        folderId
    }

    suspend fun deleteFolder(id: String) = withContext(Dispatchers.IO) {
        db.deleteFolder(id)
        loadAll()
    }

    // ---------------- 攻略 ----------------

    private val guideWrites = Mutex()

    // 新视频和原稿使用同一 guideId，便于离线备份。仅修订引用的附件不能作为原稿的散装视频展示。
    fun publishedVideos(id: String): List<GuideVideo> {
        val ids = MarkdownLite.extractVideoIds(guide(id)?.body.orEmpty())
        return videosFor(id).filter { !it.id.startsWith("rev_") || it.id in ids }
    }

    fun imageAvailable(id: String): Boolean = Regex("[0-9a-fA-F]{64}").matches(id) && imageStore.fileFor(id)?.isFile == true

    suspend fun saveGuide(form: GuideForm, draft: Boolean, imported: List<GuideVideo> = emptyList()): String = guideWrites.withLock {
        withContext(Dispatchers.IO) {
            if (!draft) {
                require(form.title.isNotBlank()) { "标题不能为空" }
                require(form.body.isNotBlank()) { "正文不能为空" }
            }
            val id = form.id ?: newGuideId()
            val now = System.currentTimeMillis()
            db.guideTransaction {
                val existing = db.guide(id)
                require(existing?.origin != "seed") { "请复制内置攻略后编辑" }
                val revision = draft && existing?.draft == false
                val videoIds = MarkdownLite.extractVideoIds(form.body).toSet()
                val originalIds = MarkdownLite.extractVideoIds(existing?.body.orEmpty()).toSet()
                imported.filter { it.id in videoIds }.forEach { video ->
                    require(video.guideId == id && video.id.startsWith("rev_"))
                    val stored = db.video(video.id)
                    if (stored == null) db.upsertVideo(video) else require(stored == video)
                }
                db.videos(id).forEach { video ->
                    val staged = video.id.startsWith("rev_") && video.id !in originalIds
                    if (video.id !in videoIds && (!revision || staged)) db.deleteVideo(video.id)
                }
                val materials = form.materials.mapIndexed { index, m -> m.copy(guideId = id, pos = index) }
                if (revision) {
                    db.upsertRevision(GuideRevision(form.copy(id = id, materials = materials), now))
                } else {
                    val folder = form.folderId?.let { db.folder(it) }
                    val guide = Guide(
                        id = id, title = form.title, summary = form.summary, body = form.body,
                        author = form.author, source = form.source, gameVersion = form.gameVersion,
                        category = folder?.name ?: "未分类", tags = form.tags, coverImageId = form.coverImageId,
                        createdAt = existing?.createdAt ?: form.createdAt.takeIf { it > 0 } ?: now,
                        updatedAt = now, favorite = existing?.favorite ?: false,
                        readRatio = existing?.readRatio ?: 0f, readAt = existing?.readAt ?: 0L,
                        draft = draft, origin = existing?.origin ?: "user", folderId = folder?.id, featured = form.featured
                    )
                    if (existing != null && existing.body != form.body) {
                        val checks = db.checks(id)
                        if (checks.isNotEmpty()) db.replaceChecks(id, MarkdownLite.stableChecks(existing.body, checks))
                    }
                    db.upsertGuide(guide, materials, keepChecks = true)
                    db.replaceGuideImages(id, MarkdownLite.extractImageIds(form.body) + listOfNotNull(form.coverImageId))
                    db.deleteRevision(id)
                }
            }
            refreshGuide(id)
            id
        }
    }

    // 自动保存只刷新当前攻略，不重复加载整个图鉴。
    private suspend fun refreshGuide(id: String) {
        val saved = db.guide(id)
        val pending = db.listRevisions()
        val materials = db.materials(id)
        val images = db.allGuideImages()[id].orEmpty()
        val videos = db.videos(id)
        val checks = MarkdownLite.stableChecks(saved?.body.orEmpty(), db.checks(id))
        val count = db.imageCount()
        withContext(Dispatchers.Main) {
            revisions = pending
            guides = (listOfNotNull(saved) + guides.filterNot { it.id == id }).sortedByDescending { it.updatedAt }
            materialsByGuide = materialsByGuide + (id to materials)
            imagesByGuide = imagesByGuide + (id to images)
            videosByGuide = videosByGuide + (id to videos)
            checksByGuide = checksByGuide + (id to checks)
            imageTotal = count
        }
    }

    fun newGuideId(): String = "g_u_${java.util.UUID.randomUUID()}"

    suspend fun discardRevision(id: String) = guideWrites.withLock {
        withContext(Dispatchers.IO) {
            db.guideTransaction {
                val original = requireNotNull(db.guide(id))
                require(!original.draft)
                val keep = MarkdownLite.extractVideoIds(original.body)
                db.videos(id).filter { it.id.startsWith("rev_") && it.id !in keep }.forEach { db.deleteVideo(it.id) }
                db.deleteRevision(id)
            }
            refreshGuide(id)
        }
    }

    suspend fun deleteGuide(id: String, draftOnly: Boolean = false) = guideWrites.withLock {
        withContext(Dispatchers.IO) {
            db.guideTransaction {
                val guide = db.guide(id)
                require(guide == null || (guide.origin != "seed" && (!draftOnly || guide.draft)))
                db.deleteGuide(id)
            }
            refreshGuide(id)
        }
    }

    suspend fun importImages(uris: List<Uri>): List<GuideImage> = withContext(Dispatchers.IO) {
        uris.mapNotNull { imageStore.import(it) }
    }

    suspend fun addVideo(guideId: String, uri: Uri): GuideVideo? = withContext(Dispatchers.IO) {
        val video = videoStore.import(uri, guideId) ?: return@withContext null
        video.copy(id = "rev_${video.id}")
    }

    fun toggleFavorite(id: String) {
        guides = guides.map { if (it.id == id) it.copy(favorite = !it.favorite) else it }
        viewModelScope.launch(Dispatchers.IO) { db.toggleFavorite(id) }
    }

    fun toggleItemFavorite(id: String) {
        items = items.map { if (it.id == id) it.copy(favorite = !it.favorite) else it }
        viewModelScope.launch(Dispatchers.IO) { db.toggleItemFavorite(id) }
    }

    fun toggleTableFavorite(id: String) {
        tables = tables.map { if (it.id == id) it.copy(favorite = !it.favorite) else it }
        viewModelScope.launch(Dispatchers.IO) { db.toggleTableFavorite(id) }
    }

    private val readingPositions = mutableMapOf<String, Triple<Long, Int, Int>>()
    private val progressJobs = mutableMapOf<String, Job>()

    fun readingPosition(guide: Guide) = readingPositions[guide.id]?.takeIf { it.first == guide.updatedAt }

    fun setProgress(id: String, ratio: Float, index: Int = 0, offset: Int = 0, flush: Boolean = false) {
        val current = guide(id) ?: return
        readingPositions[id] = Triple(current.updatedAt, index, offset)
        val clamped = ratio.coerceIn(0f, 1f)
        val now = System.currentTimeMillis()
        guides = guides.map { if (it.id == id) it.copy(readRatio = clamped, readAt = now) else it }
        progressJobs.remove(id)?.cancel()
        progressJobs[id] = viewModelScope.launch {
            if (!flush && now - (lastProgressSave[id] ?: 0L) < 1000L) delay(350)
            lastProgressSave[id] = System.currentTimeMillis()
            guideWrites.withLock { withContext(Dispatchers.IO) { db.setProgress(id, clamped) } }
        }
    }

    fun toggleCheck(guideId: String, key: String) {
        val current = MarkdownLite.stableChecks(guide(guideId)?.body.orEmpty(), checksFor(guideId)).toMutableMap()
        current[key] = !(current[key] ?: false)
        checksByGuide = checksByGuide + (guideId to current)
        viewModelScope.launch {
            guideWrites.withLock { withContext(Dispatchers.IO) { db.replaceChecks(guideId, current) } }
        }
    }

    fun toggleMaterial(material: GuideMaterial) {
        val list = materialsByGuide[material.guideId].orEmpty().map {
            if (it.id == material.id) it.copy(checked = !it.checked) else it
        }
        materialsByGuide = materialsByGuide + (material.guideId to list)
        viewModelScope.launch {
            guideWrites.withLock { withContext(Dispatchers.IO) { db.toggleMaterial(material.id) } }
        }
    }

    // ---------------- 图鉴 ----------------

    suspend fun saveSeries(id: String?, name: String, note: String): String = withContext(Dispatchers.IO) {
        require(name.trim().isNotEmpty()) { "系列名不能为空" }
        val seriesId = id ?: "s_u_${System.currentTimeMillis()}_${(100..999).random()}"
        val existing = db.series(seriesId)
        val sort = existing?.sort ?: (db.series().maxOfOrNull { it.sort }?.plus(1) ?: 0)
        db.upsertSeries(
            ItemSeries(
                id = seriesId,
                name = name.trim(),
                note = note.trim(),
                group = existing?.group.orEmpty(),
                sort = sort,
                createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        loadAll()
        seriesId
    }

    suspend fun deleteSeries(id: String) = withContext(Dispatchers.IO) {
        db.deleteSeries(id)
        loadAll()
    }

    suspend fun saveItem(form: ItemForm): String = withContext(Dispatchers.IO) {
        require(form.name.trim().isNotEmpty()) { "名称不能为空" }
        val now = System.currentTimeMillis()
        val id = form.id ?: "i_u_${now}_${(1000..9999).random()}"
        val existing = db.item(id)
        db.upsertItem(
            ItemEntry(
                id = id,
                name = form.name.trim(),
                aliases = form.aliases,
                seriesId = form.seriesId,
                level = form.level.trim(),
                category = form.category.trim().ifBlank { "物品" },
                summary = form.summary.trim(),
                body = form.body.trim(),
                iconImageId = form.iconImageId,
                source = form.source.trim(), gameVersion = form.gameVersion.trim(),
                recordedOn = form.recordedOn.trim(), needsReview = form.needsReview,
                tags = form.tags,
                favorite = existing?.favorite ?: form.favorite,
                origin = existing?.origin ?: form.origin,
                createdAt = existing?.createdAt ?: form.createdAt.takeIf { it > 0 } ?: now,
                updatedAt = now
            )
        )
        loadAll()
        id
    }

    suspend fun deleteItem(id: String) = withContext(Dispatchers.IO) {
        db.deleteItem(id)
        loadAll()
    }

    suspend fun importItemIcon(uri: Uri): String? = withContext(Dispatchers.IO) {
        imageStore.import(uri)?.id
    }

    // ---------------- 数据表 ----------------

    suspend fun saveTable(form: TableForm): String = withContext(Dispatchers.IO) {
        require(form.name.trim().isNotEmpty()) { "表名不能为空" }
        val now = System.currentTimeMillis()
        val id = form.id ?: "t_u_${now}_${(1000..9999).random()}"
        val existing = db.table(id)
        db.upsertTable(
            TableDef(
                id = id,
                name = form.name.trim(),
                category = form.category.trim(),
                description = form.description.trim(),
                source = form.source.trim(), gameVersion = form.gameVersion.trim(),
                recordedOn = form.recordedOn.trim(), unit = form.unit.trim(),
                columns = form.columns,
                rows = form.rows,
                favorite = existing?.favorite ?: form.favorite,
                origin = existing?.origin ?: form.origin,
                createdAt = existing?.createdAt ?: form.createdAt.takeIf { it > 0 } ?: now,
                updatedAt = now
            )
        )
        loadAll()
        id
    }

    suspend fun deleteTable(id: String) = withContext(Dispatchers.IO) {
        db.deleteTable(id)
        loadAll()
    }

    suspend fun duplicateTable(id: String): String? = withContext(Dispatchers.IO) {
        val table = db.table(id) ?: return@withContext null
        val now = System.currentTimeMillis()
        val copy = table.copy(
            id = "t_u_${now}_${(1000..9999).random()}",
            name = "${table.name}（副本）",
            favorite = false,
            createdAt = now,
            updatedAt = now
        )
        db.upsertTable(copy)
        loadAll()
        copy.id
    }

    // ---------------- 搜索与关联 ----------------

    fun search(query: String): SearchResults = Search.search(
        query = query,
        guides = guides,
        terms = glossary,
        items = items,
        tables = tables,
        series = seriesList,
        folderNameOf = { folderPath(it) },
        seriesNameOf = { series(it)?.name ?: "" }
    )

    fun addSearch(query: String) {
        prefs.addSearch(query)
        searchHistory = prefs.searches
    }

    fun clearSearchHistory() {
        prefs.clearSearches()
        searchHistory = emptyList()
    }

    fun guidesLinkingTo(type: String, id: String): List<Guide> =
        guides.filter { g ->
            !g.draft && MarkdownLite.extractLinks(g.body).any { it.type == type && it.id == id }
        }

    fun relatedGuides(guide: Guide): List<Guide> =
        guides.filter {
            it.id != guide.id && !it.draft &&
                (it.folderId == guide.folderId || it.tags.any { tag -> tag in guide.tags })
        }.take(4)

    // ---------------- 设置与外观 ----------------

    fun setTheme(mode: String) {
        themeMode = mode
        prefs.themeMode = mode
    }

    fun updateReadingFont(size: Float) {
        readingFont = size
        prefs.readingFont = size
    }

    fun setWatermark(on: Boolean) {
        watermarkOn = on
        prefs.watermarkOn = on
    }

    fun updateWatermarkText(text: String) {
        watermarkText = text
        prefs.watermarkText = text
    }

    fun updateBackgroundDim(value: Int) {
        backgroundDim = value.coerceIn(0, 80)
        prefs.backgroundDim = backgroundDim
    }

    suspend fun setBackgroundFrom(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val image = imageStore.import(uri) ?: return@withContext false
        prefs.backgroundImageId = image.id
        loadAll()
        true
    }

    fun clearBackground() {
        prefs.backgroundImageId = null
        backgroundImageId = null
    }

    fun setIconAlias(alias: String, onDone: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { applyIconAlias(alias, silent = false) }
            if (result.isSuccess) {
                iconAlias = alias
                prefs.iconAlias = alias
            }
            onDone(result)
        }
    }

    private fun applyIconAlias(alias: String, silent: Boolean): Result<Unit> = runCatching {
        if (alias.isBlank()) return@runCatching
        val target = if (alias in ICON_ALIASES.map { it.first }) alias else ICON_ALIASES.first().first
        val pm = getApplication<Application>().packageManager
        val pkg = getApplication<Application>().packageName
        ICON_ALIASES.forEach { (name, _) ->
            val state = if (name == target) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            runCatching {
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, name),
                    state,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }

    fun resetAll(onDone: (Result<Unit>) -> Unit = {}) {
        busy = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    db.clearAll()
                    imageStore.clearFiles()
                    videoStore.clearFiles()
                    prefs.backgroundImageId = null
                    prefs.wikiSeedVersion = 0
                    seedInitial()
                    loadAll()
                }
            }
            busy = false
            onDone(result)
        }
    }

    // ---------------- 分享与备份 ----------------

    fun suggestedShareName(request: ShareRequest): String = shareRenderer.suggestedName(request)

    fun exportShare(uri: Uri, request: ShareRequest, onDone: (Result<Unit>) -> Unit) {
        busy = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { shareRenderer.export(uri, request) } }
            busy = false
            onDone(result.map { Unit })
        }
    }

    fun exportBackup(uri: Uri, onDone: (Result<BackupCounts>) -> Unit) {
        busy = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { backupManager.export(uri) } }
            if (result.isSuccess) {
                lastBackupAt = System.currentTimeMillis()
                prefs.lastBackupAt = lastBackupAt
            }
            busy = false
            onDone(result)
        }
    }

    fun importBackup(uri: Uri, onDone: (Result<ImportResult>) -> Unit) {
        busy = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { backupManager.import(uri) } }
            if (result.isSuccess) {
                themeMode = prefs.themeMode
                readingFont = prefs.readingFont
                backgroundDim = prefs.backgroundDim
                watermarkOn = prefs.watermarkOn
                watermarkText = prefs.watermarkText
                loadAll()
            }
            busy = false
            onDone(result)
        }
    }

    fun formatDate(ts: Long): String =
        if (ts <= 0) "" else SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(ts))

    fun formatDateTime(ts: Long): String =
        if (ts <= 0) "从未" else SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(ts))

    companion object {
        val ICON_ALIASES = listOf(
            "com.zc.hsahcguide.AliasDefault" to "青瓷",
            "com.zc.hsahcguide.AliasSunset" to "暖阳",
            "com.zc.hsahcguide.AliasInk" to "墨夜"
        )
    }
}