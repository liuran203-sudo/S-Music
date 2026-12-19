package com.smusic.app

import com.smusic.app.data.LyricInfo
import com.smusic.app.data.LyricParser
import com.smusic.app.data.QualityType
import com.smusic.app.data.Song
import com.smusic.app.source.CryptoUtils
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreLogicTest {
    @Test
    fun lyricParser_mergesTranslationAndStripsWordTags() {
        val info = LyricInfo(
            lyric = "[ti:晴天]\n[00:00.000]<2646,-2646>发<4116,-1176>如<5586,294>雪\n[00:04.41]词：方文山\n[00:08.82]曲：周杰伦",
            tlyric = "[00:00.000]Let it snow\n[00:04.410]Lyrics: Fang Wenshan"
        )
        val lines = LyricParser.parse(info)
        assertEquals(3, lines.size)
        assertEquals("发如雪", lines[0].text)
        assertEquals("Let it snow", lines[0].translation)
        assertEquals("词：方文山", lines[1].text)
        assertEquals("Lyrics: Fang Wenshan", lines[1].translation)
        assertEquals(4410L, lines[1].timeMs)
        assertEquals("", lines[2].translation)
    }

    @Test
    fun lyricParser_handlesMultipleTagsAndOffset() {
        val info = LyricInfo(lyric = "[offset:500]\n[00:10.50][00:20.500]副歌\n[00:30.05]结尾")
        val lines = LyricParser.parse(info)
        assertEquals(3, lines.size)
        assertEquals(10000L, lines[0].timeMs)
        assertEquals(20000L, lines[1].timeMs)
        assertEquals(29550L, lines[2].timeMs)
        assertEquals("副歌", lines[1].text)
    }

    @Test
    fun song_toLxJsonContainsCompatibleFields() {
        val song = Song(
            source = "tx",
            songmid = "0039MnYb0qxYhV",
            name = "晴天",
            singer = "周杰伦",
            albumName = "叶惠美",
            albumId = "000MkMni19ClKG",
            songId = "97773",
            strMediaMid = "003Qui1q2u1Zho",
            albumMid = "000MkMni19ClKG",
            hash = "ABC",
            interval = "04:29",
            durationSec = 269,
            types = listOf(QualityType("128k", "4.1MB"), QualityType("flac", "30MB", "SQHASH"))
        )
        val json = song.toLxJson()
        assertEquals("tx", json.getString("source"))
        assertEquals("0039MnYb0qxYhV", json.getString("songmid"))
        assertEquals(97773L, json.getLong("songId"))
        assertEquals("003Qui1q2u1Zho", json.getString("strMediaMid"))
        assertEquals("SQHASH", json.getJSONObject("_types").getJSONObject("flac").getString("hash"))
        assertTrue(json.has("typeUrl"))
        assertEquals(JSONObject.NULL, json.get("lrc"))
    }

    @Test
    fun net_normalizeUrl_encodesIllegalCharsAndRejectsBlank() {
        assertEquals("https://example.com/a%20b.mp3?x=%E4%B8%AD%E6%96%87", com.smusic.app.data.Net.normalizeUrl("https://example.com/a b.mp3?x=中文"))
        assertEquals("https://example.com/ok.mp3?id=1&t=2", com.smusic.app.data.Net.normalizeUrl("https://example.com/ok.mp3?id=1&t=2"))
        assertEquals(null, com.smusic.app.data.Net.normalizeUrl("   "))
        assertEquals(null, com.smusic.app.data.Net.normalizeUrl("not a url"))
    }

    @Test
    fun crypto_matchesKnownVectors() {
        assertEquals("900150983cd24fb0d6963f7d28e17f72", CryptoUtils.md5Hex("abc"))
        assertEquals("aGVsbG8=", CryptoUtils.b64Encode("hello".toByteArray()))
        assertEquals("hello", String(CryptoUtils.b64Decode("aGVsbG8=")))
    }
}
