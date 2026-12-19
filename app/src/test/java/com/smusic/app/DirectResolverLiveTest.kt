package com.smusic.app

import com.smusic.app.data.DirectResolver
import com.smusic.app.data.PlatformApis
import com.smusic.app.data.Song
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 在线播放地址解析测试：
 * 1. 直连解析绝不把试听片段（酷我 11 秒 / QQ 60 秒）当成可播地址返回；
 * 2. 对免费歌曲，直连解析能真实返回通过校验的完整音轨。
 * 注：VIP 歌曲原平台无免费完整音轨时，由 App 内置的 fish_music 音源脚本兜底（无法在 JVM 单测中运行 QuickJS）。
 */
class DirectResolverLiveTest {

    @Test
    fun vipSongNeverReturnsPreviewClip() = runBlocking {
        for (source in listOf("tx", "wy", "kg", "kw")) {
            val songs = PlatformApis.get(source)!!.search("周杰伦 晴天", 1, 5).songs
            val target = songs.firstOrNull { it.name.contains("晴天") && it.singer.contains("周杰伦") }
            if (target == null) {
                println("[$source] 未找到周杰伦《晴天》，跳过")
                continue
            }
            val r = DirectResolver.resolve(target, "320k", force = true)
            println("[$source] 晴天 -> ${r?.via ?: "未解析出可播地址（预期：VIP 歌曲仅返回试听片段）"} ${r?.url?.take(90) ?: ""}")
            if (r != null) {
                val v = DirectResolver.verifyUrl(r.url, expectedDurationSec = target.durationSec)
                assertNotNull("[$source] 返回了无法校验的地址", v)
                assertFalse(
                    "[$source] 返回了试听片段（${v!!.totalBytes} 字节 / ${target.durationSec} 秒）",
                    DirectResolver.isTruncated(v.totalBytes, target.durationSec)
                )
            }
        }
    }

    @Test
    fun resolvesFreeSongToFullTrack() = runBlocking {
        val query = "起风了 买辣椒也用券"
        val logs = mutableListOf<String>()
        var ok: Song? = null
        var resolved: DirectResolver.Resolved? = null
        outer@ for (source in listOf("wy", "kg", "kw", "tx")) {
            val songs = runCatching { PlatformApis.get(source)!!.search(query, 1, 3).songs }.getOrDefault(emptyList())
            for (song in songs) {
                val r = DirectResolver.resolve(song, "320k", force = true, onLog = { logs.add(it) })
                if (r != null) {
                    ok = song
                    resolved = r
                    break@outer
                }
            }
        }
        println("logs: ${logs.joinToString(" | ")}")
        assertTrue("四个平台均未能直连解析《起风了》：$logs", resolved != null)
        val v = DirectResolver.verifyUrl(resolved!!.url, expectedDurationSec = ok!!.durationSec)
        assertNotNull("解析结果无法通过校验", v)
        assertFalse("解析结果是试听片段", DirectResolver.isTruncated(v!!.totalBytes, ok!!.durationSec))
        println("OK ${ok!!.source} ${ok!!.name} - ${ok!!.singer} -> ${resolved!!.via} ${resolved!!.url.take(100)} (${v!!.totalBytes} bytes)")
    }
}
