package com.elgansayer.shimasanpo.core.exams

import com.elgansayer.shimasanpo.core.translate.WordGlosses
import com.elgansayer.shimasanpo.core.words.WordCut
import com.elgansayer.shimasanpo.core.words.WordSplitter

/**
 * The words of an exam text, for a question that has been answered: its sentences with the right
 * answer in the gap, each with a reading, and the way from a place in the text to a word.
 */
object ExamWords {
    /** One sentence or shorter piece. [origin] is the place in the exam's text each letter comes from. */
    class Line internal constructor(val written: String, val kana: String, private val origin: IntArray, private val cuts: List<WordCut>) {
        internal val from: Int get() = origin.first()
        internal val to: Int get() = origin.last()

        /** Where the word at [offset] in the exam's text starts in [kana]. */
        internal fun at(offset: Int): Int {
            val letter = origin.indexOfLast { it <= offset }.coerceAtLeast(0)
            return cuts.lastOrNull { it.from <= letter }?.start ?: 0
        }
    }

    /** The line of [lines] nearest to [offset], and where its word starts in that line's kana. */
    fun find(lines: List<Line>, offset: Int): Pair<Int, Int>? {
        val i = lines.indices.minByOrNull { val l = lines[it]; maxOf(l.from - offset, offset - l.to, 0) } ?: return null
        return i to lines[i].at(offset)
    }

    /** The lines of [text], a passage, question or option of [item]. Pieces nobody can read out, such as a bare number, are left out. */
    fun lines(item: ExamItem, text: String, dictionary: WordGlosses, splitter: WordSplitter): List<Line> {
        val letters = StringBuilder()
        val origin = ArrayList<Int>()
        fun add(s: String, at: Int, step: Int) = s.forEachIndexed { i, c -> letters.append(c); origin += at + i * step }
        var from = 0
        for (gap in GAP.findAll(text)) {
            add(text.substring(from, gap.range.first), from, 1)
            add(filled(item, text, gap.value), gap.range.first, 0)
            from = gap.range.last + 1
        }
        add(text.substring(from), from, 1)

        fun line(a: Int, b: Int): Line? {
            val written = letters.substring(a, b)
            val kana = dictionary.reading(written) ?: return null
            return Line(written, kana, IntArray(b - a) { origin[a + it] }, splitter.cut(written, kana))
        }
        return pieces(letters, 0, letters.length, SENTENCE).flatMap { (a, b) ->
            line(a, b)?.let(::listOf) ?: pieces(letters, a, b, CLAUSE).mapNotNull { (c, d) -> line(c, d) }
        }
    }

    /** What stands in a gap once the question is answered. Only the passage shows the answer; questions and options keep their blank. */
    private fun filled(item: ExamItem, text: String, gap: String): String = when {
        gap == "【" || gap == "】" -> ""
        text != item.passage -> ""
        gap[0] == '（' -> if (gap == "（　）" || item.ask.contains(gap)) item.options.firstOrNull().orEmpty() else ""
        else -> {
            // Sentence composition: the explanation holds the whole sentence.
            val before = text.substringBefore(gap).trim()
            val after = text.substringAfter(gap).trim()
            WHOLE.find(item.why)?.groupValues?.get(1)?.takeIf { it.startsWith(before) && it.endsWith(after) && it.length > before.length + after.length }
                ?.let { it.substring(before.length, it.length - after.length) }.orEmpty()
        }
    }

    /** The stretches of [a] until [b] between [border]s that have a letter in them. A border that ends a sentence stays with it. */
    private fun pieces(s: CharSequence, a: Int, b: Int, border: String): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>()
        var from = a
        for (i in a..b) {
            if (i < b && s[i] !in border) continue
            val to = if (i < b && s[i] in ENDING) i + 1 else i
            if (from < to && (from until to).any { s[it].isLetterOrDigit() }) out += from to to
            from = i + 1
        }
        return out
    }

    private val GAP = Regex("（(?:　|\\d)）|[【】]|[★＿](?:[★＿ 　]*[★＿])?")
    private val WHOLE = Regex("in this order\\.\\s*(\\S+)")
    private const val ENDING = "。！？"
    private const val SENTENCE = "$ENDING\n「」『』　 "
    private const val CLAUSE = "$SENTENCE、・，"
}
