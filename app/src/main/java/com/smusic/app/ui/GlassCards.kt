package com.smusic.app.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.Card as CouiCard
import top.yukonga.miuix.kmp.basic.Card as MiuixCard

/**
 * Miuix / COUI 卡片封装：
 * 与 legado 一致，液态玻璃只作用于顶栏 / 悬浮底栏，卡片始终保持组件库原生外观（不再变透明玻璃卡）。
 */
@Composable
internal fun MiuixGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    insideMargin: PaddingValues? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (insideMargin != null) {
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
    if (insideMargin != null) {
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
