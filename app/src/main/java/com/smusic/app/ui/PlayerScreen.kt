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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.smusic.app.AppViewModel
import com.smusic.app.LyricUiState
import com.smusic.app.data.LrcLine
import com.smusic.app.data.LyricParser
import com.smusic.app.data.Playlist
import com.smusic.app.data.Quality
import com.smusic.app.data.Song
import com.smusic.app.player.PlayerUiState
import kotlinx.coroutines.launch

/**
 * Apple Music 风格「正在播放」页：
 * 模糊封面氛围背景 + 大圆角方形封面（轻点切换歌词）+ 左对齐标题/歌手 +
 * 可拖动细进度条（已播 / 剩余时间）+ 白色圆形播放键 + 底部玻璃工具胶囊 +
 * 左对齐粗体递进模糊歌词；下滑收起，右上角打开音质与待播队列。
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val isFavorite = favorites.any { it.id == song.id }
    val lines = remember(lyricState.info, lyricState.songId) { LyricParser.parse(lyricState.info) }
    val glass = IsGlassEnabled
    val backdrop = rememberGlassBackdropState(blurRadius = 20.dp, saturation = 1.45f)
    val glassLight = rememberGlassLightState()

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    CompositionLocalProvider(LocalGlassBackdrop provides backdrop, LocalGlassLight provides glassLight) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = dragOffset
                val progress = (dragOffset / 600f).coerceIn(0f, 1f)
                alpha = 1f - progress * 0.25f
            }
            .background(Color(0xFF0A0A0C))
    ) {
        // ── 氛围背景：模糊封面 + 深色渐隐 ──
        AppleAmbientBackdrop(song = song, backdrop = backdrop)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ── 顶部：收起按钮 / 标题 / 更多 ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { dragOffset = 0f },
                            onVerticalDrag = { _, amount ->
                                dragOffset = (dragOffset + amount).coerceAtLeast(0f)
                            },
                            onDragEnd = {
                                if (dragOffset > with(density) { 110.dp.toPx() }) onBack()
                                dragOffset = 0f
                            },
                            onDragCancel = { dragOffset = 0f }
                        )
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "收起", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "正在播放",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        engineName?.let { "音源 · $it" } ?: "S-Music",
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable { showQueue = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.MoreHoriz, contentDescription = "音质与队列", tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }

            // ── 封面 / 歌词（轻点封面切换） ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = showLyrics,
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                    label = "artwork_lyrics"
                ) { lyricsMode ->
                    if (lyricsMode) {
                        AppleLyrics(
                            lines = lines,
                            loading = lyricState.loading,
                            positionMs = state.positionMs,
                            onSeek = { viewModel.seekTo(it) },
                            onClose = { showLyrics = false }
                        )
                    } else {
                        AppleArtworkStage(
                            song = song,
                            isPlaying = state.isPlaying,
                            onClick = { showLyrics = true }
                        )
                    }
                }
            }

            // ── 标题 / 歌手 ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp)
                    .padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        song.name,
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 26.sp
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            song.singer,
                            color = Color.White.copy(alpha = 0.62f),
                            fontSize = 17.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        song.qualityBadge?.let {
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(it, color = Color.White.copy(alpha = 0.9f), fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .clickable { viewModel.toggleFavorite(song) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFavorite) "取消收藏" else "收藏",
                        tint = if (isFavorite) Color(0xFFFF4D6D) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(23.dp)
                    )
                }
            }

            // ── 进度条 ──
            AppleProgressBar(
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                onSeek = { viewModel.seekTo(it) },
                modifier = Modifier.padding(horizontal = 26.dp).padding(top = 14.dp)
            )

            // ── 播放控制 ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 30.dp)
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppleControlIcon(
                    icon = Icons.Rounded.Shuffle,
                    active = state.shuffle,
                    description = "随机播放",
                    onClick = { viewModel.toggleShuffle() }
                )
                AppleControlIcon(
                    icon = Icons.Rounded.SkipPrevious,
                    description = "上一首",
                    size = 34.dp,
                    onClick = { viewModel.previous() }
                )
                ApplePlayPauseButton(
                    isPlaying = state.isPlaying,
                    loading = state.isBuffering || state.isLoading,
                    onClick = { viewModel.togglePlayPause() }
                )
                AppleControlIcon(
                    icon = Icons.Rounded.SkipNext,
                    description = "下一首",
                    size = 34.dp,
                    onClick = { viewModel.next() }
                )
                AppleControlIcon(
                    icon = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    active = state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF,
                    description = "循环模式",
                    onClick = { viewModel.cycleRepeat() }
                )
            }

            // ── 底部工具胶囊：歌词 / 输出 / 待播 / 添加到歌单 ──
            val dockShape = RoundedCornerShape(28.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp)
                    .padding(top = 14.dp, bottom = 6.dp)
                    .height(58.dp)
                    .then(
                        if (glass) Modifier.liquidGlassSurface(dockShape, elevation = 12.dp)
                        else Modifier.clip(dockShape).background(Color.White.copy(alpha = 0.11f))
                    )
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppleUtilityButton(
                    icon = Icons.Rounded.FormatQuote,
                    description = "歌词",
                    active = showLyrics,
                    modifier = Modifier.weight(1f)
                ) { showLyrics = !showLyrics }
                AppleUtilityButton(
                    icon = Icons.Rounded.Devices,
                    description = "音质",
                    modifier = Modifier.weight(1f)
                ) { showQueue = true }
                AppleUtilityButton(
                    icon = Icons.Rounded.QueueMusic,
                    description = "待播队列",
                    modifier = Modifier.weight(1f)
                ) { showQueue = true }
                AppleUtilityButton(
                    icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                    description = "添加到歌单",
                    modifier = Modifier.weight(1f)
                ) { onAddToPlaylist(song) }
            }
        }

        // 播放错误提示
        if (state.error != null) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 58.dp, start = 20.dp, end = 20.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xCC2A1214))
                    .clickable { viewModel.retryPlayback() }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "播放失败：${state.error} · 点按重试",
                    color = Color(0xFFFFB4AB),
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    // ── 音质与待播队列 ──
    if (showQueue) {
        val qualities = remember(song.id) { viewModel.qualitiesFor(song) }
        ModalBottomSheet(
            onDismissRequest = { showQueue = false },
            sheetState = sheetState,
            containerColor = Color(0xFF17171A),
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        ) {
            Column(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 26.dp)) {
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.22f))
                )
                Spacer(Modifier.height(16.dp))
                Text("音质", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    qualities.ifEmpty { Quality.order }.forEach { q ->
                        val selected = state.quality == q.key
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (selected) Color.White else Color.White.copy(alpha = 0.12f))
                                .clickable { viewModel.setQuality(q) }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                qualityShortLabel(q.key),
                                color = if (selected) Color.Black else Color.White.copy(alpha = 0.85f),
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Text("接下来播放", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (state.queue.isEmpty()) {
                    Text("播放队列为空", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
                } else {
                    LazyColumn(Modifier.height(300.dp)) {
                        itemsIndexed(state.queue, key = { _, s -> s.id }) { index, item ->
                            val current = index == state.index
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        viewModel.playQueue(state.queue, index)
                                        showQueue = false
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CoverArt(item, Modifier.size(42.dp), RoundedCornerShape(8.dp))
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        item.name,
                                        color = if (current) Color(0xFFFA2D48) else Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        item.singer,
                                        color = Color.White.copy(alpha = 0.5f),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (current) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFFFA2D48), modifier = Modifier.size(18.dp))
                                }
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
private fun AppleAmbientBackdrop(song: Song, backdrop: GlassBackdropState) {
    val img = song.img
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (IsGlassEnabled) Modifier.liquidBackdropSource(backdrop) else Modifier)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2A2A33), Color(0xFF141418), Color(0xFF08080A))
                )
            )
    ) {
        if (img.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(img).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .scale(1.5f)
                    .blur(72.dp)
            )
        }
        // 顶部与底部压暗，保证文字对比度
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.34f),
                        0.45f to Color.Black.copy(alpha = 0.28f),
                        1f to Color.Black.copy(alpha = 0.72f)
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
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.93f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "artwork_scale"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        val shape = RoundedCornerShape(14.dp)
        Box(
            modifier = Modifier
                .padding(horizontal = 26.dp)
                .fillMaxWidth()
                .aspectRatio(1f)
                .scale(scale)
                .shadow(
                    30.dp, shape, clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.55f),
                    spotColor = Color.Black.copy(alpha = 0.55f)
                )
                .clip(shape)
                .background(Color(0xFF1C1C20))
        ) {
            CoverArt(song = song, modifier = Modifier.fillMaxSize(), shape = shape)
        }
    }
}

// ───────────────────────── 进度条 ─────────────────────────

@Composable
private fun AppleProgressBar(
    positionMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var widthPx by remember { mutableFloatStateOf(0f) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val total = durationMs.coerceAtLeast(1L)
    val fraction = dragFraction ?: (positionMs.toFloat() / total).coerceIn(0f, 1f)
    val barHeight = 7.dp
    val shownBarHeight = if (dragFraction != null) barHeight * 1.5f else barHeight
    val shownPosition = if (dragFraction != null) (dragFraction!! * total).toLong() else positionMs
    val remaining = (total - shownPosition).coerceAtLeast(0L)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .onSizeChanged { widthPx = it.width.toFloat() }
                .pointerInput(total) {
                    detectTapGestures { offset ->
                        if (widthPx > 0f) {
                            val f = (offset.x / widthPx).coerceIn(0f, 1f)
                            onSeek((f * total).toLong())
                        }
                    }
                }
                .pointerInput(total) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            if (widthPx > 0f) dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            val f = dragFraction
                            if (f != null) onSeek((f * total).toLong())
                            dragFraction = null
                        },
                        onDragCancel = { dragFraction = null },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            val w = widthPx.coerceAtLeast(1f)
                            dragFraction = ((dragFraction ?: 0f) + amount / w).coerceIn(0f, 1f)
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // 轨道
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(shownBarHeight)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.24f))
            )
            // 已播放
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(0.001f))
                    .height(shownBarHeight)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = if (dragFraction != null) 1f else 0.86f))
            )
        }
        Row(Modifier.fillMaxWidth()) {
            Text(formatTime(shownPosition), color = Color.White.copy(alpha = 0.55f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            Text("-${formatTime(remaining)}", color = Color.White.copy(alpha = 0.55f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
        }
    }
}

// ───────────────────────── 控制按钮 ─────────────────────────

@Composable
private fun AppleControlIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    size: androidx.compose.ui.unit.Dp = 26.dp
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (active) Color(0xFFFA2D48) else Color.White.copy(alpha = 0.92f),
            modifier = Modifier.size(size)
        )
    }
}

@Composable
private fun ApplePlayPauseButton(isPlaying: Boolean, loading: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        targetValue = if (loading) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "play_scale"
    )
    Box(
        modifier = Modifier
            .size(68.dp)
            .scale(scale)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(26.dp), color = Color(0xFF0A0A0C), strokeWidth = 2.4.dp)
        } else {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(120))) togetherWith
                        (scaleOut(tween(120)) + fadeOut(tween(120)))
                },
                label = "play_pause"
            ) { playing ->
                Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "暂停" else "播放",
                    tint = Color(0xFF0A0A0C),
                    modifier = Modifier.size(36.dp)
                )
            }
        }
    }
}

@Composable
private fun AppleUtilityButton(
    icon: ImageVector,
    description: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (active) Color(0xFFFA2D48) else Color.White.copy(alpha = 0.86f),
            modifier = Modifier.size(22.dp)
        )
    }
}

// ───────────────────────── 歌词 ─────────────────────────

@Composable
private fun AppleLyrics(
    lines: List<LrcLine>,
    loading: Boolean,
    positionMs: Long,
    onSeek: (Long) -> Unit,
    onClose: () -> Unit
) {
    if (lines.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (loading) "歌词加载中…" else "暂无歌词",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium
            )
        }
        return
    }
    val listState = rememberLazyListState()
    val currentIndex by remember(lines, positionMs) {
        derivedStateOf {
            var idx = 0
            for (i in lines.indices) {
                if (lines[i].timeMs <= positionMs + 120L) idx = i else break
            }
            idx
        }
    }
    LaunchedEffect(currentIndex, lines.size) {
        val target = (currentIndex - 2).coerceIn(0, (lines.size - 1).coerceAtLeast(0))
        listState.animateScrollToItem(target)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .clickable(enabled = false, onClick = {}),
        contentPadding = PaddingValues(start = 26.dp, end = 26.dp, top = 40.dp, bottom = 90.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        itemsIndexed(lines) { index, line ->
            val distance = kotlin.math.abs(index - currentIndex)
            val active = index == currentIndex
            val alpha by animateFloatAsState(
                targetValue = when {
                    active -> 1f
                    distance == 1 -> 0.62f
                    distance == 2 -> 0.36f
                    else -> 0.22f
                },
                animationSpec = tween(260),
                label = "lyric_alpha"
            )
            val scale by animateFloatAsState(
                targetValue = when {
                    active -> 1.06f
                    distance == 1 -> 0.97f
                    else -> 0.93f
                },
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                label = "lyric_scale"
            )
            // Apple Music 式递进高斯模糊：当前句锐利，越远越虚
            val blurRadius by animateFloatAsState(
                targetValue = when {
                    active -> 0f
                    distance == 1 -> 1.2f
                    distance == 2 -> 2.6f
                    distance == 3 -> 4.2f
                    else -> 5.8f
                },
                animationSpec = tween(320),
                label = "lyric_blur"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                        scaleX = scale
                        scaleY = scale
                    }
                    .then(
                        if (blurRadius > 0.05f) {
                            Modifier.blur(blurRadius.dp, BlurredEdgeTreatment.Unbounded)
                        } else Modifier
                    )
                    .clickable { onSeek(line.timeMs) }
            ) {
                Text(
                    line.text,
                    color = Color.White.copy(alpha = alpha),
                    fontSize = if (active) 31.sp else 26.sp,
                    fontWeight = if (active) FontWeight.Black else if (distance == 1) FontWeight.ExtraBold else FontWeight.Bold,
                    lineHeight = if (active) 40.sp else 34.sp,
                    letterSpacing = if (active) (-0.5).sp else (-0.3).sp,
                    style = TextStyle(
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = if (active) 0.55f else 0.32f),
                            offset = Offset(0f, if (active) 4f else 2f),
                            blurRadius = if (active) 20f else 10f
                        )
                    )
                )
                if (line.translation.isNotBlank() && active) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        line.translation,
                        color = Color.White.copy(alpha = 0.76f),
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 23.sp,
                        style = TextStyle(
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.45f),
                                offset = Offset(0f, 2f),
                                blurRadius = 10f
                            )
                        )
                    )
                }
            }
        }
    }
}
