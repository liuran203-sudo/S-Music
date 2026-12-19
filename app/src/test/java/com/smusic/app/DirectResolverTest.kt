package com.smusic.app

import com.smusic.app.data.DirectResolver
import com.smusic.app.data.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectResolverTest {

    @Test
    fun detectsCommonAudioHeaders() {
        assertTrue(DirectResolver.looksLikeAudio(byteArrayOf(0x49, 0x44, 0x33, 0x04))) // ID3
        assertTrue(DirectResolver.looksLikeAudio(byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x64))) // MPEG
        assertTrue(DirectResolver.looksLikeAudio(byteArrayOf(0xFF.toByte(), 0xF1.toByte(), 0x50, 0x80.toByte()))) // ADTS
        assertTrue(DirectResolver.looksLikeAudio("fLaC".toByteArray() + ByteArray(8))) // FLAC
        assertTrue(DirectResolver.looksLikeAudio("OggS".toByteArray() + ByteArray(8))) // Ogg
        assertTrue(DirectResolver.looksLikeAudio(ByteArray(4) + "ftypM4A ".toByteArray())) // M4A
    }

    @Test
    fun rejectsNonAudioResponses() {
        assertFalse(DirectResolver.looksLikeAudio(ByteArray(0)))
        assertFalse(DirectResolver.looksLikeAudio("<!DOCTYPE html>".toByteArray()))
        assertFalse(DirectResolver.looksLikeAudio("{\"code\":404}".toByteArray()))
        assertFalse(DirectResolver.looksLikeAudio(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun normalizesSongNames() {
        assertEquals("晴天", DirectResolver.normalizeName("晴天 (Live)"))
        assertEquals("晴天", DirectResolver.normalizeName("晴天【现场版】"))
        assertEquals("helloworld", DirectResolver.normalizeName("Hello, World!"))
        assertEquals("起风了", DirectResolver.normalizeName(" 起风了 "))
    }

    @Test
    fun rejectsPreviewClips() {
        // 酷我对 VIP 歌曲常返回 11 秒左右的小文件，必须判定为试听片段而不是可播地址
        assertTrue(DirectResolver.isLikelyPreview(185_336L))
        assertTrue(DirectResolver.isLikelyPreview(1L))
        assertFalse(DirectResolver.isLikelyPreview(4_317_292L))
        assertFalse(DirectResolver.isLikelyPreview(0L)) // 未知大小不误判
        // QQ 公共解析对 VIP 歌曲只给 60 秒片段（269 秒的歌 960KB，折算仅 28kbps）
        assertTrue(DirectResolver.isTruncated(960_887L, 269))
        // 完整 128k 音轨 4.3MB / 269 秒 → 128kbps，不算截断
        assertFalse(DirectResolver.isTruncated(4_317_292L, 269))
        assertFalse(DirectResolver.isTruncated(0L, 269))
    }

    @Test
    fun picksBestCrossSourceMatch() {
        val target = Song(source = "tx", songmid = "a", name = "晴天", singer = "周杰伦", durationSec = 269)
        val wrong = Song(source = "wy", songmid = "b", name = "晴天", singer = "张三", durationSec = 200)
        val right = Song(source = "wy", songmid = "c", name = "晴天 (Live)", singer = "周杰伦", durationSec = 271)
        assertTrue(DirectResolver.matchScore(target, right) > DirectResolver.matchScore(target, wrong))
        assertNotNull(DirectResolver.pickBest(target, listOf(wrong, right)))
        assertEquals("c", DirectResolver.pickBest(target, listOf(wrong, right))?.songmid)
        // 歌手完全不符且时长差距大时不换源
        assertNull(DirectResolver.pickBest(target, listOf(wrong.copy(durationSec = 90))))
    }
}
