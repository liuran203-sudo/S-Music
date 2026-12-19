package com.smusic.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smusic.app.AppLog
import com.smusic.app.AppViewModel
import com.smusic.app.BuildConfig
import com.smusic.app.CrashLogger
import com.smusic.app.data.EngineState
import com.smusic.app.data.Quality
import com.smusic.app.data.ResolveMode
import com.smusic.app.data.UiStyle
import java.io.File

private const val APP_VERSION = "v3.4-beta"

private class SettingsColors {
    val glass = CurrentPalette.glass
    val fg: Color = if (glass) Color.White else TextPrimary
    val fg2: Color = if (glass) Color.White.copy(alpha = 0.68f) else TextSecondary
    val fg3: Color = if (glass) Color.White.copy(alpha = 0.48f) else TextMuted
    val accent: Color = if (glass) Color(0xFF9CC2FF) else Coral
    val danger: Color = if (glass) Color(0xFFFF9AA0) else Danger
    val mint: Color = if (glass) Color(0xFF7BE3C0) else Mint
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: AppViewModel,
    onOpenSources: () -> Unit
) {
    val context = LocalContext.current
    val c = SettingsColors()
    val uiStyle by viewModel.uiStyle.collectAsStateWithLifecycle()
    val liquidGlass by viewModel.liquidGlass.collectAsStateWithLifecycle()
    val resolveMode by viewModel.resolveMode.collectAsStateWithLifecycle()
    val allowMatch by viewModel.allowMatch.collectAsStateWithLifecycle()
    val defaultQuality by viewModel.defaultQuality.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()

    var diagRefresh by remember { mutableIntStateOf(0) }
    var showRunLog by remember { mutableStateOf(false) }
    val reports = remember(diagRefresh) { CrashLogger.listReports() }
    val runLog = remember(diagRefresh) { AppLog.tailFile(120) }
    val diagDir = remember { CrashLogger.internalDir() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── 界面风格 ───────────────────────────────────────
        SettingsCard(title = "界面风格", colors = c) {
            UiStyle.entries.forEach { style ->
                StyleRow(
                    style = style,
                    selected = style == uiStyle,
                    onClick = { viewModel.setUiStyle(style) }
                )
                if (style != UiStyle.entries.last()) RowDivider(c)
            }
            Text(
                "3 套界面风格，均为独立版式而非换色：Material 3 动态取色 / Miuix（真实 Miuix 组件库：大标题顶栏 + 16dp 卡片 + 通栏底栏）/ COUI（真实 ColorOS 组件库：24dp 卡片 + 分组偏好项 + 通栏底栏）。液态玻璃不再是独立风格，而是下方「材质」里的开关，可叠加在任意风格之上。",
                color = c.fg3,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
            )
        }

        // ── 材质：液态玻璃开关 ──────────────────────────────
        val glassDesc = "独立开关，可叠加在任意界面风格上：Android 13+ 实时折射（AGSL 透镜 + 色散），Android 12 背景模糊，更低版本半透明降级。"
        if (UsesLibraryChrome) {
            PlatformSettingsGroup(title = "材质") {
                PlatformSwitchPreference(
                    title = "液态玻璃",
                    summary = glassDesc,
                    checked = liquidGlass,
                    onCheckedChange = { viewModel.setLiquidGlass(it) }
                )
            }
        } else {
            SettingsCard(title = "材质", colors = c) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setLiquidGlass(!liquidGlass) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("液态玻璃", color = c.fg, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(glassDesc, color = c.fg2, style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = liquidGlass,
                        onCheckedChange = { viewModel.setLiquidGlass(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = c.accent,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Veil.copy(alpha = 0.18f),
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
            }
        }

        // ── 播放解析 ───────────────────────────────────────
        SettingsCard(title = "播放解析", colors = c) {
            ResolveMode.entries.forEach { mode ->
                val selected = mode == resolveMode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setResolveMode(mode) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (selected) c.accent else c.fg3,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(mode.label, color = if (selected) c.accent else c.fg, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(mode.desc, color = c.fg2, style = MaterialTheme.typography.labelSmall)
                    }
                }
                RowDivider(c)
            }
            val matchDesc = "原平台无解时借用其他平台音频，歌曲信息仍显示你选中的那首"
            if (UsesLibraryChrome) {
                PlatformSwitchPreference(
                    title = "跨平台匹配同曲",
                    summary = matchDesc,
                    checked = allowMatch,
                    onCheckedChange = { viewModel.setAllowMatch(it) }
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("跨平台匹配同曲", color = c.fg, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(matchDesc, color = c.fg2, style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = allowMatch,
                        onCheckedChange = { viewModel.setAllowMatch(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = c.accent,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Veil.copy(alpha = 0.18f),
                            uncheckedBorderColor = Color.Transparent
                        )
                    )
                }
            }
            RowDivider(c)
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text("默认音质", color = c.fg, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Quality.order.forEach { q ->
                        SelectChip(
                            text = q.label,
                            selected = q == defaultQuality,
                            onClick = { viewModel.setQuality(q) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "播放时优先使用所选音质；若平台不提供则自动降级。",
                    color = c.fg3,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        // ── 音源 ───────────────────────────────────────────
        SettingsCard(title = "音源", colors = c) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenSources)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(c.accent.copy(alpha = if (c.glass) 0.22f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = c.accent, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("落雪（LX）音源管理", color = c.fg, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(2.dp))
                    val status = when (val es = engineState) {
                        is EngineState.Ready -> "当前：${es.name} · 已就绪"
                        is EngineState.Loading -> "正在加载音源…"
                        is EngineState.Error -> "音源异常：${es.message.take(36)}"
                        EngineState.Idle -> "按需启用（内置 fish_music，直连解析已可用）"
                    }
                    Text(status, color = c.fg2, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = c.fg3, modifier = Modifier.size(20.dp))
            }
        }

        // ── 数据管理 ───────────────────────────────────────
        SettingsCard(title = "数据管理", colors = c) {
            SettingsActionRow(
                icon = Icons.Rounded.DeleteSweep,
                title = "清空最近播放",
                subtitle = "当前 ${history.size} 条记录",
                colors = c,
                onClick = { viewModel.clearHistory() }
            )
            RowDivider(c)
            SettingsActionRow(
                icon = Icons.Rounded.DeleteSweep,
                title = "清空搜索历史",
                subtitle = "当前 ${searchHistory.size} 条记录",
                colors = c,
                onClick = { viewModel.clearSearchHistory() }
            )
            RowDivider(c)
            SettingsActionRow(
                icon = Icons.Rounded.DeleteSweep,
                title = "清空歌词缓存",
                subtitle = "重新联网获取歌词",
                colors = c,
                onClick = { viewModel.clearLyricCache() }
            )
        }

        // ── 诊断日志 ───────────────────────────────────────
        SettingsCard(title = "诊断日志", colors = c) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(c.accent.copy(alpha = if (c.glass) 0.22f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.BugReport, contentDescription = null, tint = c.accent, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("崩溃与异常记录", color = c.fg, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "共 ${reports.size} 份报告 · 捕获 Java 崩溃、Native 崩溃、ANR 与异常退出",
                        color = c.fg2,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                IconButton(onClick = { diagRefresh++ }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "刷新日志列表", tint = c.fg2, modifier = Modifier.size(19.dp))
                }
            }

            if (BuildConfig.DEBUG) {
                Text(
                    "Debug 版：发生崩溃后，下一次启动会自动弹出系统分享面板导出最新报告；也可在下方手动导出任意一份。",
                    color = c.mint,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 14.dp).padding(bottom = 6.dp)
                )
            }

            if (reports.isEmpty()) {
                Text(
                    "暂无崩溃报告。若遇到闪退，重新打开应用后这里会出现对应的崩溃 / 退出记录。",
                    color = c.fg3,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            } else {
                reports.forEachIndexed { index, report ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { CrashLogger.shareReport(context, report.file) }
                            .padding(start = 14.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    report.title,
                                    color = c.fg,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (report.exported) {
                                    Spacer(Modifier.width(6.dp))
                                    DiagBadge("已导出", c.mint)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${report.timeText} · ${formatSize(report.size)} · 点击导出",
                                color = c.fg3,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(
                            onClick = {
                                CrashLogger.deleteReport(context, report.file)
                                diagRefresh++
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除该报告", tint = c.fg3, modifier = Modifier.size(19.dp))
                        }
                    }
                    if (index != reports.lastIndex) RowDivider(c)
                }
                RowDivider(c)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GhostButton(
                        "全部导出",
                        onClick = {
                            reports.forEach { r -> CrashLogger.shareReport(context, r.file) }
                            diagRefresh++
                        },
                        icon = Icons.Rounded.Share,
                        tint = c.accent
                    )
                    GhostButton(
                        "清空报告",
                        onClick = {
                            CrashLogger.clearReports(context)
                            diagRefresh++
                        },
                        icon = Icons.Rounded.DeleteOutline,
                        tint = c.danger
                    )
                }
            }

            RowDivider(c)

            // 运行日志 app.log
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showRunLog = !showRunLog }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(c.accent.copy(alpha = if (c.glass) 0.22f else 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Description, contentDescription = null, tint = c.accent, modifier = Modifier.size(19.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("运行日志 app.log", color = c.fg, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(2.dp))
                    Text("记录启动、音源解析、播放服务与崩溃前最后一段日志", color = c.fg2, style = MaterialTheme.typography.labelSmall)
                }
                Icon(
                    if (showRunLog) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (showRunLog) "收起" else "展开",
                    tint = c.fg3,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (showRunLog) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (c.glass) Color.White.copy(alpha = 0.06f) else Surface2)
                        .padding(12.dp)
                ) {
                    if (runLog.isBlank()) {
                        Text("暂无运行日志", color = c.fg3, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(
                            runLog,
                            color = c.fg2,
                            fontSize = 10.sp,
                            lineHeight = 14.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GhostButton(
                        "导出运行日志",
                        onClick = {
                            val f = diagDir?.let { File(it, "app.log") }
                            if (f != null && f.exists()) {
                                CrashLogger.shareReport(context, f, "导出运行日志")
                            } else {
                                viewModel.toast("暂无运行日志文件")
                            }
                        },
                        icon = Icons.Rounded.Share,
                        tint = c.accent
                    )
                    GhostButton(
                        "刷新",
                        onClick = { diagRefresh++ },
                        icon = Icons.Rounded.Refresh,
                        tint = c.fg2
                    )
                }
                Spacer(Modifier.height(4.dp))
            }

            Text(
                "日志位置：${diagDir?.absolutePath ?: "应用私有目录/files/diagnostics"}（同时复制到 Android/data/${context.packageName}/files/diagnostics，方便通过 adb pull 或文件管理器取用）",
                color = c.fg3,
                style = MaterialTheme.typography.labelSmall,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }

        // ── 关于 ───────────────────────────────────────────
        SettingsCard(title = "关于", colors = c) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LogoMark(42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("S-Music", color = c.fg, style = MaterialTheme.typography.titleLarge)
                        Text("$APP_VERSION · 个人音乐播放器", color = c.fg2, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.height(14.dp))
                InfoLine(Icons.Rounded.GraphicEq, "播放引擎：应用内直连解析（网易云 / 酷狗 / 酷我 / QQ音乐）+ 内置 fish_music 落雪音源回退；解析在 IO 线程执行，失败自动切换线路。", c)
                Spacer(Modifier.height(8.dp))
                InfoLine(Icons.Rounded.Palette, "界面风格：Material 3 动态取色 / Miuix / COUI，其中 Miuix 与 COUI 直接接入各自官方组件库（真实主题、顶栏、底栏、卡片、按钮、Tab 与偏好项）；液态玻璃是独立材质开关，开启后在任意风格上叠加背景模糊 + 折射（Android 13+ AGSL 透镜与色散，Android 12 模糊，更低版本半透明降级）。", c)
                Spacer(Modifier.height(8.dp))
                InfoLine(Icons.Rounded.Info, "播放页：Apple Music 风格正在播放页 —— 封面模糊氛围背景、大圆角封面（轻点或左滑切歌词）、收藏与歌单入口、可拖动细进度条（剩余时长 -m:ss）、白色圆形播放键与随机/循环；歌词左对齐大号粗体、逐句高亮、远处渐隐，点击任意一句可跳转。", c)
            }
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
    bytes >= 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

@Composable
private fun DiagBadge(text: String, color: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.16f)).padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, color = color, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SettingsCard(title: String, colors: SettingsColors, content: @Composable () -> Unit) {
    // Miuix / COUI 风格（非液态玻璃）：直接使用组件库的真实 Card + 分组标题
    if (UsesLibraryChrome) {
        PlatformSettingsGroup(title = title) { content() }
        return
    }
    val style = CurrentStyle
    val miuix = style == UiStyle.MIUIX
    val coui = style == UiStyle.COUI
    val headerStyle = when {
        coui -> MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.fg)
        miuix -> MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.accent)
        else -> MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, color = colors.fg3)
    }
    val headerPadding = when {
        miuix -> PaddingValues(start = 26.dp, bottom = 7.dp)
        coui -> PaddingValues(start = 20.dp, bottom = 8.dp)
        else -> PaddingValues(start = 10.dp, bottom = 7.dp)
    }
    Column {
        Text(
            title,
            style = headerStyle,
            modifier = Modifier.padding(headerPadding)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(RoundedCornerShape(FlavorCardRadius))
                .padding(vertical = 4.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun RowDivider(c: SettingsColors) {
    val inset = if (IsMiuixStyle || IsCouiStyle) 16.dp else 14.dp
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = inset)
            .height(1.dp)
            .background(
                when {
                    c.glass -> Color.White.copy(alpha = 0.08f)
                    IsMiuixStyle || IsCouiStyle -> Divider.copy(alpha = 0.75f)
                    else -> Divider.copy(alpha = 0.7f)
                }
            )
    )
}

/** 风格选择行：左侧风格示意，右侧名称、标签与说明。 */
@Composable
private fun StyleRow(
    style: UiStyle,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = SettingsColors()
    val p = style.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StyleSwatch(style, Modifier.width(66.dp).height(46.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(style.label, color = if (selected) c.accent else c.fg, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(p.accent.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 1.5.dp)
                ) {
                    Text(style.tag, color = p.accent, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(style.desc, color = c.fg2, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = if (selected) "已选中" else "选择",
            tint = if (selected) c.accent else c.fg3,
            modifier = Modifier.size(21.dp)
        )
    }
}

/** 迷你风格示意：按各风格真实版式绘制（背景、卡片圆角、底栏形态、强调色）。 */
@Composable
private fun StyleSwatch(style: UiStyle, modifier: Modifier = Modifier) {
    val p = style.palette
    val glass = false
    val miuix = style == UiStyle.MIUIX
    val coui = style == UiStyle.COUI
    val fullBar = miuix || coui
    val outerRadius = when (style) {
        UiStyle.COUI -> 10.dp
        UiStyle.MIUIX -> 9.dp
        else -> 8.dp
    }
    val bgBrush = when {
        glass -> Brush.linearGradient(listOf(Color(0xFF0B0E1A), Color(0xFF1B1430), Color(0xFF07131A)))
        else -> Brush.linearGradient(listOf(p.ink, p.ink))
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(outerRadius))
            .background(bgBrush)
            .border(1.dp, if (glass) Color.White.copy(alpha = 0.18f) else p.divider, RoundedCornerShape(outerRadius))
            .padding(horizontal = 5.dp, vertical = 4.dp)
    ) {
        // 顶栏：大标题
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(if (coui) 22.dp else 18.dp).height(4.dp).clip(RoundedCornerShape(50)).background(p.textPrimary.copy(alpha = 0.85f)))
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(6.dp).clip(RoundedCornerShape(2.dp)).background(p.accent))
        }
        Spacer(Modifier.height(4.dp))
        // 内容：卡片 + 封面
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(if (coui) 8.dp else if (miuix) 5.dp else 6.dp))
                .background(if (glass) Color.White.copy(alpha = 0.14f) else p.surface1)
                .then(
                    if (coui) Modifier.border(0.5.dp, Color.Black.copy(alpha = 0.06f), RoundedCornerShape(8.dp)) else Modifier
                )
                .padding(horizontal = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(RoundedCornerShape(if (style == UiStyle.COUI) 6.dp else 3.dp))
                    .background(if (glass) Brush.linearGradient(listOf(Color(0xFF6EA8FF), Color(0xFF9B7BFF))) else Brush.linearGradient(listOf(p.accent, p.accent)))
            )
            Spacer(Modifier.width(3.dp))
            Column(Modifier.weight(1f)) {
                Box(Modifier.fillMaxWidth(0.85f).height(2.5.dp).clip(RoundedCornerShape(50)).background(p.textPrimary.copy(alpha = 0.75f)))
                Spacer(Modifier.height(2.dp))
                Box(Modifier.fillMaxWidth(0.55f).height(2.dp).clip(RoundedCornerShape(50)).background(p.textMuted.copy(alpha = 0.7f)))
            }
        }
        Spacer(Modifier.height(4.dp))
        if (fullBar) {
            // 通栏底栏（Miuix / COUI）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(9.dp)
                    .clip(RoundedCornerShape(bottomStart = outerRadius - 2.dp, bottomEnd = outerRadius - 2.dp))
                    .background(p.surface1)
                    .padding(horizontal = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Box(Modifier.width(9.dp).height(4.dp).clip(RoundedCornerShape(50)).background(p.accent.copy(alpha = 0.22f)))
                Box(Modifier.size(2.5.dp).clip(CircleShape).background(p.textMuted.copy(alpha = 0.7f)))
                Box(Modifier.size(2.5.dp).clip(CircleShape).background(p.textMuted.copy(alpha = 0.7f)))
                Box(Modifier.size(2.5.dp).clip(CircleShape).background(p.textMuted.copy(alpha = 0.7f)))
            }
        } else {
            // 悬浮胶囊底栏（LX / Material / 液态玻璃）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .then(
                        if (glass) {
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.18f))
                                .border(0.5.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(50))
                        } else {
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(p.surface1)
                        }
                    )
                    .padding(horizontal = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Box(Modifier.width(7.dp).height(4.dp).clip(RoundedCornerShape(50)).background(p.accent.copy(alpha = if (glass) 0.55f else 0.18f)))
                Box(Modifier.size(2.5.dp).clip(CircleShape).background(p.textMuted.copy(alpha = 0.7f)))
                Box(Modifier.size(2.5.dp).clip(CircleShape).background(p.textMuted.copy(alpha = 0.7f)))
                Box(Modifier.size(2.5.dp).clip(CircleShape).background(p.textMuted.copy(alpha = 0.7f)))
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    colors: SettingsColors,
    onClick: () -> Unit
) {
    // Miuix / COUI：使用组件库真实的 ArrowPreference（左侧图标作为 startAction）
    if (UsesLibraryChrome) {
        val badge: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.fg3.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = colors.fg2, modifier = Modifier.size(16.dp))
            }
        }
        PlatformArrowPreference(
            title = title,
            summary = subtitle,
            onClick = onClick,
            startAction = badge
        )
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.fg3.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.fg2, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.fg, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = colors.fg2, style = MaterialTheme.typography.labelSmall)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.fg3, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun InfoLine(icon: ImageVector, text: String, colors: SettingsColors) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(9.dp))
        Text(text, color = colors.fg2, style = MaterialTheme.typography.labelSmall, lineHeight = 18.sp)
    }
}
