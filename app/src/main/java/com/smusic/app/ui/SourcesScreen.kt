package com.smusic.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smusic.app.AppViewModel
import com.smusic.app.data.EngineState
import com.smusic.app.data.Platform
import com.smusic.app.data.Quality
import com.smusic.app.data.UserSource

private data class OnlineSource(val name: String, val desc: String, val url: String, val tag: String)

private val onlineSources = listOf(
    OnlineSource(
        "fish_music（内置同款）",
        "大鱼吃小鱼维护的四平台音源，实测 QQ / 网易 / 酷我 均能返回完整音轨",
        "https://gh-proxy.org/raw.githubusercontent.com/pdone/lx-music-source/main/fish/latest.js",
        "推荐"
    ),
    OnlineSource(
        "轻量音源（四平台多源并行）",
        "QQ / 网易 / 酷狗 / 酷我 多线路并发取链，带音频头校验与缓存，MIT 开源",
        "https://gh-proxy.org/raw.githubusercontent.com/pdone/lx-music-source/main/qingliang/latest.js",
        "轻量"
    ),
    OnlineSource(
        "Huibq_lxmusic源",
        "Huibq 维护的经典落雪音源，稳定简洁",
        "https://gh-proxy.org/raw.githubusercontent.com/pdone/lx-music-source/main/huibq/latest.js",
        "经典"
    ),
    OnlineSource(
        "星海音乐源",
        "万去了了 / 科学大魔王 维护的多平台音乐源",
        "https://gh-proxy.org/raw.githubusercontent.com/pdone/lx-music-source/main/xinghai/latest.js",
        "社区"
    ),
    OnlineSource(
        "聚合 API 接口",
        "lerd 维护的轻量聚合解析接口",
        "https://gh-proxy.org/raw.githubusercontent.com/pdone/lx-music-source/main/juhe/latest.js",
        "轻量"
    )
)

/** 统一的配色取法：液态玻璃用白色系，其余跟随主题。 */
private class SourceColors {
    val glass = CurrentPalette.glass
    val fg: Color = if (glass) Color.White else TextPrimary
    val fg2: Color = if (glass) Color.White.copy(alpha = 0.68f) else TextSecondary
    val fg3: Color = if (glass) Color.White.copy(alpha = 0.48f) else TextMuted
    val accent: Color = if (glass) Color(0xFF9CC2FF) else Coral
    val mint: Color = if (glass) Color(0xFF7BE3C0) else Mint
    val danger: Color = if (glass) Color(0xFFFF9AA0) else Danger
    val amber: Color = if (glass) Color(0xFFFFD27A) else Amber
}

@Composable
private fun Modifier.softChip(shape: Shape = RoundedCornerShape(8.dp)): Modifier =
    if (CurrentPalette.glass) this.glassSurface(shape)
    else this.clip(shape).background(Surface2)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourcesScreen(viewModel: AppViewModel) {
    val context = LocalContext.current
    val sources by viewModel.sources.collectAsStateWithLifecycle()
    val activeId by viewModel.activeSourceId.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val logs by viewModel.sourceLogs.collectAsStateWithLifecycle()
    val importing by viewModel.importing.collectAsStateWithLifecycle()

    var showUrlDialog by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    var urlText by remember { mutableStateOf("") }
    var pasteText by remember { mutableStateOf("") }

    val c = SourceColors()

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                viewModel.toast("读取文件失败，请确认选择的是 .js 脚本文件")
            } else {
                viewModel.importSourceText(text, "文件导入")
            }
        }
    }

    val activeSource = sources.firstOrNull { it.id == activeId }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "active") {
                ActiveSourceCard(activeSource = activeSource, engineState = engineState)
            }

            item(key = "import-actions") {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ImportAction(
                            icon = Icons.Rounded.FolderOpen,
                            title = "文件导入",
                            subtitle = ".js 脚本",
                            modifier = Modifier.weight(1f),
                            enabled = !importing
                        ) { filePicker.launch(arrayOf("*/*")) }
                        ImportAction(
                            icon = Icons.Rounded.Link,
                            title = "链接导入",
                            subtitle = "在线地址",
                            modifier = Modifier.weight(1f),
                            enabled = !importing
                        ) {
                            urlText = ""
                            showUrlDialog = true
                        }
                        ImportAction(
                            icon = Icons.Rounded.ContentPaste,
                            title = "粘贴代码",
                            subtitle = "JS 文本",
                            modifier = Modifier.weight(1f),
                            enabled = !importing
                        ) {
                            pasteText = ""
                            showPasteDialog = true
                        }
                    }
                    if (importing) {
                        Row(
                            modifier = Modifier.padding(top = 10.dp, start = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(Modifier.size(14.dp), color = c.accent, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("正在下载、校验并初始化音源脚本…", color = c.accent, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item(key = "online-header") {
                Column(Modifier.padding(top = 4.dp)) {
                    SectionHeader("在线音源库")
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "脚本来自开源社区项目 pdone/lx-music-source，点击条目即可下载并校验导入",
                        color = c.fg3,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            items(onlineSources, key = { it.name }) { src ->
                OnlineSourceRow(src, importing = importing) { viewModel.importSourceUrl(src.url) }
            }

            item(key = "installed-header") {
                Column(Modifier.padding(top = 8.dp)) {
                    SectionHeader("已安装音源", actionText = "共 ${sources.size} 个", onAction = null)
                }
            }

            items(sources, key = { it.id }) { source ->
                InstalledSourceRow(
                    source = source,
                    isActive = source.id == activeId,
                    engineState = engineState,
                    importing = importing,
                    onActivate = { viewModel.activateSource(source.id) },
                    onDelete = { viewModel.deleteSource(source.id) }
                )
            }

            item(key = "logs") {
                Column(Modifier.padding(top = 4.dp)) {
                    SectionHeader(
                        "运行日志",
                        actionText = if (showLogs) "收起" else "展开 ${logs.size} 条",
                        onAction = { showLogs = !showLogs }
                    )
                    if (showLogs) {
                        Spacer(Modifier.height(8.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassSurface(RoundedCornerShape(20.dp))
                                .padding(14.dp)
                        ) {
                            if (logs.isEmpty()) {
                                Text("暂无日志，启用或导入音源后会在这里显示运行信息。", color = c.fg3, style = MaterialTheme.typography.bodySmall)
                            } else {
                                logs.takeLast(24).forEach { line ->
                                    Text(
                                        line,
                                        color = c.fg2,
                                        fontSize = 10.5.sp,
                                        lineHeight = 15.sp,
                                        fontFamily = FontFamily.Monospace,
                                        modifier = Modifier.padding(vertical = 1.dp)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                GhostButton(
                                    "清空日志",
                                    onClick = { viewModel.clearSourceLogs() },
                                    icon = Icons.Rounded.DeleteOutline,
                                    tint = c.fg2
                                )
                            }
                        }
                    }
                }
            }

            item(key = "protocol") {
                ProtocolCard()
            }

            item(key = "copyright") {
                Text(
                    "请尊重版权，本应用及第三方音源仅供个人学习交流，请勿用于商业用途。",
                    color = c.fg3,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp, start = 4.dp, end = 4.dp)
                )
            }
        }
    }

    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = { showUrlDialog = false },
            containerColor = Surface1,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("链接导入音源", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text("输入落雪（LX）音源脚本的直链地址（.js）", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = urlText,
                        onValueChange = { urlText = it.trim() },
                        placeholder = { Text("https://example.com/latest.js", color = TextMuted) },
                        singleLine = false,
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        colors = dialogFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val url = urlText.trim()
                        showUrlDialog = false
                        viewModel.importSourceUrl(url)
                    },
                    enabled = urlText.trim().startsWith("http") && !importing
                ) {
                    Text("下载并导入", color = if (urlText.trim().startsWith("http") && !importing) Coral else TextMuted, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUrlDialog = false }) { Text("取消", color = TextSecondary) }
            }
        )
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            containerColor = Surface1,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            shape = RoundedCornerShape(24.dp),
            title = { Text("粘贴音源脚本", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column {
                    Text("粘贴完整的落雪（LX）自定义音源 JavaScript 代码", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        placeholder = { Text("/**\n * @name 我的音源\n * @version 1.0.0\n */\n...", color = TextMuted) },
                        shape = RoundedCornerShape(14.dp),
                        colors = dialogFieldColors(),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 260.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val script = pasteText
                        showPasteDialog = false
                        viewModel.importSourceText(script, "粘贴导入")
                    },
                    enabled = pasteText.trim().length >= 40 && !importing
                ) {
                    Text("校验并导入", color = if (pasteText.trim().length >= 40 && !importing) Coral else TextMuted, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text("取消", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun dialogFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Coral,
    unfocusedBorderColor = Divider,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = Coral,
    focusedContainerColor = Surface2,
    unfocusedContainerColor = Surface2
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveSourceCard(activeSource: UserSource?, engineState: EngineState) {
    val c = SourceColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(RoundedCornerShape(24.dp))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("当前音源", color = c.fg3, style = MaterialTheme.typography.labelSmall)
                Spacer(Modifier.height(4.dp))
                Text(
                    activeSource?.name ?: "尚未选择音源",
                    color = c.fg,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            val (dot, label) = when (engineState) {
                is EngineState.Ready -> c.mint to "已就绪"
                is EngineState.Loading -> c.amber to "加载中"
                is EngineState.Error -> c.danger to "异常"
                EngineState.Idle -> c.fg3 to "未启用"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .softChip(CircleShape)
                    .padding(horizontal = 11.dp, vertical = 6.dp)
            ) {
                if (engineState is EngineState.Loading) {
                    CircularProgressIndicator(Modifier.size(11.dp), color = c.amber, strokeWidth = 1.6.dp)
                } else {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
                }
                Spacer(Modifier.width(6.dp))
                Text(label, color = dot, style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(14.dp))
        when (engineState) {
            is EngineState.Ready -> {
                if (engineState.supported.isEmpty()) {
                    Text("该音源没有声明可用平台", color = c.fg2, style = MaterialTheme.typography.bodySmall)
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        engineState.supported.forEach { (key, support) ->
                            if (Platform.of(key) == null) return@forEach
                            Row(
                                modifier = Modifier
                                    .softChip(RoundedCornerShape(10.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlatformBadge(key)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    support.qualitys.mapNotNull { Quality.of(it)?.shortLabel }.joinToString(" · ").ifBlank { "默认音质" },
                                    color = c.fg2,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
            is EngineState.Loading -> {
                Text("正在初始化「${engineState.name}」的 QuickJS 运行时，请稍候…", color = c.fg2, style = MaterialTheme.typography.bodySmall)
            }
            is EngineState.Error -> {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = c.danger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "初始化失败：${engineState.message}。可在下方重试启用，或更换其他音源。",
                        color = c.danger,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            EngineState.Idle -> {
                Text("音源按需启用。未启用自定义音源时，播放会自动使用内置 fish_music 音源解析。", color = c.fg2, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ImportAction(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val c = SourceColors()
    Column(
        modifier = modifier
            .height(86.dp)
            .glassSurface(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(c.accent.copy(alpha = if (c.glass) 0.22f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (enabled) c.accent else c.fg3, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(title, color = if (enabled) c.fg else c.fg3, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = c.fg3, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun OnlineSourceRow(src: OnlineSource, importing: Boolean, onImport: () -> Unit) {
    val c = SourceColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(RoundedCornerShape(20.dp))
            .clickable(enabled = !importing, onClick = onImport)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(c.accent.copy(alpha = if (c.glass) 0.22f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    src.name,
                    color = c.fg,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                TagBadge(src.tag, c.mint)
            }
            Spacer(Modifier.height(3.dp))
            Text(src.desc, color = c.fg2, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            if (importing) "处理中" else "导入",
            color = if (importing) c.fg3 else c.accent,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledSourceRow(
    source: UserSource,
    isActive: Boolean,
    engineState: EngineState,
    importing: Boolean,
    onActivate: () -> Unit,
    onDelete: () -> Unit
) {
    val c = SourceColors()
    val loadingThis = engineState is EngineState.Loading && engineState.sourceId == source.id
    val errorThis = (engineState as? EngineState.Error)?.takeIf { it.sourceId == source.id }
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (c.glass && isActive) {
                    Modifier.glassSurface(shape).glassSurface(shape)
                } else Modifier.glassSurface(shape)
            )
            .padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                source.name,
                color = c.fg,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (source.builtIn) {
                Spacer(Modifier.width(6.dp))
                TagBadge("内置", c.mint)
            }
            if (isActive) {
                Spacer(Modifier.width(6.dp))
                TagBadge(
                    if (loadingThis) "加载中" else if (errorThis != null) "异常" else "使用中",
                    if (errorThis != null) c.danger else c.accent
                )
            }
        }
        val meta = buildString {
            if (source.version.isNotBlank()) append(if (source.version.startsWith("v", true)) source.version else "v${source.version}")
            if (source.author.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(source.author)
            }
        }
        if (meta.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(meta, color = c.fg3, style = MaterialTheme.typography.labelSmall)
        }
        if (source.description.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(source.description, color = c.fg2, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(10.dp))
        val keys = source.platformKeys()
        if (keys.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                keys.forEach { key ->
                    val qs = source.supported[key]?.qualitys.orEmpty().mapNotNull { Quality.of(it)?.shortLabel }
                    Row(
                        modifier = Modifier
                            .softChip(RoundedCornerShape(9.dp))
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlatformBadge(key)
                        if (qs.isNotEmpty()) {
                            Spacer(Modifier.width(5.dp))
                            Text(qs.joinToString("/"), color = c.fg3, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        } else {
            Text("尚未获取到支持平台，启用后会自动更新", color = c.fg3, style = MaterialTheme.typography.labelSmall)
        }
        if (errorThis != null) {
            Spacer(Modifier.height(8.dp))
            Text("错误：${errorThis.message}", color = c.danger, style = MaterialTheme.typography.bodySmall)
        }
        if (!isActive || errorThis != null || !source.builtIn) {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!isActive) {
                    GhostButton("启用", onClick = onActivate, icon = Icons.Rounded.Check, tint = c.accent, enabled = !importing)
                } else if (errorThis != null) {
                    GhostButton("重试启用", onClick = onActivate, icon = Icons.Rounded.Refresh, tint = c.accent, enabled = !importing)
                }
                if (!source.builtIn) {
                    GhostButton("删除", onClick = onDelete, icon = Icons.Rounded.DeleteOutline, tint = c.fg2, enabled = !importing)
                }
            }
        }
    }
}

@Composable
private fun TagBadge(text: String, color: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.16f)).padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text, color = color, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ProtocolCard() {
    val c = SourceColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = c.fg3, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text("什么是落雪音源？", color = c.fg, style = MaterialTheme.typography.titleSmall)
        }
        Spacer(Modifier.height(9.dp))
        Text(
            "• 落雪音乐（LX Music）的自定义源是一段 JavaScript 脚本，文件头部用 @name、@version、@author 等注释描述自身。\n" +
                "• 脚本通过 globalThis.lx 暴露 musicUrl 解析能力，可使用 lx.request、lx.utils（AES / RSA / MD5 / Base64）和定时器。\n" +
                "• S-Music 内置与 LX Music 移动版一致的 QuickJS 运行时，可直接导入社区 .js 音源脚本。\n" +
                "• 歌曲搜索与歌词来自各平台公开接口，实际播放地址由当前启用的音源脚本或内置直连解析提供。",
            color = c.fg2,
            style = MaterialTheme.typography.bodySmall,
            lineHeight = 19.sp
        )
    }
}
