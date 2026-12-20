package com.smusic.app

import android.app.Activity
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 轻量级运行日志：内存环形缓冲 + 追加写入应用私有目录 app.log。
 * 崩溃时由 CrashLogger 一并写入报告，native 崩溃也能在下次启动看到崩溃前最后一段日志。
 */
object AppLog {
    private const val MAX_LINES = 800
    private const val MAX_FILE_BYTES = 512 * 1024L
    private val buffer = ArrayDeque<String>()
    private val lock = Any()

    @Volatile
    private var logFile: File? = null

    fun init(context: Context) {
        runCatching {
            val dir = File(context.filesDir, "diagnostics").apply { mkdirs() }
            val f = File(dir, "app.log")
            if (f.exists() && f.length() > MAX_FILE_BYTES) {
                val tail = f.readLines().takeLast(1200)
                f.writeText(tail.joinToString("\n") + "\n")
            }
            logFile = f
            // 会话分隔线：方便在导出日志里区分每次启动
            val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
            f.appendText("\n===== S-Music 运行日志会话开始 $ts =====\n")
        }
    }

    fun log(tag: String, message: String) {
        val ts = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US).format(Date())
        val thread = if (BuildConfig.DEBUG) " ${Thread.currentThread().name}" else ""
        val line = "$ts$thread [$tag] ${message.replace("\n", " ⏎ ").take(1200)}"
        synchronized(lock) {
            buffer.addLast(line)
            while (buffer.size > MAX_LINES) buffer.removeFirst()
            runCatching { logFile?.appendText(line + "\n") }
        }
        runCatching { android.util.Log.println(android.util.Log.DEBUG, "SMusic-$tag", message.take(1200)) }
    }

    fun dump(): String = synchronized(lock) { buffer.joinToString("\n") }

    fun tailFile(maxLines: Int = 160): String = runCatching {
        logFile?.readLines()?.takeLast(maxLines)?.joinToString("\n").orEmpty()
    }.getOrDefault("")

    fun file(): File? = logFile?.takeIf { it.exists() }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            runCatching { logFile?.writeText("") }
        }
    }

    /** 导出完整运行日志（普通日志，不只是崩溃日志）：分享面板 + 复制到外部私有目录便于 adb pull。 */
    fun share(context: Context, chooserTitle: String = "导出运行日志"): Boolean {
        val f = logFile?.takeIf { it.exists() } ?: return false
        return runCatching {
            runCatching {
                CrashLogger.externalDir(context)?.let { dir ->
                    File(dir, "app.log").writeText(f.readText())
                }
            }
            val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
            val text = f.readText().takeLast(12000)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "S-Music 运行日志 · ${BuildConfig.VERSION_NAME}")
                putExtra(Intent.EXTRA_TEXT, text)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}

data class CrashReport(
    val file: File,
    val kind: String,
    val time: Long,
    val size: Long,
    val exported: Boolean
) {
    val title: String
        get() = when {
            file.name.startsWith("crash-") -> "Java 崩溃"
            file.name.contains("REASON_CRASH_NATIVE") -> "Native 崩溃（SIGSEGV 等）"
            file.name.contains("REASON_ANR") -> "无响应（ANR）"
            file.name.contains("REASON_SIGNALED") -> "进程被信号终止"
            file.name.startsWith("exit-") -> "系统记录的异常退出"
            else -> "诊断报告"
        }

    val timeText: String
        get() = SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(Date(time))
}

/**
 * 崩溃与异常退出记录：
 * 1. Thread.setDefaultUncaughtExceptionHandler 捕获 Java 崩溃，立即写入文件；
 * 2. 下次启动读取 ActivityManager 的历史进程退出原因（含 Native 崩溃 / ANR / 信号终止）与系统堆栈；
 * 3. debug 版本在崩溃后的下一次启动自动弹出系统分享面板导出最新报告，也可在设置 → 诊断日志里手动导出。
 */
object CrashLogger {
    private const val PREFS = "smusic_diagnostics"
    private const val KEY_LAST_EXIT = "last_exit_ts"
    private const val KEY_EXPORTED = "exported_files"
    private const val KEY_AUTO_EXPORT_DONE = "auto_export_done"

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var installed = false

    private fun ctx(): Context? = appContext

    fun install(context: Context) {
        if (installed) return
        installed = true
        appContext = context.applicationContext
        AppLog.init(context.applicationContext)

        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { writeJavaCrash(thread, throwable) }
            if (previous != null) {
                previous.uncaughtException(thread, throwable)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
        runCatching { collectExitReasons() }
    }

    // ── 目录与文件 ────────────────────────────────────────

    private fun internalDir(context: Context): File =
        File(context.filesDir, "diagnostics").apply { mkdirs() }

    fun internalDir(): File? = ctx()?.let { internalDir(it) }

    fun externalDir(context: Context): File? = runCatching {
        (context.getExternalFilesDir("diagnostics") ?: File(context.filesDir, "diagnostics")).apply { mkdirs() }
    }.getOrNull()

    private fun writeReport(context: Context, name: String, content: String) {
        runCatching { File(internalDir(context), name).writeText(content) }
        runCatching { externalDir(context)?.let { File(it, name).writeText(content) } }
    }

    fun saveNonFatal(tag: String, throwable: Throwable) {
        val c = ctx() ?: return
        runCatching {
            val name = "crash-${stamp()}-nonfatal-$tag.log"
            val report = buildString {
                appendLine("===== S-Music 异常记录（未导致闪退）=====")
                appendLine("时间: ${nowText()}")
                appendLine("标签: $tag")
                appendLine(deviceInfo(c))
                appendLine("===== 异常 =====")
                appendLine(throwable.stackTraceToString())
                appendLine("===== 最近运行日志 =====")
                appendLine(AppLog.dump())
            }
            writeReport(c, name, report)
            AppLog.log("crash", "保存异常记录 $name: ${throwable.javaClass.simpleName}: ${throwable.message}")
        }
    }

    private fun writeJavaCrash(thread: Thread, throwable: Throwable) {
        val c = ctx() ?: return
        runCatching {
            val report = buildString {
                appendLine("===== S-Music 崩溃报告 =====")
                appendLine("时间: ${nowText()}")
                appendLine("版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})${if (BuildConfig.DEBUG) " [debug]" else ""}")
                appendLine(deviceInfo(c))
                appendLine("进程: ${c.packageName} (pid ${android.os.Process.myPid()})")
                appendLine("线程: ${thread.name} (id ${thread.id})")
                appendLine("===== 异常 =====")
                appendLine(throwable.stackTraceToString())
                appendLine("===== 最近运行日志 =====")
                appendLine(AppLog.dump().ifBlank { "(无)" })
            }
            writeReport(c, "crash-${stamp()}.log", report)
            AppLog.log("crash", "已保存 Java 崩溃报告: ${throwable.javaClass.name}: ${throwable.message}")
        }
    }

    // ── 系统历史退出原因（Native 崩溃 / ANR）────────────────

    private fun collectExitReasons() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val c = ctx() ?: return
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
        val prefs = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastSeen = prefs.getLong(KEY_LAST_EXIT, 0L)
        val reasons = runCatching { am.getHistoricalProcessExitReasons(c.packageName, 0, 12) }.getOrNull().orEmpty()
        var newest = lastSeen
        for (info in reasons.sortedBy { it.timestamp }) {
            if (info.timestamp <= lastSeen) continue
            if (info.timestamp > newest) newest = info.timestamp
            if (!isAbnormalExit(info.reason)) continue
            runCatching {
                val reason = reasonName(info.reason)
                val trace = runCatching {
                    info.traceInputStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(96 * 1024) }
                }.getOrNull().orEmpty()
                val report = buildString {
                    appendLine("===== S-Music 进程异常退出记录（系统）=====")
                    appendLine("时间: ${timeText(info.timestamp)}")
                    appendLine("版本: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})${if (BuildConfig.DEBUG) " [debug]" else ""}")
                    appendLine(deviceInfo(c))
                    appendLine("进程: ${c.packageName} (pid ${info.pid})")
                    appendLine("原因: $reason (${info.reason}) ${info.description.orEmpty()}")
                    appendLine("状态: status=${info.status} importance=${info.importance} rss=${info.rss} pss=${info.pss}")
                    appendLine("===== 系统记录的堆栈 =====")
                    appendLine(trace.ifBlank { "(系统未提供堆栈，可能是 Native 崩溃或进程被直接终止)" })
                    appendLine("===== 崩溃前的应用日志 =====")
                    appendLine(AppLog.tailFile(200).ifBlank { "(无)" })
                }
                writeReport(c, "exit-${info.timestamp}-$reason.log", report)
            }
        }
        if (newest != lastSeen) {
            prefs.edit().putLong(KEY_LAST_EXIT, newest).apply()
        }
    }

    private fun isAbnormalExit(reason: Int): Boolean = when (reason) {
        ApplicationExitInfo.REASON_CRASH,
        ApplicationExitInfo.REASON_CRASH_NATIVE,
        ApplicationExitInfo.REASON_ANR,
        ApplicationExitInfo.REASON_SIGNALED,
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE,
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> true
        else -> false
    }

    private fun reasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_EXIT_SELF -> "REASON_EXIT_SELF"
        ApplicationExitInfo.REASON_SIGNALED -> "REASON_SIGNALED"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "REASON_LOW_MEMORY"
        ApplicationExitInfo.REASON_CRASH -> "REASON_CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "REASON_CRASH_NATIVE"
        ApplicationExitInfo.REASON_ANR -> "REASON_ANR"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "REASON_INITIALIZATION_FAILURE"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "REASON_PERMISSION_CHANGE"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "REASON_EXCESSIVE_RESOURCE_USAGE"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "REASON_USER_REQUESTED"
        ApplicationExitInfo.REASON_USER_STOPPED -> "REASON_USER_STOPPED"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "REASON_DEPENDENCY_DIED"
        ApplicationExitInfo.REASON_OTHER -> "REASON_OTHER"
        else -> "REASON_$reason"
    }

    // ── 报告列表 / 导出 ───────────────────────────────────

    fun listReports(): List<CrashReport> {
        val c = ctx() ?: return emptyList()
        val exported = exportedNames(c)
        return runCatching {
            internalDir(c).listFiles()
                ?.filter { it.isFile && (it.name.startsWith("crash-") || it.name.startsWith("exit-")) && it.name.endsWith(".log") }
                ?.sortedByDescending { it.lastModified() }
                ?.map { f ->
                    val kind = if (f.name.startsWith("crash-")) "crash" else "exit"
                    CrashReport(f, kind, f.lastModified(), f.length(), f.name in exported)
                }
                .orEmpty()
        }.getOrDefault(emptyList())
    }

    fun reportCount(): Int = listReports().size

    fun readReport(file: File): String = runCatching { file.readText() }.getOrDefault("读取日志失败")

    fun shareReport(context: Context, file: File, chooserTitle: String = "导出崩溃日志") {
        runCatching {
            if (!file.exists()) return
            // 同时复制到外部私有目录，便于 adb pull 或文件管理器直接取用
            runCatching { externalDir(context)?.let { dir -> File(dir, file.name).writeText(file.readText()) } }
            markExported(context, file.name)
            val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".files", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "S-Music 诊断日志 · ${file.name}")
                putExtra(Intent.EXTRA_TEXT, file.readText().take(8000))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure { AppLog.log("crash", "导出日志失败: ${it.message}") }
    }

    /** debug 版本：崩溃后的下一次启动自动导出最新一份尚未导出的崩溃报告。 */
    fun autoExportPending(context: Context): Boolean {
        if (!BuildConfig.DEBUG) return false
        val c = ctx() ?: return false
        val pending = runCatching {
            listReports().firstOrNull { !it.exported && it.kind == "crash" }
                ?: listReports().firstOrNull { !it.exported && it.file.name.contains("REASON_CRASH") }
        }.getOrNull() ?: return false
        runCatching { shareReport(context, pending.file, "S-Music 检测到上次崩溃，导出日志") }
        return true
    }

    fun deleteReport(context: Context, file: File) {
        runCatching { file.delete() }
        runCatching { externalDir(context)?.let { File(it, file.name).delete() } }
        unmarkExported(context, file.name)
    }

    fun clearReports(context: Context) {
        runCatching { internalDir(context).listFiles()?.forEach { f -> if (f.name != "app.log") f.delete() } }
        runCatching { externalDir(context)?.listFiles()?.forEach { it.delete() } }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_EXPORTED).apply()
    }

    private fun exportedNames(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_EXPORTED, emptySet())?.toSet() ?: emptySet()

    private fun markExported(context: Context, name: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val set = (prefs.getStringSet(KEY_EXPORTED, emptySet()) ?: emptySet()).toMutableSet()
        set.add(name)
        prefs.edit().putStringSet(KEY_EXPORTED, set).apply()
    }

    private fun unmarkExported(context: Context, name: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val set = (prefs.getStringSet(KEY_EXPORTED, emptySet()) ?: emptySet()).toMutableSet()
        set.remove(name)
        prefs.edit().putStringSet(KEY_EXPORTED, set).apply()
    }

    // ── 工具 ──────────────────────────────────────────────

    private fun deviceInfo(c: Context): String = buildString {
        appendLine("设备: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        appendLine("ABI: ${Build.SUPPORTED_ABIS.joinToString(", ")}")
        appendLine("应用包名: ${c.packageName}")
    }

    private fun stamp(): String = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())

    private fun nowText(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(Date())

    private fun timeText(ts: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(ts))
}
