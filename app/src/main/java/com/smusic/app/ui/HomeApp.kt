package com.smusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smusic.app.AppLog
import com.smusic.app.AppViewModel
import com.smusic.app.data.EngineState
import com.smusic.app.data.Platform
import com.smusic.app.data.Song
import com.smusic.app.data.UiStyle

/**
 * 主界面 —— olbyine 风格主壳：
 * 整页内容（氛围背景 + 列表）录制成 BackdropSource，顶栏与悬浮底栏作为浮层盖在内容上，
 * 液态玻璃开启时顶栏 / 底栏采样下方内容做渐进模糊 / 折射，内容透过栏显示而不是被盖住。
 * 四个标签：推荐（大卡片推荐）/ 资料库 / 本地 / 我的；搜索是独立页面（页头搜索按钮进入）。
 */
@Composable
fun HomeApp(viewModel: AppViewModel, onPlay: (List<Song>, Int) -> Unit, onOpenPlayer: () -> Unit) {
    var tabKey by rememberSaveable { mutableStateOf(MainTab.DISCOVER.key) }
    val tab = MainTab.fromKey(tabKey)
    var libraryTab by rememberSaveable { mutableIntStateOf(0) }
    var minePage by rememberSaveable { mutableStateOf("home") }
    var openedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var menuSong by remember { mutableStateOf<Song?>(null) }
    var playlistSong by remember { mutableStateOf<Song?>(null) }

    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val openedPlaylist = openedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }

    BackHandler(enabled = searchOpen) { searchOpen = false }
    BackHandler(enabled = openedPlaylistId != null) { openedPlaylistId = null }
    BackHandler(enabled = openedPlaylistId == null && tab == MainTab.MINE && minePage != "home") { minePage = "home" }

    val selectTab: (MainTab) -> Unit = { item ->
        searchOpen = false
        if (item != MainTab.LIBRARY) openedPlaylistId = null
        if (item == MainTab.MINE) minePage = "home"
        AppLog.log("ui", "Material 切换标签 -> ${item.key}")
        tabKey = item.key
    }
    val openSources: () -> Unit = {
        tabKey = MainTab.MINE.key
        minePage = "sources"
    }
    val openSearch: () -> Unit = {
        openedPlaylistId = null
        searchOpen = true
        viewModel.requestSearchFocus()
    }

    val title = when {
        searchOpen -> "搜索"
        openedPlaylist != null -> openedPlaylist.name
        tab == MainTab.MINE && minePage == "settings" -> "设置"
        tab == MainTab.MINE && minePage == "appearance" -> "外观"
        tab == MainTab.MINE && minePage == "sources" -> "音源"
        tab == MainTab.MINE && minePage == "about" -> "关于"
        else -> tab.label
    }
    val subtitle = when {
        searchOpen -> "搜索歌曲、歌手或专辑"
        openedPlaylist != null -> "歌单 · ${openedPlaylist.songs.size} 首"
        tab == MainTab.MINE && minePage == "settings" -> "界面、材质、解析与诊断"
        tab == MainTab.MINE && minePage == "appearance" -> "界面风格、悬浮底栏与液态玻璃"
        tab == MainTab.MINE && minePage == "sources" -> "落雪 LX 音源管理"
        tab == MainTab.MINE && minePage == "about" -> "版本、开源许可与诊断"
        else -> tab.subtitle
    }
    val onBack: (() -> Unit)? = when {
        searchOpen -> { { searchOpen = false } }
        openedPlaylistId != null -> { { openedPlaylistId = null } }
        tab == MainTab.MINE && minePage != "home" -> { { minePage = "home" } }
        else -> null
    }

    val backdrop = rememberGlassBackdrop(Ink)
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // 顶栏改为 legado 同款 56dp 紧凑单行顶栏，列表顶部只需避让 56dp + 8dp 间距
    val topPad = statusTop + 64.dp
    // 底部浮层 = 悬浮底栏 76dp + 间距 8dp + 迷你播放条 70dp（若有）+ 系统导航栏高度
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPad = 84.dp + navBottom + if (playerState.currentSong != null) 70.dp else 0.dp

    Box(Modifier.fillMaxSize().background(Ink)) {
        // 整页（原始背景 + 页面内容）录制成玻璃采样源，供顶栏 / 悬浮底栏的材质实时采样
        Box(Modifier.fillMaxSize().glassBackdropSource(backdrop)) {
            // 顶栏 / 底栏覆盖在内容之上：页面列表通过 LocalPageBarInsets（rememberPageContentPadding）避让，
            // 滚动时内容会从顶栏 / 悬浮底栏后面经过，玻璃才能采到真实内容。
            CompositionLocalProvider(
                LocalPageBarInsets provides PaddingValues(top = topPad, bottom = bottomPad)
            ) {
            AmbientBackground {
                    if (searchOpen) {
                        HomeSearchPage(
                            viewModel = viewModel,
                            onPlay = onPlay,
                            onSongMore = { menuSong = it },
                            topPad = topPad,
                            bottomPad = bottomPad
                        )
                    } else {
                        when (tab) {
                            MainTab.DISCOVER -> HomeRecommend(
                                viewModel = viewModel,
                                onPlay = onPlay,
                                onSongMore = { menuSong = it },
                                onOpenSearch = openSearch,
                                onSearchWord = { word ->
                                    searchOpen = true
                                    viewModel.submitSearch(word)
                                },
                                onOpenSources = openSources,
                                topPad = topPad,
                                bottomPad = bottomPad
                            )

                            MainTab.LIBRARY -> Box(Modifier.fillMaxSize()) {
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

                            MainTab.LOCAL -> Box(Modifier.fillMaxSize()) {
                                MaterialLocal(
                                    viewModel = viewModel,
                                    onPlay = onPlay,
                                    onSongMore = { menuSong = it }
                                )
                            }

                            MainTab.MINE -> Box(Modifier.fillMaxSize()) {
                                when (minePage) {
                                    "settings" -> MaterialSettings(
                                        viewModel = viewModel,
                                        onOpenSources = { minePage = "sources" },
                                        onOpenAbout = { minePage = "about" },
                                        onOpenAppearance = { minePage = "appearance" }
                                    )

                                    "appearance" -> AppearancePage(viewModel = viewModel)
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
            }
            }

            // 顶栏浮层：采样页面内容做玻璃材质（未开启玻璃时为原纯色底）
            GlassPageHeader(
                title = title,
                subtitle = subtitle,
                onBack = onBack,
                modifier = Modifier.align(Alignment.TopCenter),
                onSearch = if (!searchOpen) openSearch else null,
                backdrop = backdrop,
                tint = Ink
            )

            // 底栏浮层：迷你播放条 + 悬浮底栏 / 通栏底栏
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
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
                if (IsFloatingDock) {
                    CapsuleDock(selected = tab, onSelect = selectTab, backdrop = backdrop)
                } else {
                    NavigationBar(
                        containerColor = Surface1,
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

// ───────────────────────── 推荐 ─────────────────────────

@Composable
private fun HomeRecommend(
    viewModel: AppViewModel,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenSearch: () -> Unit,
    onSearchWord: (String) -> Unit,
    onOpenSources: () -> Unit,
    topPad: Dp,
    bottomPad: Dp
) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val recommend = remember(favorites, history) {
        (favorites + history).distinctBy { it.id }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPad, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 搜索入口
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .surfaceCard(RoundedCornerShape(50), elevation = 6.dp)
                    .clickable(onClick = onOpenSearch)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("搜索歌曲、歌手或专辑", color = TextMuted, fontSize = 15.sp)
            }
        }

        // 大卡片：每日推荐
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .background(Brush.linearGradient(CoralGradient))
                    .clickable {
                        if (recommend.isNotEmpty()) onPlay(recommend, 0) else onOpenSearch()
                    }
            ) {
                Canvas(Modifier.matchParentSize()) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.16f),
                        radius = size.minDimension * 0.62f,
                        center = Offset(size.width * 0.86f, size.height * 0.08f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.10f),
                        radius = size.minDimension * 0.42f,
                        center = Offset(size.width * 0.12f, size.height * 0.95f)
                    )
                }
                Column(Modifier.fillMaxSize().padding(20.dp)) {
                    Text("每日推荐", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (recommend.isNotEmpty()) "根据你的收藏与最近播放生成" else "收藏或播放几首歌，这里就会出现你的专属推荐",
                        color = Color.White.copy(alpha = 0.88f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.weight(1f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                                .padding(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Text(
                                if (recommend.isNotEmpty()) "播放全部" else "去搜索",
                                color = Coral,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (recommend.isNotEmpty()) {
                            Spacer(Modifier.width(12.dp))
                            Text("共 ${recommend.size} 首", color = Color.White.copy(alpha = 0.85f), fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }

        // 猜你喜欢：两列大卡片
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("猜你喜欢", trailing = if (recommend.isNotEmpty()) "${recommend.size} 首" else null)
                if (recommend.isEmpty()) {
                    EmptyHintCard("还没有喜欢的歌，搜索并收藏几首吧") { onOpenSearch() }
                } else {
                    recommend.take(6).chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { song ->
                                SongBigCard(
                                    song = song,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val index = recommend.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                                        onPlay(recommend, index)
                                    },
                                    onMore = { onSongMore(song) }
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // 热门推荐：两列文字大卡片
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("热门推荐")
                searchHotWords.take(6).chunked(2).forEachIndexed { rowIndex, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEachIndexed { colIndex, word ->
                            HotWordCard(
                                index = rowIndex * 2 + colIndex + 1,
                                word = word,
                                modifier = Modifier.weight(1f),
                                onClick = { onSearchWord(word) }
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // 最近播放：横向大卡片
        if (history.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle("最近播放")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        history.take(8).forEachIndexed { index, song ->
                            SongBigCard(
                                song = song,
                                modifier = Modifier.width(142.dp),
                                onClick = { onPlay(history, index) },
                                onMore = { onSongMore(song) }
                            )
                        }
                    }
                }
            }
        }

        // 音源状态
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
    }
}

@Composable
private fun SectionTitle(title: String, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, color = TextMuted, fontSize = 12.5.sp)
    }
}

@Composable
private fun SongBigCard(
    song: Song,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onMore: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .surfaceCard(RoundedCornerShape(24.dp), elevation = 4.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        CoverArt(song = song, modifier = Modifier.fillMaxWidth().aspectRatio(1f), shape = RoundedCornerShape(18.dp))
        Spacer(Modifier.height(9.dp))
        Text(
            song.name,
            color = TextPrimary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                song.singer,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (onMore != null) {
                Box(
                    modifier = Modifier.size(24.dp).clip(CircleShape).clickable(onClick = onMore),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "更多", tint = TextMuted, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun HotWordCard(index: Int, word: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .surfaceCard(RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Column {
            Text("#%02d".format(index), color = Coral, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(word, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun EmptyHintCard(text: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .surfaceCard(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text, color = TextSecondary, fontSize = 13.5.sp)
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(Coral, CoralGradient.last())))
                .padding(horizontal = 22.dp, vertical = 9.dp)
        ) {
            Text("去搜索", color = OnAccent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ───────────────────────── 搜索页 ─────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeSearchPage(
    viewModel: AppViewModel,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    topPad: Dp,
    bottomPad: Dp
) {
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val platform by viewModel.searchPlatform.collectAsStateWithLifecycle()
    val results by viewModel.searchResults.collectAsStateWithLifecycle()
    val loading by viewModel.searchLoading.collectAsStateWithLifecycle()
    val error by viewModel.searchError.collectAsStateWithLifecycle()
    val total by viewModel.searchTotal.collectAsStateWithLifecycle()
    val hasMore by viewModel.searchHasMore.collectAsStateWithLifecycle()
    val history by viewModel.searchHistory.collectAsStateWithLifecycle()
    val focusRequest by viewModel.searchFocusRequest.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()

    val platforms = remember { listOf("all" to "综合") + Platform.searchable.map { it.key to it.label } }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) runCatching { focusRequester.requestFocus() }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPad, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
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
                        Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(26.dp)).padding(16.dp)
                    ) {
                        Text("搜索失败", color = Danger, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(error ?: "", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
            item {
                Column(
                    Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(26.dp)).padding(16.dp)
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
                        Modifier.fillMaxWidth().surfaceCard(RoundedCornerShape(26.dp)).padding(16.dp)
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

// ───────────────────────── 外观设置 ─────────────────────────

@Composable
private fun AppearancePage(viewModel: AppViewModel) {
    val style by viewModel.uiStyle.collectAsStateWithLifecycle()
    val liquidGlass by viewModel.liquidGlass.collectAsStateWithLifecycle()
    val capsuleDock by viewModel.capsuleDock.collectAsStateWithLifecycle()

    LazyColumn(
        contentPadding = rememberPageContentPadding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 28.dp),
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
            MSection("悬浮底栏") {
                val coui = style == UiStyle.COUI
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("悬浮底栏", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (coui) "COUI 的底部导航固定使用悬浮胶囊样式"
                            else "底栏变为悬浮胶囊，可左右拖动切换页面；关闭后恢复通栏底栏",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = coui || capsuleDock,
                        enabled = !coui,
                        onCheckedChange = { viewModel.setCapsuleDock(it) }
                    )
                }
                MDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("悬浮底栏液态玻璃", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "只改变悬浮底栏与顶栏的材质：Android 13+ 实时模糊与折射（Material 用 AndroidLiquidGlass，Miuix / COUI 用组件库原生模糊），其余版本纯色降级；不改变页面背景、卡片与配色",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = liquidGlass,
                        enabled = isGlassRuntimeSupported(),
                        onCheckedChange = { viewModel.setLiquidGlass(it) }
                    )
                }
            }
        }
    }
}
