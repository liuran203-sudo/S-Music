package yos.music.player.data.libraries

import androidx.annotation.DrawableRes
import yos.music.player.R

/**
 * 桌面图标样式。S-Music 仅保留自绘图标（经典），不再提供外部品牌风格的图标变体。
 */
enum class AppIconStyle(
    val storageValue: String,
    val aliasName: String,
    val nameRes: Int,
    @DrawableRes val previewBackRes: Int,
    @DrawableRes val previewFrontRes: Int,
    val previewScale: Float
) {
    Classic(
        storageValue = "classic",
        aliasName = "Classic",
        nameRes = R.string.app_icon_style_classic,
        previewBackRes = R.drawable.ic_smusic_launcher_back,
        previewFrontRes = R.drawable.ic_smusic_launcher_fg,
        previewScale = 1f
    );

    companion object {
        /** 按存储值取样式，未知的存储值回退为 [Classic]。 */
        fun fromStorage(raw: String?): AppIconStyle =
            entries.firstOrNull { it.storageValue == raw } ?: Classic
    }
}
