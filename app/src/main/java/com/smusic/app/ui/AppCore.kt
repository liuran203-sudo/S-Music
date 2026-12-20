package com.smusic.app.ui

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.smusic.app.data.Playlist
import com.smusic.app.data.Quality
import com.smusic.app.data.Song
import com.smusic.app.player.PlayerUiState

const val APP_VERSION = "v3.9-beta"
const val LOCAL_SOURCE = "local"

enum class MainTab(val key: String, val label: String, val subtitle: String, val icon: ImageVector) {
    DISCOVER("discover", "推荐", "为你推荐好音乐", Icons.Rounded.Explore),
    LIBRARY("library", "资料库", "收藏、最近与歌单", Icons.Rounded.LibraryMusic),
    LOCAL("local", "本地", "设备里的音乐文件", Icons.Rounded.FolderOpen),
    MINE("mine", "我的", "设置、音源与关于", Icons.Rounded.Person);

    companion object {
        fun fromKey(key: String): MainTab = when (key) {
            "search" -> DISCOVER
            "sources", "settings" -> MINE
            else -> entries.firstOrNull { it.key == key } ?: DISCOVER
        }
    }
}

val searchHotWords = listOf("周杰伦", "林俊杰", "邓紫棋", "陈奕迅", "薛之谦", "五月天", "毛不易", "孙燕姿", "王菲", "许嵩")

data class OnlineSource(val name: String, val desc: String, val url: String, val tag: String)

val onlineSources = listOf(
    OnlineSource(
        "fish_music（内置同款）",
        "大鱼吃小鱼维护的四平台音源，实测 QQ / 网易 / 酷我 均能返回完整音轨",
        "https://gh-proxy.org/raw.githubusercontent.com/pdone/lx-music-source/main/fish/latest.js",
        "推荐"
    ),
    OnlineSource(
        "轻量音源（四平台多源并行）",
        "QQ / 网易 / 酷狗 / 酷我 多线路并发取链，带音频头校验与缓存，MIT 开源",
        "https://gh-proxy.org/raw.githubusercontent.com/pdone/lx-music-source/main/qingliang/latest.js",
        "轻量"
    ),
    OnlineSource(
        "Huibq_lxmusic源",
        "Huibq 维护的经典落雪音源，稳定简洁",
        "https://gh-proxy.org/raw.githubusercontent.com/pdone/lx-music-source/main/huibq/latest.js",
        "经典"
    ),
    OnlineSource(
        "星海音乐源",
        "万去了了 / 科学大魔王 维护的多平台音乐源",
        "https://gh-proxy.org/raw.githubusercontent.com/pdone/lx-music-source/main/xinghai/latest.js",
        "社区"
    ),
    OnlineSource(
        "聚合 API 接口",
        "lerd 维护的轻量聚合解析接口",
        "https://gh-proxy.org/raw.githubusercontent.com/pdone/lx-music-source/main/juhe/latest.js",
        "轻量"
    )
)

/** 通过 MediaStore 扫描设备上的音频文件（耗时操作，需在 IO 线程调用）。 */
fun scanLocalSongs(context: Context): List<Song> {
    val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
    } else {
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    }
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.DURATION
    )
    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 15000"
    val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
    val out = ArrayList<Song>()
    context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
        val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
        val durationCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        while (c.moveToNext()) {
            val id = c.getLong(idCol)
            val durationMs = c.getLong(durationCol)
            val albumId = c.getLong(albumIdCol)
            val title = c.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "未知歌曲"
            val artist = c.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "未知歌手"
            val album = c.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: ""
            val contentUri = ContentUris.withAppendedId(collection, id)
            val artUri = if (albumId > 0L) {
                ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId).toString()
            } else ""
            val seconds = (durationMs / 1000L).toInt()
            out.add(
                Song(
                    source = LOCAL_SOURCE,
                    songmid = contentUri.toString(),
                    name = title,
                    singer = artist,
                    albumName = album,
                    albumId = albumId.toString(),
                    durationSec = seconds,
                    interval = "%02d:%02d".format(seconds / 60, seconds % 60),
                    img = artUri
                )
            )
        }
    }
    return out
}

fun formatTime(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val m = total / 60L
    val s = total % 60L
    return "%d:%02d".format(m, s)
}

fun qualityShortLabel(key: String): String = Quality.of(key)?.let {
    when (it) {
        Quality.Q128 -> "标准"
        Quality.Q320 -> "高品质"
        Quality.FLAC -> "无损"
        Quality.FLAC24 -> "Hi-Res"
    }
} ?: key

// ───────────────────────── 通用外观件 ─────────────────────────

/**
 * 柔和的氛围背景：纯色底 + 多枚高饱和光晕，给玻璃材质提供可折射/可模糊的内容。
 * [backdrop] 不为空且开启液态玻璃时，仅把这一层（不含 UI）录制为玻璃采样源，
 * 并提高光晕饱和度与密度，让折射、色散与模糊清晰可见。
 */
@Composable
fun AmbientBackground(
    modifier: Modifier = Modifier,
    backdrop: GlassBackdropState? = null,
    content: @Composable () -> Unit
) {
    val p = CurrentPalette
    val light = p.isLight
    val glass = backdrop != null && IsGlassEnabled
    Box(modifier.fillMaxSize().background(p.ink)) {
        Box(
            Modifier
                .matchParentSize()
                .then(if (glass) Modifier.liquidBackdropSource(backdrop!!) else Modifier)
                .drawBehind {
                    drawRect(p.ink)
                    val w = size.width
                    val h = size.height
                    fun blob(color: Color, cx: Float, cy: Float, radius: Float, alpha: Float) {
                        drawRect(
                            Brush.radialGradient(
                                listOf(color.copy(alpha = alpha.coerceIn(0f, 1f)), Color.Transparent),
                                center = Offset(w * cx, h * cy),
                                radius = w * radius
                            )
                        )
                    }
                    if (!glass) {
                        blob(p.accent, 0.12f, 0.02f, 1.0f, if (light) 0.14f else 0.20f)
                        blob(p.mint, 0.98f, 0.46f, 0.85f, if (light) 0.10f else 0.09f)
                        blob(p.accent2, 0.45f, 1.0f, 0.95f, if (light) 0.08f else 0.11f)
                    } else {
                        val k = if (light) 1f else 1.08f
                        blob(p.accent, 0.10f, 0.00f, 0.86f, 0.52f * k)
                        blob(p.amber, 0.92f, 0.08f, 0.46f, 0.24f * k)
                        blob(p.mint, 1.02f, 0.44f, 0.74f, 0.38f * k)
                        blob(p.accent2, 0.38f, 1.02f, 0.88f, 0.40f * k)
                        blob(p.accent, 0.02f, 0.74f, 0.56f, 0.30f * k)
                    }
                }
        )
        content()
    }
}

/**
 * 通用卡片表面：开启液态玻璃时走 [liquidGlassSurface]，否则为纯色卡片。
 */
@Composable
fun Modifier.surfaceCard(
    shape: Shape = RoundedCornerShape(FlavorCardRadius),
    elevation: Dp = 0.dp,
    alpha: Float = 1f
): Modifier {
    if (IsGlassEnabled && LocalGlassBackdrop.current != null) {
        return this.liquidGlassSurface(shape, alpha = alpha, elevation = elevation)
    }
    val p = CurrentPalette
    return this
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(
                    elevation, shape, clip = false,
                    ambientColor = Color.Black.copy(alpha = if (p.isLight) 0.10f else 0.34f),
                    spotColor = Color.Black.copy(alpha = if (p.isLight) 0.08f else 0.30f)
                )
            } else Modifier
        )
        .clip(shape)
        .background(if (p.glass) p.surface1.copy(alpha = 0.72f * alpha) else p.surface1, shape)
        .then(
            if (p.glass) Modifier.border(1.dp, Color.White.copy(alpha = if (p.isLight) 0.5f else 0.12f), shape)
            else Modifier
        )
}

@Composable
fun LogoMark(size: Dp = 40.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.30f))
            .background(Brush.linearGradient(listOf(Coral, CoralGradient.last()))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "S",
            color = OnAccent,
            fontWeight = FontWeight.Black,
            fontSize = (size.value * 0.52f).sp
        )
    }
}

@Composable
fun PlatformBadge(sourceKey: String, modifier: Modifier = Modifier) {
    val platform = com.smusic.app.data.Platform.of(sourceKey)
    val isLocal = sourceKey == LOCAL_SOURCE
    val color = when {
        isLocal -> Mint
        platform != null -> Color(platform.colorArgb)
        else -> TextSecondary
    }
    val label = when {
        isLocal -> "本地"
        platform != null -> platform.shortLabel
        else -> sourceKey.uppercase()
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(text = label, color = color, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 12.sp)
    }
}

@Composable
fun QualityBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Amber.copy(alpha = 0.14f))
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(text = text, color = Amber, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 12.sp)
    }
}

@Composable
fun CoverArt(song: Song?, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(12.dp)) {
    val fallback = Brush.linearGradient(listOf(Surface3, Surface2))
    val imgUrl = song?.img.orEmpty()
    Box(
        modifier = modifier.clip(shape).background(fallback),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.fillMaxWidth(0.36f)
        )
        if (imgUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(imgUrl).crossfade(true).build(),
                contentDescription = song?.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

/** 通用迷你播放条（三套界面共用），玻璃开关开启时自动变为玻璃胶囊。 */
@Composable
fun MiniPlayerBar(
    state: PlayerUiState,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val song = state.currentSong ?: return
    val shape = RoundedCornerShape(24.dp)
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(66.dp)
            .surfaceCard(shape, elevation = 10.dp)
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(start = 9.dp, end = 6.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArt(song = song, modifier = Modifier.size(46.dp), shape = RoundedCornerShape(13.dp))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.name,
                    color = TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    song.singer,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onToggle),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                    tint = TextPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onNext),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = TextPrimary, modifier = Modifier.size(24.dp))
            }
        }
        // 底部播放进度条（参考 olbyine MiniPlayerSurface 的 2dp 进度线）
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 20.dp, end = 20.dp, bottom = 5.dp)
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(RoundedCornerShape(50))
                .background(if (IsLightTheme) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.10f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(2.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Coral, CoralGradient.last())))
            )
        }
    }
}

@Composable
fun SheetActionRow(
    icon: ImageVector,
    title: String,
    tint: Color = TextPrimary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, color = tint, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongMenuSheet(
    song: Song,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Surface1,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(Modifier.padding(bottom = 22.dp)) {
            Row(
                modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 2.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArt(song = song, modifier = Modifier.size(46.dp), shape = RoundedCornerShape(11.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.name, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    Text(song.singer, color = TextSecondary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Box(Modifier.padding(horizontal = 22.dp, vertical = 4.dp).fillMaxWidth().height(1.dp).background(Divider.copy(alpha = 0.7f)))
            SheetActionRow(Icons.Rounded.PlayArrow, "播放") { onPlay() }
            SheetActionRow(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (isFavorite) "取消收藏" else "收藏",
                tint = if (isFavorite) Coral else TextPrimary
            ) { onToggleFavorite() }
            SheetActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "添加到歌单") { onAddToPlaylist() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    song: Song,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onAdd: (Playlist) -> Unit,
    onCreateAndAdd: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Surface1,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, bottom = 24.dp)) {
            Text("添加到歌单", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(song.name, color = TextSecondary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))
            if (creating) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text("歌单名称") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "取消",
                        color = TextSecondary,
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { creating = false }.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                    Text(
                        "创建并添加",
                        color = OnAccent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Coral)
                            .clickable(enabled = name.isNotBlank()) {
                                val n = name.trim()
                                if (n.isNotEmpty()) onCreateAndAdd(n)
                            }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            } else {
                LazyColumn(Modifier.heightIn(max = 300.dp)) {
                    items(playlists, key = { it.id }) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAdd(playlist) }
                                .padding(vertical = 11.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(playlist.name, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                Text("${playlist.songs.size} 首", color = TextMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                SheetActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "新建歌单") { creating = true }
            }
        }
    }
}

/** 统一风格的小标签（用于平台 / 音质 / 状态）。 */
@Composable
fun SoftChip(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 7.dp, vertical = 2.5.dp)
    ) {
        Text(text, color = color, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
    }
}
