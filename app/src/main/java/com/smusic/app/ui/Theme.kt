package com.smusic.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.dynamicColorScheme
import com.smusic.app.AppLog
import com.smusic.app.data.UiStyle
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode as CouiColorSchemeMode
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ThemeController as CouiThemeController
import top.yukonga.miuix.kmp.theme.ColorSchemeMode as MiuixColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController as MiuixThemeController

/** 播放页主视觉形态：方形封面 / 液态玻璃 / 大圆角卡片 / 圆形封面。 */
enum class PlayerStyle { GLASS, CARD, CIRCLE }

/** 背景绘制方式：纯色、柔和渐变。 */
enum class BgStyle { FLAT, GRADIENT, LIQUID }

data class AppPalette(
    val ink: Color,
    val inkSoft: Color,
    val surface1: Color,
    val surface2: Color,
    val surface3: Color,
    val accent: Color,
    val accentSoft: Color,
    val accent2: Color,
    val amber: Color,
    val mint: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val danger: Color,
    val onAccent: Color,
    val divider: Color,
    val isLight: Boolean,
    val accentGradient: List<Color>,
    val sunsetGradient: List<Color>,
    val mintGradient: List<Color>,
    val violetGradient: List<Color>,
    val cardRadius: Dp,
    val playerStyle: PlayerStyle,
    val bgStyle: BgStyle,
    val glass: Boolean
)

// ── Material 3（中性蓝基线，干净克制） ───────────────────

private fun materialBaseline(dark: Boolean): AppPalette = if (dark) AppPalette(
    ink = Color(0xFF0B0C0F),
    inkSoft = Color(0xFF101216),
    surface1 = Color(0xFF16181D),
    surface2 = Color(0xFF1E2127),
    surface3 = Color(0xFF272B33),
    accent = Color(0xFF4DA3FF),
    accentSoft = Color(0xFF16273D),
    accent2 = Color(0xFF8E8CFF),
    amber = Color(0xFFFFB340),
    mint = Color(0xFF32D74B),
    textPrimary = Color(0xFFF2F4F8),
    textSecondary = Color(0xFFA6AEBC),
    textMuted = Color(0xFF6E7686),
    danger = Color(0xFFFF5A52),
    onAccent = Color(0xFF06121F),
    divider = Color(0xFF242830),
    isLight = false,
    accentGradient = listOf(Color(0xFF4DA3FF), Color(0xFF2F7FE8)),
    sunsetGradient = listOf(Color(0xFFFF9F0A), Color(0xFFFF453A)),
    mintGradient = listOf(Color(0xFF32D74B), Color(0xFF64D2FF)),
    violetGradient = listOf(Color(0xFF8E8CFF), Color(0xFF64D2FF)),
    cardRadius = 20.dp,
    playerStyle = PlayerStyle.CARD,
    bgStyle = BgStyle.FLAT,
    glass = false
) else AppPalette(
    ink = Color(0xFFF7F8FA),
    inkSoft = Color(0xFFF1F3F7),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF2F4F8),
    surface3 = Color(0xFFE8EBF0),
    accent = Color(0xFF0A84FF),
    accentSoft = Color(0xFFE3F0FF),
    accent2 = Color(0xFF5E5CE6),
    amber = Color(0xFFFF9F0A),
    mint = Color(0xFF30D158),
    textPrimary = Color(0xFF0B0D12),
    textSecondary = Color(0xFF5B6472),
    textMuted = Color(0xFF98A1AE),
    danger = Color(0xFFFF3B30),
    onAccent = Color(0xFFFFFFFF),
    divider = Color(0xFFE5E8EE),
    isLight = true,
    accentGradient = listOf(Color(0xFF0A84FF), Color(0xFF3D9BFF)),
    sunsetGradient = listOf(Color(0xFFFF9F0A), Color(0xFFFF3B30)),
    mintGradient = listOf(Color(0xFF30D158), Color(0xFF64D2FF)),
    violetGradient = listOf(Color(0xFF5E5CE6), Color(0xFF64D2FF)),
    cardRadius = 20.dp,
    playerStyle = PlayerStyle.CARD,
    bgStyle = BgStyle.FLAT,
    glass = false
)

private fun paletteFromScheme(s: ColorScheme): AppPalette {
    val dark = s.surface.luminance() < 0.5f
    return AppPalette(
        ink = s.surface,
        inkSoft = s.surfaceContainerLow,
        surface1 = s.surfaceContainerLow,
        surface2 = s.surfaceContainerHigh,
        surface3 = s.surfaceContainerHighest,
        accent = s.primary,
        accentSoft = s.primaryContainer,
        accent2 = s.secondary,
        amber = s.tertiary,
        mint = s.secondary,
        textPrimary = s.onSurface,
        textSecondary = s.onSurfaceVariant,
        textMuted = s.outline,
        danger = s.error,
        onAccent = s.onPrimary,
        divider = s.outlineVariant,
        isLight = !dark,
        accentGradient = listOf(s.primary, s.primary.copy(alpha = 0.82f)),
        sunsetGradient = listOf(s.tertiary, s.error),
        mintGradient = listOf(s.secondary, s.tertiary),
        violetGradient = listOf(s.primary, s.tertiary),
        cardRadius = 20.dp,
        playerStyle = PlayerStyle.CARD,
        bgStyle = BgStyle.FLAT,
        glass = false
    )
}

// ── MIUIX（真实 Miuix 组件库） ───────────────────────────
// 主题配色由 MiuixTheme 提供（HyperOS 蓝 #3482FF），这里给出与 Miuix 对齐的页面级配色。

private fun miuixPalette(dark: Boolean): AppPalette = if (dark) AppPalette(
    ink = Color(0xFF000000),
    inkSoft = Color(0xFF0A0A0A),
    surface1 = Color(0xFF1C1C1E),
    surface2 = Color(0xFF2C2C2E),
    surface3 = Color(0xFF3A3A3C),
    accent = Color(0xFF4C9AFF),
    accentSoft = Color(0xFF1A2B44),
    accent2 = Color(0xFF6FAEFF),
    amber = Color(0xFFFFB340),
    mint = Color(0xFF3DDC84),
    textPrimary = Color(0xFFF5F5F7),
    textSecondary = Color(0xFFA1A1A6),
    textMuted = Color(0xFF6E6E73),
    danger = Color(0xFFFF453A),
    onAccent = Color(0xFFFFFFFF),
    divider = Color(0xFF2C2C2E),
    isLight = false,
    accentGradient = listOf(Color(0xFF4C9AFF), Color(0xFF6FAEFF)),
    sunsetGradient = listOf(Color(0xFFFF9F0A), Color(0xFFFF453A)),
    mintGradient = listOf(Color(0xFF3DDC84), Color(0xFF6FE3A2)),
    violetGradient = listOf(Color(0xFF7C5CFF), Color(0xFFC77DFF)),
    cardRadius = 16.dp,
    playerStyle = PlayerStyle.CARD,
    bgStyle = BgStyle.FLAT,
    glass = false
) else AppPalette(
    ink = Color(0xFFF5F5F5),
    inkSoft = Color(0xFFF7F7F7),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF0F0F0),
    surface3 = Color(0xFFE6E6E6),
    accent = Color(0xFF3482FF),
    accentSoft = Color(0xFFE3EEFF),
    accent2 = Color(0xFF5B9BFF),
    amber = Color(0xFFFF9F0A),
    mint = Color(0xFF34C759),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0xFF7A7A7A),
    textMuted = Color(0xFFA6A6A6),
    danger = Color(0xFFFF3B30),
    onAccent = Color(0xFFFFFFFF),
    divider = Color(0xFFE8E8E8),
    isLight = true,
    accentGradient = listOf(Color(0xFF3482FF), Color(0xFF5AA2FF)),
    sunsetGradient = listOf(Color(0xFFFF7A45), Color(0xFFFF4D6D)),
    mintGradient = listOf(Color(0xFF34C759), Color(0xFF6BE08F)),
    violetGradient = listOf(Color(0xFF7C5CFF), Color(0xFFC77DFF)),
    cardRadius = 16.dp,
    playerStyle = PlayerStyle.CARD,
    bgStyle = BgStyle.FLAT,
    glass = false
)

// ── COUI（真实 COUI 组件库） ─────────────────────────────
// 主题配色由 COUITheme 提供（ColorOS 蓝 #0080FF），这里给出与 COUI 对齐的页面级配色。

private fun couiPalette(dark: Boolean): AppPalette = if (dark) AppPalette(
    ink = Color(0xFF000000),
    inkSoft = Color(0xFF0E0E0E),
    surface1 = Color(0xFF1A1A1A),
    surface2 = Color(0xFF242424),
    surface3 = Color(0xFF2E2E2E),
    accent = Color(0xFF1A8CFF),
    accentSoft = Color(0xFF12263F),
    accent2 = Color(0xFF3FD5C3),
    amber = Color(0xFFF5B942),
    mint = Color(0xFF3FD5C3),
    textPrimary = Color(0xFFF2F2F2),
    textSecondary = Color(0xFFA8A8A8),
    textMuted = Color(0xFF6E6E6E),
    danger = Color(0xFFFF6B6F),
    onAccent = Color(0xFFFFFFFF),
    divider = Color(0xFF262626),
    isLight = false,
    accentGradient = listOf(Color(0xFF1A8CFF), Color(0xFF4FA8FF)),
    sunsetGradient = listOf(Color(0xFFFF8A4C), Color(0xFFFF5E7A)),
    mintGradient = listOf(Color(0xFF3FD5C3), Color(0xFF7BE6DA)),
    violetGradient = listOf(Color(0xFF6C7BFF), Color(0xFFB98CFF)),
    cardRadius = 24.dp,
    playerStyle = PlayerStyle.CIRCLE,
    bgStyle = BgStyle.FLAT,
    glass = false
) else AppPalette(
    ink = Color(0xFFF4F4F4),
    inkSoft = Color(0xFFF7F7F7),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF0F0F0),
    surface3 = Color(0xFFE6E6E6),
    accent = Color(0xFF0080FF),
    accentSoft = Color(0xFFDCEBFF),
    accent2 = Color(0xFF0FB5A5),
    amber = Color(0xFFF5A623),
    mint = Color(0xFF0FB5A5),
    textPrimary = Color(0xFF0A0A0A),
    textSecondary = Color(0xFF5C5C5C),
    textMuted = Color(0xFF969696),
    danger = Color(0xFFE5484D),
    onAccent = Color(0xFFFFFFFF),
    divider = Color(0xFFE8E8E8),
    isLight = true,
    accentGradient = listOf(Color(0xFF0080FF), Color(0xFF4FA8FF)),
    sunsetGradient = listOf(Color(0xFFFF8A4C), Color(0xFFFF5E7A)),
    mintGradient = listOf(Color(0xFF0FB5A5), Color(0xFF6BE0D2)),
    violetGradient = listOf(Color(0xFF6C7BFF), Color(0xFFB98CFF)),
    cardRadius = 24.dp,
    playerStyle = PlayerStyle.CIRCLE,
    bgStyle = BgStyle.FLAT,
    glass = false
)

// ── 液态玻璃开关只改“材质”，不篡改配色与背景 ──────────────
// 与 legado 一致：玻璃只作用在悬浮底栏 / 顶栏这两块材质上，页面背景、卡片、配色一律保持原样。

val UiStyle.palette: AppPalette
    get() = when (this) {
        UiStyle.MATERIAL -> ThemeState.materialScheme?.let { scheme ->
            runCatching { paletteFromScheme(scheme) }.getOrNull()
        } ?: materialBaseline(ThemeState.materialDark)
        UiStyle.MIUIX -> miuixPalette(ThemeState.systemDark)
        UiStyle.COUI -> couiPalette(ThemeState.systemDark)
    }

/** 当前皮肤状态：由 MainActivity 在组合之外写入，颜色 getter 读取它实现全局换肤。 */
object ThemeState {
    var style: UiStyle by mutableStateOf(UiStyle.MATERIAL)

    /** 液态玻璃开关（独立于界面风格，只作用于悬浮底栏与顶栏材质）。 */
    var liquidGlass: Boolean by mutableStateOf(false)

    /** 胶囊模式：底栏变为悬浮胶囊（COUI 固定开启）。 */
    var capsuleDock: Boolean by mutableStateOf(true)

    /** Material 3 动态取色结果（MaterialKolor 以壁纸主色为种子生成 Monet 调色板）。 */
    var materialScheme: ColorScheme? by mutableStateOf(null)

    /** 兜底用的系统深浅色状态（Android 12 以下无动态取色）。 */
    var materialDark: Boolean by mutableStateOf(false)

    /** 系统深浅色状态，供 MIUIX / COUI 选择深色配色。 */
    var systemDark: Boolean by mutableStateOf(false)
}

val CurrentStyle: UiStyle get() = ThemeState.style
val CurrentPalette: AppPalette get() = ThemeState.style.palette
val IsLightTheme: Boolean get() = ThemeState.style.palette.isLight
val IsMaterialStyle: Boolean get() = ThemeState.style == UiStyle.MATERIAL
val IsGlassStyle: Boolean get() = ThemeState.liquidGlass
/** 液态玻璃材质开关（真实材质渲染仅在开关开启且系统支持时启用，只作用于悬浮底栏 / 顶栏）。 */
val IsGlassEnabled: Boolean get() = ThemeState.liquidGlass
val IsCapsuleDock: Boolean get() = ThemeState.capsuleDock
/** 悬浮底栏是否启用：COUI 固定悬浮（与 legado 的 ThemeResolver 一致），其余引擎跟随开关。 */
val IsFloatingDock: Boolean get() = ThemeState.capsuleDock || ThemeState.style == UiStyle.COUI
val IsMiuixStyle: Boolean get() = ThemeState.style == UiStyle.MIUIX
val IsCouiStyle: Boolean get() = ThemeState.style == UiStyle.COUI

/** 卡片圆角（按风格归一：Miuix 16dp / COUI 24dp / 其他跟随调色板）。 */
val FlavorCardRadius: Dp
    get() = when (ThemeState.style) {
        UiStyle.MIUIX -> 16.dp
        UiStyle.COUI -> 24.dp
        else -> ThemeState.style.palette.cardRadius
    }

// ── 动态颜色（读取时依赖 ThemeState，切换风格自动重组） ──
val Ink: Color get() = ThemeState.style.palette.ink
val InkSoft: Color get() = ThemeState.style.palette.inkSoft
val Surface1: Color get() = ThemeState.style.palette.surface1
val Surface2: Color get() = ThemeState.style.palette.surface2
val Surface3: Color get() = ThemeState.style.palette.surface3
val Divider: Color get() = ThemeState.style.palette.divider
val Coral: Color get() = ThemeState.style.palette.accent
val CoralSoft: Color get() = ThemeState.style.palette.accentSoft
val Amber: Color get() = ThemeState.style.palette.amber
val Mint: Color get() = ThemeState.style.palette.mint
val TextPrimary: Color get() = ThemeState.style.palette.textPrimary
val TextSecondary: Color get() = ThemeState.style.palette.textSecondary
val TextMuted: Color get() = ThemeState.style.palette.textMuted
val Danger: Color get() = ThemeState.style.palette.danger
val OnAccent: Color get() = ThemeState.style.palette.onAccent
val CardRadius: Dp get() = ThemeState.style.palette.cardRadius

/** 叠层/描边用的“薄纱色”：深色主题为白色，浅色主题为深墨色。 */
val Veil: Color get() = if (ThemeState.style.palette.isLight) Color(0xFF0B1220) else Color(0xFFFFFFFF)

val CoralGradient: List<Color> get() = ThemeState.style.palette.accentGradient
val SunsetGradient: List<Color> get() = ThemeState.style.palette.sunsetGradient
val MintGradient: List<Color> get() = ThemeState.style.palette.mintGradient
val VioletGradient: List<Color> get() = ThemeState.style.palette.violetGradient

@Composable
private fun colorSchemeFor(p: AppPalette) = if (p.isLight) {
    lightColorScheme(
        primary = p.accent,
        onPrimary = p.onAccent,
        primaryContainer = p.accentSoft,
        onPrimaryContainer = p.accent,
        secondary = p.accent2,
        onSecondary = p.onAccent,
        tertiary = p.amber,
        onTertiary = Color.White,
        background = p.ink,
        onBackground = p.textPrimary,
        surface = p.surface1,
        onSurface = p.textPrimary,
        surfaceVariant = p.surface2,
        onSurfaceVariant = p.textSecondary,
        surfaceContainer = p.surface1,
        surfaceContainerHigh = p.surface2,
        surfaceContainerHighest = p.surface3,
        surfaceContainerLow = p.inkSoft,
        outline = p.textMuted.copy(alpha = 0.5f),
        outlineVariant = p.divider,
        error = p.danger,
        onError = Color.White
    )
} else {
    darkColorScheme(
        primary = p.accent,
        onPrimary = p.onAccent,
        primaryContainer = p.accent.copy(alpha = 0.22f),
        onPrimaryContainer = p.accentSoft,
        secondary = p.mint,
        onSecondary = p.onAccent,
        tertiary = p.amber,
        onTertiary = Color(0xFF2B1D00),
        background = p.ink,
        onBackground = p.textPrimary,
        surface = p.surface1,
        onSurface = p.textPrimary,
        surfaceVariant = p.surface2,
        onSurfaceVariant = p.textSecondary,
        surfaceContainer = p.surface1,
        surfaceContainerHigh = p.surface2,
        surfaceContainerHighest = p.surface3,
        surfaceContainerLow = p.inkSoft,
        outline = p.textMuted.copy(alpha = 0.5f),
        outlineVariant = p.divider,
        error = p.danger,
        onError = Color.White
    )
}

private fun appTypography(style: UiStyle): Typography {
    val display = FontFamily.SansSerif
    val bold = FontWeight.Bold
    val semi = FontWeight.SemiBold
    val medium = FontWeight.Medium
    val bigTitle = when (style) {
        UiStyle.MIUIX -> 29.sp
        UiStyle.COUI -> 30.sp
        else -> 28.sp
    }
    val titleLg = when (style) {
        UiStyle.MIUIX, UiStyle.COUI -> 21.sp
        else -> 20.sp
    }
    return Typography(
        displayLarge = TextStyle(fontFamily = display, fontWeight = bold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.6).sp),
        headlineLarge = TextStyle(fontFamily = display, fontWeight = bold, fontSize = bigTitle, lineHeight = (bigTitle.value + 6).sp, letterSpacing = (-0.4).sp),
        headlineMedium = TextStyle(fontFamily = display, fontWeight = bold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
        titleLarge = TextStyle(fontFamily = display, fontWeight = bold, fontSize = titleLg, lineHeight = (titleLg.value + 6).sp, letterSpacing = (-0.2).sp),
        titleMedium = TextStyle(fontFamily = display, fontWeight = semi, fontSize = 17.sp, lineHeight = 23.sp),
        titleSmall = TextStyle(fontFamily = display, fontWeight = semi, fontSize = 15.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = display, fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = display, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = display, fontSize = 12.5.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontFamily = display, fontWeight = medium, fontSize = 14.sp, lineHeight = 19.sp),
        labelMedium = TextStyle(fontFamily = display, fontWeight = medium, fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = display, fontWeight = medium, fontSize = 11.sp, lineHeight = 15.sp)
    )
}

/**
 * 全局主题：
 * - Material 3：MaterialTheme + MaterialKolor 动态取色（Monet 调色板，始终生效，与玻璃开关无关）；
 * - Miuix：叠加真实的 [MiuixTheme]，MiuixApp.kt 整套界面全部由 Miuix 组件搭建；
 * - COUI：叠加真实的 [COUITheme]，CouiApp.kt 整套界面全部由 COUI 组件搭建；
 * - 液态玻璃：独立材质开关，只影响悬浮底栏 / 顶栏的材质绘制（见 LiquidGlass.kt），不改变页面背景与配色。
 */
@Composable
fun SMusicTheme(
    style: UiStyle = ThemeState.style,
    liquidGlass: Boolean = ThemeState.liquidGlass,
    capsuleDock: Boolean = ThemeState.capsuleDock,
    content: @Composable () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val resources = LocalResources.current
    val glass = liquidGlass
    // 同步全局主题状态：必须在 content 组合之前写入。
    // 否则切换风格时会出现“主题已切到新引擎、子界面仍按旧 ThemeState 组合”的错配帧
    // （例如 Material 主题下 MiuixApp 仍用 Miuix backdrop，或反之），是 v3.10 切换闪退的根源。
    if (ThemeState.style != style || ThemeState.liquidGlass != glass ||
        ThemeState.capsuleDock != capsuleDock || ThemeState.systemDark != dark
    ) {
        val previousStyle = ThemeState.style
        ThemeState.style = style
        ThemeState.liquidGlass = glass
        ThemeState.capsuleDock = capsuleDock
        ThemeState.systemDark = dark
        ThemeState.materialDark = dark
        if (previousStyle != style) {
            AppLog.log("theme", "切换界面风格 $previousStyle -> $style (dark=$dark glass=$glass capsule=$capsuleDock)")
        }
    }
    // Material 3 动态取色：Android 12+ 取系统壁纸主色作为种子，交给 MaterialKolor 生成完整 Monet 调色板；
    // 只在 Material 风格下计算，低版本 / 取色失败时回退品牌蓝基线配色（runCatching 兜底，避免闪退）。
    val seedColor = remember(dark, resources) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { Color(resources.getColor(android.R.color.system_accent1_500, null)) }
                .getOrDefault(Color(0xFF0A84FF))
        } else {
            Color(0xFF0A84FF)
        }
    }
    val materialScheme: ColorScheme? = remember(seedColor, dark, style) {
        if (style == UiStyle.MATERIAL) {
            runCatching {
                dynamicColorScheme(
                    seedColor = seedColor,
                    isDark = dark,
                    isAmoled = false,
                    style = PaletteStyle.TonalSpot
                )
            }.onFailure {
                AppLog.log("theme", "Material 动态取色失败，回退基线配色: ${it.stackTraceToString()}")
            }.getOrNull()
        } else null
    }
    SideEffect {
        ThemeState.materialScheme = materialScheme
    }
    val p = when (style) {
        UiStyle.MATERIAL -> materialScheme?.let { scheme ->
            runCatching { paletteFromScheme(scheme) }.getOrNull()
        } ?: materialBaseline(dark)
        else -> style.palette
    }
    val miuixController = remember(dark) {
        MiuixThemeController(
            colorSchemeMode = if (dark) MiuixColorSchemeMode.Dark else MiuixColorSchemeMode.Light,
            keyColor = Color(0xFF3482FF)
        )
    }
    val couiController = remember(dark) {
        CouiThemeController(
            colorSchemeMode = if (dark) CouiColorSchemeMode.Dark else CouiColorSchemeMode.Light,
            keyColor = Color(0xFF0080FF)
        )
    }
    // 与 legado 一样用 movableContentOf 保持内容身份：切换 MiuixTheme / COUITheme / Material 包装时
    // 不销毁重建整棵界面树，避免切换风格时状态丢失与重组异常。
    val currentContent by rememberUpdatedState(content)
    val themedContent = remember { movableContentOf { currentContent() } }
    MaterialTheme(
        colorScheme = if (style == UiStyle.MATERIAL && materialScheme != null) {
            materialScheme
        } else {
            colorSchemeFor(p)
        },
        typography = appTypography(style)
    ) {
        when (style) {
            UiStyle.MIUIX -> MiuixTheme(controller = miuixController, content = themedContent)
            UiStyle.COUI -> COUITheme(controller = couiController, content = themedContent)
            else -> themedContent()
        }
    }
}
