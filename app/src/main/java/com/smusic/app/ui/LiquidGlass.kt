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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asComposeRenderEffect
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
 * 液态玻璃材质（Liquid Glass），按系统图形能力分三档降级，参考 Mochi Compose / 阿里云开发者社区
 * 《Miuix + Mochi 液态玻璃》的“能力分级 + RuntimeShader 光学折射 + 统一材质根配置”思路：
 *
 * ┌──────────────┬──────────────────────────────────────────────────────────┐
 * │ Android 13+  │ 背景采样 → 高斯模糊 → AGSL RuntimeShader 折射：           │
 * │ (API 33+)    │ 圆角矩形 SDF 求边缘带，带内沿法线向内弯折采样（透镜边缘），│
 * │              │ R/B 通道微小色散；                                        │
 * ├──────────────┼──────────────────────────────────────────────────────────┤
 * │ Android 12   │ 高斯模糊背景 + 玻璃本体 / 高光 / 描边（无折射）           │
 * │ (API 31-32)  │                                                          │
 * ├──────────────┼──────────────────────────────────────────────────────────┤
 * │ Android 8-11 │ 半透明玻璃本体 + 高光 / 描边（无模糊，保证性能与兼容）    │
 * └──────────────┴──────────────────────────────────────────────────────────┘
 *
 * 视觉上只保留中性玻璃：通透本体 + 顶部镜面高光 + 边缘细描边，不再叠加彩色染色与外发光；
 * 浅色主题为“亮玻璃”（乳白半透明 + 深色发丝边），深色主题为“暗玻璃”（烟灰半透明 + 亮边）。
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
fun rememberGlassBackdropState(blurRadius: Dp = 28.dp): GlassBackdropState {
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
    float gx = roundedBoxSDF(p + float2(1.0, 0.0), halfSize, uRadius) - sdf;
    float gy = roundedBoxSDF(p + float2(0.0, 1.0), halfSize, uRadius) - sdf;
    float len = max(length(float2(gx, gy)), 0.0001);
    float2 dir = float2(gx, gy) / len;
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
 * 液态玻璃面板。
 * [progressive] 为 true 时模糊从顶部到底部渐隐（顶栏用）；
 * 其余情况在 Android 13+ 叠加 AGSL 边缘折射与轻微色散。
 * 液态玻璃开关关闭或没有背景采样时退化为普通半透明表面。
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape,
    alpha: Float = 1f,
    elevation: Dp = 0.dp,
    progressive: Boolean = false,
    tint: Color? = null,
    borderWidth: Dp = 1.dp
): Modifier {
    val state = LocalGlassBackdrop.current
    val light = IsLightTheme
    if (!IsGlassEnabled || state == null) {
        return this
            .clip(shape)
            .then(
                if (elevation > 0.dp) {
                    Modifier.shadow(
                        elevation, shape, clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.18f),
                        spotColor = Color.Black.copy(alpha = 0.18f)
                    )
                } else Modifier
            )
            .background(
                if (light) Color.White.copy(alpha = 0.72f * alpha) else Color(0xFF1C1C1E).copy(alpha = 0.72f * alpha),
                shape
            )
            .border(borderWidth, if (light) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.14f), shape)
    }

    val positionRef = remember { GlassPosition() }
    val lens = remember { GlassLensShader() }
    val lensLayer = rememberGraphicsLayer()
    val w = borderWidth
    return this
        .then(
            if (elevation > 0.dp) {
                Modifier.shadow(
                    elevation, shape, clip = false,
                    ambientColor = Color.Black.copy(alpha = if (light) 0.12f else 0.46f),
                    spotColor = Color.Black.copy(alpha = if (light) 0.12f else 0.46f)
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
                        val density = this
                        val outline = shape.createOutline(size, layoutDirection, density)
                        val cornerPx = (outline as? Outline.Rounded)?.roundRect?.let { rr ->
                            max(
                                max(rr.topLeftCornerRadius.x, rr.topRightCornerRadius.x),
                                max(rr.bottomLeftCornerRadius.x, rr.bottomRightCornerRadius.x)
                            )
                        } ?: (min(size.width, size.height) * 0.5f)
                        val bandPx = with(density) { 18.dp.toPx() }.coerceAtMost(min(size.width, size.height) * 0.40f)
                        val dispersionPx = bandPx * 0.05f
                        val effect = lens.effect(
                            width = size.width,
                            height = size.height,
                            radiusPx = cornerPx.coerceAtMost(min(size.width, size.height) * 0.5f),
                            bandPx = bandPx,
                            amount = 0.46f,
                            dispersionPx = dispersionPx
                        )
                        if (effect != null) {
                            lensLayer.renderEffect = effect.asComposeRenderEffect()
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
                // ① 玻璃本体：顶部略亮、底部略沉的中性半透明体
                val boost = if (canBlur) 1f else 1.8f
                val topAlpha = (if (light) 0.58f else 0.16f) * boost
                val midAlpha = (if (light) 0.42f else 0.085f) * boost
                val bottomAlpha = (if (light) 0.34f else 0.06f) * boost
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = (topAlpha * alpha).coerceAtMost(0.92f)),
                        0.38f to Color.White.copy(alpha = (midAlpha * alpha).coerceAtMost(0.92f)),
                        1f to Color.White.copy(alpha = (bottomAlpha * alpha).coerceAtMost(0.92f))
                    )
                )
                if (tint != null) drawRect(color = tint)
                // ② 镜面高光：左上角斜向柔光
                drawRect(
                    brush = Brush.linearGradient(
                        0f to Color.White.copy(alpha = (if (light) 0.55f else 0.20f) * alpha),
                        0.34f to Color.White.copy(alpha = 0.04f * alpha),
                        0.55f to Color.Transparent,
                        1f to Color.Transparent,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height * 0.9f)
                    )
                )
                // ③ 顶部内沿高光（玻璃厚度受光面）
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = (if (light) 0.70f else 0.26f) * alpha),
                        0.07f to Color.Transparent
                    )
                )
                // ④ 底部内阴影：玻璃厚度
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.72f to Color.Transparent,
                        1f to Color.Black.copy(alpha = (if (light) 0.05f else 0.18f) * alpha)
                    )
                )
            }
            drawContent()
            // 外圈描边：左上受光最亮 → 右下收敛；浅色主题右下用深色发丝线勾边
            val rim = if (light) {
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.95f * alpha),
                    0.30f to Color.White.copy(alpha = 0.55f * alpha),
                    0.62f to Color.Black.copy(alpha = 0.05f * alpha),
                    0.86f to Color.Black.copy(alpha = 0.09f * alpha),
                    1f to Color.Black.copy(alpha = 0.14f * alpha),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            } else {
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.62f * alpha),
                    0.26f to Color.White.copy(alpha = 0.20f * alpha),
                    0.58f to Color.White.copy(alpha = 0.06f * alpha),
                    0.82f to Color.White.copy(alpha = 0.16f * alpha),
                    1f to Color.White.copy(alpha = 0.40f * alpha),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            }
            drawPath(path, brush = rim, style = Stroke(width = w.toPx()))
        }
}
