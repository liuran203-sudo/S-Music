package com.smusic.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * 应用内直连解析引擎（音源层）。
 *
 * 设计原则：
 * 1. 始终优先解析「用户选中的那首歌」所在平台的地址，不偷偷替换歌曲信息；
 * 2. 每个候选地址都用 Range 请求校验 HTTP 200/206 与音频文件头，确保真实可播；
 * 3. 原平台确实无解时，才在允许的情况下跨平台匹配同曲（仅借用音频地址，歌曲信息与平台标识保持原样）；
 * 4. 解析结果缓存 6 分钟，播放出错重试时绕过缓存。
 */
object DirectResolver {

    data class Resolved(
        val url: String,
        val via: String,
        val matchedPlatform: String? = null,
        /** 跨平台匹配到的实际歌曲（仅借用音频地址时也会带回，供 UI 换封面/名称/平台标）。 */
        val matchedSong: Song? = null
    )

    /** 校验通过的音频地址与其完整大小（字节）。 */
    data class Verified(val url: String, val totalBytes: Long)

    private data class CacheEntry(val value: Resolved, val at: Long)

    private val cache = ConcurrentHashMap<String, CacheEntry>()
    private const val CACHE_TTL_MS = 6 * 60 * 1000L
    private const val CACHE_MAX = 80

    /** 小于该体积的音频基本可以判定为试听片段（128k 约 18 秒），不能当成完整歌曲播放。 */
    private const val MIN_FULL_BYTES = 300_000L

    fun isLikelyPreview(totalBytes: Long): Boolean = totalBytes in 1 until MIN_FULL_BYTES

    /**
     * 结合歌曲时长判断音频是否被截断（试听片段）。
     * 例：269 秒的歌只返回 960KB，折算码率仅 28kbps，远低于正常音频，判定为 60 秒试听片段。
     */
    fun isTruncated(totalBytes: Long, durationSec: Int): Boolean {
        if (totalBytes <= 0L) return false
        if (isLikelyPreview(totalBytes)) return true
        if (durationSec >= 45) {
            val kbps = totalBytes * 8.0 / 1000.0 / durationSec
            if (kbps < 40.0) return true
        }
        return false
    }

    private const val UA_ANDROID =
        "Mozilla/5.0 (Linux; Android 12; MI 11) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/96.0.4664.104 Mobile Safari/537.36"

    /** 音频文件头识别：ID3 / MPEG 帧同步 / ADTS / fLaC / OggS / RIFF / MP4 ftyp。 */
    fun looksLikeAudio(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF
        if (b0 == 0x49 && b1 == 0x44 && b2 == 0x33) return true // "ID3"
        if (b0 == 0xFF && (b1 and 0xE0) == 0xE0) return true // MPEG / ADTS 帧同步
        if (b0 == 0x66 && b1 == 0x4C && b2 == 0x61 && b3 == 0x43) return true // "fLaC"
        if (b0 == 0x4F && b1 == 0x67 && b2 == 0x67 && b3 == 0x53) return true // "OggS"
        if (b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46) return true // "RIFF"
        if (bytes.size >= 8) {
            val t4 = bytes[4].toInt() and 0xFF
            val t5 = bytes[5].toInt() and 0xFF
            val t6 = bytes[6].toInt() and 0xFF
            val t7 = bytes[7].toInt() and 0xFF
            if (t4 == 0x66 && t5 == 0x74 && t6 == 0x79 && t7 == 0x70) return true // "ftyp"
        }
        return false
    }

    /** 规范化歌名用于换源匹配。 */
    fun normalizeName(input: String): String =
        input.lowercase()
            .replace(Regex("[（(\\[【].*?[)）\\]】]"), "")
            .replace(Regex("[\\s·.,，。!！?？'\"\\-~～、/]"), "")

    private fun artistTokens(singer: String): Set<String> =
        singer.split(Regex("[、/&,，\\s]+"))
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .toSet()

    /** 为换源候选打分，>=110 才认为可靠（歌手不符的翻唱/伴奏直接淘汰）。 */
    fun matchScore(target: Song, candidate: Song): Int {
        val na = normalizeName(target.name)
        val nb = normalizeName(candidate.name)
        if (na.isBlank() || nb.isBlank()) return 0
        var score = when {
            na == nb -> 100
            nb.contains(na) || na.contains(nb) -> 60
            else -> return 0
        }
        val sa = artistTokens(target.singer)
        val sb = artistTokens(candidate.singer)
        if (sa.isNotEmpty() && sb.isNotEmpty()) {
            if (sa.any { it in sb }) score += 40 else score -= 30
        }
        if (target.durationSec > 0 && candidate.durationSec > 0) {
            val diff = abs(target.durationSec - candidate.durationSec)
            score += when {
                diff <= 5 -> 20
                diff <= 15 -> 10
                diff > 40 -> -40
                else -> 0
            }
        }
        return score
    }

    fun pickBest(target: Song, candidates: List<Song>): Song? =
        candidates.map { it to matchScore(target, it) }
            .filter { it.second >= 110 }
            .maxByOrNull { it.second }
            ?.first

    fun clearCache() = cache.clear()

    fun cachedCount(): Int = cache.size

    /**
     * 解析可播放地址（不改变歌曲身份）。
     * @param force 忽略缓存（播放失败重试时使用）
     * @param allowMatch 原平台无解时是否允许跨平台匹配同曲
     */
    suspend fun resolve(
        song: Song,
        quality: String,
        force: Boolean = false,
        allowMatch: Boolean = true,
        onLog: (String) -> Unit = {}
    ): Resolved? {
        val key = "${song.id}:$quality"
        if (!force) {
            cache[key]?.let { entry ->
                if (System.currentTimeMillis() - entry.at < CACHE_TTL_MS) return entry.value
            }
        }
        val own = runCatching { resolveOwn(song, quality, onLog) }.getOrNull()
        if (own != null) {
            putCache(key, own)
            return own
        }
        if (!allowMatch) return null
        onLog("「${song.name}」原平台取链失败，尝试跨平台匹配同曲")
        val cross = runCatching { crossResolve(song, quality, onLog) }.getOrNull()
        if (cross != null) {
            putCache(key, cross)
            return cross
        }
        return null
    }

    private fun putCache(key: String, value: Resolved) {
        if (cache.size >= CACHE_MAX) cache.clear()
        cache[key] = CacheEntry(value, System.currentTimeMillis())
    }

    /** 仅解析歌曲所属平台。 */
    suspend fun resolveOwn(song: Song, quality: String, onLog: (String) -> Unit = {}): Resolved? {
        val lines: List<Pair<String, suspend () -> String?>> = when (song.source) {
            "wy" -> wyLines(song, quality)
            "kg" -> kgLines(song, quality)
            "kw" -> kwLines(song, quality)
            "tx" -> txLines(song, quality)
            else -> emptyList()
        }
        for ((name, block) in lines) {
            val url = withTimeoutOrNull(8_000L) { runCatching { block() }.getOrNull() }
            if (!url.isNullOrBlank()) {
                onLog("直连解析成功 · $name · ${Platform.labelOf(song.source)} · ${song.name}")
                return Resolved(url = url, via = "直连解析")
            }
        }
        return null
    }

    /** 跨平台匹配同曲，仅借用音频地址。 */
    suspend fun crossResolve(song: Song, quality: String, onLog: (String) -> Unit = {}): Resolved? {
        val query = listOf(
            song.name,
            song.singer.substringBefore("、").substringBefore("/").substringBefore("&")
        ).filter { it.isNotBlank() }.joinToString(" ")
        // 优先匹配能拿到完整音轨的平台（QQ 公共解析、酷我直连较稳），最后再试网易/酷狗
        val order = listOf("tx", "kw", "wy", "kg").filter { it != song.source }
        for (p in order) {
            val api = PlatformApis.get(p) ?: continue
            val candidates = runCatching { api.search(query, 1, 8).songs }.getOrNull() ?: continue
            val best = pickBest(song, candidates) ?: continue
            val r = resolveOwn(best, quality, onLog) ?: continue
            onLog("跨平台匹配成功：${Platform.labelOf(best.source)} · ${best.name} - ${best.singer}")
            return Resolved(url = r.url, via = "跨平台匹配", matchedPlatform = best.source, matchedSong = best)
        }
        return null
    }

    // ───────────────────────── 线路实现 ─────────────────────────

    private fun wyLines(song: Song, quality: String): List<Pair<String, suspend () -> String?>> {
        val id = song.songmid.ifBlank { song.songId }
        if (id.isBlank()) return emptyList()
        val list = mutableListOf<Pair<String, suspend () -> String?>>()
        val level = when (quality) {
            "flac24bit", "flac" -> "lossless"
            "320k" -> "exhigh"
            else -> "standard"
        }
        // 线路 1：海棠解析（免费与 VIP 歌曲都能返回完整音轨，支持标准 / 极高 / 无损）
        for (host in listOf("https://musicapi.haitangw.net", "https://music.haitangw.cc")) {
            list.add("网易云 海棠解析" to {
                val url = "$host/music/wy_song_kw.php?type=json&id=$id&level=$level"
                val text = Net.getString(url, mapOf("Referer" to "https://music.haitangw.net/"))
                val root = JSONObject(text)
                if (root.optInt("code", -1) != 200) null
                else {
                    val u = root.optJSONObject("data")?.optString("url").orEmpty()
                    if (u.isBlank()) null else verify(u, expectedDurationSec = song.durationSec)?.url
                }
            })
        }
        val br = when (quality) {
            "flac24bit" -> 1999000
            "flac" -> 999000
            "320k" -> 320000
            else -> 128000
        }
        // 线路 2：官方 enhance 接口（免费歌曲可用）
        if (quality != "128k") {
            list.add("网易云 enhance" to {
                val url = "https://music.163.com/api/song/enhance/player/url?id=$id&ids=%5B$id%5D&br=$br"
                val text = Net.getString(url, mapOf("Referer" to "https://music.163.com/"))
                val data = JSONObject(text).optJSONArray("data")?.optJSONObject(0)
                val u = data?.optString("url").orEmpty()
                val type = data?.optString("type").orEmpty().lowercase()
                val code = data?.optInt("code", 200) ?: 200
                val bad = u.isBlank() || code != 200 || type == "none" || (type == "mp3" && quality == "flac")
                if (bad) null else verify(u, expectedDurationSec = song.durationSec)?.url
            })
        }
        // 线路 3：官方 outer 跳转（免费歌曲可用）
        list.add("网易云 outer" to {
            verify("https://music.163.com/song/media/outer/url?id=$id.mp3", mapOf("Referer" to "https://music.163.com/"), song.durationSec)?.url
        })
        return list
    }

    private fun kgLines(song: Song, quality: String): List<Pair<String, suspend () -> String?>> {
        val hashes = linkedSetOf<String>()
        song.hashFor(quality).takeIf { it.isNotBlank() }?.let { hashes.add(it) }
        if (quality != "128k") song.hashFor("320k").takeIf { it.isNotBlank() }?.let { hashes.add(it) }
        song.hash.takeIf { it.isNotBlank() }?.let { hashes.add(it) }
        if (hashes.isEmpty()) hashes.add(song.songmid)
        val level = when (quality) {
            "flac24bit", "flac" -> "lossless"
            "320k" -> "exhigh"
            else -> "standard"
        }
        val lines = mutableListOf<Pair<String, suspend () -> String?>>()
        for (hash in hashes) {
            // 线路 1：酷狗官方 playInfo（免费歌曲可直接拿到完整音轨）
            lines.add("酷狗 playInfo" to suspend {
                val url = "https://m.kugou.com/app/i/getSongInfo.php?cmd=playInfo&hash=$hash&from=mkugou"
                val text = Net.getString(url, mapOf("User-Agent" to UA_ANDROID))
                val u = JSONObject(text).optString("url").orEmpty()
                if (u.isBlank()) null else verify(u, mapOf("User-Agent" to UA_ANDROID), song.durationSec)?.url
            })
            // 线路 2：海棠解析（VIP 歌曲也能返回完整音轨）
            for (host in listOf("https://musicapi.haitangw.net", "https://music.haitangw.cc")) {
                lines.add("酷狗 海棠解析" to suspend {
                    val url = "$host/music/kg_song_kw.php?type=json&id=$hash&level=$level"
                    val text = Net.getString(url, mapOf("Referer" to "https://music.haitangw.net/"))
                    val root = JSONObject(text)
                    if (root.optInt("code", -1) != 200) null
                    else {
                        val u = root.optJSONObject("data")?.optString("url").orEmpty().ifBlank { root.optString("url") }
                        if (u.isBlank()) null else verify(u, expectedDurationSec = song.durationSec)?.url
                    }
                })
            }
        }
        return lines
    }

    private fun kwLines(song: Song, quality: String): List<Pair<String, suspend () -> String?>> {
        val rid = song.songmid.ifBlank { song.songId }.removePrefix("MUSIC_")
        if (rid.isBlank()) return emptyList()
        val brs = linkedSetOf<String>()
        when (quality) {
            "flac24bit" -> { brs.add("4000kflac"); brs.add("2000kflac") }
            "flac" -> brs.add("2000kflac")
            "320k" -> brs.add("320kmp3")
            else -> {}
        }
        brs.add("128kmp3")
        val lines = mutableListOf<Pair<String, suspend () -> String?>>()
        for (br in brs) {
            // 线路 1：手机端 web 接口
            lines.add("酷我 $br" to suspend {
                val url = "https://mobi.kuwo.cn/mobi.s?f=web&source=kwplayer_ar_5.1.0.0_B_jiakong_vh.apk" +
                    "&type=convert_url_with_sign&br=$br&rid=$rid"
                val text = Net.getString(url, mapOf("User-Agent" to UA_ANDROID))
                val root = JSONObject(text)
                val u = root.optString("url").ifBlank { root.optJSONObject("data")?.optString("url").orEmpty() }
                if (u.isBlank()) null else verify(u, mapOf("User-Agent" to UA_ANDROID), song.durationSec)?.url
            })
            // 线路 2：车载端接口（部分 VIP 歌曲只有这条线路返回完整音轨）
            lines.add("酷我 $br 车载" to suspend {
                val url = "https://nmobi.kuwo.cn/mobi.s?f=web&type=convert_url_with_sign&br=$br&rid=$rid" +
                    "&source=kwplayercar_ar_6.0.0.9_B_jiakong_vh.apk&user=7e09dbb97053f47e"
                val text = Net.getString(url, mapOf("User-Agent" to UA_ANDROID))
                val root = JSONObject(text)
                val u = root.optString("url").ifBlank { root.optJSONObject("data")?.optString("url").orEmpty() }
                if (u.isBlank()) null else verify(u, mapOf("User-Agent" to UA_ANDROID), song.durationSec)?.url
            })
        }
        return lines
    }

    private fun txLines(song: Song, quality: String): List<Pair<String, suspend () -> String?>> {
        val mid = song.songmid.ifBlank { song.strMediaMid }
        if (mid.isBlank()) return emptyList()
        val list = mutableListOf<Pair<String, suspend () -> String?>>()

        // 线路 1：寻回公共解析（返回完整音轨，vkeys 对部分 VIP 歌曲只给试听）
        list.add("QQ 寻回解析" to {
            val text = Net.getString("https://api.xunhuisi.store/API/QQMusic/Song.php?mid=$mid&type=json&quality=320", mapOf("User-Agent" to UA_ANDROID))
            val root = JSONObject(text)
            if (root.optInt("code", 200) != 200) null
            else {
                val u = root.optString("music_url").ifBlank { root.optJSONObject("data")?.optString("url").orEmpty() }
                if (u.isBlank()) null else verify(u, mapOf("User-Agent" to UA_ANDROID), song.durationSec)?.url
            }
        })

        // 线路 2：vkeys 公共解析
        list.add("QQ vkeys" to {
            val text = Net.getString("https://api.vkeys.cn/v2/music/tencent?mid=$mid", mapOf("User-Agent" to UA_ANDROID))
            val root = JSONObject(text)
            if (root.optInt("code", -1) != 200) null
            else {
                val u = root.optJSONObject("data")?.optString("url").orEmpty()
                if (u.isBlank()) null else verify(u, mapOf("User-Agent" to UA_ANDROID), song.durationSec)?.url
            }
        })

        return list
    }

    /**
     * 用 Range 请求校验地址：要求 200/206、非 HTML/JSON、且前 1KB 具有音频文件头。
     * 返回最终跳转后的 URL（null 表示不可播）。
     */
    suspend fun verifyUrl(
        url: String,
        headers: Map<String, String> = emptyMap(),
        expectedDurationSec: Int = 0
    ): Verified? =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeUrl = Net.normalizeUrl(url) ?: return@runCatching null
                val builder = Request.Builder()
                    .url(safeUrl)
                    .header("User-Agent", Net.UA)
                    .header("Range", "bytes=0-1023")
                headers.forEach { (k, v) ->
                    if (k.equals("User-Agent", true)) builder.header("User-Agent", v) else builder.header(k, v)
                }
                Net.client.newCall(builder.build()).execute().use { resp ->
                    if (resp.code != 200 && resp.code != 206) return@use null
                    val ct = resp.header("Content-Type").orEmpty().lowercase()
                    if (ct.contains("text/html") || ct.contains("application/json") || ct.contains("text/plain")) return@use null
                    val stream = resp.body?.byteStream() ?: return@use null
                    val buf = ByteArray(1024)
                    var n = 0
                    while (n < buf.size) {
                        val r = stream.read(buf, n, buf.size - n)
                        if (r < 0) break
                        n += r
                    }
                    if (!looksLikeAudio(buf.copyOf(n))) return@use null
                    val total = parseTotalBytes(resp.header("Content-Range"), resp.header("Content-Length"))
                    // 试听片段（酷我 VIP 只给 11 秒、QQ 公共解析给 60 秒）不算解析成功，交给下一条线路
                    if (isTruncated(total, expectedDurationSec)) return@use null
                    Verified(resp.request.url.toString(), total)
                }
            }.getOrNull()
        }

    private suspend fun verify(
        url: String,
        headers: Map<String, String> = emptyMap(),
        expectedDurationSec: Int = 0
    ): Verified? = verifyUrl(url, headers, expectedDurationSec)

    private fun parseTotalBytes(contentRange: String?, contentLength: String?): Long {
        val total = contentRange?.substringAfterLast('/', "")?.trim()?.toLongOrNull()
        if (total != null && total > 0L) return total
        return contentLength?.trim()?.toLongOrNull() ?: 0L
    }
}
