package com.smusic.app.ui

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smusic.app.AppViewModel
import com.smusic.app.data.Song
import com.smusic.app.data.formatPlayTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val LOCAL_SOURCE = "local"

/** 本地音乐：扫描设备音频文件（MediaStore），支持搜索过滤、全部播放与重新扫描。 */
@Composable
fun LocalScreen(
    viewModel: AppViewModel,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit
) {
    val context = LocalContext.current
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val glass = CurrentPalette.glass
    val fg = if (glass) Color.White else TextPrimary
    val fg2 = if (glass) Color.White.copy(alpha = 0.68f) else TextSecondary
    val fg3 = if (glass) Color.White.copy(alpha = 0.48f) else TextMuted
    val accent = if (glass) Color(0xFF9CC2FF) else Coral

    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED)
    }
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        asked = true
    }
    LaunchedEffect(Unit) {
        if (!granted && !asked) {
            asked = true
            launcher.launch(permission)
        }
    }

    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var scanned by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(granted, reloadKey) {
        if (!granted) return@LaunchedEffect
        loading = true
        val result = withContext(Dispatchers.IO) {
            runCatching { scanLocalSongs(context) }.getOrElse { emptyList() }
        }
        songs = result
        loading = false
        scanned = true
    }

    val filtered = remember(songs, query) {
        val q = query.trim()
        if (q.isEmpty()) songs
        else songs.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.singer.contains(q, ignoreCase = true) ||
                it.albumName.contains(q, ignoreCase = true)
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (!granted) {
            EmptyState(
                icon = Icons.Rounded.FolderOpen,
                title = "需要读取音频权限",
                subtitle = "授权后即可扫描并播放本机存储中的音乐文件，扫描过程完全在本地完成",
                action = { PrimaryPillButton("授权访问", onClick = { launcher.launch(permission) }, icon = Icons.Rounded.FolderOpen) }
            )
            return@Column
        }

        // ── 顶部：搜索过滤 + 统计 ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .glassSurface(RoundedCornerShape(16.dp))
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = fg3, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it.take(40) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = TextStyle(color = fg, fontSize = 14.sp),
                    cursorBrush = SolidColor(accent),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text("在本地音乐中搜索", color = fg3, fontSize = 14.sp)
                            }
                            inner()
                        }
                    }
                )
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "清空", tint = fg3, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .then(if (glass) Modifier.glassSurface(CircleShape) else Modifier.background(Surface2))
                    .clickable(enabled = !loading) { reloadKey += 1 },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "重新扫描", tint = fg2, modifier = Modifier.size(20.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                when {
                    loading -> "正在扫描本机音乐…"
                    query.isNotBlank() -> "筛选出 ${filtered.size} 首 · 共 ${songs.size} 首"
                    else -> "共 ${songs.size} 首本地音乐"
                },
                color = fg2,
                style = MaterialTheme.typography.bodySmall
            )
            if (filtered.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onPlay(filtered, 0) }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("播放全部", color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(4.dp))

        Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                loading && songs.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("正在扫描本机音乐…", color = fg2, style = MaterialTheme.typography.bodySmall)
                    }
                }
                scanned && songs.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.LibraryMusic,
                    title = "还没有本地音乐",
                    subtitle = "把 MP3 / FLAC / M4A 等音频文件放进手机存储后，点击右上角重新扫描",
                    action = { GhostButton("重新扫描", onClick = { reloadKey += 1 }, icon = Icons.Rounded.Refresh) }
                )
                filtered.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.Search,
                    title = "没有匹配「${query.trim()}」的本地歌曲",
                    subtitle = "换个关键词试试",
                    action = { GhostButton("清空搜索", onClick = { query = "" }) }
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp)
                ) {
                    itemsIndexed(filtered, key = { _, song -> song.id }) { index, song ->
                        val current = playerState.currentSong?.id == song.id
                        SongRow(
                            song = song,
                            index = index + 1,
                            isCurrent = current,
                            isPlaying = playerState.isPlaying,
                            onClick = { onPlay(filtered, index) },
                            onMore = { onSongMore(song) }
                        )
                    }
                }
            }
        }
    }
}

/** 通过 MediaStore 扫描设备上的音频文件（耗时操作，需在 IO 线程调用）。 */
private fun scanLocalSongs(context: Context): List<Song> {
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
                    interval = formatPlayTime(seconds),
                    img = artUri
                )
            )
        }
    }
    return out
}
