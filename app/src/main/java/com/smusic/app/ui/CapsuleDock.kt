package com.smusic.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.round

/**
 * 悬浮在内容之上的页头：不占布局、不遮挡内容，液态玻璃开启时对下方内容做多层渐进模糊，
 * 内容从页头后面滚过时仍能透出来（模糊显示而不是盖住）；关闭玻璃时为纯色底避免文字重叠。
 */
@Composable
fun GlassPageHeader(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    titleColor: Color = TextPrimary,
    subtitleColor: Color = TextSecondary,
    onSearch: (() -> Unit)? = null
) {
    val source = LocalBackdropSource.current ?: LocalGlassBackdrop.current?.source
    val light = IsLightTheme
    Box(
        modifier
            .fillMaxWidth()
            .then(
                if (IsGlassEnabled && source != null) {
                    Modifier.gradualBlur(
                        source = source,
                        edge = BlurEdge.TOP,
                        strength = 24.dp,
                        layers = 5,
                        tint = if (light) Color.White.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.30f),
                        solid = 52.dp
                    )
                } else {
                    Modifier.background(CurrentPalette.ink.copy(alpha = 0.96f))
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
 * 悬浮底栏（悬浮底栏开关开启时使用），按 olbyine LiquidTabBar 实现：
 * 64dp 玻璃胶囊，指示胶囊弹簧跟随；点按、左右拖动（rubberband 回弹）、松手惯性甩动；
 * 液态玻璃开启时采样下方内容层做折射 + 色散 + 模糊，内容透过底栏显示而不是被盖住。
 */
@Composable
fun CapsuleDock(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Coral,
    onAccent: Color = OnAccent,
    surfaceColor: Color = Surface1,
    itemColor: Color = TextPrimary,
    mutedColor: Color = TextSecondary,
    glass: Boolean = IsGlassEnabled
) {
    val tabs = MainTab.entries
    val n = tabs.size
    val selectedIndex = tabs.indexOf(selected).coerceAtLeast(0)
    val light = IsLightTheme
    val source = LocalBackdropSource.current ?: LocalGlassBackdrop.current?.source
    val useGlass = glass && IsGlassEnabled && source != null
    val scope = rememberCoroutineScope()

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
            val dockShape = RoundedCornerShape(32.dp)

            LaunchedEffect(selectedIndex, cellPx) {
                if (!dragging) {
                    indicatorX.animateTo(
                        selectedIndex * cellPx,
                        spring(dampingRatio = 0.74f, stiffness = 400f)
                    )
                }
            }

            val dockModifier = if (useGlass) {
                Modifier.glass(
                    source = source,
                    style = GlassStyle(
                        cornerRadius = 32.dp,
                        blur = 9.dp,
                        tint = if (light) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.16f),
                        saturation = 1.55f,
                        lens = true,
                        refractionHeight = 24.dp,
                        refractionAmount = 24.dp,
                        dispersion = true,
                        highlight = Color.White.copy(alpha = if (light) 0.78f else 0.52f),
                        shadow = 14.dp,
                        fallback = surfaceColor,
                        tintFalloff = true
                    )
                )
            } else {
                Modifier
                    .shadow(
                        14.dp, dockShape, clip = false,
                        ambientColor = Color.Black.copy(alpha = if (light) 0.14f else 0.40f),
                        spotColor = Color.Black.copy(alpha = if (light) 0.12f else 0.36f)
                    )
                    .clip(dockShape)
                    .background(surfaceColor)
                    .border(
                        1.dp,
                        if (light) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.12f),
                        dockShape
                    )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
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
                Box(
                    modifier = Modifier
                        .width(cellDp)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = indicatorX.value
                            val p = press.value
                            scaleX = 1f + 0.06f * p
                            scaleY = 1f + 0.06f * p
                        }
                        .padding(horizontal = 4.dp, vertical = 7.dp)
                        .clip(RoundedCornerShape(50))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    accent.copy(alpha = 0.32f),
                                    accent.copy(alpha = 0.14f)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            if (useGlass) Color.White.copy(alpha = 0.38f) else accent.copy(alpha = 0.30f),
                            RoundedCornerShape(50)
                        )
                )
                Row(
                    modifier = Modifier.fillMaxSize(),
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
