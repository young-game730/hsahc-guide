package com.zc.hsahcguide.data

import android.content.Context
import com.google.gson.Gson

data class SeedPayload(
    val folders: List<GuideFolder> = emptyList(),
    val guides: List<SeedGuide> = emptyList(),
    val terms: List<GlossaryTerm> = emptyList()
)

object SeedData {
    private val gson = Gson()

    fun load(context: Context): SeedPayload {
        val folders = runCatching {
            gson.fromJson(read(context, "demo/folders.json"), FoldersFile::class.java)?.folders ?: emptyList()
        }.getOrDefault(emptyList())
        val guides = runCatching {
            gson.fromJson(read(context, "demo/guides.json"), SeedBundle::class.java)?.guides ?: emptyList()
        }.getOrDefault(emptyList())
        val terms = runCatching {
            gson.fromJson(read(context, "demo/glossary.json"), GlossaryBundle::class.java)?.terms ?: emptyList()
        }.getOrDefault(emptyList())
        return SeedPayload(folders = folders, guides = guides, terms = terms)
    }

    private fun read(context: Context, path: String): String =
        context.assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
}