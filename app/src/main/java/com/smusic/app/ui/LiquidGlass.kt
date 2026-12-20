package com.smusic.app.ui

import android.content.Context
import android.graphics.ColorMatrixColorFilter
import android.graphics.RuntimeShader
import android.graphics.Shader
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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * 液态玻璃引擎 v3.8 —— 直接按 olbyine-music 的 Backdrop.kt 架构移植：
 *
 * 1. [BackdropSource] 把「背景层」录制成 GraphicsLayer（`Modifier.backdropSource`）；
 * 2. [Modifier.glass] 在玻璃面板自己的绘制区域里，从背景层按坐标采样 → 颜色矩阵提饱和 →
 *    RenderEffect 高斯模糊（大半径自动降采样）→ Android 13+ 串联 AGSL 透镜着色器
 *    （圆角矩形 SDF + circleMap 法线弯折 + 7 次可见光谱色散）→ 高光着色器沿重力方向描边 →
 *    玻璃染色 / 顶部受光 / 底部厚度 / 发丝描边；
 * 3. [Modifier.gradualBlur] 用多层不同模糊强度的采样层叠加垂直渐变蒙版，做顶栏 / 底栏渐进模糊。
 *
 * Android 12：模糊 + 饱和度（无折射）；Android 8–11：纯色半透明降级。
 * 玻璃只在 [IsGlassEnabled] 开启且存在采样源时生效。
 */
@Stable
class BackdropSource {
    internal var layer: GraphicsLayer? = null
    internal var coordinates: LayoutCoordinates? = null
    internal var placement by mutableIntStateOf(0)
}

@Composable
fun rememberBackdropSource(): BackdropSource {
    val layer = rememberGraphicsLayer()
    return remember(layer) { BackdropSource().also { it.layer = layer } }
}

/** 把这一层的内容录制为玻璃采样源，并正常绘制。 */
fun Modifier.backdropSource(source: BackdropSource): Modifier = this
    .onGloballyPositioned {
        source.coordinates = it
        source.placement++
    }
    .drawWithContent {
        val layer = source.layer
        if (layer == null) {
            drawContent()
        } else {
            layer.record(
                density = this,
                layoutDirection = layoutDirection,
                size = IntSize(
                    size.width.toInt().coerceAtLeast(1),
                    size.height.toInt().coerceAtLeast(1)
                )
            ) {
                this@drawWithContent.drawContent()
            }
            drawLayer(layer)
        }
    }

@Stable
data class GlassStyle(
    val cornerRadius: Dp,
    val blur: Dp = 6.dp,
    val tint: Color = Color.Transparent,
    val saturation: Float = 1.5f,
    val lens: Boolean = false,
    val refractionHeight: Dp = 24.dp,
    val refractionAmount: Dp = 24.dp,
    val dispersion: Boolean = false,
    val highlight: Color = Color.Transparent,
    val highlightWidth: Dp = 0.7.dp,
    val shadow: Dp = 0.dp,
    val fallback: Color = tint,
    val hairline: Color = Color.Transparent,
    val tintFalloff: Boolean = false,
    val contrast: Float = 1f
)

/** 液态玻璃面板：从 [source] 采样背景做模糊 + 折射 + 高光，再绘制自身内容。 */
fun Modifier.glass(
    source: BackdropSource?,
    style: GlassStyle
): Modifier = composed {
    val effectLayer = rememberGraphicsLayer()
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var placement by remember { mutableIntStateOf(0) }
    val light = LocalGlassLight.current
    val shaders = remember(style.lens, style.dispersion, style.highlight.alpha > 0f) {
        if (Build.VERSION.SDK_INT >= 33) {
            runCatching { GlassShaders(style.lens, style.dispersion, style.highlight.alpha > 0f) }.getOrNull()
        } else null
    }
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(style.cornerRadius)
    this
        .then(
            if (style.shadow > 0.dp) {
                Modifier.shadow(
                    style.shadow, shape, clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.32f),
                    spotColor = Color.Black.copy(alpha = 0.32f)
                )
            } else Modifier
        )
        .clip(shape)
        .onGloballyPositioned {
            coordinates[0] = it
            placement++
        }
        .drawWithContent {
            placement
            source?.placement
            val own = coordinates[0]
            val full = Rect(0f, 0f, size.width, size.height)
            val radius = style.cornerRadius.toPx().coerceIn(0f, size.minDimension / 2f)
            val sampled = if (IsGlassEnabled) {
                runCatching {
                    drawSources(
                        effectLayer, source, own, style, shaders,
                        region = full, blurScale = 1f, radius = radius,
                        lightX = light?.x ?: LIGHT_X, lightY = light?.y ?: LIGHT_Y
                    )
                }.getOrDefault(false)
            } else false
            if (sampled) {
                // 玻璃染色
                if (style.tintFalloff) {
                    val t = style.tint
                    drawRect(
                        Brush.verticalGradient(
                            0f to t,
                            0.55f to t.copy(alpha = t.alpha * 0.72f),
                            1f to t.copy(alpha = t.alpha * 0.4f)
                        )
                    )
                } else if (style.tint.alpha > 0f) {
                    drawRect(style.tint)
                }
                // 顶部受光面
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.White.copy(alpha = if (IsLightTheme) 0.42f else 0.20f),
                        0.12f to Color.Transparent
                    )
                )
                // 底部厚度阴影
                drawRect(
                    Brush.verticalGradient(
                        0.72f to Color.Transparent,
                        1f to Color.Black.copy(alpha = if (IsLightTheme) 0.05f else 0.18f)
                    )
                )
                // 定向高光描边（Android 13+ 着色器）
                if (Build.VERSION.SDK_INT >= 33) {
                    val highlight = shaders?.highlight
                    if (highlight != null && style.highlight.alpha > 0f) {
                        drawGlassHighlight(
                            highlight = highlight,
                            style = style,
                            radius = radius,
                            lightX = light?.x ?: LIGHT_X,
                            lightY = light?.y ?: LIGHT_Y
                        )
                    }
                }
                // 内圈发丝描边
                drawRoundRect(
                    brush = Brush.linearGradient(
                        0f to Color.White.copy(alpha = if (IsLightTheme) 0.78f else 0.42f),
                        0.35f to Color.White.copy(alpha = 0.14f),
                        0.68f to CurrentPalette.accent.copy(alpha = 0.26f),
                        1f to Color.White.copy(alpha = if (IsLightTheme) 0.34f else 0.26f),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    ),
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(1.dp.toPx())
                )
            } else {
                drawRect(style.fallback.copy(alpha = maxOf(style.fallback.alpha, 0.92f)))
                drawRoundRect(
                    color = if (IsLightTheme) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.12f),
                    cornerRadius = CornerRadius(radius),
                    style = Stroke(1.dp.toPx())
                )
            }
            drawContent()
        }
}


@androidx.annotation.RequiresApi(33)
private fun DrawScope.drawGlassHighlight(
    highlight: RuntimeShader,
    style: GlassStyle,
    radius: Float,
    lightX: Float,
    lightY: Float
) {
    val c = style.highlight
    val ready = runCatching {
        highlight.setFloatUniform("size", size.width, size.height)
        highlight.setFloatUniform("radius", radius)
        highlight.setFloatUniform("lightDir", lightX, lightY)
        highlight.setFloatUniform("falloff", 1f)
        highlight.setFloatUniform("color", c.red * c.alpha, c.green * c.alpha, c.blue * c.alpha, c.alpha)
    }.isSuccess
    if (ready) {
        drawRoundRect(
            brush = ShaderBrush(highlight),
            cornerRadius = CornerRadius(radius),
            style = Stroke(style.highlightWidth.toPx() * 2f),
            blendMode = BlendMode.Plus
        )
    }
}

// ── 采样 + 模糊 + 透镜 ─────────────────────────────────────────

private class SampledLayer(val layer: GraphicsLayer, val origin: Offset, val scaleX: Float, val scaleY: Float)

private fun DrawScope.drawSources(
    effectLayer: GraphicsLayer,
    source: BackdropSource?,
    own: LayoutCoordinates?,
    style: GlassStyle,
    shaders: GlassShaders?,
    region: Rect,
    blurScale: Float,
    radius: Float,
    lightX: Float,
    lightY: Float
): Boolean {
    if (own == null || !own.isAttached) return false
    if (Build.VERSION.SDK_INT < 31) return false
    val layer = source?.layer
    val coordinates = source?.coordinates
    if (layer == null || coordinates == null || !coordinates.isAttached) return false
    val origin = coordinates.localPositionOf(own, Offset.Zero)
    val scaleX = (coordinates.localPositionOf(own, Offset(1f, 0f)).x - origin.x).takeIf { it > 0.01f } ?: 1f
    val scaleY = (coordinates.localPositionOf(own, Offset(0f, 1f)).y - origin.y).takeIf { it > 0.01f } ?: 1f
    val sampled = SampledLayer(layer, origin, scaleX, scaleY)

    val blurPx = style.blur.toPx() * blurScale
    val padding = ceil(maxOf(blurPx * 2f, 2f)).toInt()
    val left = region.left.toInt()
    val top = region.top.toInt()
    val width = ceil(region.width).toInt().coerceAtLeast(1)
    val height = ceil(region.height).toInt().coerceAtLeast(1)
    val lensActive = Build.VERSION.SDK_INT >= 33 && style.lens && shaders?.lens != null
    val down = when {
        lensActive -> 1f
        blurPx >= 24f -> 0.25f
        blurPx >= 10f -> 0.5f
        else -> 1f
    }
    if (down < 1f) {
        val scaledWidth = ceil((width + padding * 2) * down).toInt().coerceAtLeast(1)
        val scaledHeight = ceil((height + padding * 2) * down).toInt().coerceAtLeast(1)
        effectLayer.renderEffect = cachedEffect(effectLayer, style, blurPx * down)
        effectLayer.record(
            density = this,
            layoutDirection = layoutDirection,
            size = IntSize(scaledWidth, scaledHeight)
        ) {
            scale(down, down, pivot = Offset.Zero) {
                translate((padding - left).toFloat(), (padding - top).toFloat()) {
                    scale(1f / sampled.scaleX, 1f / sampled.scaleY, pivot = Offset.Zero) {
                        translate(-sampled.origin.x, -sampled.origin.y) { drawLayer(sampled.layer) }
                    }
                }
            }
        }
        translate((left - padding).toFloat(), (top - padding).toFloat()) {
            scale(1f / down, 1f / down, pivot = Offset.Zero) { drawLayer(effectLayer) }
        }
        return true
    }
    effectLayer.renderEffect = if (lensActive) {
        cachedGlassEffect(
            effectLayer, style, blurPx, left - padding, top - padding, shaders,
            radius, lightX, lightY, width = size.width, height = size.height, density = this
        )
    } else {
        cachedEffect(effectLayer, style, blurPx)
    }
    effectLayer.record(
        density = this,
        layoutDirection = layoutDirection,
        size = IntSize(width + padding * 2, height + padding * 2)
    ) {
        translate((padding - left).toFloat(), (padding - top).toFloat()) {
            scale(1f / sampled.scaleX, 1f / sampled.scaleY, pivot = Offset.Zero) {
                translate(-sampled.origin.x, -sampled.origin.y) { drawLayer(sampled.layer) }
            }
        }
    }
    translate((left - padding).toFloat(), (top - padding).toFloat()) { drawLayer(effectLayer) }
    return true
}

private val effectCache = java.util.WeakHashMap<GraphicsLayer, CachedEffect>()

private class CachedEffect(val blur: Float, val saturation: Float, val effect: RenderEffect)

@androidx.annotation.RequiresApi(31)
private fun cachedEffect(layer: GraphicsLayer, style: GlassStyle, blurPx: Float): RenderEffect {
    val rounded = kotlin.math.round(blurPx * 4f) / 4f
    effectCache[layer]?.let { if (it.blur == rounded && it.saturation == style.saturation) return it.effect }
    var effect: android.graphics.RenderEffect = android.graphics.RenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(saturationMatrix(style.saturation, style.contrast))
    )
    if (rounded >= 1f) {
        effect = android.graphics.RenderEffect.createBlurEffect(rounded, rounded, effect, Shader.TileMode.CLAMP)
    }
    return effect.asComposeRenderEffect().also { effectCache[layer] = CachedEffect(rounded, style.saturation, it) }
}

private data class LensKey(
    val blur: Float, val offsetX: Int, val offsetY: Int, val width: Float, val height: Float, val radius: Float,
    val style: GlassStyle, val lightX: Float, val lightY: Float, val density: Float
)

private class CachedLens(val key: LensKey, val effect: RenderEffect)

private val lensCache = java.util.WeakHashMap<GraphicsLayer, CachedLens>()

@androidx.annotation.RequiresApi(31)
private fun cachedGlassEffect(
    layer: GraphicsLayer,
    style: GlassStyle,
    blurPx: Float,
    offsetX: Int,
    offsetY: Int,
    shaders: GlassShaders?,
    radius: Float,
    lightX: Float,
    lightY: Float,
    width: Float,
    height: Float,
    density: Density
): RenderEffect {
    val key = LensKey(
        kotlin.math.round(blurPx * 4f) / 4f, offsetX, offsetY, width, height, radius, style,
        kotlin.math.round(lightX * 50f) / 50f, kotlin.math.round(lightY * 50f) / 50f, density.density
    )
    lensCache[layer]?.let { if (it.key == key) return it.effect }
    return glassEffect(style, key.blur, offsetX, offsetY, shaders, radius, width, height, density)
        .also { lensCache[layer] = CachedLens(key, it) }
}

@androidx.annotation.RequiresApi(31)
private fun glassEffect(
    style: GlassStyle,
    blurPx: Float,
    offsetX: Int,
    offsetY: Int,
    shaders: GlassShaders?,
    radius: Float,
    width: Float,
    height: Float,
    density: Density
): RenderEffect {
    var effect: android.graphics.RenderEffect = android.graphics.RenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(saturationMatrix(style.saturation, style.contrast))
    )
    if (blurPx >= 1f) {
        effect = android.graphics.RenderEffect.createBlurEffect(blurPx, blurPx, effect, Shader.TileMode.CLAMP)
    }
    val lens = if (Build.VERSION.SDK_INT >= 33) shaders?.lens else null
    if (style.lens && lens != null && Build.VERSION.SDK_INT >= 33) {
        val lensEffect = runCatching {
            lens.setFloatUniform("size", width, height)
            lens.setFloatUniform("offset", offsetX.toFloat(), offsetY.toFloat())
            lens.setFloatUniform("radius", radius)
            lens.setFloatUniform("refractionHeight", with(density) { style.refractionHeight.toPx() }.coerceIn(1f, minOf(width, height) / 2f))
            lens.setFloatUniform("refractionAmount", -with(density) { style.refractionAmount.toPx() })
            lens.setFloatUniform("depthEffect", 0f)
            if (style.dispersion) lens.setFloatUniform("chromaticAberration", 1f)
            android.graphics.RenderEffect.createRuntimeShaderEffect(lens, "content")
        }.getOrNull()
        if (lensEffect != null) {
            effect = android.graphics.RenderEffect.createChainEffect(lensEffect, effect)
        }
    }
    return effect.asComposeRenderEffect()
}

private fun saturationMatrix(saturation: Float, contrast: Float = 1f): FloatArray {
    val inv = 1f - saturation
    val r = 0.213f * inv * contrast
    val g = 0.715f * inv * contrast
    val b = 0.072f * inv * contrast
    val s = saturation * contrast
    val shift = (0.5f - 0.5f * contrast) * 255f
    return floatArrayOf(
        r + s, g, b, 0f, shift,
        r, g + s, b, 0f, shift,
        r, g, b + s, 0f, shift,
        0f, 0f, 0f, 1f, 0f
    )
}

// ── 受光方向 ────────────────────────────────────────────────

private val LIGHT_X = cos(Math.toRadians(45.0)).toFloat()
private val LIGHT_Y = sin(Math.toRadians(45.0)).toFloat()

@Stable
class GlassLightState {
    var x by mutableFloatStateOf(LIGHT_X)
    var y by mutableFloatStateOf(LIGHT_Y)
}

val LocalGlassLight = compositionLocalOf<GlassLightState?> { null }

@Composable
fun rememberGlassLightState(): GlassLightState {
    val context = LocalContext.current
    val state = remember { GlassLightState() }
    DisposableEffect(Unit) {
        val sm = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sm?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val gx = event.values.getOrNull(0) ?: 0f
                val gy = event.values.getOrNull(1) ?: 0f
                val lx = gx
                val ly = -gy
                val len = kotlin.math.sqrt(lx * lx + ly * ly)
                if (len > 0.5f) {
                    state.x = state.x * 0.88f + (lx / len) * 0.12f
                    state.y = state.y * 0.88f + (ly / len) * 0.12f
                }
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

// ── AGSL 着色器（移植自 olbyine Backdrop.kt） ────────────────

@androidx.annotation.RequiresApi(33)
private class GlassShaders(lens: Boolean, dispersion: Boolean, highlight: Boolean) {
    val lens: RuntimeShader? = if (lens) RuntimeShader(if (dispersion) LENS_DISPERSION_AGSL else LENS_AGSL) else null
    val highlight: RuntimeShader? = if (highlight) RuntimeShader(HIGHLIGHT_AGSL) else null
}

private const val ROUNDED_RECT_SDF = """
float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

float circleMap(float x) {
    return 1.0 - sqrt(1.0 - x * x);
}
"""

private const val LENS_UNIFORMS = """
uniform shader content;
uniform float2 size;
uniform float2 offset;
uniform float radius;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float chromaticAberration;
uniform float depthEffect;
"""

private const val LENS_AGSL = LENS_UNIFORMS + ROUNDED_RECT_SDF + """
half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);
    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));
    return content.eval(coord + d * grad);
}
"""

private const val LENS_DISPERSION_AGSL = LENS_UNIFORMS + ROUNDED_RECT_SDF + """
half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);
    float d = circleMap(1.0 - -sd / refractionHeight) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = normalize(gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * normalize(centeredCoord));
    float2 refractedCoord = coord + d * grad;
    float dispersionIntensity = chromaticAberration *
        ((centeredCoord.x * centeredCoord.y) / (halfSize.x * halfSize.y));
    float2 dispersedCoord = d * grad * dispersionIntensity;

    half4 color = half4(0.0);
    half4 red = content.eval(refractedCoord + dispersedCoord);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;
    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;
    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;
    half4 green = content.eval(refractedCoord);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;
    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;
    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;
    half4 purple = content.eval(refractedCoord - dispersedCoord);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;
    return color;
}
"""

private const val HIGHLIGHT_AGSL = """
uniform float2 size;
uniform float radius;
uniform float2 lightDir;
uniform float falloff;
uniform half4 color;

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float d = dot(grad, lightDir);
    float intensity = pow(abs(d), falloff);
    return color * half(intensity);
}
"""

// ── 顶栏 / 底栏渐进模糊 ─────────────────────────────────────

enum class BlurEdge { TOP, BOTTOM }

fun Modifier.gradualBlur(
    source: BackdropSource?,
    edge: BlurEdge = BlurEdge.TOP,
    strength: Dp = 22.dp,
    layers: Int = 5,
    tint: Color = Color.Transparent,
    solid: Dp = 0.dp
): Modifier = composed {
    val levels = List(layers) { rememberGraphicsLayer() }
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var placement by remember { mutableIntStateOf(0) }
    val style = remember(strength) {
        GlassStyle(cornerRadius = 0.dp, blur = strength, tint = Color.Transparent, saturation = 1.12f)
    }
    val light = LocalGlassLight.current
    this
        .onGloballyPositioned {
            coordinates[0] = it
            placement++
        }
        .drawWithContent {
            drawContent()
            placement
            source?.placement
            if (!IsGlassEnabled || source == null || Build.VERSION.SDK_INT < 31) return@drawWithContent
            if (size.height < 1f) return@drawWithContent
            val full = Rect(0f, 0f, size.width, size.height)
            val h = size.height
            val ramp = (h - solid.toPx()).coerceIn(1f, h)
            fun yAt(u: Float) = if (edge == BlurEdge.BOTTOM) u * ramp else h - u * ramp
            for (i in 0 until layers) {
                val t = (i + 1f) / layers
                val level = (Math.pow(2.0, 4.0 * t).toFloat() - 1f) / 15f
                if (style.blur.toPx() * level < 0.5f) continue
                if (runCatching { drawContext.canvas.saveLayer(full, Paint()) }.isSuccess) {
                    try {
                        runCatching {
                            drawSources(
                                levels[i], source, coordinates[0], style, null,
                                region = full, blurScale = level, radius = 0f,
                                lightX = light?.x ?: LIGHT_X, lightY = light?.y ?: LIGHT_Y
                            )
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    1f to Color.Black,
                                    startY = yAt(i.toFloat() / layers),
                                    endY = yAt(t)
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                    } finally {
                        drawContext.canvas.restore()
                    }
                }
            }
            if (tint.alpha > 0f) {
                val stops = Array(9) { k ->
                    val u = k / 8f
                    val a = u * u * u * (u * (u * 6f - 15f) + 10f)
                    u to tint.copy(alpha = tint.alpha * a)
                }
                drawRect(Brush.verticalGradient(*stops, startY = yAt(0f), endY = yAt(1f)))
            }
        }
}

// ── 兼容层（旧调用点继续可用） ───────────────────────────────

@Stable
class GlassBackdropState {
    val source: BackdropSource = BackdropSource()
}

val LocalGlassBackdrop = compositionLocalOf<GlassBackdropState?> { null }

/** 页面内容采样源：顶栏 / 底栏模糊采样整页内容（背景 + 列表），让栏透出下面的内容而不是盖住。 */
val LocalBackdropSource = compositionLocalOf<BackdropSource?> { null }

@Composable
fun rememberGlassBackdropState(blurRadius: Dp = 22.dp, saturation: Float = 1.5f): GlassBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdropState().also { it.source.layer = layer } }
}

fun Modifier.liquidBackdropSource(state: GlassBackdropState): Modifier = backdropSource(state.source)

/**
 * 旧式玻璃面板入口：内部改用 olbyine 引擎。
 * 没有采样源或液态玻璃关闭时退化为半透明纯色表面。
 */
@Composable
fun Modifier.liquidGlassSurface(
    shape: androidx.compose.ui.graphics.Shape,
    alpha: Float = 1f,
    elevation: Dp = 0.dp,
    progressive: Boolean = false,
    tint: Color? = null,
    borderWidth: Dp = 1.dp
): Modifier {
    val state = LocalGlassBackdrop.current
    val source = state?.source
    val light = IsLightTheme
    if (!IsGlassEnabled || source == null) {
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
    val density = LocalDensity.current
    val cornerPx = remember(shape) {
        runCatching {
            val outline = shape.createOutline(Size(400f, 400f), androidx.compose.ui.unit.LayoutDirection.Ltr, density)
            (outline as? androidx.compose.ui.graphics.Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
        }.getOrDefault(0f)
    }
    val cornerDp = with(density) { cornerPx.toDp() }
    val style = GlassStyle(
        cornerRadius = cornerDp,
        blur = 6.dp,
        tint = if (light) Color.White.copy(alpha = 0.30f * alpha) else Color.Black.copy(alpha = 0.22f * alpha),
        saturation = 1.5f,
        lens = true,
        refractionHeight = 20.dp,
        refractionAmount = 18.dp,
        dispersion = true,
        highlight = Color.White.copy(alpha = (if (light) 0.80f else 0.50f) * alpha),
        shadow = elevation,
        fallback = if (light) Color.White.copy(alpha = 0.72f * alpha) else Color(0xFF1C1C1E).copy(alpha = 0.72f * alpha)
    )
    val base = this.glass(source, style)
    return if (tint != null) base.background(tint, shape) else base
}
