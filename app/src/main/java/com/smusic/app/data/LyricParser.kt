package com.smusic.app.data

import kotlin.math.abs

object LyricParser {
    private val timeTag = Regex("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]")
    private val offsetTag = Regex("\\[offset:\\s*([+-]?\\d+)]", RegexOption.IGNORE_CASE)
    private val wordTag = Regex("<[^>]{1,48}>")
    private val metaTag = Regex("^\\[[a-zA-Z#]+:.*]$")

    fun parse(info: LyricInfo?): List<LrcLine> {
        if (info == null) return emptyList()
        val main = parseLines(info.lyric)
        if (main.isEmpty()) return emptyList()
        val translations = parseLines(info.tlyric)
        if (translations.isEmpty()) return main
        val used = BooleanArray(translations.size)
        return main.map { line ->
            var bestIndex = -1
            var bestDiff = Long.MAX_VALUE
            for (i in translations.indices) {
                if (used[i]) continue
                val diff = abs(translations[i].timeMs - line.timeMs)
                if (diff < bestDiff) {
                    bestDiff = diff
                    bestIndex = i
                }
            }
            if (bestIndex >= 0 && bestDiff <= 350) {
                used[bestIndex] = true
                line.copy(translation = translations[bestIndex].text)
            } else {
                line
            }
        }
    }

    private fun parseLines(raw: String): List<LrcLine> {
        if (raw.isBlank()) return emptyList()
        val offset = offsetTag.find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val result = mutableListOf<LrcLine>()
        raw.replace("\r\n", "\n").replace('\r', '\n').split('\n').forEach { original ->
            val line = original.trim()
            if (line.isEmpty()) return@forEach
            val matches = timeTag.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            var text = timeTag.replace(line, "")
            text = wordTag.replace(text, "")
            text = decodeEntities(text).trim()
            if (text.isNotEmpty() && metaTag.matches(text)) return@forEach
            matches.forEach { m ->
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = m.groupValues[3]
                val ms = if (fracRaw.isEmpty()) 0L else fracRaw.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
                val time = (min * 60_000L + sec * 1_000L + ms - offset).coerceAtLeast(0L)
                result.add(LrcLine(time, text))
            }
        }
        result.sortBy { it.timeMs }
        return result
    }

    fun decodeEntities(input: String): String = input
        .replace("&apos;", "'")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
}
