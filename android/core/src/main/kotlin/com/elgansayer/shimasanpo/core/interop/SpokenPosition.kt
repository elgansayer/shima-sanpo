package com.elgansayer.shimasanpo.core.interop

import com.elgansayer.shimasanpo.core.words.LineWord
import com.elgansayer.shimasanpo.core.words.WordCut

/** Map a speech clip to visible ranges. Japanese ranges use kana offsets even in kanji mode. */
class SpokenPosition private constructor(
    private val ranges: List<IntRange>,
    private val starts: List<Int>,
    private val weights: List<Int>,
) {
    private val total = weights.sum()

    fun at(position: Long, duration: Long, offset: Int?): IntRange? {
        if (ranges.isEmpty()) return null
        if (offset != null && starts.size == ranges.size) {
            return ranges[starts.indexOfLast { it <= offset }.coerceAtLeast(0)]
        }
        // Cached and provider clips may lack boundaries. Weight the measured clip by
        // spoken reading length, never by kanji count or wall-clock time.
        if (duration <= 0 || total <= 0) return ranges.first().first..ranges.last().last
        var remaining = position.coerceIn(0, duration) * total
        for (i in weights.indices) {
            remaining -= weights[i] * duration
            if (remaining < 0) return ranges[i]
        }
        return ranges.last()
    }

    companion object {
        private val token = Regex("[\\p{L}\\p{N}]+(?:['’][\\p{L}\\p{N}]+)*")

        fun english(text: String): SpokenPosition {
            val ranges = token.findAll(text).map { it.range }.toList()
            return SpokenPosition(ranges, ranges.map { it.first }, ranges.map { it.last - it.first + 1 })
        }

        fun japanese(text: String, words: List<LineWord>, cuts: List<WordCut>): SpokenPosition {
            val letters = text.indices.filterNot { text[it].isWhitespace() }
            val starts = if (cuts.size == words.size) cuts.mapNotNull { letters.getOrNull(it.from) }
                else if (words.all { text.startsWith(it.kana, it.start) }) words.map { it.start } else emptyList()
            return SpokenPosition(words.map { it.start until it.end }, starts,
                words.map { it.kana.count(Char::isLetterOrDigit).coerceAtLeast(1) })
        }
    }
}
