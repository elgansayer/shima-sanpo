package com.elgansayer.shimasanpo.core.content

import java.text.Normalizer

/**
 * Finds course lines by their English, Japanese or romaji. Whole words come first, then the
 * beginnings of words, then any part of the text: "hot" finds "a hot day" before "hotel" and "photo".
 * The text of every line is folded once, when the search is made, so keep one per course.
 */
class LineSearch(lines: Iterable<Sentence>) {
    private class Entry(val line: Sentence, val english: String, val romaji: String, val japanese: List<String>)

    private val entries = lines.map { l -> Entry(l, spaced(l.english), spaced(l.romaji), listOf(spaced(l.kana), spaced(l.ttsText)).distinct()) }

    /** Every line that has [query], the best first and otherwise in the order of the course. */
    fun find(query: String): List<Sentence> {
        val word = spaced(query)
        val bare = word.trim()
        if (bare.isEmpty()) return emptyList()
        // Japanese is written without spaces, and a learner may or may not type them.
        val joined = bare.replace(" ", "")
        fun rank(e: Entry): Int = when {
            word in e.english || e.japanese.any { word in it } -> 0
            word in e.romaji -> 1
            " $bare" in e.english -> 2
            " $bare" in e.romaji -> 3
            e.japanese.any { joined in it.replace(" ", "") } -> 4
            bare in e.english || joined in e.romaji.replace(" ", "") -> 5
            else -> NONE
        }
        return entries.map { it to rank(it) }.filter { it.second != NONE }.sortedBy { it.second }.map { it.first.line }
    }

    companion object {
        private const val NONE = 9

        /** Lower case, one width of letters and one kana, with one space around every word. */
        internal fun spaced(text: String): String {
            val plain = if (text.all { it.code < 0x80 }) text else Normalizer.normalize(text, Normalizer.Form.NFKC)
            return buildString(plain.length + 2) {
                append(' ')
                for (c in plain) when {
                    c in 'ァ'..'ヶ' -> append(c - 0x60)
                    c.isLetterOrDigit() -> append(c.lowercaseChar())
                    // "don't" is one word, with either apostrophe.
                    c == '\'' || c == '’' -> Unit
                    last() != ' ' -> append(' ')
                }
                if (last() != ' ') append(' ')
            }
        }
    }
}
