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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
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
import com.smusic.app.data.Playlist
import com.smusic.app.data.Quality
import com.smusic.app.data.ResolveMode
import com.smusic.app.data.Song
import com.smusic.app.data.UiStyle
import com.smusic.app.data.formatSize
import com.smusic.app.player.PlayerUiState
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults as MiuixButtonDefaults
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.TabRow as MiuixTabRow
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField as MiuixTextField
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet as MiuixBottomSheet
import top.yukonga.miuix.kmp.preference.ArrowPreference as MiuixArrowPreference
import top.yukonga.miuix.kmp.preference.RadioButtonPreference as MiuixRadioPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference as MiuixSwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

/**
 * Miuix 专属界面：整套界面（Scaffold / 大标题折叠顶栏 / 通栏底栏 / 卡片 / 输入框 / 按钮 /
 * 偏好项 / 底部弹层）全部由真实 Miuix（HyperOS）组件库搭建，而不是换色主题。
 */
@Composable
fun MiuixApp(viewModel: AppViewModel, onPlay: (List<Song>, Int) -> Unit, onOpenPlayer: () -> Unit) {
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
        AppLog.log("ui", "Miuix 切换标签 -> ${item.key}")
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
    val onBack: (() -> Unit)? = when {
        openedPlaylistId != null -> { { openedPlaylistId = null } }
        tab == MainTab.MINE && minePage != "home" -> { { minePage = "home" } }
        else -> null
    }

    val colors = MiuixTheme.colorScheme
    val floating = IsFloatingDock
    val backdrop = rememberGlassBackdrop(colors.surface)
    val scrollBehavior = MiuixScrollBehavior()
    val listScroll = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    val hasMiniPlayer = playerState.currentSong != null
    // 悬浮底栏模式下为底部浮层（迷你播放条 + 胶囊底栏）预留的占位高度
    val bottomReserve = 76.dp + if (hasMiniPlayer) 70.dp else 0.dp

    Box(Modifier.fillMaxSize().background(colors.surface)) {
        MiuixScaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.surface,
            topBar = {
                // 按 legado 的 Miuix 实现：原生单行小顶栏（不传 subtitle），玻璃开启时顶栏透明、
                // 由 MiuixBlurredTopBar 在背后做顶部渐进模糊
                MiuixBlurredTopBar(
                    backdrop = backdrop,
                    tint = colors.surface,
                    scrollBehavior = scrollBehavior
                ) {
                    MiuixTopAppBar(
                        title = title,
                        scrollBehavior = scrollBehavior,
                        color = if (backdrop != null) Color.Transparent else colors.surface,
                        titleColor = colors.onSurface,
                        navigationIcon = {
                            if (onBack != null) {
                                MiuixIconButton(onClick = onBack) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "返回",
                                        tint = colors.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            Box(Modifier.padding(end = 16.dp)) { LogoMark(30.dp) }
                        }
                    )
                }
            },
            bottomBar = {
                if (!floating) {
                    // 按 legado 的 Miuix 实现：原生 MiuixNavigationBar
                    Column {
                        if (hasMiniPlayer) {
                            Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                                MiuixMiniPlayer(
                                    state = playerState,
                                    onOpen = onOpenPlayer,
                                    onToggle = { viewModel.togglePlayPause() },
                                    onNext = { viewModel.next() }
                                )
                            }
                        }
                        MiuixNavigationBar(color = colors.surface) {
                            MainTab.entries.forEach { item ->
                                MiuixNavigationBarItem(
                                    selected = item == tab,
                                    onClick = { selectTab(item) },
                                    icon = item.icon,
                                    label = item.label
                                )
                            }
                        }
                    }
                } else {
                    // 悬浮底栏模式下底栏由浮层绘制，这里只预留等高占位，内容不会被遮挡
                    Column {
                        Spacer(Modifier.navigationBarsPadding())
                        Spacer(Modifier.height(bottomReserve))
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize()) {
                // 页面内容录制成玻璃采样源（背景色即 Miuix 原生 surface），供顶栏 / 悬浮底栏实时采样；
                // 内容不再被 Scaffold padding 顶到栏下：由 LocalPageBarInsets 让各页列表用 contentPadding 避让，
                // 滚动时内容会从透明顶栏 / 悬浮底栏后面经过，模糊才采得到真实内容。
                Box(Modifier.fillMaxSize().glassBackdropSource(backdrop)) {
                    CompositionLocalProvider(
                        LocalPageBarInsets provides PaddingValues(
                            top = padding.calculateTopPadding(),
                            bottom = padding.calculateBottomPadding()
                        )
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            when (tab) {
                                MainTab.DISCOVER -> MiuixDiscover(
                                    viewModel = viewModel,
                                    listModifier = listScroll,
                                    onPlay = onPlay,
                                    onSongMore = { menuSong = it },
                                    onOpenSources = openSources
                                )

                                MainTab.LIBRARY -> {
                                    if (openedPlaylist != null) {
                                        MiuixPlaylistDetail(
                                            playlist = openedPlaylist,
                                            playerState = playerState,
                                            listModifier = listScroll,
                                            onPlay = onPlay,
                                            onRemove = { song -> viewModel.removeFromPlaylist(openedPlaylist.id, song.id) },
                                            onDelete = {
                                                viewModel.deletePlaylist(openedPlaylist.id)
                                                openedPlaylistId = null
                                            },
                                            onOpenSearch = openSearch
                                        )
                                    } else {
                                        MiuixLibrary(
                                            viewModel = viewModel,
                                            tab = libraryTab,
                                            onTabChange = { libraryTab = it },
                                            listModifier = listScroll,
                                            onPlay = onPlay,
                                            onSongMore = { menuSong = it },
                                            onOpenSearch = openSearch,
                                            onOpenPlaylist = { openedPlaylistId = it }
                                        )
                                    }
                                }

                                MainTab.LOCAL -> MiuixLocal(
                                    viewModel = viewModel,
                                    listModifier = listScroll,
                                    onPlay = onPlay,
                                    onSongMore = { menuSong = it }
                                )

                                MainTab.MINE -> when (minePage) {
                                    "settings" -> MiuixSettings(
                                        viewModel = viewModel,
                                        listModifier = listScroll,
                                        onOpenSources = { minePage = "sources" },
                                        onOpenAbout = { minePage = "about" }
                                    )

                                    "sources" -> MiuixSources(
                                        viewModel = viewModel,
                                        listModifier = listScroll
                                    )

                                    "about" -> MiuixAboutPage(listModifier = listScroll)

                                    else -> MiuixMine(
                                        viewModel = viewModel,
                                        listModifier = listScroll,
                                        onOpenSettings = { minePage = "settings" },
                                        onOpenSources = { minePage = "sources" },
                                        onOpenAbout = { minePage = "about" }
                                    )
                                }
                        }
                    }
                }
            }
                // Miuix 底部弹层：歌曲菜单（位于采样源之外，避免玻璃采样自引用）
                if (menuSong != null) {
                    val song = menuSong!!
                    MiuixSongSheet(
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
            }
        }

        // 底部浮层：迷你播放条 + 悬浮胶囊底栏（盖在预留的底部区域上，不改页面背景）
        if (floating) {
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                if (hasMiniPlayer) {
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        MiuixMiniPlayer(
                            state = playerState,
                            onOpen = onOpenPlayer,
                            onToggle = { viewModel.togglePlayPause() },
                            onNext = { viewModel.next() }
                        )
                    }
                }
                if (backdrop?.miuix != null) {
                    // 按 legado 的 HyperOS 4 路径：底栏玻璃直接用 Miuix 原生 GlassNavigationBar
                    // （自带玻璃胶囊材质、指示器与选中动效），采样源是整页内容
                    val selectedIndex = MainTab.entries.indexOf(tab).coerceAtLeast(0)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp)
                    ) {
                        GlassNavigationBar(
                            items = MainTab.entries.map { item ->
                                GlassNavigationItem(
                                    icon = item.icon,
                                    label = item.label,
                                    contentDescription = item.label
                                )
                            },
                            selectedIndex = selectedIndex,
                            onSelect = { index ->
                                MainTab.entries.getOrNull(index)?.let { selectTab(it) }
                            },
                            backdrop = backdrop.miuix,
                            modifier = Modifier.fillMaxWidth(),
                            defaultWindowInsetsPadding = false,
                            height = 64.dp,
                            alpha = 0.66f,
                            material = GlassNavigationBarDefaults.material().copy(blurRadius = 12.dp),
                            selectedColor = colors.primary
                        )
                    }
                } else {
                    CapsuleDock(
                        selected = tab,
                        onSelect = selectTab,
                        backdrop = backdrop,
                        surfaceColor = colors.surface,
                        itemColor = colors.onSurface,
                        mutedColor = colors.onSurfaceVariantSummary
                    )
                }
            }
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

// ───────────────────────── Miuix 组件封装 ─────────────────────────

@Composable
private fun MiuixMiniPlayer(
    state: PlayerUiState,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit
) {
    val song = state.currentSong ?: return
    val colors = MiuixTheme.colorScheme
    MiuixGlassCard(
        modifier = Modifier.fillMaxWidth().height(62.dp),
        cornerRadius = 16.dp,
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArt(song = song, modifier = Modifier.size(46.dp), shape = RoundedCornerShape(10.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(song.name, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(song.singer, color = colors.onSurfaceVariantSummary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            MiuixIconButton(onClick = onToggle) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                    tint = colors.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
            MiuixIconButton(onClick = onNext) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "下一首",
                    tint = colors.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MiuixSongSheet(
    song: Song,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val colors = MiuixTheme.colorScheme
    MiuixBottomSheet(
        show = true,
        title = song.name,
        onDismissRequest = onDismiss
    ) {
        Column(Modifier.padding(bottom = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArt(song = song, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(10.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.singer, color = colors.onSurfaceVariantSummary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            MiuixArrowPreference(title = "播放", startAction = { Icon(Icons.Rounded.PlayArrow, null, tint = colors.primary, modifier = Modifier.size(21.dp)) }, onClick = onPlay)
            MiuixArrowPreference(
                title = if (isFavorite) "取消收藏" else "收藏",
                startAction = {
                    Icon(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        null,
                        tint = if (isFavorite) colors.error else colors.primary,
                        modifier = Modifier.size(21.dp)
                    )
                },
                onClick = onToggleFavorite
            )
            MiuixArrowPreference(
                title = "添加到歌单",
                startAction = {
                    Icon(
                        Icons.AutoMirrored.Rounded.PlaylistAdd,
                        null,
                        tint = colors.primary,
                        modifier = Modifier.size(21.dp)
                    )
                },
                onClick = onAddToPlaylist
            )
        }
    }
}

@Composable
private fun MiuixSongRow(
    song: Song,
    index: Int? = null,
    isCurrent: Boolean = false,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    val colors = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (index != null) {
            Text(
                index.toString(),
                color = if (isCurrent) colors.primary else colors.onSurfaceVariantSummary,
                fontSize = 13.sp,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.width(24.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        CoverArt(song = song, modifier = Modifier.size(46.dp), shape = RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.name,
                color = if (isCurrent) colors.primary else colors.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                song.singer,
                color = colors.onSurfaceVariantSummary,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        song.qualityBadge?.let { SoftChip(it, colors.primary) }
        MiuixIconButton(onClick = onMore) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "更多", tint = colors.onSurfaceVariantSummary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun MiuixEmpty(title: String, subtitle: String, action: (@Composable () -> Unit)? = null) {
    val colors = MiuixTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 46.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = colors.onSurfaceVariantSummary, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 19.sp)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

@Composable
private fun MiuixPrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    MiuixButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        cornerRadius = 14.dp,
        colors = MiuixButtonDefaults.buttonColorsPrimary(),
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(text, color = colors.onPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ───────────────────────── 推荐 ─────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MiuixDiscover(
    viewModel: AppViewModel,
    listModifier: Modifier,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenSources: () -> Unit
) {
    val colors = MiuixTheme.colorScheme
    val query by viewModel.searchQuery.collectAsStateWithLifecycle()
    val platform by viewModel.searchPlatform.collectAsStateWithLifecycle()
    val results by viewModel.searchResults.collectAsStateWithLifecycle()
    val loading by viewModel.searchLoading.collectAsStateWithLifecycle()
    val error by viewModel.searchError.collectAsStateWithLifecycle()
    val total by viewModel.searchTotal.collectAsStateWithLifecycle()
    val hasMore by viewModel.searchHasMore.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val platforms = remember { listOf("all" to "综合") + Platform.searchable.map { it.key to it.label } }
    val recommend = remember(favorites, history) { (favorites + history).distinctBy { it.id } }
    val showingResults = results.isNotEmpty() || loading || error != null

    LazyColumn(
        modifier = listModifier.fillMaxSize(),
        contentPadding = rememberPageContentPadding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                MiuixTextField(
                    value = query,
                    onValueChange = { viewModel.onSearchQueryChange(it.take(60)) },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 16.dp,
                    label = "搜索歌曲、歌手、专辑",
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.onSurfaceVariantSummary, modifier = Modifier.size(19.dp))
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            MiuixIconButton(onClick = { viewModel.clearSearch() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "清空", tint = colors.onSurfaceVariantSummary, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                )
                Spacer(Modifier.width(10.dp))
                MiuixPrimaryButton(text = "搜索") { viewModel.submitSearch() }
            }
        }

        if (showingResults) {
            item {
                MiuixTabRow(
                    tabs = platforms.map { it.second },
                    selectedTabIndex = platforms.indexOfFirst { it.first == platform }.coerceAtLeast(0),
                    onTabSelected = { index -> viewModel.selectPlatform(platforms[index].first) },
                    modifier = Modifier.padding(vertical = 2.dp)
                )
            }
            if (error != null) {
                item {
                    MiuixGlassCard(cornerRadius = 16.dp) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("搜索失败", color = colors.error, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(error ?: "", color = colors.onSurfaceVariantSummary, fontSize = 13.sp, lineHeight = 19.sp)
                        }
                    }
                }
            }
            if (results.isNotEmpty()) {
                item {
                    Text(
                        "找到 ${if (total > results.size) "$total " else ""}首歌曲",
                        color = colors.onSurfaceVariantSummary,
                        fontSize = 12.5.sp
                    )
                }
            }
            itemsIndexed(results, key = { _, s -> s.id }) { index, song ->
                MiuixSongRow(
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
                        Text("搜索中…", color = colors.onSurfaceVariantSummary, fontSize = 13.sp)
                    }
                }
            }
            if (hasMore && !loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                        MiuixTextButton(text = "加载更多", onClick = { viewModel.loadMore() })
                    }
                }
            }
        } else {
            if (searchHistory.isNotEmpty()) {
                item {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("最近搜索", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(
                                "清空",
                                color = colors.primary,
                                fontSize = 13.sp,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { viewModel.clearSearchHistory() }.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            searchHistory.forEach { word -> MiuixTag(word, colors.surfaceContainerHigh, colors.onSurface) { viewModel.submitSearch(word, platform) } }
                        }
                    }
                }
            }

            // 每日推荐大卡片
            item {
                MiuixGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    insideMargin = PaddingValues(0.dp),
                    onClick = {
                        if (recommend.isNotEmpty()) onPlay(recommend, 0) else viewModel.toast("收藏或播放几首歌，这里就会出现你的专属推荐")
                    }
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .background(Brush.linearGradient(listOf(colors.primary, colors.primary.copy(alpha = 0.72f))))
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
                            Text("每日推荐", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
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
                                    Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Color.White)
                                        .padding(horizontal = 18.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        if (recommend.isNotEmpty()) "播放全部" else "去搜索",
                                        color = colors.primary,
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
            }

            // 猜你喜欢：两列大卡片
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("猜你喜欢", color = colors.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (recommend.isNotEmpty()) {
                            Text("${recommend.size} 首", color = colors.onSurfaceVariantSummary, fontSize = 12.5.sp)
                        }
                    }
                    if (recommend.isEmpty()) {
                        MiuixGlassCard(cornerRadius = 18.dp) {
                            Column(
                                Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("还没有喜欢的歌，搜索并收藏几首吧", color = colors.onSurfaceVariantSummary, fontSize = 13.5.sp)
                            }
                        }
                    } else {
                        recommend.take(6).chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { song ->
                                    MiuixSongCard(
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("热门推荐", color = colors.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    searchHotWords.take(6).chunked(2).forEachIndexed { rowIndex, pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEachIndexed { colIndex, word ->
                                MiuixGlassCard(
                                    modifier = Modifier.weight(1f),
                                    cornerRadius = 18.dp,
                                    onClick = { viewModel.submitSearch(word, platform) }
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                        Text("#%02d".format(rowIndex * 2 + colIndex + 1), color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(4.dp))
                                        Text(word, color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // 最近播放：横向大卡片
            if (history.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("最近播放", color = colors.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            history.take(8).forEachIndexed { index, song ->
                                MiuixSongCard(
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
                MiuixGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp, onClick = onOpenSources) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(colors.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("音源状态", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(3.dp))
                            Text(status, color = colors.onSurfaceVariantSummary, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text("管理", color = colors.primary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiuixSongCard(
    song: Song,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    val colors = MiuixTheme.colorScheme
    MiuixGlassCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        insideMargin = PaddingValues(0.dp),
        onClick = onClick
    ) {
        Column(Modifier.fillMaxWidth().padding(8.dp)) {
            CoverArt(song = song, modifier = Modifier.fillMaxWidth().aspectRatio(1f), shape = RoundedCornerShape(12.dp))
            Spacer(Modifier.height(7.dp))
            Text(
                song.name,
                color = colors.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    song.singer,
                    color = colors.onSurfaceVariantSummary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier.size(24.dp).clip(CircleShape).clickable(onClick = onMore),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "更多", tint = colors.onSurfaceVariantSummary, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun MiuixTag(text: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, color = fg, fontSize = 13.5.sp)
    }
}

// ───────────────────────── 资料库 ─────────────────────────

@Composable
private fun MiuixLibrary(
    viewModel: AppViewModel,
    tab: Int,
    onTabChange: (Int) -> Unit,
    listModifier: Modifier,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPlaylist: (String) -> Unit
) {
    val colors = MiuixTheme.colorScheme
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val labels = listOf("收藏 ${favorites.size}", "最近 ${history.size}", "歌单 ${playlists.size}")

    Column(Modifier.fillMaxSize()) {
        MiuixTabRow(
            tabs = labels,
            selectedTabIndex = tab,
            onTabSelected = onTabChange,
            modifier = Modifier.padding(top = pageBarTopInset()).padding(horizontal = 12.dp, vertical = 4.dp)
        )
        when (tab) {
            0 -> if (favorites.isEmpty()) {
                MiuixEmpty("还没有收藏的歌曲", "在歌曲菜单里点“收藏”，喜欢的歌会出现在这里") {
                    MiuixPrimaryButton("去发现音乐", onClick = onOpenSearch)
                }
            } else {
                LazyColumn(modifier = listModifier.fillMaxSize(), contentPadding = rememberPageContentPadding(bottom = 28.dp)) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            MiuixPrimaryButton("播放全部") { onPlay(favorites, 0) }
                        }
                    }
                    itemsIndexed(favorites, key = { _, s -> s.id }) { index, song ->
                        MiuixSongRow(
                            song = song,
                            index = index + 1,
                            isCurrent = playerState.currentSong?.id == song.id,
                            onClick = { onPlay(favorites, index) },
                            onMore = { onSongMore(song) }
                        )
                    }
                }
            }

            1 -> if (history.isEmpty()) {
                MiuixEmpty("还没有播放记录", "播放过的歌曲会自动记录在这里") {
                    MiuixPrimaryButton("去发现音乐", onClick = onOpenSearch)
                }
            } else {
                LazyColumn(modifier = listModifier.fillMaxSize(), contentPadding = rememberPageContentPadding(bottom = 28.dp)) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            MiuixPrimaryButton("播放全部") { onPlay(history, 0) }
                            Spacer(Modifier.weight(1f))
                            MiuixTextButton(text = "清空记录", onClick = { viewModel.clearHistory() })
                        }
                    }
                    itemsIndexed(history, key = { _, s -> s.id }) { index, song ->
                        MiuixSongRow(
                            song = song,
                            index = index + 1,
                            isCurrent = playerState.currentSong?.id == song.id,
                            onClick = { onPlay(history, index) },
                            onMore = { onSongMore(song) }
                        )
                    }
                }
            }

            else -> LazyColumn(modifier = listModifier.fillMaxSize(), contentPadding = rememberPageContentPadding(start = 16.dp, end = 16.dp, bottom = 28.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("我的歌单", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        MiuixPrimaryButton("新建歌单") { creating = true; newName = "" }
                    }
                }
                if (playlists.isEmpty()) {
                    item { MiuixEmpty("还没有歌单", "新建一个歌单，把喜欢的歌整理到一起") }
                }
                items(playlists, key = { it.id }) { playlist ->
                    MiuixGlassCard(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        cornerRadius = 16.dp,
                        onClick = { onOpenPlaylist(playlist.id) }
                    ) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Brush.linearGradient(listOf(colors.primary, colors.primary.copy(alpha = 0.7f)))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(playlist.name.take(1), color = colors.onPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(playlist.name, color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(2.dp))
                                Text("${playlist.songs.size} 首歌曲", color = colors.onSurfaceVariantSummary, fontSize = 12.5.sp)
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
            containerColor = colors.surface,
            shape = RoundedCornerShape(22.dp),
            title = { Text("新建歌单", color = colors.onSurface) },
            text = {
                MiuixTextField(value = newName, onValueChange = { newName = it.take(30) }, label = "歌单名称", modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                MiuixTextButton(text = "创建", onClick = {
                    val name = newName.trim()
                    if (name.isNotEmpty()) {
                        viewModel.createPlaylist(name)
                        creating = false
                    }
                })
            },
            dismissButton = { MiuixTextButton(text = "取消", onClick = { creating = false }) }
        )
    }
}

@Composable
private fun MiuixPlaylistDetail(
    playlist: Playlist,
    playerState: PlayerUiState,
    listModifier: Modifier,
    onPlay: (List<Song>, Int) -> Unit,
    onRemove: (Song) -> Unit,
    onDelete: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val colors = MiuixTheme.colorScheme
    if (playlist.songs.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            MiuixEmpty("歌单里还没有歌曲", "去发现页搜索歌曲，在歌曲菜单里添加到这个歌单") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiuixPrimaryButton("去发现音乐", onClick = onOpenSearch)
                    MiuixTextButton(text = "删除歌单", onClick = onDelete)
                }
            }
        }
        return
    }
    LazyColumn(modifier = listModifier.fillMaxSize(), contentPadding = rememberPageContentPadding(bottom = 28.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                MiuixPrimaryButton("播放全部") { onPlay(playlist.songs, 0) }
                Spacer(Modifier.weight(1f))
                MiuixTextButton(text = "删除歌单", onClick = onDelete)
            }
        }
        itemsIndexed(playlist.songs, key = { _, s -> s.id }) { index, song ->
            MiuixSongRow(
                song = song,
                index = index + 1,
                isCurrent = playerState.currentSong?.id == song.id,
                onClick = { onPlay(playlist.songs, index) },
                onMore = { onRemove(song) }
            )
        }
    }
}

// ───────────────────────── 本地 ─────────────────────────

@Composable
private fun MiuixLocal(
    viewModel: AppViewModel,
    listModifier: Modifier,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit
) {
    val colors = MiuixTheme.colorScheme
    val local = rememberLocalState()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    if (!local.granted) {
        Column(Modifier.fillMaxSize()) {
            MiuixEmpty("需要读取音频权限", "授权后即可扫描并播放本机存储中的音乐文件，扫描过程完全在本地完成") {
                MiuixPrimaryButton("授权访问") { local.requestPermission() }
            }
        }
        return
    }
    val songs = local.filtered
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = pageBarTopInset()).padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiuixTextField(
                value = local.query,
                onValueChange = { local.query = it.take(40) },
                modifier = Modifier.weight(1f),
                cornerRadius = 16.dp,
                label = "在本地音乐中搜索",
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = colors.onSurfaceVariantSummary, modifier = Modifier.size(19.dp)) }
            )
            Spacer(Modifier.width(8.dp))
            MiuixIconButton(onClick = { local.reloadKey++ }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "重新扫描", tint = colors.primary, modifier = Modifier.size(22.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (local.loading) "正在扫描本机音频…" else "共 ${songs.size} 首本地歌曲",
                color = colors.onSurfaceVariantSummary,
                fontSize = 12.5.sp,
                modifier = Modifier.weight(1f)
            )
            if (songs.isNotEmpty()) {
                MiuixTextButton(text = "播放全部", onClick = { onPlay(songs, 0) })
            }
        }
        if (songs.isEmpty() && !local.loading) {
            MiuixEmpty("没有找到本地音乐", "请确认设备中存有音频文件，或点击右上角重新扫描")
        } else {
            LazyColumn(modifier = listModifier.fillMaxSize(), contentPadding = rememberPageContentPadding(bottom = 28.dp)) {
                itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
                    MiuixSongRow(
                        song = song,
                        index = index + 1,
                        isCurrent = playerState.currentSong?.id == song.id,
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
private fun MiuixMine(
    viewModel: AppViewModel,
    listModifier: Modifier,
    onOpenSettings: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val colors = MiuixTheme.colorScheme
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
        modifier = listModifier.fillMaxSize(),
        contentPadding = rememberPageContentPadding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MiuixGlassCard(cornerRadius = 16.dp) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    LogoMark(54.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("S-Music", color = colors.onSurface, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        Text("$APP_VERSION · 个人音乐播放器", color = colors.onSurfaceVariantSummary, fontSize = 12.5.sp)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("收藏" to favorites.size, "最近" to history.size, "歌单" to playlists.size).forEach { (label, value) ->
                    MiuixGlassCard(modifier = Modifier.weight(1f), cornerRadius = 16.dp) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(value.toString(), color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text(label, color = colors.onSurfaceVariantSummary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item {
            MiuixGlassCard(cornerRadius = 16.dp, insideMargin = PaddingValues(0.dp)) {
                MiuixArrowPreference(title = "设置", summary = "界面风格、液态玻璃、解析策略与诊断", onClick = onOpenSettings)
                MiuixArrowPreference(title = "音源管理", summary = engineName, onClick = onOpenSources)
                MiuixArrowPreference(title = "关于", summary = APP_VERSION, onClick = onOpenAbout)
            }
        }
        item {
            Text(
                "S-Music 兼容落雪音乐（LX Music）自定义音源，内置直连解析；请尊重版权，仅供个人学习交流使用。",
                color = colors.onSurfaceVariantSummary,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

// ───────────────────────── 设置 ─────────────────────────

@Composable
private fun MiuixSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        MiuixSmallTitle(text = title)
        MiuixGlassCard(cornerRadius = 16.dp, insideMargin = PaddingValues(0.dp)) { content() }
    }
}

@Composable
private fun MiuixSettings(
    viewModel: AppViewModel,
    listModifier: Modifier,
    onOpenSources: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val context = LocalContext.current
    val colors = MiuixTheme.colorScheme
    val style by viewModel.uiStyle.collectAsStateWithLifecycle()
    val liquidGlass by viewModel.liquidGlass.collectAsStateWithLifecycle()
    val capsuleDock by viewModel.capsuleDock.collectAsStateWithLifecycle()
    val resolveMode by viewModel.resolveMode.collectAsStateWithLifecycle()
    val allowMatch by viewModel.allowMatch.collectAsStateWithLifecycle()
    val defaultQuality by viewModel.defaultQuality.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val diag = remember { DiagState() }
    val reports = remember(diag.refresh) { CrashLogger.listReports() }
    val runLog = remember(diag.refresh) { AppLog.tailFile(120) }
    val diagDir = remember { CrashLogger.internalDir() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .then(listModifier)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
    ) {
        MiuixSection("界面风格 · 三套专属界面") {
            UiStyle.entries.forEach { item ->
                MiuixRadioPreference(
                    title = item.label,
                    summary = item.desc,
                    selected = style == item,
                    onClick = { viewModel.setUiStyle(item) }
                )
            }
        }
        MiuixSection("材质") {
            MiuixSwitchPreference(
                title = "悬浮底栏液态玻璃",
                summary = "只改变悬浮底栏与顶栏的材质：Android 13+ 用 Miuix 原生模糊 + 胶囊透镜，其余版本纯色降级；不改变页面背景、卡片与配色",
                checked = liquidGlass,
                enabled = isGlassRuntimeSupported(),
                onCheckedChange = { viewModel.setLiquidGlass(it) }
            )
            MiuixSwitchPreference(
                title = "悬浮底栏",
                summary = if (style == UiStyle.COUI) "COUI 的底部导航固定使用悬浮胶囊样式"
                else "底栏变为悬浮胶囊，可左右拖动切换页面；关闭后恢复通栏底栏",
                checked = style == UiStyle.COUI || capsuleDock,
                enabled = style != UiStyle.COUI,
                onCheckedChange = { viewModel.setCapsuleDock(it) }
            )
        }
        MiuixSection("播放与解析") {
            ResolveMode.entries.forEach { mode ->
                MiuixRadioPreference(
                    title = mode.label,
                    summary = mode.desc,
                    selected = resolveMode == mode,
                    onClick = { viewModel.setResolveMode(mode) }
                )
            }
            MiuixSwitchPreference(
                title = "跨平台匹配",
                summary = "当前平台取链失败时，自动匹配其他平台的同一首歌",
                checked = allowMatch,
                onCheckedChange = { viewModel.setAllowMatch(it) }
            )
        }
        MiuixSection("默认音质") {
            Quality.order.forEach { q ->
                MiuixRadioPreference(
                    title = q.label,
                    summary = if (defaultQuality == q) "当前默认音质" else "",
                    selected = defaultQuality == q,
                    onClick = { viewModel.setQuality(q) }
                )
            }
        }
        MiuixSection("音源") {
            val status = when (val s = engineState) {
                is EngineState.Ready -> "已启用：${s.name}"
                is EngineState.Loading -> "正在启用：${s.name}"
                is EngineState.Error -> "启用失败：${s.message}"
                else -> "尚未启用音源"
            }
            MiuixArrowPreference(title = "音源管理", summary = status, onClick = onOpenSources)
        }
        MiuixSection("数据管理") {
            MiuixArrowPreference(title = "清空最近播放", summary = "删除全部播放记录", onClick = { viewModel.clearHistory() })
            MiuixArrowPreference(title = "清空搜索历史", summary = "删除全部搜索记录", onClick = { viewModel.clearSearchHistory() })
            MiuixArrowPreference(title = "清空歌词缓存", summary = "删除已缓存的歌词文件", onClick = { viewModel.clearLyricCache() })
        }
        MiuixSection("诊断日志") {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("崩溃与异常退出报告", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    Text("共 ${reports.size} 份，点击可导出分享", color = colors.onSurfaceVariantSummary, fontSize = 12.5.sp)
                }
                MiuixIconButton(onClick = { diag.refresh++ }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = colors.onSurfaceVariantSummary, modifier = Modifier.size(20.dp))
                }
            }
            if (reports.isEmpty()) {
                Text("暂无崩溃报告", color = colors.onSurfaceVariantSummary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            } else {
                reports.take(6).forEach { report ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { CrashLogger.shareReport(context, report.file) }.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(report.title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("${report.timeText} · ${formatSize(report.size)}", color = colors.onSurfaceVariantSummary, fontSize = 12.sp)
                        }
                        MiuixIconButton(onClick = {
                            CrashLogger.deleteReport(context, report.file)
                            diag.refresh++
                        }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = colors.onSurfaceVariantSummary, modifier = Modifier.size(19.dp))
                        }
                    }
                }
                Row(Modifier.padding(horizontal = 10.dp, vertical = 2.dp)) {
                    MiuixTextButton(text = "导出全部", onClick = {
                        reports.forEach { CrashLogger.shareReport(context, it.file) }
                        diag.refresh++
                    })
                    MiuixTextButton(text = "清空报告", onClick = {
                        CrashLogger.clearReports(context)
                        diag.refresh++
                    })
                }
            }
            MiuixArrowPreference(
                title = "运行日志",
                summary = if (diag.showRunLog) "点击收起" else "点击展开最近 120 行",
                onClick = { diag.showRunLog = !diag.showRunLog }
            )
            if (diag.showRunLog) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text(
                        runLog.ifBlank { "暂无运行日志" },
                        color = colors.onSurfaceVariantSummary,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                    )
                    Spacer(Modifier.height(8.dp))
                    Row {
                        MiuixTextButton(text = "导出运行日志", onClick = {
                            if (!AppLog.share(context, "导出运行日志")) viewModel.toast("暂无运行日志文件")
                        })
                        MiuixTextButton(text = "刷新", onClick = { diag.refresh++ })
                    }
                }
            }
            Text(
                "日志位置：${diagDir?.absolutePath ?: "应用私有目录/files/diagnostics"}",
                color = colors.onSurfaceVariantSummary,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
        MiuixSection("关于") {
            MiuixArrowPreference(
                title = "关于 S-Music",
                summary = "$APP_VERSION · 开源许可与诊断",
                onClick = onOpenAbout
            )
        }
    }
}

// ───────────────────────── 音源管理 ─────────────────────────

@Composable
private fun MiuixSources(viewModel: AppViewModel, listModifier: Modifier) {
    val colors = MiuixTheme.colorScheme
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val activeId by viewModel.activeSourceId.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val logs by viewModel.sourceLogs.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val state = rememberSourceState(viewModel)
    val activeSource = sources.firstOrNull { it.id == activeId }

    LazyColumn(
        modifier = listModifier.fillMaxSize(),
        contentPadding = rememberPageContentPadding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MiuixGlassCard(cornerRadius = 16.dp) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("当前音源", color = colors.onSurfaceVariantSummary, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(activeSource?.name ?: "未启用", color = colors.onSurface, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    val status = when (val s = engineState) {
                        is EngineState.Ready -> "运行中 · 支持 ${s.supported.keys.joinToString(" / ") { Platform.labelOf(it) }.ifBlank { "未知平台" }}"
                        is EngineState.Loading -> "正在初始化脚本…"
                        is EngineState.Error -> "初始化失败：${s.message}"
                        else -> "尚未启用"
                    }
                    Text(status, color = colors.onSurfaceVariantSummary, fontSize = 12.5.sp, lineHeight = 18.sp)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MiuixImportAction("文件导入", ".js 脚本", Modifier.weight(1f), !importing) { state.pickFile() }
                MiuixImportAction("链接导入", "在线地址", Modifier.weight(1f), !importing) { state.urlText = ""; state.showUrlDialog = true }
                MiuixImportAction("粘贴代码", "JS 文本", Modifier.weight(1f), !importing) { state.pasteText = ""; state.showPasteDialog = true }
            }
        }
        if (importing) {
            item {
                Text("正在下载、校验并初始化音源脚本…", color = colors.primary, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
        item {
            MiuixSmallTitle(text = "在线音源库")
            Text(
                "脚本来自开源社区项目 pdone/lx-music-source，点击即可下载并校验导入",
                color = colors.onSurfaceVariantSummary,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
            )
        }
        items(onlineSources, key = { it.name }) { src ->
            MiuixGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp, onClick = { if (!importing) viewModel.importSourceUrl(src.url) }) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(src.name, color = colors.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Spacer(Modifier.width(6.dp))
                            SoftChip(src.tag, colors.primary)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(src.desc, color = colors.onSurfaceVariantSummary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.Link, contentDescription = null, tint = colors.onSurfaceVariantSummary, modifier = Modifier.size(18.dp))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("已安装音源", color = colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("共 ${sources.size} 个", color = colors.onSurfaceVariantSummary, fontSize = 12.sp)
            }
        }
        items(sources, key = { it.id }) { source ->
            val isActive = source.id == activeId
            MiuixGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(source.name, color = colors.onSurface, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                listOfNotNull(
                                    source.version.takeIf { it.isNotBlank() }?.let { "v$it" },
                                    source.author.takeIf { it.isNotBlank() },
                                    source.description.takeIf { it.isNotBlank() }
                                ).joinToString(" · ").ifBlank { "落雪 LX 音源" },
                                color = colors.onSurfaceVariantSummary,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isActive) SoftChip("使用中", colors.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val supported = source.platformKeys()
                        if (supported.isNotEmpty()) {
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                supported.take(4).forEach { key -> PlatformBadge(key) }
                            }
                        } else Spacer(Modifier.weight(1f))
                        if (!isActive) MiuixTextButton(text = "启用", onClick = { viewModel.activateSource(source.id) })
                        if (!source.builtIn) MiuixTextButton(text = "删除", onClick = { viewModel.deleteSource(source.id) })
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth()) {
                MiuixArrowPreference(
                    title = "运行日志",
                    summary = if (state.showLogs) "共 ${logs.size} 条 · 点击收起" else "共 ${logs.size} 条 · 点击展开",
                    onClick = { state.showLogs = !state.showLogs }
                )
                if (state.showLogs) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                        if (logs.isEmpty()) {
                            Text("暂无日志，启用或导入音源后会在这里显示运行信息。", color = colors.onSurfaceVariantSummary, fontSize = 12.sp)
                        } else {
                            logs.takeLast(24).forEach { line ->
                                Text(
                                    line,
                                    color = colors.onSurfaceVariantSummary,
                                    fontSize = 10.5.sp,
                                    lineHeight = 15.sp,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    modifier = Modifier.padding(vertical = 1.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            MiuixTextButton(text = "清空日志", onClick = { viewModel.clearSourceLogs() })
                        }
                    }
                }
            }
        }
        item {
            Text(
                "请尊重版权，本应用及第三方音源仅供个人学习交流，请勿用于商业用途。",
                color = colors.onSurfaceVariantSummary,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
    SourceDialogs(state, viewModel)
}

@Composable
private fun MiuixImportAction(title: String, subtitle: String, modifier: Modifier = Modifier, enabled: Boolean, onClick: () -> Unit) {
    val colors = MiuixTheme.colorScheme
    MiuixGlassCard(modifier = modifier, cornerRadius = 16.dp, onClick = { if (enabled) onClick() }) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = if (enabled) colors.onSurface else colors.onSurfaceVariantSummary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = colors.onSurfaceVariantSummary, fontSize = 11.sp)
        }
    }
}
