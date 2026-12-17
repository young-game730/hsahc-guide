package com.zc.hsahcguide.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.text.TextPaint
import com.zc.hsahcguide.content.Block
import com.zc.hsahcguide.content.MarkdownLite
import com.zc.hsahcguide.data.DemoDb
import com.zc.hsahcguide.data.Guide
import com.zc.hsahcguide.data.ImageStore
import com.zc.hsahcguide.data.ItemEntry
import com.zc.hsahcguide.data.ItemSeries
import com.zc.hsahcguide.data.ShareFormat
import com.zc.hsahcguide.data.ShareRequest
import com.zc.hsahcguide.data.ShareStyle
import com.zc.hsahcguide.data.ShareTarget
import com.zc.hsahcguide.data.TableDef
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * 把图鉴词条、系列、攻略、数据表画成一张可导出的长图。
 * 不依赖 Compose 截图，离线可用；图片来自本机 images/，不读取小百科资源。
 */
class ShareImageRenderer(
    private val context: Context,
    private val db: DemoDb,
    private val imageStore: ImageStore
) {
    private val paletteCache = HashMap<String, Palette>()
    private val bitmapCache = HashMap<String, Bitmap>()

    fun suggestedName(request: ShareRequest): String {
        val title = when (request.target) {
            ShareTarget.GUIDE -> db.guide(request.id)?.title ?: "攻略"
            ShareTarget.ITEM -> db.item(request.id)?.name ?: "词条"
            ShareTarget.SERIES -> db.series(request.id)?.name ?: "系列"
            ShareTarget.TABLE -> db.table(request.id)?.name ?: "数据表"
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.CHINA).format(Date())
        val safe = title.replace(Regex("""[\\/:*?"<>|\s]+"""), "_").take(40).ifBlank { "分享" }
        return "幻兽攻略_${safe}_$stamp.${request.format.ext}"
    }

    fun export(uri: Uri, request: ShareRequest): Long {
        val bitmap = render(request)
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                val format = if (request.format == ShareFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                val quality = if (request.format == ShareFormat.PNG) 100 else 92
                if (!bitmap.compress(format, quality, out)) throw IllegalStateException("图片写入失败")
            } ?: throw IllegalStateException("无法写入所选位置")
        } finally {
            bitmap.recycle()
        }
        return 0
    }

    fun render(request: ShareRequest): Bitmap {
        val palette = palette(request.style)
        val page = when (request.target) {
            ShareTarget.GUIDE -> renderGuide(request, palette)
            ShareTarget.ITEM -> renderItem(request, palette)
            ShareTarget.SERIES -> renderSeries(request.id, request, palette)
            ShareTarget.TABLE -> renderTable(request, palette)
        }
        return finish(page, request)
    }

    // ---------------- 各目标 ----------------

    private fun renderGuide(request: ShareRequest, palette: Palette): Page {
        val guide = db.guide(request.id) ?: throw IllegalArgumentException("攻略不存在")
        val page = Page(1080, palette)
        header(page)
        page.text(guide.title, 58f, palette.text, bold = true, lineHeight = 78f)
        page.gap(10f)
        val meta = listOfNotNull(
            guide.author.ifBlank { null },
            guide.gameVersion.ifBlank { null }?.let { "适用 $it" },
            folderPath(guide.folderId).ifBlank { null },
            if (guide.origin == "seed") "内置模板" else date(guide.updatedAt).takeIf { it.isNotBlank() }
        ).joinToString(" · ")
        if (meta.isNotBlank()) page.text(meta, 26f, palette.subtle, lineHeight = 36f)
        if (guide.summary.isNotBlank()) {
            page.gap(16f)
            page.text(guide.summary, 34f, palette.subtle, lineHeight = 50f)
        }
        val cover = guide.coverImageId?.let { bitmapFor(it, 1200) }
        if (cover != null) {
            page.gap(22f)
            page.cover(cover, 360f)
        }
        page.gap(20f)
        drawMarkdown(page, guide.body, palette, maxY = 13200f)
        val materials = db.materials(guide.id)
        if (materials.isNotEmpty() && page.y < 13000f) {
            page.gap(24f)
            page.line(palette.line)
            page.gap(16f)
            page.text("材料清单", 36f, palette.text, bold = true)
            materials.forEach { m ->
                if (page.y > 13200f) return@forEach
                val qty = m.qty?.let { " ×$it" } ?: ""
                page.text("[ ] ${m.name}$qty${if (m.note.isNotBlank()) "  ${m.note}" else ""}", 28f, palette.subtle, lineHeight = 40f)
            }
        }
        return page
    }

    private fun renderItem(request: ShareRequest, palette: Palette): Page {
        val item = db.item(request.id) ?: throw IllegalArgumentException("词条不存在")
        if (request.wholeSeries && item.seriesId != null) return renderSeries(item.seriesId, request, palette)
        val page = Page(1080, palette)
        header(page)
        val icon = item.iconImageId?.let { bitmapFor(it, 500) }
        page.gap(10f)
        page.centeredIcon(icon, item.name, 240f)
        page.gap(20f)
        page.text(item.name, 56f, palette.text, bold = true, lineHeight = 76f, alignCenter = true)
        val series = item.seriesId?.let { db.series(it) }
        val meta = listOfNotNull(
            series?.name,
            item.level.ifBlank { null }?.let { "等级 $it" },
            item.category.ifBlank { null }
        ).joinToString(" · ")
        if (meta.isNotBlank()) {
            page.gap(6f)
            page.text(meta, 26f, palette.subtle, lineHeight = 36f, alignCenter = true)
        }
        if (item.aliases.isNotEmpty()) {
            page.gap(6f)
            page.text("别名：${item.aliases.joinToString(" / ")}", 24f, palette.subtle, lineHeight = 34f, alignCenter = true)
        }
        val provenance = listOfNotNull(
            item.source.ifBlank { null }?.let { "来源：$it" },
            item.gameVersion.ifBlank { null }?.let { "适用：$it" },
            item.recordedOn.ifBlank { null }?.let { "记录：$it" },
            if (item.needsReview) "待核实" else null
        ).joinToString(" · ")
        if (provenance.isNotBlank()) {
            page.gap(8f)
            page.text(provenance, 23f, palette.subtle, lineHeight = 34f, alignCenter = true)
        }
        if (item.summary.isNotBlank()) {
            page.gap(18f)
            page.text(item.summary, 34f, palette.text, lineHeight = 50f)
        }
        if (item.tags.isNotEmpty()) {
            page.gap(8f)
            page.text(item.tags.joinToString("  ") { "#$it" }, 24f, palette.primary, lineHeight = 34f)
        }
        if (item.body.isNotBlank()) {
            page.gap(22f)
            page.line(palette.line)
            page.gap(16f)
            drawMarkdown(page, item.body, palette, maxY = 13200f)
        }
        return page
    }

    private fun renderSeries(seriesId: String, request: ShareRequest, palette: Palette): Page {
        val series = db.series(seriesId) ?: throw IllegalArgumentException("系列不存在")
        val items = db.items()
            .filter { it.seriesId == seriesId }
            .sortedWith(compareBy({ levelOrder(it.level) }, { it.name }))
        val page = Page(1080, palette)
        header(page)
        page.text(series.name, 62f, palette.text, bold = true, lineHeight = 82f)
        page.gap(6f)
        page.text("${items.size} 条词条 · 幻兽攻略图鉴", 26f, palette.subtle, lineHeight = 36f)
        if (series.note.isNotBlank()) {
            page.gap(12f)
            page.text(series.note, 32f, palette.subtle, lineHeight = 46f)
        }
        page.gap(20f)
        var rendered = 0
        items.forEach { item ->
            if (page.y > 13200f) return@forEach
            rendered++
            page.card {
                val top = page.y
                val icon = item.iconImageId?.let { bitmapFor(it, 260) }
                page.absIcon(icon, item.name, page.pad, top, 104f)
                page.text(item.name, 40f, palette.text, x = page.pad + 124f, width = page.contentWidth - 124f, bold = true, lineHeight = 52f)
                val meta = listOfNotNull(
                    item.level.ifBlank { null }?.let { "Lv$it" },
                    item.category.ifBlank { null },
                    item.aliases.take(2).joinToString("/").ifBlank { null }
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    page.text(meta, 24f, palette.primary, x = page.pad + 124f, width = page.contentWidth - 124f, lineHeight = 34f)
                }
                if (item.summary.isNotBlank()) {
                    page.text(item.summary, 27f, palette.subtle, x = page.pad + 124f, width = page.contentWidth - 124f, lineHeight = 40f, maxLines = 3)
                }
                if (page.y < top + 104f) page.y = top + 104f
            }
        }
        if (rendered < items.size) {
            page.gap(12f)
            page.text("本图展示前 $rendered 条，共 ${items.size} 条；其余请在 App 内查看。", 24f, palette.subtle, lineHeight = 34f)
        }
        return page
    }

    private fun renderTable(request: ShareRequest, palette: Palette): Page {
        val table = db.table(request.id) ?: throw IllegalArgumentException("数据表不存在")
        val cols = table.columns.ifEmpty { listOf("列 1") }
        val width = if (cols.size > 5) (112 + cols.size * 180).coerceIn(1080, 2300) else 1080
        val page = Page(width, palette)
        header(page)
        page.text(table.name, 58f, palette.text, bold = true, lineHeight = 78f)
        val meta = listOfNotNull(
            table.category.ifBlank { null },
            "${table.rows.size} 行 × ${cols.size} 列",
            date(table.updatedAt)
        ).joinToString(" · ")
        if (meta.isNotBlank()) {
            page.gap(6f)
            page.text(meta, 26f, palette.subtle, lineHeight = 36f)
        }
        val provenance = listOfNotNull(
            table.source.ifBlank { null }?.let { "来源：$it" },
            table.gameVersion.ifBlank { null }?.let { "适用：$it" },
            table.recordedOn.ifBlank { null }?.let { "记录：$it" },
            table.unit.ifBlank { null }?.let { "单位：$it" }
        ).joinToString(" · ")
        if (provenance.isNotBlank()) {
            page.gap(8f)
            page.text(provenance, 24f, palette.subtle, lineHeight = 34f)
        }
        if (table.description.isNotBlank()) {
            page.gap(12f)
            page.text(table.description, 32f, palette.subtle, lineHeight = 46f)
        }
        page.gap(20f)
        drawTable(page, table, palette)
        return page
    }

    // ---------------- 绘制细节 ----------------

    private fun drawMarkdown(page: Page, body: String, palette: Palette, maxY: Float) {
        val blocks = MarkdownLite.parse(body)
        blocks.forEach { block ->
            if (page.y > maxY) return
            when (block) {
                is Block.Heading -> {
                    page.gap(if (block.level <= 1) 18f else 14f)
                    val size = when (block.level) {
                        1 -> 44f
                        2 -> 38f
                        else -> 33f
                    }
                    page.text(MarkdownLite.plainInline(block.text), size, palette.text, bold = true, lineHeight = size * 1.45f)
                    page.gap(2f)
                }

                is Block.Paragraph -> {
                    page.text(MarkdownLite.plainInline(block.text), 31f, palette.text, lineHeight = 48f)
                    page.gap(8f)
                }

                is Block.Bullets -> {
                    block.items.forEach { item ->
                        page.bullet("•", MarkdownLite.plainInline(item), palette)
                    }
                    page.gap(6f)
                }

                is Block.Ordered -> {
                    block.items.forEachIndexed { index, item ->
                        page.bullet("${index + 1}.", MarkdownLite.plainInline(item), palette)
                    }
                    page.gap(6f)
                }

                is Block.Quote -> {
                    page.quote(MarkdownLite.plainInline(block.text), palette)
                }

                Block.Divider -> {
                    page.gap(10f)
                    page.line(palette.line)
                    page.gap(10f)
                }

                is Block.Image -> {
                    val bitmap = bitmapFor(block.imageId, 900)
                    if (bitmap != null) {
                        page.gap(8f)
                        page.image(bitmap, 520f)
                        if (!block.caption.isNullOrBlank()) {
                            page.gap(6f)
                            page.text(block.caption, 24f, palette.subtle, lineHeight = 34f, alignCenter = true)
                        }
                        page.gap(8f)
                    }
                }

                is Block.Video -> {
                    page.videoCard(block.title ?: "视频", palette)
                }

                is Block.Checklist -> {
                    block.items.forEach { item ->
                        page.bullet("□", MarkdownLite.plainInline(item.text), palette)
                    }
                    page.gap(6f)
                }
            }
        }
    }

    private fun drawTable(page: Page, table: TableDef, palette: Palette) {
        val cols = table.columns.ifEmpty { listOf("列 1") }
        val colWidth = page.contentWidth / cols.size
        val headerSize = if (cols.size > 7) 22f else 26f
        val cellSize = if (cols.size > 7) 20f else 24f
        val headerPaint = page.textPaint(headerSize, palette.primary, bold = true)
        val cellPaint = page.textPaint(cellSize, palette.text)
        val headerHeight = 56f
        val rowHeights = table.rows.take(240).map { row ->
            val lines = cols.indices.map { i ->
        wrap(row.getOrNull(i).orEmpty(), cellPaint, colWidth - 18f)
            }
            max(48f, lines.maxOfOrNull { it.size }?.let { it * (cellSize * 1.45f) + 20f } ?: 48f)
        }
        var total = headerHeight + rowHeights.sum()
        val maxHeight = 13200f - page.y
        if (total > maxHeight) total = maxHeight
        val top = page.y
        page.y += total
        val rows = table.rows.take(240)
        val heights = rowHeights
        page.ops.add { canvas ->
            var y = top
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.card }
            canvas.drawRoundRect(RectF(page.pad - 16f, top, page.width - page.pad + 16f, top + total), 22f, 22f, cardPaint)
            canvas.drawRect(page.pad - 16f, y, page.width - page.pad + 16f, y + headerHeight, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.headerBg })
            var x = page.pad
            cols.forEach { col ->
                val lines = wrap(col, headerPaint, colWidth - 18f).take(2)
                lines.forEachIndexed { i, line ->
                    canvas.drawText(line, x + 9f, y + 34f + i * (headerSize * 1.3f), headerPaint)
                }
                x += colWidth
            }
            y += headerHeight
            val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = palette.line
                strokeWidth = 1.5f
                style = Paint.Style.STROKE
            }
            rows.forEachIndexed { index, row ->
                if (y >= top + total) return@forEachIndexed
                val h = min(heights[index], top + total - y)
                if (index % 2 == 1) {
                    rowPaint.color = palette.rowAlt
                    canvas.drawRect(page.pad - 16f, y, page.width - page.pad + 16f, y + h, rowPaint)
                }
                var cx = page.pad
                cols.indices.forEach { c ->
                    val lines = wrap(row.getOrNull(c).orEmpty(), cellPaint, colWidth - 18f)
                    lines.forEachIndexed { i, line ->
                        val ty = y + 28f + i * (cellSize * 1.45f)
                        if (ty < y + h - 4f) canvas.drawText(line, cx + 9f, ty, cellPaint)
                    }
                    cx += colWidth
                }
                canvas.drawLine(page.pad - 16f, y, page.width - page.pad + 16f, y, gridPaint)
                y += h
            }
            var vx = page.pad
            for (i in 0..cols.size) {
                canvas.drawLine(vx, top, vx, top + total, gridPaint)
                vx += colWidth
            }
            canvas.drawLine(page.pad - 16f, top + total, page.width - page.pad + 16f, top + total, gridPaint)
        }
        if (rows.isEmpty()) {
            page.gap(16f)
            page.text("暂无数据行。打开 App 的“数据表”即可逐格填写。", 28f, palette.subtle, lineHeight = 40f, alignCenter = true)
        } else if (table.rows.size > 240) {
            page.gap(10f)
            page.text("表格较长，长图只导出前 240 行；完整内容请在 App 内查看。", 24f, palette.subtle, lineHeight = 34f)
        }
    }

    private fun finish(page: Page, request: ShareRequest): Bitmap {
        val estimated = page.y + 120f
        val height = ceil(estimated).toInt().coerceIn(600, 15000)
        if (request.watermark) {
            page.watermark(request.watermarkText.ifBlank { "幻兽攻略" }, height.toFloat())
        }
        page.footer("幻兽攻略 · 内容仅保存在本机 · ${date(System.currentTimeMillis())}")
        val realHeight = max(height, ceil(page.y + 24f).toInt()).coerceAtMost(15000)
        val bitmap = Bitmap.createBitmap(page.width, realHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(page.palette.bg)
        page.ops.forEach { it(canvas) }
        return bitmap
    }

    private fun header(page: Page) {
        page.gap(46f)
        val top = page.y
        page.text("幻兽攻略", 28f, page.palette.primary, bold = true, lineHeight = 38f)
        page.y = top
        page.text("离线整理 · 本机内容", 23f, page.palette.subtle, lineHeight = 38f, alignRight = true)
        page.gap(10f)
        page.line(page.palette.line)
        page.gap(28f)
    }

    private fun folderPath(folderId: String?): String {
        if (folderId == null) return ""
        val map = db.folders().associateBy { it.id }
        val out = ArrayList<String>()
        var cur = map[folderId]
        var guard = 0
        while (cur != null && guard++ < 20) {
            out.add(cur.name)
            cur = cur.parentId?.let { map[it] }
        }
        return out.reversed().joinToString(" / ")
    }

    private fun levelOrder(level: String): Int =
        Regex("\\d+").find(level)?.value?.toIntOrNull() ?: 9999

    private fun date(ts: Long): String =
        if (ts <= 0) "" else SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(ts))

    private fun bitmapFor(id: String, maxPx: Int): Bitmap? {
        val key = "$id@$maxPx"
        if (bitmapCache.containsKey(key)) return bitmapCache[key]
        val bitmap = imageStore.decode(id, maxPx)
        if (bitmap != null) bitmapCache[key] = bitmap
        return bitmap
    }

    private fun palette(style: ShareStyle): Palette = paletteCache.getOrPut(style.name) {
        when (style) {
            ShareStyle.QINGCI -> Palette(
                bg = Color.parseColor("#F7F5EF"),
                card = Color.parseColor("#FFFFFF"),
                headerBg = Color.parseColor("#E4EFE9"),
                rowAlt = Color.parseColor("#F2F0E9"),
                primary = Color.parseColor("#2F7D6D"),
                text = Color.parseColor("#25231E"),
                subtle = Color.parseColor("#5E5A50"),
                line = Color.parseColor("#D8D2C4")
            )

            ShareStyle.NIGHT -> Palette(
                bg = Color.parseColor("#15140F"),
                card = Color.parseColor("#1D1B16"),
                headerBg = Color.parseColor("#23443C"),
                rowAlt = Color.parseColor("#24221C"),
                primary = Color.parseColor("#7FD3C0"),
                text = Color.parseColor("#EAE6DC"),
                subtle = Color.parseColor("#C9C4B7"),
                line = Color.parseColor("#46443B")
            )

            ShareStyle.PARCHMENT -> Palette(
                bg = Color.parseColor("#F3E7CE"),
                card = Color.parseColor("#FBF3E1"),
                headerBg = Color.parseColor("#E8D5B5"),
                rowAlt = Color.parseColor("#F6EBD6"),
                primary = Color.parseColor("#8A5A2B"),
                text = Color.parseColor("#3A2E1C"),
                subtle = Color.parseColor("#6B5C43"),
                line = Color.parseColor("#D8C39C")
            )
        }
    }

    private data class Palette(
        val bg: Int,
        val card: Int,
        val headerBg: Int,
        val rowAlt: Int,
        val primary: Int,
        val text: Int,
        val subtle: Int,
        val line: Int
    )

    private class Page(val width: Int, val palette: Palette) {
        val ops = ArrayList<(Canvas) -> Unit>()
        var y = 0f
        val pad = 56f
        val contentWidth: Float get() = width - pad * 2

        fun gap(v: Float) {
            y += v
        }

        fun textPaint(size: Float, color: Int, bold: Boolean = false): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            isFakeBoldText = bold
        }

        fun text(
            text: String,
            size: Float,
            color: Int,
            x: Float = pad,
            width: Float = contentWidth,
            lineHeight: Float = size * 1.45f,
            bold: Boolean = false,
            alignCenter: Boolean = false,
            alignRight: Boolean = false,
            maxLines: Int = Int.MAX_VALUE
        ) {
            if (text.isBlank()) return
            val paint = textPaint(size, color, bold)
            paint.textAlign = when {
                alignCenter -> Paint.Align.CENTER
                alignRight -> Paint.Align.RIGHT
                else -> Paint.Align.LEFT
            }
            val drawX = when {
                alignCenter -> x + width / 2f
                alignRight -> x + width
                else -> x
            }
            val lines = wrap(text, paint, width).take(maxLines)
            val top = y
            val fm = paint.fontMetrics
            ops.add { canvas ->
                lines.forEachIndexed { index, line ->
                    val baseline = top - fm.ascent + index * lineHeight
                    canvas.drawText(line, drawX, baseline, paint)
                }
            }
            y += max(lines.size, 1) * lineHeight
        }

        fun line(color: Int, thickness: Float = 2f) {
            val top = y
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                strokeWidth = thickness
            }
            ops.add { canvas -> canvas.drawLine(pad, top, width - pad, top, paint) }
            y += thickness
        }

        fun card(block: () -> Unit) {
            val start = ops.size
            val top = y
            y += 24f
            block()
            y += 24f
            val bottom = y
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.card }
            ops.add(start) { canvas ->
                canvas.drawRoundRect(RectF(pad - 24f, top, width - pad + 24f, bottom), 28f, 28f, paint)
            }
        }

        fun bullet(marker: String, text: String, palette: Palette) {
            val paint = textPaint(31f, palette.text)
            val markerPaint = textPaint(30f, palette.primary, bold = true)
            val indent = 42f
            val lines = wrap(text, paint, contentWidth - indent)
            val top = y
            val fm = paint.fontMetrics
            ops.add { canvas ->
                canvas.drawText(marker, pad, top - fm.ascent, markerPaint)
                lines.forEachIndexed { index, line ->
                    canvas.drawText(line, pad + indent, top - fm.ascent + index * 48f, paint)
                }
            }
            y += lines.size * 48f + 2f
        }

        fun quote(text: String, palette: Palette) {
            val paint = textPaint(29f, palette.subtle)
            val lines = wrap(text, paint, contentWidth - 30f)
            val top = y
            val fm = paint.fontMetrics
            ops.add { canvas ->
                val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.primary }
                canvas.drawRoundRect(RectF(pad, top, pad + 5f, top + lines.size * 44f), 3f, 3f, bar)
                lines.forEachIndexed { index, line ->
                    canvas.drawText(line, pad + 18f, top - fm.ascent + index * 44f, paint)
                }
            }
            y += lines.size * 44f + 8f
        }

        fun image(bitmap: Bitmap, maxHeight: Float) {
            val w = contentWidth
            val scale = min(w / bitmap.width, maxHeight / bitmap.height)
            val dw = bitmap.width * scale
            val dh = bitmap.height * scale
            val x = pad + (contentWidth - dw) / 2f
            val top = y
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
            ops.add { canvas ->
                canvas.drawBitmap(bitmap, null, RectF(x, top, x + dw, top + dh), paint)
            }
            y += dh
        }

        fun cover(bitmap: Bitmap, height: Float) {
            val scale = max(contentWidth / bitmap.width, height / bitmap.height)
            val sw = contentWidth / scale
            val sh = height / scale
            val src = RectF(
                (bitmap.width - sw) / 2f,
                (bitmap.height - sh) / 2f,
                (bitmap.width + sw) / 2f,
                (bitmap.height + sh) / 2f
            )
            val dst = RectF(pad, y, width - pad, y + height)
            val top = y
            val path = Path().apply { addRoundRect(RectF(pad, top, width - pad, top + height), 24f, 24f, Path.Direction.CW) }
            val srcRect = Rect(src.left.toInt(), src.top.toInt(), src.right.toInt(), src.bottom.toInt())
            val dstRect = Rect(dst.left.toInt(), dst.top.toInt(), dst.right.toInt(), dst.bottom.toInt())
            ops.add { canvas ->
                canvas.save()
                canvas.clipPath(path)
                canvas.drawBitmap(bitmap, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
                canvas.restore()
            }
            y += height
        }

        fun centeredIcon(bitmap: Bitmap?, name: String, size: Float) {
            val top = y
            val x = (width - size) / 2f
            ops.add { canvas -> drawIcon(canvas, bitmap, name, x, top, size, palette) }
            y += size
        }

        fun absIcon(bitmap: Bitmap?, name: String, x: Float, top: Float, size: Float) {
            ops.add { canvas -> drawIcon(canvas, bitmap, name, x, top, size, palette) }
        }

        fun videoCard(title: String, palette: Palette) {
            val start = ops.size
            val top = y
            y += 24f
            text("视频 · $title", 26f, palette.text, lineHeight = 38f)
            text("在 App 内点击可播放", 22f, palette.subtle, lineHeight = 32f)
            y += 20f
            val bottom = y
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.headerBg }
            ops.add(start) { canvas ->
                canvas.drawRoundRect(RectF(pad - 16f, top, width - pad + 16f, bottom), 20f, 20f, paint)
            }
        }

        fun watermark(text: String, height: Float) {
            val paint = textPaint(38f, palette.primary, bold = true)
            paint.alpha = 20
            val stepX = paint.measureText(text) + 170f
            ops.add { canvas ->
                canvas.save()
                canvas.rotate(-28f, width / 2f, height / 2f)
                var yy = -height
                var row = 0
                while (yy < height * 1.6f) {
                    var xx = -width + (row % 2) * stepX / 2f
                    while (xx < width * 1.8f) {
                        canvas.drawText(text, xx, yy, paint)
                        xx += stepX
                    }
                    yy += 190f
                    row++
                }
                canvas.restore()
            }
        }

        fun footer(text: String) {
            gap(24f)
            line(palette.line)
            gap(16f)
            text(text, 23f, palette.subtle, lineHeight = 34f, alignCenter = true)
        }
    }

    private companion object {
        fun wrap(text: String, paint: Paint, maxWidth: Float): List<String> {
            val out = ArrayList<String>()
            text.replace("\r\n", "\n").split('\n').forEach { para ->
                if (para.isEmpty()) {
                    out.add("")
                } else {
                    var start = 0
                    while (start < para.length) {
                        var count = paint.breakText(para, start, para.length, true, maxWidth, null)
                        if (count <= 0) count = 1
                        var end = start + count
                        if (end < para.length) {
                            val space = para.lastIndexOf(' ', end - 1)
                            if (space > start + 2) end = space
                        }
                        out.add(para.substring(start, end).trim())
                        start = end
                        while (start < para.length && para[start] == ' ') start++
                    }
                }
            }
            return out.ifEmpty { listOf("") }
        }

        fun drawIcon(canvas: Canvas, bitmap: Bitmap?, name: String, x: Float, top: Float, size: Float, palette: Palette) {
            val rect = RectF(x, top, x + size, top + size)
            val clip = Path().apply { addRoundRect(rect, 26f, 26f, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
            if (bitmap != null) {
                val scale = max(size / bitmap.width, size / bitmap.height)
                val sw = size / scale
                val sh = size / scale
                val src = RectF(
                    (bitmap.width - sw) / 2f,
                    (bitmap.height - sh) / 2f,
                    (bitmap.width + sw) / 2f,
                    (bitmap.height + sh) / 2f
                )
                val srcRect = Rect(src.left.toInt(), src.top.toInt(), src.right.toInt(), src.bottom.toInt())
                val dstRect = Rect(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
                canvas.drawBitmap(bitmap, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            } else {
                canvas.drawColor(palette.headerBg)
                val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = palette.primary
                    textSize = size * 0.42f
                    isFakeBoldText = true
                    textAlign = Paint.Align.CENTER
                }
                val fm = paint.fontMetrics
                canvas.drawText(name.take(1).ifBlank { "?" }, x + size / 2f, top + size / 2f - (fm.ascent + fm.descent) / 2f, paint)
            }
            canvas.restore()
        }
    }
}