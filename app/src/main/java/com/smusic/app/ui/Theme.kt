package com.smusic.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smusic.app.data.UiStyle
import io.github.suqi8.coui.kmp.theme.ColorSchemeMode as CouiColorSchemeMode
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.ThemeController as CouiThemeController
import top.yukonga.miuix.kmp.theme.ColorSchemeMode as MiuixColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController as MiuixThemeController

/** 播放页主视觉形态：方形封面 / 液态玻璃 / 大圆角卡片 / 圆形封面。 */
enum class PlayerStyle { GLASS, CARD, CIRCLE }

/** 背景绘制方式：纯色、柔和渐变、或液态玻璃的彩色光晕。 */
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

// ── Material 3 ──────────────────────────────────────────

private fun materialBaseline(dark: Boolean): AppPalette = if (dark) AppPalette(
    ink = Color(0xFF141218),
    inkSoft = Color(0xFF1D1B20),
    surface1 = Color(0xFF1D1B20),
    surface2 = Color(0xFF2B2930),
    surface3 = Color(0xFF36343B),
    accent = Color(0xFFD0BCFF),
    accentSoft = Color(0xFF4F378B),
    accent2 = Color(0xFFCCC2DC),
    amber = Color(0xFFEFB8C8),
    mint = Color(0xFFB0CCB8),
    textPrimary = Color(0xFFE6E0E9),
    textSecondary = Color(0xFFCAC4D0),
    textMuted = Color(0xFF938F99),
    danger = Color(0xFFF2B8B5),
    onAccent = Color(0xFF381E72),
    divider = Color(0xFF49454F),
    isLight = false,
    accentGradient = listOf(Color(0xFFD0BCFF), Color(0xFFEADDFF)),
    sunsetGradient = listOf(Color(0xFFEFB8C8), Color(0xFFFFD8E4)),
    mintGradient = listOf(Color(0xFFB0CCB8), Color(0xFFCCE8D0)),
    violetGradient = listOf(Color(0xFFD0BCFF), Color(0xFFCCC2DC)),
    cardRadius = 20.dp,
    playerStyle = PlayerStyle.CARD,
    bgStyle = BgStyle.GRADIENT,
    glass = false
) else AppPalette(
    ink = Color(0xFFF8F5FC),
    inkSoft = Color(0xFFF3EDF7),
    surface1 = Color(0xFFFEF7FF),
    surface2 = Color(0xFFF3EDF7),
    surface3 = Color(0xFFECE6F0),
    accent = Color(0xFF6750A4),
    accentSoft = Color(0xFFEADDFF),
    accent2 = Color(0xFF625B71),
    amber = Color(0xFF7D5260),
    mint = Color(0xFF3F6B4F),
    textPrimary = Color(0xFF1D1B20),
    textSecondary = Color(0xFF49454F),
    textMuted = Color(0xFF79747E),
    danger = Color(0xFFB3261E),
    onAccent = Color(0xFFFFFFFF),
    divider = Color(0xFFCAC4D0),
    isLight = true,
    accentGradient = listOf(Color(0xFF6750A4), Color(0xFF7F67BE)),
    sunsetGradient = listOf(Color(0xFF7D5260), Color(0xFFB3261E)),
    mintGradient = listOf(Color(0xFF3F6B4F), Color(0xFF6BA37F)),
    violetGradient = listOf(Color(0xFF6750A4), Color(0xFF625B71)),
    cardRadius = 20.dp,
    playerStyle = PlayerStyle.CARD,
    bgStyle = BgStyle.GRADIENT,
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
        bgStyle = BgStyle.GRADIENT,
        glass = false
    )
}

// ── MIUIX（真实 Miuix 组件库） ───────────────────────────
// 主题配色由 MiuixTheme 提供（HyperOS 蓝 #3482FF），这里只给出与 Miuix 对齐的页面级配色。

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
// 主题配色由 COUITheme 提供（ColorOS 绿 #1FB36B），这里只给出与 COUI 对齐的页面级配色。

private fun couiPalette(dark: Boolean): AppPalette = if (dark) AppPalette(
    ink = Color(0xFF0A0A0A),
    inkSoft = Color(0xFF101010),
    surface1 = Color(0xFF1A1C1A),
    surface2 = Color(0xFF242624),
    surface3 = Color(0xFF2E322E),
    accent = Color(0xFF35C685),
    accentSoft = Color(0xFF163A2A),
    accent2 = Color(0xFF3FD5C3),
    amber = Color(0xFFF5B942),
    mint = Color(0xFF3FD5C3),
    textPrimary = Color(0xFFF1F7F3),
    textSecondary = Color(0xFFA6B5AD),
    textMuted = Color(0xFF6E7F76),
    danger = Color(0xFFFF6B6F),
    onAccent = Color(0xFF04150D),
    divider = Color(0xFF262826),
    isLight = false,
    accentGradient = listOf(Color(0xFF35C685), Color(0xFF5ADCA4)),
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
    accent = Color(0xFF1FB36B),
    accentSoft = Color(0xFFD9F3E6),
    accent2 = Color(0xFF12B8A6),
    amber = Color(0xFFF5A623),
    mint = Color(0xFF12B8A6),
    textPrimary = Color(0xFF0E1A13),
    textSecondary = Color(0xFF5C6B64),
    textMuted = Color(0xFF96A39D),
    danger = Color(0xFFE5484D),
    onAccent = Color(0xFFFFFFFF),
    divider = Color(0xFFE8E8E8),
    isLight = true,
    accentGradient = listOf(Color(0xFF1FB36B), Color(0xFF57D49B)),
    sunsetGradient = listOf(Color(0xFFFF8A4C), Color(0xFFFF5E7A)),
    mintGradient = listOf(Color(0xFF12B8A6), Color(0xFF6BE0D2)),
    violetGradient = listOf(Color(0xFF6C7BFF), Color(0xFFB98CFF)),
    cardRadius = 24.dp,
    playerStyle = PlayerStyle.CIRCLE,
    bgStyle = BgStyle.FLAT,
    glass = false
)

// ── 液态玻璃（可叠加在所有风格上的材质开关） ──────────────
// 开启后页面统一使用深空通透底 + 明亮强调色，控件由 LiquidGlass.kt 实时采样背景并做折射。

private fun AppPalette.withGlass(): AppPalette {
    if (glass) return this
    val glassAccent = when {
        accent.luminance() > 0.45f -> accent
        else -> Color(0xFF7DB4FF)
    }
    return copy(
        ink = Color(0xFF05060A),
        inkSoft = Color(0xFF0B0D14),
        surface1 = Color(0xFF11141D),
        surface2 = Color(0xFF191D29),
        surface3 = Color(0xFF232838),
        accent = glassAccent,
        accentSoft = Color(0xFF1B2B47),
        accent2 = Color(0xFFFF6B8B),
        amber = Color(0xFFFFC857),
        mint = Color(0xFF4CD7B0),
        textPrimary = Color(0xFFF7F8FC),
        textSecondary = Color(0xFFB6BDD2),
        textMuted = Color(0xFF7A829B),
        danger = Color(0xFFFF6B6F),
        onAccent = Color(0xFF061224),
        divider = Color(0x24FFFFFF),
        isLight = false,
        accentGradient = listOf(Color(0xFF6EA8FF), Color(0xFF9B7BFF)),
        sunsetGradient = listOf(Color(0xFFFF6B8B), Color(0xFFFFB86B)),
        mintGradient = listOf(Color(0xFF4CD7B0), Color(0xFF6EA8FF)),
        violetGradient = listOf(Color(0xFF9B7BFF), Color(0xFFFF6B8B)),
        playerStyle = PlayerStyle.GLASS,
        bgStyle = BgStyle.LIQUID,
        glass = true
    )
}

val UiStyle.palette: AppPalette
    get() {
        val base = when (this) {
            UiStyle.MATERIAL -> ThemeState.materialScheme?.let { paletteFromScheme(it) }
                ?: materialBaseline(ThemeState.materialDark)
            UiStyle.MIUIX -> miuixPalette(ThemeState.systemDark)
            UiStyle.COUI -> couiPalette(ThemeState.systemDark)
        }
        return if (ThemeState.liquidGlass) base.withGlass() else base
    }

/** 当前皮肤状态：由 MainActivity 在组合之外写入，颜色 getter 读取它实现全局换肤。 */
object ThemeState {
    var style: UiStyle by mutableStateOf(UiStyle.MATERIAL)

    /** 液态玻璃开关（独立于界面风格）。 */
    var liquidGlass: Boolean by mutableStateOf(false)

    /** Material 3 动态取色结果（Android 12+ 跟随壁纸），由 SMusicTheme 在 SideEffect 中写入。 */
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
/** 液态玻璃材质开关（真实材质渲染仅在开关开启时启用）。 */
val IsGlassEnabled: Boolean get() = ThemeState.liquidGlass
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

/** 叠层/描边用的"薄纱色"：深色主题为白色，浅色主题为深墨色。 */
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
    // 各风格的字号层级略有差异：Miuix 标题更紧凑，COUI 大标题更醒目
    val bigTitle = when (style) {
        UiStyle.MIUIX -> 29.sp
        UiStyle.COUI -> 30.sp
        else -> 28.sp
    }
    val titleLg = when (style) {
        UiStyle.MIUIX -> 21.sp
        UiStyle.COUI -> 21.sp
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
 * - Material 3：MaterialTheme + 动态取色；
 * - Miuix：在 MaterialTheme 外层/内层叠加真实的 [MiuixTheme]（top.yukonga.miuix.kmp），
 *   所有 Miuix 组件（顶栏 / 底栏 / 偏好项 / 按钮 / 开关…）都从 MiuixTheme 取色；
 * - COUI：叠加真实的 [COUITheme]（io.github.suqi8.coui.kmp），所有 COUI 组件从 COUITheme 取色；
 * - 液态玻璃：独立开关，开启时 [ThemeState.liquidGlass] 为 true，页面配色与材质统一切换到玻璃模式。
 */
@Composable
fun SMusicTheme(
    style: UiStyle = ThemeState.style,
    liquidGlass: Boolean = ThemeState.liquidGlass,
    content: @Composable () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val glass = liquidGlass
    val materialScheme: ColorScheme? = if (style == UiStyle.MATERIAL && !glass) {
        remember(dark) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                null
            }
        }
    } else null
    // 在组合外同步系统深浅色与 Material 动态配色，供非 @Composable 的 palette getter 读取
    SideEffect {
        ThemeState.systemDark = dark
        ThemeState.liquidGlass = glass
        ThemeState.materialScheme = materialScheme
        ThemeState.materialDark = dark
    }
    val p = when (style) {
        UiStyle.MATERIAL -> (materialScheme?.let { paletteFromScheme(it) } ?: materialBaseline(dark))
            .let { if (glass) it.withGlass() else it }
        else -> style.palette
    }
    val miuixController = remember(style, dark, glass) {
        MiuixThemeController(
            colorSchemeMode = if (glass) MiuixColorSchemeMode.Dark else MiuixColorSchemeMode.System,
            keyColor = Color(0xFF3482FF)
        )
    }
    val couiController = remember(style, dark, glass) {
        CouiThemeController(
            colorSchemeMode = if (glass) CouiColorSchemeMode.Dark else CouiColorSchemeMode.System,
            keyColor = Color(0xFF1FB36B)
        )
    }
    MaterialTheme(
        colorScheme = if (style == UiStyle.MATERIAL && !glass) materialScheme ?: colorSchemeFor(p) else colorSchemeFor(p),
        typography = appTypography(style)
    ) {
        when (style) {
            UiStyle.MIUIX -> MiuixTheme(controller = miuixController, content = content)
            UiStyle.COUI -> COUITheme(controller = couiController, content = content)
            else -> content()
        }
    }
}