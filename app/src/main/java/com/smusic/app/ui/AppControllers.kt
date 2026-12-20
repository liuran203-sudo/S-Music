package com.smusic.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.smusic.app.AppViewModel
import com.smusic.app.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 本地音乐页的共享状态与逻辑（权限申请 + MediaStore 扫描 + 搜索过滤）。 */
@Stable
class LocalState {
    var granted by mutableStateOf(false)
    var songs by mutableStateOf<List<Song>>(emptyList())
    var loading by mutableStateOf(false)
    var scanned by mutableStateOf(false)
    var query by mutableStateOf("")
    var reloadKey by mutableIntStateOf(0)
    var permission: String = Manifest.permission.READ_MEDIA_AUDIO

    /** 由 Composable 注入的权限请求回调。 */
    var requestPermission: () -> Unit = {}

    val filtered: List<Song>
        get() {
            val q = query.trim()
            return if (q.isEmpty()) songs else songs.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.singer.contains(q, ignoreCase = true) ||
                    it.albumName.contains(q, ignoreCase = true)
            }
        }
}

@Composable
fun rememberLocalState(): LocalState {
    val context = LocalContext.current
    val state = remember { LocalState() }
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    state.permission = permission
    state.granted = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        state.granted = ok
        asked = true
    }
    state.requestPermission = { launcher.launch(permission) }
    LaunchedEffect(Unit) {
        if (!state.granted && !asked) {
            asked = true
            launcher.launch(permission)
        }
    }
    LaunchedEffect(state.granted, state.reloadKey) {
        if (!state.granted) return@LaunchedEffect
        state.loading = true
        val result = withContext(Dispatchers.IO) {
            runCatching { scanLocalSongs(context) }.getOrElse { emptyList() }
        }
        state.songs = result
        state.loading = false
        state.scanned = true
    }
    return state
}

/** 音源管理页的共享状态与逻辑（文件选择、链接 / 粘贴导入对话框、日志展开）。 */
@Stable
class SourceState {
    var showUrlDialog by mutableStateOf(false)
    var showPasteDialog by mutableStateOf(false)
    var showLogs by mutableStateOf(false)
    var urlText by mutableStateOf("")
    var pasteText by mutableStateOf("")
    var pickFile: () -> Unit = {}
}

@Composable
fun rememberSourceState(viewModel: AppViewModel): SourceState {
    val context = LocalContext.current
    val state = remember { SourceState() }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                viewModel.toast("读取文件失败，请确认选择的是 .js 脚本文件")
            } else {
                viewModel.importSourceText(text, "文件导入")
            }
        }
    }
    state.pickFile = { filePicker.launch(arrayOf("*/*")) }
    return state
}

/** 音源导入对话框（三套界面共用）。 */
@Composable
fun SourceDialogs(state: SourceState, viewModel: AppViewModel) {
    if (state.showUrlDialog) {
        AlertDialog(
            onDismissRequest = { state.showUrlDialog = false },
            containerColor = Surface1,
            shape = RoundedCornerShape(22.dp),
            title = { Text("链接导入", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = state.urlText,
                    onValueChange = { state.urlText = it },
                    singleLine = true,
                    placeholder = { Text("https://…/source.js") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val url = state.urlText.trim()
                    state.showUrlDialog = false
                    if (url.isNotEmpty()) viewModel.importSourceUrl(url)
                }) { Text("导入", color = Coral) }
            },
            dismissButton = {
                TextButton(onClick = { state.showUrlDialog = false }) { Text("取消", color = TextSecondary) }
            }
        )
    }
    if (state.showPasteDialog) {
        AlertDialog(
            onDismissRequest = { state.showPasteDialog = false },
            containerColor = Surface1,
            shape = RoundedCornerShape(22.dp),
            title = { Text("粘贴音源代码", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = state.pasteText,
                    onValueChange = { state.pasteText = it },
                    placeholder = { Text("在此粘贴落雪音乐（LX Music）自定义音源脚本") },
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = TextPrimary),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val code = state.pasteText.trim()
                    state.showPasteDialog = false
                    if (code.isNotEmpty()) viewModel.importSourceText(code, "粘贴导入")
                }) { Text("导入", color = Coral) }
            },
            dismissButton = {
                TextButton(onClick = { state.showPasteDialog = false }) { Text("取消", color = TextSecondary) }
            }
        )
    }
}

/** 诊断日志区域的共享状态。 */
@Stable
class DiagState {
    var refresh by mutableIntStateOf(0)
    var showRunLog by mutableStateOf(false)
}

/** 简易设置项配色。 */
data class RowColors(
    val fg: Color,
    val fg2: Color,
    val fg3: Color,
    val accent: Color,
    val danger: Color
)

@Composable
fun rowColors(): RowColors = RowColors(
    fg = TextPrimary,
    fg2 = TextSecondary,
    fg3 = TextMuted,
    accent = Coral,
    danger = Danger
)
