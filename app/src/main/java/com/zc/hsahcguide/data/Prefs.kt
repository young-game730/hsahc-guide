package com.zc.hsahcguide.data

import android.content.Context
import com.google.gson.Gson

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("guide_demo_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    var themeMode: String
        get() = sp.getString("theme", "system") ?: "system"
        set(value) = sp.edit().putString("theme", value).apply()

    var readingFont: Float
        get() = sp.getFloat("font", 16f)
        set(value) = sp.edit().putFloat("font", value).apply()

    var lastBackupAt: Long
        get() = sp.getLong("last_backup", 0L)
        set(value) = sp.edit().putLong("last_backup", value).apply()

    var backgroundImageId: String?
        get() = sp.getString("bg_image", null)
        set(value) = sp.edit().putString("bg_image", value).apply()

    var backgroundDim: Int
        get() = sp.getInt("bg_dim", 45)
        set(value) = sp.edit().putInt("bg_dim", value.coerceIn(0, 80)).apply()

    var iconAlias: String
        get() = sp.getString("icon_alias", "com.zc.hsahcguide.AliasDefault") ?: ""
        set(value) = sp.edit().putString("icon_alias", value).apply()

    var watermarkOn: Boolean
        get() = sp.getBoolean("wm_on", true)
        set(value) = sp.edit().putBoolean("wm_on", value).apply()

    var watermarkText: String
        get() = sp.getString("wm_text", "幻兽攻略") ?: "幻兽攻略"
        set(value) = sp.edit().putString("wm_text", value).apply()

    var mergeRule: String
        get() = sp.getString("merge_rule", "5") ?: "5"
        set(value) = sp.edit().putString("merge_rule", value).apply()

    var wikiSeedVersion: Int
        get() = sp.getInt("wiki_seed_version", 0)
        set(value) = sp.edit().putInt("wiki_seed_version", value).apply()

    var searches: List<String>
        get() = runCatching {
            gson.fromJson(sp.getString("searches", "[]"), Array<String>::class.java)?.toList() ?: emptyList()
        }.getOrDefault(emptyList())
        set(value) = sp.edit().putString("searches", gson.toJson(value.take(10))).apply()

    fun addSearch(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        searches = (listOf(q) + searches.filter { it != q }).take(10)
    }

    fun clearSearches() {
        searches = emptyList()
    }

    fun toSettingsFile(): SettingsFile = SettingsFile(
        themeMode = themeMode,
        readingFont = readingFont,
        backgroundImageId = backgroundImageId,
        backgroundDim = backgroundDim,
        iconAlias = iconAlias,
        watermarkOn = watermarkOn,
        watermarkText = watermarkText
    )

    fun applySettings(s: SettingsFile) {
        themeMode = s.themeMode
        readingFont = s.readingFont
        backgroundImageId = s.backgroundImageId
        backgroundDim = s.backgroundDim
        watermarkOn = s.watermarkOn
        watermarkText = s.watermarkText
        if (s.iconAlias.isNotBlank()) iconAlias = s.iconAlias
    }
}