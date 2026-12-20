package yos.music.player.data.libraries

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.funny.data_saver.core.mutableDataSaverListStateOf
import yos.music.player.data.PlayListSaver

/**
 * S-Music 应用内置收藏（本地持久化，不依赖酷狗登录）。
 *
 * 在线歌曲与本地歌曲统一存放在本机数据中，退出/重启后依然保留；
 * 登录酷狗账号时由 [yos.music.player.data.repositories.FavoriteRepository]
 * 额外尽力同步一份到云端，但本地始终是主要数据源。
 */
@Stable
object LocalFavoriteLibrary {

    var items by mutableDataSaverListStateOf(
        dataSaverInterface = PlayListSaver,
        key = "smusic_local_favorites_v1",
        initialValue = listOf<YosMediaItem>()
    )
        private set

    /** 收藏键：优先 mediaId（在线为 kugou-online-<hash>），否则用 uri。 */
    fun keyOf(song: YosMediaItem): String? =
        song.mediaId?.takeIf { it.isNotBlank() } ?: song.uri?.toString()

    fun isFavorite(song: YosMediaItem): Boolean {
        val key = keyOf(song) ?: return false
        return items.any { keyOf(it) == key }
    }

    /** 添加收藏（最新收藏排在最前）；已存在返回 false。 */
    fun addMusic(song: YosMediaItem): Boolean {
        val key = keyOf(song) ?: return false
        if (items.any { keyOf(it) == key }) return false
        items = listOf(song) + items
        return true
    }

    fun removeMusic(song: YosMediaItem) {
        val key = keyOf(song)
        items = if (key != null) items.filterNot { keyOf(it) == key } else items - song
    }

    /** 清空内置收藏。 */
    fun clear() {
        items = emptyList()
    }
}
