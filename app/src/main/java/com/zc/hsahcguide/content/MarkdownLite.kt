package com.zc.hsahcguide.content

import com.zc.hsahcguide.data.LinkRef
import java.security.MessageDigest
import java.util.UUID

sealed interface Block {
    data class Heading(val level: Int, val text: String) : Block
    data class Paragraph(val text: String) : Block
    data class Bullets(val items: List<String>) : Block
    data class Ordered(val items: List<String>, val keys: List<String> = emptyList()) : Block
    data class Quote(val text: String) : Block
    data object Divider : Block
    data class Image(val imageId: String, val caption: String?) : Block
    data class Video(val videoId: String, val title: String?) : Block
    data class Checklist(val items: List<CheckItem>) : Block
}

data class CheckItem(val key: String, val text: String, val legacy: String? = null)
data class HeadingRef(val blockIndex: Int, val level: Int, val text: String)

// Store offsets, not a second mutable representation. Untouched source (including CRLF) stays intact.
data class GuideLine(val start: Int, val raw: String, val kind: String, val value: String, val prefix: String, val suffix: String) {
    val end get() = start + raw.length
    fun edit(body: String, text: String) = body.replaceRange(start, end, text)
    fun swap(body: String, other: GuideLine): String = if (start > other.start) other.swap(body, this)
        else other.edit(body, raw).replaceRange(start, end, other.raw)
}

object MarkdownLite {
    const val MATERIALS = "<!--guide-materials-->"
    private val heading = Regex("""^(#{1,3}\s+)(.*)$""")
    private val check = Regex("""^(- \[[ xX]\]\s*)(.*)$""")
    private val bullet = Regex("""^(-\s+)(.*)$""")
    private val ordered = Regex("""^(\d+\.\s+)(.*)$""")
    private val quote = Regex("""^(>\s?)(.*)$""")
    private val divider = Regex("""^-{3,}$""")
    private val image = Regex("""^!\[\[img:([A-Fa-f0-9]{64})(?:\|([^\]\n]*))?\]\]$""")
    private val video = Regex("""^!\[\[vid:([A-Za-z0-9_\-]+)(?:\|([^\]\n]*))?\]\]$""")
    val LINK = Regex("""\[\[(item|series|chain|table|guide|term):([A-Za-z0-9_\-:.]+)(?:\|([^\]\n]*))?\]\]""")
    private val imageId = Regex("""!\[\[img:([A-Fa-f0-9]{64})""")
    private val videoId = Regex("""!\[\[vid:([A-Za-z0-9_\-]+)""")
    private val marker = Regex("""\s*<!--step:([a-zA-Z0-9_-]{1,80})-->\s*$""")
    fun stepMarker() = " <!--step:${UUID.randomUUID()}-->"
    fun label(text: String) = text.replace(']', '］').replace('\n', ' ').replace('\r', ' ')

    fun sourceLines(body: String): List<GuideLine> = buildList {
        var start = 0
        for (line in body.split('\n')) {
            val raw = line.removeSuffix("\r")
            val offset = start
            start += line.length + 1
            if (raw.isBlank()) continue
            fun part(kind: String, value: String = raw, prefix: String = "", suffix: String = "") {
                add(GuideLine(offset, raw, kind, value, prefix, suffix))
            }
            val media = image.matchEntire(raw.trim()) ?: video.matchEntire(raw.trim())
            when {
                raw.trim() == MATERIALS -> part("材料清单")
                divider.matches(raw.trim()) -> part("分割线")
                media != null -> part(if (raw.trim().startsWith("![[img:")) "图片" else "视频",
                    media.groupValues[2], raw.substringBefore(':') + ":${media.groupValues[1]}|", "]]" )
                LINK.matches(raw) -> {
                    val link = LINK.matchEntire(raw)!!.groupValues
                    part("资料引用", link[3], "[[${link[1]}:${link[2]}|", "]]" )
                }
                else -> {
                    val match = heading.matchEntire(raw) ?: check.matchEntire(raw) ?: ordered.matchEntire(raw)
                        ?: bullet.matchEntire(raw) ?: quote.matchEntire(raw)
                    if (match == null) part("段落") else {
                        val kind = when {
                            raw.startsWith('#') -> "标题"
                            check.matches(raw) -> "清单"
                            raw.startsWith('-') -> "列表"
                            raw.startsWith('>') -> "提示"
                            else -> "步骤"
                        }
                        val content = match.groupValues[2]
                        val suffix = if (kind == "清单" || kind == "步骤") marker.find(content)?.value.orEmpty() else ""
                        part(kind, content.removeSuffix(suffix), match.groupValues[1], suffix)
                    }
                }
            }
        }
    }

    fun parse(markdown: String): List<Block> {
        val lines = sourceLines(markdown)
        val out = ArrayList<Block>()
        val seen = HashMap<String, Int>()
        var seq = 0
        var i = 0
        while (i < lines.size) {
            val line = lines[i++]
            val kind = line.kind
            val group = mutableListOf(line)
            if (kind in listOf("段落", "清单", "步骤", "列表", "提示")) {
                while (i < lines.size && lines[i].kind == kind &&
                    markdown.substring(group.last().end, lines[i].start) in listOf("\n", "\r\n")) group.add(lines[i++])
            }
            fun key(row: GuideLine): String {
                val explicit = marker.find(row.suffix)?.groupValues?.get(1)
                val base = explicit?.let { "id:$it" } ?: "${row.kind}:${digest(row.value)}"
                val n = seen[base] ?: 0
                seen[base] = n + 1
                return "$base:$n"
            }
            when (kind) {
                "标题" -> out.add(Block.Heading(line.prefix.trim().length, line.value.trim()))
                "图片" -> out.add(Block.Image(line.prefix.substringAfter(':').removeSuffix("|"), line.value.ifBlank { null }))
                "视频" -> out.add(Block.Video(line.prefix.substringAfter(':').removeSuffix("|"), line.value.ifBlank { null }))
                "分割线" -> out.add(Block.Divider)
                "列表" -> out.add(Block.Bullets(group.map { it.value }))
                "步骤" -> out.add(Block.Ordered(group.map { it.value }, group.map { key(it) }))
                "清单" -> out.add(Block.Checklist(group.map {
                    val old = if (it.value.isBlank()) null else "${digest(it.value)}#${seq++}"
                    CheckItem(key(it), it.value.trim(), old)
                }))
                "提示" -> out.add(Block.Quote(group.joinToString("\n") { it.value }))
                "材料清单" -> out.add(Block.Paragraph(MATERIALS))
                else -> out.add(Block.Paragraph(group.joinToString("\n") { it.raw }.trim()))
            }
        }
        return out
    }

    // Only look up positional 1.1 keys against the original text, before changing its order.
    fun stableChecks(body: String, values: Map<String, Boolean>): Map<String, Boolean> {
        if (values.keys.none { '#' in it }) return values
        val result = values.toMutableMap()
        parse(body).filterIsInstance<Block.Checklist>().flatMap { it.items }.forEach { item ->
            item.legacy?.let { old -> result.remove(old)?.let { result.putIfAbsent(item.key, it) } }
        }
        return result.filterKeys { '#' !in it }
    }

    fun headings(blocks: List<Block>): List<HeadingRef> = blocks.mapIndexedNotNull { i, b ->
        if (b is Block.Heading) HeadingRef(i, b.level, plainInline(b.text)) else null
    }
    fun extractLinks(body: String): List<LinkRef> = LINK.findAll(body).map {
        LinkRef(it.groupValues[1], it.groupValues[2], it.groupValues[3])
    }.toList()
    fun extractImageIds(body: String) = imageId.findAll(body).map { it.groupValues[1] }.distinct().toList()
    fun extractVideoIds(body: String) = videoId.findAll(body).map { it.groupValues[1] }.distinct().toList()
    fun defaultLabel(type: String, id: String): String = when (type) {
        "item" -> "图鉴词条 #$id"
        "series", "chain" -> "图鉴系列 #$id"
        "guide" -> "攻略"
        "term" -> "术语"
        else -> id
    }
    fun plainInline(text: String): String {
        if (text == MATERIALS) return ""
        var out = LINK.replace(text) { m -> m.groupValues[3].ifBlank { defaultLabel(m.groupValues[1], m.groupValues[2]) } }
        out = out.replace(Regex("""\*\*([^*]+)\*\*"""), "$1")
        out = out.replace(Regex("""\*([^*]+)\*"""), "$1")
        return out.replace(Regex("""`([^`]+)`"""), "$1")
    }
    private fun digest(text: String) = MessageDigest.getInstance("SHA-256").digest(text.trim().toByteArray())
        .take(8).joinToString("") { "%02x".format(it) }
}
