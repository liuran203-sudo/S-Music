package com.smusic.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Base64
import java.util.concurrent.TimeUnit
import java.util.zip.Inflater
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

data class SearchResult(val songs: List<Song>, val total: Int)

interface PlatformApi {
    val key: String
    suspend fun search(query: String, page: Int, limit: Int): SearchResult
    suspend fun lyric(song: Song): LyricInfo?
}

object Net {
    const val UA = "Mozilla/5.0 (Windows NT 10.0; WOW64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/69.0.3497.100 Safari/537.36"

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val formMedia = "application/x-www-form-urlencoded; charset=utf-8".toMediaType()

    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): Response = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url).header("User-Agent", UA)
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.get().build()).execute()
    }

    suspend fun getString(url: String, headers: Map<String, String> = emptyMap()): String = get(url, headers).use { resp ->
        val text = resp.body?.string().orEmpty()
        if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
        text
    }

    suspend fun getBytes(url: String, headers: Map<String, String> = emptyMap()): ByteArray? = get(url, headers).use { resp ->
        if (!resp.isSuccessful) null else resp.body?.bytes()
    }

    suspend fun postJson(url: String, json: String, headers: Map<String, String> = emptyMap()): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url).header("User-Agent", UA)
            .post(json.toRequestBody(jsonMedia))
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            text
        }
    }

    suspend fun postForm(url: String, form: String, headers: Map<String, String> = emptyMap()): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url).header("User-Agent", UA)
            .post(form.toRequestBody(formMedia))
        headers.forEach { (k, v) -> builder.header(k, v) }
        client.newCall(builder.build()).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            text
        }
    }

    /**
     * 规范化 URL：对空格、中文等非法字符做百分号编码，保留已有的 %XX 转义与合法保留字符。
     * OkHttp 对未编码的 URL 会直接抛异常，音源脚本拼接的地址常带有未编码字符。
     */
    fun normalizeUrl(raw: String): String? {
        val input = raw.trim()
        if (input.isEmpty()) return null
        input.toHttpUrlOrNull()?.let { return it.toString() }
        val encoded = buildString(input.length + 16) {
            for (ch in input) {
                val keep = ch.isLetterOrDigit() && ch.code < 128 ||
                    ch in ":/?#[]@!$&'()*+,;=-._~%"
                when {
                    keep -> append(ch)
                    ch == ' ' -> append("%20")
                    else -> {
                        val bytes = ch.toString().toByteArray(Charsets.UTF_8)
                        bytes.forEach { b ->
                            append('%')
                            append(((b.toInt() and 0xFF) shr 4).toString(16).uppercase())
                            append(((b.toInt() and 0xFF) and 0x0F).toString(16).uppercase())
                        }
                    }
                }
            }
        }
        return encoded.toHttpUrlOrNull()?.toString()
    }
}

private fun JSONObject.s(key: String, def: String = ""): String {
    val v = opt(key)
    return if (v == null || v == JSONObject.NULL) def else v.toString()
}

private fun htmlDecode(input: String): String {
    if (input.isEmpty() || !input.contains('&')) return input
    var s = Regex("&#(x?)([0-9a-fA-F]+);").replace(input) { m ->
        val code = if (m.groupValues[1].isNotEmpty()) m.groupValues[2].toIntOrNull(16) else m.groupValues[2].toIntOrNull()
        if (code != null && code > 0) String(Character.toChars(code)) else m.value
    }
    return s.replace("&nbsp;", " ")
        .replace("&apos;", "'")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
}

private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

private fun Byte.hex(): String = (toInt() and 0xFF).toString(16).padStart(2, '0')

private fun md5Hex(text: String): String =
    MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { it.hex() }

object PlatformApis {
    private val tx = TxApi()
    private val wy = WyApi()
    private val kg = KgApi()
    private val kw = KwApi()
    private val map = linkedMapOf<String, PlatformApi>("tx" to tx, "wy" to wy, "kg" to kg, "kw" to kw)

    fun get(key: String): PlatformApi? = map[key]
    fun all(): List<PlatformApi> = map.values.toList()
}

// ───────────────────────── QQ 音乐 ─────────────────────────

private class TxApi : PlatformApi {
    override val key = "tx"

    private fun zzcSign(text: String): String {
        val hash = MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { it.hex() }
        // 与 LX 的 JS 实现保持一致：越界索引在 Array.join 中按空字符串处理
        val part1 = intArrayOf(23, 14, 6, 36, 16, 40, 7, 19).joinToString("") { hash.getOrNull(it)?.toString() ?: "" }
        val part2 = intArrayOf(16, 1, 32, 12, 19, 27, 8, 5).joinToString("") { hash[it].toString() }
        val scramble = intArrayOf(89, 39, 179, 150, 218, 82, 58, 252, 177, 52, 186, 123, 120, 64, 242, 133, 143, 161, 121, 179)
        val bytes = ByteArray(scramble.size) { i ->
            (scramble[i] xor hash.substring(i * 2, i * 2 + 2).toInt(16)).toByte()
        }
        val b64 = Base64.getEncoder().encodeToString(bytes)
            .filterNot { it == '\\' || it == '/' || it == '+' || it == '=' }
        return "zzc$part1$b64$part2".lowercase()
    }

    private fun searchId(): String {
        val hex = "0123456789abcdef"
        val guid = buildString { repeat(32) { append(hex.random()) } }.uppercase()
        return guid + (0..99999).random().toString().padStart(5, '0')
    }

    override suspend fun search(query: String, page: Int, limit: Int): SearchResult {
        val param = JSONObject()
            .put("grp", 1)
            .put("num_per_page", limit)
            .put("page_num", page)
            .put("query", query)
            .put("remoteplace", "txt.newclient.top")
            .put("search_type", 0)
            .put("searchid", searchId())
        val comm = JSONObject()
            .put("_channelid", "0")
            .put("_os_version", "6.2.9200-2")
            .put("ct", "19")
            .put("cv", "2151")
            .put("guid", "1F70E520B2EAA7D25E11760783C53CA9")
            .put("patch", "118")
            .put("psrf_access_token_expiresAt", 0)
            .put("psrf_qqaccess_token", "")
            .put("psrf_qqopenid", "")
            .put("psrf_qqunionid", "")
            .put("tmeAppID", "qqmusic")
            .put("tmeLoginType", 0)
            .put("uin", "0")
            .put("wid", "7223299733393904640")
        val payload = JSONObject()
            .put("comm", comm)
            .put(
                "music.search.SearchCgiService",
                JSONObject()
                    .put("module", "music.search.SearchCgiService")
                    .put("method", "DoSearchForQQMusicDesktop")
                    .put("param", param)
            )
        val body = payload.toString()
        val url = "https://u.y.qq.com/cgi-bin/musics.fcg?sign=${zzcSign(body)}"
        val text = Net.postJson(
            url, body,
            mapOf(
                "User-Agent" to "QQMusic 14090508(android 12)",
                "Accept" to "application/json"
            )
        )
        val root = JSONObject(text)
        val req = root.optJSONObject("music.search.SearchCgiService") ?: root.optJSONObject("req")
            ?: return SearchResult(emptyList(), 0)
        val data = req.optJSONObject("data") ?: return SearchResult(emptyList(), 0)
        val list = data.optJSONObject("body")?.optJSONObject("song")?.optJSONArray("list") ?: JSONArray()
        val total = data.optJSONObject("meta")?.optInt("sum", 0) ?: 0
        val songs = ArrayList<Song>(list.length())
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val file = item.optJSONObject("file") ?: continue
            val mediaMid = file.s("media_mid")
            if (mediaMid.isBlank()) continue
            val album = item.optJSONObject("album")
            val albumMid = album?.s("mid").orEmpty()
            val albumName = album?.s("name").orEmpty()
            val singerArr = item.optJSONArray("singer") ?: JSONArray()
            val singers = mutableListOf<String>()
            var firstSingerMid = ""
            for (j in 0 until singerArr.length()) {
                val sg = singerArr.optJSONObject(j) ?: continue
                val nm = sg.s("name")
                if (nm.isNotBlank()) singers.add(nm)
                if (firstSingerMid.isBlank()) firstSingerMid = sg.s("mid")
            }
            val types = mutableListOf<QualityType>()
            fun addType(key: String, type: String) {
                val size = file.optLong(key, 0L)
                if (size > 0L) types.add(QualityType(type, formatSize(size)))
            }
            addType("size_128mp3", "128k")
            addType("size_320mp3", "320k")
            addType("size_flac", "flac")
            addType("size_hires", "flac24bit")
            if (types.isEmpty()) {
                types.add(QualityType("128k"))
                types.add(QualityType("320k"))
            }
            val img = when {
                albumMid.isNotBlank() && albumMid != "空" -> "https://y.gtimg.cn/music/photo_new/T002R500x500M000$albumMid.jpg"
                firstSingerMid.isNotBlank() -> "https://y.gtimg.cn/music/photo_new/T001R500x500M000$firstSingerMid.jpg"
                else -> ""
            }
            val duration = item.optInt("interval", 0)
            songs.add(
                Song(
                    source = "tx",
                    songmid = item.s("mid"),
                    name = item.s("title").ifBlank { item.s("name") },
                    singer = singers.joinToString("、"),
                    albumName = albumName,
                    albumId = albumMid,
                    songId = item.optLong("id", 0L).toString(),
                    strMediaMid = mediaMid,
                    albumMid = albumMid,
                    interval = formatPlayTime(duration),
                    durationSec = duration,
                    img = img,
                    types = types
                )
            )
        }
        return SearchResult(songs, total)
    }

    override suspend fun lyric(song: Song): LyricInfo? {
        if (song.songmid.isBlank()) return null
        val url = "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=${enc(song.songmid)}&format=json&nobase64=1&g_tk=5381"
        val text = Net.getString(url, mapOf("Referer" to "https://y.qq.com/"))
        val root = JSONObject(text)
        val lyric = htmlDecode(root.s("lyric"))
        if (lyric.isBlank()) return null
        return LyricInfo(lyric = lyric, tlyric = htmlDecode(root.s("trans")))
    }
}

// ───────────────────────── 网易云音乐 ─────────────────────────

private class WyApi : PlatformApi {
    override val key = "wy"

    private fun eapi(path: String, data: JSONObject): String {
        val text = data.toString()
        val digest = md5Hex("nobody${path}use${text}md5forencrypt")
        val payload = "$path-36cd479b6b5-$text-36cd479b6b5-$digest"
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec("e82ckenh8dichen8".toByteArray(Charsets.UTF_8), "AES"))
        return cipher.doFinal(payload.toByteArray(Charsets.UTF_8)).joinToString("") { it.hex().uppercase() }
    }

    override suspend fun search(query: String, page: Int, limit: Int): SearchResult {
        val offset = (page - 1) * limit
        // 线路 1：明文 cloudsearch 接口（当前最稳定，返回 hr/sq/h/l 音质与完整专辑字段）
        val plain = runCatching { searchPlain(query, limit, offset) }.getOrNull()
        if (plain != null && plain.songs.isNotEmpty()) return plain
        // 线路 2：eapi 加密接口
        val encrypted = runCatching { searchEapi(query, limit, offset) }.getOrNull()
        if (encrypted != null && encrypted.songs.isNotEmpty()) return encrypted
        // 线路 3：旧版 search/get/web
        val legacy = runCatching { searchLegacy(query, limit, offset) }.getOrNull()
        if (legacy != null && legacy.songs.isNotEmpty()) return legacy
        throw IllegalStateException("网易云搜索失败，请稍后重试")
    }

    private suspend fun searchPlain(query: String, limit: Int, offset: Int): SearchResult {
        val form = "s=${enc(query)}&type=1&limit=$limit&offset=$offset&total=true"
        val text = Net.postForm(
            "https://music.163.com/api/cloudsearch/pc", form,
            mapOf("Referer" to "https://music.163.com/", "Accept" to "application/json")
        )
        val root = JSONObject(text)
        val result = root.optJSONObject("result") ?: return SearchResult(emptyList(), 0)
        val arr = result.optJSONArray("songs") ?: JSONArray()
        return SearchResult(parseSongs(arr), result.optInt("songCount", arr.length()))
    }

    private suspend fun searchEapi(query: String, limit: Int, offset: Int): SearchResult {
        val data = JSONObject()
            .put("s", query)
            .put("type", 1)
            .put("limit", limit)
            .put("total", true)
            .put("offset", offset)
        val form = "params=" + enc(eapi("/api/cloudsearch/pc", data))
        val text = Net.postForm(
            "https://interface.music.163.com/eapi/batch", form,
            mapOf(
                "origin" to "https://music.163.com",
                "Referer" to "https://music.163.com/",
                "Accept" to "application/json"
            )
        )
        val root = JSONObject(text)
        val result = root.optJSONObject("result") ?: return SearchResult(emptyList(), 0)
        val arr = result.optJSONArray("songs") ?: JSONArray()
        return SearchResult(parseSongs(arr), result.optInt("songCount", arr.length()))
    }

    private suspend fun searchLegacy(query: String, limit: Int, offset: Int): SearchResult {
        val url = "https://music.163.com/api/search/get/web?s=${enc(query)}&type=1&limit=$limit&offset=$offset"
        val text = Net.getString(url, mapOf("Referer" to "https://music.163.com/"))
        val root = JSONObject(text)
        val result = root.optJSONObject("result") ?: return SearchResult(emptyList(), 0)
        val arr = result.optJSONArray("songs") ?: JSONArray()
        return SearchResult(parseSongs(arr), result.optInt("songCount", arr.length()))
    }

    /** 同时兼容 cloudsearch（ar/al/dt）与旧版 search（artists/album/duration）两种歌曲结构。 */
    private fun parseSongs(arr: JSONArray): List<Song> {
        val songs = ArrayList<Song>(arr.length())
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val artists = s.optJSONArray("ar") ?: s.optJSONArray("artists") ?: JSONArray()
            val names = mutableListOf<String>()
            for (j in 0 until artists.length()) {
                val nm = artists.optJSONObject(j)?.s("name").orEmpty()
                if (nm.isNotBlank()) names.add(nm)
            }
            val album = s.optJSONObject("al") ?: s.optJSONObject("album") ?: JSONObject()
            val types = mutableListOf<QualityType>()
            listOf("hr" to "flac24bit", "sq" to "flac", "h" to "320k", "l" to "128k").forEach { (k, type) ->
                val obj = s.optJSONObject(k)
                if (obj != null) {
                    val size = obj.optLong("size", 0L)
                    types.add(QualityType(type, formatSize(size)))
                }
            }
            if (types.isEmpty()) {
                types.add(QualityType("128k"))
                types.add(QualityType("320k"))
            }
            types.sortBy { q -> Quality.order.indexOfFirst { it.key == q.type } }
            val durationMs = s.optLong("dt", 0L).takeIf { it > 0 } ?: s.optLong("duration", 0L)
            val durationSec = (durationMs / 1000L).toInt()
            val id = s.optLong("id", 0L).toString()
            songs.add(
                Song(
                    source = "wy",
                    songmid = id,
                    name = s.s("name"),
                    singer = names.joinToString("、"),
                    albumName = album.s("name"),
                    albumId = album.optLong("id", 0L).toString(),
                    songId = id,
                    strMediaMid = s.s("strMediaMid"),
                    albumMid = "",
                    interval = formatPlayTime(durationSec),
                    durationSec = durationSec,
                    img = album.s("picUrl").replace("http://", "https://"),
                    types = types
                )
            )
        }
        return songs
    }

    override suspend fun lyric(song: Song): LyricInfo? {
        if (song.songmid.isBlank()) return null
        val url = "https://music.163.com/api/song/lyric?id=${enc(song.songmid)}&lv=1&kv=1&tv=-1"
        val text = Net.getString(url, mapOf("Referer" to "https://music.163.com/"))
        val root = JSONObject(text)
        val lyric = root.optJSONObject("lrc")?.s("lyric").orEmpty()
        if (lyric.isBlank()) return null
        val trans = root.optJSONObject("tlyric")?.s("lyric").orEmpty()
        return LyricInfo(lyric = lyric, tlyric = trans)
    }
}

// ───────────────────────── 酷狗音乐 ─────────────────────────

private class KgApi : PlatformApi {
    override val key = "kg"

    override suspend fun search(query: String, page: Int, limit: Int): SearchResult {
        val url = "https://songsearch.kugou.com/song_search_v2?keyword=${enc(query)}&page=$page&pagesize=$limit" +
            "&userid=0&clientver=&platform=WebFilter&filter=2&iscorrection=1&privilege_filter=0&area_code=1"
        val root = JSONObject(Net.getString(url))
        if (root.optInt("error_code", -1) != 0) return SearchResult(emptyList(), 0)
        val data = root.optJSONObject("data") ?: return SearchResult(emptyList(), 0)
        val arr = data.optJSONArray("lists") ?: JSONArray()
        val total = data.optInt("total", 0)
        val songs = ArrayList<Song>(arr.length())
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val fileHash = item.s("FileHash")
            val audioId = item.s("Audioid")
            val key = audioId + fileHash
            if (!seen.add(key)) continue
            val singersArr = item.optJSONArray("Singers") ?: JSONArray()
            val singerNames = mutableListOf<String>()
            for (j in 0 until singersArr.length()) {
                val nm = singersArr.optJSONObject(j)?.s("name").orEmpty()
                if (nm.isNotBlank()) singerNames.add(nm)
            }
            val singer = if (singerNames.isNotEmpty()) singerNames.joinToString("、") else item.s("SingerName")
            val baseName = htmlDecode(item.s("OriSongName").ifBlank { item.s("SongName") })
            val suffix = htmlDecode(item.s("Suffix"))
            val types = mutableListOf<QualityType>()
            if (item.optLong("FileSize", 0L) > 0L) types.add(QualityType("128k", formatSize(item.optLong("FileSize", 0L)), fileHash))
            if (item.optLong("HQFileSize", 0L) > 0L) types.add(QualityType("320k", formatSize(item.optLong("HQFileSize", 0L)), item.s("HQFileHash")))
            if (item.optLong("SQFileSize", 0L) > 0L) types.add(QualityType("flac", formatSize(item.optLong("SQFileSize", 0L)), item.s("SQFileHash")))
            if (item.optLong("ResFileSize", 0L) > 0L) types.add(QualityType("flac24bit", formatSize(item.optLong("ResFileSize", 0L)), item.s("ResFileHash")))
            if (types.isEmpty()) types.add(QualityType("128k", "", fileHash))
            val duration = item.optInt("Duration", 0)
            val songmid = if (audioId.isNotBlank() && audioId != "0") audioId else fileHash
            songs.add(
                Song(
                    source = "kg",
                    songmid = songmid,
                    name = if (suffix.isNotBlank() && !baseName.contains(suffix)) "$baseName $suffix" else baseName,
                    singer = htmlDecode(singer),
                    albumName = htmlDecode(item.s("AlbumName")),
                    albumId = item.s("AlbumID"),
                    songId = songmid,
                    hash = fileHash,
                    interval = formatPlayTime(duration),
                    durationSec = duration,
                    types = types
                )
            )
        }
        return SearchResult(songs, total)
    }

    override suspend fun lyric(song: Song): LyricInfo? {
        val hash = song.hashFor("128k").ifBlank { song.hash }
        if (hash.isBlank()) return null
        val searchUrl = "http://lyrics.kugou.com/search?ver=1&man=yes&client=pc&keyword=${enc(song.name)}" +
            "&hash=${enc(hash)}&timelength=${song.durationSec * 1000}&lrctxt=1"
        val root = JSONObject(Net.getString(searchUrl))
        val candidate = root.optJSONArray("candidates")?.optJSONObject(0) ?: return null
        val id = candidate.s("id")
        val accessKey = candidate.s("accesskey")
        if (id.isBlank() || accessKey.isBlank()) return null
        val dlUrl = "http://lyrics.kugou.com/download?ver=1&client=pc&id=${enc(id)}&accesskey=${enc(accessKey)}&fmt=lrc&charset=utf8"
        val dl = JSONObject(Net.getString(dlUrl))
        val content = dl.s("content")
        if (content.isBlank()) return null
        val lyric = runCatching { String(Base64.getDecoder().decode(content), Charsets.UTF_8) }.getOrNull().orEmpty()
        if (lyric.isBlank()) return null
        return LyricInfo(lyric = lyric)
    }
}

// ───────────────────────── 酷我音乐 ─────────────────────────

private class KwApi : PlatformApi {
    override val key = "kw"

    private val minfoRegex = Regex("level:(\\w+),bitrate:(\\d+),format:(\\w+),size:([\\w.]+)")

    override suspend fun search(query: String, page: Int, limit: Int): SearchResult {
        val url = "http://search.kuwo.cn/r.s?client=kt&all=${enc(query)}&pn=${page - 1}&rn=$limit&uid=794762570" +
            "&ver=kwplayer_ar_9.2.2.1&vipver=1&show_copyright_off=1&newver=1&ft=music&cluster=0&strategy=2012" +
            "&encoding=utf8&rformat=json&vermerge=1&mobi=1&issubtitle=1"
        val root = JSONObject(Net.getString(url))
        val arr = root.optJSONArray("abslist") ?: JSONArray()
        val songs = ArrayList<Song>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val minfo = item.s("N_MINFO")
            val typeMap = linkedMapOf<String, QualityType>()
            minfoRegex.findAll(minfo).forEach { m ->
                val bitrate = m.groupValues[2]
                val size = m.groupValues[4].uppercase()
                val type = when (bitrate) {
                    "4000" -> "flac24bit"
                    "2000" -> "flac"
                    "320" -> "320k"
                    "128" -> "128k"
                    else -> null
                }
                if (type != null && !typeMap.containsKey(type)) {
                    typeMap[type] = QualityType(type, size)
                }
            }
            val types = Quality.order.mapNotNull { typeMap[it.key] }.toMutableList()
            if (types.isEmpty()) {
                types.add(QualityType("128k"))
                types.add(QualityType("320k"))
            }
            val durationSec = item.s("DURATION").toIntOrNull() ?: 0
            val rid = item.s("MUSICRID").removePrefix("MUSIC_")
            songs.add(
                Song(
                    source = "kw",
                    songmid = rid,
                    name = htmlDecode(item.s("SONGNAME")),
                    singer = htmlDecode(item.s("ARTIST")).replace("&", "、"),
                    albumName = htmlDecode(item.s("ALBUM")),
                    albumId = item.s("ALBUMID"),
                    songId = rid,
                    interval = formatPlayTime(durationSec),
                    durationSec = durationSec,
                    types = types
                )
            )
        }
        val total = root.s("TOTAL").toIntOrNull() ?: songs.size
        return SearchResult(songs, total)
    }

    override suspend fun lyric(song: Song): LyricInfo? {
        if (song.songmid.isBlank()) return null
        val url = "http://mlyric.kuwo.cn/mobi.s?f=web&type=lyric&lrcx=1&rid=${enc(song.songmid)}&encode=utf8"
        val bytes = Net.getBytes(url) ?: return null
        var headerEnd = -1
        for (i in 0 until bytes.size - 3) {
            if (bytes[i] == 13.toByte() && bytes[i + 1] == 10.toByte() && bytes[i + 2] == 13.toByte() && bytes[i + 3] == 10.toByte()) {
                headerEnd = i
                break
            }
        }
        if (headerEnd < 0) return null
        val compressed = bytes.copyOfRange(headerEnd + 4, bytes.size)
        val inflated = inflateZlib(compressed) ?: return null
        val b64 = String(inflated, Charsets.ISO_8859_1).trim()
        val cipher = runCatching { Base64.getMimeDecoder().decode(b64) }.getOrNull() ?: return null
        val key = "yeelion".toByteArray(Charsets.UTF_8)
        for (i in cipher.indices) {
            cipher[i] = (cipher[i].toInt() xor key[i % key.size].toInt()).toByte()
        }
        val text = String(cipher, Charsets.UTF_8)
        if (text.isBlank() || !text.contains("[")) return null
        return LyricInfo(lyric = text)
    }

    private fun inflateZlib(data: ByteArray): ByteArray? {
        val inflater = Inflater()
        return try {
            inflater.setInput(data)
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            while (!inflater.finished()) {
                val n = inflater.inflate(buf)
                if (n == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                } else {
                    out.write(buf, 0, n)
                }
            }
            if (out.size() == 0) null else out.toByteArray()
        } catch (_: Throwable) {
            null
        } finally {
            inflater.end()
        }
    }
}
