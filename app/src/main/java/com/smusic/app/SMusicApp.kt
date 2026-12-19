package com.smusic.app

import android.app.Application
import android.content.Context
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.smusic.app.data.MusicRepository
import com.smusic.app.player.PlayerManager

@OptIn(UnstableApi::class)
object AppGraph {
    lateinit var repository: MusicRepository
        private set

    @Volatile
    var initError: Throwable? = null
        private set

    val ready: Boolean get() = ::repository.isInitialized

    @Synchronized
    fun init(context: Context) {
        if (::repository.isInitialized) return
        val appContext = context.applicationContext
        try {
            repository = MusicRepository(appContext)
            PlayerManager.init(appContext, repository)
            initError = null
            AppLog.log("app", "AppGraph 初始化完成")
        } catch (t: Throwable) {
            initError = t
            AppLog.log("app", "AppGraph 初始化失败: ${t.stackTraceToString()}")
            CrashLogger.saveNonFatal("appgraph", t)
            throw t
        }
    }
}

class SMusicApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // 最先安装崩溃记录器：之后任何初始化异常都能留下报告
        CrashLogger.install(this)
        AppLog.log(
            "app",
            "Application onCreate · v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · " +
                "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
        )
        try {
            AppGraph.init(this)
        } catch (t: Throwable) {
            // 初始化失败不直接闪退：MainActivity 会显示可重试的错误页
            AppLog.log("app", "初始化异常已拦截: ${t.message}")
        }
    }
}
