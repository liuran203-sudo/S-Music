package com.smusic.app

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * S-Music 运行日志（普通日志，不只是崩溃日志）：
 * 内存环形缓冲 + 追加写入应用私有目录 diagnostics/app.log。
 * 由 YosBasicApplication 在启动时 init，并接入 YosDiagnostics 的日志通道。
 */
object AppLog {
    private const val MAX_LINES = 1200
    private const val MAX_FILE_BYTES = 1024 * 1024L
    private const val TAG = "SMusic"
    private val buffer = ArrayDeque<String>()
    private val lock = Any()

    @Volatile
    private var logFile: File? = null

    fun init(context: Context) {
        runCatching {
            val dir = File(context.filesDir, "diagnostics").apply { mkdirs() }
            val f = File(dir, "app.log")
            if (f.exists() && f.length() > MAX_FILE_BYTES) {
                val tail = f.readLines().takeLast(1500)
                f.writeText(tail.joinToString("\n") + "\n")
            }
            logFile = f
            val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
            f.appendText("\n===== S-Music 运行日志会话开始 $ts =====\n")
        }
    }

    fun log(tag: String, message: String) {
        val ts = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val thread = if (yos.music.player.BuildConfig.DEBUG) " ${Thread.currentThread().name}" else ""
        val line = "$ts$thread [$tag] ${message.replace("\n", " ⏎ ").take(1500)}"
        synchronized(lock) {
            buffer.addLast(line)
            while (buffer.size > MAX_LINES) buffer.removeFirst()
            runCatching { logFile?.appendText(line + "\n") }
        }
        runCatching { Log.println(Log.DEBUG, "$TAG-$tag", message.take(1500)) }
    }

    fun dump(): String = synchronized(lock) { buffer.joinToString("\n") }

    fun tailFile(maxLines: Int = 200): String = runCatching {
        logFile?.readLines()?.takeLast(maxLines)?.joinToString("\n").orEmpty()
    }.getOrDefault("")

    fun file(): File? = logFile?.takeIf { it.exists() }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            runCatching { logFile?.writeText("") }
        }
    }
}
