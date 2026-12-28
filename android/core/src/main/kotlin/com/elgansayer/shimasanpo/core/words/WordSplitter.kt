package com.elgansayer.shimasanpo.core.words

import com.elgansayer.shimasanpo.core.translate.WordGlosses

/**
 * One word of a line: its place in the line's reading ([start], [end]) and in its spelling without
 * spaces ([from], [to]). Punctuation belongs to the word before it. [attached] words, the particles
 * and endings, are written on to the word before them. [gloss] numbers the word's dictionary entry.
 */
data class WordCut(val start: Int, val end: Int, val from: Int, val to: Int, val attached: Boolean, val gloss: Int?) {
    companion object {
        /**
         * Cuts as the content database stores them: for each word a "-" when it is attached, the length
         * of its reading, "/" and the length of its spelling when that differs, ":" and its entry.
         */
        fun write(cuts: List<WordCut>): String = cuts.joinToString(" ") { c ->
            val kana = c.end - c.start
            val spelling = c.to - c.from
            (if (c.attached) "-" else "") + kana + (if (spelling != kana) "/$spelling" else "") + (c.gloss?.let { ":$it" } ?: "")
        }

        fun read(text: String): List<WordCut> {
            var start = 0
            var from = 0
            return text.split(' ').filter { it.isNotEmpty() }.map { word ->
                val lengths = word.removePrefix("-").substringBefore(':')
                val end = start + lengths.substringBefore('/').toInt()
                val to = from + lengths.substringAfter('/').toInt()
                WordCut(start, end, from, to, word.startsWith("-"), word.substringAfter(':', "").toIntOrNull()).also { start = end; from = to }
            }
        }
    }
}

/** What a dictionary says about a word: its dictionary form, how that reads, and its meaning. */
data class WordGloss(val base: String, val kana: String, val meaning: String)

/** The words of a line with the entries their [WordCut.gloss] numbers stand for. */
class CutLine(val cuts: List<WordCut>, val glosses: Map<Int, WordGloss>)

/**
 * Cuts a line into single words. The course stores its lines as phrases; this finds the words in them.
 * Building the dictionary behind it takes a moment and some 40 MB, so the course's lines are cut when
 * the app is built, and only the learner's own lines on the phone.
 */
class WordSplitter(private val dictionary: WordGlosses, private val writing: KanjiWriting) {
    private val numbers = LinkedHashMap<WordGloss, Int>()

    /** Every entry that was used so far, by number. */
    val glosses: Map<Int, WordGloss> get() = numbers.entries.associate { it.value to it.key }

    /**
     * The words of a line, or none when its spelling cannot be matched to its [reading]. A word whose
     * own reading cannot be told apart from its neighbour's stays together with it.
     */
    fun cut(written: String, reading: String): List<WordCut> {
        val body = written.filterNot(JapaneseText::isSpace)
        val borders = LineWords.borders(body, reading, writing) ?: return emptyList()
        val out = ArrayList<WordCut>()
        var from = 0
        var start = 0
        var open: WordGlosses.Piece? = null
        fun close(to: Int, end: Int) {
            val p = open ?: return
            out += WordCut(start, end, from, to, p.attached && out.isNotEmpty(), number(p.gloss.text, p.gloss.base, p.gloss.meaning, body.substring(from, to)))
        }
        var at = 0
        // Kana is easy to cut wrongly, so its spaces help where it has any.
        val spaced = !JapaneseText.hasHan(body) && reading.filterNot(JapaneseText::isSpace) == body
        for (p in dictionary.pieces(if (spaced) reading else written)) {
            val word = p.gloss.text.any(Character::isLetterOrDigit)
            if (word && open == null) open = p
            else if (word) {
                val place = borders.at(at, p.gloss.kana, open?.gloss?.kana, start)
                if (place != null) {
                    close(at, place)
                    open = p; from = at; start = place
                }
            }
            at += p.gloss.text.length
        }
        close(body.length, reading.length)
        return out
    }

    private fun number(text: String, base: String, meaning: String?, whole: String): Int? {
        // Words that stayed together have the entry of the whole, if there is one.
        val same = whole.startsWith(text) && whole.drop(text.length).none(Character::isLetterOrDigit)
        val entry = dictionary.entry(if (same) base else LineWords.bare(whole))
        val means = (if (same) meaning else entry?.meaning) ?: return null
        val form = if (same) base else LineWords.bare(whole)
        return numbers.getOrPut(WordGloss(form, entry?.kana ?: if (JapaneseText.hasHan(form)) "" else form, means)) { numbers.size }
    }
}
