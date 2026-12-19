package com.smusic.app

import com.smusic.app.data.PlatformApis
import com.smusic.app.data.Quality
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 在线接口冒烟测试：需要可访问音乐平台网络。
 * 可在命令行用 -Dhttps.proxyHost / -Dhttps.proxyPort 指定代理。
 */
class PlatformLiveTest {
    private val query = "周杰伦 晴天"

    @Test
    fun tx_searchAndLyric() = runBlocking {
        val api = PlatformApis.get("tx")!!
        val result = api.search(query, 1, 3)
        assertTrue("tx search empty", result.songs.isNotEmpty())
        val first = result.songs.first()
        assertTrue(first.songmid.isNotBlank() && first.strMediaMid.isNotBlank())
        println("TX: ${first.name} - ${first.singer} [${first.songmid}/${first.strMediaMid}] types=${first.types.map { it.type }} total=${result.total}")
        val lyric = api.lyric(first)
        assertNotNull("tx lyric null", lyric)
        assertTrue(lyric!!.lyric.contains("["))
        println("TX lyric len=${lyric.lyric.length} trans=${lyric.tlyric.length}")
    }

    @Test
    fun wy_searchAndLyric() = runBlocking {
        val api = PlatformApis.get("wy")!!
        val result = api.search(query, 1, 3)
        assertTrue("wy search empty", result.songs.isNotEmpty())
        val first = result.songs.first()
        assertTrue(first.songmid.isNotBlank())
        println("WY: ${first.name} - ${first.singer} [${first.songmid}] types=${first.types.map { it.type }} total=${result.total}")
        val lyric = api.lyric(first)
        assertNotNull("wy lyric null", lyric)
        assertTrue(lyric!!.lyric.contains("["))
        println("WY lyric len=${lyric.lyric.length} trans=${lyric.tlyric.length}")
    }

    @Test
    fun kg_searchAndLyric() = runBlocking {
        val api = PlatformApis.get("kg")!!
        val result = api.search(query, 1, 3)
        assertTrue("kg search empty", result.songs.isNotEmpty())
        val first = result.songs.first()
        assertTrue(first.hash.isNotBlank())
        println("KG: ${first.name} - ${first.singer} [${first.songmid}/${first.hash}] types=${first.types.map { it.type to it.hash.take(6) }} total=${result.total}")
        val lyric = api.lyric(first)
        assertNotNull("kg lyric null", lyric)
        assertTrue(lyric!!.lyric.contains("["))
        println("KG lyric len=${lyric.lyric.length}")
    }

    @Test
    fun kw_searchAndLyric() = runBlocking {
        val api = PlatformApis.get("kw")!!
        val result = api.search(query, 1, 3)
        assertTrue("kw search empty", result.songs.isNotEmpty())
        val first = result.songs.first()
        assertTrue(first.songmid.isNotBlank())
        println("KW: ${first.name} - ${first.singer} [${first.songmid}] types=${first.types.map { it.type }} total=${result.total}")
        val lyric = api.lyric(first)
        assertNotNull("kw lyric null", lyric)
        assertTrue(lyric!!.lyric.contains("["))
        assertTrue("kw lyric still has word tags", !lyric.lyric.contains("<0,"))
        println("KW lyric len=${lyric.lyric.length} sample=${lyric.lyric.take(60).replace("\n", " | ")}")
    }

    @Test
    fun platformQualitiesAreValid() {
        val all = Quality.order.map { it.key }
        assertTrue(all.containsAll(listOf("128k", "320k", "flac", "flac24bit")))
    }
}
