package com.smusic.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smusic.app.AppViewModel
import com.smusic.app.BuildConfig
import com.smusic.app.data.EngineState

/** 我的：个人中心（头像、统计、设置 / 音源 / 关于入口）。更多个人功能在后续版本加入。 */
@Composable
fun MineScreen(
    viewModel: AppViewModel,
    onOpenSettings: () -> Unit,
    onOpenSources: () -> Unit
) {
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()
    val glass = CurrentPalette.glass
    val fg = if (glass) Color.White else TextPrimary
    val fg2 = if (glass) Color.White.copy(alpha = 0.68f) else TextSecondary
    val fg3 = if (glass) Color.White.copy(alpha = 0.46f) else TextMuted
    val accent = if (glass) Color(0xFF9CC2FF) else Coral

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ── 个人卡片 ──
        item(key = "profile") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (glass) Modifier.liquidGlassSurface(RoundedCornerShape(28.dp), elevation = 18.dp, glow = Color(0xFF6EA8FF))
                        else Modifier.glassSurface(RoundedCornerShape(if (IsMiuixStyle) 16.dp else 24.dp), elevation = 0.dp)
                    )
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LogoMark(58.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("S-Music", color = fg, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "本地音乐 · 落雪音源 · 多平台搜索",
                            color = fg2,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.16f))
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text("v${BuildConfig.VERSION_NAME}", color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("个人音乐播放器", color = fg3, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // ── 数据统计 ──
        item(key = "stats") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(Icons.Rounded.FavoriteBorder, favorites.size.toString(), "收藏", Modifier.weight(1f))
                StatCard(Icons.Rounded.History, history.size.toString(), "最近", Modifier.weight(1f))
                StatCard(Icons.Rounded.QueueMusic, playlists.size.toString(), "歌单", Modifier.weight(1f))
            }
        }

        // ── 入口列表 ──
        item(key = "entries") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(RoundedCornerShape(if (IsMiuixStyle) 16.dp else 24.dp), elevation = if (IsCouiStyle) 10.dp else 0.dp)
                    .padding(vertical = 4.dp)
            ) {
                val sourceSubtitle = when (val s = engineState) {
                    is EngineState.Ready -> "当前音源：${s.name}"
                    is EngineState.Loading -> "正在加载「${s.name}」…"
                    is EngineState.Error -> "音源异常：${s.name}"
                    EngineState.Idle -> "管理落雪自定义音源脚本"
                }
                MineRow(
                    icon = Icons.Rounded.Settings,
                    title = "设置",
                    subtitle = "界面风格、播放解析、默认音质与诊断日志",
                    onClick = onOpenSettings
                )
                MineDivider()
                MineRow(
                    icon = Icons.Rounded.CloudDownload,
                    title = "音源管理",
                    subtitle = sourceSubtitle,
                    onClick = onOpenSources
                )
                MineDivider()
                MineRow(
                    icon = Icons.Rounded.Info,
                    title = "关于 S-Music",
                    subtitle = "版本 v${BuildConfig.VERSION_NAME} · 个人学习与音乐欣赏",
                    onClick = onOpenSettings
                )
            }
        }

        // ── 后续功能预告 ──
        item(key = "coming") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassSurface(RoundedCornerShape(22.dp))
                    .padding(16.dp)
            ) {
                Text("更多个人功能正在路上", color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "· 账号登录与多端同步\n· 云端歌单与备份\n· 主题中心与自定义外观\n· 播放统计与年度听歌报告",
                    color = fg2,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 21.sp
                )
            }
        }
    }
}

@Composable
private fun StatCard(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier) {
    val glass = CurrentPalette.glass
    val fg = if (glass) Color.White else TextPrimary
    val fg2 = if (glass) Color.White.copy(alpha = 0.62f) else TextSecondary
    val accent = if (glass) Color(0xFF9CC2FF) else Coral
    Column(
        modifier = modifier
            .glassSurface(RoundedCornerShape(if (IsMiuixStyle) 16.dp else 20.dp))
            .padding(vertical = 14.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(7.dp))
        Text(value, color = fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(1.dp))
        Text(label, color = fg2, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun MineRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val glass = CurrentPalette.glass
    val fg = if (glass) Color.White else TextPrimary
    val fg2 = if (glass) Color.White.copy(alpha = 0.62f) else TextSecondary
    val accent = if (glass) Color(0xFF9CC2FF) else Coral
    val iconBg = if (glass) Color.White.copy(alpha = 0.10f) else Coral.copy(alpha = 0.12f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = fg, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = fg2, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = if (glass) Color.White.copy(alpha = 0.40f) else TextMuted,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun MineDivider() {
    val glass = CurrentPalette.glass
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(if (glass) Color.White.copy(alpha = 0.08f) else Divider.copy(alpha = 0.75f))
    )
}
