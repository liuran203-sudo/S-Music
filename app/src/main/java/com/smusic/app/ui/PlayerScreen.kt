package com.smusic.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.smusic.app.AppViewModel
import com.smusic.app.LyricUiState
import com.smusic.app.data.LyricParser
import com.smusic.app.data.Platform
import com.smusic.app.data.Playlist
import com.smusic.app.data.Quality
import com.smusic.app.data.Song
import com.smusic.app.data.formatSeconds
import com.smusic.app.player.PlayerUiState
import kotlin.math.abs
import kotlin.math.min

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
    val song = state.currentSong
    val palette = CurrentPalette
    val glass = palette.glass
    val onBg = if (glass) Color.White else TextPrimary
    val onBgSecondary = if (glass) Color.White.copy(alpha = 0.74f) else TextSecondary
    val onBgMuted = if (glass) Color.White.copy(alpha = 0.52f) else TextMuted
    val activeAccent = if (glass) Color(0xFF9CC2FF) else Coral
    var showLyrics by rememberSaveable(song?.id) { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val isFavorite = song != null && favorites.any { it.id == song.id }
    val context = LocalContext.current

    // 播放页独立的玻璃背景采样：封面 + 光晕作为模糊源，控制坞与按钮实时采样
    val playerBackdrop = rememberGlassBackdropState(blurRadius = 36.dp)
    val density = LocalDensity.current
    val dismissPx = with(density) { 110.dp.toPx() }
    val switchPx = with(density) { 56.dp.toPx() }

    CompositionLocalProvider(LocalGlassBackdrop provides playerBackdrop) {
        Box(modifier = Modifier.fillMaxSize().background(if (glass) Color(0xFF05060A) else Ink)) {
            // 背景层（单独录制，避免控制坞被采样进模糊源）
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (glass) Modifier.liquidBackdropSource(playerBackdrop) else Modifier)
            ) {
                PlayerBackdrop(song = song, glass = glass)
            }

            if (song == null) {
                Column(
                    Modifier.fillMaxSize().statusBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("还没有正在播放的歌曲", color = onBgSecondary, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(12.dp))
                    GhostButton("返回", onClick = onBack, icon = Icons.Rounded.KeyboardArrowDown)
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    // ── 顶栏：收起 · 歌名/歌手 · 音质胶囊 ──
                    Row(
                        modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .then(
                                    if (glass) Modifier.liquidGlassSurface(CircleShape, tint = Color.White.copy(alpha = 0.06f), borderWidth = 1.dp)
                                    else Modifier.clip(CircleShape).background(Surface2)
                                )
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "收起播放页", tint = onBg, modifier = Modifier.size(25.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                song.name,
                                color = onBg,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                state.resolvedVia ?: song.singer,
                                color = onBgSecondary,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            Quality.of(state.quality)?.shortLabel ?: state.quality,
                            color = activeAccent,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .then(
                                    if (glass) Modifier.liquidGlassSurface(CircleShape, tint = Color.White.copy(alpha = 0.05f), borderWidth = 1.dp)
                                    else Modifier.clip(CircleShape).background(Coral.copy(alpha = 0.12f))
                                )
                                .clickable { showQualitySheet = true }
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        )
                    }

                    // ── 主视觉区：封面 ⇄ 歌词（左右滑动切换，封面页下滑收起） ──
                    var dragX by remember { mutableFloatStateOf(0f) }
                    var dragY by remember { mutableFloatStateOf(0f) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .pointerInput(song.id, showLyrics) {
                                detectDragGestures(
                                    onDragStart = {
                                        dragX = 0f
                                        dragY = 0f
                                    },
                                    onDragEnd = {
                                        when {
                                            !showLyrics && dragY > dismissPx && abs(dragY) > abs(dragX) -> onBack()
                                            dragX < -switchPx -> showLyrics = true
                                            dragX > switchPx -> showLyrics = false
                                        }
                                        dragX = 0f
                                        dragY = 0f
                                    },
                                    onDragCancel = {
                                        dragX = 0f
                                        dragY = 0f
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragX += amount.x
                                        dragY += amount.y
                                    }
                                )
                            }
                    ) {
                        Crossfade(targetState = showLyrics, animationSpec = tween(300), label = "art_lyrics") { lyrics ->
                            if (lyrics) {
                                LyricsStage(
                                    lyricState = lyricState,
                                    positionMs = state.positionMs,
                                    activeColor = if (glass) Color.White else Coral,
                                    idleColor = if (glass) Color.White.copy(alpha = 0.56f) else TextSecondary.copy(alpha = 0.62f),
                                    translationColor = if (glass) Color.White.copy(alpha = 0.70f) else TextMuted,
                                    scrimColor = if (glass) Color(0xFF05060A) else Ink,
                                    glass = glass,
                                    onSeek = { viewModel.seekTo(it) }
                                )
                            } else {
                                ArtworkStage(
                                    song = song,
                                    isPlaying = state.isPlaying && !state.isLoading,
                                    loading = state.isLoading,
                                    glass = glass,
                                    accent = activeAccent,
                                    hintColor = onBgMuted,
                                    titleColor = onBg,
                                    subtitleColor = onBgSecondary,
                                    onOpenLyrics = { showLyrics = true }
                                )
                            }
                        }
                    }

                    // ── 底部：液态玻璃 / 卡片式控制坞 ──
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 10.dp)
                            .then(
                                if (glass) {
                                    Modifier.liquidGlassSurface(
                                        RoundedCornerShape(36.dp),
                                        elevation = 26.dp,
                                        glow = Color(0xFF6EA8FF),
                                        borderWidth = 1.3.dp
                                    )
                                } else {
                                    Modifier.glassSurface(RoundedCornerShape(palette.cardRadius), elevation = 10.dp)
                                }
                            )
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        if (state.error != null && !state.isLoading) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Danger.copy(alpha = if (glass) 0.26f else 0.10f))
                                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    state.error,
                                    color = if (glass) Color(0xFFFFD0D2) else Danger,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "重试",
                                    color = activeAccent,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { viewModel.retryPlayback() }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }

                        ProgressSection(
                            state = state,
                            activeColor = activeAccent,
                            trackColor = if (glass) Color.White.copy(alpha = 0.16f) else Divider,
                            thumbColor = activeAccent,
                            timeColor = onBgMuted,
                            onSeek = { viewModel.seekTo(it) }
                        )
                        Spacer(Modifier.height(6.dp))

                        // 播放控制：循环 / 上一首 / 播放暂停 / 下一首 / 收藏
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val repeatOn = state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF
                            SmallControl(
                                icon = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                description = "循环模式",
                                tint = if (repeatOn) activeAccent else onBgMuted,
                                glass = glass,
                                onClick = { viewModel.cycleRepeat() }
                            )
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .clickable { viewModel.previous() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一首", tint = onBg, modifier = Modifier.size(36.dp))
                            }
                            PlayPauseButton(
                                isPlaying = state.isPlaying,
                                loading = state.isLoading,
                                glass = glass,
                                onClick = { viewModel.togglePlayPause() }
                            )
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .clickable { viewModel.next() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = onBg, modifier = Modifier.size(36.dp))
                            }
                            SmallControl(
                                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                description = if (isFavorite) "取消收藏" else "收藏",
                                tint = if (isFavorite) (if (glass) Color(0xFFFF8FA6) else Coral) else onBgMuted,
                                glass = glass,
                                onClick = { viewModel.toggleFavorite(song) }
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        // 功能胶囊：音质 / 线路 / 歌单
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            PlayerPill(
                                icon = Icons.Rounded.Tune,
                                text = Quality.of(state.quality)?.shortLabel ?: state.quality,
                                tint = onBgSecondary,
                                glass = glass,
                                onClick = { showQualitySheet = true }
                            )
                            PlayerPill(
                                icon = Icons.Rounded.GraphicEq,
                                text = state.resolvedVia ?: Platform.labelOf(song.source),
                                tint = onBgSecondary,
                                glass = glass,
                                onClick = {}
                            )
                            PlayerPill(
                                icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                text = "歌单",
                                tint = onBgSecondary,
                                glass = glass,
                                onClick = { onAddToPlaylist(song) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQualitySheet && song != null) {
        val supported = remember(engineState, song) { viewModel.qualitiesFor(song) }
        ModalBottomSheet(
            onDismissRequest = { showQualitySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Surface1,
            contentColor = TextPrimary,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            dragHandle = { BottomSheetDefaults.DragHandle(color = Divider, width = 38.dp, height = 4.dp) }
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 26.dp)) {
                Text("选择音质", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    "该歌曲支持以下音质（直连解析与音源脚本共同提供）",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(14.dp))
                Quality.order.forEach { q ->
                    val ok = q in supported
                    val selected = state.quality == q.key
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = ok) {
                                showQualitySheet = false
                                viewModel.setQuality(q)
                            }
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                q.label,
                                color = when {
                                    !ok -> TextMuted
                                    selected -> Coral
                                    else -> TextPrimary
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                qualityDescription(q),
                                color = if (ok) TextSecondary else TextMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        when {
                            selected -> Icon(Icons.Rounded.GraphicEq, contentDescription = "当前音质", tint = Coral, modifier = Modifier.size(18.dp))
                            !ok -> Text("不可用", color = TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "若平台未提供所选音质，会自动降级到其支持的其他音质。",
                    color = TextMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

/**
 * 播放页背景：
 * - 液态玻璃：高斯模糊封面 + 缓慢流动的彩色光晕 + 顶部/底部渐进压暗；
 * - 其他风格：主题柔和渐变 + 两团主题色光晕。
 */
@Composable
private fun PlayerBackdrop(song: Song?, glass: Boolean) {
    val palette = CurrentPalette
    val context = LocalContext.current
    if (glass) {
        if (!song?.img.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(song?.img).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.22f
                        scaleY = 1.22f
                    }
                    .blur(64.dp)
                    .graphicsLayer { alpha = 0.82f }
            )
        }
        val transition = rememberInfiniteTransition(label = "glass_glow")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
            label = "glow_phase"
        )
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        Brush.linearGradient(
                            listOf(Color(0xFF070A14).copy(alpha = 0.46f), Color(0xFF05060A).copy(alpha = 0.60f)),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                    )
                    // 缓慢呼吸的蓝 / 粉 / 青光晕
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF4B7BFF).copy(alpha = 0.42f), Color.Transparent),
                            center = Offset(size.width * (0.16f + 0.10f * phase), size.height * (0.10f + 0.06f * phase)),
                            radius = size.width * 0.98f
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFFFF5C8A).copy(alpha = 0.28f), Color.Transparent),
                            center = Offset(size.width * (0.88f - 0.10f * phase), size.height * (0.72f + 0.06f * phase)),
                            radius = size.width * 0.88f
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF22D3C5).copy(alpha = 0.24f), Color.Transparent),
                            center = Offset(size.width * 0.20f, size.height * (0.90f - 0.08f * phase)),
                            radius = size.width * 0.74f
                        )
                    )
                }
        )
        // 顶部渐进压暗 + 底部压暗（提升文字可读性，同时保留玻璃后的色彩）
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.44f),
                        0.18f to Color.Transparent,
                        0.68f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.50f)
                    )
                )
        )
    } else {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        Brush.verticalGradient(
                            listOf(palette.ink, palette.inkSoft, palette.surface1)
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(palette.accent.copy(alpha = if (palette.isLight) 0.16f else 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.88f, size.height * 0.04f),
                            radius = size.width * 1.0f
                        )
                    )
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(palette.accent2.copy(alpha = if (palette.isLight) 0.12f else 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.08f, size.height * 0.86f),
                            radius = size.width * 0.9f
                        )
                    )
                }
        )
    }
}

private fun qualityDescription(q: Quality): String = when (q) {
    Quality.Q128 -> "标准音质，节省流量、加载更快"
    Quality.Q320 -> "高品质 MP3，多数设备的最佳平衡"
    Quality.FLAC -> "无损压缩，保留更多声音细节"
    Quality.FLAC24 -> "高解析度音频，需要平台与设备共同支持"
}

@Composable
private fun PlayPauseButton(
    isPlaying: Boolean,
    loading: Boolean,
    glass: Boolean,
    onClick: () -> Unit
) {
    val shape = CircleShape
    val gradient = if (glass) {
        Brush.linearGradient(listOf(Color(0xFF7CB2FF), Color(0xFF9B7BFF)))
    } else {
        Brush.linearGradient(CoralGradient)
    }
    val glowColor = if (glass) Color(0xFF6EA8FF) else Coral
    Box(
        modifier = Modifier
            .size(72.dp)
            .shadow(16.dp, shape, clip = false, ambientColor = glowColor.copy(alpha = 0.52f), spotColor = glowColor.copy(alpha = 0.44f))
            .clip(shape)
            .background(gradient)
            .border(1.2.dp, Color.White.copy(alpha = if (glass) 0.46f else 0.24f), shape)
            .clickable(enabled = !loading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        // 顶部高光，让播放键像一颗玻璃珠
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (glass) 0.36f else 0.26f),
                        0.48f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.12f)
                    )
                )
        )
        if (loading) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
        } else {
            Icon(
                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "暂停" else "播放",
                tint = if (glass) Color.White else OnAccent,
                modifier = Modifier.size(38.dp)
            )
        }
    }
}

@Composable
private fun SmallControl(
    icon: ImageVector,
    description: String,
    tint: Color,
    glass: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .then(
                if (glass) Modifier.liquidGlassSurface(CircleShape, tint = Color.White.copy(alpha = 0.05f), borderWidth = 1.dp)
                else Modifier.clip(CircleShape).background(Surface2.copy(alpha = 0.7f))
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun PlayerPill(
    icon: ImageVector,
    text: String,
    tint: Color,
    glass: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .then(
                if (glass) Modifier.liquidGlassSurface(CircleShape, tint = Color.White.copy(alpha = 0.05f), borderWidth = 1.dp)
                else Modifier.clip(CircleShape).background(Surface2.copy(alpha = 0.8f))
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text,
            color = tint,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 现代胶囊进度条：5dp 圆角轨道 + 渐变已播放段 + 发光圆点，支持点击与拖动跳转。 */
@Composable
private fun ProgressSection(
    state: PlayerUiState,
    activeColor: Color,
    trackColor: Color,
    thumbColor: Color,
    timeColor: Color,
    onSeek: (Long) -> Unit
) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val duration = state.durationMs.coerceAtLeast(1L)
    val enabled = !state.isLoading && state.error == null
    val baseFraction = (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    val fraction = (dragFraction ?: baseFraction).coerceIn(0f, 1f)
    val shownMs = (fraction * duration).toLong()
    val thumbRadius by animateDpAsState(
        targetValue = if (dragFraction != null) 7.5.dp else 5.dp,
        animationSpec = tween(140),
        label = "thumb_radius"
    )

    Column(Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(enabled, duration) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val f = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeek((f * duration).toLong())
                    }
                }
                .pointerInput(enabled, duration) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            dragFraction?.let { f -> onSeek((f * duration).toLong()) }
                            dragFraction = null
                        },
                        onDragCancel = { dragFraction = null },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            val cur = dragFraction ?: baseFraction
                            dragFraction = (cur + amount / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        }
                    )
                }
        ) {
            val cy = size.height / 2f
            val trackH = 5.dp.toPx()
            val corner = CornerRadius(trackH / 2f, trackH / 2f)
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = corner
            )
            val w = size.width * fraction
            if (w > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(activeColor.copy(alpha = 0.80f), activeColor, Color.White.copy(alpha = 0.92f)),
                        startX = 0f,
                        endX = size.width.coerceAtLeast(1f)
                    ),
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(w, trackH),
                    cornerRadius = corner
                )
            }
            val cx = w.coerceIn(0f, size.width)
            // 光晕
            drawCircle(
                color = thumbColor.copy(alpha = 0.32f),
                radius = thumbRadius.toPx() * 2.4f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius.toPx(),
                center = Offset(cx, cy)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(formatSeconds(shownMs / 1000L), color = timeColor, style = MaterialTheme.typography.labelSmall)
            Text(formatSeconds(state.durationMs / 1000L), color = timeColor, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/** 封面舞台：大圆角封面 + 玻璃高光反射 + 双层投影；下方大字歌名与歌手；轻点封面进入歌词。 */
@Composable
private fun ArtworkStage(
    song: Song,
    isPlaying: Boolean,
    loading: Boolean,
    glass: Boolean,
    accent: Color,
    hintColor: Color,
    titleColor: Color,
    subtitleColor: Color,
    onOpenLyrics: () -> Unit
) {
    val palette = CurrentPalette
    val shape = when (palette.playerStyle) {
        PlayerStyle.GLASS -> RoundedCornerShape(34.dp)
        PlayerStyle.CARD -> RoundedCornerShape(26.dp)
        PlayerStyle.CIRCLE -> CircleShape
    }
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.94f,
        animationSpec = tween(340),
        label = "cover_scale"
    )
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val side = min(maxWidth.value * 0.78f, maxHeight.value * 0.68f).dp
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(side)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .then(
                        if (glass) {
                            Modifier
                                .shadow(38.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.66f), spotColor = Color.Black.copy(alpha = 0.66f))
                                .shadow(18.dp, shape, clip = false, ambientColor = Color(0xFF6EA8FF).copy(alpha = 0.34f), spotColor = Color(0xFF9B7BFF).copy(alpha = 0.34f))
                        } else {
                            Modifier.shadow(20.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.22f), spotColor = Color.Black.copy(alpha = 0.22f))
                        }
                    )
                    .clip(shape)
                    .border(1.2.dp, Color.White.copy(alpha = if (glass) 0.36f else 0.16f), shape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenLyrics
                    )
            ) {
                CoverArt(song, Modifier.fillMaxSize(), shape)
                // 玻璃高光：左上→右下柔和反射
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = if (glass) 0.26f else 0.14f),
                                    Color.White.copy(alpha = 0.04f),
                                    Color.Transparent,
                                    Color.Transparent
                                ),
                                start = Offset(0f, 0f),
                                end = Offset(1000f, 1000f)
                            )
                        )
                )
                // 顶部细高光边
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = if (glass) 0.55f else 0.30f), Color.Transparent)
                            )
                        )
                )
                if (loading) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.32f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                    }
                }
            }
            Spacer(Modifier.height(26.dp))
            Text(
                song.name,
                color = titleColor,
                fontSize = 23.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                listOf(song.singer, song.albumName).filter { it.isNotBlank() }.joinToString(" · "),
                color = subtitleColor,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(CircleShape)
                    .then(
                        if (glass) Modifier.liquidGlassSurface(CircleShape, tint = Color.White.copy(alpha = 0.04f), borderWidth = 1.dp)
                        else Modifier.clip(CircleShape).background(Surface2.copy(alpha = 0.8f))
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenLyrics
                    )
                    .padding(horizontal = 13.dp, vertical = 7.dp)
            ) {
                Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = hintColor, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(6.dp))
                Text("轻点封面或左右滑动查看歌词", color = hintColor, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/**
 * Apple Music 风格歌词舞台：
 * 左对齐大号粗体，当前句纯白加粗并带柔光；非当前句按距离递进模糊、缩小、淡出；
 * 当前句保持在屏幕偏上位置并自动居中滚动，点击任意一句跳转播放。
 */
@Composable
private fun LyricsStage(
    lyricState: LyricUiState,
    positionMs: Long,
    activeColor: Color,
    idleColor: Color,
    translationColor: Color,
    scrimColor: Color,
    glass: Boolean,
    onSeek: (Long) -> Unit
) {
    val lines = remember(lyricState.info) { LyricParser.parse(lyricState.info) }
    val currentIndex = remember(lines, positionMs) {
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs + 120L) idx = i else break
        }
        idx
    }
    val listState = rememberLazyListState()
    var userScrollAt by remember { mutableLongStateOf(0L) }
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) userScrollAt = System.currentTimeMillis()
    }
    LaunchedEffect(currentIndex, lines.size, lyricState.loading) {
        if (lines.isEmpty() || lyricState.loading) return@LaunchedEffect
        if (listState.isScrollInProgress) return@LaunchedEffect
        if (System.currentTimeMillis() - userScrollAt < 500L) return@LaunchedEffect
        val target = currentIndex.coerceIn(0, lines.lastIndex)
        runCatching { listState.animateScrollToItem(target) }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        when {
            lyricState.loading -> Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = activeColor, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                Spacer(Modifier.height(10.dp))
                Text("正在加载歌词…", color = idleColor, style = MaterialTheme.typography.bodySmall)
            }
            lines.isEmpty() -> Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = idleColor, modifier = Modifier.size(38.dp))
                Spacer(Modifier.height(12.dp))
                Text("暂无歌词", color = activeColor, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(5.dp))
                Text("纯音乐，请静静聆听 · 右滑返回封面", color = idleColor, style = MaterialTheme.typography.bodySmall)
            }
            else -> {
                val topPad = maxHeight * 0.34f
                val bottomPad = maxHeight * 0.50f
                Box(Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = topPad, bottom = bottomPad, start = 28.dp, end = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(lines, key = { index, line -> "${index}_${line.timeMs}" }) { index, line ->
                            val active = index == currentIndex
                            val distance = abs(index - currentIndex)
                            val alpha by animateFloatAsState(
                                targetValue = when {
                                    active -> 1f
                                    distance == 1 -> 0.54f
                                    distance == 2 -> 0.32f
                                    else -> 0.17f
                                },
                                animationSpec = tween(380),
                                label = "lyric_alpha"
                            )
                            val scale by animateFloatAsState(
                                targetValue = when {
                                    active -> 1f
                                    distance == 1 -> 0.95f
                                    else -> 0.90f
                                },
                                animationSpec = tween(380),
                                label = "lyric_scale"
                            )
                            // Apple Music 风：非当前句按距离递进模糊，当前句清晰加粗并带柔光
                            val blurDp by animateDpAsState(
                                targetValue = when {
                                    active -> 0.dp
                                    distance == 1 -> 1.4.dp
                                    distance == 2 -> 3.4.dp
                                    distance == 3 -> 5.6.dp
                                    else -> 7.5.dp
                                },
                                animationSpec = tween(420),
                                label = "lyric_blur"
                            )
                            val lineBlur = if (active || blurDp <= 0.dp) Modifier else Modifier.blur(blurDp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        this.alpha = alpha
                                        scaleX = scale
                                        scaleY = scale
                                        transformOrigin = TransformOrigin(0f, 0.5f)
                                    }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { onSeek(line.timeMs) }
                                    .padding(vertical = if (active) 13.dp else 8.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(
                                    text = line.text.ifBlank { "♪" },
                                    color = if (active) activeColor else idleColor,
                                    fontSize = if (active) (if (glass) 30.sp else 27.sp) else (if (glass) 27.sp else 24.sp),
                                    lineHeight = if (active) 39.sp else 35.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold,
                                    letterSpacing = (-0.6).sp,
                                    textAlign = TextAlign.Start,
                                    style = TextStyle(
                                        shadow = if (active) {
                                            Shadow(
                                                color = activeColor.copy(alpha = if (glass) 0.42f else 0.40f),
                                                offset = Offset.Zero,
                                                blurRadius = 26f
                                            )
                                        } else null
                                    ),
                                    modifier = lineBlur
                                )
                                if (line.translation.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = line.translation,
                                        color = translationColor,
                                        fontSize = if (active) 15.5.sp else 14.sp,
                                        lineHeight = 21.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        textAlign = TextAlign.Start,
                                        modifier = lineBlur
                                    )
                                }
                            }
                        }
                    }
                    // 顶部与底部的柔和渐隐，避免歌词生硬截断
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to scrimColor.copy(alpha = if (glass) 0.88f else 0.88f),
                                    0.15f to Color.Transparent,
                                    0.80f to Color.Transparent,
                                    1f to scrimColor.copy(alpha = if (glass) 0.92f else 0.90f)
                                )
                            )
                    )
                }
            }
        }
    }
}
