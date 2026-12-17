package com.zc.hsahcguide.content

import com.zc.hsahcguide.data.Guide
import com.zc.hsahcguide.data.GuideHit
import com.zc.hsahcguide.data.GlossaryTerm
import com.zc.hsahcguide.data.ItemEntry
import com.zc.hsahcguide.data.ItemHit
import com.zc.hsahcguide.data.ItemSeries
import com.zc.hsahcguide.data.SearchResults
import com.zc.hsahcguide.data.SeriesHit
import com.zc.hsahcguide.data.TableDef
import com.zc.hsahcguide.data.TableHit
import com.zc.hsahcguide.data.TermHit
import java.text.Normalizer

object Search {
    fun tokenize(input: String): List<String> {
        val s = Normalizer.normalize(input, Normalizer.Form.NFKC).lowercase()
        val out = LinkedHashSet<String>()
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            when {
                Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN -> {
                    var j = i
                    val run = StringBuilder()
                    while (j < s.length) {
                        val c = s.codePointAt(j)
                        if (Character.UnicodeScript.of(c) != Character.UnicodeScript.HAN) break
                        run.appendCodePoint(c)
                        j += Character.charCount(c)
                    }
                    val text = run.toString()
                    if (text.length == 1) {
                        out.add(text)
                    } else {
                        for (k in 0 until text.length - 1) out.add(text.substring(k, k + 2))
                    }
                    i = j
                }

                Character.isLetterOrDigit(cp) -> {
                    var j = i
                    val word = StringBuilder()
                    while (j < s.length) {
                        val c = s.codePointAt(j)
                        if (!Character.isLetterOrDigit(c)) break
                        word.appendCodePoint(c)
                        j += Character.charCount(c)
                    }
                    out.add(word.toString())
                    i = j
                }

                else -> i += Character.charCount(cp)
            }
        }
        return out.toList()
    }

    fun search(
        query: String,
        guides: List<Guide>,
        terms: List<GlossaryTerm>,
        items: List<ItemEntry> = emptyList(),
        tables: List<TableDef> = emptyList(),
        series: List<ItemSeries> = emptyList(),
        folderNameOf: (String?) -> String = { "" },
        seriesNameOf: (String?) -> String = { "" }
    ): SearchResults {
        val q = query.trim()
        if (q.isEmpty()) return SearchResults()
        val tokens = tokenize(q)
        if (tokens.isEmpty()) return SearchResults(query = q)
        val ql = q.lowercase()

        val guideHits = guides.asSequence()
            .filter { !it.draft }
            .mapNotNull { g ->
                val title = g.title.lowercase()
                val summary = g.summary.lowercase()
                val tags = g.tags.joinToString(" ").lowercase()
                val author = g.author.lowercase()
                val folder = folderNameOf(g.folderId).lowercase()
                val body = g.body.lowercase()
                val hay = "$title\n$summary\n$tags\n$author\n$folder\n$body"
                if (!tokens.all { hay.contains(it) }) return@mapNotNull null
                var score = 0
                if (title.contains(ql)) score += 40
                score += tokens.count { title.contains(it) } * 8
                score += tokens.count { tags.contains(it) } * 5
                score += tokens.count { folder.contains(it) } * 6
                score += tokens.count { summary.contains(it) } * 3
                score += tokens.count { author.contains(it) } * 2
                score += tokens.count { body.contains(it) } * 1
                if (g.favorite) score += 2
                if (g.featured) score += 3
                GuideHit(g, score, snippet(g.summary.ifBlank { g.body }, tokens))
            }
            .sortedByDescending { it.score }
            .toList()

        val termHits = terms.asSequence()
            .mapNotNull { t ->
                val term = t.term.lowercase()
                val aliases = t.aliases.joinToString(" ").lowercase()
                val body = t.body.lowercase()
                val hay = "$term\n$aliases\n$body"
                if (!tokens.all { hay.contains(it) }) return@mapNotNull null
                var score = 0
                if (term == ql) score += 60
                if (term.contains(ql)) score += 30
                score += tokens.count { term.contains(it) } * 10
                score += tokens.count { aliases.contains(it) } * 6
                score += tokens.count { body.contains(it) } * 2
                TermHit(t, score, snippet(t.body, tokens))
            }
            .sortedByDescending { it.score }
            .toList()

        val itemHits = items.asSequence()
            .mapNotNull { item ->
                val name = item.name.lowercase()
                val aliases = item.aliases.joinToString(" ").lowercase()
                val tags = item.tags.joinToString(" ").lowercase()
                val seriesName = seriesNameOf(item.seriesId).lowercase()
                val summary = item.summary.lowercase()
                val body = item.body.lowercase()
                val hay = "$name\n$aliases\n$tags\n$seriesName\n$item.level\n$item.category\n$summary\n$body"
                if (!tokens.all { hay.contains(it) }) return@mapNotNull null
                var score = 0
                if (name == ql) score += 60
                if (name.contains(ql)) score += 30
                score += tokens.count { name.contains(it) } * 10
                score += tokens.count { aliases.contains(it) } * 7
                score += tokens.count { seriesName.contains(it) } * 4
                score += tokens.count { tags.contains(it) } * 4
                score += tokens.count { summary.contains(it) } * 2
                score += tokens.count { body.contains(it) }
                if (item.favorite) score += 2
                ItemHit(item, score, snippet(item.summary.ifBlank { item.body }, tokens))
            }
            .sortedByDescending { it.score }
            .toList()

        val tableHits = tables.asSequence()
            .mapNotNull { table ->
                val cells = table.rows.flatten().joinToString(" ")
                val hay = "${table.name}\n${table.category}\n${table.description}\n${table.columns.joinToString(" ")}\n$cells".lowercase()
                if (!tokens.all { hay.contains(it) }) return@mapNotNull null
                var score = 0
                if (table.name.lowercase() == ql) score += 50
                score += tokens.count { table.name.lowercase().contains(it) } * 10
                score += tokens.count { table.category.lowercase().contains(it) } * 5
                score += tokens.count { table.description.lowercase().contains(it) } * 3
                score += tokens.count { cells.lowercase().contains(it) } * 2
                if (table.favorite) score += 2
                TableHit(table, score, snippet(table.description.ifBlank { cells }, tokens))
            }
            .sortedByDescending { it.score }
            .toList()

        val seriesHits = series.asSequence()
            .mapNotNull { s ->
                val hay = "${s.name}\n${s.note}".lowercase()
                if (!tokens.all { hay.contains(it) }) return@mapNotNull null
                var score = 0
                if (s.name.lowercase() == ql) score += 50
                score += tokens.count { s.name.lowercase().contains(it) } * 10
                score += tokens.count { s.note.lowercase().contains(it) } * 3
                SeriesHit(s, score, snippet(s.note, tokens))
            }
            .sortedByDescending { it.score }
            .toList()

        return SearchResults(query = q, guides = guideHits, terms = termHits, items = itemHits, tables = tableHits, series = seriesHits)
    }

    fun snippet(text: String, tokens: List<String>, radius: Int = 36): String {
        val flat = text.replace(Regex("\\s+"), " ").trim()
        if (flat.isEmpty()) return ""
        val lower = flat.lowercase()
        val hit = tokens.map { lower.indexOf(it) }.filter { it >= 0 }.minOrNull() ?: 0
        val start = (hit - radius).coerceAtLeast(0)
        val end = (hit + radius + 20).coerceAtMost(flat.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < flat.length) "…" else ""
        return prefix + flat.substring(start, end) + suffix
    }

    fun highlightRanges(text: String, tokens: List<String>): List<IntRange> {
        val lower = text.lowercase()
        val ranges = ArrayList<IntRange>()
        tokens.forEach { token ->
            if (token.length < 1) return@forEach
            var from = 0
            while (true) {
                val idx = lower.indexOf(token, from)
                if (idx < 0) break
                ranges.add(idx until idx + token.length)
                from = idx + token.length
            }
        }
        if (ranges.isEmpty()) return emptyList()
        val sorted = ranges.sortedBy { it.first }
        val merged = ArrayList<IntRange>()
        var start = sorted.first().first
        var end = sorted.first().last
        sorted.drop(1).forEach { r ->
            if (r.first <= end + 1) {
                end = maxOf(end, r.last)
            } else {
                merged.add(start..end)
                start = r.first
                end = r.last
            }
        }
        merged.add(start..end)
        return merged
    }
}