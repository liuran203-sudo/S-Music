package com.smusic.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.smusic.app.ui.SMusicRoot
import com.smusic.app.ui.SMusicTheme
import com.smusic.app.ui.ThemeState
import com.smusic.app.ui.palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLog.log("ui", "MainActivity.onCreate")
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        if (!AppGraph.ready) {
            showInitError()
            return
        }
        // 组合外先同步一次皮肤与材质开关，避免首帧读取到默认值后再切换导致闪动
        ThemeState.style = viewModel.uiStyle.value
        ThemeState.liquidGlass = viewModel.liquidGlass.value
        ThemeState.capsuleDock = viewModel.capsuleDock.value
        AppLog.log(
            "ui",
            "启动 ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) style=${ThemeState.style} " +
                "glass=${ThemeState.liquidGlass} capsule=${ThemeState.capsuleDock} " +
                "device=${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} sdk=${android.os.Build.VERSION.SDK_INT}"
        )
        setContent {
            val style by viewModel.uiStyle.collectAsStateWithLifecycle()
            val liquidGlass by viewModel.liquidGlass.collectAsStateWithLifecycle()
            val capsuleDock by viewModel.capsuleDock.collectAsStateWithLifecycle()
            SMusicTheme(style, liquidGlass, capsuleDock) {
                SMusicRoot(viewModel)
            }
            val view = LocalView.current
            val light = style.palette.isLight
            SideEffect {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = light
                controller.isAppearanceLightNavigationBars = light
            }
        }
        // debug 版本：如果上次发生了崩溃，启动后自动弹出分享面板导出日志
        if (BuildConfig.DEBUG) {
            lifecycleScope.launch {
                delay(900L)
                runCatching { CrashLogger.autoExportPending(this@MainActivity) }
            }
        }
    }

    private fun showInitError() {
        setContent {
            var error by remember { mutableStateOf(AppGraph.initError) }
            Box(
                modifier = Modifier.fillMaxSize().background(ComposeColor(0xFF0B0C0F)).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("S-Music 启动异常", color = ComposeColor.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "初始化时遇到问题，日志已保存。可以重试，或导出日志排查原因。",
                        color = ComposeColor(0xFFB9C0D4),
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        (error?.message ?: "未知错误").take(300),
                        color = ComposeColor(0xFFFF8A8A),
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(20.dp))
                    ErrorAction("重试启动") {
                        runCatching { AppGraph.init(applicationContext) }
                        if (AppGraph.ready) recreate() else error = AppGraph.initError
                    }
                    Spacer(Modifier.height(10.dp))
                    ErrorAction("导出日志") {
                        val reports = CrashLogger.listReports()
                        val latest = reports.firstOrNull()?.file
                        if (latest != null) CrashLogger.shareReport(this@MainActivity, latest) else {
                            val appLog = CrashLogger.internalDir()?.let { java.io.File(it, "app.log") }
                            if (appLog != null && appLog.exists()) CrashLogger.shareReport(this@MainActivity, appLog)
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun ErrorAction(text: String, onClick: () -> Unit) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ComposeColor(0xFF5E9BFF))
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text, color = ComposeColor.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
    }
}
