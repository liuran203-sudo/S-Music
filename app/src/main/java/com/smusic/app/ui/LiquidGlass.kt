package com.smusic.app.ui

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smusic.app.data.UiStyle
import com.kyant.backdrop.backdrops.LayerBackdrop as KyantBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop as kyantLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop as rememberKyantLayerBackdrop
import com.kyant.backdrop.drawBackdrop as kyantDrawBackdrop
import com.kyant.backdrop.effects.blur as kyantBlur
import com.kyant.backdrop.effects.lens as kyantLens
import com.kyant.backdrop.effects.vibrancy as kyantVibrancy
import com.kyant.backdrop.highlight.Highlight as KyantHighlight
import com.kyant.backdrop.shadow.Shadow as KyantShadow
import io.github.suqi8.coui.kmp.blur.Backdrop as CouiBackdrop
import io.github.suqi8.coui.kmp.blur.LayerBackdrop as CouiLayerBackdrop
import io.github.suqi8.coui.kmp.blur.blur as couiBlur
import io.github.suqi8.coui.kmp.blur.colorControls as couiColorControls
import io.github.suqi8.coui.kmp.blur.drawBackdrop as couiDrawBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop as couiLayerBackdropModifier
import io.github.suqi8.coui.kmp.blur.progressiveBlur as couiProgressiveBlur
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop as rememberCouiLayerBackdrop
import io.github.suqi8.coui.kmp.blur.ProgressiveBlur as CouiProgressiveBlur
import top.yukonga.miuix.kmp.blur.Backdrop as MiuixBackdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop as MiuixLayerBackdrop
import top.yukonga.miuix.kmp.blur.blur as miuixBlur
import top.yukonga.miuix.kmp.blur.drawBackdrop as miuixDrawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop as miuixLayerBackdropModifier
import top.yukonga.miuix.kmp.blur.progressiveBlur as miuixProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur as miuixProgressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop as rememberMiuixLayerBackdrop
import top.yukonga.miuix.kmp.blur.runtimeShaderEffect as miuixRuntimeShaderEffect
import top.yukonga.miuix.kmp.blur.ProgressiveBlur as MiuixProgressiveBlur
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.drawEdgeStroke

/**
 * 液态玻璃 v3.10 —— 不再自研 AGSL 引擎，全部改为官方库：
 *
 * - Material：Kyant0 的 AndroidLiquidGlass（`io.github.kyant0:backdrop`）负责
 *   `layerBackdrop` 录制内容 + `drawBackdrop` 的 vibrancy / blur / lens / Highlight / Shadow，
 *   胶囊形状用 Kyant0 的 Shapes（`io.github.kyant0:capsule` 的 ContinuousCapsule）；
 * - Miuix：`miuix-blur` / `miuix-material` 的 `LayerBackdrop` + `drawBackdrop` +
 *   `runtimeShaderEffect` 胶囊透镜 + `GlassEdgeStrokes` 描边；
 * - COUI：`coui-blur` 的 `LayerBackdrop` + `drawBackdrop`（blur / progressiveBlur / colorControls）。
 *
 * 和 legado-with-MD3 一样：玻璃只改变“悬浮底栏 / 顶栏”这两块材质的绘制方式，
 * 页面背景、卡片、配色、导航结构都保持各引擎原本的样子。
 */

/** 当前界面使用的渲染引擎（由界面风格决定）。 */
enum class GlassEngine { MATERIAL, MIUIX, COUI }

val CurrentGlassEngine: GlassEngine
    get() = when (ThemeState.style) {
        UiStyle.MIUIX -> GlassEngine.MIUIX
        UiStyle.COUI -> GlassEngine.COUI
        else -> GlassEngine.MATERIAL
    }

/** 实时模糊 / 折射需要 Android 13（API 33）的 RenderEffect 与 AGSL 运行时着色器。 */
fun isGlassRuntimeSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/**
 * 一份内容采样源：把「背景 + 页面内容」录制进各引擎自己的 LayerBackdrop，
 * 供顶栏 / 悬浮底栏的玻璃材质按屏幕坐标实时采样。
 * 三个引擎的 Backdrop 类型不同，所以用一个容器统一持有。
 */
@Stable
class AppGlassBackdrop(
    val engine: GlassEngine,
    val baseColor: Color,
    val material: KyantBackdrop? = null,
    val miuix: MiuixLayerBackdrop? = null,
    val coui: CouiLayerBackdrop? = null
)

/** 当前页面的玻璃采样源；未开启液态玻璃或系统不支持时为 null（玻璃退化为纯色）。 */
val LocalGlassBackdrop = compositionLocalOf<AppGlassBackdrop?> { null }

@Composable
fun rememberGlassBackdrop(
    backgroundColor: Color,
    enabled: Boolean = IsGlassEnabled && isGlassRuntimeSupported()
): AppGlassBackdrop? {
    if (!enabled) return null
    val engine = CurrentGlassEngine
    return when (engine) {
        GlassEngine.MATERIAL -> {
            val backdrop = rememberKyantLayerBackdrop {
                drawRect(backgroundColor)
                drawContent()
            }
            remember(backdrop, backgroundColor) {
                AppGlassBackdrop(engine, backgroundColor, material = backdrop)
            }
        }
        GlassEngine.MIUIX -> {
            val backdrop = rememberMiuixLayerBackdrop(backgroundColor = backgroundColor)
            remember(backdrop, backgroundColor) {
                AppGlassBackdrop(engine, backgroundColor, miuix = backdrop)
            }
        }
        GlassEngine.COUI -> {
            val layer = rememberGraphicsLayer()
            val backdrop = rememberCouiLayerBackdrop(layer, backgroundColor) { drawContent() }
            remember(backdrop, backgroundColor) {
                AppGlassBackdrop(engine, backgroundColor, coui = backdrop)
            }
        }
    }
}

/** 把这一层（背景 + 页面内容）录制为玻璃采样源，同时正常绘制。 */
fun Modifier.glassBackdropSource(backdrop: AppGlassBackdrop?): Modifier {
    if (backdrop == null) return this
    return when {
        backdrop.material != null -> this.kyantLayerBackdrop(backdrop.material)
        backdrop.miuix != null -> this.miuixLayerBackdropModifier(backdrop.miuix)
        backdrop.coui != null -> this.couiLayerBackdropModifier(backdrop.coui)
        else -> this
    }
}

/**
 * 悬浮胶囊底栏的玻璃材质：
 * Material = vibrancy + blur + lens + Highlight + Shadow；
 * Miuix = blur + 胶囊透镜 AGSL + 细描边；
 * COUI = 提饱和 + blur。
 * [backdrop] 为 null 时返回自身，由调用方画纯色胶囊。
 */
@Composable
fun Modifier.capsuleGlass(
    backdrop: AppGlassBackdrop?,
    tint: Color,
    shape: Shape,
    blurRadius: Dp = 12.dp,
    lensRadius: Dp = 10.dp
): Modifier {
    if (backdrop == null) return this
    val light = IsLightTheme
    return when {
        backdrop.material != null -> this.kyantDrawBackdrop(
            backdrop = backdrop.material,
            shape = { shape },
            effects = {
                kyantVibrancy()
                kyantBlur(blurRadius.toPx())
                val r = lensRadius.toPx()
                kyantLens(r, r)
            },
            highlight = { KyantHighlight.Default },
            shadow = {
                KyantShadow.Default.copy(
                    color = Color.Black.copy(alpha = if (light) 0.10f else 0.20f)
                )
            },
            onDrawSurface = { drawRect(tint) }
        )
        backdrop.miuix != null -> this.miuixCapsuleGlass(
            backdrop = backdrop.miuix,
            tint = tint,
            blurRadius = blurRadius,
            lensRadius = lensRadius,
            isDark = !light
        )
        backdrop.coui != null -> this.couiDrawBackdrop(
            backdrop = backdrop.coui,
            shape = { shape },
            effects = {
                couiColorControls(saturation = 1.25f)
                couiBlur(blurRadius.toPx())
            },
            onDrawSurface = { drawRect(tint) }
        )
        else -> this
    }
}

/**
 * 顶栏玻璃背景：Material 用 vibrancy + blur(12) + lens(24) + 顶部高光；
 * Miuix / COUI 用从顶部渐弱的渐进模糊（ProgressiveBlur.Top）。
 */
@Composable
fun Modifier.glassTopBarBackground(
    backdrop: AppGlassBackdrop?,
    tint: Color,
    shape: Shape = RectangleShape
): Modifier {
    if (backdrop == null) return this
    return when {
        backdrop.material != null -> this.kyantDrawBackdrop(
            backdrop = backdrop.material,
            shape = { shape },
            effects = {
                kyantVibrancy()
                kyantBlur(12.dp.toPx())
                kyantLens(24.dp.toPx(), 24.dp.toPx())
            },
            highlight = { KyantHighlight.Default },
            shadow = { KyantShadow(radius = 12.dp, color = Color.Black.copy(alpha = 0.04f)) },
            onDrawSurface = { drawRect(tint) }
        )
        backdrop.miuix != null -> this.miuixDrawBackdrop(
            backdrop = backdrop.miuix,
            shape = { shape },
            effects = {
                miuixProgressiveBlur(24.dp.toPx(), gradient = MiuixProgressiveBlur.Top)
            },
            onDrawSurface = { drawRect(tint) }
        )
        backdrop.coui != null -> this.couiDrawBackdrop(
            backdrop = backdrop.coui,
            shape = { shape },
            effects = {
                couiProgressiveBlur(24.dp.toPx(), gradient = CouiProgressiveBlur.Top)
            },
            onDrawSurface = { drawRect(tint) }
        )
        else -> this
    }
}

/** 播放页（独立于界面风格，深色玻璃）用的采样源，固定走 AndroidLiquidGlass。 */
@Composable
fun rememberPlayerGlassBackdrop(baseColor: Color = Color(0xFF0A0A0C)): AppGlassBackdrop? {
    if (!IsGlassEnabled || !isGlassRuntimeSupported()) return null
    val backdrop = rememberKyantLayerBackdrop {
        drawRect(baseColor)
        drawContent()
    }
    return remember(backdrop, baseColor) {
        AppGlassBackdrop(GlassEngine.MATERIAL, baseColor, material = backdrop)
    }
}

/** 播放页玻璃面板（工具胶囊等）。 */
@Composable
fun Modifier.playerGlassPanel(
    backdrop: AppGlassBackdrop?,
    shape: Shape,
    tint: Color,
    elevation: Dp = 12.dp
): Modifier {
    val material = backdrop?.material ?: return this
    return this.kyantDrawBackdrop(
        backdrop = material,
        shape = { shape },
        effects = {
            kyantVibrancy()
            kyantBlur(6.dp.toPx())
            kyantLens(18.dp.toPx(), 18.dp.toPx())
        },
        highlight = { KyantHighlight.Default },
        shadow = { KyantShadow(radius = elevation, color = Color.Black.copy(alpha = 0.28f)) },
        onDrawSurface = { drawRect(tint) }
    )
}

// ── Miuix：与 legado MiuixBarEffects.kt 相同的胶囊玻璃实现 ─────────────

/**
 * Miuix 顶栏渐进模糊（对应 legado 的 MiuixBlurredTopBar）：
 * 原生 MiuixTopAppBar 保持原样，只在它背后叠一层从顶部渐弱的 progressiveTextureBlur 采样层，
 * 采样的是整页内容采样源；滚动到顶部时淡出，避免顶部出现色差。
 */
@Composable
fun MiuixBlurredTopBar(
    backdrop: AppGlassBackdrop?,
    tint: Color,
    scrollBehavior: top.yukonga.miuix.kmp.basic.ScrollBehavior? = null,
    content: @Composable () -> Unit
) {
    val miuix = backdrop?.miuix
    if (miuix == null) {
        content()
        return
    }
    Box {
        val colors = top.yukonga.miuix.kmp.blur.BlurDefaults.blurColors(
            blendColors = listOf(
                top.yukonga.miuix.kmp.blur.BlendColorEntry(tint.copy(alpha = 0.55f))
            )
        )
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    alpha = scrollBehavior?.state?.let {
                        (-it.contentOffset / 48.dp.toPx()).coerceIn(0f, 1f)
                    } ?: 1f
                }
                .miuixProgressiveTextureBlur(
                    backdrop = miuix,
                    shape = RectangleShape,
                    blurRadius = 24f,
                    gradient = MiuixProgressiveBlur.Top.copy(curve = 2.2f),
                    colors = colors
                )
        )
        content()
    }
}


private fun Modifier.miuixCapsuleGlass(
    backdrop: MiuixLayerBackdrop,
    tint: Color,
    blurRadius: Dp,
    lensRadius: Dp,
    isDark: Boolean
): Modifier {
    val capsuleShape = RoundedCornerShape(50)
    val stroke = GlassEdgeStrokes.forTheme(
        isDark = isDark,
        light = GlassEdgeStrokes.SmallLight,
        dark = GlassEdgeStrokes.SmallDark
    )
    return this.miuixDrawBackdrop(
        backdrop = backdrop as MiuixBackdrop,
        shape = { capsuleShape },
        effects = {
            val refraction = lensRadius.toPx().coerceAtMost(size.minDimension / 2f)
            padding = maxOf(padding, refraction)
            miuixBlur(blurRadius.toPx())
            if (refraction > 0f) {
                val scale = downscaleFactor.coerceAtLeast(1f)
                miuixRuntimeShaderEffect("SMusicCapsuleLens", CapsuleLensShader, "source") {
                    setFloatUniform("halfSize", size.width / (2f * scale), size.height / (2f * scale))
                    setFloatUniform("inset", padding / scale)
                    setFloatUniform("band", refraction / scale)
                }
            }
        },
        onDrawSurface = { drawRect(tint) },
        onDrawFront = { drawEdgeStroke(capsuleShape, stroke) }
    )
}

// Refract the rim towards the capsule's center line. Uniforms use the recorded layer's pixels.
private const val CapsuleLensShader = """
    uniform shader source;
    uniform float2 halfSize;
    uniform float inset;
    uniform float band;

    half4 main(float2 xy) {
        float radius = min(halfSize.x, halfSize.y);
        float2 centerLine = halfSize - radius;
        float2 position = xy - inset - halfSize;
        float2 outward = position - clamp(position, -centerLine, centerLine);
        float distance = length(outward);
        float rim = clamp(1.0 - (radius - distance) / band, 0.0, 1.0);
        return source.eval(xy - outward / max(distance, 0.001) * band * rim * rim);
    }
"""
