package yos.music.player.data.repositories

import yos.music.player.data.libraries.FavPlayListLibrary
import yos.music.player.data.libraries.LocalFavoriteLibrary
import yos.music.player.data.libraries.YosMediaItem
import yos.music.player.data.objects.KugouSyncCoordinator
import yos.music.player.native.KugouApiService

/** 歌曲来源：本地 / 在线（保留枚举供 UI 判定，收藏本身统一存本机）。 */
enum class MusicSource { LOCAL, KUGOU }

/**
 * 统一收藏门面（S-Music 内置收藏版）。
 *
 * - **本机收藏是唯一主数据源**：[LocalFavoriteLibrary] 持久化在应用私有数据中，
 *   本地歌曲同时兼容旧版 [FavPlayListLibrary] 数据；未登录酷狗也可以正常收藏/取消收藏。
 * - **酷狗云端仅作可选同步**：已登录酷狗时，在线歌曲的收藏会尽力同步到云端「我喜欢」歌单，
 *   同步失败不影响本地收藏结果；未登录时不发起任何云端请求。
 */
object FavoriteRepository {

    /** 来源判定：在线歌曲 mediaId 形如 kugou-online-<hash>（播放链既有约定），其余为本地。 */
    fun sourceOf(song: YosMediaItem): MusicSource =
        if (song.mediaId?.startsWith("kugou-online-") == true) MusicSource.KUGOU else MusicSource.LOCAL

    internal fun kugouHash(song: YosMediaItem): String? =
        song.mediaId?.removePrefix("kugou-online-")?.lowercase()?.takeIf { it.isNotEmpty() }

    /** 稳定的收藏键（用于单行 Compose 状态订阅与复用 key）：在线返回小写 hash，本地返回 Uri。 */
    fun favoriteKey(song: YosMediaItem): Any? = when (sourceOf(song)) {
        MusicSource.KUGOU -> kugouHash(song)
        MusicSource.LOCAL -> song.uri
    }

    /** 收藏状态（同步读本机状态，绝不在重组时发网络请求）。 */
    fun isFavorite(song: YosMediaItem): Boolean = when (sourceOf(song)) {
        MusicSource.LOCAL ->
            LocalFavoriteLibrary.isFavorite(song) || FavPlayListLibrary.isFavorite(song)

        MusicSource.KUGOU -> {
            if (LocalFavoriteLibrary.isFavorite(song)) return true
            val hash = kugouHash(song) ?: return false
            // 已登录时兼容云端已有的「我喜欢」状态
            KugouApiService.isLoggedIn() && KugouRepository.favoriteHashes.value.contains(hash)
        }
    }

    /** 添加收藏：始终写入本机；已登录酷狗时尽力同步云端（失败不回滚本地）。 */
    suspend fun addFavorite(song: YosMediaItem): Result<Unit> {
        when (sourceOf(song)) {
            MusicSource.LOCAL -> {
                FavPlayListLibrary.addMusic(song)
                LocalFavoriteLibrary.addMusic(song)
                return Result.success(Unit)
            }

            MusicSource.KUGOU -> {
                val hash = kugouHash(song)
                    ?: return Result.failure(IllegalStateException("在线歌曲缺少 hash 标识"))
                LocalFavoriteLibrary.addMusic(song)
                if (KugouApiService.isLoggedIn()) {
                    runCatching {
                        val result = KugouRepository.cloudAddFavorite(hash, song.title ?: "", song.artists ?: "")
                        if (result.isSuccess) {
                            KugouRepository.setFavoriteLocal(hash, true)
                            KugouSyncCoordinator.notifyFavoritesChanged()
                        }
                    }
                }
                return Result.success(Unit)
            }
        }
    }

    /** 移除收藏：始终移除本机记录；已登录酷狗时尽力同步云端。 */
    suspend fun removeFavorite(song: YosMediaItem): Result<Unit> {
        when (sourceOf(song)) {
            MusicSource.LOCAL -> {
                FavPlayListLibrary.removeMusic(song)
                LocalFavoriteLibrary.removeMusic(song)
                return Result.success(Unit)
            }

            MusicSource.KUGOU -> {
                val hash = kugouHash(song)
                    ?: return Result.failure(IllegalStateException("在线歌曲缺少 hash 标识"))
                LocalFavoriteLibrary.removeMusic(song)
                if (KugouApiService.isLoggedIn()) {
                    runCatching {
                        val result = KugouRepository.cloudRemoveFavorite(hash)
                        if (result.isSuccess) {
                            KugouRepository.setFavoriteLocal(hash, false)
                            KugouSyncCoordinator.notifyFavoritesChanged()
                        }
                    }
                }
                return Result.success(Unit)
            }
        }
    }
}
