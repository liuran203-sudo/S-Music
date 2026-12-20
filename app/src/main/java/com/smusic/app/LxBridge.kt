package com.smusic.app

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.smusic.app.data.DirectResolver
import com.smusic.app.data.MusicRepository
import com.smusic.app.data.Platform
import com.smusic.app.data.PlaybackResolved
import com.smusic.app.data.PlatformApis
import com.smusic.app.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import yos.music.player.code.MediaController
import yos.music.player.data.repositories.KugouSearchSong
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * S-Music 桥接层：把旧的 LX 多音源 / 多平台直连解析引擎（[MusicRepository]）接入 Sonify 基座的
 * 酷狗在线播放链路。
 *
 * Sonify 原生的在线解析依赖酷狗账号登录（未登录直接抛 KugouNotLoggedInException）。
 * 这里维护一份「hash → 歌曲元数据 / 完整 Song」的登记表：
 *  - 酷狗搜索/队列里的歌：记录 歌名/歌手/时长/封面，解析失败时按元数据去多平台匹配同曲；
 *  - LX 搜索出来的歌：hash 以 "lx" 开头，直接保存完整 Song，解析时原样走 LX 引擎；
 *  - 解析成功后若发生跨平台匹配，弹出提示并把播放条目的 歌名/歌手/封面/平台 换成匹配到的实际歌曲。
 */
object LxBridge {

    private const val PREFS = "smusic_lx_bridge"
    private const val KEY_META = "meta_v1"
    private const val MAX_META = 800
    private const val CACHE_TTL_MS = 5 * 60 * 1000L

    data class Meta(
        val hash: String,
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val durationMs: Long = 0L,
        val artwork: String = "",
        val platform: String = "",
        val songJson: String = ""
    ) {
        fun toJson(): JSONObject = JSONObject().apply {
            put("t", title)
            put("a", artist)
            put("al", album)
            put("d", durationMs)
            put("img", artwork)
            put("pf", platform)
            put("song", songJson)
        }

        companion object {
            fun fromJson(hash: String, o: JSONObject): Meta = Meta(
                hash = hash,
                title = o.optString("t"),
                artist = o.optString("a"),
                album = o.optString("al"),
                durationMs = o.optLong("d", 0L),
                artwork = o.optString("img"),
                platform = o.optString("pf"),
                songJson = o.optString("song")
            )
        }
    }

    data class LxResult(
        val url: String,
        val via: String,
        val actualSong: Song,
        val matchedFrom: String?
    )

    private data class CacheEntry(val value: LxResult, val at: Long)

    private val resolveCache = ConcurrentHashMap<String, CacheEntry>()
    private val notified = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var repository: MusicRepository? = null

    private val lock = Any()
    private var metaMap: LinkedHashMap<String, Meta>? = null

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        synchronized(lock) {
            if (metaMap == null) metaMap = loadMeta(app)
        }
        AppLog.log("bridge", "LxBridge 初始化完成，已登记元数据 ${metaMap?.size ?: 0} 条")
    }

    fun repo(): MusicRepository? {
        repository?.let { return it }
        val app = appContext ?: return null
        synchronized(lock) {
            repository?.let { return it }
            val created = runCatching { MusicRepository(app) }.onFailure {
                AppLog.log("bridge", "MusicRepository 创建失败: ${it.message}")
            }.getOrNull()
            repository = created
            return created
        }
    }

    // ── 元数据登记 ────────────────────────────────────────────

    private fun prefs(): android.content.SharedPreferences? =
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun loadMeta(context: Context): LinkedHashMap<String, Meta> {
        val out = LinkedHashMap<String, Meta>()
        runCatching {
            val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_META, null) ?: return@runCatching
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = root.optJSONObject(k) ?: continue
                out[k] = Meta.fromJson(k, o)
            }
        }.onFailure { AppLog.log("bridge", "读取元数据失败: ${it.message}") }
        return out
    }

    private fun persistLocked() {
        val map = metaMap ?: return
        runCatching {
            val root = JSONObject()
            map.forEach { (k, v) -> root.put(k, v.toJson()) }
            prefs()?.edit()?.putString(KEY_META, root.toString())?.apply()
        }
    }

    private fun mapLocked(): LinkedHashMap<String, Meta> {
        metaMap?.let { return it }
        val app = appContext
        val loaded = if (app != null) loadMeta(app) else LinkedHashMap()
        metaMap = loaded
        return loaded
    }

    fun remember(
        hash: String,
        title: String?,
        artist: String?,
        album: String? = null,
        durationMs: Long = 0L,
        artwork: String? = null,
        platform: String? = null,
        songJson: String? = null
    ) {
        val h = hash.lowercase().trim()
        if (h.isEmpty()) return
        synchronized(lock) {
            val map = mapLocked()
            val old = map[h]
            val merged = Meta(
                hash = h,
                title = title?.takeIf { it.isNotBlank() } ?: old?.title.orEmpty(),
                artist = artist?.takeIf { it.isNotBlank() } ?: old?.artist.orEmpty(),
                album = album?.takeIf { it.isNotBlank() } ?: old?.album.orEmpty(),
                durationMs = if (durationMs > 0L) durationMs else old?.durationMs ?: 0L,
                artwork = artwork?.takeIf { it.isNotBlank() } ?: old?.artwork.orEmpty(),
                platform = platform?.takeIf { it.isNotBlank() } ?: old?.platform.orEmpty(),
                songJson = songJson?.takeIf { it.isNotBlank() } ?: old?.songJson.orEmpty()
            )
            if (old == merged) return
            // 重新插入保证最新项排在末尾（淘汰时从头部开始）
            map.remove(h)
            map[h] = merged
            while (map.size > MAX_META) {
                val first = map.keys.firstOrNull() ?: break
                map.remove(first)
            }
            persistLocked()
        }
    }

    /** 从 Sonify 的 [yos.music.player.data.libraries.YosMediaItem] 登记元数据（只在缺失时补全）。 */
    fun rememberItem(mediaId: String?, title: String?, artists: String?, album: String?, durationMs: Long, thumb: String?) {
        val hash = hashOfMediaId(mediaId) ?: return
        val existing = meta(hash)
        if (existing != null && existing.title.isNotBlank() && existing.artist.isNotBlank()) return
        remember(hash, title, artists, album, durationMs, thumb)
    }

    fun hashOfMediaId(mediaId: String?): String? {
        val id = mediaId ?: return null
        if (!id.startsWith(ONLINE_MEDIA_PREFIX)) return null
        return id.removePrefix(ONLINE_MEDIA_PREFIX).lowercase().takeIf { it.isNotBlank() }
    }

    fun meta(hash: String): Meta? {
        val h = hash.lowercase()
        synchronized(lock) { mapLocked()[h]?.let { return it } }
        return null
    }

    fun platformOf(hash: String): String? {
        val m = meta(hash)
        if (m != null) {
            if (m.platform.isNotBlank()) return m.platform
            m.songJson.takeIf { it.isNotBlank() }?.let { json ->
                runCatching { Song.fromJson(JSONObject(json)).source }.getOrNull()?.takeIf { it.isNotBlank() }?.let { return it }
            }
        }
        return null
    }

    fun platformOfMediaId(mediaId: String?): String? = hashOfMediaId(mediaId)?.let { platformOf(it) }

    fun songForHash(hash: String): Song? {
        val json = meta(hash)?.songJson?.takeIf { it.isNotBlank() } ?: return null
        return runCatching { Song.fromJson(JSONObject(json)) }.getOrNull()
    }

    // ── LX 搜索 ───────────────────────────────────────────────

    /**
     * 用多平台直连搜索（QQ/网易/酷狗/酷我）返回 LX 音源结果，映射为 Sonify 的 [KugouSearchSong]。
     * hash 以 "lx" 开头，完整 [Song] 存进登记表，后续解析直接按原曲走 LX 引擎。
     */
    suspend fun searchSongs(keyword: String, limit: Int = 20): List<KugouSearchSong> = withContext(Dispatchers.IO) {
        val r = repo() ?: return@withContext emptyList()
        val songs = runCatching { r.search(keyword, "all", 1, limit.coerceIn(5, 30)).first }
            .onFailure { AppLog.log("bridge", "LX 搜索失败: ${it.message}") }
            .getOrDefault(emptyList())
        songs.mapNotNull { song ->
            runCatching {
                val hash = lxHashOf(song)
                remember(
                    hash = hash,
                    title = song.name,
                    artist = song.singer,
                    album = song.albumName,
                    durationMs = song.durationSec.toLong() * 1000L,
                    artwork = song.img,
                    platform = song.source,
                    songJson = song.toJson().toString()
                )
                KugouSearchSong(
                    hash = hash,
                    mid = "",
                    name = song.name,
                    author = song.singer,
                    duration = song.durationSec.toLong() * 1000L,
                    artworkUrl = song.img.takeIf { it.isNotBlank() },
                    albumId = 0L
                )
            }.getOrNull()
        }.distinctBy { it.hash }
    }

    private fun lxHashOf(song: Song): String {
        val md5 = MessageDigest.getInstance("MD5")
            .digest("${song.source}|${song.songmid}|${song.name}|${song.singer}".toByteArray(Charsets.UTF_8))
            .joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }
        return "lx$md5"
    }

    // ── 解析 ──────────────────────────────────────────────────

    /** 供 Media3 加载线程调用的阻塞入口。 */
    fun resolveBlocking(hash: String, kugouTier: String): LxResult? {
        val h = hash.lowercase()
        val key = "$h:$kugouTier"
        resolveCache[key]?.takeIf { System.currentTimeMillis() - it.at < CACHE_TTL_MS }?.let { return it.value }
        val result = runCatching {
            runBlocking(Dispatchers.IO) { resolveSuspend(h, kugouTier) }
        }.onFailure {
            AppLog.log("bridge", "解析异常 hash=$h: ${it.message}")
        }.getOrNull() ?: return null
        if (resolveCache.size > 80) resolveCache.clear()
        resolveCache[key] = CacheEntry(result, System.currentTimeMillis())
        return result
    }

    suspend fun resolveSuspend(hash: String, kugouTier: String): LxResult? {
        val h = hash.lowercase()
        val r = repo() ?: return null
        val meta = metaOfOrFromPlaying(h) ?: run {
            AppLog.log("bridge", "缺少元数据，无法解析 hash=$h")
            return null
        }
        val quality = lxQualityOf(kugouTier)
        val originalPlatform = meta.platform.ifBlank { "kg" }
        val exact = meta.songJson.takeIf { it.isNotBlank() }?.let {
            runCatching { Song.fromJson(JSONObject(it)) }.getOrNull()
        }
        AppLog.log("bridge", "开始解析 hash=$h 「${meta.title} - ${meta.artist}」 原平台=$originalPlatform 音质=$quality exact=${exact != null}")

        // 1) LX 搜索结果：直接按原曲解析（多音源 + 跨平台）
        if (exact != null) {
            val pr = runCatching { r.resolveMusicUrl(exact, quality) }.getOrElse { e ->
                AppLog.log("bridge", "原曲解析失败: ${e.message}")
                null
            }
            if (pr != null) return finish(h, meta, exact, pr, originalPlatform)
        }

        // 2) 酷狗来源：先用 hash 走原平台直连 / 脚本
        if (originalPlatform == "kg" && exact == null) {
            val target = Song(
                source = "kg",
                songmid = h,
                name = meta.title,
                singer = meta.artist,
                albumName = meta.album,
                durationSec = (meta.durationMs / 1000L).toInt(),
                img = meta.artwork,
                hash = h
            )
            val pr = runCatching { r.resolveMusicUrl(target, quality) }.getOrElse { e ->
                AppLog.log("bridge", "原平台解析失败: ${e.message}")
                null
            }
            if (pr != null) return finish(h, meta, target, pr, originalPlatform)
        }

        // 3) 多平台搜索同名歌曲，按匹配分依次尝试
        val target = Song(
            source = originalPlatform,
            songmid = if (originalPlatform == "kg") h else h,
            name = meta.title,
            singer = meta.artist,
            albumName = meta.album,
            durationSec = (meta.durationMs / 1000L).toInt(),
            img = meta.artwork,
            hash = if (originalPlatform == "kg") h else ""
        )
        val primaryArtist = meta.artist.substringBefore("、").substringBefore("/").substringBefore("&").trim()
        val query = listOf(meta.title, primaryArtist).filter { it.isNotBlank() }.joinToString(" ")
        if (query.isBlank()) return null
        val candidates = runCatching { r.search(query, "all", 1, 12).first }.getOrDefault(emptyList())
        val minScore = if (target.singer.isBlank()) 100 else 110
        val ranked = candidates
            .map { it to DirectResolver.matchScore(target, it) }
            .filter { it.second >= minScore }
            .sortedByDescending { it.second }
            .map { it.first }
        AppLog.log("bridge", "多平台候选 ${candidates.size} 首，匹配 ${ranked.size} 首")
        for (cand in ranked.take(4)) {
            val pr = runCatching { r.resolveMusicUrl(cand, quality) }.getOrElse { e ->
                AppLog.log("bridge", "候选 ${Platform.labelOf(cand.source)} ${cand.name} 解析失败: ${e.message}")
                null
            }
            if (pr != null) return finish(h, meta, target, pr, originalPlatform)
        }
        return null
    }

    private fun finish(hash: String, meta: Meta, target: Song, pr: PlaybackResolved, originalPlatform: String): LxResult {
        val actual = pr.matchedSong ?: pr.song
        val crossPlatform = actual.source != originalPlatform
        AppLog.log(
            "bridge",
            "解析成功 hash=$hash via=${pr.via} 实际=${Platform.labelOf(actual.source)} 「${actual.name} - ${actual.singer}」 cross=$crossPlatform"
        )
        // 记住实际匹配结果，下次直接按实际歌曲解析
        if (actual.source != originalPlatform || meta.songJson.isBlank() || meta.platform.isBlank()) {
            remember(
                hash = hash,
                title = actual.name.ifBlank { meta.title },
                artist = actual.singer.ifBlank { meta.artist },
                album = actual.albumName.ifBlank { meta.album },
                durationMs = actual.durationSec.toLong() * 1000L,
                artwork = actual.img.ifBlank { meta.artwork },
                platform = actual.source,
                songJson = actual.toJson().toString()
            )
        }
        if (actual.source != originalPlatform) {
            notifyCrossMatch(hash, actual, originalPlatform, pr.via)
        } else if (pr.matchedSong == null && actual.songmid != target.songmid && actual.source == originalPlatform) {
            notifySourceSwitch(hash, actual, pr.via)
        }
        return LxResult(url = pr.url, via = pr.via, actualSong = actual, matchedFrom = if (crossPlatform) actual.source else null)
    }

    private fun notifyCrossMatch(hash: String, actual: Song, originalPlatform: String, via: String) {
        if (!notified.add("$hash:${actual.source}:cross")) return
        val to = Platform.labelOf(actual.source)
        val from = Platform.labelOf(originalPlatform)
        val title = actual.name.ifBlank { "未知歌曲" }
        val artist = actual.singer.takeIf { it.isNotBlank() }?.let { " - $it" }.orEmpty()
        val msg = "已跨平台匹配：$to · $title$artist（原平台 $from 无可用音源）"
        AppLog.log("bridge", msg + " via=$via")
        showToast(msg)
        applyMatchedMetadata(hash, actual)
    }

    private fun notifySourceSwitch(hash: String, actual: Song, via: String) {
        if (!notified.add("$hash:${actual.source}:switch")) return
        val platform = Platform.labelOf(actual.source)
        val title = actual.name.ifBlank { "未知歌曲" }
        val artist = actual.singer.takeIf { it.isNotBlank() }?.let { " - $it" }.orEmpty()
        val msg = "已自动换源：$platform · $title$artist"
        AppLog.log("bridge", msg + " via=$via")
        showToast(msg)
        applyMatchedMetadata(hash, actual)
    }

    private fun applyMatchedMetadata(hash: String, actual: Song) {
        val mediaId = ONLINE_MEDIA_PREFIX + hash
        runCatching {
            MediaController.applyCrossPlatformMetadata(
                mediaId = mediaId,
                title = actual.name,
                artists = actual.singer,
                thumb = actual.img.takeIf { it.isNotBlank() },
                album = actual.albumName.takeIf { it.isNotBlank() },
                platformKey = actual.source
            )
        }.onFailure { AppLog.log("bridge", "更新播放元数据失败: ${it.message}") }
    }

    private fun showToast(message: String) {
        val ctx = appContext ?: return
        Handler(Looper.getMainLooper()).post {
            runCatching { Toast.makeText(ctx, message, Toast.LENGTH_LONG).show() }
        }
    }

    private fun metaOfOrFromPlaying(hash: String): Meta? {
        meta(hash)?.takeIf { it.title.isNotBlank() || it.songJson.isNotBlank() }?.let { return it }
        // 兜底：从播放器当前条目 / 播放队列里找
        runCatching {
            val playing = MediaController.musicPlaying.value
            val queue = MediaController.playingMusicList.value.orEmpty()
            val item = (listOfNotNull(playing) + queue).firstOrNull { it.mediaId == ONLINE_MEDIA_PREFIX + hash }
            if (item != null) {
                rememberItem(item.mediaId, item.title, item.artists, item.album, item.duration, item.thumb?.toString())
            }
        }
        return meta(hash)?.takeIf { it.title.isNotBlank() || it.songJson.isNotBlank() }
    }

    // ── 歌词 ──────────────────────────────────────────────────

    /** 酷狗歌词失败时的回退：按登记的 歌名/歌手 走多平台歌词（原平台优先，失败再跨平台同名）。 */
    suspend fun lyrics(hash: String): com.smusic.app.data.LyricInfo? = withContext(Dispatchers.IO) {
        val h = hash.lowercase()
        val r = repo() ?: return@withContext null
        val meta = metaOfOrFromPlaying(h) ?: return@withContext null
        val exact = meta.songJson.takeIf { it.isNotBlank() }?.let {
            runCatching { Song.fromJson(JSONObject(it)) }.getOrNull()
        }
        val target = exact ?: Song(
            source = meta.platform.ifBlank { "kg" },
            songmid = if (meta.platform.ifBlank { "kg" } == "kg") h else h,
            name = meta.title,
            singer = meta.artist,
            albumName = meta.album,
            durationSec = (meta.durationMs / 1000L).toInt(),
            img = meta.artwork,
            hash = if (meta.platform.ifBlank { "kg" } == "kg") h else ""
        )
        if (target.name.isBlank()) return@withContext null
        val info = runCatching { r.getLyric(target) }.getOrNull() ?: return@withContext null
        if (info.lyric.isBlank()) null else info
    }

    fun lxQualityOf(kugouTier: String): String = when (kugouTier.lowercase()) {
        "flac", "lossless" -> "flac"
        "high", "hires", "flac24bit" -> "flac24bit"
        "320" -> "320k"
        else -> "128k"
    }

    fun clearCache() {
        resolveCache.clear()
    }

    const val ONLINE_MEDIA_PREFIX = "kugou-online-"
}
