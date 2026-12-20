package com.smusic.app.data

import android.content.Context
import com.smusic.app.AppLog
import com.smusic.app.source.EngineInitResult
import com.smusic.app.source.LxSourceEngine
import com.smusic.app.source.ScriptMeta
import com.smusic.app.source.parseScriptMeta
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class AddToPlaylistResult { ADDED, EXISTS, NOT_FOUND }

data class PlaybackResolved(val url: String, val via: String, val song: Song, val matchedFrom: String? = null)

class MusicRepository(private val context: Context) {
    private val store = AppStore(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activationMutex = Mutex()

    private val preloadScript: String by lazy {
        context.assets.open("lx-preload.js").bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private var engine: LxSourceEngine? = null

    // ── 音源 ──────────────────────────────────────────────
    private val _sources = MutableStateFlow(store.loadSources())
    val sources: StateFlow<List<UserSource>> = _sources.asStateFlow()

    private val _activeSourceId = MutableStateFlow(store.activeSourceId)
    val activeSourceId: StateFlow<String?> = _activeSourceId.asStateFlow()

    private val _engineState = MutableStateFlow<EngineState>(EngineState.Idle)
    val engineState: StateFlow<EngineState> = _engineState.asStateFlow()

    private val _sourceLogs = MutableStateFlow<List<String>>(emptyList())
    val sourceLogs: StateFlow<List<String>> = _sourceLogs.asStateFlow()

    // ── 收藏 / 历史 / 歌单 / 搜索历史 ─────────────────────
    private val _favorites = MutableStateFlow(store.loadSongs(AppStore.KEY_FAVORITES))
    val favorites: StateFlow<List<Song>> = _favorites.asStateFlow()

    private val _history = MutableStateFlow(store.loadSongs(AppStore.KEY_HISTORY))
    val history: StateFlow<List<Song>> = _history.asStateFlow()

    private val _playlists = MutableStateFlow(store.loadPlaylists())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _searchHistory = MutableStateFlow(store.loadStringList(AppStore.KEY_SEARCH_HISTORY))
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _defaultQuality = MutableStateFlow(Quality.of(store.defaultQuality) ?: Quality.Q128)
    val defaultQuality: StateFlow<Quality> = _defaultQuality.asStateFlow()

    private val _uiStyle = MutableStateFlow(UiStyle.of(store.uiStyle))
    val uiStyle: StateFlow<UiStyle> = _uiStyle.asStateFlow()

    private val _liquidGlass = MutableStateFlow(store.liquidGlass)
    val liquidGlass: StateFlow<Boolean> = _liquidGlass.asStateFlow()

    private val _capsuleDock = MutableStateFlow(store.capsuleDock)
    val capsuleDock: StateFlow<Boolean> = _capsuleDock.asStateFlow()

    private val _resolveMode = MutableStateFlow(ResolveMode.of(store.resolveMode))
    val resolveMode: StateFlow<ResolveMode> = _resolveMode.asStateFlow()

    private val _allowMatch = MutableStateFlow(store.allowMatch)
    val allowMatch: StateFlow<Boolean> = _allowMatch.asStateFlow()

    private val lyricCache = ConcurrentHashMap<String, LyricInfo>()
    private val lyricFailed = ConcurrentHashMap.newKeySet<String>()

    init {
        runCatching {
            store.ensureUiStyleMigrated()
            _uiStyle.value = UiStyle.of(store.uiStyle)
            _liquidGlass.value = store.liquidGlass
            _capsuleDock.value = store.capsuleDock
            seedBuiltInIfNeeded()
            val active = _activeSourceId.value?.takeIf { id -> _sources.value.any { it.id == id } }
                ?: _sources.value.firstOrNull()?.id
            if (active != null) {
                _activeSourceId.value = active
                store.activeSourceId = active
            }
        }.onFailure { AppLog.log("repo", "初始化异常: ${it.stackTraceToString()}") }
        // 注意：LX 脚本引擎不再随应用启动自动初始化（避免 QuickJS 原生库在部分机型上崩溃或拖慢启动），
        // 只有真正需要脚本解析或用户主动启用音源时才会懒加载。
    }

    private fun seedBuiltInIfNeeded() {
        // 移除所有旧的内置音源（脚本取链已大面积失效或版本过旧），统一替换为内置 fish_music
        val existing = _sources.value.filterNot { it.builtIn || it.id == LEGACY_BUILTIN_ID || it.id.startsWith("builtin") }.toMutableList()
        val script = runCatching {
            context.assets.open("sources/fish.js").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()
        if (script != null && script.length > 40) {
            runCatching {
                val meta = parseScriptMeta(script)
                val idx = existing.indexOfFirst { it.id == BUILTIN_ID }
                val fresh = UserSource(
                    id = BUILTIN_ID,
                    name = meta.name.ifBlank { "fish_music" },
                    description = meta.description,
                    version = meta.version,
                    author = meta.author,
                    homepage = meta.homepage,
                    script = script,
                    builtIn = true,
                    supported = if (idx >= 0) existing[idx].supported else emptyMap()
                )
                if (idx >= 0) existing[idx] = fresh else existing.add(0, fresh)
                _sources.value = existing
                store.saveSources(existing)
            }
        }
        val active = _activeSourceId.value
        if (active == null || active == LEGACY_BUILTIN_ID || active.startsWith("builtin") || _sources.value.none { it.id == active }) {
            _activeSourceId.value = _sources.value.firstOrNull { it.id == BUILTIN_ID }?.id
                ?: _sources.value.firstOrNull()?.id
            store.activeSourceId = _activeSourceId.value
        }
        store.builtInSeeded = true
    }

    private fun appendLog(line: String) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val text = "[$ts] ${line.take(400)}"
        AppLog.log("source", line)
        _sourceLogs.update { (it + text).takeLast(80) }
    }

    fun clearLogs() {
        _sourceLogs.value = emptyList()
    }

    /** 启用指定音源，重建 JS 运行时并等待初始化结果。 */
    suspend fun activateSource(id: String): Result<UserSource> = activationMutex.withLock {
        activateSourceLocked(id)
    }

    private suspend fun activateSourceLocked(id: String): Result<UserSource> {
        val src = _sources.value.firstOrNull { it.id == id }
            ?: return Result.failure(IllegalStateException("音源不存在"))
        if (engine != null && _engineState.value is EngineState.Ready && _activeSourceId.value == id) {
            return Result.success(src)
        }
        engine?.let {
            appendLog("停用音源「${_engineState.value.let { s -> if (s is EngineState.Ready) s.name else src.name }}」")
            runCatching { it.destroy() }
        }
        engine = null
        _activeSourceId.value = id
        store.activeSourceId = id
        _engineState.value = EngineState.Loading(id, src.name)
        appendLog("正在加载音源「${src.name}」v${src.version.ifBlank { "-" }}")

        val meta = ScriptMeta(src.name, src.description, src.version, src.author, src.homepage)
        val newEngine = LxSourceEngine(
            scriptId = src.id,
            meta = meta,
            rawScript = src.script,
            preloadScript = preloadScript,
            client = Net.client
        ) { line -> appendLog(line) }
        engine = newEngine
        val result: EngineInitResult = try {
            newEngine.start().await()
        } catch (e: CancellationException) {
            runCatching { newEngine.destroy() }
            if (engine === newEngine) engine = null
            _engineState.value = EngineState.Error(id, src.name, "音源加载已取消")
            throw e
        } catch (t: Throwable) {
            EngineInitResult(false, t.message?.take(200) ?: "音源运行时异常")
        }
        return if (result.success) {
            val updated = src.copy(supported = result.supported)
            _sources.update { list -> list.map { if (it.id == id) updated else it } }
            store.saveSources(_sources.value)
            _engineState.value = EngineState.Ready(id, src.name, result.supported)
            Result.success(updated)
        } else {
            val message = result.error ?: "音源初始化失败"
            _engineState.value = EngineState.Error(id, src.name, message)
            appendLog("音源「${src.name}」加载失败：$message")
            if (engine === newEngine) {
                newEngine.destroy()
                engine = null
            }
            Result.failure(IllegalStateException(message))
        }
    }

    suspend fun importSource(script: String, label: String = "手动导入"): Result<UserSource> {
        val trimmed = script.trim()
        if (trimmed.length < 40 || (!trimmed.contains("globalThis.lx") && !trimmed.contains("lx."))) {
            return Result.failure(IllegalStateException("不是有效的落雪（LX）音源脚本"))
        }
        val meta = parseScriptMeta(trimmed)
        appendLog("开始校验音源「${meta.name}」($label)")
        val testEngine = LxSourceEngine(
            scriptId = "import-test",
            meta = meta,
            rawScript = trimmed,
            preloadScript = preloadScript,
            client = Net.client
        ) { line -> appendLog(line) }
        val init = try {
            testEngine.start().await()
        } catch (t: Throwable) {
            EngineInitResult(false, t.message?.take(200) ?: "音源运行时异常")
        }
        runCatching { testEngine.destroy() }
        if (!init.success) {
            return Result.failure(IllegalStateException(init.error ?: "脚本初始化失败"))
        }
        if (init.supported.isEmpty()) {
            return Result.failure(IllegalStateException("脚本未声明任何可用平台"))
        }
        val newSource = UserSource(
            id = UUID.randomUUID().toString(),
            name = meta.name,
            description = meta.description,
            version = meta.version,
            author = meta.author,
            homepage = meta.homepage,
            script = trimmed,
            builtIn = false,
            supported = init.supported
        )
        _sources.update { it + newSource }
        store.saveSources(_sources.value)
        appendLog("已导入音源「${newSource.name}」")
        activateSource(newSource.id)
        return Result.success(newSource)
    }

    suspend fun importSourceFromUrl(rawUrl: String): Result<UserSource> {
        val url = rawUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return Result.failure(IllegalStateException("请输入以 http(s):// 开头的链接"))
        }
        val script = fetchScript(url)
        return if (script != null) {
            importSource(script, label = "链接导入")
        } else {
            Result.failure(IllegalStateException("下载脚本失败，请检查链接或网络"))
        }
    }

    private suspend fun fetchScript(url: String): String? = withContext(Dispatchers.IO) {
        fun download(target: String): String? = runCatching {
            val request = Request.Builder().url(target).header("User-Agent", Net.UA).get().build()
            Net.client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull()

        // GitHub raw 在部分网络下无法直连，优先走加速通道
        val candidates = if (url.contains("raw.githubusercontent.com")) {
            listOf("https://gh-proxy.org/" + url, url)
        } else {
            listOf(url)
        }
        var body = ""
        for (target in candidates) {
            val text = download(target)?.trim().orEmpty()
            if (text.length >= 40 && !text.startsWith("<!DOCTYPE", true) && !text.startsWith("<html", true)) {
                body = text
                break
            }
        }
        if (body.length < 40) null else body
    }

    fun deleteSource(id: String): Boolean {
        val src = _sources.value.firstOrNull { it.id == id } ?: return false
        if (src.builtIn) return false
        _sources.update { list -> list.filterNot { it.id == id } }
        store.saveSources(_sources.value)
        appendLog("已删除音源「${src.name}」")
        if (_activeSourceId.value == id) {
            val fallback = _sources.value.firstOrNull { it.id == BUILTIN_ID } ?: _sources.value.firstOrNull()
            if (fallback != null) {
                scope.launch { activateSource(fallback.id) }
            } else {
                engine?.destroy()
                engine = null
                _activeSourceId.value = null
                store.activeSourceId = null
                _engineState.value = EngineState.Idle
            }
        }
        return true
    }

    /** 当前音源对某平台支持的可选音质（按从低到高排序）。 */
    fun supportedQualities(sourceKey: String): List<Quality> {
        val ready = _engineState.value as? EngineState.Ready ?: return emptyList()
        val keys = ready.supported[sourceKey]?.qualitys ?: emptyList()
        return Quality.order.filter { it.key in keys }
    }

    /** 某首歌实际可选的音质：歌曲自身音质列表与脚本声明音质的并集。 */
    fun availableQualities(song: Song): List<Quality> {
        val fromSong = Quality.order.filter { q -> song.types.any { it.type == q.key } }
        val fromScript = supportedQualities(song.source)
        val union = (fromSong + fromScript).distinct()
        return if (union.isEmpty()) Quality.order.toList() else Quality.order.filter { it in union }
    }

    /** 懒加载 LX 脚本引擎；sourceId 为空时使用当前启用的音源。返回是否已就绪。 */
    private suspend fun ensureEngine(sourceId: String? = null): Boolean {
        val target = sourceId
            ?: _activeSourceId.value?.takeIf { id -> _sources.value.any { it.id == id } }
            ?: _sources.value.firstOrNull()?.id
            ?: return false
        val cur = _engineState.value
        if (cur is EngineState.Ready && cur.sourceId == target) return true
        if (cur is EngineState.Loading && cur.sourceId == target) {
            withTimeoutOrNull(10_000L) {
                while (_engineState.value is EngineState.Loading && (_engineState.value as EngineState.Loading).sourceId == target) delay(150L)
            }
            val now = _engineState.value
            return now is EngineState.Ready && now.sourceId == target
        }
        runCatching { activateSource(target) }
        val after = _engineState.value
        if (after is EngineState.Loading && after.sourceId == target) {
            withTimeoutOrNull(10_000L) {
                while (_engineState.value is EngineState.Loading && (_engineState.value as EngineState.Loading).sourceId == target) delay(150L)
            }
        }
        val done = _engineState.value
        return done is EngineState.Ready && done.sourceId == target
    }

    /**
     * 解析播放地址。
     * - 智能模式：应用内直连解析优先，失败后回退当前 LX 音源脚本
     * - 脚本优先：先脚本（懒加载），再直连
     * - 仅直连：只走直连解析
     * 无论走哪条线路，返回的 song 始终是用户选中的原歌曲。
     */
    suspend fun resolveMusicUrl(song: Song, quality: String, force: Boolean = false): PlaybackResolved {
        // 本地音乐：songmid 直接存的是 content:// 媒体 URI，无需联网解析
        if (song.source == "local") {
            return PlaybackResolved(url = song.songmid, via = "本地文件", song = song)
        }
        val mode = _resolveMode.value
        val errors = mutableListOf<String>()
        AppLog.log("resolve", "开始解析 ${song.name} - ${song.singer} (${song.source}/${quality}) mode=$mode")

        suspend fun tryDirect(): PlaybackResolved? {
            // 直连解析内部是同步网络请求，必须切到 IO 线程，否则主线程会抛 NetworkOnMainThreadException
            val r = withContext(Dispatchers.IO) {
                DirectResolver.resolve(
                    song = song,
                    quality = quality,
                    force = force,
                    allowMatch = _allowMatch.value,
                    onLog = { appendLog(it) }
                )
            }
            return r?.let {
                PlaybackResolved(url = it.url, via = it.via, song = song, matchedFrom = it.matchedPlatform)
            }
        }

        suspend fun tryScriptOnce(sourceId: String): PlaybackResolved? {
            if (!ensureEngine(sourceId)) {
                val cur = _engineState.value
                if (cur is EngineState.Error) errors.add("音源初始化失败：${cur.message}")
                return null
            }
            val ready = _engineState.value as? EngineState.Ready ?: return null
            if (ready.sourceId != sourceId) return null
            if (!ready.supported.containsKey(song.source)) {
                errors.add("当前音源「${ready.name}」不支持${Platform.labelOf(song.source)}")
                return null
            }
            val eng = engine ?: return null
            return try {
                val url = eng.resolveMusicUrl(song, quality)
                if (url.isBlank()) {
                    errors.add("音源返回空地址")
                    null
                } else {
                    // 校验脚本返回的地址确实可播且不是试听片段（酷我 VIP 歌曲常见 11 秒片段）
                    val verified = DirectResolver.verifyUrl(url, expectedDurationSec = song.durationSec)
                    if (verified == null) {
                        appendLog("脚本返回的地址无法播放或只是试听片段：${url.take(90)}")
                        errors.add("音源返回的地址无法播放")
                        null
                    } else {
                        appendLog("脚本取链成功 · ${ready.name} · ${song.name}")
                        PlaybackResolved(url = verified.url, via = "脚本 · ${ready.name}", song = song)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                val msg = e.message?.take(120).orEmpty().ifBlank { "脚本取链失败" }
                appendLog("脚本取链失败：$msg")
                errors.add(msg)
                null
            }
        }

        suspend fun tryScript(): PlaybackResolved? {
            // 当前音源失败时自动回退到内置 fish_music，避免用户因旧音源/失效音源无法播放
            val activeId = _activeSourceId.value
            val candidates = if (activeId == null || activeId == BUILTIN_ID) {
                listOf(BUILTIN_ID)
            } else {
                listOf(activeId, BUILTIN_ID)
            }
            for (id in candidates) {
                tryScriptOnce(id)?.let { return it }
                if (id != BUILTIN_ID && candidates.size > 1) {
                    appendLog("音源「${_sources.value.firstOrNull { it.id == id }?.name ?: id}」解析失败，改用内置 fish_music 重试")
                }
            }
            return null
        }

        when (mode) {
            ResolveMode.SCRIPT -> {
                tryScript()?.let { return it }
                tryDirect()?.let { return it }
            }
            ResolveMode.DIRECT -> {
                tryDirect()?.let { return it }
            }
            ResolveMode.AUTO -> {
                // 直连解析最多等 7 秒，超时或失败就交给内置音源脚本，避免用户干等
                withTimeoutOrNull(7_000L) { tryDirect() }?.let { return it }
                tryScript()?.let { return it }
            }
        }
        val detail = errors.firstOrNull { it.isNotBlank() }
        AppLog.log("resolve", "解析失败 ${song.name} (${song.source}/${quality}) mode=$mode errors=${errors.joinToString(" | ")}")
        throw IllegalStateException(
            if (detail != null) "无法播放「${song.name}」：$detail" else "无法播放「${song.name}」：所有解析线路均不可用"
        )
    }

    // ── 搜索与歌词 ────────────────────────────────────────

    suspend fun search(query: String, platform: String, page: Int, limit: Int): Pair<List<Song>, Int> =
        withContext(Dispatchers.IO) {
            if (platform == "all") {
                val results = coroutineScope {
                    PlatformApis.all().map { api ->
                        async { runCatching { api.search(query, 1, limit) } }
                    }.awaitAll()
                }
                val ok = results.mapNotNull { it.getOrNull() }
                if (ok.isEmpty()) {
                    val err = results.firstNotNullOfOrNull { it.exceptionOrNull() }
                    throw err ?: IllegalStateException("搜索失败")
                }
                val lists = ok.map { it.songs }
                val merged = mutableListOf<Song>()
                val maxSize = lists.maxOfOrNull { it.size } ?: 0
                for (i in 0 until maxSize) {
                    for (list in lists) {
                        if (i < list.size) merged.add(list[i])
                    }
                }
                merged to ok.sumOf { it.total }
            } else {
                val api = PlatformApis.get(platform) ?: throw IllegalArgumentException("不支持的平台")
                val res = api.search(query, page, limit)
                res.songs to res.total
            }
        }

    suspend fun getLyric(song: Song): LyricInfo? = withContext(Dispatchers.IO) {
        lyricCache[song.id]?.let { return@withContext it }
        if (lyricFailed.contains(song.id)) return@withContext null
        var found: LyricInfo? = null
        val own = PlatformApis.get(song.source)
        if (own != null) {
            found = runCatching { own.lyric(song) }.getOrNull()?.takeIf { it.lyric.isNotBlank() }
        }
        if (found == null) {
            val targetName = normalizeName(song.name)
            val q = listOf(song.name, song.singer).filter { it.isNotBlank() }.joinToString(" ")
            for (api in PlatformApis.all()) {
                if (api.key == song.source) continue
                val candidates = runCatching { api.search(q, 1, 4).songs }.getOrNull() ?: continue
                val candidate = candidates.firstOrNull {
                    val n = normalizeName(it.name)
                    n == targetName || n.contains(targetName) || targetName.contains(n)
                } ?: candidates.firstOrNull() ?: continue
                val l = runCatching { api.lyric(candidate) }.getOrNull()
                if (l != null && l.lyric.isNotBlank()) {
                    found = l
                    break
                }
            }
        }
        val result = found
        if (result != null) lyricCache[song.id] = result else lyricFailed.add(song.id)
        result
    }

    private fun normalizeName(input: String): String =
        input.lowercase().replace(Regex("[\\s（）()\\[\\]【】·.,，。!！?？'\"\\-]"), "")

    // ── 收藏 ──────────────────────────────────────────────

    fun toggleFavorite(song: Song): Boolean {
        val current = _favorites.value
        val exists = current.any { it.id == song.id }
        val updated = if (exists) current.filterNot { it.id == song.id } else listOf(song) + current
        _favorites.value = updated
        store.saveSongs(AppStore.KEY_FAVORITES, updated)
        return !exists
    }

    fun removeFavorite(songId: String) {
        val updated = _favorites.value.filterNot { it.id == songId }
        _favorites.value = updated
        store.saveSongs(AppStore.KEY_FAVORITES, updated)
    }

    // ── 最近播放 ──────────────────────────────────────────

    fun addHistory(song: Song) {
        val updated = (listOf(song) + _history.value.filterNot { it.id == song.id }).take(100)
        _history.value = updated
        store.saveSongs(AppStore.KEY_HISTORY, updated)
    }

    fun clearHistory() {
        _history.value = emptyList()
        store.saveSongs(AppStore.KEY_HISTORY, emptyList())
    }

    // ── 歌单 ──────────────────────────────────────────────

    fun createPlaylist(name: String): Playlist {
        val clean = name.trim().ifBlank { "新建歌单" }
        val playlist = Playlist(name = clean.take(24))
        _playlists.update { it + playlist }
        store.savePlaylists(_playlists.value)
        return playlist
    }

    fun deletePlaylist(id: String) {
        _playlists.update { list -> list.filterNot { it.id == id } }
        store.savePlaylists(_playlists.value)
    }

    fun addToPlaylist(playlistId: String, song: Song): AddToPlaylistResult {
        val playlist = _playlists.value.firstOrNull { it.id == playlistId } ?: return AddToPlaylistResult.NOT_FOUND
        if (playlist.songs.any { it.id == song.id }) return AddToPlaylistResult.EXISTS
        _playlists.update { list ->
            list.map { if (it.id == playlistId) it.copy(songs = it.songs + song) else it }
        }
        store.savePlaylists(_playlists.value)
        return AddToPlaylistResult.ADDED
    }

    fun removeFromPlaylist(playlistId: String, songId: String) {
        _playlists.update { list ->
            list.map { if (it.id == playlistId) it.copy(songs = it.songs.filterNot { s -> s.id == songId }) else it }
        }
        store.savePlaylists(_playlists.value)
    }

    // ── 搜索历史与设置 ────────────────────────────────────

    fun addSearchHistory(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val updated = (listOf(q) + _searchHistory.value.filterNot { it == q }).take(12)
        _searchHistory.value = updated
        store.saveStringList(AppStore.KEY_SEARCH_HISTORY, updated)
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        store.saveStringList(AppStore.KEY_SEARCH_HISTORY, emptyList())
    }

    fun setDefaultQuality(quality: Quality) {
        _defaultQuality.value = quality
        store.defaultQuality = quality.key
    }

    fun setUiStyle(style: UiStyle) {
        AppLog.log("theme", "setUiStyle $style")
        _uiStyle.value = style
        store.uiStyle = style.key
    }

    fun setLiquidGlass(enabled: Boolean) {
        AppLog.log("theme", "setLiquidGlass $enabled")
        _liquidGlass.value = enabled
        store.liquidGlass = enabled
    }

    fun setCapsuleDock(enabled: Boolean) {
        AppLog.log("theme", "setCapsuleDock $enabled")
        _capsuleDock.value = enabled
        store.capsuleDock = enabled
    }

    fun setResolveMode(mode: ResolveMode) {
        _resolveMode.value = mode
        store.resolveMode = mode.key
    }

    fun setAllowMatch(allow: Boolean) {
        _allowMatch.value = allow
        store.allowMatch = allow
    }

    fun clearLyricCache() {
        lyricCache.clear()
        lyricFailed.clear()
    }

    companion object {
        const val BUILTIN_ID = "builtin-fish"
        const val LEGACY_BUILTIN_ID = "builtin-qingliang"
    }
}
