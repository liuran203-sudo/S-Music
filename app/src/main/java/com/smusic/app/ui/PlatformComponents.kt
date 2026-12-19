package com.smusic.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.suqi8.coui.kmp.basic.Button as CouiButton
import io.github.suqi8.coui.kmp.basic.ButtonDefaults as CouiButtonDefaults
import io.github.suqi8.coui.kmp.basic.Card as CouiCard
import io.github.suqi8.coui.kmp.basic.IconButton as CouiIconButton
import io.github.suqi8.coui.kmp.basic.NavigationBar as CouiNavigationBar
import io.github.suqi8.coui.kmp.basic.NavigationBarItem as CouiNavigationBarItem
import io.github.suqi8.coui.kmp.basic.SmallTitle as CouiSmallTitle
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar as CouiSmallTopAppBar
import io.github.suqi8.coui.kmp.basic.TabRow as CouiTabRow
import io.github.suqi8.coui.kmp.preference.ArrowPreference as CouiArrowPreference
import io.github.suqi8.coui.kmp.preference.PreferenceCategory as CouiPreferenceCategory
import io.github.suqi8.coui.kmp.preference.SwitchPreference as CouiSwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import com.smusic.app.data.UiStyle
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.NavigationBar as MiuixNavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem as MiuixNavigationBarItem
import top.yukonga.miuix.kmp.basic.SmallTitle as MiuixSmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as MiuixSmallTopAppBar
import top.yukonga.miuix.kmp.basic.TabRow as MiuixTabRow
import top.yukonga.miuix.kmp.preference.ArrowPreference as MiuixArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference as MiuixSwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 真实组件库适配层。
 *
 * Miuix（top.yukonga.miuix.kmp）与 COUI（io.github.suqi8.coui.kmp）不是"画得像"：
 * 这里直接调用两个库的真实 Composable（顶栏、底栏、卡片、按钮、Tab、偏好项、开关），
 * 颜色由 MiuixTheme / COUITheme 下发。液态玻璃开启时，这些库组件所在的表面统一换成本应用的
 * 液态玻璃材质，以保证整套界面的材质一致。
 */

data class PlatformNavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon
)

/** 当前风格是否由真实组件库接管（非液态玻璃模式下）。 */
val UsesLibraryChrome: Boolean get() = !IsGlassEnabled && (IsMiuixStyle || IsCouiStyle)

/** 真实 Miuix / COUI 顶栏（小标题栏，自带状态栏 insets）。 */
@Composable
fun PlatformTopBar(
    title: String,
    subtitle: String = "",
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    when (CurrentStyle) {
        UiStyle.MIUIX -> {
            val colors = MiuixTheme.colorScheme
            MiuixSmallTopAppBar(
                title = title,
                subtitle = subtitle,
                color = colors.surface,
                titleColor = colors.onSurface,
                subtitleColor = colors.onSurfaceVariantSummary,
                navigationIcon = {
                    if (onBack != null) {
                        MiuixIconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                tint = colors.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                },
                actions = actions
            )
        }
        UiStyle.COUI -> {
            val colors = COUITheme.colorScheme
            CouiSmallTopAppBar(
                title = title,
                subtitle = subtitle,
                color = colors.background,
                titleColor = colors.labelPrimary,
                subtitleColor = colors.labelSecondaryVariant,
                dividerColor = colors.divider,
                navigationIcon = {
                    if (onBack != null) {
                        CouiIconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                tint = colors.labelPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                },
                actions = actions
            )
        }
        else -> Unit
    }
}

/** 真实 Miuix 通栏底栏。 */
@Composable
fun PlatformMiuixBottomBar(
    items: List<PlatformNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val colors = MiuixTheme.colorScheme
    MiuixNavigationBar(color = colors.surface) {
        items.forEachIndexed { index, item ->
            MiuixNavigationBarItem(
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                icon = if (index == selectedIndex) item.selectedIcon else item.icon,
                label = item.label
            )
        }
    }
}

/** 真实 COUI 通栏底栏（ColorOS 风格）。 */
@Composable
fun PlatformCouiBottomBar(
    items: List<PlatformNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    CouiNavigationBar {
        items.forEachIndexed { index, item ->
            CouiNavigationBarItem(
                selected = index == selectedIndex,
                onClick = { onSelect(index) },
                icon = if (index == selectedIndex) item.selectedIcon else item.icon,
                label = item.label
            )
        }
    }
}

/** 真实 Miuix / COUI 分段 Tab（用于曲库 / 本地页的标签切换）。 */
@Composable
fun PlatformTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    when (CurrentStyle) {
        UiStyle.MIUIX -> MiuixTabRow(
            tabs = tabs,
            selectedTabIndex = selectedIndex,
            onTabSelected = onTabSelected,
            modifier = modifier
        )
        UiStyle.COUI -> CouiTabRow(
            tabs = tabs,
            selectedTabIndex = selectedIndex,
            onTabSelected = onTabSelected,
            modifier = modifier
        )
        else -> Unit
    }
}

/** 真实 Miuix / COUI 主按钮（实心胶囊）。 */
@Composable
fun PlatformPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    when (CurrentStyle) {
        UiStyle.MIUIX -> MiuixButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled
        ) {
            Text(text, color = Color.White, fontWeight = FontWeight.SemiBold)
        }
        UiStyle.COUI -> CouiButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            colors = CouiButtonDefaults.buttonColorsPrimary()
        ) {
            Text(text, color = Color.White, fontWeight = FontWeight.SemiBold)
        }
        else -> Unit
    }
}

/** 设置页分组：Miuix = SmallTitle + 真实 Card；COUI = PreferenceCategory + 真实 Card。 */
@Composable
fun PlatformSettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    when (CurrentStyle) {
        UiStyle.MIUIX -> Column(modifier.fillMaxWidth()) {
            val colors = MiuixTheme.colorScheme
            MiuixSmallTitle(
                text = title,
                textColor = colors.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 8.dp, bottom = 2.dp)
            )
            MiuixCard(cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), content = content)
            }
        }
        UiStyle.COUI -> Column(modifier.fillMaxWidth()) {
            val colors = COUITheme.colorScheme
            CouiPreferenceCategory(title = title, titleColor = colors.labelSecondary, modifier = Modifier.fillMaxWidth())
            CouiCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), content = content)
            }
        }
        else -> Unit
    }
}

/** 真实 Miuix / COUI 开关偏好行。 */
@Composable
fun PlatformSwitchPreference(
    title: String,
    summary: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    when (CurrentStyle) {
        UiStyle.MIUIX -> MiuixSwitchPreference(
            checked = checked,
            onCheckedChange = onCheckedChange,
            title = title,
            summary = summary,
            enabled = enabled,
            modifier = modifier
        )
        UiStyle.COUI -> CouiSwitchPreference(
            checked = checked,
            onCheckedChange = onCheckedChange,
            title = title,
            summary = summary,
            enabled = enabled,
            modifier = modifier
        )
        else -> Unit
    }
}

/** 真实 Miuix / COUI 箭头偏好行（可带左侧图标）。 */
@Composable
fun PlatformArrowPreference(
    title: String,
    summary: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    startAction: (@Composable () -> Unit)? = null
) {
    when (CurrentStyle) {
        UiStyle.MIUIX -> MiuixArrowPreference(
            title = title,
            summary = summary,
            onClick = onClick,
            modifier = modifier,
            startAction = startAction
        )
        UiStyle.COUI -> CouiArrowPreference(
            title = title,
            summary = summary,
            onClick = onClick,
            modifier = modifier,
            startAction = startAction
        )
        else -> Unit
    }
}

/** 真实 COUI 小标题（独立使用）。 */
@Composable
fun PlatformSmallTitle(text: String, modifier: Modifier = Modifier) {
    when (CurrentStyle) {
        UiStyle.MIUIX -> MiuixSmallTitle(text = text, modifier = modifier)
        UiStyle.COUI -> CouiSmallTitle(text = text, modifier = modifier)
        else -> Text(
            text,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
            color = TextMuted,
            modifier = modifier.padding(horizontal = 4.dp)
        )
    }
}