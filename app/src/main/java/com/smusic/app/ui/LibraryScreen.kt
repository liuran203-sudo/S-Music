package com.smusic.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smusic.app.AppViewModel
import com.smusic.app.data.Playlist
import com.smusic.app.data.Song

@Composable
fun LibraryScreen(
    viewModel: AppViewModel,
    tab: Int,
    onTabChange: (Int) -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPlaylist: (String) -> Unit
) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        val tabLabels = listOf("收藏 ${favorites.size}", "最近 ${history.size}", "歌单 ${playlists.size}")
        if (UsesLibraryChrome) {
            // 真实的 Miuix / COUI TabRow
            PlatformTabRow(
                tabs = tabLabels,
                selectedIndex = tab,
                onTabSelected = onTabChange,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            SegmentedTabs(
                labels = tabLabels,
                selected = tab,
                onSelect = onTabChange,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (tab) {
                0 -> FavoritesTab(favorites, playerState, onPlay, onSongMore, onOpenSearch)
                1 -> HistoryTab(history, playerState, onPlay, onSongMore, onOpenSearch, onClear = { viewModel.clearHistory() })
                else -> PlaylistsTab(
                    playlists = playlists,
                    onOpenPlaylist = onOpenPlaylist,
                    onCreate = {
                        newPlaylistName = ""
                        showCreateDialog = true
                    }
                )
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = Surface1,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("新建歌单", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { if (it.length <= 24) newPlaylistName = it },
                    singleLine = true,
                    placeholder = { Text("给歌单起个名字", color = TextMuted) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Coral,
                        unfocusedBorderColor = Divider,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = Coral,
                        focusedContainerColor = Surface2,
                        unfocusedContainerColor = Surface2
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createPlaylist(newPlaylistName)
                        showCreateDialog = false
                    },
                    enabled = newPlaylistName.isNotBlank()
                ) {
                    Text("创建", color = if (newPlaylistName.isNotBlank()) Coral else TextMuted, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SegmentedTabs(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = CurrentPalette.glass
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (glass) Modifier.glassSurface(RoundedCornerShape(20.dp))
                else Modifier.clip(RoundedCornerShape(20.dp)).background(Surface2)
            )
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { index, label ->
            val active = index == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .then(
                        when {
                            !active -> Modifier
                            glass -> Modifier.background(Color.White.copy(alpha = 0.18f))
                            else -> Modifier
                                .shadow(3.dp, RoundedCornerShape(16.dp), clip = false, ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.10f))
                                .background(Surface1)
                        }
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = when {
                        glass -> if (active) Color.White else Color.White.copy(alpha = 0.62f)
                        active -> TextPrimary
                        else -> TextSecondary
                    },
                    fontSize = 13.5.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ListActionBar(
    left: @Composable () -> Unit,
    right: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        left()
        right()
    }
}

@Composable
private fun FavoritesTab(
    songs: List<Song>,
    playerState: com.smusic.app.player.PlayerUiState,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenSearch: () -> Unit
) {
    if (songs.isEmpty()) {
        EmptyState(
            icon = Icons.Rounded.FavoriteBorder,
            title = "还没有收藏歌曲",
            subtitle = "在歌曲菜单或播放页点亮红心，喜欢的声音都会留在这里",
            action = { PrimaryPillButton("去搜索好音乐", onClick = onOpenSearch, icon = Icons.Rounded.Search) }
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 16.dp)
    ) {
        item(key = "actions") {
            ListActionBar(
                left = { PrimaryPillButton("播放全部", onClick = { onPlay(songs, 0) }, icon = Icons.Rounded.PlayArrow) },
                right = { Text("共 ${songs.size} 首", color = if (CurrentPalette.glass) Color.White.copy(alpha = 0.62f) else TextSecondary, style = MaterialTheme.typography.bodySmall) }
            )
        }
        itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
            val current = playerState.currentSong?.id == song.id
            SongRow(
                song = song,
                index = index + 1,
                isCurrent = current,
                isPlaying = playerState.isPlaying,
                onClick = { onPlay(songs, index) },
                onMore = { onSongMore(song) }
            )
        }
    }
}

@Composable
private fun HistoryTab(
    songs: List<Song>,
    playerState: com.smusic.app.player.PlayerUiState,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenSearch: () -> Unit,
    onClear: () -> Unit
) {
    if (songs.isEmpty()) {
        EmptyState(
            icon = Icons.Rounded.History,
            title = "还没有播放记录",
            subtitle = "听过的歌会自动出现在这里，方便随时重温",
            action = { PrimaryPillButton("去搜索音乐", onClick = onOpenSearch, icon = Icons.Rounded.Search) }
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 16.dp)
    ) {
        item(key = "actions") {
            ListActionBar(
                left = { PrimaryPillButton("播放全部", onClick = { onPlay(songs, 0) }, icon = Icons.Rounded.PlayArrow) },
                right = { GhostButton("清空记录", onClick = onClear, icon = Icons.Rounded.DeleteOutline, tint = TextSecondary) }
            )
        }
        itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
            val current = playerState.currentSong?.id == song.id
            SongRow(
                song = song,
                index = index + 1,
                isCurrent = current,
                isPlaying = playerState.isPlaying,
                onClick = { onPlay(songs, index) },
                onMore = { onSongMore(song) }
            )
        }
    }
}

@Composable
private fun PlaylistsTab(
    playlists: List<Playlist>,
    onOpenPlaylist: (String) -> Unit,
    onCreate: () -> Unit
) {
    val glass = CurrentPalette.glass
    val fg = if (glass) Color.White else TextPrimary
    val fg2 = if (glass) Color.White.copy(alpha = 0.62f) else TextSecondary
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "actions", span = { GridItemSpan(2) }) {
            ListActionBar(
                left = { PrimaryPillButton("新建歌单", onClick = onCreate, icon = Icons.Rounded.Add) },
                right = { Text("共 ${playlists.size} 个歌单", color = fg2, style = MaterialTheme.typography.bodySmall) }
            )
        }
        if (playlists.isEmpty()) {
            item(key = "empty", span = { GridItemSpan(2) }) {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    title = "还没有歌单",
                    subtitle = "把喜欢的歌按心情整理成歌单，随时一键播放",
                    action = { PrimaryPillButton("新建第一个歌单", onClick = onCreate, icon = Icons.Rounded.Add) }
                )
            }
        } else {
            items(playlists, key = { it.id }) { playlist ->
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { onOpenPlaylist(playlist.id) }
                ) {
                    Box {
                        PlaylistCover(
                            playlist.name,
                            Modifier.fillMaxWidth().aspectRatio(1f),
                            RoundedCornerShape(22.dp)
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(if (glass) Color.White.copy(alpha = 0.22f) else Coral),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (glass) Color.White else OnAccent, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    Text(
                        playlist.name,
                        color = fg,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${playlist.songs.size} 首歌曲" + if (playlist.songs.isNotEmpty()) " · " + playlist.songs.take(2).joinToString(" / ") { it.name } else "",
                        color = fg2,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PlaylistDetailScreen(
    playlist: Playlist,
    playerState: com.smusic.app.player.PlayerUiState,
    onBack: () -> Unit,
    onPlay: (List<Song>, Int) -> Unit,
    onRemove: (Song) -> Unit,
    onDelete: () -> Unit,
    onOpenSearch: () -> Unit
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val glass = CurrentPalette.glass
    val fg = if (glass) Color.White else TextPrimary
    val fg2 = if (glass) Color.White.copy(alpha = 0.62f) else TextSecondary
    Column(Modifier.fillMaxSize()) {
        // 子页面返回行
        Row(
            modifier = Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = fg, modifier = Modifier.size(22.dp))
            }
            Text("歌单", color = fg, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除歌单", tint = fg2, modifier = Modifier.size(22.dp))
            }
        }

        // 歌单头卡
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .glassSurface(RoundedCornerShape(24.dp), elevation = 0.dp)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlaylistCover(playlist.name, Modifier.size(88.dp), RoundedCornerShape(20.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    playlist.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = fg,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text("${playlist.songs.size} 首歌曲", color = fg2, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                PrimaryPillButton(
                    "播放全部",
                    onClick = { if (playlist.songs.isNotEmpty()) onPlay(playlist.songs, 0) },
                    icon = Icons.Rounded.PlayArrow,
                    enabled = playlist.songs.isNotEmpty()
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        if (playlist.songs.isEmpty()) {
            EmptyState(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = "歌单还是空的",
                subtitle = "在搜索列表或播放页点击「添加到歌单」，把喜欢的歌放进来",
                action = { GhostButton("去搜索歌曲", onClick = onOpenSearch, icon = Icons.Rounded.Search) }
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 16.dp)
            ) {
                itemsIndexed(playlist.songs, key = { _, s -> s.id }) { index, song ->
                    val current = playerState.currentSong?.id == song.id
                    SongRow(
                        song = song,
                        index = index + 1,
                        isCurrent = current,
                        isPlaying = playerState.isPlaying,
                        onClick = { onPlay(playlist.songs, index) },
                        onMore = { onRemove(song) },
                        moreIcon = Icons.Rounded.DeleteOutline,
                        moreDescription = "从歌单移除"
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = Surface1,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("删除歌单", style = MaterialTheme.typography.titleLarge) },
            text = { Text("确定删除「${playlist.name}」吗？歌单内的歌曲不会从收藏中移除。") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }) {
                    Text("删除", color = Danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }
}
