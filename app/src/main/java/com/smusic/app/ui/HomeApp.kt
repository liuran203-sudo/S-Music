package com.smusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smusic.app.AppViewModel
import com.smusic.app.data.EngineState
import com.smusic.app.data.Platform
import com.smusic.app.data.Song

/**
 * 主界面（Material 风格）—— 完全按 olbyine-music 的主壳重写：
 * 全屏氛围背景作为玻璃采样源 + 大标题页头 + 可滚动页面 + 玻璃迷你播放条 + 悬浮胶囊底栏，
 * 内容页只保留最干净的「搜索 → 结果 / 热门 / 最近 / 音源」结构。
 */
@Composable
fun HomeApp(viewModel: AppViewModel, onPlay: (List<Song>, Int) -> Unit, onOpenPlayer: () -> Unit) {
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
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        GlassPageHeader(title = title, subtitle = subtitle, onBack = onBack)
                    },
                    bottomBar = {
                        Column(Modifier.fillMaxWidth()) {
                            if (playerState.currentSong != null) {
                                Box(Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 2.dp)) {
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
                    Box(Modifier.fillMaxSize().padding(padding)) {
                        when (tab) {
                            MainTab.DISCOVER -> HomeDiscover(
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

// ───────────────────────── 发现 ─────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeDiscover(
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

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 搜索栏
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .surfaceCard(RoundedCornerShape(26.dp), elevation = 6.dp)
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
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
                                    Text("搜索歌曲、歌手或专辑", color = TextMuted, fontSize = 15.sp)
                                }
                                inner()
                            }
                        }
                    )
                    if (query.isNotEmpty()) {
                        Box(
                            modifier = Modifier.size(32.dp).clip(CircleShape).clickable { viewModel.clearSearch() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "清空", tint = TextMuted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Brush.horizontalGradient(listOf(Coral, CoralGradient.last())))
                        .clickable { viewModel.submitSearch() }
                        .padding(horizontal = 22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("搜索", color = OnAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 平台胶囊
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                platforms.forEach { (key, label) ->
                    HomeChip(text = label, selected = platform == key) { viewModel.selectPlatform(key) }
                }
            }
        }

        if (results.isEmpty() && !loading) {
            if (error != null) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .surfaceCard(RoundedCornerShape(26.dp))
                            .padding(16.dp)
                    ) {
                        Text("搜索失败", color = Danger, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(error ?: "", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .surfaceCard(RoundedCornerShape(26.dp))
                        .padding(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("热门搜索", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text("点一下就能搜", color = TextMuted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        searchHotWords.forEach { word ->
                            HomeChip(text = word, selected = false) { viewModel.submitSearch(word, platform) }
                        }
                    }
                }
            }
            if (history.isNotEmpty()) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .surfaceCard(RoundedCornerShape(26.dp))
                            .padding(16.dp)
                    ) {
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
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            history.forEach { word ->
                                HomeChip(text = word, selected = false) { viewModel.submitSearch(word, platform) }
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
                        .surfaceCard(RoundedCornerShape(26.dp))
                        .clickable(onClick = onOpenSources)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(Coral.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, tint = Coral, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("音源状态", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        Text(status, color = TextSecondary, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text("管理", color = Coral, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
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
                HomeSongRow(
                    song = song,
                    index = index + 1,
                    isCurrent = playerState.currentSong?.id == song.id,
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
                    Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .surfaceCard(RoundedCornerShape(50), elevation = 4.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { viewModel.loadMore() }
                                .padding(horizontal = 24.dp, vertical = 10.dp)
                        ) {
                            Text("加载更多", color = Coral, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .then(
                if (selected) {
                    Modifier
                        .clip(shape)
                        .background(Brush.horizontalGradient(listOf(Coral, CoralGradient.last())))
                } else {
                    Modifier.surfaceCard(shape)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(
            text,
            color = if (selected) OnAccent else TextSecondary,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun HomeSongRow(
    song: Song,
    index: Int,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isCurrent) Coral.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 2.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            index.toString(),
            color = if (isCurrent) Coral else TextMuted,
            fontSize = 13.sp,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.width(26.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        CoverArt(song = song, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(14.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.name,
                color = if (isCurrent) Coral else TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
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
                    fontSize = 12.5.sp,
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
