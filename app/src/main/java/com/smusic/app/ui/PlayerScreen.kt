package com.smusic.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.smusic.app.AppViewModel
import androidx.media3.common.Player
import com.smusic.app.LyricUiState
import com.smusic.app.data.LrcLine
import com.smusic.app.data.LyricParser
import com.smusic.app.data.Playlist
import com.smusic.app.player.PlayerUiState
import com.smusic.app.data.Quality
import com.smusic.app.data.Song
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 全屏播放页 —— 按 Apple Music（iOS 26）的「正在播放」版式重做：
 *
 * · 背景：整张封面放大模糊 + 深色渐变蒙层，颜色随专辑封面呼吸；
 * · 封面：大圆角方形封面 + 深投影，播放时放大、暂停时回缩，轻点或左滑切到歌词；
 * · 信息：左侧 歌名 / 歌手（歌手用强调色），右侧 收藏 + 添加到歌单；
 * · 进度：细胶囊进度条（可点按 / 拖动跳转），左侧已播放时长，右侧显示剩余 "-m:ss"；
 * · 控制：随机 / 上一首 / 白色圆形播放暂停键 / 下一首 / 循环（单曲循环图标切换）；
 * · 底部：歌词、输出设备（AirPlay 位）、播放队列 三个入口；
 * · 歌词：左对齐大号粗体、逐句高亮、远处歌词渐隐，点击任意一句跳转。
 *
 * 液态玻璃开关开启时，顶部按钮、进度条、播放控制面板、底部工具条与歌词浮层都换成
 * [liquidGlassSurface] 的真实背景采样玻璃；关闭时则是 Apple Music 式的半透明深色浮层。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    viewModel: AppViewModel,
    state: PlayerUiState,
    lyricState: LyricUiState,
    playlists: List<Playlist>,
    favorites: List<Song>,
    engineName: String?,
    onBack: () -> Unit,
    onAddToPlaylist: (Song) -> Unit
) {
    val song = state.currentSong ?: return
    val lines = remember(lyricState.info) { LyricParser.parse(lyricState.info) }
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showQuality by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    val isFavorite = favorites.any { it.id == song.id }
    val glass = IsGlassEnabled
    val scope = rememberCoroutineScope()

    val activeIndex = if (lines.isEmpty()) -1
        else lines.indexOfLast { it.timeMs <= state.positionMs + 120L }.coerceAtLeast(0)
    val duration = state.durationMs.takeIf { it > 0L } ?: (song.durationSec * 1000L)

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF08080B))) {
        // ── 背景：模糊封面 + 深色渐变 ─────────────────────
        AppleBackdrop(song = song)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
        ) {
            // ── 顶部栏 ─────────────────────────────────────
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppleCircleButton(
                    icon = Icons.Rounded.ExpandMore,
                    contentDescription = "收起播放页",
                    glass = glass,
                    onClick = onBack
                )
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        when {
                            showLyrics -> "歌词"
                            state.resolvedVia != null -> "正在播放 · ${state.resolvedVia}"
                            else -> "正在播放"
                        },
                        color = Color.White.copy(alpha = 0.62f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ApplePillButton(
                    text = qualityShortLabel(state.quality),
                    glass = glass,
                    onClick = { showQuality = true }
                )
            }

            // ── 中部：封面 / 歌词 ───────────────────────────
            AnimatedContent(
                targetState = showLyrics,
                transitionSpec = {
                    if (targetState) {
                        (fadeIn(tween(240)) + scaleIn(tween(280), initialScale = 0.94f)) togetherWith
                            (fadeOut(tween(160)) + scaleOut(tween(200), targetScale = 0.94f))
                    } else {
                        (fadeIn(tween(240)) + scaleIn(tween(280), initialScale = 0.94f)) togetherWith
                            (fadeOut(tween(160)) + scaleOut(tween(200), targetScale = 0.94f))
                    }
                },
                modifier = Modifier.fillMaxWidth().weight(1f),
                label = "player_stage"
            ) { lyricsMode ->
                if (lyricsMode) {
                    AppleLyrics(
                        song = song,
                        lines = lines,
                        loading = lyricState.loading,
                        activeIndex = activeIndex,
                        onSeek = { ms -> viewModel.seekTo(ms) },
                        onBackToCover = { showLyrics = false }
                    )
                } else {
                    AppleArtworkStage(
                        song = song,
                        isPlaying = state.isPlaying,
                        isFavorite = isFavorite,
                        glass = glass,
                        onToggleFavorite = { viewModel.toggleFavorite(song) },
                        onAddToPlaylist = { onAddToPlaylist(song) },
                        onOpenLyrics = { if (lines.isNotEmpty() || lyricState.error != null) showLyrics = true },
                        onSwipeToLyrics = { showLyrics = true }
                    )
                }
            }

            // ── 错误提示 ───────────────────────────────────
            if (state.error != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x33FF453A))
                        .clickable { viewModel.retryPlayback() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = Color(0xFFFF9A9A), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${state.error.take(48)} · 点击重试",
                        color = Color(0xFFFFC9C9),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // ── 进度条 + 时间 ───────────────────────────────
            AppleProgressBar(
                positionMs = state.positionMs,
                durationMs = duration,
                buffering = state.isBuffering || state.isLoading,
                onSeek = { viewModel.seekTo(it) }
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 7.dp, start = 2.dp, end = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    formatTime(state.positionMs),
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "-${formatTime((duration - state.positionMs).coerceAtLeast(0L))}",
                    color = Color.White.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(14.dp))

            // ── 播放控制（液态玻璃下为整块玻璃托盘） ───────
            val dockShape = RoundedCornerShape(34.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (glass) Modifier.liquidGlassSurface(dockShape, elevation = 18.dp, glow = Color(0xFF6EA8FF))
                        else Modifier
                            .clip(dockShape)
                            .background(Color.White.copy(alpha = 0.075f))
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AppleControlIcon(
                        icon = Icons.Rounded.Shuffle,
                        contentDescription = if (state.shuffle) "随机播放：开" else "随机播放：关",
                        active = state.shuffle,
                        onClick = { viewModel.toggleShuffle() }
                    )
                    AppleControlIcon(
                        icon = Icons.Rounded.SkipPrevious,
                        contentDescription = "上一首",
                        large = true,
                        onClick = { viewModel.previous() }
                    )
                    ApplePlayPauseButton(
                        isPlaying = state.isPlaying,
                        loading = state.isBuffering || (state.isLoading && state.queue.isNotEmpty()),
                        onClick = { viewModel.togglePlayPause() }
                    )
                    AppleControlIcon(
                        icon = Icons.Rounded.SkipNext,
                        contentDescription = "下一首",
                        large = true,
                        onClick = { viewModel.next() }
                    )
                    AppleControlIcon(
                        icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = when (state.repeatMode) {
                            Player.REPEAT_MODE_ONE -> "单曲循环"
                            Player.REPEAT_MODE_ALL -> "列表循环"
                            else -> "不循环"
                        },
                        active = state.repeatMode != Player.REPEAT_MODE_OFF,
                        onClick = { viewModel.cycleRepeat() }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    AppleUtilityButton(
                        icon = Icons.Rounded.FormatQuote,
                        label = "歌词",
                        active = showLyrics,
                        glass = glass,
                        onClick = { showLyrics = !showLyrics }
                    )
                    AppleUtilityButton(
                        icon = Icons.Rounded.Devices,
                        label = engineName?.let { "输出" } ?: "输出",
                        active = false,
                        glass = glass,
                        onClick = {
                            viewModel.toast(
                                buildString {
                                    append("输出：本机扬声器 / 蓝牙")
                                    if (!engineName.isNullOrBlank()) append(" · 音源：$engineName")
                                    if (!state.resolvedVia.isNullOrBlank()) append(" · 线路：${state.resolvedVia}")
                                }
                            )
                        }
                    )
                    AppleUtilityButton(
                        icon = Icons.Rounded.QueueMusic,
                        label = "待播 ${state.queue.size}",
                        active = showQueue,
                        glass = glass,
                        onClick = { showQueue = true }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
        }

        // ── 音质选择 ───────────────────────────────────────
        if (showQuality) {
            val qualities = remember(song.id) { viewModel.qualitiesFor(song) }
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showQuality = false },
                sheetState = sheetState,
                containerColor = Color(0xFF17171C),
                contentColor = Color.White,
                dragHandle = { SheetDragHandle() }
            ) {
                Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 26.dp)) {
                    Text("音质", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "当前：${Quality.of(state.quality)?.label ?: state.quality} · 平台不提供时自动降级",
                        color = Color.White.copy(alpha = 0.55f),
                        style = MaterialTheme.typography.labelSmall
                    )
                    Spacer(Modifier.height(12.dp))
                    if (qualities.isEmpty()) {
                        Text("该歌曲暂无音质信息", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        qualities.forEach { q ->
                            val selected = q == Quality.of(state.quality)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        viewModel.setQuality(q)
                                        showQuality = false
                                    }
                                    .background(if (selected) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(q.label, color = if (selected) Color(0xFF9CC2FF) else Color.White, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        when (q) {
                                            Quality.Q128 -> "省流量，适合移动网络"
                                            Quality.Q320 -> "更高码率，通用兼容"
                                            Quality.FLAC -> "无损音质，细节更丰富"
                                            Quality.FLAC24 -> "Hi-Res 高解析音频"
                                        },
                                        color = Color.White.copy(alpha = 0.5f),
                                        fontSize = 12.sp
                                    )
                                }
                                if (selected) Text("已选", color = Color(0xFF9CC2FF), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // ── 播放队列 ───────────────────────────────────────
        if (showQueue) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showQueue = false },
                sheetState = sheetState,
                containerColor = Color(0xFF17171C),
                contentColor = Color.White,
                dragHandle = { SheetDragHandle() }
            ) {
                Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 26.dp)) {
                    Text("播放队列", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(2.dp))
                    Text("共 ${state.queue.size} 首", color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(Modifier.fillMaxWidth().height(360.dp)) {
                        itemsIndexed(state.queue) { index, item ->
                            val current = index == state.index
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewModel.playQueue(state.queue, index)
                                        showQueue = false
                                    }
                                    .background(if (current) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CoverArt(item, Modifier.size(42.dp), RoundedCornerShape(8.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.name,
                                        color = if (current) Color(0xFF9CC2FF) else Color.White,
                                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        item.singer,
                                        color = Color.White.copy(alpha = 0.55f),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (current) {
                                    Icon(
                                        if (state.isPlaying) Icons.Rounded.FormatQuote else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color(0xFF9CC2FF),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}


// ───────────────────────── 背景 ─────────────────────────

@Composable
private fun AppleBackdrop(song: Song) {
    val context = LocalContext.current
    val p = CurrentPalette
    Box(Modifier.fillMaxSize()) {
        // 无封面时的兜底：按当前风格强调色铺一层深色氛围渐变
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(p.ink, p.accent.copy(alpha = 0.35f), Color(0xFF08080B))
                    )
                )
        )
        if (song.img.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(song.img).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.45f)
                    .blur(72.dp)
                    .background(Color.Black.copy(alpha = 0.10f))
            )
        }
        // 顶部略亮、向下沉入深色的渐变，保证白字与封面都有足够对比
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.22f),
                        0.40f to Color(0xFF0B0B10).copy(alpha = 0.46f),
                        0.78f to Color(0xFF09090D).copy(alpha = 0.86f),
                        1f to Color(0xFF07070A).copy(alpha = 0.96f)
                    )
                )
        )
    }
}

// ───────────────────────── 封面舞台 ─────────────────────────

@Composable
private fun AppleArtworkStage(
    song: Song,
    isPlaying: Boolean,
    isFavorite: Boolean,
    glass: Boolean,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenLyrics: () -> Unit,
    onSwipeToLyrics: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "artwork_scale"
    )
    var dragAccum by remember { mutableFloatStateOf(0f) }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            val shape = RoundedCornerShape(14.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .aspectRatio(1f)
                    .scale(scale)
                    .shadow(
                        elevation = 38.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.70f),
                        spotColor = Color.Black.copy(alpha = 0.55f)
                    )
                    .clip(shape)
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { onOpenLyrics() })
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragAccum = 0f },
                            onDragCancel = { dragAccum = 0f },
                            onDragEnd = {
                                if (abs(dragAccum) > 80f) onSwipeToLyrics()
                                dragAccum = 0f
                            },
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                dragAccum += amount
                            }
                        )
                    }
            ) {
                CoverArt(song = song, modifier = Modifier.fillMaxSize(), shape = shape)
            }
        }
        Spacer(Modifier.height(18.dp))

        // 歌名 / 歌手 + 右侧 收藏 / 歌单
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    song.name,
                    color = Color.White,
                    fontSize = 21.sp,
                    lineHeight = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    song.singer.ifBlank { song.albumName.ifBlank { "未知歌手" } },
                    color = Color(0xFF9CC2FF).copy(alpha = 0.92f),
                    fontSize = 18.sp,
                    lineHeight = 23.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(44.dp)) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isFavorite) "取消收藏" else "收藏",
                    tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(25.dp)
                )
            }
            IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(44.dp)) {
                Icon(
                    Icons.Rounded.AddCircleOutline,
                    contentDescription = "添加到歌单",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(25.dp)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}

// ───────────────────────── 歌词 ─────────────────────────

@Composable
private fun AppleLyrics(
    song: Song,
    lines: List<LrcLine>,
    loading: Boolean,
    activeIndex: Int,
    onSeek: (Long) -> Unit,
    onBackToCover: () -> Unit
) {
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex, lines.size) {
        if (lines.isNotEmpty() && activeIndex >= 0) {
            listState.animateScrollToItem(
                index = (activeIndex - 3).coerceAtLeast(0),
                scrollOffset = 0
            )
        }
    }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDragCancel = { dragAccum = 0f },
                    onDragEnd = {
                        if (dragAccum > 80f) onBackToCover()
                        dragAccum = 0f
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        dragAccum += amount
                    }
                )
            }
    ) {
        // 顶部小封面 + 歌名 · 歌手
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArt(song, Modifier.size(44.dp), RoundedCornerShape(8.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(song.name, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(song.singer, color = Color.White.copy(alpha = 0.58f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                loading && lines.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = Color.White.copy(alpha = 0.7f), strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("正在加载歌词…", color = Color.White.copy(alpha = 0.55f), fontSize = 13.sp)
                    }
                }
                lines.isEmpty() -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("暂无歌词", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "这首歌暂时没有可用的歌词，轻点封面或向右滑动回到封面。",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 19.sp
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 110.dp, bottom = 150.dp)
                    ) {
                        itemsIndexed(lines) { index, line ->
                            val distance = abs(index - activeIndex)
                            val active = distance == 0
                            // Apple Music 式远景渐隐：离当前句越远越淡、略缩
                            val alpha = when {
                                active -> 1f
                                distance == 1 -> 0.56f
                                distance == 2 -> 0.36f
                                distance == 3 -> 0.22f
                                else -> 0.10f
                            }
                            val size = when {
                                active -> 29.sp
                                distance <= 2 -> 27.sp
                                else -> 25.sp
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSeek((line.timeMs - 80L).coerceAtLeast(0L)) }
                                    .padding(vertical = 9.dp, horizontal = 2.dp)
                            ) {
                                Text(
                                    line.text,
                                    color = Color.White.copy(alpha = alpha),
                                    fontSize = size,
                                    lineHeight = (size.value * 1.24f).sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.3).sp
                                )
                                if (line.translation.isNotBlank()) {
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        line.translation,
                                        color = Color.White.copy(alpha = (alpha * 0.78f).coerceAtLeast(0.12f)),
                                        fontSize = if (active) 17.sp else 15.sp,
                                        lineHeight = 22.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── 进度条 ─────────────────────────

@Composable
private fun AppleProgressBar(
    positionMs: Long,
    durationMs: Long,
    buffering: Boolean,
    onSeek: (Long) -> Unit
) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    val playedFraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val shownFraction = dragFraction ?: playedFraction
    val barHeight = if (dragFraction != null) 8.dp else 5.dp
    val shape = RoundedCornerShape(50)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(durationMs) {
                detectTapGestures { offset ->
                    if (durationMs > 0L) {
                        val f = (offset.x / size.width).coerceIn(0f, 1f)
                        onSeek((f * durationMs).toLong())
                    }
                }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        if (durationMs > 0L) dragFraction = (offset.x / size.width).coerceIn(0f, 1f)
                    },
                    onDragCancel = { dragFraction = null },
                    onDragEnd = {
                        val f = dragFraction
                        dragFraction = null
                        if (f != null && durationMs > 0L) onSeek((f * durationMs).toLong())
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        if (durationMs > 0L) {
                            dragFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // 轨道
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.22f))
        )
        // 已播放
        Box(
            modifier = Modifier
                .fillMaxWidth(shownFraction)
                .height(barHeight)
                .clip(shape)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.88f), Color.White)
                    )
                )
        )
        // 拖动时显示圆形滑块
        if (dragFraction != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(shownFraction)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .shadow(4.dp, CircleShape, clip = false)
                )
            }
        }
        if (buffering) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .clip(shape)
                    .background(Color.White.copy(alpha = 0.12f))
            )
        }
    }
}

// ───────────────────────── 按钮 ─────────────────────────

@Composable
private fun AppleCircleButton(
    icon: ImageVector,
    contentDescription: String,
    glass: Boolean,
    onClick: () -> Unit
) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(38.dp)
            .then(
                if (glass) Modifier.liquidGlassSurface(shape, alpha = 1.05f, tint = Color.White.copy(alpha = 0.04f))
                else Modifier.clip(shape).background(Color.White.copy(alpha = 0.13f))
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun ApplePillButton(text: String, glass: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .height(34.dp)
            .then(
                if (glass) Modifier.liquidGlassSurface(shape, alpha = 1.05f, tint = Color.White.copy(alpha = 0.04f))
                else Modifier.clip(shape).background(Color.White.copy(alpha = 0.13f))
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AppleControlIcon(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    active: Boolean = false,
    large: Boolean = false
) {
    val tint = if (active) Color(0xFF9CC2FF) else Color.White
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(if (large) 54.dp else 44.dp)
            .clip(CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(if (large) 36.dp else 22.dp)
        )
        if (active && !large) {
            // 激活态的小圆点（随机 / 循环）
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
    }
}

@Composable
private fun ApplePlayPauseButton(isPlaying: Boolean, loading: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.94f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "play_scale"
    )
    Box(
        modifier = Modifier
            .size(72.dp)
            .scale(scale)
            .shadow(14.dp, CircleShape, clip = false, ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black.copy(alpha = 0.35f))
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = Color(0xFF111114),
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
        } else {
            Icon(
                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "暂停" else "播放",
                tint = Color(0xFF0A0A0D),
                modifier = Modifier.size(42.dp)
            )
        }
    }
}

@Composable
private fun AppleUtilityButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    glass: Boolean,
    onClick: () -> Unit
) {
    val tint = if (active) Color(0xFF9CC2FF) else Color.White.copy(alpha = 0.82f)
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .then(
                if (glass) Modifier.liquidGlassSurface(RoundedCornerShape(50), alpha = 1.05f, tint = Color.White.copy(alpha = 0.03f))
                else Modifier.background(Color.White.copy(alpha = if (active) 0.13f else 0.06f))
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = tint, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SheetDragHandle() {
    Box(
        modifier = Modifier
            .padding(top = 10.dp, bottom = 8.dp)
            .width(38.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.28f))
    )
}

// ───────────────────────── 工具函数 ─────────────────────────

private fun formatTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val m = total / 60L
    val s = total % 60L
    return "%d:%02d".format(m, s)
}

private fun qualityShortLabel(key: String): String = Quality.of(key)?.let {
    when (it) {
        Quality.Q128 -> "标准"
        Quality.Q320 -> "高品质"
        Quality.FLAC -> "无损"
        Quality.FLAC24 -> "Hi-Res"
    }
} ?: "音质"