package com.smusic.app.ui

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 液态玻璃引擎（Liquid Glass v3.7），参考 olbyine-music 的 Backdrop/GlassSystem 与
 * legado-with-MD3 的 MiuixBarEffects / TopBarLiquidGlass：
 *
 * ┌──────────────┬──────────────────────────────────────────────────────────┐
 * │ Android 13+  │ 背景采样 → 高斯模糊 + 饱和度矩阵（vibrancy）→ AGSL 折射： │
 * │ (API 33+)    │ 圆角矩形 SDF 求边缘带，带内沿法线向内弯折采样（透镜边缘），│
 * │              │ R/G/B 三次采样做可见光谱色散，重力感应方向受光高光；      │
 * ├──────────────┼──────────────────────────────────────────────────────────┤
 * │ Android 12   │ 高斯模糊 + 饱和度提亮 + 玻璃本体 / 虹彩 / 高光 / 描边      │
 * │ (API 31-32)  │                                                          │
 * ├──────────────┼──────────────────────────────────────────────────────────┤
 * │ Android 8-11 │ 半透明玻璃本体 + 彩色光晕 / 高光 / 描边（无模糊）         │
 * └──────────────┴──────────────────────────────────────────────────────────┘
 *
 * 采样源必须只是“氛围背景层”（[AmbientBackground] 里的彩色光晕），而不是整页 UI，
 * 这样玻璃面板才能真正折射/模糊底下的色彩，不会出现递归采样或一片灰白。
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
    var blurRadiusPx: Float = 48f
    var saturation: Float = 1.55f
}

val LocalGlassBackdrop = compositionLocalOf<GlassBackdropState?> { null }

/** 重力感应得到的受光方向（屏幕坐标系，指向光源），驱动玻璃边缘高光随姿态变化。 */
@Stable
class GlassLightState {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(-1f)
}

val LocalGlassLight = compositionLocalOf<GlassLightState?> { null }

@Composable
fun rememberGlassLightState(): GlassLightState {
    val context = LocalContext.current
    val state = remember { GlassLightState() }
    DisposableEffect(Unit) {
        val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = event.values.getOrNull(0) ?: 0f
                val gy = event.values.getOrNull(1) ?: 0f
                // 设备竖直时重力 gy≈+9.8（屏幕 y 向下）；光源方向取 (gx, -gy) → 竖直时 (0, -1) 顶部受光
                val lx = gx
                val ly = -gy
                val len = kotlin.math.sqrt(lx * lx + ly * ly).coerceAtLeast(0.001f)
                val nx = lx / len
                val ny = ly / len
                // 低通滤波，避免晃动时高光抖动
                state.x = state.x * 0.86f + nx * 0.14f
                state.y = state.y * 0.86f + ny * 0.14f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sm != null && sensor != null) {
            runCatching { sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI) }
        }
        onDispose { runCatching { sm?.unregisterListener(listener) } }
    }
    return state
}

@Composable
fun rememberGlassBackdropState(blurRadius: Dp = 22.dp, saturation: Float = 1.55f): GlassBackdropState {
    val source = rememberGraphicsLayer()
    val blurred = rememberGraphicsLayer()
    val state = remember { GlassBackdropState() }
    state.source = source
    state.blurred = blurred
    val density = LocalDensity.current
    SideEffect {
        state.blurRadiusPx = with(density) { blurRadius.toPx() }
        state.saturation = saturation
    }
    return state
}

/** 标记需要被玻璃采样的背景层；每帧录制一次内容并正常绘制（同时生成“模糊 + 提饱和”副本）。 */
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
                runCatching {
                    val blur = AndroidRenderEffect.createBlurEffect(
                        radius, radius, android.graphics.Shader.TileMode.CLAMP
                    )
                    val matrix = ColorMatrix().apply { setSaturation(state.saturation) }
                    val vivid = AndroidRenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix))
                    AndroidRenderEffect.createChainEffect(vivid, blur).asComposeRenderEffect()
                }.getOrElse {
                    BlurEffect(radius, radius, TileMode.Clamp)
                }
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
uniform float uSaturation;
uniform float uBrightness;
uniform float uEdgeLight;
uniform float2 uLight;

float roundedBoxSDF(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - (halfSize - float2(radius, radius));
    float2 outside = max(q, float2(0.0, 0.0));
    return length(outside) + min(max(q.x, q.y), 0.0) - radius;
}

float3 vib(float3 c) {
    float lum = dot(c, float3(0.2126, 0.7152, 0.0722));
    return mix(float3(lum, lum, lum), c, uSaturation) + uBrightness;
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
    float ease = t * t * (3.0 - 2.0 * t);
    // 向内弯折：越靠近边缘弯折越强，形成凸透镜边缘的压缩感
    float bend = ease * uAmount * band;
    float2 base = coord - dir * bend;
    float2 lo = float2(0.5, 0.5);
    float2 hi = uSize - float2(0.5, 0.5);
    half4 c = content.eval(clamp(base, lo, hi));
    // 可见光谱色散：R 向内、B 向外，G 居中
    float d = uDispersion * ease;
    float cr = content.eval(clamp(base - dir * d, lo, hi)).r;
    float cg = content.eval(clamp(base, lo, hi)).g;
    float cb = content.eval(clamp(base + dir * d, lo, hi)).b;
    float3 rgb = vib(float3(cr, cg, cb));
    // 边缘受光：随重力方向变化的定向高光
    float facing = clamp(dot(dir, normalize(uLight)), 0.0, 1.0);
    float rim = ease * uEdgeLight * (0.45 + 0.95 * facing);
    rgb += float3(0.92, 0.96, 1.0) * rim;
    return half4(half3(clamp(rgb, 0.0, 1.0)), c.a);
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
        dispersionPx: Float,
        saturation: Float,
        brightness: Float,
        edgeLight: Float,
        lightX: Float,
        lightY: Float
    ): AndroidRenderEffect? {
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
            sh.setFloatUniform("uSaturation", saturation)
            sh.setFloatUniform("uBrightness", brightness)
            sh.setFloatUniform("uEdgeLight", edgeLight)
            sh.setFloatUniform("uLight", lightX, lightY)
            AndroidRenderEffect.createRuntimeShaderEffect(sh, "content")
        }.getOrNull()
    }
}

/**
 * 液态玻璃面板。
 * [progressive] 为 true 时模糊从顶部到底部渐隐（旧式顶栏用）；
 * 其余情况在 Android 13+ 叠加 AGSL 边缘折射、三通道色散、饱和度提亮与定向受光。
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

    val palette = CurrentPalette
    val accent = palette.accent
    val accent2 = palette.accent2
    val mint = palette.mint
    val positionRef = remember { GlassPosition() }
    val lens = remember { GlassLensShader() }
    val lensLayer = rememberGraphicsLayer()
    val glassLight = LocalGlassLight.current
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
                        val bandPx = with(density) { 28.dp.toPx() }.coerceAtMost(min(size.width, size.height) * 0.45f)
                        val dispersionPx = bandPx * 0.18f
                        val lx = glassLight?.x ?: 0f
                        val ly = glassLight?.y ?: -1f
                        val effect = lens.effect(
                            width = size.width,
                            height = size.height,
                            radiusPx = cornerPx.coerceAtMost(min(size.width, size.height) * 0.5f),
                            bandPx = bandPx,
                            amount = 1.05f,
                            dispersionPx = dispersionPx,
                            saturation = if (light) 1.22f else 1.18f,
                            brightness = if (light) 0f else 0.03f,
                            edgeLight = if (light) 0.14f else 0.10f,
                            lightX = lx,
                            lightY = ly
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
                // ① 玻璃本体：顶部略亮、底部略沉的通透体，保证底下的折射色彩能透出来
                if (light) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = (0.44f * alpha).coerceAtMost(0.9f)),
                            0.40f to Color.White.copy(alpha = (0.26f * alpha).coerceAtMost(0.9f)),
                            1f to Color.White.copy(alpha = (0.20f * alpha).coerceAtMost(0.9f))
                        )
                    )
                } else {
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = (0.10f * alpha).coerceAtMost(0.9f)),
                            0.35f to Color(0xFF0E0F13).copy(alpha = (0.24f * alpha).coerceAtMost(0.9f)),
                            1f to Color(0xFF0B0C10).copy(alpha = (0.38f * alpha).coerceAtMost(0.9f))
                        )
                    )
                }
                // ② 液态染色：左上主色 → 右下辅色的虹彩薄雾
                val colorBoost = if (light) 0.10f else 0.16f
                drawRect(
                    brush = Brush.linearGradient(
                        0f to accent.copy(alpha = colorBoost * alpha),
                        0.42f to Color.Transparent,
                        0.72f to accent2.copy(alpha = colorBoost * 0.55f * alpha),
                        1f to mint.copy(alpha = colorBoost * 0.85f * alpha),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
                if (tint != null) drawRect(color = tint)
                // ③ 镜面高光：左上角斜向柔光
                drawRect(
                    brush = Brush.linearGradient(
                        0f to Color.White.copy(alpha = (if (light) 0.62f else 0.32f) * alpha),
                        0.16f to Color.White.copy(alpha = 0.14f * alpha),
                        0.40f to Color.Transparent,
                        1f to Color.Transparent,
                        start = Offset(0f, 0f),
                        end = Offset(size.width, size.height * 0.9f)
                    )
                )
                // ④ 顶部内沿高光（玻璃厚度受光面）
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.White.copy(alpha = (if (light) 0.86f else 0.44f) * alpha),
                        0.09f to Color.Transparent
                    )
                )
                // ⑤ 底部内阴影：玻璃厚度
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.70f to Color.Transparent,
                        1f to Color.Black.copy(alpha = (if (light) 0.06f else 0.24f) * alpha)
                    )
                )
                // ⑥ 内圈虹彩边：主色 / 辅色在玻璃边缘的色散反光
                val innerRim = Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.78f * alpha),
                    0.24f to accent.copy(alpha = 0.52f * alpha),
                    0.48f to Color.White.copy(alpha = 0.12f * alpha),
                    0.74f to mint.copy(alpha = 0.44f * alpha),
                    1f to accent2.copy(alpha = 0.50f * alpha),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
                drawPath(path, brush = innerRim, style = Stroke(width = 2.dp.toPx()))
            }
            drawContent()
            // 外圈描边：左上受光最亮 → 右下收敛；浅色主题右下用深色发丝线勾边
            val rim = if (light) {
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.96f * alpha),
                    0.30f to Color.White.copy(alpha = 0.58f * alpha),
                    0.62f to Color.Black.copy(alpha = 0.05f * alpha),
                    0.86f to Color.Black.copy(alpha = 0.09f * alpha),
                    1f to Color.Black.copy(alpha = 0.14f * alpha),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            } else {
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.72f * alpha),
                    0.26f to Color.White.copy(alpha = 0.24f * alpha),
                    0.58f to Color.White.copy(alpha = 0.06f * alpha),
                    0.82f to Color.White.copy(alpha = 0.16f * alpha),
                    1f to Color.White.copy(alpha = 0.44f * alpha),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height)
                )
            }
            drawPath(path, brush = rim, style = Stroke(width = w.toPx()))
        }
}

enum class GlassEdge { TOP, BOTTOM }

/**
 * 顶栏 / 底栏渐进模糊（参考 olbyine 的 gradualBlur 与 legado 的 miuixBottomBarBlur）：
 * 采样模糊后的氛围背景，用垂直渐变蒙版让模糊从栏的实体一侧向内容一侧渐隐，
 * 再叠一层玻璃染色与发丝线，滚动内容从栏下经过时呈现自然的毛玻璃过渡。
 */
@Composable
fun Modifier.glassBarBlur(
    edge: GlassEdge,
    tint: Color? = null,
    borderWidth: Dp = 1.dp
): Modifier {
    val state = LocalGlassBackdrop.current
    val light = IsLightTheme
    if (!IsGlassEnabled || state == null) return this
    val pos = remember { GlassPosition() }
    val palette = CurrentPalette
    val accent = palette.accent
    return this
        .onGloballyPositioned { pos.value = it.positionInRoot() }
        .drawWithContent {
            val blurred = state.blurred
            if (blurred != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val dx = state.sourcePosition.x - pos.value.x
                val dy = state.sourcePosition.y - pos.value.y
                val canvas = drawContext.canvas
                canvas.saveLayer(Rect(0f, 0f, size.width, size.height), Paint())
                translate(dx, dy) { drawLayer(blurred) }
                val mask = if (edge == GlassEdge.TOP) {
                    Brush.verticalGradient(
                        0f to Color.Black,
                        0.56f to Color.Black.copy(alpha = 0.88f),
                        0.82f to Color.Black.copy(alpha = 0.42f),
                        1f to Color.Transparent
                    )
                } else {
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.18f to Color.Black.copy(alpha = 0.42f),
                        0.44f to Color.Black.copy(alpha = 0.88f),
                        1f to Color.Black
                    )
                }
                drawRect(brush = mask, blendMode = BlendMode.DstIn)
                canvas.restore()
            }
            // 玻璃染色：顶栏偏亮、底栏偏沉
            if (edge == GlassEdge.TOP) {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to (if (light) Color.White.copy(alpha = 0.52f) else Color(0xFF101116).copy(alpha = 0.50f)),
                        0.55f to (if (light) Color.White.copy(alpha = 0.24f) else Color(0xFF0C0D12).copy(alpha = 0.22f)),
                        1f to Color.Transparent
                    )
                )
            } else {
                drawRect(
                    brush = Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.40f to (if (light) Color.White.copy(alpha = 0.22f) else Color(0xFF0C0D12).copy(alpha = 0.26f)),
                        1f to (if (light) Color.White.copy(alpha = 0.58f) else Color(0xFF0B0C10).copy(alpha = 0.56f))
                    )
                )
            }
            if (tint != null) drawRect(color = tint)
            drawContent()
            // 栏边缘发丝线：中间带主色反光
            val lineY = if (edge == GlassEdge.TOP) size.height - borderWidth.toPx() else 0f
            drawLine(
                brush = Brush.horizontalGradient(
                    0f to Color.Transparent,
                    0.18f to Color.White.copy(alpha = if (light) 0.65f else 0.34f),
                    0.5f to accent.copy(alpha = if (light) 0.50f else 0.42f),
                    0.82f to Color.White.copy(alpha = if (light) 0.50f else 0.28f),
                    1f to Color.Transparent
                ),
                start = Offset(0f, lineY),
                end = Offset(size.width, lineY),
                strokeWidth = borderWidth.toPx()
            )
        }
}
