package com.smusic.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smusic.app.AppViewModel
import com.smusic.app.data.EngineState
import com.smusic.app.data.Song
import com.smusic.app.data.UiStyle

/**
 * 应用根：按当前界面风格分发到三套彼此独立的界面实现——
 * - [UiStyle.MATERIAL] → [MaterialApp]（Material 3 极简界面）
 * - [UiStyle.MIUIX]    → [MiuixApp]（全部由真实 Miuix 组件搭建的 HyperOS 界面）
 * - [UiStyle.COUI]     → [CouiApp]（全部由真实 COUI 组件搭建的 ColorOS 界面）
 *
 * 播放页、歌词加载、通知权限与全局提示为三套界面共享的外层。
 */
@Composable
fun SMusicRoot(viewModel: AppViewModel) {
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    var askedNotification by rememberSaveable { mutableStateOf(false) }
    var playlistSong by remember { mutableStateOf<Song?>(null) }

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val lyricState by viewModel.lyricState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val engineState by viewModel.engineState.collectAsStateWithLifecycle()

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(playerState.currentSong?.id) {
        viewModel.loadLyric(playerState.currentSong)
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(playerState.currentSong != null) {
        if (playerState.currentSong != null && !askedNotification && Build.VERSION.SDK_INT >= 33) {
            askedNotification = true
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = showPlayer) { showPlayer = false }

    val startPlay: (List<Song>, Int) -> Unit = { songs, index ->
        viewModel.playQueue(songs, index)
        showPlayer = true
    }
    val openPlayer: () -> Unit = { showPlayer = true }

    Box(Modifier.fillMaxSize()) {
        when (CurrentStyle) {
            UiStyle.MIUIX -> MiuixApp(viewModel = viewModel, onPlay = startPlay, onOpenPlayer = openPlayer)
            UiStyle.COUI -> CouiApp(viewModel = viewModel, onPlay = startPlay, onOpenPlayer = openPlayer)
            else -> MaterialApp(viewModel = viewModel, onPlay = startPlay, onOpenPlayer = openPlayer)
        }

        AnimatedVisibility(
            visible = showPlayer && playerState.currentSong != null,
            enter = slideInVertically(animationSpec = tween(320)) { it } + fadeIn(tween(220)),
            exit = slideOutVertically(animationSpec = tween(260)) { it } + fadeOut(tween(180))
        ) {
            PlayerScreen(
                viewModel = viewModel,
                state = playerState,
                lyricState = lyricState,
                playlists = playlists,
                favorites = favorites,
                engineName = (engineState as? EngineState.Ready)?.name,
                onBack = { showPlayer = false },
                onAddToPlaylist = { playlistSong = it }
            )
        }

        playlistSong?.let { song ->
            AddToPlaylistSheet(
                song = song,
                playlists = playlists,
                onDismiss = { playlistSong = null },
                onAdd = { playlist ->
                    viewModel.addToPlaylist(playlist.id, song)
                    playlistSong = null
                },
                onCreateAndAdd = { name ->
                    viewModel.createPlaylistAndAdd(name, song)
                    playlistSong = null
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = if (showPlayer) 24.dp else 96.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(16.dp),
                containerColor = if (IsLightTheme) Color(0xFF1E2128) else Surface3,
                contentColor = Color.White,
                actionColor = Coral
            )
        }
    }
}
