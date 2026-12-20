package yos.music.player.ui.pages.library.playlists

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import yos.music.player.R
import yos.music.player.code.MediaController
import yos.music.player.data.libraries.FavPlayListLibrary
import yos.music.player.data.libraries.LocalFavoriteLibrary
import yos.music.player.data.libraries.YosMediaItem
import yos.music.player.data.repositories.FavoriteRepository
import yos.music.player.ui.navigation.PageScrimTransition
import yos.music.player.ui.pages.library.MusicList
import yos.music.player.ui.pages.library.albums.NormalButton
import yos.music.player.ui.theme.withNight
import yos.music.player.ui.widgets.basic.Title
import yos.music.player.ui.widgets.basic.YosWrapper

/**
 * 底栏「喜爱」Tab 根页：展示 **S-Music 应用内置收藏**（本地持久化，不依赖酷狗登录）。
 *
 * 收藏数据来自 [LocalFavoriteLibrary]（并兼容旧版本地收藏 [FavPlayListLibrary]），
 * 在线与本地歌曲统一展示、统一播放；取消收藏通过左滑或歌曲菜单完成。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun FavoriteSongsPage(
    navController: NavController,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    // 本 Tab 条目在返回栈里的 id + 进出场进度：保持参数签名与路由调用兼容
    entryId: String = "",
    scrimTransition: PageScrimTransition? = null
) {
    val localItems = LocalFavoriteLibrary.items
    val legacyItems = FavPlayListLibrary.favPlayList
    val songs: List<YosMediaItem> = remember(localItems, legacyItems) {
        val seen = HashSet<String>()
        (localItems + legacyItems).filter { song ->
            val key = LocalFavoriteLibrary.keyOf(song) ?: return@filter false
            seen.add(key)
        }
    }
    val pageTitle = stringResource(id = R.string.page_favorites_title)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    YosWrapper {
        Title(
            title = pageTitle,
            onBack = null,
            listState = listState,
        ) {
            if (songs.isEmpty()) {
                item("empty_favorites") {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 24.dp),
                    ) {
                        Text(
                            text = stringResource(id = R.string.favorites_not_found),
                            fontSize = 16.sp,
                            color = Color.Gray,
                        )
                    }
                }
            } else {
                item("favorites_actions") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .padding(top = 12.dp, bottom = 15.dp)
                    ) {
                        NormalButton(
                            icon = painterResource(id = R.drawable.button_icon_play),
                            label = stringResource(id = R.string.normal_button_play),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (songs.isEmpty()) return@NormalButton
                            MediaController.mediaControl?.shuffleModeEnabled = false
                            scope.launch(Dispatchers.IO) {
                                MediaController.prepare(
                                    songs.first(),
                                    songs,
                                    queueTitle = pageTitle,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(15.dp))
                        NormalButton(
                            icon = painterResource(id = R.drawable.button_icon_shuffle),
                            label = stringResource(id = R.string.normal_button_shuffle),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (songs.isEmpty()) return@NormalButton
                            MediaController.mediaControl?.shuffleModeEnabled = true
                            scope.launch(Dispatchers.IO) {
                                MediaController.prepare(
                                    songs.random(),
                                    songs,
                                    queueTitle = pageTitle,
                                )
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = songs,
                    key = { _, music -> LocalFavoriteLibrary.keyOf(music) ?: music.hashCode() },
                    contentType = { _, _ -> "favorite_song_item" }
                ) { index, music ->
                    MusicList(
                        music = music,
                        enableSwipeRight = true,
                        enableSwipeLeft = true,
                        swipeUnfavoriteRemove = true,
                        onSwipeRemove = {
                            scope.launch { FavoriteRepository.removeFavorite(music) }
                        },
                        showFavoriteStar = false,
                    ) {
                        scope.launch(Dispatchers.IO) {
                            MediaController.prepare(
                                music,
                                songs,
                                queueTitle = pageTitle,
                            )
                        }
                    }

                    if (index < songs.size - 1) {
                        Spacer(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 88.dp, end = 16.dp)
                                .height(0.5.dp)
                                .background((Color.Black withNight Color.White).copy(alpha = 0.15f))
                        )
                    }
                }
            }
        }
    }
}
