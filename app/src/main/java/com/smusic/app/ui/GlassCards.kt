package com.smusic.app.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.Card as CouiCard
import io.github.suqi8.coui.kmp.basic.CardDefaults as CouiCardDefaults
import io.github.suqi8.coui.kmp.theme.COUITheme
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.CardDefaults as MiuixCardDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Miuix / COUI 卡片的液态玻璃外壳：
 * 开启液态玻璃时卡片容器透明，由 [liquidGlassSurface] 绘制折射/模糊/高光面板；
 * 关闭时保持组件库原生卡片外观。
 */
@Composable
internal fun MiuixGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    insideMargin: PaddingValues? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (IsGlassEnabled && LocalGlassBackdrop.current != null) {
        val glassModifier = modifier.liquidGlassSurface(RoundedCornerShape(cornerRadius), elevation = 6.dp)
        val glassColors = MiuixCardDefaults.defaultColors(Color.Transparent, MiuixTheme.colorScheme.onSurface)
        if (insideMargin != null) {
            MiuixCard(
                modifier = glassModifier,
                cornerRadius = cornerRadius,
                insideMargin = insideMargin,
                colors = glassColors,
                onClick = onClick,
                content = content
            )
        } else {
            MiuixCard(
                modifier = glassModifier,
                cornerRadius = cornerRadius,
                colors = glassColors,
                onClick = onClick,
                content = content
            )
        }
    } else if (insideMargin != null) {
        MiuixCard(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            onClick = onClick,
            content = content
        )
    } else {
        MiuixCard(
            modifier = modifier,
            cornerRadius = cornerRadius,
            onClick = onClick,
            content = content
        )
    }
}

@Composable
internal fun CouiGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    insideMargin: PaddingValues? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (IsGlassEnabled && LocalGlassBackdrop.current != null) {
        val glassModifier = modifier.liquidGlassSurface(RoundedCornerShape(cornerRadius), elevation = 6.dp)
        val glassColors = CouiCardDefaults.defaultColors(Color.Transparent, COUITheme.colorScheme.labelPrimary)
        if (insideMargin != null) {
            CouiCard(
                modifier = glassModifier,
                cornerRadius = cornerRadius,
                insideMargin = insideMargin,
                colors = glassColors,
                onClick = onClick,
                content = content
            )
        } else {
            CouiCard(
                modifier = glassModifier,
                cornerRadius = cornerRadius,
                colors = glassColors,
                onClick = onClick,
                content = content
            )
        }
    } else if (insideMargin != null) {
        CouiCard(
            modifier = modifier,
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            onClick = onClick,
            content = content
        )
    } else {
        CouiCard(
            modifier = modifier,
            cornerRadius = cornerRadius,
            onClick = onClick,
            content = content
        )
    }
}
