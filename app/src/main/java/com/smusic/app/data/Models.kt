package com.smusic.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class Platform(val key: String, val label: String, val shortLabel: String, val colorArgb: Long) {
    TX("tx", "QQ音乐", "QQ", 0xFF2DBE7E),
    WY("wy", "网易云音乐", "网易", 0xFFE5484D),
    KG("kg", "酷狗音乐", "酷狗", 0xFF3B82F6),
    KW("kw", "酷我音乐", "酷我", 0xFFF59E0B),
    MG("mg", "咪咕音乐", "咪咕", 0xFFEF4444);

    companion object {
        val searchable: List<Platform> = listOf(TX, WY, KG, KW)
        fun of(key: String): Platform? = entries.firstOrNull { it.key == key }
        fun labelOf(key: String): String = of(key)?.label ?: key.uppercase()
    }
}

enum class Quality(val key: String, val label: String, val shortLabel: String) {
    Q128("128k", "标准 128K", "标准"),
    Q320("320k", "高品质 320K", "高品质"),
    FLAC("flac", "无损 FLAC", "无损"),
    FLAC24("flac24bit", "Hi-Res 24bit", "Hi-Res");

    companion object {
        fun of(key: String): Quality? = entries.firstOrNull { it.key == key }
        val order = listOf(Q128, Q320, FLAC, FLAC24)
    }
}

data class QualityType(
    val type: String,
    val size: String = "",
    val hash: String = ""
)

data class Song(
    val source: String,
    val songmid: String,
    val name: String,
    val singer: String,
    val albumName: String = "",
    val albumId: String = "",
    val songId: String = "",
    val strMediaMid: String = "",
    val albumMid: String = "",
    val hash: String = "",
    val copyrightId: String = "",
    val interval: String = "",
    val durationSec: Int = 0,
    val img: String = "",
    val types: List<QualityType> = emptyList()
) {
    val id: String get() = "${source}_$songmid"
    val platform: Platform? get() = Platform.of(source)

    val qualityBadge: String?
        get() = when {
            types.any { it.type == "flac24bit" } -> "Hi-Res"
            types.any { it.type == "flac" } -> "SQ"
            types.any { it.type == "320k" } -> "HQ"
            else -> null
        }

    fun hashFor(quality: String): String =
        types.firstOrNull { it.type == quality && it.hash.isNotBlank() }?.hash ?: hash

    fun toJson(): JSONObject = JSONObject().apply {
        put("source", source)
        put("songmid", songmid)
        put("name", name)
        put("singer", singer)
        put("albumName", albumName)
        put("albumId", albumId)
        put("songId", songId)
        put("strMediaMid", strMediaMid)
        put("albumMid", albumMid)
        put("hash", hash)
        put("copyrightId", copyrightId)
        put("interval", interval)
        put("durationSec", durationSec)
        put("img", img)
        put("types", JSONArray().apply {
            types.forEach { t ->
                put(JSONObject().put("type", t.type).put("size", t.size).put("hash", t.hash))
            }
        })
    }

    /** 序列化为落雪音乐（LX Music）自定义音源可识别的 musicInfo 对象。 */
    fun toLxJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("singer", singer)
        put("source", source)
        put("songmid", songmid)
        put("songId", songId.toLongOrNull() ?: songId)
        put("albumName", albumName)
        put("albumId", albumId)
        put("albumMid", albumMid)
        put("strMediaMid", strMediaMid)
        put("hash", hash)
        put("copyrightId", copyrightId)
        put("interval", interval)
        put("img", img)
        put("lrc", JSONObject.NULL)
        put("otherSource", JSONObject.NULL)
        put("typeUrl", JSONObject())
        put("types", JSONArray().apply {
            types.forEach { t ->
                put(JSONObject().put("type", t.type).put("size", t.size).put("hash", t.hash))
            }
        })
        put("_types", JSONObject().apply {
            types.forEach { t ->
                put(t.type, JSONObject().put("size", t.size).put("hash", t.hash))
            }
        })
    }

    companion object {
        fun fromJson(o: JSONObject): Song {
            val types = mutableListOf<QualityType>()
            o.optJSONArray("types")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val t = arr.optJSONObject(i) ?: continue
                    types.add(
                        QualityType(
                            type = t.optString("type"),
                            size = t.optString("size"),
                            hash = t.optString("hash")
                        )
                    )
                }
            }
            return Song(
                source = o.optString("source", "tx"),
                songmid = o.optString("songmid"),
                name = o.optString("name"),
                singer = o.optString("singer"),
                albumName = o.optString("albumName"),
                albumId = o.optString("albumId"),
                songId = o.optString("songId"),
                strMediaMid = o.optString("strMediaMid"),
                albumMid = o.optString("albumMid"),
                hash = o.optString("hash"),
                copyrightId = o.optString("copyrightId"),
                interval = o.optString("interval"),
                durationSec = o.optInt("durationSec"),
                img = o.optString("img"),
                types = types
            )
        }

        fun listToJson(songs: List<Song>): JSONArray = JSONArray().apply { songs.forEach { put(it.toJson()) } }

        fun listFromJson(arr: JSONArray?): List<Song> {
            if (arr == null) return emptyList()
            val list = mutableListOf<Song>()
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { list.add(fromJson(it)) }
            }
            return list
        }
    }
}

data class SourceSupport(
    val actions: List<String> = listOf("musicUrl"),
    val qualitys: List<String> = emptyList()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("actions", JSONArray(actions))
        put("qualitys", JSONArray(qualitys))
    }

    companion object {
        fun fromJson(o: JSONObject): SourceSupport = SourceSupport(
            actions = o.optJSONArray("actions").toStringList().ifEmpty { listOf("musicUrl") },
            qualitys = o.optJSONArray("qualitys").toStringList()
        )
    }
}

data class UserSource(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val version: String = "",
    val author: String = "",
    val homepage: String = "",
    val script: String,
    val builtIn: Boolean = false,
    val supported: Map<String, SourceSupport> = emptyMap()
) {
    fun platformKeys(): List<String> = supported.keys.filter { Platform.of(it) != null }
        .sortedBy { key -> Platform.entries.indexOfFirst { it.key == key } }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("description", description)
        put("version", version)
        put("author", author)
        put("homepage", homepage)
        put("script", script)
        put("builtIn", builtIn)
        put("supported", JSONObject().apply {
            supported.forEach { (k, v) -> put(k, v.toJson()) }
        })
    }

    companion object {
        fun fromJson(o: JSONObject): UserSource {
            val sup = mutableMapOf<String, SourceSupport>()
            o.optJSONObject("supported")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    obj.optJSONObject(k)?.let { sup[k] = SourceSupport.fromJson(it) }
                }
            }
            return UserSource(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                name = o.optString("name", "未命名音源"),
                description = o.optString("description"),
                version = o.optString("version"),
                author = o.optString("author"),
                homepage = o.optString("homepage"),
                script = o.optString("script"),
                builtIn = o.optBoolean("builtIn", false),
                supported = sup
            )
        }
    }
}

data class Playlist(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val songs: List<Song> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("createdAt", createdAt)
        put("songs", Song.listToJson(songs))
    }

    companion object {
        fun fromJson(o: JSONObject): Playlist = Playlist(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            name = o.optString("name", "未命名歌单"),
            songs = Song.listFromJson(o.optJSONArray("songs")),
            createdAt = o.optLong("createdAt", System.currentTimeMillis())
        )
    }
}

data class LyricInfo(
    val lyric: String,
    val tlyric: String = "",
    val rlyric: String = "",
    val lxlyric: String = ""
)

data class LrcLine(
    val timeMs: Long,
    val text: String,
    val translation: String = ""
)

sealed interface EngineState {
    data object Idle : EngineState
    data class Loading(val sourceId: String, val name: String) : EngineState
    data class Ready(val sourceId: String, val name: String, val supported: Map<String, SourceSupport>) : EngineState
    data class Error(val sourceId: String, val name: String, val message: String) : EngineState
}

fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    val out = ArrayList<String>(length())
    for (i in 0 until length()) {
        val s = optString(i, "")
        if (s.isNotEmpty()) out.add(s)
    }
    return out
}

fun formatSeconds(sec: Long): String {
    if (sec <= 0) return "00:00"
    val m = sec / 60
    val s = sec % 60
    return "%02d:%02d".format(m, s)
}

fun formatPlayTime(seconds: Int): String = formatSeconds(seconds.toLong())

fun formatSize(bytes: Long): String = when {
    bytes <= 0L -> ""
    bytes >= 1024L * 1024L -> "%.1fMB".format(bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> "%.1fKB".format(bytes / 1024.0)
    else -> "${bytes}B"
}
