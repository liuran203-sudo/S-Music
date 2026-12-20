package com.smusic.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class AppStore(context: Context) {
    private val prefs = context.getSharedPreferences("smusic_store", Context.MODE_PRIVATE)

    fun loadSongs(key: String): List<Song> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching { Song.listFromJson(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveSongs(key: String, songs: List<Song>) {
        prefs.edit().putString(key, Song.listToJson(songs).toString()).apply()
    }

    fun loadPlaylists(): List<Playlist> {
        val raw = prefs.getString(KEY_PLAYLISTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val out = mutableListOf<Playlist>()
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { out.add(Playlist.fromJson(it)) }
            }
            out
        }.getOrDefault(emptyList())
    }

    fun savePlaylists(playlists: List<Playlist>) {
        val arr = JSONArray()
        playlists.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_PLAYLISTS, arr.toString()).apply()
    }

    fun loadSources(): List<UserSource> {
        val raw = prefs.getString(KEY_SOURCES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val out = mutableListOf<UserSource>()
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { out.add(UserSource.fromJson(it)) }
            }
            out
        }.getOrDefault(emptyList())
    }

    fun saveSources(sources: List<UserSource>) {
        val arr = JSONArray()
        sources.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_SOURCES, arr.toString()).apply()
    }

    fun loadStringList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching { JSONArray(raw).toStringList() }.getOrDefault(emptyList())
    }

    fun saveStringList(key: String, list: List<String>) {
        prefs.edit().putString(key, JSONArray(list).toString()).apply()
    }

    var activeSourceId: String?
        get() = prefs.getString(KEY_ACTIVE_SOURCE, null)
        set(value) {
            prefs.edit().putString(KEY_ACTIVE_SOURCE, value).apply()
        }

    var defaultQuality: String
        get() = prefs.getString(KEY_DEFAULT_QUALITY, Quality.Q128.key) ?: Quality.Q128.key
        set(value) {
            prefs.edit().putString(KEY_DEFAULT_QUALITY, value).apply()
        }

    var builtInSeeded: Boolean
        get() = prefs.getBoolean(KEY_SEEDED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_SEEDED, value).apply()
        }

    var uiStyle: String
        get() {
            if (!prefs.getBoolean(KEY_UI_STYLE_V3, false)) return UiStyle.DEFAULT.key
            // 旧版本保存的 LX 风格已移除，统一回落到默认风格
            return UiStyle.of(prefs.getString(KEY_UI_STYLE, UiStyle.DEFAULT.key)).key
        }
        set(value) {
            prefs.edit()
                .putString(KEY_UI_STYLE, value)
                .putBoolean(KEY_UI_STYLE_V3, true)
                .apply()
        }

    /** 液态玻璃开关：独立于界面风格，可叠加到 Material 3 / Miuix / COUI 任意风格之上。 */
    var liquidGlass: Boolean
        get() = prefs.getBoolean(KEY_LIQUID_GLASS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_LIQUID_GLASS, value).apply()
        }

    /** 胶囊模式：底栏变为悬浮胶囊（可左右拖动切换），默认开启。 */
    var capsuleDock: Boolean
        get() = prefs.getBoolean(KEY_CAPSULE_DOCK, true)
        set(value) {
            prefs.edit().putBoolean(KEY_CAPSULE_DOCK, value).apply()
        }

    /** 3.2.1 起移除 LX 风格，默认改为 Material 3，旧皮肤选择只迁移一次。 */
    fun ensureUiStyleMigrated() {
        if (!prefs.getBoolean(KEY_UI_STYLE_V3, false)) {
            prefs.edit()
                .putString(KEY_UI_STYLE, UiStyle.DEFAULT.key)
                .putBoolean(KEY_UI_STYLE_V3, true)
                .apply()
        }
        // 3.4 起「液态玻璃」不再是独立风格：旧选择迁移为 Material 3 + 打开液态玻璃开关
        if (prefs.getString(KEY_UI_STYLE, null) == UiStyle.LEGACY_LIQUID_KEY) {
            prefs.edit()
                .putString(KEY_UI_STYLE, UiStyle.MATERIAL.key)
                .putBoolean(KEY_LIQUID_GLASS, true)
                .apply()
        }
    }

    var resolveMode: String
        get() = prefs.getString(KEY_RESOLVE_MODE, ResolveMode.AUTO.key) ?: ResolveMode.AUTO.key
        set(value) {
            prefs.edit().putString(KEY_RESOLVE_MODE, value).apply()
        }

    var allowMatch: Boolean
        get() = prefs.getBoolean(KEY_ALLOW_MATCH, true)
        set(value) {
            prefs.edit().putBoolean(KEY_ALLOW_MATCH, value).apply()
        }

    companion object {
        const val KEY_UI_STYLE = "ui_style"
        const val KEY_UI_STYLE_V3 = "ui_style_v3"
        const val KEY_LIQUID_GLASS = "liquid_glass_enabled"
        const val KEY_CAPSULE_DOCK = "capsule_dock_enabled"
        const val KEY_RESOLVE_MODE = "resolve_mode"
        const val KEY_ALLOW_MATCH = "allow_match"
        const val KEY_FAVORITES = "favorites"
        const val KEY_HISTORY = "history"
        const val KEY_PLAYLISTS = "playlists"
        const val KEY_SOURCES = "sources"
        const val KEY_ACTIVE_SOURCE = "active_source"
        const val KEY_DEFAULT_QUALITY = "default_quality"
        const val KEY_SEARCH_HISTORY = "search_history"
        const val KEY_SEEDED = "builtin_seeded"
    }
}
