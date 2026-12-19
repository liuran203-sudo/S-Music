package com.smusic.app.ui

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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smusic.app.AppViewModel
import com.smusic.app.data.EngineState
import com.smusic.app.data.Platform
import com.smusic.app.data.Song
import kotlinx.coroutines.delay

private val searchHotWords = listOf("周杰伦", "林俊杰", "邓紫棋", "陈奕迅", "薛之谦", "五月天", "毛不易", "孙燕姿", "王菲", "许嵩")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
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
    val focusRequest by viewModel.searchFocusRequest.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()

    val glass = CurrentPalette.glass
    val fg = if (glass) Color.White else TextPrimary
    val fg2 = if (glass) Color.White.copy(alpha = 0.68f) else TextSecondary
    val fg3 = if (glass) Color.White.copy(alpha = 0.48f) else TextMuted
    val accent = if (glass) Color(0xFF9CC2FF) else Coral

    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(focusRequest) {
        if (focusRequest > 0) {
            delay(220)
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    Column(Modifier.fillMaxSize()) {
        // ── 搜索框 ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .glassSurface(RoundedCornerShape(18.dp))
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = fg3, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { viewModel.onSearchQueryChange(it.take(60)) },
                    modifier = Modifier.weight(1f).focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = TextStyle(color = fg, fontSize = 14.5.sp),
                    cursorBrush = SolidColor(accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        keyboard?.hide()
                        viewModel.submitSearch()
                    }),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text("搜索歌曲、歌手、专辑", color = fg3, fontSize = 14.5.sp)
                            }
                            inner()
                        }
                    }
                )
                if (query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.clearSearch() }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "清空", tint = fg3, modifier = Modifier.size(17.dp))
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .then(
                        if (glass) Modifier.glassSurface(CircleShape)
                        else Modifier.background(accent)
                    )
                    .clickable {
                        keyboard?.hide()
                        viewModel.submitSearch()
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "搜索",
                    color = if (glass) Color.White else OnAccent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // ── 平台切换（胶囊横向滚动） ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SelectChip("全部", selected = platform == "all", onClick = { viewModel.selectPlatform("all") })
            Platform.searchable.forEach { p ->
                SelectChip(p.label, selected = platform == p.key, onClick = { viewModel.selectPlatform(p.key) })
            }
        }
        Spacer(Modifier.height(10.dp))

        Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                query.isBlank() -> SearchDiscovery(
                    history = history,
                    engineState = engineState,
                    onSearch = { viewModel.submitSearch(it) },
                    onClearHistory = { viewModel.clearSearchHistory() },
                    onOpenSources = onOpenSources
                )

                loading && results.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (platform == "all") "正在同时搜索四大平台…" else "正在搜索${Platform.labelOf(platform)}…",
                            color = fg2,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                error != null && results.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.ErrorOutline,
                    title = "搜索遇到问题",
                    subtitle = error ?: "请稍后重试",
                    action = { PrimaryPillButton("重新搜索", onClick = { viewModel.submitSearch() }) }
                )

                results.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.Search,
                    title = "没有找到「$query」",
                    subtitle = "换个关键词试试，或切换到其他平台",
                    action = { GhostButton("清空搜索", onClick = { viewModel.clearSearch() }) }
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp)
                ) {
                    item(key = "summary") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                if (platform == "all") "聚合结果 · 约 $total 首" else "共 $total 首 · 已展示 ${results.size} 首",
                                color = fg2,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                if (platform == "all") "QQ / 网易 / 酷狗 / 酷我" else Platform.labelOf(platform),
                                color = fg3,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    itemsIndexed(results, key = { index, song -> "${song.id}_$index" }) { index, song ->
                        val current = playerState.currentSong?.id == song.id
                        SongRow(
                            song = song,
                            index = index + 1,
                            isCurrent = current,
                            isPlaying = playerState.isPlaying,
                            onClick = { onPlay(results, index) },
                            onMore = { onSongMore(song) }
                        )
                    }
                    item(key = "footer") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) {
                            when {
                                loading -> CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                                hasMore -> GhostButton("加载更多", onClick = { viewModel.loadMore() }, icon = Icons.Rounded.ExpandMore)
                                platform != "all" -> Text("已经到底啦 · 共 ${results.size} 首", color = fg3, style = MaterialTheme.typography.bodySmall)
                                else -> Text("切换平台或更换关键词，发现更多歌曲", color = fg3, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchDiscovery(
    history: List<String>,
    engineState: EngineState,
    onSearch: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenSources: () -> Unit
) {
    val glass = CurrentPalette.glass
    val fg = if (glass) Color.White else TextPrimary
    val fg2 = if (glass) Color.White.copy(alpha = 0.68f) else TextSecondary
    val fg3 = if (glass) Color.White.copy(alpha = 0.48f) else TextMuted
    val accent = if (glass) Color(0xFF9CC2FF) else Coral

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        if (history.isNotEmpty()) {
            item(key = "history") {
                Column {
                    SectionHeader("最近搜索", actionText = "清空", onAction = onClearHistory)
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        history.forEach { word -> KeywordChip(word) { onSearch(word) } }
                    }
                }
            }
        }
        item(key = "hot") {
            Column {
                SectionHeader("热门搜索")
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    searchHotWords.forEach { word -> KeywordChip(word) { onSearch(word) } }
                }
            }
        }
        item(key = "engine") {
            val (dot, title, subtitle) = when (engineState) {
                is EngineState.Ready -> {
                    val names = engineState.supported.keys.filter { Platform.of(it) != null }
                        .joinToString(" / ") { Platform.labelOf(it) }
                    Triple(Mint, "当前音源：${engineState.name}", "已支持 $names，点击歌曲即可解析播放")
                }
                is EngineState.Loading -> Triple(Amber, "音源加载中…", "正在初始化「${engineState.name}」，稍等片刻")
                is EngineState.Error -> Triple(Danger, "音源异常：${engineState.name}", engineState.message)
                EngineState.Idle -> Triple(
                    if (glass) Color.White.copy(alpha = 0.6f) else TextMuted,
                    "音源按需启用",
                    "播放时自动使用内置 fish_music 解析，直连解析也可独立工作"
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(RoundedCornerShape(22.dp), elevation = 0.dp)
                    .clickable(onClick = onOpenSources)
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
                    Spacer(Modifier.width(8.dp))
                    Text(title, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("管理", color = accent, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(subtitle, color = fg2, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        item(key = "tips") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Text("小提示", color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "· 搜索「全部」会同时聚合 QQ / 网易云 / 酷狗 / 酷我 四个平台\n" +
                        "· 点击歌曲即可开始播放，右侧「···」可收藏或添加到歌单\n" +
                        "· 播放页轻点封面或左右滑动即可切换歌词",
                    color = fg2,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 20.sp
                )
            }
        }
    }
}
