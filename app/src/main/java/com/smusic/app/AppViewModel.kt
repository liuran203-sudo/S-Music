package com.smusic.app

import android.app.Application
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.smusic.app.data.AddToPlaylistResult
import com.smusic.app.data.EngineState
import com.smusic.app.data.LyricInfo
import com.smusic.app.data.MusicRepository
import com.smusic.app.data.Playlist
import com.smusic.app.data.Quality
import com.smusic.app.data.ResolveMode
import com.smusic.app.data.Song
import com.smusic.app.data.UiStyle
import com.smusic.app.player.PlayerManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LyricUiState(
    val loading: Boolean = false,
    val info: LyricInfo? = null,
    val error: String? = null,
    val songId: String? = null
)

@OptIn(UnstableApi::class)
class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repo: MusicRepository = AppGraph.repository
    private val scope = viewModelScope

    // 播放器
    val playerState = PlayerManager.state

    // 数据
    val sources = repo.sources
    val activeSourceId = repo.activeSourceId
    val engineState = repo.engineState
    val sourceLogs = repo.sourceLogs
    val favorites = repo.favorites
    val history = repo.history
    val playlists = repo.playlists
    val searchHistory = repo.searchHistory
    val defaultQuality = repo.defaultQuality
    val uiStyle = repo.uiStyle
    val liquidGlass = repo.liquidGlass
    val capsuleDock = repo.capsuleDock
    val resolveMode = repo.resolveMode
    val allowMatch = repo.allowMatch

    // 搜索
    val searchQuery = MutableStateFlow("")
    val searchPlatform = MutableStateFlow("all")
    val searchResults = MutableStateFlow<List<Song>>(emptyList())
    val searchLoading = MutableStateFlow(false)
    val searchError = MutableStateFlow<String?>(null)
    val searchTotal = MutableStateFlow(0)
    val searchPage = MutableStateFlow(1)
    val searchHasMore = MutableStateFlow(false)
    private var searchJob: Job? = null
    private var searchGeneration = 0

    private val _searchFocusRequest = MutableStateFlow(0)
    val searchFocusRequest: StateFlow<Int> = _searchFocusRequest.asStateFlow()

    // 歌词
    val lyricState = MutableStateFlow(LyricUiState())
    private var lyricJob: Job? = null

    // 音源导入
    val importing = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    fun toast(message: String) {
        _messages.tryEmit(message)
    }

    // ── 搜索 ──────────────────────────────────────────────

    fun onSearchQueryChange(value: String) {
        searchQuery.value = value
    }

    fun requestSearchFocus() {
        _searchFocusRequest.value += 1
    }

    fun submitSearch(
        query: String = searchQuery.value,
        platform: String = searchPlatform.value,
        recordHistory: Boolean = true
    ) {
        val q = query.trim()
        if (q.isEmpty()) return
        searchQuery.value = q
        searchPlatform.value = platform
        val generation = ++searchGeneration
        searchJob?.cancel()
        searchJob = scope.launch {
            searchLoading.value = true
            searchError.value = null
            searchResults.value = emptyList()
            searchTotal.value = 0
            searchPage.value = 1
            searchHasMore.value = false
            try {
                val limit = if (platform == "all") 8 else 25
                val (songs, total) = repo.search(q, platform, 1, limit)
                if (generation != searchGeneration) return@launch
                searchResults.value = songs
                searchTotal.value = total
                searchPage.value = 1
                searchHasMore.value = platform != "all" && songs.isNotEmpty() && songs.size < total
                if (recordHistory) repo.addSearchHistory(q)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (generation == searchGeneration) {
                    searchError.value = friendlyMessage(e)
                    searchResults.value = emptyList()
                    searchTotal.value = 0
                }
            } finally {
                if (generation == searchGeneration) searchLoading.value = false
            }
        }
    }

    fun loadMore() {
        val platform = searchPlatform.value
        val q = searchQuery.value.trim()
        if (platform == "all" || q.isEmpty() || searchLoading.value || !searchHasMore.value) return
        val generation = searchGeneration
        val nextPage = searchPage.value + 1
        searchJob = scope.launch {
            searchLoading.value = true
            try {
                val (songs, total) = repo.search(q, platform, nextPage, 25)
                if (generation != searchGeneration) return@launch
                val existing = searchResults.value.map { it.id }.toMutableSet()
                val merged = searchResults.value + songs.filter { existing.add(it.id) }
                searchResults.value = merged
                searchTotal.value = total
                searchPage.value = nextPage
                searchHasMore.value = songs.isNotEmpty() && merged.size < total
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast("加载更多失败：${friendlyMessage(e)}")
            } finally {
                if (generation == searchGeneration) searchLoading.value = false
            }
        }
    }

    fun selectPlatform(platform: String) {
        searchPlatform.value = platform
        val q = searchQuery.value.trim()
        if (q.isNotEmpty()) submitSearch(q, platform, recordHistory = false)
    }

    fun clearSearch() {
        searchGeneration++
        searchJob?.cancel()
        searchQuery.value = ""
        searchResults.value = emptyList()
        searchError.value = null
        searchTotal.value = 0
        searchHasMore.value = false
        searchLoading.value = false
    }

    fun clearSearchHistory() {
        repo.clearSearchHistory()
    }

    // ── 播放控制 ──────────────────────────────────────────

    fun playQueue(songs: List<Song>, startIndex: Int) {
        PlayerManager.playQueue(songs, startIndex)
    }

    fun togglePlayPause() = PlayerManager.togglePlayPause()
    fun next() = PlayerManager.next()
    fun previous() = PlayerManager.previous()
    fun seekTo(positionMs: Long) = PlayerManager.seekTo(positionMs)
    fun toggleShuffle() = PlayerManager.toggleShuffle()
    fun cycleRepeat() = PlayerManager.cycleRepeatMode()
    fun retryPlayback() = PlayerManager.retry()

    fun setQuality(quality: Quality) {
        PlayerManager.setQuality(quality)
    }

    fun qualitiesFor(song: Song): List<Quality> = repo.availableQualities(song)

    fun setUiStyle(style: UiStyle) {
        repo.setUiStyle(style)
    }

    fun setCapsuleDock(enabled: Boolean) {
        repo.setCapsuleDock(enabled)
    }

    fun setLiquidGlass(enabled: Boolean) {
        repo.setLiquidGlass(enabled)
        toast(if (enabled) "液态玻璃已开启" else "液态玻璃已关闭")
    }

    fun setResolveMode(mode: ResolveMode) {
        repo.setResolveMode(mode)
        toast("解析策略：${mode.label}")
    }

    fun setAllowMatch(allow: Boolean) {
        repo.setAllowMatch(allow)
        toast(if (allow) "已开启跨平台匹配" else "已关闭跨平台匹配")
    }

    fun clearLyricCache() {
        repo.clearLyricCache()
        toast("歌词缓存已清空")
    }

    // ── 歌词 ──────────────────────────────────────────────

    fun loadLyric(song: Song?) {
        lyricJob?.cancel()
        if (song == null) {
            lyricState.value = LyricUiState()
            return
        }
        val current = lyricState.value
        if (current.songId == song.id && (current.info != null || current.loading)) return
        lyricState.value = LyricUiState(loading = true, songId = song.id)
        lyricJob = scope.launch {
            val info = runCatching { repo.getLyric(song) }.getOrNull()
            if (lyricState.value.songId == song.id) {
                lyricState.value = LyricUiState(loading = false, info = info, songId = song.id)
            }
        }
    }

    // ── 收藏 / 历史 / 歌单 ────────────────────────────────

    fun toggleFavorite(song: Song) {
        val added = repo.toggleFavorite(song)
        toast(if (added) "已加入我的收藏" else "已取消收藏")
    }

    fun removeFavorite(songId: String) {
        repo.removeFavorite(songId)
        toast("已取消收藏")
    }

    fun clearHistory() {
        repo.clearHistory()
        toast("已清空最近播放")
    }

    fun createPlaylist(name: String): Playlist {
        val playlist = repo.createPlaylist(name)
        toast("已创建歌单「${playlist.name}」")
        return playlist
    }

    fun createPlaylistAndAdd(name: String, song: Song) {
        val playlist = repo.createPlaylist(name)
        repo.addToPlaylist(playlist.id, song)
        toast("已添加到「${playlist.name}」")
    }

    fun addToPlaylist(playlistId: String, song: Song) {
        when (repo.addToPlaylist(playlistId, song)) {
            AddToPlaylistResult.ADDED -> toast("已添加到歌单")
            AddToPlaylistResult.EXISTS -> toast("这首歌已经在歌单里了")
            AddToPlaylistResult.NOT_FOUND -> toast("歌单不存在")
        }
    }

    fun removeFromPlaylist(playlistId: String, songId: String) {
        repo.removeFromPlaylist(playlistId, songId)
        toast("已从歌单移除")
    }

    fun deletePlaylist(id: String) {
        repo.deletePlaylist(id)
        toast("歌单已删除")
    }

    // ── 音源管理 ──────────────────────────────────────────

    fun importSourceText(script: String, label: String = "粘贴导入") {
        if (importing.value) return
        scope.launch {
            importing.value = true
            val result = try {
                repo.importSource(script, label)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Result.failure(t)
            }
            result.onSuccess { toast("已导入并启用「${it.name}」") }
                .onFailure { toast("导入失败：${friendlyMessage(it)}") }
            importing.value = false
        }
    }

    fun importSourceUrl(url: String) {
        if (importing.value) return
        scope.launch {
            importing.value = true
            val result = try {
                repo.importSourceFromUrl(url)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Result.failure(t)
            }
            result.onSuccess { toast("已导入并启用「${it.name}」") }
                .onFailure { toast("导入失败：${friendlyMessage(it)}") }
            importing.value = false
        }
    }

    fun activateSource(id: String) {
        val current = engineState.value
        if (current is EngineState.Ready && current.sourceId == id) return
        if (current is EngineState.Loading && current.sourceId == id) return
        scope.launch {
            val result = try {
                repo.activateSource(id)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                // 脚本运行时（QuickJS 原生库）异常不能让整个应用崩溃
                Result.failure(t)
            }
            result.onSuccess { toast("已切换到「${it.name}」") }
                .onFailure { toast("音源启用失败：${friendlyMessage(it)}") }
        }
    }

    fun deleteSource(id: String) {
        val ok = repo.deleteSource(id)
        toast(if (ok) "音源已删除" else "内置音源不可删除")
    }

    fun clearSourceLogs() = repo.clearLogs()

    private fun friendlyMessage(e: Throwable): String {
        val m = e.message?.trim().orEmpty()
        return when {
            m.isBlank() -> "网络异常，请稍后重试"
            m.contains("Unable to resolve host", true) ||
                m.contains("Failed to connect", true) ||
                m.contains("timeout", true) ||
                m.contains("timed out", true) ||
                m.contains("Canceled", true) ||
                m.contains("closed", true) -> "网络连接失败，请检查网络后重试"
            m.startsWith("HTTP 5") -> "音乐平台暂时不可用，请稍后重试"
            m.startsWith("HTTP 4") -> "请求过于频繁或接口受限，请稍后重试"
            else -> m.take(180)
        }
    }
}
