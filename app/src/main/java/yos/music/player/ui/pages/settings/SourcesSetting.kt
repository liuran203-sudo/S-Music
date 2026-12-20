package yos.music.player.ui.pages.settings

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.smusic.app.LxBridge
import com.smusic.app.data.EngineState
import com.smusic.app.data.Platform
import com.smusic.app.data.UserSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import yos.music.player.R
import yos.music.player.ui.navigation.popBackStackSafely
import yos.music.player.ui.widgets.basic.RoundColumn
import yos.music.player.ui.widgets.basic.SonifyDialog
import yos.music.player.ui.widgets.basic.SonifyDialogTextField
import yos.music.player.ui.widgets.basic.Title

/**
 * S-Music 音源管理：管理 LX（落雪）自定义音源与内置多音源（fish_music / 轻量音源）。
 * 支持链接导入、粘贴脚本导入、本地文件导入、启用切换、删除、查看音源运行日志。
 */
@Composable
fun SourcesSetting(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { LxBridge.repo() }
    val sources by (repo?.sources?.collectAsState() ?: remember { mutableStateOf(emptyList<UserSource>()) })
    val activeId by (repo?.activeSourceId?.collectAsState() ?: remember { mutableStateOf<String?>(null) })
    val engineState by (repo?.engineState?.collectAsState() ?: remember { mutableStateOf<EngineState>(EngineState.Idle) })
    val logs by (repo?.sourceLogs?.collectAsState() ?: remember { mutableStateOf(emptyList<String>()) })

    var showUrlDialog by remember { mutableStateOf(false) }
    var showScriptDialog by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    // 本地选择 .js 音源文件导入（SAF，无需存储权限）
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null || repo == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            val label = withContext(Dispatchers.IO) { queryDisplayName(context, uri) } ?: "本地导入"
            val script = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            val result = if (script.isNullOrBlank()) {
                Result.failure(IllegalStateException(context.getString(R.string.smusic_sources_import_failed, "文件为空或无法读取")))
            } else {
                withContext(Dispatchers.IO) { repo.importSource(script, label = label) }
            }
            busy = false
            Toast.makeText(
                context,
                result.fold(
                    onSuccess = { context.getString(R.string.smusic_sources_imported, it.name) },
                    onFailure = { context.getString(R.string.smusic_sources_import_failed, it.message ?: "") }
                ),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    SettingBackground {
        Title(
            title = stringResource(id = R.string.smusic_sources_title),
            onBack = { navController.popBackStackSafely() },
            titleHorizontalPadding = 34.5.dp,
            content = {
                item("sources_state") {
                    Column(Modifier.fillMaxWidth()) {
                        GroupSpacer()
                        ListHeader(stringResource(id = R.string.smusic_sources_title))
                        RoundColumn {
                            val stateText = when (val s = engineState) {
                                is EngineState.Ready -> context.getString(R.string.smusic_sources_state_ready, s.name)
                                is EngineState.Loading -> context.getString(R.string.smusic_sources_state_loading, s.name)
                                is EngineState.Error -> context.getString(R.string.smusic_sources_state_error, s.name, s.message)
                                else -> context.getString(R.string.smusic_sources_state_idle)
                            }
                            Text(
                                text = stateText,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.7f),
                            )
                            Divider()
                            LabelItem(
                                title = stringResource(id = R.string.smusic_sources_import_url),
                                desc = stringResource(id = R.string.smusic_sources_import_url_desc),
                            ) {
                                inputText = ""
                                showUrlDialog = true
                            }
                            Divider()
                            LabelItem(
                                title = stringResource(id = R.string.smusic_sources_import_script),
                                desc = stringResource(id = R.string.smusic_sources_import_script_desc),
                            ) {
                                inputText = ""
                                showScriptDialog = true
                            }
                            Divider()
                            LabelItem(
                                title = stringResource(id = R.string.smusic_sources_import_file),
                                desc = stringResource(id = R.string.smusic_sources_import_file_desc),
                            ) {
                                if (repo == null) return@LabelItem
                                runCatching {
                                    filePicker.launch(arrayOf(
                                        "text/javascript",
                                        "application/javascript",
                                        "application/x-javascript",
                                        "text/plain",
                                        "application/octet-stream",
                                        "*/*"
                                    ))
                                }.onFailure { e ->
                                    Toast.makeText(
                                        context,
                                        context.getString(R.string.smusic_sources_import_failed, e.message ?: ""),
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            Divider()
                            LabelItem(
                                title = stringResource(id = R.string.smusic_sources_clear_cache),
                                desc = stringResource(id = R.string.smusic_sources_clear_cache_desc),
                            ) {
                                LxBridge.clearCache()
                                Toast.makeText(context, context.getString(R.string.smusic_sources_cleared), Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }

                item("sources_list") {
                    Column(Modifier.fillMaxWidth()) {
                        GroupSpacer()
                        ListHeader(stringResource(id = R.string.smusic_sources_list_title))
                        RoundColumn {
                            if (sources.isEmpty()) {
                                Text(
                                    text = stringResource(id = R.string.smusic_sources_empty),
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.6f),
                                )
                            }
                            sources.forEachIndexed { index, source ->
                                val active = source.id == activeId
                                val platforms = source.platformKeys().mapNotNull { Platform.of(it)?.shortLabel }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !busy) {
                                            if (repo == null) return@clickable
                                            busy = true
                                            scope.launch {
                                                val result = repo.activateSource(source.id)
                                                busy = false
                                                result.onSuccess {
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.smusic_sources_activated, source.name),
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }.onFailure { e ->
                                                    Toast.makeText(
                                                        context,
                                                        context.getString(R.string.smusic_sources_activate_failed, e.message ?: ""),
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }
                                        }
                                        .padding(horizontal = 18.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = source.name + if (active) "  ✓" else "",
                                            fontSize = 16.sp,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSecondary,
                                        )
                                        val meta = buildString {
                                            append("v").append(source.version.ifBlank { "-" })
                                            if (source.author.isNotBlank()) append(" · ").append(source.author)
                                            if (source.builtIn) append(" · ").append(context.getString(R.string.smusic_sources_builtin))
                                            if (platforms.isNotEmpty()) append(" · ").append(platforms.joinToString("/"))
                                        }
                                        Text(
                                            text = meta,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.55f),
                                            maxLines = 1,
                                        )
                                    }
                                    if (!source.builtIn) {
                                        Text(
                                            text = stringResource(id = R.string.smusic_sources_delete),
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier
                                                .clickable {
                                                    repo?.deleteSource(source.id)
                                                }
                                                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
                                        )
                                    }
                                }
                                if (index < sources.lastIndex) Divider()
                            }
                        }
                    }
                }

                item("sources_logs") {
                    Column(Modifier.fillMaxWidth()) {
                        GroupSpacer()
                        ListHeader(stringResource(id = R.string.smusic_sources_log_title))
                        RoundColumn {
                            val recent = logs.takeLast(12)
                            if (recent.isEmpty()) {
                                Text(
                                    text = stringResource(id = R.string.smusic_sources_log_empty),
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.55f),
                                )
                            } else {
                                Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                                    recent.forEach { line ->
                                        Text(
                                            text = line,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                            color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.7f),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        )
    }

    if (showUrlDialog) {
        SonifyDialog(
            onDismissRequest = { showUrlDialog = false },
            title = stringResource(id = R.string.smusic_sources_import_url),
            content = {
                SonifyDialogTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = "https://example.com/source.js",
                    modifier = Modifier.fillMaxWidth()
                )
            },
            positiveContent = stringResource(id = R.string.common_ok),
            onPositive = {
                val url = inputText.trim()
                if (url.isBlank() || repo == null) return@SonifyDialog
                showUrlDialog = false
                busy = true
                scope.launch {
                    val result = repo.importSourceFromUrl(url)
                    busy = false
                    Toast.makeText(
                        context,
                        result.fold(
                            onSuccess = { context.getString(R.string.smusic_sources_imported, it.name) },
                            onFailure = { context.getString(R.string.smusic_sources_import_failed, it.message ?: "") }
                        ),
                        Toast.LENGTH_LONG
                    ).show()
                }
            },
            negativeContent = stringResource(id = R.string.common_cancel),
            onNegative = { showUrlDialog = false },
            positiveEnabled = inputText.isNotBlank(),
            closeOnPositive = false
        )
    }

    if (showScriptDialog) {
        SonifyDialog(
            onDismissRequest = { showScriptDialog = false },
            title = stringResource(id = R.string.smusic_sources_import_script),
            content = {
                SonifyDialogTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = "globalThis.lx ...",
                    modifier = Modifier.fillMaxWidth()
                )
            },
            positiveContent = stringResource(id = R.string.common_ok),
            onPositive = {
                val script = inputText.trim()
                if (script.isBlank() || repo == null) return@SonifyDialog
                showScriptDialog = false
                busy = true
                scope.launch {
                    val result = repo.importSource(script, label = "粘贴导入")
                    busy = false
                    Toast.makeText(
                        context,
                        result.fold(
                            onSuccess = { context.getString(R.string.smusic_sources_imported, it.name) },
                            onFailure = { context.getString(R.string.smusic_sources_import_failed, it.message ?: "") }
                        ),
                        Toast.LENGTH_LONG
                    ).show()
                }
            },
            negativeContent = stringResource(id = R.string.common_cancel),
            onNegative = { showScriptDialog = false },
            positiveEnabled = inputText.isNotBlank(),
            closeOnPositive = false
        )
    }
}

/** 读取 SAF 文件的显示文件名（失败时返回 null）。 */
private fun queryDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
        } else null
    }
}.getOrNull()
