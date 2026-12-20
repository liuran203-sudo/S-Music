package yos.music.player.ui.widgets.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smusic.app.LxBridge
import com.smusic.app.data.Platform

/**
 * S-Music：在线歌曲的音乐平台小标（QQ / 网易 / 酷狗 / 酷我 / 咪咕）。
 * 优先用条目上记录的实际播放平台（跨平台匹配后会更新），否则按 mediaId 查桥接登记表。
 */
@Composable
fun PlatformBadge(
    mediaId: String?,
    modifier: Modifier = Modifier,
    platformKey: String? = null,
) {
    val key = platformKey?.takeIf { it.isNotBlank() }
        ?: LxBridge.platformOfMediaId(mediaId)
        ?: return
    val platform = Platform.of(key) ?: return
    val color = Color(platform.colorArgb.toInt())
    Box(
        modifier
            .padding(start = 6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(
            text = platform.shortLabel,
            color = color,
            fontSize = 9.sp,
            lineHeight = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
