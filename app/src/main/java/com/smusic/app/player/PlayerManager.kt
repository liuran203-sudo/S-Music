package com.smusic.app.player

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.smusic.app.AppLog
import com.smusic.app.data.MusicRepository
import com.smusic.app.data.Platform
import com.smusic.app.data.Quality
import com.smusic.app.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val queue: List<Song> = emptyList(),
    val index: Int = -1,
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val quality: String = Quality.Q128.key,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val error: String? = null,
    val resolvedVia: String? = null
)

@UnstableApi
object PlayerManager {
    private lateinit var appContext: Context
    private lateinit var repository: MusicRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var exo: ExoPlayer? = null
    private var loadJob: Job? = null
    private var playGeneration = 0
    private var retriedCurrent = false

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    val player: ExoPlayer
        get() = exo ?: throw IllegalStateException("播放器尚未初始化")

    @Synchronized
    fun init(context: Context, repo: MusicRepository) {
        if (exo != null) return
        appContext = context.applicationContext
        repository = repo
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val player = ExoPlayer.Builder(appContext)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        exo = player
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> _state.update { it.copy(isBuffering = true) }
                    Player.STATE_READY -> {
                        retriedCurrent = false
                        val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: _state.value.durationMs
                        _state.update { it.copy(isBuffering = false, isLoading = false, durationMs = duration, error = null) }
                    }
                    Player.STATE_ENDED -> {
                        _state.update { it.copy(isBuffering = false, isPlaying = false) }
                        handleTrackEnded()
                    }
                    Player.STATE_IDLE -> _state.update { it.copy(isBuffering = false) }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                AppLog.log("player", "ExoPlayer 错误: code=${error.errorCode} ${error.message}")
                _state.update { it.copy(isBuffering = false, isPlaying = false) }
                if (_state.value.currentSong == null) return
                if (!retriedCurrent) {
                    retriedCurrent = true
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    _state.update { it.copy(error = "音频地址失效，正在重新解析…") }
                    loadCurrent(autoPlay = true, seekToMs = pos, requestedQuality = null, resetRetry = false, force = true)
                } else {
                    _state.update {
                        it.copy(isLoading = false, error = "播放失败：${friendlyError(error)}")
                    }
                }
            }
        })

        scope.launch {
            while (isActive) {
                delay(400L)
                val p = exo ?: continue
                val snapshot = _state.value
                if (snapshot.currentSong != null && !snapshot.isLoading && p.playbackState != Player.STATE_IDLE) {
                    val pos = p.currentPosition.coerceAtLeast(0L)
                    val dur = p.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: snapshot.durationMs
                    _state.update {
                        if (it.isLoading) it else it.copy(positionMs = pos, durationMs = dur)
                    }
                }
            }
        }
    }

    private fun friendlyError(error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "网络连接异常"
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "音频地址已失效或无权访问"
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "音频文件不存在"
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> "音频格式不支持"
        else -> error.message?.take(100) ?: "未知错误"
    }

    private fun chooseQuality(song: Song, requested: Quality?): Quality {
        val available = repository.availableQualities(song)
        if (available.isEmpty()) return requested ?: repository.defaultQuality.value
        if (requested != null && requested in available) return requested
        val default = repository.defaultQuality.value
        if (default in available) return default
        return available.first()
    }

    private fun buildMediaItem(song: Song, url: String): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(song.name)
            .setArtist(song.singer)
            .setAlbumTitle(song.albumName.ifBlank { "S-Music" })
            .setGenre(Platform.labelOf(song.source))
            .apply {
                if (song.img.startsWith("http://") || song.img.startsWith("https://")) {
                    setArtworkUri(Uri.parse(song.img))
                }
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(url)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun startPlaybackService() {
        runCatching {
            ContextCompat.startForegroundService(appContext, Intent(appContext, PlaybackService::class.java))
        }.onFailure { AppLog.log("player", "启动播放服务失败: ${it.javaClass.simpleName}: ${it.message}") }
    }

    fun playQueue(songs: List<Song>, startIndex: Int) {
        if (songs.isEmpty()) return
        val index = startIndex.coerceIn(0, songs.lastIndex)
        _state.update {
            it.copy(queue = songs, index = index, error = null)
        }
        loadCurrent(autoPlay = true, seekToMs = 0L, requestedQuality = null, resetRetry = true)
    }

    private fun loadCurrent(
        autoPlay: Boolean,
        seekToMs: Long,
        requestedQuality: Quality?,
        resetRetry: Boolean,
        force: Boolean = false
    ) {
        val snapshot = _state.value
        val song = snapshot.queue.getOrNull(snapshot.index) ?: return
        val quality = chooseQuality(song, requestedQuality ?: Quality.of(snapshot.quality))
        if (resetRetry) retriedCurrent = false
        val generation = ++playGeneration
        loadJob?.cancel()
        _state.update {
            it.copy(
                currentSong = song,
                isLoading = true,
                isBuffering = false,
                isPlaying = false,
                error = null,
                resolvedVia = null,
                quality = quality.key,
                positionMs = seekToMs,
                durationMs = if (seekToMs == 0L) song.durationSec * 1000L else it.durationMs
            )
        }
        loadJob = scope.launch {
            val result = runCatching { repository.resolveMusicUrl(song, quality.key, force) }
            if (generation != playGeneration) return@launch
            result.onSuccess { resolved ->
                // 始终展示用户选中的原歌曲，不因跨平台匹配而替换歌曲信息
                val playSong = song
                AppLog.log("player", "解析成功 ${playSong.name} (${playSong.source}/${quality.key}) via ${resolved.via} matched=${resolved.matchedFrom} -> ${resolved.url.take(90)}")
                val p = exo ?: return@launch
                try {
                    p.stop()
                    p.setMediaItem(buildMediaItem(playSong, resolved.url))
                    p.prepare()
                    if (seekToMs > 0L) p.seekTo(seekToMs)
                    p.playWhenReady = autoPlay
                    if (autoPlay) p.play() else p.pause()
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = null,
                            currentSong = playSong,
                            resolvedVia = resolved.via,
                            durationMs = if (playSong.durationSec > 0) playSong.durationSec * 1000L else it.durationMs
                        )
                    }
                    repository.addHistory(playSong)
                    if (autoPlay) startPlaybackService()
                } catch (t: Throwable) {
                    _state.update {
                        it.copy(isLoading = false, isPlaying = false, error = "播放失败：${t.message ?: "未知错误"}")
                    }
                }
            }.onFailure { error ->
                val msg = error.message?.takeIf { it.isNotBlank() } ?: "解析播放地址失败"
                AppLog.log("player", "解析失败 ${song.name}: $msg")
                _state.update { it.copy(isLoading = false, isPlaying = false, error = msg) }
            }
        }
    }

    fun togglePlayPause() {
        val s = _state.value
        val p = exo ?: return
        val song = s.currentSong
        if (song == null) {
            if (s.queue.isNotEmpty()) loadCurrent(autoPlay = true, seekToMs = 0L, requestedQuality = null, resetRetry = true)
            return
        }
        if (s.isLoading) return
        if (p.isPlaying) {
            p.pause()
            return
        }
        if (s.error != null || p.playbackState == Player.STATE_IDLE || p.playbackState == Player.STATE_ENDED) {
            loadCurrent(autoPlay = true, seekToMs = if (p.playbackState == Player.STATE_ENDED) 0L else s.positionMs, requestedQuality = Quality.of(s.quality), resetRetry = true)
            return
        }
        p.play()
        startPlaybackService()
    }

    fun retry() {
        val s = _state.value
        if (s.currentSong == null) return
        loadCurrent(
            autoPlay = true,
            seekToMs = s.positionMs.coerceAtLeast(0L),
            requestedQuality = Quality.of(s.quality),
            resetRetry = true,
            force = true
        )
    }

    fun next(auto: Boolean = false) {
        val s = _state.value
        if (s.queue.isEmpty()) return
        val nextIndex = if (s.shuffle && s.queue.size > 1) {
            var r: Int
            do {
                r = s.queue.indices.random()
            } while (r == s.index)
            r
        } else {
            s.index + 1
        }
        if (nextIndex > s.queue.lastIndex) {
            when {
                s.repeatMode == Player.REPEAT_MODE_ALL -> {
                    _state.update { it.copy(index = 0) }
                    loadCurrent(autoPlay = true, seekToMs = 0L, requestedQuality = null, resetRetry = true)
                }
                auto -> {
                    exo?.stop()
                    _state.update { it.copy(isPlaying = false, isBuffering = false, positionMs = 0L) }
                }
                else -> {
                    _state.update { it.copy(index = 0) }
                    loadCurrent(autoPlay = true, seekToMs = 0L, requestedQuality = null, resetRetry = true)
                }
            }
        } else {
            _state.update { it.copy(index = nextIndex) }
            loadCurrent(autoPlay = true, seekToMs = 0L, requestedQuality = null, resetRetry = true)
        }
    }

    fun previous() {
        val s = _state.value
        val p = exo ?: return
        if (s.queue.isEmpty()) return
        if (p.currentPosition > 3000L && s.error == null && !s.isLoading) {
            p.seekTo(0L)
            _state.update { it.copy(positionMs = 0L) }
            return
        }
        val prevIndex = if (s.shuffle && s.queue.size > 1) {
            var r: Int
            do {
                r = s.queue.indices.random()
            } while (r == s.index)
            r
        } else {
            s.index - 1
        }
        val target = if (prevIndex < 0) s.queue.lastIndex else prevIndex
        _state.update { it.copy(index = target) }
        loadCurrent(autoPlay = true, seekToMs = 0L, requestedQuality = null, resetRetry = true)
    }

    fun playAt(index: Int) {
        val s = _state.value
        if (index !in s.queue.indices) return
        _state.update { it.copy(index = index) }
        loadCurrent(autoPlay = true, seekToMs = 0L, requestedQuality = null, resetRetry = true)
    }

    fun seekTo(positionMs: Long) {
        val p = exo ?: return
        val max = _state.value.durationMs.coerceAtLeast(0L)
        val target = positionMs.coerceIn(0L, if (max > 0) max else positionMs.coerceAtLeast(0L))
        p.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun toggleShuffle() {
        _state.update { it.copy(shuffle = !it.shuffle) }
    }

    fun cycleRepeatMode() {
        _state.update {
            val next = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            it.copy(repeatMode = next)
        }
    }

    fun setQuality(quality: Quality) {
        repository.setDefaultQuality(quality)
        val s = _state.value
        if (s.currentSong == null) {
            _state.update { it.copy(quality = quality.key) }
            return
        }
        if (quality.key == s.quality && s.error == null) return
        val p = exo
        val wasPlaying = (p?.playWhenReady == true) || s.isPlaying
        val pos = (p?.currentPosition ?: s.positionMs).coerceAtLeast(0L)
        loadCurrent(autoPlay = wasPlaying, seekToMs = pos, requestedQuality = quality, resetRetry = true)
    }

    private fun handleTrackEnded() {
        val s = _state.value
        val p = exo ?: return
        if (s.repeatMode == Player.REPEAT_MODE_ONE) {
            p.seekTo(0L)
            p.play()
        } else {
            next(auto = true)
        }
    }
}
