package com.smusic.app.ui

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/**
 * 液态玻璃背景采样（Apple Liquid Glass 思路，参考 Miuix / COUI 的 layerBackdrop 方案）：
 * 1. 页面背景（以及播放页的封面背景）通过 [liquidBackdropSource] 录制进 GraphicsLayer；
 * 2. 顶栏 / 悬浮底栏 / 迷你播放条 / 控制按钮通过 [liquidGlassSurface] 实时绘制「高斯模糊后的背景副本」，
 *    再叠加染色、顶部高光、底部内阴影、双层玻璃描边与彩色外发光；
 * 3. 顶栏使用 progressive 模式：模糊强度从顶部到底部渐隐，模拟 iOS / Miuix 的顶部渐进模糊。
 */
private class GlassPosition {
    var value: Offset = Offset.Zero
}

@Stable
class GlassBackdropState {
    var source: GraphicsLayer? = null
    var blurred: GraphicsLayer? = null
    var sourcePosition: Offset = Offset.Zero
    var blurRadiusPx: Float = 60f
}

val LocalGlassBackdrop = compositionLocalOf<GlassBackdropState?> { null }

@Composable
fun rememberGlassBackdropState(blurRadius: Dp = 30.dp): GlassBackdropState {
    val source = rememberGraphicsLayer()
    val blurred = rememberGraphicsLayer()
    val state = remember { GlassBackdropState() }
    state.source = source
    state.blurred = blurred
    val density = LocalDensity.current
    SideEffect { state.blurRadiusPx = with(density) { blurRadius.toPx() } }
    return state
}

/** 标记需要被玻璃采样的背景层；每帧录制一次内容并正常绘制。 */
fun Modifier.liquidBackdropSource(state: GlassBackdropState): Modifier = this
    .onGloballyPositioned { state.sourcePosition = it.positionInRoot() }
    .drawWithContent {
        val source = state.source
        val blurred = state.blurred
        if (source == null || blurred == null) {
            drawContent()
            return@drawWithContent
        }
        val sizeInt = IntSize(
            size.width.toInt().coerceAtLeast(1),
            size.height.toInt().coerceAtLeast(1)
        )
        source.record(density = this, layoutDirection = layoutDirection, size = sizeInt) {
            this@drawWithContent.drawContent()
        }
        val radius = state.blurRadiusPx
        blurred.renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && radius > 0f) {
            BlurEffect(radius, radius, TileMode.Clamp)
        } else {
            null
        }
        blurred.record(density = this, layoutDirection = layoutDirection, size = sizeInt) {
            drawLayer(source)
        }
        drawLayer(source)
    }

/**
 * 液态玻璃面板（Apple Liquid Glass 质感）：
 * - 真实背景模糊（由 [liquidBackdropSource] 提供）；
 * - 冷色鲜亮染色 + 顶部柔光 + 左上→右下镜面高光；
 * - 底部内阴影模拟玻璃厚度；
 * - 双层描边：外圈亮白玻璃边 + 内圈细冷光边；
 * - 可选彩色外发光（[glow]）。
 * [progressive] 为 true 时模糊从顶部到底部渐隐（顶部栏用）。
 * 非液态玻璃风格或没有提供背景采样时，自动退化为普通 [glassSurface]。
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape,
    alpha: Float = 1f,
    elevation: Dp = 0.dp,
    progressive: Boolean = false,
    tint: Color? = null,
    glow: Color? = null,
    borderWidth: Dp = 1.2.dp
): Modifier {
    val state = LocalGlassBackdrop.current
    val p = CurrentPalette
    if (!p.glass) return this.glassSurface(shape, alpha, elevation)
    if (state == null) return this.glassSurface(shape, alpha, elevation)

    // 用普通引用保存位置，避免拖动 / 滚动时写入 State 触发重组
    val positionRef = remember { GlassPosition() }
    val w = borderWidth
    return this
        .then(
            if (elevation > 0.dp) {
                Modifier
                    .then(
                        if (glow != null) {
                            Modifier.shadow(
                                elevation, shape, clip = false,
                                ambientColor = glow.copy(alpha = 0.38f),
                                spotColor = glow.copy(alpha = 0.30f)
                            )
                        } else Modifier
                    )
                    .shadow(
                        elevation, shape, clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.52f),
                        spotColor = Color.Black.copy(alpha = 0.52f)
                    )
            } else if (glow != null) {
                Modifier.shadow(
                    10.dp, shape, clip = false,
                    ambientColor = glow.copy(alpha = 0.42f),
                    spotColor = glow.copy(alpha = 0.42f)
                )
            } else Modifier
        )
        .clip(shape)
        .onGloballyPositioned { positionRef.value = it.positionInRoot() }
        .drawWithContent {
            val path = Path()
            path.addOutline(shape.createOutline(size, layoutDirection, this))
            clipPath(path) {
                val blurred = state.blurred
                if (blurred != null) {
                    val dx = state.sourcePosition.x - positionRef.value.x
                    val dy = state.sourcePosition.y - positionRef.value.y
                    if (progressive) {
                        // 顶部强、底部渐隐的渐进模糊
                        val canvas = drawContext.canvas
                        canvas.saveLayer(Rect(0f, 0f, size.width, size.height), Paint())
                        translate(dx, dy) { drawLayer(blurred) }
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Black,
                                0.46f to Color.Black.copy(alpha = 0.94f),
                                0.76f to Color.Black.copy(alpha = 0.52f),
                                1f to Color.Transparent
                            ),
                            blendMode = BlendMode.DstIn
                        )
                        canvas.restore()
                    } else {
                        translate(dx, dy) { drawLayer(blurred) }
                    }
                }
                // ① 鲜亮染色：蓝 / 紫 / 粉，让背景透过玻璃后更通透
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(
                            Color(0xFF7FB2FF).copy(alpha = 0.10f * alpha),
                            Color(0xFF9B7BFF).copy(alpha = 0.05f * alpha),
                            Color(0xFFFF6B8B).copy(alpha = 0.045f * alpha)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                // ② 玻璃本体：顶部偏亮、底部偏暗的半透明体
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.19f * alpha),
                        0.32f to Color.White.copy(alpha = 0.065f * alpha),
                        1f to Color.White.copy(alpha = 0.035f * alpha)
                    )
                )
                if (tint != null) drawRect(color = tint)
                // ③ 镜面高光：左上角斜向柔光
                drawRect(
                    brush = Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.26f * alpha),
                        0.36f to Color.White.copy(alpha = 0.05f * alpha),
                        0.52f to Color.Transparent,
                        1f to Color.Transparent,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height * 0.92f)
                    )
                )
                // ④ 顶部内沿高光
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = 0.26f * alpha),
                        0.085f to Color.Transparent
                    )
                )
                // ⑤ 底部内阴影：玻璃厚度
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.68f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.24f * alpha)
                    )
                )
            }
            drawContent()
            // 外圈玻璃描边：左上最亮 → 中间收敛 → 右下反光
            val rim = Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.92f * alpha),
                0.24f to Color.White.copy(alpha = 0.30f * alpha),
                0.58f to Color.White.copy(alpha = 0.10f * alpha),
                0.82f to Color.White.copy(alpha = 0.26f * alpha),
                1f to Color.White.copy(alpha = 0.62f * alpha),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
            drawPath(path, brush = rim, style = Stroke(width = w.toPx()))
            // 内圈细冷光边，增加玻璃折射层次
            val inset = w.toPx() * 1.6f
            if (size.width > inset * 2 && size.height > inset * 2) {
                val inner = Path()
                inner.addOutline(
                    shape.createOutline(
                        androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
                        layoutDirection,
                        this
                    )
                )
                translate(inset, inset) {
                    drawPath(
                        inner,
                        brush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = 0.16f * alpha),
                            0.5f to Color.Transparent,
                            1f to Color.White.copy(alpha = 0.08f * alpha)
                        ),
                        style = Stroke(width = (w.toPx() * 0.6f))
                    )
                }
            }
        }
}
