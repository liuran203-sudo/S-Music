package com.smusic.app.source

import com.smusic.app.AppLog
import com.smusic.app.data.Net
import com.smusic.app.data.Quality
import com.smusic.app.data.Song
import com.smusic.app.data.SourceSupport
import com.smusic.app.data.toStringList
import com.whl.quickjs.android.QuickJSLoader
import com.whl.quickjs.wrapper.JSCallFunction
import com.whl.quickjs.wrapper.QuickJSContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import org.json.JSONTokener
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class ScriptMeta(
    val name: String,
    val description: String = "",
    val version: String = "",
    val author: String = "",
    val homepage: String = ""
)

data class EngineInitResult(
    val success: Boolean,
    val error: String? = null,
    val supported: Map<String, SourceSupport> = emptyMap()
)

fun parseScriptMeta(script: String): ScriptMeta {
    val header = script.take(3000)
    fun tag(name: String): String {
        val m = Regex("@$name\\s+([^\\r\\n]+)").find(header) ?: return ""
        return m.groupValues[1].replace("*/", "").trim().trimEnd('*').trim()
    }
    return ScriptMeta(
        name = tag("name").ifBlank { "未命名音源" },
        description = tag("description"),
        version = tag("version"),
        author = tag("author"),
        homepage = tag("homepage")
    )
}

/**
 * 落雪音乐（LX Music）自定义音源运行时。
 * 使用与 LX Music 移动版相同的 QuickJS + preload 机制，兼容 globalThis.lx 协议。
 * 所有 JS 操作都在单独的 JS 线程执行，HTTP 回调与定时器会切回 JS 线程。
 */
class LxSourceEngine(
    private val scriptId: String,
    private val meta: ScriptMeta,
    private val rawScript: String,
    private val preloadScript: String,
    private val client: OkHttpClient,
    private val onLog: (String) -> Unit
) {
    private val key: String = UUID.randomUUID().toString()
    private val jsExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "smusic-lx-js").apply { isDaemon = true } }
    private val timer = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "smusic-lx-timer").apply { isDaemon = true } }
    private val pendingRequests = ConcurrentHashMap<String, CompletableDeferred<JSONObject>>()
    private val pendingHttp = ConcurrentHashMap<String, Call>()
    private val initResult = CompletableDeferred<EngineInitResult>()
    private val requestCounter = AtomicLong(0L)

    @Volatile
    private var context: QuickJSContext? = null

    @Volatile
    private var destroyed = false

    @Volatile
    var supported: Map<String, SourceSupport> = emptyMap()
        private set

    fun start(): Deferred<EngineInitResult> {
        jsExecutor.execute { setupOnJsThread() }
        return initResult
    }

    private fun setupOnJsThread() {
        try {
            AppLog.log("lx", "初始化 QuickJS 运行时 · ${meta.name} v${meta.version}")
            if (loaderInitialized.compareAndSet(false, true)) {
                QuickJSLoader.init()
            }
            val ctx = QuickJSContext.create()
            context = ctx
            ctx.setConsole(object : QuickJSContext.Console {
                override fun log(info: String?) = onLog("log: ${info.orEmpty()}")
                override fun info(info: String?) = onLog("info: ${info.orEmpty()}")
                override fun warn(info: String?) = onLog("warn: ${info.orEmpty()}")
                override fun error(info: String?) = onLog("error: ${info.orEmpty()}")
            })
            val g = ctx.getGlobalObject()
            g.setProperty("__lx_native_call__", JSCallFunction { args ->
                val callKey = args.getOrNull(0)?.toString()
                if (callKey == key) {
                    handleNativeAction(
                        args.getOrNull(1)?.toString().orEmpty(),
                        args.getOrNull(2)?.toString().orEmpty()
                    )
                }
                null
            })
            g.setProperty("__lx_native_call__set_timeout", JSCallFunction { args ->
                val id = (args.getOrNull(0) as? Number)?.toLong() ?: 0L
                val delay = ((args.getOrNull(1) as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                if (!destroyed) {
                    try {
                        timer.schedule({
                            runOnJs { callJs("__set_timeout__", id) }
                        }, delay, TimeUnit.MILLISECONDS)
                    } catch (_: RejectedExecutionException) {
                    }
                }
                null
            })
            g.setProperty("__lx_native_call__utils_str2b64", JSCallFunction { args ->
                runCatching {
                    CryptoUtils.b64Encode((args.getOrNull(0) as? String).orEmpty().toByteArray(Charsets.UTF_8))
                }.getOrDefault("")
            })
            g.setProperty("__lx_native_call__utils_b642buf", JSCallFunction { args ->
                runCatching {
                    val bytes = CryptoUtils.b64Decode((args.getOrNull(0) as? String).orEmpty())
                    bytes.joinToString(prefix = "[", postfix = "]") { it.toInt().toString() }
                }.getOrDefault("[]")
            })
            g.setProperty("__lx_native_call__utils_str2md5", JSCallFunction { args ->
                runCatching {
                    val raw = (args.getOrNull(0) as? String).orEmpty()
                    val decoded = java.net.URLDecoder.decode(raw, "UTF-8")
                    CryptoUtils.md5Hex(decoded)
                }.getOrDefault("")
            })
            g.setProperty("__lx_native_call__utils_aes_encrypt", JSCallFunction { args ->
                runCatching {
                    CryptoUtils.aesEncrypt(
                        (args.getOrNull(0) as? String).orEmpty(),
                        (args.getOrNull(1) as? String).orEmpty(),
                        (args.getOrNull(2) as? String).orEmpty(),
                        (args.getOrNull(3) as? String).orEmpty()
                    )
                }.onFailure { onLog("AES 加密失败: ${it.message}") }.getOrDefault("")
            })
            g.setProperty("__lx_native_call__utils_rsa_encrypt", JSCallFunction { args ->
                runCatching {
                    CryptoUtils.rsaEncrypt(
                        (args.getOrNull(0) as? String).orEmpty(),
                        (args.getOrNull(1) as? String).orEmpty(),
                        (args.getOrNull(2) as? String).orEmpty()
                    )
                }.onFailure { onLog("RSA 加密失败: ${it.message}") }.getOrDefault("")
            })

            timer.schedule({
                if (!initResult.isCompleted) {
                    initResult.complete(EngineInitResult(false, "音源初始化超时（25 秒）"))
                }
            }, 25, TimeUnit.SECONDS)

            ctx.evaluate(preloadScript)
            val setup = g.getJSFunction("lx_setup") ?: throw IllegalStateException("LX 预加载脚本缺少 lx_setup")
            setup.call(key, scriptId, meta.name, meta.description, meta.version, meta.author, meta.homepage, rawScript)
            ctx.evaluate(rawScript)
        } catch (t: Throwable) {
            val msg = t.message?.take(400) ?: t.javaClass.simpleName
            AppLog.log("lx", "脚本初始化异常: ${t.stackTraceToString()}")
            onLog("脚本异常: $msg")
            initResult.complete(EngineInitResult(false, msg))
        }
    }

    private fun handleNativeAction(action: String, dataStr: String) {
        try {
            when (action) {
                "init" -> handleInit(dataStr)
                "request" -> handleHttpRequest(dataStr)
                "cancelRequest" -> {
                    val keyValue = JSONTokener(dataStr).nextValue().toString()
                    pendingHttp.remove(keyValue)?.let { call ->
                        runCatching { call.cancel() }
                        postScriptResponse(keyValue, "request canceled", null)
                    }
                }
                "response" -> handleScriptResponse(dataStr)
                "showUpdateAlert" -> {
                    val obj = JSONObject(dataStr)
                    val log = obj.optString("log", "")
                    if (log.isNotBlank()) onLog("音源公告: $log")
                }
                else -> onLog("未知脚本事件: $action")
            }
        } catch (t: Throwable) {
            onLog("处理 $action 事件失败: ${t.message}")
        }
    }

    private fun handleInit(dataStr: String) {
        val obj = JSONObject(dataStr)
        val status = obj.optBoolean("status", false)
        val info = obj.optJSONObject("info")
        if (!status || info == null) {
            val msg = obj.optString("errorMessage", "音源初始化失败").ifBlank { "音源初始化失败" }
            onLog("初始化失败：$msg")
            initResult.complete(EngineInitResult(false, msg))
            return
        }
        val map = linkedMapOf<String, SourceSupport>()
        val sourcesObj = info.optJSONObject("sources")
        if (sourcesObj != null) {
            val keys = sourcesObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = sourcesObj.optJSONObject(k) ?: continue
                if (o.optString("type", "music") != "music") continue
                map[k] = SourceSupport(
                    actions = o.optJSONArray("actions").toStringList().ifEmpty { listOf("musicUrl") },
                    qualitys = o.optJSONArray("qualitys").toStringList()
                )
            }
        }
        supported = map
        onLog("初始化成功：支持 " + map.entries.joinToString(" / ") { "${it.key}(${it.value.qualitys.joinToString(",")})" })
        initResult.complete(EngineInitResult(true, null, map))
    }

    private fun handleHttpRequest(dataStr: String) {
        val data = JSONObject(dataStr)
        val requestKey = data.optString("requestKey")
        try {
            handleHttpRequestInner(data, requestKey)
        } catch (t: Throwable) {
            // 任何构建请求时的异常都必须回传给脚本，否则脚本会一直等到超时
            onLog("脚本请求异常: ${t.message}")
            postScriptResponse(requestKey, t.message?.take(160) ?: "request error", null)
        }
    }

    private fun handleHttpRequestInner(data: JSONObject, requestKey: String) {
        val url = Net.normalizeUrl(data.optString("url"))
        if (url == null) {
            postScriptResponse(requestKey, "invalid url", null)
            return
        }
        val options = data.optJSONObject("options") ?: JSONObject()
        val method = options.optString("method", "GET").uppercase()
        val headers = options.optJSONObject("headers")
        val builder = Request.Builder().url(url)
        var hasContentType = false
        var hasUserAgent = false
        if (headers != null) {
            val names = headers.keys()
            while (names.hasNext()) {
                val name = names.next()
                val lower = name.lowercase()
                // OkHttp 不允许手动设置这些头，跳过以免抛异常导致请求失败
                if (lower == "content-length" || lower == "transfer-encoding" || lower == "connection" || lower == "host" || lower == "upgrade") continue
                val value = headers.opt(name)?.toString() ?: ""
                if (lower == "content-type") hasContentType = true
                if (lower == "user-agent") hasUserAgent = true
                runCatching { builder.header(name, value) }
            }
        }
        if (!hasUserAgent) builder.header("User-Agent", Net.UA)

        val form = options.optJSONObject("form")
        val bodyVal = options.opt("body")
        var requestBody: RequestBody? = null
        if (method == "POST" || method == "PUT" || method == "PATCH" || method == "DELETE") {
            requestBody = when {
                form != null -> {
                    if (!hasContentType) builder.header("Content-Type", "application/x-www-form-urlencoded")
                    val fb = FormBody.Builder()
                    val names = form.keys()
                    while (names.hasNext()) {
                        val name = names.next()
                        fb.add(name, form.opt(name)?.toString() ?: "")
                    }
                    fb.build()
                }
                bodyVal != null && bodyVal != JSONObject.NULL -> {
                    val bodyText = if (bodyVal is String) bodyVal else bodyVal.toString()
                    val media = if (hasContentType) null else "application/json; charset=utf-8".toMediaType()
                    if (!hasContentType) builder.header("Content-Type", "application/json; charset=utf-8")
                    bodyText.toRequestBody(media)
                }
                else -> ByteArray(0).toRequestBody(null)
            }
        }
        when (method) {
            "GET" -> builder.get()
            "HEAD" -> builder.head()
            else -> builder.method(method, requestBody ?: ByteArray(0).toRequestBody(null))
        }

        val call = client.newCall(builder.build())
        val timeoutMs = options.optLong("timeout", 0L)
        if (timeoutMs > 0L) {
            call.timeout().timeout(timeoutMs.coerceAtMost(60_000L), TimeUnit.MILLISECONDS)
        }
        pendingHttp[requestKey] = call
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (pendingHttp.remove(requestKey) != null) {
                    postScriptResponse(requestKey, e.message ?: "network error", null)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                pendingHttp.remove(requestKey)
                try {
                    response.use { resp ->
                        val bytes = resp.body?.bytes() ?: ByteArray(0)
                        val text = String(bytes, Charsets.UTF_8)
                        val headersJson = JSONObject()
                        resp.headers.names().forEach { n -> headersJson.put(n.lowercase(), resp.header(n) ?: "") }
                        val respObj = JSONObject()
                            .put("statusCode", resp.code)
                            .put("statusMessage", resp.message)
                            .put("headers", headersJson)
                            .put("body", parseJsonValue(text))
                        postScriptResponse(requestKey, null, respObj)
                    }
                } catch (t: Throwable) {
                    postScriptResponse(requestKey, t.message ?: "response error", null)
                }
            }
        })
    }

    private fun parseJsonValue(text: String): Any {
        if (text.isEmpty()) return ""
        return try {
            val value = JSONTokener(text).nextValue()
            value ?: ""
        } catch (_: Throwable) {
            text
        }
    }

    private fun postScriptResponse(requestKey: String, error: String?, response: JSONObject?) {
        val obj = JSONObject()
            .put("requestKey", requestKey)
            .put("error", error ?: JSONObject.NULL)
            .put("response", response ?: JSONObject.NULL)
        runOnJs { callJs("response", obj.toString()) }
    }

    private fun handleScriptResponse(dataStr: String) {
        val obj = JSONObject(dataStr)
        val requestKey = obj.optString("requestKey")
        pendingRequests.remove(requestKey)?.complete(obj)
    }

    private fun runOnJs(block: () -> Unit) {
        if (destroyed) return
        try {
            jsExecutor.execute {
                if (!destroyed) {
                    try {
                        block()
                    } catch (t: Throwable) {
                        onLog("JS 线程异常: ${t.message}")
                    }
                }
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun callJs(action: String, data: Any? = null) {
        val ctx = context ?: return
        try {
            val fn = ctx.getGlobalObject().getJSFunction("__lx_native__") ?: return
            if (data == null) fn.call(key, action) else fn.call(key, action, data)
        } catch (t: Throwable) {
            onLog("调用脚本失败: ${t.message}")
        }
    }

    /** 调用当前音源脚本解析歌曲播放地址。 */
    suspend fun resolveMusicUrl(song: Song, quality: String, timeoutMs: Long = 32_000L): String {
        if (destroyed) throw IllegalStateException("音源已停用，请重新启用音源")
        val requestKey = "smusic_${requestCounter.incrementAndGet()}"
        val info = JSONObject()
            .put("type", quality)
            .put("musicInfo", song.toLxJson())
        val payload = JSONObject()
            .put("requestKey", requestKey)
            .put(
                "data",
                JSONObject()
                    .put("source", song.source)
                    .put("action", "musicUrl")
                    .put("info", info)
            )
        val deferred = CompletableDeferred<JSONObject>()
        pendingRequests[requestKey] = deferred
        runOnJs { callJs("request", payload.toString()) }
        val response = try {
            withTimeout(timeoutMs) { deferred.await() }
        } catch (_: TimeoutCancellationException) {
            pendingRequests.remove(requestKey)
            throw IllegalStateException("音源解析超时，请检查网络或切换音源")
        }
        if (!response.optBoolean("status", false)) {
            val msg = response.optString("errorMessage", "音源解析失败").ifBlank { "音源解析失败" }
            throw IllegalStateException(msg)
        }
        val url = response.optJSONObject("result")?.optJSONObject("data")?.optString("url", "").orEmpty()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            throw IllegalStateException("音源返回了无效的播放地址")
        }
        return url
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        AppLog.log("lx", "停用音源引擎 ${meta.name}")
        pendingHttp.values.forEach { runCatching { it.cancel() } }
        pendingHttp.clear()
        pendingRequests.values.forEach { it.cancel() }
        pendingRequests.clear()
        timer.shutdownNow()
        if (!initResult.isCompleted) initResult.complete(EngineInitResult(false, "音源已停用"))
        try {
            jsExecutor.execute {
                runCatching { context?.destroy() }
                context = null
                jsExecutor.shutdown()
            }
        } catch (_: RejectedExecutionException) {
            jsExecutor.shutdownNow()
        }
    }

    companion object {
        private val loaderInitialized = AtomicBoolean(false)
    }
}
