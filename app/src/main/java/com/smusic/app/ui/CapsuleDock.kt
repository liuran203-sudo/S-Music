package com.smusic.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.capsule.ContinuousCapsule
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.round

/**
 * 悬浮页头（Material 界面用）：沿用原来的大标题布局，
 * 只是把背景从纯色换成官方玻璃材质（采样下方页面内容做渐进模糊），关闭玻璃时仍是原来的纯色底。
 */
@Composable
fun GlassPageHeader(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    titleColor: Color = TextPrimary,
    subtitleColor: Color = TextSecondary,
    onSearch: (() -> Unit)? = null,
    backdrop: AppGlassBackdrop? = LocalGlassBackdrop.current,
    tint: Color = Ink
) {
    Box(
        modifier
            .fillMaxWidth()
            .then(
                if (backdrop != null) {
                    Modifier.glassTopBarBackground(backdrop, tint = tint.copy(alpha = 0.55f))
                } else {
                    Modifier.background(tint.copy(alpha = 0.96f))
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "返回",
                        tint = titleColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = titleColor,
                    fontSize = 29.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.7).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    color = subtitleColor,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onSearch != null) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onSearch),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = "搜索",
                        tint = titleColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            LogoMark(32.dp)
        }
    }
}

/**
 * 悬浮胶囊底栏 v3.10 —— 按 legado FloatingBottomBar 重写：
 *
 * - 高度 64dp，Material 用 Kyant0 的 ContinuousCapsule 连续胶囊，Miuix / COUI 用圆角 50% 胶囊；
 * - 液态玻璃开启时由各引擎官方库绘制：Material = vibrancy + blur + lens + 高光/阴影，
 *   Miuix = blur + 胶囊透镜 AGSL + 描边，COUI = 提饱和 + blur；关闭时为带阴影的纯色胶囊；
 * - 指示胶囊弹簧跟随，支持点按、左右拖动（rubberband 回弹）与松手惯性甩动，按压时图标放大；
 * - 只改变底栏本身，不改页面背景与卡片。
 */
@Composable
fun CapsuleDock(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: AppGlassBackdrop? = LocalGlassBackdrop.current,
    accent: Color = Coral,
    onAccent: Color = OnAccent,
    surfaceColor: Color = Surface1,
    itemColor: Color = TextPrimary,
    mutedColor: Color = TextSecondary
) {
    val tabs = MainTab.entries
    val n = tabs.size
    val selectedIndex = tabs.indexOf(selected).coerceAtLeast(0)
    val light = IsLightTheme
    val engine = CurrentGlassEngine
    val scope = rememberCoroutineScope()
    val glass = backdrop != null
    val capsuleShape: Shape = if (engine == GlassEngine.MATERIAL) ContinuousCapsule else RoundedCornerShape(50)
    val containerColor = when {
        !glass -> surfaceColor
        engine == GlassEngine.MATERIAL -> surfaceColor.copy(alpha = 0.62f)
        engine == GlassEngine.MIUIX -> surfaceColor.copy(alpha = 0.66f)
        else -> surfaceColor.copy(alpha = 0.74f)
    }
    val indicatorColor = when {
        engine == GlassEngine.COUI -> Color.Transparent
        light -> Color.Black.copy(alpha = 0.10f)
        else -> Color.White.copy(alpha = 0.10f)
    }

    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 8.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth().height(64.dp)
        ) {
            val density = LocalDensity.current
            val cellDp = maxWidth / n
            val cellPx = with(density) { cellDp.toPx() }
            val maxX = cellPx * (n - 1)
            val indicatorX = remember(cellPx) { Animatable(selectedIndex * cellPx) }
            val press = remember { Animatable(0f) }
            var dragging by remember { mutableStateOf(false) }

            LaunchedEffect(selectedIndex, cellPx) {
                if (!dragging) {
                    indicatorX.animateTo(
                        selectedIndex * cellPx,
                        spring(dampingRatio = 0.74f, stiffness = 400f)
                    )
                }
            }

            val dockModifier = if (backdrop != null) {
                Modifier.capsuleGlass(
                    backdrop = backdrop,
                    tint = containerColor,
                    shape = capsuleShape,
                    blurRadius = 12.dp,
                    lensRadius = 10.dp
                )
            } else {
                Modifier
                    .shadow(
                        4.dp, capsuleShape, clip = false,
                        ambientColor = Color.Black.copy(alpha = if (light) 0.14f else 0.40f),
                        spotColor = Color.Black.copy(alpha = if (light) 0.12f else 0.36f)
                    )
                    .clip(capsuleShape)
                    .background(containerColor, capsuleShape)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = press.value
                        scaleX = 1f + 0.03f * p
                        scaleY = 1f + 0.03f * p
                    }
                    .then(dockModifier)
                    .pointerInput(n, cellPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val start = indicatorX.value
                            val fingerX = down.position.x - cellPx / 2f
                            val onIndicator = abs(fingerX - start) < cellPx / 2f
                            val origin = if (onIndicator) start else fingerX.coerceIn(0f, maxX)
                            dragging = true
                            scope.launch { press.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 600f)) }
                            if (!onIndicator) {
                                scope.launch {
                                    indicatorX.animateTo(origin, spring(dampingRatio = 0.8f, stiffness = 600f))
                                }
                            }
                            val tracker = VelocityTracker().apply { addPosition(down.uptimeMillis, down.position) }
                            var moved = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                tracker.addPosition(change.uptimeMillis, change.position)
                                val dx = change.position.x - down.position.x
                                if (!moved && abs(dx) > viewConfiguration.touchSlop) moved = true
                                if (moved) {
                                    val x = rubberbandClamp(origin + dx, 0f, maxX, cellPx * 0.4f)
                                    scope.launch { indicatorX.snapTo(x) }
                                    change.consume()
                                }
                            }
                            val flingVelocity = tracker.calculateVelocity().x
                            val finalIndex = if (moved) {
                                round((indicatorX.value + flingVelocity * 0.12f) / cellPx).toInt()
                            } else {
                                (down.position.x / cellPx).toInt()
                            }.coerceIn(0, n - 1)
                            dragging = false
                            scope.launch {
                                indicatorX.animateTo(
                                    finalIndex * cellPx,
                                    spring(dampingRatio = 0.86f, stiffness = 420f),
                                    initialVelocity = if (moved) flingVelocity else 0f
                                )
                            }
                            scope.launch { press.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 300f)) }
                            if (finalIndex != selectedIndex) onSelect(tabs[finalIndex])
                        }
                    }
            ) {
                if (indicatorColor.alpha > 0f) {
                    Box(
                        modifier = Modifier
                            .width(cellDp)
                            .fillMaxHeight()
                            .graphicsLayer { translationX = indicatorX.value }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                            .clip(capsuleShape)
                            .background(indicatorColor, capsuleShape)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { item ->
                        val isSelected = item == selected
                        val tint by animateColorAsState(
                            targetValue = if (isSelected) accent else mutedColor,
                            animationSpec = tween(220),
                            label = "dock_tint"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 1f,
                            animationSpec = spring(dampingRatio = 0.5f, stiffness = 520f),
                            label = "dock_icon"
                        )
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                item.icon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                item.label,
                                color = tint,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun rubberbandClamp(x: Float, min: Float, max: Float, dimension: Float): Float = when {
    x < min -> min - (min - x) * 0.32f / (1f + (min - x) / dimension * 0.6f)
    x > max -> max + (x - max) * 0.32f / (1f + (x - max) / dimension * 0.6f)
    else -> x
}
