package com.smusic.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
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
import io.github.suqi8.coui.kmp.basic.Button as CouiButton
import io.github.suqi8.coui.kmp.basic.ButtonDefaults as CouiButtonDefaults
import io.github.suqi8.coui.kmp.basic.COUIScrollBehavior
import io.github.suqi8.coui.kmp.basic.Card as CouiCard
import io.github.suqi8.coui.kmp.basic.CardListGroup as CouiCardListGroup
import io.github.suqi8.coui.kmp.basic.IconButton as CouiIconButton
import io.github.suqi8.coui.kmp.basic.NavigationBar as CouiNavigationBar
import io.github.suqi8.coui.kmp.basic.NavigationBarItem as CouiNavigationBarItem
import io.github.suqi8.coui.kmp.basic.Scaffold as CouiScaffold
import io.github.suqi8.coui.kmp.basic.SmallTitle as CouiSmallTitle
import io.github.suqi8.coui.kmp.basic.TextButton as CouiTextButton
import io.github.suqi8.coui.kmp.basic.TextField as CouiTextField
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.basic.TopAppBar as CouiTopAppBar
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet as CouiBottomSheet
import io.github.suqi8.coui.kmp.preference.ArrowPreference as CouiArrowPreference
import io.github.suqi8.coui.kmp.preference.PreferenceCategory as CouiPreferenceCategory
import io.github.suqi8.coui.kmp.preference.RadioButtonPreference as CouiRadioPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference as CouiSwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import java.io.File

/**
 * COUI 专属界面：整套界面（Scaffold / 滚动折叠大标题顶栏 / 通栏底栏 / 24dp 卡片 /
 * CardListGroup + PreferenceCategory 偏好项 / 输入框 / 按钮 / 底部弹层）全部由真实 COUI
 * （ColorOS 17）组件库搭建，遵循 COUI 的版式规范：设置项一律 PreferenceCategory + Card +
 * CardListGroup，不手写分隔线与行内边距。
 */
@Composable
fun CouiApp(viewModel: AppViewModel, onPlay: (List<Song>, Int) -> Unit, onOpenPlayer: () -> Unit) {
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
        AppLog.log("ui", "COUI 切换标签 -> ${item.key}")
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

    val colors = COUITheme.colorScheme
    // COUI 底部导航固定为悬浮胶囊（与 legado 的 ThemeResolver 一致）
    val floating = IsFloatingDock
    val backdrop = rememberGlassBackdrop(colors.backgroundWithCard)
    val scrollBehavior = COUIScrollBehavior()
    val listScroll = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    val hasMiniPlayer = playerState.currentSong != null
    val bottomReserve = 76.dp + if (hasMiniPlayer) 70.dp else 0.dp

    Box(Modifier.fillMaxSize().background(colors.backgroundWithCard)) {
        CouiScaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.backgroundWithCard,
            topBar = {
                // 按 legado 的 COUI 实现：原生 CouiTopAppBar 不变，玻璃开启时在后面垫一层 COUI 原生模糊
                Box(
                    Modifier.glassTopBarBackground(
                        backdrop = backdrop,
                        tint = colors.backgroundWithCard.copy(alpha = 0.62f)
                    )
                ) {
                    CouiTopAppBar(
                        title = title,
                        scrollBehavior = scrollBehavior,
                        color = if (backdrop != null) Color.Transparent else colors.backgroundWithCard,
                        titleColor = colors.labelPrimary,
                        navigationIcon = {
                            if (onBack != null) {
                                CouiIconButton(onClick = onBack) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "返回",
                                        tint = colors.labelPrimary,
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
                    // 按 legado 的 COUI 实现：原生 CouiNavigationBar
                    Column {
                        if (hasMiniPlayer) {
                            Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                                CouiMiniPlayer(
                                    state = playerState,
                                    onOpen = onOpenPlayer,
                                    onToggle = { viewModel.togglePlayPause() },
                                    onNext = { viewModel.next() }
                                )
                            }
                        }
                        CouiNavigationBar(color = colors.backgroundWithCard) {
                            MainTab.entries.forEach { item ->
                                CouiNavigationBarItem(
                                    selected = item == tab,
                                    onClick = { selectTab(item) },
                                    icon = item.icon,
                                    label = item.label
                                )
                            }
                        }
                    }
                } else {
                    // 悬浮胶囊模式下底栏由浮层绘制，这里只预留等高占位，内容不会被遮挡
                    Column {
                        Spacer(Modifier.navigationBarsPadding())
                        Spacer(Modifier.height(bottomReserve))
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize()) {
                // 页面内容录制成 COUI 玻璃采样源（背景色即 COUI 原生 backgroundWithCard）
                Box(Modifier.fillMaxSize().glassBackdropSource(backdrop)) {
                    CompositionLocalProvider(
                        LocalPageBarInsets provides PaddingValues(
                            top = padding.calculateTopPadding(),
                            bottom = padding.calculateBottomPadding()
                        )
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            when (tab) {
                                MainTab.DISCOVER -> CouiDiscover(
                                    viewModel = viewModel,
                                    listModifier = listScroll,
                                    onPlay = onPlay,
                                    onSongMore = { menuSong = it },
                                    onOpenSources = openSources
                                )

                                MainTab.LIBRARY -> {
                                    if (openedPlaylist != null) {
                                        CouiPlaylistDetail(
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
                                        CouiLibrary(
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

                                MainTab.LOCAL -> CouiLocal(
                                    viewModel = viewModel,
                                    listModifier = listScroll,
                                    onPlay = onPlay,
                                    onSongMore = { menuSong = it }
                                )

                                MainTab.MINE -> when (minePage) {
                                    "settings" -> CouiSettings(
                                        viewModel = viewModel,
                                        listModifier = listScroll,
                                        onOpenSources = { minePage = "sources" },
                                        onOpenAbout = { minePage = "about" }
                                    )

                                    "sources" -> CouiSources(
                                        viewModel = viewModel,
                                        listModifier = listScroll
                                    )

                                    "about" -> CouiAboutPage(listModifier = listScroll)

                                    else -> CouiMine(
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
                // COUI 底部弹层：歌曲菜单（位于采样源之外，避免玻璃采样自引用）
                if (menuSong != null) {
                    val song = menuSong!!
                    CouiSongSheet(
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

        // 底部浮层：迷你播放条 + 悬浮胶囊底栏（COUI 固定悬浮，盖在预留的底部区域上）
        if (floating) {
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                if (hasMiniPlayer) {
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        CouiMiniPlayer(
                            state = playerState,
                            onOpen = onOpenPlayer,
                            onToggle = { viewModel.togglePlayPause() },
                            onNext = { viewModel.next() }
                        )
                    }
                }
                CapsuleDock(
                    selected = tab,
                    onSelect = selectTab,
                    backdrop = backdrop,
                    surfaceColor = colors.surface,
                    itemColor = colors.labelPrimary,
                    mutedColor = colors.labelSecondary
                )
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

// ───────────────────────── COUI 组件封装 ─────────────────────────

@Composable
private fun CouiMiniPlayer(
    state: PlayerUiState,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit
) {
    val song = state.currentSong ?: return
    val colors = COUITheme.colorScheme
    CouiGlassCard(
        modifier = Modifier.fillMaxWidth().height(62.dp),
        cornerRadius = 24.dp,
        insideMargin = PaddingValues(0.dp),
        onClick = onOpen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArt(song = song, modifier = Modifier.size(46.dp), shape = RoundedCornerShape(12.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(song.name, color = colors.labelPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(song.singer, color = colors.labelSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            CouiIconButton(onClick = onToggle) {
                Icon(
                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                    tint = colors.labelPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
            CouiIconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = colors.labelPrimary, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CouiSongSheet(
    song: Song,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val colors = COUITheme.colorScheme
    CouiBottomSheet(
        show = true,
        title = song.name,
        onDismissRequest = onDismiss
    ) {
        Column(Modifier.padding(bottom = 20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CoverArt(song = song, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(12.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.name, color = colors.labelPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.singer, color = colors.labelSecondary, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            CouiGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                CouiCardListGroup {
                    item {
                        CouiArrowPreference(
                            title = "播放",
                            startAction = { Icon(Icons.Rounded.PlayArrow, null, tint = colors.primary, modifier = Modifier.size(21.dp)) },
                            onClick = onPlay
                        )
                    }
                    item {
                        CouiArrowPreference(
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
                    }
                    item {
                        CouiArrowPreference(
                            title = "添加到歌单",
                            startAction = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = colors.primary, modifier = Modifier.size(21.dp)) },
                            onClick = onAddToPlaylist
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CouiSongRow(
    song: Song,
    index: Int? = null,
    isCurrent: Boolean = false,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    val colors = COUITheme.colorScheme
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
                color = if (isCurrent) colors.primary else colors.labelTertiary,
                fontSize = 13.sp,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.width(24.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        CoverArt(song = song, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(12.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.name,
                color = if (isCurrent) colors.primary else colors.labelPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                song.singer,
                color = colors.labelSecondary,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        song.qualityBadge?.let { SoftChip(it, colors.primary) }
        CouiIconButton(onClick = onMore) {
            Icon(Icons.Rounded.MoreVert, contentDescription = "更多", tint = colors.labelTertiary, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun CouiEmpty(title: String, subtitle: String, action: (@Composable () -> Unit)? = null) {
    val colors = COUITheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 46.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = colors.labelPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, color = colors.labelSecondary, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 19.sp)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

@Composable
private fun CouiPrimaryButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    CouiButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        cornerRadius = 14.dp,
        colors = CouiButtonDefaults.buttonColorsPrimary(),
        insideMargin = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ───────────────────────── 发现 ─────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CouiDiscover(
    viewModel: AppViewModel,
    listModifier: Modifier,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenSources: () -> Unit
) {
    val colors = COUITheme.colorScheme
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
        modifier = listModifier.fillMaxSize().overScrollVertical(),
        contentPadding = rememberPageContentPadding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CouiTextField(
                    value = query,
                    onValueChange = { viewModel.onSearchQueryChange(it.take(60)) },
                    modifier = Modifier.weight(1f),
                    backgroundMode = TextFieldMode.Rectangle,
                    label = "搜索歌曲、歌手、专辑",
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(19.dp))
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            CouiIconButton(onClick = { viewModel.clearSearch() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "清空", tint = colors.labelTertiary, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                )
                Spacer(Modifier.width(10.dp))
                CouiPrimaryButton(text = "搜索") { viewModel.submitSearch() }
            }
        }

        if (showingResults) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    platforms.forEach { (key, label) ->
                        val selected = platform == key
                        CouiTag(
                            text = label,
                            bg = if (selected) colors.primary else colors.card,
                            fg = if (selected) colors.onPrimary else colors.labelPrimary
                        ) { viewModel.selectPlatform(key) }
                    }
                }
            }
            if (error != null) {
                item {
                    CouiGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("搜索失败", color = colors.error, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(4.dp))
                            Text(error ?: "", color = colors.labelSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                        }
                    }
                }
            }
            if (results.isNotEmpty()) {
                item {
                    Text(
                        "找到 ${if (total > results.size) "$total " else ""}首歌曲",
                        color = colors.labelTertiary,
                        fontSize = 12.5.sp
                    )
                }
            }
            itemsIndexed(results, key = { _, s -> s.id }) { index, song ->
                CouiSongRow(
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
                        Text("搜索中…", color = colors.labelSecondary, fontSize = 13.sp)
                    }
                }
            }
            if (hasMore && !loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                        CouiTextButton(text = "加载更多", onClick = { viewModel.loadMore() })
                    }
                }
            }
        } else {
            if (searchHistory.isNotEmpty()) {
                item {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("最近搜索", color = colors.labelPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(
                                "清空",
                                color = colors.primary,
                                fontSize = 13.sp,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { viewModel.clearSearchHistory() }.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            searchHistory.forEach { word -> CouiTag(word, colors.card, colors.labelPrimary) { viewModel.submitSearch(word, platform) } }
                        }
                    }
                }
            }

            // 每日推荐大卡片
            item {
                CouiGlassCard(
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
                        Text("猜你喜欢", color = colors.labelPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (recommend.isNotEmpty()) {
                            Text("${recommend.size} 首", color = colors.labelSecondary, fontSize = 12.5.sp)
                        }
                    }
                    if (recommend.isEmpty()) {
                        CouiGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp) {
                            Column(
                                Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text("还没有喜欢的歌，搜索并收藏几首吧", color = colors.labelSecondary, fontSize = 13.5.sp)
                            }
                        }
                    } else {
                        recommend.take(6).chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { song ->
                                    CouiSongCard(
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
                    Text("热门推荐", color = colors.labelPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    searchHotWords.take(6).chunked(2).forEachIndexed { rowIndex, pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEachIndexed { colIndex, word ->
                                CouiGlassCard(
                                    modifier = Modifier.weight(1f),
                                    cornerRadius = 24.dp,
                                    onClick = { viewModel.submitSearch(word, platform) }
                                ) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                        Text("#%02d".format(rowIndex * 2 + colIndex + 1), color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(4.dp))
                                        Text(word, color = colors.labelPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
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
                        Text("最近播放", color = colors.labelPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            history.take(8).forEachIndexed { index, song ->
                                CouiSongCard(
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
                CouiGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, onClick = onOpenSources) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(colors.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Link, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("音源状态", color = colors.labelPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(3.dp))
                            Text(status, color = colors.labelSecondary, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text("管理", color = colors.primary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CouiSongCard(
    song: Song,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onMore: () -> Unit
) {
    val colors = COUITheme.colorScheme
    CouiGlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        insideMargin = PaddingValues(0.dp),
        onClick = onClick
    ) {
        Column(Modifier.fillMaxWidth().padding(8.dp)) {
            CoverArt(song = song, modifier = Modifier.fillMaxWidth().aspectRatio(1f), shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(7.dp))
            Text(
                song.name,
                color = colors.labelPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    song.singer,
                    color = colors.labelSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier.size(24.dp).clip(CircleShape).clickable(onClick = onMore),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "更多", tint = colors.labelSecondary, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun CouiTag(text: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(text, color = fg, fontSize = 13.5.sp)
    }
}

// ───────────────────────── 资料库 ─────────────────────────

@Composable
private fun CouiLibrary(
    viewModel: AppViewModel,
    tab: Int,
    onTabChange: (Int) -> Unit,
    listModifier: Modifier,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPlaylist: (String) -> Unit
) {
    val colors = COUITheme.colorScheme
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val labels = listOf("收藏 ${favorites.size}", "最近 ${history.size}", "歌单 ${playlists.size}")

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = pageBarTopInset()).padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            labels.forEachIndexed { index, label ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(50))
                        .background(if (tab == index) colors.primary else colors.card)
                        .clickable { onTabChange(index) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (tab == index) colors.onPrimary else colors.labelSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (tab == index) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
        when (tab) {
            0 -> if (favorites.isEmpty()) {
                CouiEmpty("还没有收藏的歌曲", "在歌曲菜单里点“收藏”，喜欢的歌会出现在这里") {
                    CouiPrimaryButton("去发现音乐", onClick = onOpenSearch)
                }
            } else {
                LazyColumn(modifier = listModifier.fillMaxSize().overScrollVertical(), contentPadding = rememberPageContentPadding(bottom = 28.dp)) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CouiPrimaryButton("播放全部") { onPlay(favorites, 0) }
                        }
                    }
                    itemsIndexed(favorites, key = { _, s -> s.id }) { index, song ->
                        CouiSongRow(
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
                CouiEmpty("还没有播放记录", "播放过的歌曲会自动记录在这里") {
                    CouiPrimaryButton("去发现音乐", onClick = onOpenSearch)
                }
            } else {
                LazyColumn(modifier = listModifier.fillMaxSize().overScrollVertical(), contentPadding = rememberPageContentPadding(bottom = 28.dp)) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            CouiPrimaryButton("播放全部") { onPlay(history, 0) }
                            Spacer(Modifier.weight(1f))
                            CouiTextButton(text = "清空记录", onClick = { viewModel.clearHistory() })
                        }
                    }
                    itemsIndexed(history, key = { _, s -> s.id }) { index, song ->
                        CouiSongRow(
                            song = song,
                            index = index + 1,
                            isCurrent = playerState.currentSong?.id == song.id,
                            onClick = { onPlay(history, index) },
                            onMore = { onSongMore(song) }
                        )
                    }
                }
            }

            else -> LazyColumn(modifier = listModifier.fillMaxSize().overScrollVertical(), contentPadding = rememberPageContentPadding(start = 16.dp, end = 16.dp, bottom = 28.dp)) {
                item {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("我的歌单", color = colors.labelPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        CouiPrimaryButton("新建歌单") { creating = true; newName = "" }
                    }
                }
                if (playlists.isEmpty()) {
                    item { CouiEmpty("还没有歌单", "新建一个歌单，把喜欢的歌整理到一起") }
                }
                items(playlists, key = { it.id }) { playlist ->
                    CouiGlassCard(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        cornerRadius = 24.dp,
                        insideMargin = PaddingValues(0.dp),
                        onClick = { onOpenPlaylist(playlist.id) }
                    ) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.linearGradient(listOf(colors.primary, colors.primary.copy(alpha = 0.7f)))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(playlist.name.take(1), color = colors.onPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(playlist.name, color = colors.labelPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(2.dp))
                                Text("${playlist.songs.size} 首歌曲", color = colors.labelSecondary, fontSize = 12.5.sp)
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
            containerColor = colors.card,
            shape = RoundedCornerShape(24.dp),
            title = { Text("新建歌单", color = colors.labelPrimary) },
            text = {
                CouiTextField(
                    value = newName,
                    onValueChange = { newName = it.take(30) },
                    label = "歌单名称",
                    backgroundMode = TextFieldMode.Rectangle,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                CouiTextButton(text = "创建", onClick = {
                    val name = newName.trim()
                    if (name.isNotEmpty()) {
                        viewModel.createPlaylist(name)
                        creating = false
                    }
                })
            },
            dismissButton = { CouiTextButton(text = "取消", onClick = { creating = false }) }
        )
    }
}

@Composable
private fun CouiPlaylistDetail(
    playlist: Playlist,
    playerState: PlayerUiState,
    listModifier: Modifier,
    onPlay: (List<Song>, Int) -> Unit,
    onRemove: (Song) -> Unit,
    onDelete: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val colors = COUITheme.colorScheme
    if (playlist.songs.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            CouiEmpty("歌单里还没有歌曲", "去发现页搜索歌曲，在歌曲菜单里添加到这个歌单") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CouiPrimaryButton("去发现音乐", onClick = onOpenSearch)
                    CouiTextButton(text = "删除歌单", onClick = onDelete)
                }
            }
        }
        return
    }
    LazyColumn(modifier = listModifier.fillMaxSize().overScrollVertical(), contentPadding = rememberPageContentPadding(bottom = 28.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CouiPrimaryButton("播放全部") { onPlay(playlist.songs, 0) }
                Spacer(Modifier.weight(1f))
                CouiTextButton(text = "删除歌单", onClick = onDelete)
            }
        }
        itemsIndexed(playlist.songs, key = { _, s -> s.id }) { index, song ->
            CouiSongRow(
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
private fun CouiLocal(
    viewModel: AppViewModel,
    listModifier: Modifier,
    onPlay: (List<Song>, Int) -> Unit,
    onSongMore: (Song) -> Unit
) {
    val colors = COUITheme.colorScheme
    val local = rememberLocalState()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    if (!local.granted) {
        Column(Modifier.fillMaxSize()) {
            CouiEmpty("需要读取音频权限", "授权后即可扫描并播放本机存储中的音乐文件，扫描过程完全在本地完成") {
                CouiPrimaryButton("授权访问") { local.requestPermission() }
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
            CouiTextField(
                value = local.query,
                onValueChange = { local.query = it.take(40) },
                modifier = Modifier.weight(1f),
                backgroundMode = TextFieldMode.Rectangle,
                label = "在本地音乐中搜索",
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = colors.labelTertiary, modifier = Modifier.size(19.dp)) }
            )
            Spacer(Modifier.width(8.dp))
            CouiIconButton(onClick = { local.reloadKey++ }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "重新扫描", tint = colors.primary, modifier = Modifier.size(22.dp))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (local.loading) "正在扫描本机音频…" else "共 ${songs.size} 首本地歌曲",
                color = colors.labelSecondary,
                fontSize = 12.5.sp,
                modifier = Modifier.weight(1f)
            )
            if (songs.isNotEmpty()) {
                CouiTextButton(text = "播放全部", onClick = { onPlay(songs, 0) })
            }
        }
        if (songs.isEmpty() && !local.loading) {
            CouiEmpty("没有找到本地音乐", "请确认设备中存有音频文件，或点击右上角重新扫描")
        } else {
            LazyColumn(modifier = listModifier.fillMaxSize().overScrollVertical(), contentPadding = rememberPageContentPadding(bottom = 28.dp)) {
                itemsIndexed(songs, key = { _, s -> s.id }) { index, song ->
                    CouiSongRow(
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
private fun CouiMine(
    viewModel: AppViewModel,
    listModifier: Modifier,
    onOpenSettings: () -> Unit,
    onOpenSources: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val colors = COUITheme.colorScheme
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
        modifier = listModifier.fillMaxSize().overScrollVertical(),
        contentPadding = rememberPageContentPadding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CouiGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    LogoMark(54.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("S-Music", color = colors.labelPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        Text("$APP_VERSION · 个人音乐播放器", color = colors.labelSecondary, fontSize = 12.5.sp)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("收藏" to favorites.size, "最近" to history.size, "歌单" to playlists.size).forEach { (label, value) ->
                    CouiGlassCard(modifier = Modifier.weight(1f), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(value.toString(), color = colors.labelPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(2.dp))
                            Text(label, color = colors.labelSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item {
            CouiGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                CouiCardListGroup {
                    item { CouiArrowPreference(title = "设置", summary = "界面风格、液态玻璃、解析策略与诊断", onClick = onOpenSettings) }
                    item { CouiArrowPreference(title = "音源管理", summary = engineName, onClick = onOpenSources) }
                    item { CouiArrowPreference(title = "关于", summary = APP_VERSION, onClick = onOpenAbout) }
                }
            }
        }
        item {
            Text(
                "S-Music 兼容落雪音乐（LX Music）自定义音源，内置直连解析；请尊重版权，仅供个人学习交流使用。",
                color = colors.labelSecondary,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

// ───────────────────────── 设置 ─────────────────────────

@Composable
private fun CouiSettings(
    viewModel: AppViewModel,
    listModifier: Modifier,
    onOpenSources: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val context = LocalContext.current
    val colors = COUITheme.colorScheme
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

    LazyColumn(
        modifier = listModifier.fillMaxSize().overScrollVertical(),
        contentPadding = rememberPageContentPadding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            CouiPreferenceCategory(title = "界面风格 · 三套专属界面")
            CouiGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                CouiCardListGroup {
                    UiStyle.entries.forEach { item ->
                        item {
                            CouiRadioPreference(
                                title = item.label,
                                summary = item.desc,
                                selected = style == item,
                                onClick = { viewModel.setUiStyle(item) }
                            )
                        }
                    }
                }
            }
        }
        item {
            CouiPreferenceCategory(title = "材质")
            CouiGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                CouiCardListGroup {
                    item {
                        CouiSwitchPreference(
                            checked = liquidGlass,
                            enabled = isGlassRuntimeSupported(),
                            onCheckedChange = { viewModel.setLiquidGlass(it) },
                            title = "悬浮底栏液态玻璃",
                            summary = "只改变悬浮底栏与顶栏的材质：Android 13+ 用 COUI 原生模糊，其余版本纯色降级；不改变页面背景、卡片与配色"
                        )
                    }
                    item {
                        CouiSwitchPreference(
                            checked = true,
                            enabled = false,
                            onCheckedChange = { viewModel.setCapsuleDock(it) },
                            title = "悬浮底栏",
                            summary = "COUI 的底部导航固定使用悬浮胶囊样式"
                        )
                    }
                }
            }
        }
        item {
            CouiPreferenceCategory(title = "播放与解析")
            CouiGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                CouiCardListGroup {
                    ResolveMode.entries.forEach { mode ->
                        item {
                            CouiRadioPreference(
                                title = mode.label,
                                summary = mode.desc,
                                selected = resolveMode == mode,
                                onClick = { viewModel.setResolveMode(mode) }
                            )
                        }
                    }
                    item {
                        CouiSwitchPreference(
                            checked = allowMatch,
                            onCheckedChange = { viewModel.setAllowMatch(it) },
                            title = "跨平台匹配",
                            summary = "当前平台取链失败时，自动匹配其他平台的同一首歌"
                        )
                    }
                }
            }
        }
        item {
            CouiPreferenceCategory(title = "默认音质")
            CouiGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                CouiCardListGroup {
                    Quality.order.forEach { q ->
                        item {
                            CouiRadioPreference(
                                title = q.label,
                                summary = if (defaultQuality == q) "当前默认音质" else "",
                                selected = defaultQuality == q,
                                onClick = { viewModel.setQuality(q) }
                            )
                        }
                    }
                }
            }
        }
        item {
            CouiPreferenceCategory(title = "音源")
            CouiGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                CouiCardListGroup {
                    item {
                        val status = when (val s = engineState) {
                            is EngineState.Ready -> "已启用：${s.name}"
                            is EngineState.Loading -> "正在启用：${s.name}"
                            is EngineState.Error -> "启用失败：${s.message}"
                            else -> "尚未启用音源"
                        }
                        CouiArrowPreference(title = "音源管理", summary = status, onClick = onOpenSources)
                    }
                }
            }
        }
        item {
            CouiPreferenceCategory(title = "数据管理")
            CouiGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                CouiCardListGroup {
                    item { CouiArrowPreference(title = "清空最近播放", summary = "删除全部播放记录", onClick = { viewModel.clearHistory() }) }
                    item { CouiArrowPreference(title = "清空搜索历史", summary = "删除全部搜索记录", onClick = { viewModel.clearSearchHistory() }) }
                    item { CouiArrowPreference(title = "清空歌词缓存", summary = "删除已缓存的歌词文件", onClick = { viewModel.clearLyricCache() }) }
                }
            }
        }
        item {
            CouiPreferenceCategory(title = "诊断日志")
            CouiGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                CouiCardListGroup {
                    item {
                        CouiArrowPreference(
                            title = "崩溃与异常退出报告",
                            summary = "共 ${reports.size} 份，点击刷新",
                            onClick = { diag.refresh++ }
                        )
                    }
                    if (reports.isEmpty()) {
                        item {
                            CouiArrowPreference(title = "暂无崩溃报告", summary = "应用运行正常", enabled = false, onClick = {})
                        }
                    } else {
                        reports.take(6).forEach { report ->
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().clickable { CrashLogger.shareReport(context, report.file) }.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(report.title, color = colors.labelPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                                        Text("${report.timeText} · ${formatSize(report.size)}", color = colors.labelSecondary, fontSize = 12.sp)
                                    }
                                    CouiIconButton(onClick = {
                                        CrashLogger.deleteReport(context, report.file)
                                        diag.refresh++
                                    }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = colors.labelTertiary, modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Row(Modifier.padding(horizontal = 8.dp)) {
                            CouiTextButton(text = "导出全部", onClick = {
                                reports.forEach { CrashLogger.shareReport(context, it.file) }
                                diag.refresh++
                            })
                            CouiTextButton(text = "清空报告", onClick = {
                                CrashLogger.clearReports(context)
                                diag.refresh++
                            })
                        }
                    }
                    item {
                        CouiArrowPreference(
                            title = "运行日志",
                            summary = if (diag.showRunLog) "点击收起" else "点击展开最近 120 行",
                            onClick = { diag.showRunLog = !diag.showRunLog }
                        )
                    }
                    if (diag.showRunLog) {
                        item {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                                Text(
                                    runLog.ifBlank { "暂无运行日志" },
                                    color = colors.labelSecondary,
                                    fontSize = 10.5.sp,
                                    lineHeight = 15.sp,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                )
                                Spacer(Modifier.height(8.dp))
                                Row {
                                    CouiTextButton(text = "导出运行日志", onClick = {
                                        if (!AppLog.share(context, "导出运行日志")) viewModel.toast("暂无运行日志文件")
                                    })
                                    CouiTextButton(text = "刷新", onClick = { diag.refresh++ })
                                }
                            }
                        }
                    }
                    item {
                        Text(
                            "日志位置：${diagDir?.absolutePath ?: "应用私有目录/files/diagnostics"}",
                            color = colors.labelTertiary,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
        item {
            CouiPreferenceCategory(title = "关于")
            CouiGlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                CouiCardListGroup {
                    item {
                        CouiArrowPreference(
                            title = "关于 S-Music",
                            summary = "$APP_VERSION · 开源许可与诊断",
                            onClick = onOpenAbout
                        )
                    }
                }
            }
        }
    }
}

// ───────────────────────── 音源管理 ─────────────────────────

@Composable
private fun CouiSources(viewModel: AppViewModel, listModifier: Modifier) {
    val colors = COUITheme.colorScheme
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val activeId by viewModel.activeSourceId.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val logs by viewModel.sourceLogs.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val state = rememberSourceState(viewModel)
    val activeSource = sources.firstOrNull { it.id == activeId }

    LazyColumn(
        modifier = listModifier.fillMaxSize().overScrollVertical(),
        contentPadding = rememberPageContentPadding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CouiGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("当前音源", color = colors.labelSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(activeSource?.name ?: "未启用", color = colors.labelPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    val status = when (val s = engineState) {
                        is EngineState.Ready -> "运行中 · 支持 ${s.supported.keys.joinToString(" / ") { Platform.labelOf(it) }.ifBlank { "未知平台" }}"
                        is EngineState.Loading -> "正在初始化脚本…"
                        is EngineState.Error -> "初始化失败：${s.message}"
                        else -> "尚未启用"
                    }
                    Text(status, color = colors.labelSecondary, fontSize = 12.5.sp, lineHeight = 18.sp)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CouiImportAction("文件导入", ".js 脚本", Modifier.weight(1f), !importing) { state.pickFile() }
                CouiImportAction("链接导入", "在线地址", Modifier.weight(1f), !importing) { state.urlText = ""; state.showUrlDialog = true }
                CouiImportAction("粘贴代码", "JS 文本", Modifier.weight(1f), !importing) { state.pasteText = ""; state.showPasteDialog = true }
            }
        }
        if (importing) {
            item {
                Text("正在下载、校验并初始化音源脚本…", color = colors.primary, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
        item {
            Column {
                CouiSmallTitle(text = "在线音源库")
                Text(
                    "脚本来自开源社区项目 pdone/lx-music-source，点击即可下载并校验导入",
                    color = colors.labelSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
                )
            }
        }
        items(onlineSources, key = { it.name }) { src ->
            CouiGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                insideMargin = PaddingValues(0.dp),
                onClick = { if (!importing) viewModel.importSourceUrl(src.url) }
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(src.name, color = colors.labelPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                            Spacer(Modifier.width(6.dp))
                            SoftChip(src.tag, colors.primary)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(src.desc, color = colors.labelSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.Link, contentDescription = null, tint = colors.labelTertiary, modifier = Modifier.size(18.dp))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("已安装音源", color = colors.labelPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("共 ${sources.size} 个", color = colors.labelSecondary, fontSize = 12.sp)
            }
        }
        items(sources, key = { it.id }) { source ->
            val isActive = source.id == activeId
            CouiGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(source.name, color = colors.labelPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                listOfNotNull(
                                    source.version.takeIf { it.isNotBlank() }?.let { "v$it" },
                                    source.author.takeIf { it.isNotBlank() },
                                    source.description.takeIf { it.isNotBlank() }
                                ).joinToString(" · ").ifBlank { "落雪 LX 音源" },
                                color = colors.labelSecondary,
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
                        if (!isActive) CouiTextButton(text = "启用", onClick = { viewModel.activateSource(source.id) })
                        if (!source.builtIn) CouiTextButton(text = "删除", onClick = { viewModel.deleteSource(source.id) })
                    }
                }
            }
        }
        item {
            CouiGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp)) {
                CouiCardListGroup {
                    item {
                        CouiArrowPreference(
                            title = "运行日志",
                            summary = if (state.showLogs) "共 ${logs.size} 条 · 点击收起" else "共 ${logs.size} 条 · 点击展开",
                            onClick = { state.showLogs = !state.showLogs }
                        )
                    }
                }
            }
            if (state.showLogs) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    if (logs.isEmpty()) {
                        Text("暂无日志，启用或导入音源后会在这里显示运行信息。", color = colors.labelSecondary, fontSize = 12.sp)
                    } else {
                        logs.takeLast(24).forEach { line ->
                            Text(
                                line,
                                color = colors.labelSecondary,
                                fontSize = 10.5.sp,
                                lineHeight = 15.sp,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                modifier = Modifier.padding(vertical = 1.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        CouiTextButton(text = "清空日志", onClick = { viewModel.clearSourceLogs() })
                    }
                }
            }
        }
        item {
            Text(
                "请尊重版权，本应用及第三方音源仅供个人学习交流，请勿用于商业用途。",
                color = colors.labelSecondary,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
    SourceDialogs(state, viewModel)
}

@Composable
private fun CouiImportAction(title: String, subtitle: String, modifier: Modifier = Modifier, enabled: Boolean, onClick: () -> Unit) {
    val colors = COUITheme.colorScheme
    CouiGlassCard(modifier = modifier, cornerRadius = 24.dp, insideMargin = PaddingValues(0.dp), onClick = { if (enabled) onClick() }) {
        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = if (enabled) colors.labelPrimary else colors.labelSecondary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = colors.labelSecondary, fontSize = 11.sp)
        }
    }
}
