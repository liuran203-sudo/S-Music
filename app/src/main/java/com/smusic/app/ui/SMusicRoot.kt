package com.smusic.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smusic.app.AppViewModel
import com.smusic.app.data.EngineState
import com.smusic.app.data.Song
import com.smusic.app.data.UiStyle
import kotlin.math.roundToInt

private enum class MainTab(val key: String, val label: String, val subtitle: String, val icon: ImageVector) {
    DISCOVER("discover", "发现", "搜索全网音乐", Icons.Rounded.Explore),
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

@Composable
fun SMusicRoot(viewModel: AppViewModel) {
    var tabKey by rememberSaveable { mutableStateOf(MainTab.DISCOVER.key) }
    val tab = MainTab.fromKey(tabKey)
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    var libraryTab by rememberSaveable { mutableStateOf(0) }
    var minePage by rememberSaveable { mutableStateOf("home") }
    var openedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var menuSong by remember { mutableStateOf<Song?>(null) }
    var playlistSong by remember { mutableStateOf<Song?>(null) }
    var askedNotification by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val lyricState by viewModel.lyricState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(playerState.currentSong?.id) {
        viewModel.loadLyric(playerState.currentSong)
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(playerState.currentSong != null) {
        if (playerState.currentSong != null && !askedNotification && Build.VERSION.SDK_INT >= 33) {
            askedNotification = true
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = !showPlayer && openedPlaylistId != null) {
        openedPlaylistId = null
    }
    BackHandler(enabled = !showPlayer && tab == MainTab.MINE && minePage != "home") {
        minePage = "home"
    }
    BackHandler(enabled = showPlayer) {
        showPlayer = false
    }

    val startPlay: (List<Song>, Int) -> Unit = { songs, index ->
        viewModel.playQueue(songs, index)
        showPlayer = true
    }
    val openSearch: () -> Unit = {
        openedPlaylistId = null
        tabKey = MainTab.DISCOVER.key
        viewModel.requestSearchFocus()
    }
    val selectTab: (MainTab) -> Unit = { item ->
        if (item != MainTab.LIBRARY) openedPlaylistId = null
        if (item == MainTab.MINE) minePage = "home"
        tabKey = item.key
    }

    val style = CurrentStyle
    val glass = CurrentPalette.glass
    val fullBottomBar = style == UiStyle.MIUIX || style == UiStyle.COUI
    val fg = if (glass) Color.White else TextPrimary
    val fg2 = if (glass) Color.White.copy(alpha = 0.62f) else TextSecondary
    val openedPlaylist = openedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
    val mineSubTitle = when (minePage) {
        "settings" -> "风格、解析与诊断"
        "sources" -> "落雪 LX 音源管理"
        else -> "个人中心"
    }
    val headerTitle = when {
        tab == MainTab.LIBRARY && openedPlaylist != null -> openedPlaylist.name
        tab == MainTab.MINE && minePage == "settings" -> "设置"
        tab == MainTab.MINE && minePage == "sources" -> "音源"
        else -> tab.label
    }
    val headerSubtitle = when {
        tab == MainTab.LIBRARY && openedPlaylist != null -> "歌单"
        tab == MainTab.MINE -> mineSubTitle
        else -> tab.subtitle
    }
    val headerBack: (() -> Unit)? = when {
        tab == MainTab.MINE && minePage != "home" -> { { minePage = "home" } }
        else -> null
    }

    // 液态玻璃：背景采样状态（仅玻璃风格使用，其余风格为普通卡片）
    val backdrop = rememberGlassBackdropState()
    val bottomReserve = when {
        fullBottomBar -> if (playerState.currentSong != null) 166.dp else 78.dp
        else -> if (playerState.currentSong != null) 170.dp else 104.dp
    }

    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        Box(Modifier.fillMaxSize()) {
            // ── 页面层：背景 + 顶栏（非玻璃）+ 内容 ──
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (glass) Modifier.liquidBackdropSource(backdrop) else Modifier)
            ) {
                AppBackground {
                    Column(Modifier.fillMaxSize()) {
                        if (!glass) {
                            AppHeader(
                                title = headerTitle,
                                subtitle = headerSubtitle,
                                style = style,
                                fg = fg,
                                fg2 = fg2,
                                onBack = headerBack
                            )
                        } else {
                            // 给悬浮玻璃顶栏留出空间（状态栏 + 顶栏内容）
                            Spacer(Modifier.statusBarsPadding().height(66.dp))
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            when (tab) {
                                MainTab.DISCOVER -> SearchScreen(
                                    viewModel = viewModel,
                                    onPlay = startPlay,
                                    onSongMore = { menuSong = it },
                                    onOpenSources = {
                                        tabKey = MainTab.MINE.key
                                        minePage = "sources"
                                    }
                                )

                                MainTab.LIBRARY -> {
                                    if (openedPlaylist != null) {
                                        PlaylistDetailScreen(
                                            playlist = openedPlaylist,
                                            playerState = playerState,
                                            onBack = { openedPlaylistId = null },
                                            onPlay = startPlay,
                                            onRemove = { song -> viewModel.removeFromPlaylist(openedPlaylist.id, song.id) },
                                            onDelete = {
                                                viewModel.deletePlaylist(openedPlaylist.id)
                                                openedPlaylistId = null
                                            },
                                            onOpenSearch = openSearch
                                        )
                                    } else {
                                        LibraryScreen(
                                            viewModel = viewModel,
                                            tab = libraryTab,
                                            onTabChange = { libraryTab = it },
                                            onPlay = startPlay,
                                            onSongMore = { menuSong = it },
                                            onOpenSearch = openSearch,
                                            onOpenPlaylist = { openedPlaylistId = it }
                                        )
                                    }
                                }

                                MainTab.LOCAL -> LocalScreen(
                                    viewModel = viewModel,
                                    onPlay = startPlay,
                                    onSongMore = { menuSong = it }
                                )

                                MainTab.MINE -> when (minePage) {
                                    "settings" -> SettingsScreen(
                                        viewModel = viewModel,
                                        onOpenSources = { minePage = "sources" }
                                    )
                                    "sources" -> SourcesScreen(viewModel = viewModel)
                                    else -> MineScreen(
                                        viewModel = viewModel,
                                        onOpenSettings = { minePage = "settings" },
                                        onOpenSources = { minePage = "sources" }
                                    )
                                }
                            }
                        }
                        // 给悬浮底栏 / 全宽底栏留出空间
                        Spacer(Modifier.height(bottomReserve))
                    }
                }
            }

            // ── 液态玻璃悬浮顶栏（顶部渐进模糊）──
            if (glass) {
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                    AppHeader(
                        title = headerTitle,
                        subtitle = headerSubtitle,
                        style = style,
                        fg = fg,
                        fg2 = fg2,
                        overlayGlass = true,
                        onBack = headerBack
                    )
                }
            }

            // ── 悬浮播放条 + 底部导航 ──
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                if (playerState.currentSong != null) {
                    Box(Modifier.padding(horizontal = 12.dp)) {
                        MiniPlayer(
                            state = playerState,
                            onOpen = { showPlayer = true },
                            onToggle = { viewModel.togglePlayPause() },
                            onNext = { viewModel.next() }
                        )
                    }
                    Spacer(Modifier.height(if (fullBottomBar) 8.dp else 10.dp))
                }
                if (fullBottomBar) {
                    FullBottomBar(current = tab, onSelect = selectTab, style = style)
                } else {
                    Box(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 8.dp)
                    ) {
                        FloatingDock(current = tab, onSelect = selectTab, glass = glass)
                    }
                }
            }

            // 全屏播放页
            AnimatedVisibility(
                visible = showPlayer && playerState.currentSong != null,
                enter = slideInVertically(animationSpec = tween(320)) { it } + fadeIn(tween(220)),
                exit = slideOutVertically(animationSpec = tween(260)) { it } + fadeOut(tween(180))
            ) {
                PlayerScreen(
                    viewModel = viewModel,
                    state = playerState,
                    lyricState = lyricState,
                    playlists = playlists,
                    favorites = favorites,
                    engineName = (engineState as? EngineState.Ready)?.name,
                    onBack = { showPlayer = false },
                    onAddToPlaylist = { playlistSong = it }
                )
            }

            // 歌曲菜单
            menuSong?.let { song ->
                SongMenuSheet(
                    song = song,
                    isFavorite = favorites.any { it.id == song.id },
                    onDismiss = { menuSong = null },
                    onPlay = {
                        menuSong = null
                        startPlay(listOf(song), 0)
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

            // 添加到歌单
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

            // 全局提示
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = if (showPlayer) 96.dp else if (fullBottomBar) 150.dp else 178.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(if (style == UiStyle.COUI) 20.dp else 18.dp),
                    containerColor = if (glass) Color(0xEE1B2030) else if (IsLightTheme) Color(0xFF1E2430) else Surface3,
                    contentColor = Color.White,
                    actionColor = if (glass) Color(0xFF9CC2FF) else Coral
                )
            }
        }
    }
}

/** 顶栏：液态玻璃为顶部渐进模糊的悬浮玻璃栏；MIUIX / COUI 按各自设计规范使用大标题与边距。 */
@Composable
private fun AppHeader(
    title: String,
    subtitle: String,
    style: UiStyle,
    fg: Color,
    fg2: Color,
    overlayGlass: Boolean = false,
    onBack: (() -> Unit)? = null
) {
    val miuix = style == UiStyle.MIUIX
    val coui = style == UiStyle.COUI
    val horizontal = when {
        miuix -> 26.dp
        coui -> 16.dp
        else -> 20.dp
    }
    val top = when {
        miuix -> 14.dp
        coui -> 16.dp
        else -> 12.dp
    }
    val titleSize = when {
        miuix -> 29.sp
        coui -> 30.sp
        overlayGlass -> 25.sp
        else -> 28.sp
    }
    val subtitleSize = when {
        miuix || coui -> 13.sp
        else -> 12.5.sp
    }
    val base = if (overlayGlass) {
        Modifier
            .fillMaxWidth()
            .liquidGlassSurface(RectangleShape, progressive = true)
            .statusBarsPadding()
            .padding(start = 18.dp, end = 16.dp, top = 10.dp, bottom = 11.dp)
    } else {
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = horizontal, end = 16.dp, top = top, bottom = 8.dp)
    }
    Row(modifier = base, verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .then(
                        if (overlayGlass) Modifier
                            .liquidGlassSurface(RoundedCornerShape(50), tint = Color.White.copy(alpha = 0.05f), borderWidth = 1.dp)
                        else Modifier.glassSurface(RoundedCornerShape(50))
                    )
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = fg,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = fg,
                fontSize = titleSize,
                fontWeight = FontWeight.Bold,
                letterSpacing = if (miuix || coui) (-0.2).sp else (-0.4).sp,
                maxLines = 1
            )
            Spacer(Modifier.height(if (miuix || coui) 3.dp else 2.dp))
            Text(subtitle, color = fg2, fontSize = subtitleSize, maxLines = 1)
        }
        LogoMark(if (overlayGlass) 32.dp else 34.dp)
    }
}

// ───────────────────────── 底部导航 ─────────────────────────

/** 悬浮胶囊导航（Material / 液态玻璃）：选中指示器可左右拖动、松手弹性吸附；液态玻璃为真实模糊玻璃胶囊。 */
@Composable
private fun FloatingDock(current: MainTab, onSelect: (MainTab) -> Unit, glass: Boolean) {
    val entries = MainTab.entries
    val selectedIndex = entries.indexOf(current).coerceAtLeast(0)
    val shape = RoundedCornerShape(35.dp)
    val density = LocalDensity.current
    var rowWidthPx by remember { mutableFloatStateOf(0f) }
    var dragX by remember { mutableStateOf<Float?>(null) }
    val itemWidthPx = if (rowWidthPx > 0f) rowWidthPx / entries.size else 0f
    val indicatorX by animateFloatAsState(
        targetValue = dragX ?: (selectedIndex * itemWidthPx),
        animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow),
        label = "dock_indicator"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(70.dp)
            .then(
                if (glass) Modifier.liquidGlassSurface(shape, elevation = 24.dp, glow = Color(0xFF6EA8FF))
                else Modifier.glassSurface(shape, elevation = 10.dp)
            )
            .onSizeChanged { rowWidthPx = it.width.toFloat() }
            .pointerInput(entries, itemWidthPx) {
                if (itemWidthPx <= 0f) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragX = offset.x.coerceIn(0f, itemWidthPx * entries.lastIndex)
                    },
                    onDragCancel = { dragX = null },
                    onDragEnd = {
                        val idx = ((dragX ?: 0f) / itemWidthPx).roundToInt().coerceIn(0, entries.lastIndex)
                        dragX = null
                        if (idx != selectedIndex) onSelect(entries[idx])
                    },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        dragX = ((dragX ?: (selectedIndex * itemWidthPx)) + amount)
                            .coerceIn(0f, itemWidthPx * entries.lastIndex)
                    }
                )
            }
    ) {
        // 滑动指示器：液态玻璃下为独立的高亮玻璃胶囊（带彩色外发光）
        if (itemWidthPx > 0f) {
            val insetPx = with(density) { 6.dp.toPx() }
            val topPx = with(density) { 6.dp.toPx() }
            val indicatorWidth = with(density) { (itemWidthPx - insetPx * 2f).coerceAtLeast(0f).toDp() }
            val indicatorShape = RoundedCornerShape(29.dp)
            Box(
                modifier = Modifier
                    .offset { IntOffset((indicatorX + insetPx).roundToInt(), topPx.roundToInt()) }
                    .width(indicatorWidth)
                    .height(58.dp)
                    .then(
                        if (glass) {
                            Modifier
                                .shadow(
                                    8.dp, indicatorShape, clip = false,
                                    ambientColor = Color(0xFF6EA8FF).copy(alpha = 0.40f),
                                    spotColor = Color(0xFF9B7BFF).copy(alpha = 0.34f)
                                )
                                .liquidGlassSurface(
                                    indicatorShape,
                                    alpha = 1.15f,
                                    tint = Color.White.copy(alpha = 0.055f),
                                    borderWidth = 1.1.dp
                                )
                        } else {
                            Modifier
                                .clip(indicatorShape)
                                .background(Coral.copy(alpha = 0.14f))
                        }
                    )
            )
        }
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            entries.forEach { item ->
                val selected = item == current
                val fg = when {
                    glass -> if (selected) Color.White else Color.White.copy(alpha = 0.56f)
                    selected -> Coral
                    else -> TextMuted
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(26.dp))
                        .clickable { onSelect(item) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(item.icon, contentDescription = item.label, tint = fg, modifier = Modifier.size(23.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(
                        item.label,
                        color = fg,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Miuix（HyperOS）底部导航栏：通栏浅色/深色底、选中项胶囊底色 + 主题蓝。 */
@Composable
private fun MiuixBottomBar(current: MainTab, onSelect: (MainTab) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface1)
            .navigationBarsPadding()
    ) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Divider.copy(alpha = 0.9f)))
        Row(
            modifier = Modifier.fillMaxWidth().height(60.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { item ->
                val selected = item == current
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(item) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(54.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) Coral.copy(alpha = 0.14f) else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = item.label,
                            tint = if (selected) Coral else TextMuted,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.label,
                        color = if (selected) Coral else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** COUI（ColorOS 17）底部导航栏：通栏卡片底色、选中项胶囊指示 + ColorOS 绿。 */
@Composable
private fun CouiBottomBar(current: MainTab, onSelect: (MainTab) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Surface1)
            .navigationBarsPadding()
    ) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(Divider.copy(alpha = 0.7f)))
        Row(
            modifier = Modifier.fillMaxWidth().height(62.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { item ->
                val selected = item == current
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelect(item) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(30.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(if (selected) Coral.copy(alpha = 0.12f) else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = item.label,
                            tint = if (selected) Coral else TextMuted,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        item.label,
                        color = if (selected) Coral else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun FullBottomBar(current: MainTab, onSelect: (MainTab) -> Unit, style: UiStyle) {
    when (style) {
        UiStyle.MIUIX -> MiuixBottomBar(current, onSelect)
        UiStyle.COUI -> CouiBottomBar(current, onSelect)
        else -> MiuixBottomBar(current, onSelect)
    }
}
