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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.capsule.ContinuousCapsule
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.round

/**
 * 悬浮页头（Material 界面用）：按 legado 的 TopAppBar 规格改成紧凑单行顶栏
 * （22sp 标题，不再用 29sp 大标题 + 副标题，高度约 56dp），
 * 玻璃开启时背景换成官方玻璃材质（采样下方页面内容做模糊 / 折射）。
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
                    Modifier.glassTopBarBackground(backdrop, tint = tint.copy(alpha = 0.58f))
                } else {
                    Modifier.background(tint.copy(alpha = 0.96f))
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(start = 16.dp, end = 12.dp),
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
            Text(
                title,
                color = titleColor,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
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
                Spacer(Modifier.width(2.dp))
            }
            LogoMark(28.dp)
        }
    }
}

/**
 * 悬浮胶囊底栏 v3.11 —— 按 legado FloatingBottomBar 重写：
 *
 * - 每个 tab 独立可点击（clickable + Role.Tab），不再用整栏手势判定点击（修复“推荐”点不进去）；
 * - 整栏手势只负责拖拽指示器（超过 touchSlop 才接管，不抢点击）；
 * - 指示滑块：Material 玻璃用「页面采样源 + 隐藏图标副本采样源」合并后做 lens 折射 + 高光 / 内阴影，
 *   按压缩放、松手回弹；COUI 用玻璃胶囊 + 高光；其余为半透明指示色胶囊；
 * - 容器玻璃：Material vibrancy + blur + lens + 高光 / 阴影 + 按压形变；Miuix 胶囊透镜 AGSL + 描边；
 *   COUI 提饱和 + blur + 高光；关闭玻璃时为带阴影的纯色胶囊。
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
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val light = IsLightTheme
    val engine = CurrentGlassEngine
    val scope = rememberCoroutineScope()
    val glass = backdrop != null
    val capsuleShape: Shape = if (engine == GlassEngine.MATERIAL) ContinuousCapsule else RoundedCornerShape(50)
    val containerColor = when {
        !glass -> surfaceColor
        engine == GlassEngine.MATERIAL -> surfaceColor.copy(alpha = 0.62f)
        engine == GlassEngine.MIUIX -> surfaceColor.copy(alpha = 0.66f)
        else -> surfaceColor.copy(alpha = 0.72f)
    }
    val indicatorColor = when {
        engine == GlassEngine.COUI -> if (light) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.12f)
        light -> Color.Black.copy(alpha = 0.10f)
        else -> Color.White.copy(alpha = 0.10f)
    }
    val tabsBackdrop = rememberDockTabsBackdrop(backdrop)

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
            val horizontalPadding = 4.dp
            val horizontalPaddingPx = with(density) { horizontalPadding.toPx() }
            val cellDp = (maxWidth - horizontalPadding * 2) / n
            val cellPx = with(density) { cellDp.toPx() }.coerceAtLeast(1f)
            val maxX = cellPx * (n - 1)
            val indicatorX = remember(cellPx) { Animatable(selectedIndex * cellPx) }
            val press = remember { Animatable(0f) }
            val velocity = remember { Animatable(0f) }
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
                Modifier.dockCapsuleGlass(
                    backdrop = backdrop,
                    tint = containerColor,
                    shape = capsuleShape,
                    pressProgress = { press.value },
                    blurRadius = 12.dp,
                    lensRadius = 10.dp
                )
            } else {
                Modifier
                    .graphicsLayer {
                        val p = press.value
                        scaleX = 1f + 0.03f * p
                        scaleY = 1f + 0.03f * p
                    }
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
                    .then(dockModifier)
                    .pointerInput(n, cellPx) {
                        // 只处理指示器拖拽：超过 touchSlop 才接管；点击交给每个 tab 自己的 clickable
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val startX = down.position.x
                            var draggingNow = false
                            var origin = 0f
                            val tracker = VelocityTracker().apply {
                                addPosition(down.uptimeMillis, down.position)
                            }
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                tracker.addPosition(change.uptimeMillis, change.position)
                                val dx = change.position.x - startX
                                if (!draggingNow && abs(dx) > viewConfiguration.touchSlop) {
                                    draggingNow = true
                                    dragging = true
                                    val fingerCenter = down.position.x - horizontalPaddingPx - cellPx / 2f
                                    val onIndicator = abs(fingerCenter - indicatorX.value) < cellPx / 2f
                                    origin = if (onIndicator) indicatorX.value else fingerCenter.coerceIn(0f, maxX)
                                    scope.launch { press.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 600f)) }
                                    if (!onIndicator) {
                                        scope.launch {
                                            indicatorX.animateTo(origin, spring(dampingRatio = 0.8f, stiffness = 600f))
                                        }
                                    }
                                }
                                if (draggingNow) {
                                    val x = rubberbandClamp(origin + dx, 0f, maxX, cellPx * 0.4f)
                                    scope.launch { indicatorX.snapTo(x) }
                                    change.consume()
                                }
                            }
                            if (draggingNow) {
                                val fling = tracker.calculateVelocity().x
                                val finalIndex = round((indicatorX.value + fling * 0.12f) / cellPx)
                                    .toInt().coerceIn(0, n - 1)
                                dragging = false
                                scope.launch {
                                    velocity.snapTo(fling / cellPx)
                                    launch { velocity.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 220f)) }
                                    indicatorX.animateTo(
                                        finalIndex * cellPx,
                                        spring(dampingRatio = 0.86f, stiffness = 420f),
                                        initialVelocity = fling
                                    )
                                }
                                scope.launch { press.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 300f)) }
                                if (finalIndex != currentSelectedIndex) {
                                    currentOnSelect(tabs[finalIndex])
                                }
                            }
                        }
                    }
            ) {
                // 1) 每个 tab 独立可点击（可访问性 Role.Tab），图标 / 文字随选中与按压缩放
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = horizontalPadding),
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
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(capsuleShape)
                                .clickable(
                                    interactionSource = null,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = { currentOnSelect(item) }
                                )
                                .semantics { this.selected = isSelected },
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
                                        val s = iconScale * (1f + 0.2f * press.value)
                                        scaleX = s
                                        scaleY = s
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

                // 2) Material 指示滑块采样用的隐藏图标副本（alpha=0，无触摸节点）
                if (tabsBackdrop != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .clearAndSetSemantics {}
                            .alpha(0f)
                            .dockTabsBackdropSource(tabsBackdrop)
                            .padding(horizontal = horizontalPadding),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tabs.forEach { item ->
                            val isSelected = item == selected
                            val tint = if (isSelected) accent else mutedColor
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        val s = (if (isSelected) 1.12f else 1f) * (1f + 0.2f * press.value)
                                        scaleX = s
                                        scaleY = s
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    item.icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp)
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

                // 3) 指示滑块（玻璃胶囊，盖在图标上）
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = horizontalPadding)
                        .graphicsLayer { translationX = indicatorX.value }
                        .width(cellDp)
                        .height(56.dp)
                        .then(
                            if (backdrop != null) {
                                Modifier.dockIndicatorGlass(
                                    backdrop = backdrop,
                                    tabs = tabsBackdrop,
                                    indicatorColor = indicatorColor,
                                    shape = capsuleShape,
                                    pressProgress = { press.value },
                                    velocity = { velocity.value },
                                    scaleX = { 1f + 0.08f * press.value },
                                    scaleY = { 1f + 0.08f * press.value }
                                )
                            } else {
                                Modifier
                                    .padding(vertical = 0.dp)
                                    .clip(capsuleShape)
                                    .background(indicatorColor, capsuleShape)
                            }
                        )
                )
            }
        }
    }
}

private fun rubberbandClamp(x: Float, min: Float, max: Float, dimension: Float): Float = when {
    x < min -> min - (min - x) * 0.32f / (1f + (min - x) / dimension * 0.6f)
    x > max -> max + (x - max) * 0.32f / (1f + (x - max) / dimension * 0.6f)
    else -> x
}
