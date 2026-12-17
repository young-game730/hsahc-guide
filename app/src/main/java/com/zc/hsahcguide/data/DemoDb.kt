package com.zc.hsahcguide.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.google.gson.Gson

class DemoDb(context: Context) : SQLiteOpenHelper(context, "guide_demo.db", null, 3) {
    private val gson = Gson()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE guides(
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                summary TEXT NOT NULL DEFAULT '',
                body TEXT NOT NULL DEFAULT '',
                author TEXT NOT NULL DEFAULT '',
                source TEXT NOT NULL DEFAULT '',
                game_version TEXT NOT NULL DEFAULT '',
                category TEXT NOT NULL DEFAULT '',
                tags TEXT NOT NULL DEFAULT '[]',
                cover_image_id TEXT,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                favorite INTEGER NOT NULL DEFAULT 0,
                read_ratio REAL NOT NULL DEFAULT 0,
                read_at INTEGER NOT NULL DEFAULT 0,
                draft INTEGER NOT NULL DEFAULT 0,
                origin TEXT NOT NULL DEFAULT 'user',
                folder_id TEXT,
                featured INTEGER NOT NULL DEFAULT 0
            )"""
        )
        db.execSQL("CREATE INDEX idx_guides_updated ON guides(updated_at DESC)")
        db.execSQL("CREATE INDEX idx_guides_folder ON guides(folder_id)")
        db.execSQL(
            """CREATE TABLE folders(
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                parent_id TEXT,
                sort INTEGER NOT NULL DEFAULT 0,
                color TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE glossary(
                id TEXT PRIMARY KEY,
                term TEXT NOT NULL,
                aliases TEXT NOT NULL DEFAULT '[]',
                body TEXT NOT NULL DEFAULT '',
                category TEXT NOT NULL DEFAULT ''
            )"""
        )
        db.execSQL(
            """CREATE TABLE images(
                id TEXT PRIMARY KEY,
                mime TEXT NOT NULL,
                width INTEGER NOT NULL,
                height INTEGER NOT NULL,
                bytes INTEGER NOT NULL,
                created_at INTEGER NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE guide_images(
                guide_id TEXT NOT NULL,
                image_id TEXT NOT NULL,
                caption TEXT NOT NULL DEFAULT '',
                pos INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(guide_id, image_id)
            )"""
        )
        db.execSQL(
            """CREATE TABLE guide_videos(
                id TEXT PRIMARY KEY,
                guide_id TEXT NOT NULL,
                file TEXT NOT NULL,
                mime TEXT NOT NULL,
                title TEXT NOT NULL DEFAULT '',
                bytes INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL
            )"""
        )
        db.execSQL("CREATE INDEX idx_guide_videos ON guide_videos(guide_id)")
        db.execSQL(
            """CREATE TABLE materials(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                guide_id TEXT NOT NULL,
                name TEXT NOT NULL,
                qty INTEGER,
                note TEXT NOT NULL DEFAULT '',
                checked INTEGER NOT NULL DEFAULT 0,
                pos INTEGER NOT NULL DEFAULT 0
            )"""
        )
        db.execSQL("CREATE INDEX idx_materials_guide ON materials(guide_id, pos)")
        db.execSQL(
            """CREATE TABLE checks(
                guide_id TEXT NOT NULL,
                item_key TEXT NOT NULL,
                checked INTEGER NOT NULL,
                PRIMARY KEY(guide_id, item_key)
            )"""
        )
        db.execSQL(
            """CREATE TABLE item_series(
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                group_name TEXT NOT NULL DEFAULT '',
                sort INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )"""
        )
        db.execSQL(
            """CREATE TABLE items(
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                aliases TEXT NOT NULL DEFAULT '[]',
                series_id TEXT,
                level TEXT NOT NULL DEFAULT '',
                category TEXT NOT NULL DEFAULT '物品',
                summary TEXT NOT NULL DEFAULT '',
                body TEXT NOT NULL DEFAULT '',
                icon_image_id TEXT,
                tags TEXT NOT NULL DEFAULT '[]',
                favorite INTEGER NOT NULL DEFAULT 0,
                origin TEXT NOT NULL DEFAULT 'user',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )"""
        )
        db.execSQL("CREATE INDEX idx_items_series ON items(series_id)")
        db.execSQL(
            """CREATE TABLE data_tables(
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                category TEXT NOT NULL DEFAULT '',
                description TEXT NOT NULL DEFAULT '',
                columns TEXT NOT NULL DEFAULT '[]',
                rows TEXT NOT NULL DEFAULT '[]',
                favorite INTEGER NOT NULL DEFAULT 0,
                origin TEXT NOT NULL DEFAULT 'user',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )"""
        )
        addNotebookFields(db)
    }

    private fun addNotebookFields(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE guide_revisions(guide_id TEXT PRIMARY KEY, payload TEXT NOT NULL, updated_at INTEGER NOT NULL)")
        for (table in listOf("items", "data_tables")) {
            for (field in listOf("source", "game_version", "recorded_on")) {
                db.execSQL("ALTER TABLE $table ADD COLUMN $field TEXT NOT NULL DEFAULT ''")
            }
        }
        db.execSQL("ALTER TABLE items ADD COLUMN needs_review INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE data_tables ADD COLUMN unit TEXT NOT NULL DEFAULT ''")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching { db.execSQL("ALTER TABLE guides ADD COLUMN folder_id TEXT") }
            runCatching { db.execSQL("ALTER TABLE guides ADD COLUMN featured INTEGER NOT NULL DEFAULT 0") }
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS folders(
                    id TEXT PRIMARY KEY, name TEXT NOT NULL, parent_id TEXT,
                    sort INTEGER NOT NULL DEFAULT 0, color TEXT NOT NULL DEFAULT '',
                    created_at INTEGER NOT NULL)"""
            )
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS guide_videos(
                    id TEXT PRIMARY KEY, guide_id TEXT NOT NULL, file TEXT NOT NULL,
                    mime TEXT NOT NULL, title TEXT NOT NULL DEFAULT '',
                    bytes INTEGER NOT NULL DEFAULT 0, created_at INTEGER NOT NULL)"""
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_guide_videos ON guide_videos(guide_id)")
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS item_series(
                    id TEXT PRIMARY KEY, name TEXT NOT NULL, note TEXT NOT NULL DEFAULT '',
                    group_name TEXT NOT NULL DEFAULT '', sort INTEGER NOT NULL DEFAULT 0,
                    created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)"""
            )
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS items(
                    id TEXT PRIMARY KEY, name TEXT NOT NULL, aliases TEXT NOT NULL DEFAULT '[]',
                    series_id TEXT, level TEXT NOT NULL DEFAULT '',
                    category TEXT NOT NULL DEFAULT '物品', summary TEXT NOT NULL DEFAULT '',
                    body TEXT NOT NULL DEFAULT '', icon_image_id TEXT,
                    tags TEXT NOT NULL DEFAULT '[]', favorite INTEGER NOT NULL DEFAULT 0,
                    origin TEXT NOT NULL DEFAULT 'user', created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL)"""
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_items_series ON items(series_id)")
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS data_tables(
                    id TEXT PRIMARY KEY, name TEXT NOT NULL, category TEXT NOT NULL DEFAULT '',
                    description TEXT NOT NULL DEFAULT '', columns TEXT NOT NULL DEFAULT '[]',
                    rows TEXT NOT NULL DEFAULT '[]', favorite INTEGER NOT NULL DEFAULT 0,
                    origin TEXT NOT NULL DEFAULT 'user', created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL)"""
            )
        }
        if (oldVersion < 3) addNotebookFields(db)
    }

    fun guideCount(): Int = scalar("SELECT COUNT(*) FROM guides")
    fun userGuideCount(): Int = scalar("SELECT COUNT(*) FROM guides WHERE origin != 'seed'")
    fun imageCount(): Int = scalar("SELECT COUNT(*) FROM images")
    fun itemCount(): Int = scalar("SELECT COUNT(*) FROM items")
    fun tableCount(): Int = scalar("SELECT COUNT(*) FROM data_tables")
    fun videoCount(): Int = scalar("SELECT COUNT(*) FROM guide_videos")
    fun folderCount(): Int = scalar("SELECT COUNT(*) FROM folders")

    private fun scalar(sql: String): Int {
        readableDatabase.rawQuery(sql, null).use { c -> return if (c.moveToFirst()) c.getInt(0) else 0 }
    }

    // ---------------- 文件夹 ----------------

    fun folders(): List<GuideFolder> {
        val out = ArrayList<GuideFolder>()
        readableDatabase.rawQuery(
            "SELECT id,name,parent_id,sort,color,created_at FROM folders ORDER BY sort,name", null
        ).use { c ->
            while (c.moveToNext()) out.add(readFolder(c))
        }
        return out
    }

    fun folder(id: String): GuideFolder? {
        readableDatabase.rawQuery(
            "SELECT id,name,parent_id,sort,color,created_at FROM folders WHERE id=?", arrayOf(id)
        ).use { c -> return if (c.moveToFirst()) readFolder(c) else null }
    }

    private fun readFolder(c: Cursor) = GuideFolder(
        id = c.getString(0),
        name = c.getString(1),
        parentId = if (c.isNull(2)) null else c.getString(2),
        sort = c.getInt(3),
        color = c.getString(4),
        createdAt = c.getLong(5)
    )

    fun upsertFolder(folder: GuideFolder) {
        val cv = ContentValues().apply {
            put("id", folder.id)
            put("name", folder.name)
            if (folder.parentId == null) putNull("parent_id") else put("parent_id", folder.parentId)
            put("sort", folder.sort)
            put("color", folder.color)
            put("created_at", if (folder.createdAt > 0) folder.createdAt else System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("folders", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    /** 删除文件夹时把子文件夹和攻略移到父级，避免误删内容。 */
    fun deleteFolder(id: String) {
        val folder = folder(id) ?: return
        val db = writableDatabase
        db.beginTransaction()
        try {
            val child = ContentValues().apply {
                if (folder.parentId == null) putNull("parent_id") else put("parent_id", folder.parentId)
            }
            db.update("folders", child, "parent_id=?", arrayOf(id))
            val guide = ContentValues().apply {
                if (folder.parentId == null) putNull("folder_id") else put("folder_id", folder.parentId)
            }
            db.update("guides", guide, "folder_id=?", arrayOf(id))
            db.delete("folders", "id=?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ---------------- 攻略 ----------------

    fun listRevisions(): List<GuideRevision> = buildList {
        readableDatabase.rawQuery(
            "SELECT guide_id,payload,updated_at FROM guide_revisions ORDER BY updated_at DESC", null
        ).use { c ->
            while (c.moveToNext()) {
                val form = gson.fromJson(c.getString(1), GuideForm::class.java)
                add(GuideRevision(form.copy(id = c.getString(0)), c.getLong(2)))
            }
        }
    }

    fun upsertRevision(revision: GuideRevision) {
        val id = requireNotNull(revision.form.id).also { require(it.isNotBlank()) }
        writableDatabase.replaceOrThrow("guide_revisions", null, ContentValues().apply {
            put("guide_id", id)
            put("payload", gson.toJson(revision.form))
            put("updated_at", revision.updatedAt)
        })
    }

    fun deleteRevision(id: String) {
        writableDatabase.delete("guide_revisions", "guide_id=?", arrayOf(id))
    }

    // 编辑提交、媒体关联和修订清理共用一个事务；备份导入仍可单独调用 upsertGuide。
    fun <T> guideTransaction(action: () -> T): T {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val result = action()
            db.setTransactionSuccessful()
            return result
        } finally {
            db.endTransaction()
        }
    }

    fun guides(): List<Guide> {
        val out = ArrayList<Guide>()
        readableDatabase.rawQuery(
            "SELECT id,title,summary,body,author,source,game_version,category,tags,cover_image_id," +
                "created_at,updated_at,favorite,read_ratio,read_at,draft,origin,folder_id,featured " +
                "FROM guides ORDER BY updated_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) out.add(readGuide(c))
        }
        return out
    }

    fun guide(id: String): Guide? {
        readableDatabase.rawQuery(
            "SELECT id,title,summary,body,author,source,game_version,category,tags,cover_image_id," +
                "created_at,updated_at,favorite,read_ratio,read_at,draft,origin,folder_id,featured " +
                "FROM guides WHERE id=?",
            arrayOf(id)
        ).use { c -> return if (c.moveToFirst()) readGuide(c) else null }
    }

    private fun readGuide(c: Cursor): Guide = Guide(
        id = c.getString(0),
        title = c.getString(1),
        summary = c.getString(2),
        body = c.getString(3),
        author = c.getString(4),
        source = c.getString(5),
        gameVersion = c.getString(6),
        category = c.getString(7),
        tags = decodeList(c.getString(8)),
        coverImageId = if (c.isNull(9)) null else c.getString(9),
        createdAt = c.getLong(10),
        updatedAt = c.getLong(11),
        favorite = c.getInt(12) == 1,
        readRatio = c.getFloat(13),
        readAt = c.getLong(14),
        draft = c.getInt(15) == 1,
        origin = c.getString(16),
        folderId = if (c.isNull(17)) null else c.getString(17),
        featured = c.getInt(18) == 1
    )

    fun insertSeed(folders: List<GuideFolder>, guides: List<SeedGuide>, terms: List<GlossaryTerm>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            folders.forEach { f ->
                db.insertWithOnConflict("folders", null, folderValues(f), SQLiteDatabase.CONFLICT_IGNORE)
            }
            guides.forEach { seed ->
                db.insertWithOnConflict("guides", null, guideValues(seed.toGuide(), replace = false), SQLiteDatabase.CONFLICT_IGNORE)
                seed.materials.forEachIndexed { index, m ->
                    db.insert("materials", null, materialValues(seed.id, m.copy(pos = index)))
                }
            }
            terms.forEach { t ->
                db.insertWithOnConflict("glossary", null, glossaryValues(t), SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertGuide(guide: Guide, materials: List<GuideMaterial>, replaceMaterials: Boolean = true, keepChecks: Boolean = false) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.replaceOrThrow("guides", null, guideValues(guide, replace = true))
            if (replaceMaterials) {
                val previous = this.materials(guide.id).associateBy { it.id }.toMutableMap()
                db.delete("materials", "guide_id=?", arrayOf(guide.id))
                materials.forEachIndexed { index, m ->
                    // Only reuse IDs owned by this guide. Imported row IDs may belong to another guide.
                    val old = previous.remove(m.id)
                    val row = m.copy(pos = index, checked = if (keepChecks && old != null) old.checked else m.checked)
                    val values = materialValues(guide.id, row)
                    if (old != null) values.put("id", old.id)
                    db.insertOrThrow("materials", null, values)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteGuide(id: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            deleteRevision(id)
            db.delete("guides", "id=?", arrayOf(id))
            db.delete("materials", "guide_id=?", arrayOf(id))
            db.delete("checks", "guide_id=?", arrayOf(id))
            db.delete("guide_images", "guide_id=?", arrayOf(id))
            db.delete("guide_videos", "guide_id=?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun folderValues(f: GuideFolder): ContentValues = ContentValues().apply {
        put("id", f.id)
        put("name", f.name)
        if (f.parentId == null) putNull("parent_id") else put("parent_id", f.parentId)
        put("sort", f.sort)
        put("color", f.color)
        put("created_at", if (f.createdAt > 0) f.createdAt else System.currentTimeMillis())
    }

    private fun guideValues(g: Guide, replace: Boolean): ContentValues = ContentValues().apply {
        put("id", g.id)
        put("title", g.title)
        put("summary", g.summary)
        put("body", g.body)
        put("author", g.author)
        put("source", g.source)
        put("game_version", g.gameVersion)
        put("category", g.category)
        put("tags", gson.toJson(g.tags))
        if (g.coverImageId == null) putNull("cover_image_id") else put("cover_image_id", g.coverImageId)
        put("created_at", if (g.createdAt > 0) g.createdAt else System.currentTimeMillis())
        put("updated_at", if (g.updatedAt > 0) g.updatedAt else System.currentTimeMillis())
        put("favorite", if (g.favorite) 1 else 0)
        put("read_ratio", g.readRatio)
        put("read_at", g.readAt)
        put("draft", if (g.draft) 1 else 0)
        put("origin", g.origin)
        if (g.folderId == null) putNull("folder_id") else put("folder_id", g.folderId)
        put("featured", if (g.featured) 1 else 0)
        if (!replace) put("favorite", if (g.favorite) 1 else 0)
    }

    private fun materialValues(guideId: String, m: GuideMaterial): ContentValues = ContentValues().apply {
        put("guide_id", guideId)
        put("name", m.name)
        if (m.qty == null) putNull("qty") else put("qty", m.qty)
        put("note", m.note)
        put("checked", if (m.checked) 1 else 0)
        put("pos", m.pos)
    }

    fun materials(guideId: String): List<GuideMaterial> {
        val out = ArrayList<GuideMaterial>()
        readableDatabase.rawQuery(
            "SELECT id,guide_id,name,qty,note,checked,pos FROM materials WHERE guide_id=? ORDER BY pos,id",
            arrayOf(guideId)
        ).use { c ->
            while (c.moveToNext()) out.add(readMaterial(c))
        }
        return out
    }

    fun allMaterials(): Map<String, List<GuideMaterial>> {
        val out = LinkedHashMap<String, MutableList<GuideMaterial>>()
        readableDatabase.rawQuery(
            "SELECT id,guide_id,name,qty,note,checked,pos FROM materials ORDER BY guide_id,pos,id", null
        ).use { c ->
            while (c.moveToNext()) out.getOrPut(c.getString(1)) { ArrayList() }.add(readMaterial(c))
        }
        return out
    }

    private fun readMaterial(c: Cursor) = GuideMaterial(
        id = c.getLong(0), guideId = c.getString(1), name = c.getString(2),
        qty = if (c.isNull(3)) null else c.getInt(3), note = c.getString(4),
        checked = c.getInt(5) == 1, pos = c.getInt(6)
    )

    fun toggleMaterial(id: Long) {
        writableDatabase.execSQL(
            "UPDATE materials SET checked = CASE checked WHEN 1 THEN 0 ELSE 1 END WHERE id=?",
            arrayOf(id)
        )
    }

    fun checks(guideId: String): Map<String, Boolean> {
        val out = LinkedHashMap<String, Boolean>()
        readableDatabase.rawQuery(
            "SELECT item_key,checked FROM checks WHERE guide_id=?", arrayOf(guideId)
        ).use { c -> while (c.moveToNext()) out[c.getString(0)] = c.getInt(1) == 1 }
        return out
    }

    fun allChecks(): Map<String, Map<String, Boolean>> {
        val out = LinkedHashMap<String, MutableMap<String, Boolean>>()
        readableDatabase.rawQuery("SELECT guide_id,item_key,checked FROM checks", null).use { c ->
            while (c.moveToNext()) {
                out.getOrPut(c.getString(0)) { LinkedHashMap() }[c.getString(1)] = c.getInt(2) == 1
            }
        }
        return out
    }

    fun toggleCheck(guideId: String, key: String) {
        val current = readableDatabase.rawQuery(
            "SELECT checked FROM checks WHERE guide_id=? AND item_key=?",
            arrayOf(guideId, key)
        ).use { if (it.moveToFirst()) it.getInt(0) == 1 else false }
        val cv = ContentValues().apply {
            put("guide_id", guideId)
            put("item_key", key)
            put("checked", if (current) 0 else 1)
        }
        writableDatabase.insertWithOnConflict("checks", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun replaceChecks(guideId: String, values: Map<String, Boolean>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("checks", "guide_id=?", arrayOf(guideId))
            values.forEach { (key, checked) ->
                val cv = ContentValues().apply {
                    put("guide_id", guideId); put("item_key", key); put("checked", if (checked) 1 else 0)
                }
                db.insertOrThrow("checks", null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun toggleFavorite(id: String) {
        writableDatabase.execSQL(
            "UPDATE guides SET favorite = CASE favorite WHEN 1 THEN 0 ELSE 1 END WHERE id=?",
            arrayOf(id)
        )
    }

    fun setProgress(id: String, ratio: Float) {
        writableDatabase.execSQL(
            "UPDATE guides SET read_ratio=?, read_at=? WHERE id=?",
            arrayOf(ratio.coerceIn(0f, 1f), System.currentTimeMillis(), id)
        )
    }

    fun setCover(id: String, imageId: String?) {
        val cv = ContentValues().apply {
            if (imageId == null) putNull("cover_image_id") else put("cover_image_id", imageId)
        }
        writableDatabase.update("guides", cv, "id=?", arrayOf(id))
    }

    // ---------------- 图鉴 ----------------

    fun series(): List<ItemSeries> {
        val out = ArrayList<ItemSeries>()
        readableDatabase.rawQuery(
            "SELECT id,name,note,group_name,sort,created_at,updated_at FROM item_series ORDER BY sort,name", null
        ).use { c ->
            while (c.moveToNext()) out.add(readSeries(c))
        }
        return out
    }

    fun series(id: String): ItemSeries? {
        readableDatabase.rawQuery(
            "SELECT id,name,note,group_name,sort,created_at,updated_at FROM item_series WHERE id=?", arrayOf(id)
        ).use { c -> return if (c.moveToFirst()) readSeries(c) else null }
    }

    private fun readSeries(c: Cursor) = ItemSeries(
        id = c.getString(0), name = c.getString(1), note = c.getString(2),
        group = c.getString(3), sort = c.getInt(4), createdAt = c.getLong(5), updatedAt = c.getLong(6)
    )

    fun upsertSeries(s: ItemSeries) {
        writableDatabase.insertWithOnConflict("item_series", null, seriesValues(s), SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun seriesValues(s: ItemSeries): ContentValues = ContentValues().apply {
        put("id", s.id)
        put("name", s.name)
        put("note", s.note)
        put("group_name", s.group)
        put("sort", s.sort)
        put("created_at", if (s.createdAt > 0) s.createdAt else System.currentTimeMillis())
        put("updated_at", if (s.updatedAt > 0) s.updatedAt else System.currentTimeMillis())
    }

    /** 内置图鉴导入：只写名称/图标/系列结构；已存在的同 ID 内容不覆盖。 */
    fun insertWikiSeed(series: List<ItemSeries>, items: List<ItemEntry>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            series.forEach {
                db.insertWithOnConflict("item_series", null, seriesValues(it), SQLiteDatabase.CONFLICT_IGNORE)
            }
            items.forEach {
                db.insertWithOnConflict("items", null, itemValues(it), SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteSeries(id: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.update("items", ContentValues().apply { putNull("series_id") }, "series_id=?", arrayOf(id))
            db.delete("item_series", "id=?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun items(): List<ItemEntry> {
        val out = ArrayList<ItemEntry>()
        readableDatabase.rawQuery(
            "SELECT id,name,aliases,series_id,level,category,summary,body,icon_image_id,tags," +
                "favorite,origin,created_at,updated_at,source,game_version,recorded_on,needs_review FROM items ORDER BY updated_at DESC", null
        ).use { c ->
            while (c.moveToNext()) out.add(readItem(c))
        }
        return out
    }

    fun item(id: String): ItemEntry? {
        readableDatabase.rawQuery(
            "SELECT id,name,aliases,series_id,level,category,summary,body,icon_image_id,tags," +
                "favorite,origin,created_at,updated_at,source,game_version,recorded_on,needs_review FROM items WHERE id=?", arrayOf(id)
        ).use { c -> return if (c.moveToFirst()) readItem(c) else null }
    }

    private fun readItem(c: Cursor) = ItemEntry(
        id = c.getString(0), name = c.getString(1), aliases = decodeList(c.getString(2)),
        seriesId = if (c.isNull(3)) null else c.getString(3), level = c.getString(4),
        category = c.getString(5), summary = c.getString(6), body = c.getString(7),
        iconImageId = if (c.isNull(8)) null else c.getString(8), tags = decodeList(c.getString(9)),
        favorite = c.getInt(10) == 1, origin = c.getString(11),
        createdAt = c.getLong(12), updatedAt = c.getLong(13),
        source = c.getString(14), gameVersion = c.getString(15),
        recordedOn = c.getString(16), needsReview = c.getInt(17) == 1
    )

    fun upsertItem(item: ItemEntry) {
        writableDatabase.insertWithOnConflict("items", null, itemValues(item), SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun itemValues(item: ItemEntry): ContentValues = ContentValues().apply {
        put("id", item.id)
        put("name", item.name)
        put("aliases", gson.toJson(item.aliases))
        if (item.seriesId == null) putNull("series_id") else put("series_id", item.seriesId)
        put("level", item.level)
        put("category", item.category)
        put("summary", item.summary)
        put("body", item.body)
        if (item.iconImageId == null) putNull("icon_image_id") else put("icon_image_id", item.iconImageId)
        put("tags", gson.toJson(item.tags))
        put("favorite", if (item.favorite) 1 else 0)
        put("origin", item.origin)
        put("source", item.source)
        put("game_version", item.gameVersion)
        put("recorded_on", item.recordedOn)
        put("needs_review", if (item.needsReview) 1 else 0)
        put("created_at", if (item.createdAt > 0) item.createdAt else System.currentTimeMillis())
        put("updated_at", if (item.updatedAt > 0) item.updatedAt else System.currentTimeMillis())
    }

    fun deleteItem(id: String) {
        writableDatabase.delete("items", "id=?", arrayOf(id))
    }

    fun toggleItemFavorite(id: String) {
        writableDatabase.execSQL(
            "UPDATE items SET favorite = CASE favorite WHEN 1 THEN 0 ELSE 1 END WHERE id=?", arrayOf(id)
        )
    }

    // ---------------- 数据表 ----------------

    fun tables(): List<TableDef> {
        val out = ArrayList<TableDef>()
        readableDatabase.rawQuery(
            "SELECT id,name,category,description,columns,rows,favorite,origin,created_at,updated_at,source,game_version,recorded_on,unit " +
                "FROM data_tables ORDER BY updated_at DESC", null
        ).use { c ->
            while (c.moveToNext()) out.add(readTable(c))
        }
        return out
    }

    fun table(id: String): TableDef? {
        readableDatabase.rawQuery(
            "SELECT id,name,category,description,columns,rows,favorite,origin,created_at,updated_at,source,game_version,recorded_on,unit " +
                "FROM data_tables WHERE id=?", arrayOf(id)
        ).use { c -> return if (c.moveToFirst()) readTable(c) else null }
    }

    private fun readTable(c: Cursor): TableDef {
        val columns = decodeStringList(c.getString(4)).ifEmpty { listOf("列 1") }
        val rows = decodeRows(c.getString(5), columns.size)
        return TableDef(
            id = c.getString(0), name = c.getString(1), category = c.getString(2),
            description = c.getString(3), columns = columns, rows = rows,
            favorite = c.getInt(6) == 1, origin = c.getString(7),
            createdAt = c.getLong(8), updatedAt = c.getLong(9),
            source = c.getString(10), gameVersion = c.getString(11),
            recordedOn = c.getString(12), unit = c.getString(13)
        )
    }

    fun upsertTable(table: TableDef) {
        val cv = ContentValues().apply {
            put("id", table.id)
            put("name", table.name)
            put("category", table.category)
            put("description", table.description)
            put("columns", gson.toJson(table.columns))
            put("rows", gson.toJson(table.rows))
            put("favorite", if (table.favorite) 1 else 0)
            put("origin", table.origin)
            put("source", table.source)
            put("game_version", table.gameVersion)
            put("recorded_on", table.recordedOn)
            put("unit", table.unit)
            put("created_at", if (table.createdAt > 0) table.createdAt else System.currentTimeMillis())
            put("updated_at", if (table.updatedAt > 0) table.updatedAt else System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("data_tables", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteTable(id: String) {
        writableDatabase.delete("data_tables", "id=?", arrayOf(id))
    }

    fun toggleTableFavorite(id: String) {
        writableDatabase.execSQL(
            "UPDATE data_tables SET favorite = CASE favorite WHEN 1 THEN 0 ELSE 1 END WHERE id=?", arrayOf(id)
        )
    }

    private fun decodeStringList(json: String?): List<String> = runCatching {
        gson.fromJson(json ?: "[]", Array<String>::class.java)?.toList() ?: emptyList()
    }.getOrDefault(emptyList())

    private fun decodeRows(json: String?, columnCount: Int): List<List<String>> = runCatching {
        val raw = gson.fromJson(json ?: "[]", Array<Array<String?>>::class.java) ?: emptyArray()
        raw.filterNotNull().map { row ->
            (0 until columnCount).map { i -> row.getOrNull(i) ?: "" }
        }
    }.getOrDefault(emptyList())

    // ---------------- 视频 ----------------

    fun videos(guideId: String): List<GuideVideo> {
        val out = ArrayList<GuideVideo>()
        readableDatabase.rawQuery(
            "SELECT id,guide_id,file,mime,title,bytes,created_at FROM guide_videos " +
                "WHERE guide_id=? ORDER BY created_at", arrayOf(guideId)
        ).use { c -> while (c.moveToNext()) out.add(readVideo(c)) }
        return out
    }

    fun allVideos(): Map<String, List<GuideVideo>> {
        val out = LinkedHashMap<String, MutableList<GuideVideo>>()
        readableDatabase.rawQuery(
            "SELECT id,guide_id,file,mime,title,bytes,created_at FROM guide_videos ORDER BY guide_id,created_at", null
        ).use { c ->
            while (c.moveToNext()) out.getOrPut(c.getString(1)) { ArrayList() }.add(readVideo(c))
        }
        return out
    }

    fun video(id: String): GuideVideo? {
        readableDatabase.rawQuery(
            "SELECT id,guide_id,file,mime,title,bytes,created_at FROM guide_videos WHERE id=?", arrayOf(id)
        ).use { c -> return if (c.moveToFirst()) readVideo(c) else null }
    }

    private fun readVideo(c: Cursor) = GuideVideo(
        id = c.getString(0), guideId = c.getString(1), file = c.getString(2),
        mime = c.getString(3), title = c.getString(4), bytes = c.getLong(5), createdAt = c.getLong(6)
    )

    fun upsertVideo(video: GuideVideo) {
        val cv = ContentValues().apply {
            put("id", video.id)
            put("guide_id", video.guideId)
            put("file", video.file)
            put("mime", video.mime)
            put("title", video.title)
            put("bytes", video.bytes)
            put("created_at", if (video.createdAt > 0) video.createdAt else System.currentTimeMillis())
        }
        writableDatabase.replaceOrThrow("guide_videos", null, cv)
    }

    fun deleteVideo(id: String) {
        writableDatabase.delete("guide_videos", "id=?", arrayOf(id))
    }

    // ---------------- 术语 ----------------

    fun glossary(): List<GlossaryTerm> {
        val out = ArrayList<GlossaryTerm>()
        readableDatabase.rawQuery("SELECT id,term,aliases,body,category FROM glossary ORDER BY term", null).use { c ->
            while (c.moveToNext()) out.add(
                GlossaryTerm(
                    id = c.getString(0), term = c.getString(1), aliases = decodeList(c.getString(2)),
                    body = c.getString(3), category = c.getString(4)
                )
            )
        }
        return out
    }

    fun upsertGlossary(term: GlossaryTerm) {
        writableDatabase.insertWithOnConflict("glossary", null, glossaryValues(term), SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun glossaryValues(t: GlossaryTerm): ContentValues = ContentValues().apply {
        put("id", t.id)
        put("term", t.term)
        put("aliases", gson.toJson(t.aliases))
        put("body", t.body)
        put("category", t.category)
    }

    // ---------------- 图片 ----------------

    fun images(): List<GuideImage> {
        val out = ArrayList<GuideImage>()
        readableDatabase.rawQuery(
            "SELECT id,mime,width,height,bytes,created_at FROM images ORDER BY created_at DESC", null
        ).use { c ->
            while (c.moveToNext()) out.add(
                GuideImage(c.getString(0), c.getString(1), c.getInt(2), c.getInt(3), c.getLong(4), c.getLong(5))
            )
        }
        return out
    }

    fun image(id: String): GuideImage? {
        readableDatabase.rawQuery(
            "SELECT id,mime,width,height,bytes,created_at FROM images WHERE id=?",
            arrayOf(id)
        ).use { c ->
            return if (c.moveToFirst()) GuideImage(c.getString(0), c.getString(1), c.getInt(2), c.getInt(3), c.getLong(4), c.getLong(5)) else null
        }
    }

    fun insertImage(image: GuideImage) {
        val cv = ContentValues().apply {
            put("id", image.id); put("mime", image.mime); put("width", image.width)
            put("height", image.height); put("bytes", image.bytes); put("created_at", image.createdAt)
        }
        writableDatabase.insertWithOnConflict("images", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun insertImagesBulk(images: List<GuideImage>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            images.forEach { image ->
                val cv = ContentValues().apply {
                    put("id", image.id); put("mime", image.mime); put("width", image.width)
                    put("height", image.height); put("bytes", image.bytes); put("created_at", image.createdAt)
                }
                db.insertWithOnConflict("images", null, cv, SQLiteDatabase.CONFLICT_IGNORE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun allGuideImages(): Map<String, List<GuideImage>> {
        val out = LinkedHashMap<String, MutableList<GuideImage>>()
        readableDatabase.rawQuery(
            "SELECT gi.guide_id,i.id,i.mime,i.width,i.height,i.bytes,i.created_at " +
                "FROM guide_images gi JOIN images i ON i.id=gi.image_id ORDER BY gi.guide_id,gi.pos",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out.getOrPut(c.getString(0)) { ArrayList() }.add(
                    GuideImage(c.getString(1), c.getString(2), c.getInt(3), c.getInt(4), c.getLong(5), c.getLong(6))
                )
            }
        }
        return out
    }

    fun linkImage(guideId: String, imageId: String) {
        val pos = readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM guide_images WHERE guide_id=?", arrayOf(guideId)
        ).use { if (it.moveToFirst()) it.getInt(0) else 0 }
        val cv = ContentValues().apply {
            put("guide_id", guideId); put("image_id", imageId); put("pos", pos)
        }
        writableDatabase.insertWithOnConflict("guide_images", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun replaceGuideImages(guideId: String, imageIds: List<String>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("guide_images", "guide_id=?", arrayOf(guideId))
            imageIds.distinct().forEachIndexed { index, imageId ->
                val cv = ContentValues().apply {
                    put("guide_id", guideId); put("image_id", imageId); put("pos", index)
                }
                db.replaceOrThrow("guide_images", null, cv)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun unlinkImage(guideId: String, imageId: String) {
        writableDatabase.delete("guide_images", "guide_id=? AND image_id=?", arrayOf(guideId, imageId))
    }

    fun clearAll() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("guides", null, null)
            db.delete("guide_revisions", null, null)
            db.delete("folders", null, null)
            db.delete("materials", null, null)
            db.delete("checks", null, null)
            db.delete("glossary", null, null)
            db.delete("guide_images", null, null)
            db.delete("guide_videos", null, null)
            db.delete("images", null, null)
            db.delete("items", null, null)
            db.delete("item_series", null, null)
            db.delete("data_tables", null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun decodeList(json: String?): List<String> = runCatching {
        gson.fromJson(json ?: "[]", Array<String>::class.java)?.toList() ?: emptyList()
    }.getOrDefault(emptyList())
}