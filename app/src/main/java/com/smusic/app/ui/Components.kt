package com.smusic.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.smusic.app.data.Playlist
import com.smusic.app.data.Song
import com.smusic.app.data.UiStyle
import com.smusic.app.player.PlayerUiState

// ───────────────────────── 面板基础 ─────────────────────────

/**
 * 现代简约面板（按风格自动切换材质与圆角）：
 * - 液态玻璃：半透明高光渐变 + 1dp 高光描边 + 柔和投影；
 * - MIUIX（HyperOS / Miuix）：16dp 圆角纯色卡片、无描边无阴影；
 * - COUI（ColorOS 17）：24dp 大圆角卡片 + 柔和外阴影；
 * - LX / Material：surface1 卡片 + 轻投影。
 */
@Composable
fun Modifier.glassSurface(
    shape: Shape,
    alpha: Float = 1f,
    elevation: Dp = 0.dp
): Modifier {
    val p = CurrentPalette
    val style = CurrentStyle
    // 风格统一圆角：Miuix 卡片 16dp、COUI 卡片 24dp（胶囊 / 圆形保持原样）
    val effectiveShape: Shape = when {
        style == UiStyle.MIUIX && shape is RoundedCornerShape -> RoundedCornerShape(16.dp)
        style == UiStyle.COUI && shape is RoundedCornerShape -> RoundedCornerShape(24.dp)
        else -> shape
    }
    return when {
        p.glass -> {
            val fill = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.18f * alpha),
                    Color.White.copy(alpha = 0.05f * alpha)
                )
            )
            val edge = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.44f * alpha),
                    Color.White.copy(alpha = 0.08f * alpha)
                )
            )
            this
                .then(
                    if (elevation > 0.dp) {
                        Modifier.shadow(
                            elevation, effectiveShape, clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.45f),
                            spotColor = Color.Black.copy(alpha = 0.45f)
                        )
                    } else Modifier
                )
                .clip(effectiveShape)
                .background(fill, effectiveShape)
                .border(1.dp, edge, effectiveShape)
        }
        style == UiStyle.MIUIX -> {
            // HyperOS：纯色卡片，不描边、不投影
            this
                .clip(effectiveShape)
                .background(p.surface1, effectiveShape)
        }
        style == UiStyle.COUI -> {
            // ColorOS 17：大圆角卡片 + 柔和外阴影
            this
                .shadow(
                    10.dp, effectiveShape, clip = false,
                    ambientColor = Color.Black.copy(alpha = if (p.isLight) 0.10f else 0.42f),
                    spotColor = Color.Black.copy(alpha = if (p.isLight) 0.08f else 0.36f)
                )
                .clip(effectiveShape)
                .background(p.surface1, effectiveShape)
        }
        else -> {
            this
                .then(
                    if (elevation > 0.dp) {
                        Modifier.shadow(
                            elevation, effectiveShape, clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.10f),
                            spotColor = Color.Black.copy(alpha = 0.10f)
                        )
                    } else Modifier
                )
                .clip(effectiveShape)
                .background(p.surface1, effectiveShape)
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(CardRadius),
    alpha: Float = 1f,
    elevation: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.glassSurface(shape, alpha, elevation = elevation), content = content)
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 21.dp,
    tint: Color = TextPrimary,
    filled: Boolean = false
) {
    val shape = CircleShape
    Box(
        modifier = modifier
            .size(size)
            .then(
                when {
                    filled -> Modifier
                        .shadow(6.dp, shape, clip = false, ambientColor = Coral.copy(alpha = 0.35f), spotColor = Coral.copy(alpha = 0.35f))
                        .clip(shape)
                        .background(Coral)
                    CurrentPalette.glass -> Modifier.liquidGlassSurface(shape, tint = Color.White.copy(alpha = 0.04f))
                    else -> Modifier
                        .clip(shape)
                        .background(Surface2)
                }
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (filled) OnAccent else tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** 页面内标题（现代版：无竖条，仅字号字重层级）。 */
@Composable
fun ScreenHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, style = MaterialTheme.typography.titleLarge)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun AppBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val palette = CurrentPalette
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.ink)
            .drawBehind {
                when (palette.bgStyle) {
                    BgStyle.FLAT -> Unit
                    BgStyle.GRADIENT -> {
                        drawRect(
                            Brush.verticalGradient(
                                listOf(palette.ink, palette.inkSoft, palette.surface1)
                            )
                        )
                        // 顶部主题色柔光，让浅色底不显得死板
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(palette.accent.copy(alpha = if (palette.isLight) 0.10f else 0.12f), Color.Transparent),
                                center = Offset(size.width * 0.92f, -size.height * 0.02f),
                                radius = size.width * 0.95f
                            )
                        )
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(palette.accent2.copy(alpha = if (palette.isLight) 0.07f else 0.09f), Color.Transparent),
                                center = Offset(size.width * 0.05f, size.height * 0.55f),
                                radius = size.width * 0.85f
                            )
                        )
                    }
                    BgStyle.LIQUID -> {
                        // 深空蓝紫底 + 高饱和流动光斑，作为玻璃面板的模糊采样源
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color(0xFF070B18), Color(0xFF0A0718), Color(0xFF05060C)),
                                start = Offset(0f, 0f),
                                end = Offset(size.width, size.height)
                            )
                        )
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF3D7BFF).copy(alpha = 0.58f), Color(0xFF2E5BFF).copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(size.width * 0.10f, size.height * 0.04f),
                                radius = size.width * 1.02f
                            )
                        )
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF9B5CFF).copy(alpha = 0.52f), Color(0xFF6E3BFF).copy(alpha = 0.14f), Color.Transparent),
                                center = Offset(size.width * 0.96f, size.height * 0.20f),
                                radius = size.width * 0.94f
                            )
                        )
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFFF5C8A).copy(alpha = 0.36f), Color.Transparent),
                                center = Offset(size.width * 0.14f, size.height * 0.90f),
                                radius = size.width * 0.92f
                            )
                        )
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF22D3C5).copy(alpha = 0.32f), Color.Transparent),
                                center = Offset(size.width * 0.90f, size.height * 0.76f),
                                radius = size.width * 0.78f
                            )
                        )
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFFFB86B).copy(alpha = 0.14f), Color.Transparent),
                                center = Offset(size.width * 0.62f, size.height * 0.46f),
                                radius = size.width * 0.62f
                            )
                        )
                        // 左上 → 右下的柔和斜向光带，让玻璃折射出更明显的明暗层次
                        drawRect(
                            Brush.linearGradient(
                                listOf(Color.White.copy(alpha = 0.06f), Color.Transparent, Color.White.copy(alpha = 0.03f)),
                                start = Offset(0f, 0f),
                                end = Offset(size.width, size.height * 0.8f)
                            )
                        )
                    }
                }
            }
    ) {
        content()
    }
}

@Composable
fun LogoMark(size: Dp = 40.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .shadow(8.dp, RoundedCornerShape(size * 0.30f), clip = false, ambientColor = Coral.copy(alpha = 0.35f), spotColor = Coral.copy(alpha = 0.35f))
            .clip(RoundedCornerShape(size * 0.30f))
            .background(Brush.linearGradient(listOf(Coral, CoralGradient.last()))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "S",
            color = OnAccent,
            fontWeight = FontWeight.Black,
            fontSize = (size.value * 0.52f).sp
        )
    }
}

@Composable
fun PlatformBadge(sourceKey: String, modifier: Modifier = Modifier) {
    val platform = com.smusic.app.data.Platform.of(sourceKey)
    val isLocal = sourceKey == "local"
    val color = when {
        isLocal -> Mint
        platform != null -> Color(platform.colorArgb)
        else -> TextSecondary
    }
    val label = when {
        isLocal -> "本地"
        platform != null -> platform.shortLabel
        else -> sourceKey.uppercase()
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 12.sp
        )
    }
}

@Composable
fun QualityBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Amber.copy(alpha = 0.14f))
            .padding(horizontal = 5.dp, vertical = 1.5.dp)
    ) {
        Text(
            text = text,
            color = Amber,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 12.sp
        )
    }
}

@Composable
fun CoverArt(song: Song?, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(12.dp)) {
    val fallback = Brush.linearGradient(listOf(Surface3, Surface2))
    val imgUrl = song?.img.orEmpty()
    Box(
        modifier = modifier
            .clip(shape)
            .background(fallback),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = TextMuted,
            modifier = Modifier.fillMaxSize(0.40f)
        )
        if (imgUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(imgUrl).crossfade(true).build(),
                contentDescription = song?.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
        }
    }
}

@Composable
fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val glass = CurrentPalette.glass
    val shape = CircleShape
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .then(
                if (glass) {
                    Modifier
                        .shadow(8.dp, shape, clip = false, ambientColor = Coral.copy(alpha = 0.30f), spotColor = Coral.copy(alpha = 0.30f))
                        .clip(shape)
                        .background(Brush.linearGradient(listOf(Color(0xFF6EA8FF), Color(0xFF9B7BFF))))
                } else {
                    Modifier
                        .shadow(6.dp, shape, clip = false, ambientColor = Coral.copy(alpha = 0.30f), spotColor = Coral.copy(alpha = 0.30f))
                        .clip(shape)
                        .background(Coral)
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (glass) Color.White else OnAccent, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = if (glass) Color.White else OnAccent,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun GhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tint: Color = TextSecondary,
    enabled: Boolean = true
) {
    val shape = CircleShape
    Row(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .then(
                if (CurrentPalette.glass) Modifier.glassSurface(shape)
                else Modifier.clip(shape).background(Surface2)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(text = text, color = tint, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SelectChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dotColor: Color? = null
) {
    val shape = CircleShape
    val glass = CurrentPalette.glass
    Row(
        modifier = modifier
            .then(
                when {
                    glass && selected -> Modifier.glassSurface(shape).border(1.dp, Color.White.copy(alpha = 0.45f), shape)
                    glass -> Modifier.glassSurface(shape)
                    selected -> Modifier.clip(shape).background(Coral)
                    else -> Modifier.clip(shape).background(Surface2)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dotColor != null) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(dotColor))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            color = when {
                glass -> if (selected) Color.White else Color.White.copy(alpha = 0.72f)
                selected -> OnAccent
                else -> TextSecondary
            },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
fun KeywordChip(keyword: String, onClick: () -> Unit) {
    val shape = CircleShape
    Text(
        text = keyword,
        color = if (CurrentPalette.glass) Color.White.copy(alpha = 0.86f) else TextSecondary,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .then(if (CurrentPalette.glass) Modifier.glassSurface(shape) else Modifier.clip(shape).background(Surface2))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
    )
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = if (CurrentPalette.glass) Color.White else TextPrimary,
            fontWeight = FontWeight.SemiBold
        )
        if (actionText != null && onAction != null) {
            Text(
                actionText,
                style = MaterialTheme.typography.labelMedium,
                color = if (CurrentPalette.glass) Color.White.copy(alpha = 0.78f) else Coral,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(if (CurrentPalette.glass) Color.White.copy(alpha = 0.08f) else Surface2),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (CurrentPalette.glass) Color.White.copy(alpha = 0.8f) else TextMuted, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = if (CurrentPalette.glass) Color.White else TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = if (CurrentPalette.glass) Color.White.copy(alpha = 0.62f) else TextSecondary,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            action()
        }
    }
}

/** 现代悬浮播放条：液态玻璃为真实背景模糊玻璃胶囊，其余风格为卡片 + 细进度线。 */
@Composable
fun MiniPlayer(
    state: PlayerUiState,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit
) {
    val song = state.currentSong ?: return
    val progress = if (state.durationMs > 0L) {
        (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val glass = CurrentPalette.glass
    val shape = when (CurrentStyle) {
        UiStyle.MIUIX -> RoundedCornerShape(16.dp)
        UiStyle.COUI -> RoundedCornerShape(24.dp)
        UiStyle.LIQUID -> RoundedCornerShape(26.dp)
        else -> RoundedCornerShape(22.dp)
    }
    val fg = if (glass) Color.White else TextPrimary
    val fg2 = if (glass) Color.White.copy(alpha = 0.72f) else TextSecondary
    val accent = if (glass) Color.White else Coral
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (glass) Modifier.liquidGlassSurface(shape, elevation = 20.dp, glow = Color(0xFF6EA8FF))
                else Modifier.glassSurface(
                    shape,
                    elevation = when {
                        IsCouiStyle -> 10.dp
                        IsMiuixStyle -> 0.dp
                        else -> 8.dp
                    }
                )
            )
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CoverArt(song, Modifier.size(48.dp), RoundedCornerShape(14.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.name,
                    color = fg,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val subtitle = when {
                    state.isLoading -> "正在解析播放地址…"
                    state.error != null -> state.error
                    else -> song.singer
                }
                Text(
                    subtitle,
                    color = if (state.error != null && !state.isLoading) (if (glass) Color(0xFFFFB4B8) else Danger) else fg2,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (state.isLoading) {
                Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = accent, strokeWidth = 2.dp)
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .then(
                            if (glass) {
                                Modifier
                                    .liquidGlassSurface(CircleShape, tint = Color.White.copy(alpha = 0.10f), borderWidth = 1.dp)
                                    .border(0.8.dp, Color.White.copy(alpha = 0.34f), CircleShape)
                            } else {
                                Modifier.clip(CircleShape).background(Coral)
                            }
                        )
                        .clickable(onClick = onToggle),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "暂停" else "播放",
                        tint = if (glass) Color.White else OnAccent,
                        modifier = Modifier.size(25.dp)
                    )
                }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(38.dp)) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "下一首",
                    tint = fg2,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        // 底部进度线：液态玻璃下为带微光的渐变线
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(if (glass) Color.White.copy(alpha = 0.14f) else Divider)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(progress)
                    .fillMaxHeight()
                    .then(
                        if (glass) {
                            Modifier.background(Brush.horizontalGradient(listOf(Color(0xFF8FB8FF), Color(0xFFB49CFF), Color(0xFFFF9DB8))))
                        } else {
                            Modifier.background(accent)
                        }
                    )
            )
        }
        Spacer(Modifier.height(9.dp))
    }
}

/** 现代歌曲行：圆角封面 / 歌名 + 平台与歌手 / 时长与音质 / 更多。 */
@Composable
fun SongRow(
    song: Song,
    onClick: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    index: Int? = null,
    moreIcon: ImageVector = Icons.Rounded.MoreVert,
    moreDescription: String = "更多"
) {
    val glass = CurrentPalette.glass
    val miuix = IsMiuixStyle
    val coui = IsCouiStyle
    val accent = if (glass) Color(0xFF8FB8FF) else Coral
    val fg = if (glass) Color.White else TextPrimary
    val fg2 = if (glass) Color.White.copy(alpha = 0.62f) else TextSecondary
    val fg3 = if (glass) Color.White.copy(alpha = 0.48f) else TextMuted
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(if (coui) 18.dp else 16.dp))
            .background(
                when {
                    glass && isCurrent -> Color.White.copy(alpha = 0.10f)
                    glass -> Color.Transparent
                    isCurrent -> Coral.copy(alpha = if (miuix || coui) 0.10f else 0.08f)
                    else -> Color.Transparent
                }
            )
            .clickable(onClick = onClick)
            .padding(start = 8.dp, end = 2.dp, top = if (miuix || coui) 8.dp else 7.dp, bottom = if (miuix || coui) 8.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (index != null) {
            Text(
                text = index.toString().padStart(2, '0'),
                color = if (isCurrent) accent else fg3,
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(26.dp)
            )
            Spacer(Modifier.width(4.dp))
        }
        CoverArt(song, Modifier.size(48.dp), RoundedCornerShape(12.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                song.name,
                color = if (isCurrent) accent else fg,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlatformBadge(song.source)
                Spacer(Modifier.width(6.dp))
                Text(
                    listOf(song.singer, song.albumName).filter { it.isNotBlank() }.joinToString(" · "),
                    color = fg2,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (isCurrent) {
                Icon(
                    if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
            } else {
                Text(song.interval.ifBlank { "--:--" }, color = fg3, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(3.dp))
            song.qualityBadge?.let { QualityBadge(it) }
        }
        IconButton(onClick = onMore, modifier = Modifier.size(36.dp)) {
            Icon(moreIcon, contentDescription = moreDescription, tint = fg3, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
fun SheetActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    tint: Color = TextPrimary,
    subtitle: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongMenuSheet(
    song: Song,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Surface1,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Divider, width = 38.dp, height = 4.dp) }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CoverArt(song, Modifier.size(52.dp), RoundedCornerShape(14.dp))
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        listOf(song.singer, song.albumName).filter { it.isNotBlank() }.joinToString(" · "),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            SheetActionRow(Icons.Rounded.PlayArrow, "立即播放", onPlay)
            SheetActionRow(
                icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                title = if (isFavorite) "取消收藏" else "收藏到我的喜欢",
                onClick = onToggleFavorite,
                tint = if (isFavorite) Coral else TextPrimary
            )
            SheetActionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "添加到歌单", onAddToPlaylist)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    song: Song,
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onAdd: (Playlist) -> Unit,
    onCreateAndAdd: (String) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Surface1,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Divider, width = 38.dp, height = 4.dp) }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 26.dp)) {
            Text("添加到歌单", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(3.dp))
            Text(
                "${song.name} · ${song.singer}",
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(14.dp))
            if (showCreate) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { if (it.length <= 24) newName = it },
                    singleLine = true,
                    placeholder = { Text("输入歌单名称", color = TextMuted) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Coral,
                        unfocusedBorderColor = Divider,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = Coral,
                        focusedContainerColor = Surface2,
                        unfocusedContainerColor = Surface2
                    )
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton("取消", onClick = { showCreate = false; newName = "" }, modifier = Modifier.weight(1f))
                    PrimaryPillButton(
                        "创建并添加",
                        onClick = {
                            val name = newName.trim()
                            if (name.isNotEmpty()) {
                                onCreateAndAdd(name)
                                newName = ""
                                showCreate = false
                            }
                        },
                        modifier = Modifier.weight(1f),
                        enabled = newName.isNotBlank()
                    )
                }
            } else {
                SheetActionRow(Icons.Rounded.Add, "新建歌单并添加", onClick = { showCreate = true }, tint = Coral)
                if (playlists.isEmpty()) {
                    Text(
                        "还没有歌单，先创建一个吧",
                        color = TextMuted,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 16.dp, horizontal = 4.dp)
                    )
                } else {
                    LazyColumn(Modifier.heightIn(max = 320.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                        items(playlists, key = { it.id }) { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onAdd(p) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlaylistCover(p.name, Modifier.size(44.dp), RoundedCornerShape(12.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${p.songs.size} 首歌曲", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = Coral, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistCover(name: String, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(16.dp)) {
    val palette = CurrentPalette
    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(palette.accent.copy(alpha = 0.26f), palette.surface3))),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.AutoMirrored.Rounded.QueueMusic,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.fillMaxSize(0.44f)
        )
    }
}
