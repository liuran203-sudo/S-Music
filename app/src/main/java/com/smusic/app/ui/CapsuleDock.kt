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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * 页面顶栏（Material 界面默认使用；Miuix / COUI 开启液态玻璃时也切换为本顶栏，
 * 避免原生顶栏自带底色与玻璃叠加“打架”）。开启液态玻璃时带顶部渐进模糊与发丝线。
 */
@Composable
fun GlassPageHeader(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    titleColor: Color = TextPrimary,
    subtitleColor: Color = TextSecondary
) {
    Box(
        modifier
            .fillMaxWidth()
            .then(if (IsGlassEnabled) Modifier.glassBarBlur(GlassEdge.TOP) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 20.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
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
                Spacer(Modifier.width(6.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = titleColor,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.7).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    color = subtitleColor,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            LogoMark(34.dp)
        }
    }
}

/**
 * 悬浮胶囊底栏（胶囊模式开关开启时使用），参考 olbyine 的 LiquidTabBar 与 legado 的 FloatingBottomBar：
 * 64dp 高的悬浮胶囊，选中指示胶囊用弹簧跟随；支持点按切换、左右拖动 + 惯性甩动切换、
 * 按压回弹；开启液态玻璃时整个胶囊为折射玻璃，指示胶囊带主色染色与高光。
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
    val indicator = remember { Animatable(selectedIndex.toFloat()) }
    var dragValue by remember { mutableStateOf<Float?>(null) }
    var dragging by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 600f),
        label = "capsule_dock_press"
    )

    LaunchedEffect(selectedIndex) {
        if (!dragging) {
            scope.launch {
                indicator.animateTo(
                    selectedIndex.toFloat(),
                    spring(dampingRatio = 0.74f, stiffness = 420f)
                )
            }
        }
    }

    val pill = RoundedCornerShape(50)
    val light = IsLightTheme

    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .then(
                    if (glass) {
                        Modifier.liquidGlassSurface(pill, elevation = 16.dp)
                    } else {
                        Modifier
                            .shadow(
                                16.dp, pill, clip = false,
                                ambientColor = Color.Black.copy(alpha = if (light) 0.14f else 0.42f),
                                spotColor = Color.Black.copy(alpha = if (light) 0.12f else 0.38f)
                            )
                            .clip(pill)
                            .background(surfaceColor)
                            .border(
                                1.dp,
                                if (light) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.12f),
                                pill
                            )
                    }
                )
                .pointerInput(n) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        val cell = size.width.toFloat() / n
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        var moved = false
                        var lastX = down.position.x
                        var drag = 0f
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            tracker.addPosition(change.uptimeMillis, change.position)
                            drag += change.position.x - lastX
                            lastX = change.position.x
                            if (!moved && abs(drag) > viewConfiguration.touchSlop) {
                                moved = true
                                dragging = true
                            }
                            if (moved) {
                                val target = (selectedIndex + drag / cell).coerceIn(0f, (n - 1).toFloat())
                                dragValue = target
                                change.consume()
                            }
                        }
                        pressed = false
                        val current = dragValue ?: indicator.value
                        if (moved) {
                            val velocity = tracker.calculateVelocity().x
                            val projected = current + (velocity / cell) * 0.14f
                            val target = (if (abs(velocity) > 420f) round(projected) else round(current))
                                .toInt()
                                .coerceIn(0, n - 1)
                            dragging = true
                            dragValue = null
                            scope.launch {
                                indicator.snapTo(current)
                                indicator.animateTo(
                                    target.toFloat(),
                                    spring(dampingRatio = 0.78f, stiffness = 380f)
                                )
                                dragging = false
                            }
                            if (target != selectedIndex) onSelect(tabs[target])
                        } else {
                            val idx = (down.position.x / cell).toInt().coerceIn(0, n - 1)
                            dragging = true
                            dragValue = null
                            scope.launch {
                                indicator.snapTo(current)
                                indicator.animateTo(
                                    idx.toFloat(),
                                    spring(dampingRatio = 0.72f, stiffness = 420f)
                                )
                                dragging = false
                            }
                            if (idx != selectedIndex) onSelect(tabs[idx])
                        }
                    }
                }
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val cellDp = maxWidth / n
                val cellPx = with(density) { cellDp.toPx() }
                val insetPx = with(density) { 4.dp.toPx() }
                val indicatorShape = RoundedCornerShape(50)
                // 选中指示胶囊：弹簧跟随 + 拖动
                val indicatorPosition = dragValue ?: indicator.value
                Box(
                    modifier = Modifier
                        .offset { IntOffset((cellPx * indicatorPosition + insetPx).roundToInt(), 0) }
                        .width(cellDp - 8.dp)
                        .fillMaxHeight()
                        .padding(vertical = 7.dp)
                        .clip(indicatorShape)
                        .background(
                            if (glass) {
                                Brush.verticalGradient(
                                    listOf(
                                        accent.copy(alpha = 0.34f),
                                        accent.copy(alpha = 0.18f)
                                    )
                                )
                            } else {
                                Brush.verticalGradient(
                                    listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.14f))
                                )
                            }
                        )
                        .border(
                            1.dp,
                            if (glass) Color.White.copy(alpha = 0.34f) else accent.copy(alpha = 0.30f),
                            indicatorShape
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
                            label = "capsule_dock_tint"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.14f else 1f,
                            animationSpec = spring(dampingRatio = 0.5f, stiffness = 520f),
                            label = "capsule_dock_icon"
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                        ) {
                            Icon(
                                item.icon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier = Modifier
                                    .size(23.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                item.label,
                                color = tint,
                                fontSize = 10.5.sp,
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
