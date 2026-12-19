package com.smusic.app.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asComposeRenderEffect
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
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 液态玻璃材质（Liquid Glass）——重新实现，并按系统能力分三档降级：
 *
 * ┌──────────────┬──────────────────────────────────────────────────────────┐
 * │ Android 13+  │ 背景采样 → 高斯模糊 → AGSL RuntimeShader 折射：           │
 * │ (API 33+)    │ 圆角矩形 SDF 计算边缘距离，边缘附近按法线方向向内弯曲采样，│
 * │              │ R/B 通道做微小色散（色边），模拟真实玻璃透镜；            │
 * ├──────────────┼──────────────────────────────────────────────────────────┤
 * │ Android 12   │ 高斯模糊背景 + 玻璃染色 / 高光 / 描边（无折射）           │
 * │ (API 31-32)  │                                                          │
 * ├──────────────┼──────────────────────────────────────────────────────────┤
 * │ Android 8-11 │ 半透明渐变玻璃本体 + 高光 / 描边（无模糊，保证性能与兼容）│
 * └──────────────┴──────────────────────────────────────────────────────────┘
 *
 * 所有档位共用同一套玻璃表现：背景采样（GraphicsLayer 录制）+ 冷色鲜亮染色 +
 * 左上→右下镜面高光 + 顶部内沿高光 + 底部内阴影 + 双层描边 + 可选外发光。
 * 液态玻璃是独立开关（设置 → 材质 → 液态玻璃），开启后由 [IsGlassEnabled] 驱动。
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

/** 标记需要被玻璃采样的背景层；每帧录制一次内容并正常绘制（同时生成模糊副本）。 */
fun Modifier.liquidBackdropSource(state: GlassBackdropState): Modifier = this
    .onGloballyPositioned { state.sourcePosition = it.positionInRoot() }
    .drawWithContent {
        val source = state.source
        val blurred = state.blurred
        if (source == null) {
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
        // 只有 Android 12+ 才生成模糊副本；更低版本直接绘制原背景，不做无效录制
        if (blurred != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val radius = state.blurRadiusPx
            blurred.renderEffect = if (radius > 0f) {
                BlurEffect(radius, radius, TileMode.Clamp)
            } else {
                null
            }
            blurred.record(density = this, layoutDirection = layoutDirection, size = sizeInt) {
                drawLayer(source)
            }
        }
        drawLayer(source)
    }

// ── AGSL 玻璃折射着色器（Android 13+） ─────────────────────

private const val GLASS_REFRACTION_AGSL = """
uniform shader content;
uniform float2 uSize;
uniform float uRadius;
uniform float uRefraction;
uniform float uAmount;
uniform float uDispersion;

float roundedBoxSDF(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - (halfSize - float2(radius, radius));
    float2 outside = max(q, float2(0.0, 0.0));
    return length(outside) + min(max(q.x, q.y), 0.0) - radius;
}

half4 main(float2 coord) {
    float2 halfSize = uSize * 0.5;
    float2 p = coord - halfSize;
    float sdf = roundedBoxSDF(p, halfSize, uRadius);
    float inside = -sdf;
    float band = max(uRefraction, 1.0);
    float t = 1.0 - clamp(inside / band, 0.0, 1.0);
    // SDF 梯度 = 向外的法线方向
    float gx = roundedBoxSDF(p + float2(1.0, 0.0), halfSize, uRadius) - sdf;
    float gy = roundedBoxSDF(p + float2(0.0, 1.0), halfSize, uRadius) - sdf;
    float len = max(length(float2(gx, gy)), 0.0001);
    float2 dir = float2(gx, gy) / len;
    // 边缘带内按二次曲线向内弯折采样：越靠近边缘折射越强
    float bend = t * t * uAmount * band;
    float2 base = coord - dir * bend;
    float2 lo = float2(0.5, 0.5);
    float2 hi = uSize - float2(0.5, 0.5);
    float2 mid2 = clamp(base, lo, hi);
    float2 r2 = clamp(base - dir * uDispersion * t, lo, hi);
    float2 b2 = clamp(base + dir * uDispersion * t, lo, hi);
    half4 c = content.eval(mid2);
    float cr = content.eval(r2).r;
    float cb = content.eval(b2).b;
    return half4(half(cr), c.g, half(cb), c.a);
}
"""

@Stable
private class GlassLensShader {
    private var shader: RuntimeShader? = null
    private var failed = false

    fun effect(
        width: Float,
        height: Float,
        radiusPx: Float,
        bandPx: Float,
        amount: Float,
        dispersionPx: Float
    ): RenderEffect? {
        if (Build.VERSION.SDK_INT < 33 || failed) return null
        val sh = shader ?: runCatching { RuntimeShader(GLASS_REFRACTION_AGSL) }
            .getOrElse {
                failed = true
                return null
            }
            .also { shader = it }
        return runCatching {
            sh.setFloatUniform("uSize", width, height)
            sh.setFloatUniform("uRadius", radiusPx)
            sh.setFloatUniform("uRefraction", bandPx)
            sh.setFloatUniform("uAmount", amount)
            sh.setFloatUniform("uDispersion", dispersionPx)
            RenderEffect.createRuntimeShaderEffect(sh, "content")
        }.getOrNull()
    }
}

/**
 * 液态玻璃面板：
 * [progressive] 为 true 时模糊从顶部到底部渐隐（顶栏用）；
 * 其余情况在 Android 13+ 会叠加 AGSL 折射与色散（参考阿里云开发者社区《Miuix + Mochi 液态玻璃》一文的
 * 「能力分级 + RuntimeShader 光学折射」思路）。
 * 液态玻璃开关关闭或没有提供背景采样时，自动退化为普通 [glassSurface]。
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
    if (!IsGlassEnabled || state == null) {
        // 液态玻璃开关未开启（或页面没有提供背景采样）时，退回普通半透明表面，绝不递归调用 glassSurface
        return this
            .clip(shape)
            .then(
                if (elevation > 0.dp) {
                    Modifier.shadow(
                        elevation, shape, clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = 0.22f)
                    )
                } else Modifier
            )
            .background(Color.White.copy(alpha = 0.10f * alpha), shape)
            .border(borderWidth, Color.White.copy(alpha = 0.20f * alpha), shape)
    }

    // 用普通引用保存位置，避免拖动 / 滚动时写入 State 触发重组
    val positionRef = remember { GlassPosition() }
    val lens = remember { GlassLensShader() }
    // Android 13+：模糊背景记录进单独图层后套上 AGSL RuntimeShader 折射
    val lensLayer = rememberGraphicsLayer()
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
                val canBlur = blurred != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                if (canBlur) {
                    val dx = state.sourcePosition.x - positionRef.value.x
                    val dy = state.sourcePosition.y - positionRef.value.y
                    if (progressive) {
                        // 顶部强、底部渐隐的渐进模糊
                        val canvas = drawContext.canvas
                        canvas.saveLayer(Rect(0f, 0f, size.width, size.height), Paint())
                        translate(dx, dy) { drawLayer(blurred!!) }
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
                    } else if (Build.VERSION.SDK_INT >= 33) {
                        // Android 13+：模糊背景送入 AGSL 折射着色器（边缘透镜 + 色散）
                        val density = this
                        val outline = shape.createOutline(size, layoutDirection, density)
                        val cornerPx = (outline as? Outline.Rounded)?.roundRect?.let { rr ->
                            max(
                                max(rr.topLeftCornerRadius.x, rr.topRightCornerRadius.x),
                                max(rr.bottomLeftCornerRadius.x, rr.bottomRightCornerRadius.x)
                            )
                        } ?: (min(size.width, size.height) * 0.5f)
                        val bandPx = with(density) { 22.dp.toPx() }.coerceAtMost(min(size.width, size.height) * 0.42f)
                        val dispersionPx = bandPx * 0.07f
                        val effect = lens.effect(
                            width = size.width,
                            height = size.height,
                            radiusPx = cornerPx.coerceAtMost(min(size.width, size.height) * 0.5f),
                            bandPx = bandPx,
                            amount = 0.55f,
                            dispersionPx = dispersionPx
                        )
                        if (effect != null) {
                            val composeEffect = effect.asComposeRenderEffect()
                            lensLayer.renderEffect = composeEffect
                            lensLayer.record(
                                density = this,
                                layoutDirection = layoutDirection,
                                size = IntSize(
                                    size.width.roundToInt().coerceAtLeast(1),
                                    size.height.roundToInt().coerceAtLeast(1)
                                )
                            ) {
                                translate(dx, dy) { drawLayer(blurred!!) }
                            }
                            drawLayer(lensLayer)
                        } else {
                            translate(dx, dy) { drawLayer(blurred!!) }
                        }
                    } else {
                        translate(dx, dy) { drawLayer(blurred!!) }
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
                // ② 玻璃本体：顶部偏亮、底部偏暗的半透明体（低版本无模糊时略增不透明度保证可读性）
                val bodyBoost = if (canBlur) 1f else 1.9f
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = (0.19f * bodyBoost).coerceAtMost(0.9f) * alpha),
                        0.32f to Color.White.copy(alpha = (0.065f * bodyBoost).coerceAtMost(0.9f) * alpha),
                        1f to Color.White.copy(alpha = (0.035f * bodyBoost).coerceAtMost(0.9f) * alpha)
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