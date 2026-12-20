package com.smusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smusic.app.AppLog
import com.smusic.app.AppViewModel
import com.smusic.app.CrashLogger
import com.smusic.app.data.EngineState
import com.smusic.app.data.Platform
import com.smusic.app.data.Quality
import com.smusic.app.data.ResolveMode
import com.smusic.app.data.Song
import com.smusic.app.data.UiStyle
import com.smusic.app.data.formatSize
import com.smusic.app.player.PlayerUiState
import java.io.File

/**
 * Material 3 界面：极简、干净的中性蓝配色，全部使用 Material 3 组件（Scaffold / NavigationBar /
 * TextField / Button / Switch…）搭建；液态玻璃开关开启时，卡片与导航自动切换为玻璃材质。
 */
@Composable
fun MaterialApp(viewModel: AppViewModel, onPlay: (List<Song>, Int) -> Unit, onOpenPlayer: () -> Unit) {
    var tabKey by rememberSaveable { mutableStateOf(MainTab.DISCOVER.key) }
    val tab = MainTab.fromKey(tabKey)
    var libraryTab by rememberSaveable { mutableIntStateOf(0) }
    var minePage by rememberSaveable { mutableStateOf("home") }
    var openedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var menuSong by remember { mutableStateOf<Song?>(null) }
    var playlistSong by remember { mutableStateOf<Song?>(null) }

    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val openedPlaylist = openedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }

    BackHandler(enabled = openedPlaylistId != null) { openedPlaylistId = null }
    BackHandler(enabled = openedPlaylistId == null && tab == MainTab.MINE && minePage != "home") { minePage = "home" }

    val selectTab: (MainTab) -> Unit = { item ->
        if (item != MainTab.LIBRARY) openedPlaylistId = null
        if (item == MainTab.MINE) minePage = "home"
        tabKey = item.key
    }
    val openSources: () -> Unit = {
        tabKey = MainTab.MINE.key
        minePage = "sources"
    }
    val openSearch: () -> Unit = {
        openedPlaylistId = null
        tabKey = MainTab.DISCOVER.key
        viewModel.requestSearchFocus()
    }

    val title = when {
        openedPlaylist != null -> openedPlaylist.name
        tab == MainTab.MINE && minePage == "settings" -> "设置"
        tab == MainTab.MINE && minePage == "sources" -> "音源"
        tab == MainTab.MINE && minePage == "about" -> "关于"
        else -> tab.label
    }
    val subtitle = when {
        openedPlaylist != null -> "歌单 · ${openedPlaylist.songs.size} 首"
        tab == MainTab.MINE && minePage == "settings" -> "界面、材质、解析与诊断"
        tab == MainTab.MINE && minePage == "sources" -> "落雪 LX 音源管理"
        tab == MainTab.MINE && minePage == "about" -> "版本、开源许可与诊断"
        else -> tab.subtitle
    }
    val onBack: (() -> Unit)? = when {
        openedPlaylistId != null -> { { openedPlaylistId = null } }
        tab == MainTab.MINE && minePage != "home" -> { { minePage = "home" } }
        else -> null
    }

    val backdrop = rememberGlassBackdropState()
    val glassLight = rememberGlassLightState()
    CompositionLocalProvider(LocalGlassBackdrop provides backdrop, LocalGlassLight provides glassLight) {
        Box(Modifier.fillMaxSize().background(Ink)) {
                AmbientBackground(backdrop = backdrop) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                        topBar = {
                            MaterialHeader(title = title, subtitle = subtitle, onBack = onBack)
                        },
                        bottomBar = {
                            Column {
                                if (playerState.currentSong != null) {
                                    Box(Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                                        MiniPlayerBar(
                                            state = playerState,
                                            onOpen = onOpenPlayer,
                                            onToggle = { viewModel.togglePlayPause() },
                                            onNext = { viewModel.next() }
                                        )
                                    }
                                }
                                if (IsCapsuleDock) {
                                    CapsuleDock(selected = tab, onSelect = selectTab)
                                } else {
                                    NavigationBar(
                                        containerColor = if (IsGlassEnabled) Color.Transparent else Surface1,
                                        tonalElevation = 0.dp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        MainTab.entries.forEach { item ->
                                            NavigationBarItem(
                                                selected = item == tab,
                                                onClick = { selectTab(item) },
                                                icon = { Icon(item.icon, contentDescription = item.label, modifier = Modifier.size(22.dp)) },
                                                label = { Text(item.label, fontSize = 11.sp) },
                                                colors = NavigationBarItemDefaults.colors(
                                                    selectedIconColor = Coral,
                                                    selectedTextColor = Coral,
                                                    indicatorColor = Coral.copy(alpha = 0.14f),
                                                    unselectedIconColor = TextMuted,
                                                    unselectedTextColor = TextMuted
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    ) { padding ->
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(padding)
                        ) {
                            when (tab) {
                                MainTab.DISCOVER -> MaterialDiscover(
                                    viewModel = viewModel,
                                    onPlay = onPlay,
                                    onSongMore = { menuSong = it },
                                    onOpenSources = openSources
                                )

                                MainTab.LIBRARY -> {
                                    if (openedPlaylist != null) {
                                        MaterialPlaylistDetail(
                                            playlist = openedPlaylist,
                                            playerState = playerState,
                                            onPlay = onPlay,
                                            onRemove = { song -> viewModel.removeFromPlaylist(openedPlaylist.id, song.id) },
                                            onDelete = {
                                                viewModel.deletePlaylist(openedPlaylist.id)
                                                openedPlaylistId = null
                                            },
                                            onOpenSearch = openSearch
                                        )
                                    } else {
                                        MaterialLibrary(
                                            viewModel = viewModel,
                                            tab = libraryTab,
                                            onTabChange = { libraryTab = it },
                                            onPlay = onPlay,
                                            onSongMore = { menuSong = it },
                                            onOpenSearch = openSearch,
                                            onOpenPlaylist = { openedPlaylistId = it }
                                        )
                                    }
                                }

                                MainTab.LOCAL -> MaterialLocal(
                                    viewModel = viewModel,
                                    onPlay = onPlay,
                                    onSongMore = { menuSong = it }
                                )

                                MainTab.MINE -> when (minePage) {
                                    "settings" -> MaterialSettings(
                                        viewModel = viewModel,
                                        onOpenSources = { minePage = "sources" },
                                        onOpenAbout = { minePage = "about" }
                                    )

                                    "sources" -> MaterialSources(viewModel = viewModel)
                                    "about" -> MaterialAboutPage()
                                    else -> MaterialMine(
                                        viewModel = viewModel,
                                        onOpenSettings = { minePage = "settings" },
                                        onOpenSources = { minePage = "sources" },
                                        onOpenAbout = { minePage = "about" }
                                    )
                                }
                            }
                        }
                    }
                }

            menuSong?.let { song ->
                SongMenuSheet(
                    song = song,
                    isFavorite = favorites.any { it.id == song.id },
                    onDismiss = { menuSong = null },
                    onPlay = {
                        menuSong = null
                        onPlay(listOf(song), 0)
                    },
                    onToggleFavorite = {
                        viewModel.toggleFavorite(song)
                        menuSong = null
                    },
                    onAddToPlaylist = {
                        menuSong = null
                        playlistSong = song
                    }
                )
            }
            playlistSong?.let { song ->
                AddToPlaylistSheet(
                    song = song,
                    playlists = playlists,
                    onDismiss = { playlistSong = null },
                    onAdd = { playlist ->
                        viewModel.addToPlaylist(playlist.id, song)
                        playlistSong = null
                    },
                    onCreateAndAdd = { name ->
                        viewModel.createPlaylistAndAdd(name, song)
                        playlistSong = null
                    }
                )
            }
        }
    }
}

@Composable
private fun MaterialHeader(title: String, subtitle: String, onBack: (() -> Unit)?) {
    GlassPageHeader(title = title, subtitle = subtitle, onBack = onBack)
}

@Composable
private fun MChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) Brush.horizontalGradient(listOf(Coral, CoralGradient.last()))
                else SolidColor(if (IsGlassEnabled && LocalGlassBackdrop.current != null) Color.Transparent else Surface2)
            )
            .then(if (selected) Modifier else Modifier.surfaceCard(RoundedCornerShape(50)))
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 8.dp)
    ) {
        Text(
            text,
            color = if (selected) OnAccent else TextSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun MSongRow(
    song: Song,
    index: Int? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isCurrent) Coral.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 2.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (index != null) {
            Text(
                index.toString(),
                color = if (isCurrent) Coral else TextMuted,
                fontSize = 13.sp,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.width(26.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        CoverArt(song = song, modifier = Modifier.size(46.dp), shape = RoundedCornerShape(11.dp))
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.name,
                color = if (isCurrent) Coral else TextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlatformBadge(song.source)
                Spacer(Modifier.width(6.dp))
                Text(
                    song.singer,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
        song.qualityBadge?.let { QualityBadge(it) }
        IconButton(onClick = onMore, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "更多", tint = TextMuted, modifier = Modifier.size(19.dp))
        }
    }
}

// ───────────────────────── 发现 ─────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaterialDiscover(
    viewModel: AppViewModel,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenSources: () -> Unit
) {
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val platform by viewModel.searchPlatform.collectAsStateWithLifecycle()
    val results by viewModel.searchResults.collectAsStateWithLifecycle()
    val loading by viewModel.searchLoading.collectAsStateWithLifecycle()
    val error by viewModel.searchError.collectAsStateWithLifecycle()
    val total by viewModel.searchTotal.collectAsStateWithLifecycle()
    val hasMore by viewModel.searchHasMore.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val focusRequest by viewModel.searchFocusRequest.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()

    val platforms = remember { listOf("all" to "综合") + Platform.searchable.map { it.key to it.label } }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) runCatching { focusRequester.requestFocus() }
    }

    Column(Modifier.fillMaxSize()) {
        // 搜索栏：胶囊玻璃输入框 + 主色渐变搜索按钮
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .surfaceCard(RoundedCornerShape(24.dp), elevation = 6.dp)
                    .padding(start = 15.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(9.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { viewModel.onSearchQueryChange(it.take(60)) },
                    singleLine = true,
                    textStyle = TextStyle(color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    cursorBrush = SolidColor(Coral),
                    modifier = Modifier.weight(1f).focusRequester(focusRequester),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text("搜索歌曲、歌手或专辑", color = TextMuted, fontSize = 14.5.sp)
                            }
                            inner()
                        }
                    }
                )
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier.size(30.dp).clip(CircleShape).clickable { viewModel.clearSearch() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "清空", tint = TextMuted, modifier = Modifier.size(17.dp))
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.horizontalGradient(listOf(Coral, CoralGradient.last())))
                    .clickable { viewModel.submitSearch() }
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("搜索", color = OnAccent, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 平台标签：可横向滚动胶囊
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            platforms.forEach { (key, label) ->
                MChip(text = label, selected = platform == key) { viewModel.selectPlatform(key) }
            }
        }

        if (results.isEmpty() && !loading) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (error != null) {
                    item {
                        Column(Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(24.dp)).padding(16.dp)) {
                            Text("搜索失败", color = Danger, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(error ?: "", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(24.dp)).padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("热门搜索", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("点击快速搜索", color = TextMuted, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            searchHotWords.forEach { word ->
                                MChip(text = word, selected = false) { viewModel.submitSearch(word, platform) }
                            }
                        }
                    }
                }
                if (history.isNotEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(24.dp)).padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("最近搜索", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text(
                                    "清空",
                                    color = TextMuted,
                                    fontSize = 12.5.sp,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { viewModel.clearSearchHistory() }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                history.forEach { word ->
                                    MChip(text = word, selected = false) { viewModel.submitSearch(word, platform) }
                                }
                            }
                        }
                    }
                }
                item {
                    val status = when (val s = engineState) {
                        is EngineState.Ready -> "已启用：${s.name}"
                        is EngineState.Loading -> "正在启用：${s.name}"
                        is EngineState.Error -> "启用失败：${s.message}"
                        else -> "尚未启用音源"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .surfaceCard(RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenSources)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Coral.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, tint = Coral, modifier = Modifier.size(21.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("音源状态", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(3.dp))
                            Text(status, color = TextSecondary, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text("管理", color = Coral, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 28.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (results.isNotEmpty()) "找到 ${if (total > results.size) "$total " else ""}首歌曲" else "正在搜索…",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        if (results.isNotEmpty()) {
                            Text(
                                "平台 · ${platforms.firstOrNull { it.first == platform }?.second ?: "综合"}",
                                color = TextMuted,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
                itemsIndexed(results, key = { _, s -> s.id }) { index, song ->
                    MSongRow(
                        song = song,
                        index = index + 1,
                        isCurrent = playerState.currentSong?.id == song.id,
                        isPlaying = playerState.isPlaying,
                        onClick = { onPlay(results, index) },
                        onMore = { onSongMore(song) }
                    )
                }
                if (loading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(Modifier.size(22.dp), color = Coral, strokeWidth = 2.dp)
                        }
                    }
                }
                if (hasMore && !loading) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .surfaceCard(RoundedCornerShape(50), elevation = 4.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { viewModel.loadMore() }
                                    .padding(horizontal = 22.dp, vertical = 9.dp)
                            ) {
                                Text("加载更多", color = Coral, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── 资料库 ─────────────────────────

@Composable
private fun MaterialLibrary(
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
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    val labels = listOf("收藏 ${favorites.size}", "最近 ${history.size}", "歌单 ${playlists.size}")
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            labels.forEachIndexed { index, label ->
                Box(Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (tab == index) Coral.copy(alpha = 0.14f) else Surface2)
                            .clickable { onTabChange(index) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            color = if (tab == index) Coral else TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (tab == index) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        when (tab) {
            0 -> {
                val songs = favorites
                if (songs.isEmpty()) {
                    MEmptyState("还没有收藏的歌曲", "在歌曲菜单里点“收藏”，喜欢的歌会出现在这里") {
                        Button(onClick = onOpenSearch, shape = RoundedCornerShape(14.dp)) { Text("去发现音乐") }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp)) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onPlay(songs, 0) },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("播放全部", fontSize = 14.sp)
                                }
                            }
                        }
                        itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
                            MSongRow(
                                song = song,
                                index = index + 1,
                                isCurrent = playerState.currentSong?.id == song.id,
                                isPlaying = playerState.isPlaying,
                                onClick = { onPlay(songs, index) },
                                onMore = { onSongMore(song) }
                            )
                        }
                    }
                }
            }

            1 -> {
                val songs = history
                if (songs.isEmpty()) {
                    MEmptyState("还没有播放记录", "播放过的歌曲会自动记录在这里") {
                        Button(onClick = onOpenSearch, shape = RoundedCornerShape(14.dp)) { Text("去发现音乐") }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp)) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { onPlay(songs, 0) },
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("播放全部", fontSize = 14.sp)
                                }
                                Spacer(Modifier.weight(1f))
                                TextButton(onClick = { viewModel.clearHistory() }) { Text("清空记录", color = TextSecondary) }
                            }
                        }
                        itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
                            MSongRow(
                                song = song,
                                index = index + 1,
                                isCurrent = playerState.currentSong?.id == song.id,
                                isPlaying = playerState.isPlaying,
                                onClick = { onPlay(songs, index) },
                                onMore = { onSongMore(song) }
                            )
                        }
                    }
                }
            }

            else -> {
                LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("我的歌单", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Button(
                                onClick = { creating = true; newName = "" },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("新建歌单", fontSize = 13.sp)
                            }
                        }
                    }
                    if (playlists.isEmpty()) {
                        item {
                            MEmptyState("还没有歌单", "新建一个歌单，把喜欢的歌整理到一起") {}
                        }
                    }
                    items(playlists, key = { it.id }) { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenPlaylist(playlist.id) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlaylistCoverBox(playlist.name, Modifier.size(54.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(playlist.name, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(2.dp))
                                Text("${playlist.songs.size} 首歌曲", color = TextSecondary, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { creating = false },
            containerColor = Surface1,
            shape = RoundedCornerShape(22.dp),
            title = { Text("新建歌单", color = TextPrimary) },
            text = {
                TextField(
                    value = newName,
                    onValueChange = { newName = it.take(30) },
                    singleLine = true,
                    placeholder = { Text("歌单名称") },
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newName.trim()
                    if (name.isNotEmpty()) {
                        viewModel.createPlaylist(name)
                        creating = false
                    }
                }) { Text("创建", color = Coral) }
            },
            dismissButton = { TextButton(onClick = { creating = false }) { Text("取消", color = TextSecondary) } }
        )
    }
}

@Composable
private fun PlaylistCoverBox(name: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(Coral, CoralGradient.last()))),
        contentAlignment = Alignment.Center
    ) {
        Text(name.take(1), color = OnAccent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MEmptyState(title: String, subtitle: String, action: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = TextSecondary, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        action()
    }
}

@Composable
private fun MaterialPlaylistDetail(
    playlist: com.smusic.app.data.Playlist,
    playerState: PlayerUiState,
    onPlay: (List<Song>, Int) -> Unit,
    onRemove: (Song) -> Unit,
    onDelete: () -> Unit,
    onOpenSearch: () -> Unit
) {
    if (playlist.songs.isEmpty()) {
        MEmptyState("歌单里还没有歌曲", "去发现页搜索歌曲，在歌曲菜单里添加到这个歌单") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onOpenSearch, shape = RoundedCornerShape(14.dp)) { Text("去发现音乐") }
                TextButton(onClick = onDelete) { Text("删除歌单", color = Danger) }
            }
        }
        return
    }
    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { onPlay(playlist.songs, 0) },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("播放全部", fontSize = 14.sp)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDelete) { Text("删除歌单", color = Danger) }
            }
        }
        itemsIndexed(playlist.songs, key = { _, s -> s.id }) { index, song ->
            MSongRow(
                song = song,
                index = index + 1,
                isCurrent = playerState.currentSong?.id == song.id,
                isPlaying = playerState.isPlaying,
                onClick = { onPlay(playlist.songs, index) },
                onMore = { onRemove(song) }
            )
        }
    }
}

// ───────────────────────── 本地 ─────────────────────────

@Composable
private fun MaterialLocal(
    viewModel: AppViewModel,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit
) {
    val local = rememberLocalState()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()

    if (!local.granted) {
        Column(Modifier.fillMaxSize()) {
            MEmptyState("需要读取音频权限", "授权后即可扫描并播放本机存储中的音乐文件，扫描过程完全在本地完成") {
                Button(onClick = { local.requestPermission() }, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("授权访问")
                }
            }
        }
        return
    }
    val songs = local.filtered
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = local.query,
                onValueChange = { local.query = it.take(40) },
                singleLine = true,
                placeholder = { Text("在本地音乐中搜索", fontSize = 14.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(19.dp)) },
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Surface1,
                    unfocusedContainerColor = Surface1,
                    disabledContainerColor = Surface1,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    cursorColor = Coral,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = { local.reloadKey++ },
                modifier = Modifier.size(44.dp).clip(CircleShape).background(Surface2)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "重新扫描", tint = TextSecondary, modifier = Modifier.size(20.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (local.loading) "正在扫描本机音频…" else "共 ${songs.size} 首本地歌曲",
                color = TextMuted,
                fontSize = 12.5.sp,
                modifier = Modifier.weight(1f)
            )
            if (songs.isNotEmpty()) {
                Text(
                    "播放全部",
                    color = Coral,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onPlay(songs, 0) }.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        if (songs.isEmpty() && !local.loading) {
            MEmptyState("没有找到本地音乐", "请确认设备中存有音频文件，或点击右上角重新扫描") {}
        } else {
            LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp)) {
                itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
                    MSongRow(
                        song = song,
                        index = index + 1,
                        isCurrent = playerState.currentSong?.id == song.id,
                        isPlaying = playerState.isPlaying,
                        onClick = { onPlay(songs, index) },
                        onMore = { onSongMore(song) }
                    )
                }
            }
        }
    }
}

// ───────────────────────── 我的 ─────────────────────────

@Composable
private fun MaterialMine(
    viewModel: AppViewModel,
    onOpenSettings: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val engineName = when (val s = engineState) {
        is EngineState.Ready -> s.name
        is EngineState.Loading -> "正在启用 ${s.name}"
        is EngineState.Error -> "启用失败"
        else -> "未启用音源"
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .surfaceCard(RoundedCornerShape(22.dp))
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LogoMark(56.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("S-Music", color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Text("$APP_VERSION · 个人音乐播放器", color = TextSecondary, fontSize = 12.5.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MStatCard("收藏", favorites.size.toString(), Modifier.weight(1f))
                MStatCard("最近", history.size.toString(), Modifier.weight(1f))
                MStatCard("歌单", playlists.size.toString(), Modifier.weight(1f))
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(22.dp)).padding(vertical = 4.dp)
            ) {
                MEntryRow("设置", "界面风格、液态玻璃、解析策略与诊断") { onOpenSettings() }
                Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(Divider.copy(alpha = 0.7f)))
                MEntryRow("音源管理", engineName) { onOpenSources() }
                Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().height(1.dp).background(Divider.copy(alpha = 0.7f)))
                MEntryRow("关于", "$APP_VERSION") { onOpenAbout() }
            }
        }
        item {
            Text(
                "S-Music 兼容落雪音乐（LX Music）自定义音源，内置直连解析；请尊重版权，仅供个人学习交流使用。",
                color = TextMuted,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
private fun MStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.surfaceCard(RoundedCornerShape(18.dp)).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = TextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun MEntryRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = TextSecondary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("›", color = TextMuted, fontSize = 20.sp)
    }
}

// ───────────────────────── 设置 ─────────────────────────

@Composable
private fun MSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(title, color = TextMuted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 6.dp, bottom = 7.dp))
        Column(Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(20.dp)).padding(vertical = 4.dp)) { content() }
    }
}

@Composable
private fun MDivider() {
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(Divider.copy(alpha = 0.65f)))
}

@Composable
private fun MaterialSettings(viewModel: AppViewModel, onOpenSources: () -> Unit, onOpenAbout: () -> Unit) {
    val context = LocalContext.current
    val style by viewModel.uiStyle.collectAsStateWithLifecycle()
    val liquidGlass by viewModel.liquidGlass.collectAsStateWithLifecycle()
    val capsuleDock by viewModel.capsuleDock.collectAsStateWithLifecycle()
    val resolveMode by viewModel.resolveMode.collectAsStateWithLifecycle()
    val allowMatch by viewModel.allowMatch.collectAsStateWithLifecycle()
    val defaultQuality by viewModel.defaultQuality.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val diag = remember { DiagState() }
    val reports = remember(diag.refresh) { CrashLogger.listReports() }
    val runLog = remember(diag.refresh) { AppLog.tailFile(120) }
    val diagDir = remember { CrashLogger.internalDir() }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            MSection("界面风格 · 三套专属界面") {
                UiStyle.entries.forEachIndexed { index, item ->
                    val selected = style == item
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { viewModel.setUiStyle(item) }.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.label, color = if (selected) Coral else TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(2.dp))
                            Text(item.desc, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                        Icon(
                            if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (selected) Coral else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (index != UiStyle.entries.lastIndex) MDivider()
                }
            }
        }
        item {
            MSection("材质") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("液态玻璃", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "叠加在任意界面之上的玻璃材质：Android 13+ 实时折射与模糊，Android 12 模糊，更低版本纯色降级",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(checked = liquidGlass, onCheckedChange = { viewModel.setLiquidGlass(it) })
                }
                MDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("胶囊模式", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "底栏变成悬浮胶囊，可左右拖动切换页面；关闭后恢复通栏底栏",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(checked = capsuleDock, onCheckedChange = { viewModel.setCapsuleDock(it) })
                }
            }
        }
        item {
            MSection("播放与解析") {
                ResolveMode.entries.forEachIndexed { index, mode ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { viewModel.setResolveMode(mode) }.padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(mode.label, color = if (resolveMode == mode) Coral else TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(2.dp))
                            Text(mode.desc, color = TextSecondary, fontSize = 12.sp)
                        }
                        Icon(
                            if (resolveMode == mode) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (resolveMode == mode) Coral else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (index != ResolveMode.entries.lastIndex) MDivider()
                }
                MDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("跨平台匹配", color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text("当前平台取链失败时，自动匹配其他平台的同一首歌", color = TextSecondary, fontSize = 12.sp)
                    }
                    Switch(checked = allowMatch, onCheckedChange = { viewModel.setAllowMatch(it) })
                }
                MDivider()
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text("默认音质", color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Quality.order.forEach { q ->
                            MChip(text = q.shortLabel, selected = defaultQuality == q) { viewModel.setQuality(q) }
                        }
                    }
                }
            }
        }
        item {
            MSection("音源") {
                val status = when (val s = engineState) {
                    is EngineState.Ready -> "已启用：${s.name}"
                    is EngineState.Loading -> "正在启用：${s.name}"
                    is EngineState.Error -> "启用失败：${s.message}"
                    else -> "尚未启用音源"
                }
                MEntryRow("音源管理", status, onOpenSources)
            }
        }
        item {
            MSection("数据管理") {
                MEntryRow("清空最近播放", "当前 ${history.size} 条记录", { viewModel.clearHistory() })
                MDivider()
                MEntryRow("清空搜索历史", "当前 ${searchHistory.size} 条记录", { viewModel.clearSearchHistory() })
                MDivider()
                MEntryRow("清空歌词缓存", "删除已缓存的歌词文件", { viewModel.clearLyricCache() })
            }
        }
        item {
            MSection("诊断日志") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("崩溃与异常退出报告", color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text("共 ${reports.size} 份，点击可导出分享", color = TextSecondary, fontSize = 12.sp)
                    }
                    IconButton(onClick = { diag.refresh++ }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = TextMuted, modifier = Modifier.size(19.dp))
                    }
                }
                if (reports.isEmpty()) {
                    Text("暂无崩溃报告", color = TextMuted, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                } else {
                    reports.take(6).forEach { report ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { CrashLogger.shareReport(context, report.file) }.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(report.title, color = TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                                Text("${report.timeText} · ${formatSize(report.size)}", color = TextSecondary, fontSize = 11.5.sp)
                            }
                            IconButton(
                                onClick = {
                                    CrashLogger.deleteReport(context, report.file)
                                    diag.refresh++
                                },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(onClick = {
                            reports.forEach { CrashLogger.shareReport(context, it.file) }
                            diag.refresh++
                        }) { Text("导出全部", color = Coral, fontSize = 13.sp) }
                        TextButton(onClick = {
                            CrashLogger.clearReports(context)
                            diag.refresh++
                        }) { Text("清空报告", color = Danger, fontSize = 13.sp) }
                    }
                }
                MDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { diag.showRunLog = !diag.showRunLog }.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("运行日志", color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(if (diag.showRunLog) "点击收起" else "点击展开最近 120 行", color = TextSecondary, fontSize = 12.sp)
                    }
                    Text(if (diag.showRunLog) "收起" else "展开", color = Coral, fontSize = 13.sp)
                }
                if (diag.showRunLog) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Text(
                            runLog.ifBlank { "暂无运行日志" },
                            color = TextSecondary,
                            fontSize = 10.5.sp,
                            lineHeight = 15.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = {
                                val f = diagDir?.let { File(it, "app.log") }
                                if (f != null && f.exists()) CrashLogger.shareReport(context, f, "导出运行日志") else viewModel.toast("暂无运行日志文件")
                            }) { Text("导出运行日志", color = Coral, fontSize = 13.sp) }
                            TextButton(onClick = { diag.refresh++ }) { Text("刷新", color = TextSecondary, fontSize = 13.sp) }
                        }
                    }
                }
                Text(
                    "日志位置：${diagDir?.absolutePath ?: "应用私有目录/files/diagnostics"}",
                    color = TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }
        item {
            MSection("关于") {
                MEntryRow("关于 S-Music", "$APP_VERSION · 开源许可与诊断") { onOpenAbout() }
            }
        }
    }
}

// ───────────────────────── 音源管理 ─────────────────────────

@Composable
private fun MaterialSources(viewModel: AppViewModel) {
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val activeId by viewModel.activeSourceId.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val logs by viewModel.sourceLogs.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val state = rememberSourceState(viewModel)
    val activeSource = sources.firstOrNull { it.id == activeId }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(20.dp)).padding(16.dp)) {
                Text("当前音源", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text(activeSource?.name ?: "未启用", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                val status = when (val s = engineState) {
                    is EngineState.Ready -> "运行中 · 支持 ${s.supported.keys.joinToString(" / ") { Platform.labelOf(it) }.ifBlank { "未知平台" }}"
                    is EngineState.Loading -> "正在初始化脚本…"
                    is EngineState.Error -> "初始化失败：${s.message}"
                    else -> "尚未启用"
                }
                Text(status, color = TextSecondary, fontSize = 12.5.sp, lineHeight = 18.sp)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MImportAction("文件导入", ".js 脚本", Modifier.weight(1f), !importing) { state.pickFile() }
                MImportAction("链接导入", "在线地址", Modifier.weight(1f), !importing) { state.urlText = ""; state.showUrlDialog = true }
                MImportAction("粘贴代码", "JS 文本", Modifier.weight(1f), !importing) { state.pasteText = ""; state.showPasteDialog = true }
            }
        }
        if (importing) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(14.dp), color = Coral, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("正在下载、校验并初始化音源脚本…", color = Coral, fontSize = 12.5.sp)
                }
            }
        }
        item {
            Column {
                Text("在线音源库", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text("脚本来自开源社区项目 pdone/lx-music-source，点击即可下载并校验导入", color = TextMuted, fontSize = 12.sp)
            }
        }
        items(onlineSources, key = { it.name }) { src ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .surfaceCard(RoundedCornerShape(18.dp))
                    .clickable(enabled = !importing) { viewModel.importSourceUrl(src.url) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(src.name, color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Spacer(Modifier.width(6.dp))
                        SoftChip(src.tag, Coral)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(src.desc, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Rounded.Link, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("已安装音源", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("共 ${sources.size} 个", color = TextMuted, fontSize = 12.sp)
            }
        }
        items(sources, key = { it.id }) { source ->
            val isActive = source.id == activeId
            Column(
                modifier = Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(18.dp)).padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(source.name, color = TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            listOfNotNull(
                                source.version.takeIf { it.isNotBlank() }?.let { "v$it" },
                                source.author.takeIf { it.isNotBlank() },
                                source.description.takeIf { it.isNotBlank() }
                            ).joinToString(" · ").ifBlank { "落雪 LX 音源" },
                            color = TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isActive) SoftChip("使用中", Mint)
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val supported = source.platformKeys()
                    if (supported.isNotEmpty()) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            supported.take(4).forEach { key -> PlatformBadge(key) }
                        }
                    } else Spacer(Modifier.weight(1f))
                    if (!isActive) {
                        TextButton(onClick = { viewModel.activateSource(source.id) }, enabled = !importing) {
                            Text("启用", color = Coral, fontSize = 13.sp)
                        }
                    }
                    if (!source.builtIn) {
                        TextButton(onClick = { viewModel.deleteSource(source.id) }) {
                            Text("删除", color = Danger, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("运行日志", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(
                        if (state.showLogs) "收起" else "展开 ${logs.size} 条",
                        color = Coral,
                        fontSize = 12.5.sp,
                        modifier = Modifier.clickable { state.showLogs = !state.showLogs }
                    )
                }
                if (state.showLogs) {
                    Spacer(Modifier.height(8.dp))
                    Column(Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(18.dp)).padding(14.dp)) {
                        if (logs.isEmpty()) {
                            Text("暂无日志，启用或导入音源后会在这里显示运行信息。", color = TextMuted, fontSize = 12.sp)
                        } else {
                            logs.takeLast(24).forEach { line ->
                                Text(
                                    line,
                                    color = TextSecondary,
                                    fontSize = 10.5.sp,
                                    lineHeight = 15.sp,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    modifier = Modifier.padding(vertical = 1.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = { viewModel.clearSourceLogs() }) { Text("清空日志", color = TextSecondary, fontSize = 13.sp) }
                        }
                    }
                }
            }
        }
        item {
            Text(
                "请尊重版权，本应用及第三方音源仅供个人学习交流，请勿用于商业用途。",
                color = TextMuted,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
    SourceDialogs(state, viewModel)
}

@Composable
private fun MImportAction(title: String, subtitle: String, modifier: Modifier = Modifier, enabled: Boolean, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .surfaceCard(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = if (enabled) TextPrimary else TextMuted, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = TextMuted, fontSize = 11.sp)
    }
}
