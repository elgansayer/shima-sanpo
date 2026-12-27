package com.elgansayer.shimasanpo.core.words

import com.elgansayer.shimasanpo.core.content.Token
import com.elgansayer.shimasanpo.core.interop.IslandPack
import com.elgansayer.shimasanpo.core.builder.Romanise

/**
 * One tappable word of a line. [start] and [end] are its place in the spaced kana reading, so a
 * word can be found again among the line's tokens; [pieces] is how it is written. An [attached] word,
 * a particle or an ending, is written on to the word before it without a gap.
 */
data class LineWord(val start: Int, val end: Int, val kana: String, val pieces: List<Piece>, val attached: Boolean = false) {
    val written: String get() = pieces.joinToString("") { it.text }
}

/**
 * A word of a line with what is known about it; [meaning] is empty when nothing is. [form] is the
 * dictionary form of a word that is inflected in the line, and [phrase] the part of the line that the
 * course explains as a whole, when the word is only a piece of it.
 */
data class GlossedWord(
    val start: Int, val end: Int, val kana: String, val written: String, val pieces: List<Piece>,
    val meaning: String, val romaji: String, val pos: String, val form: WordGloss? = null, val phrase: Phrase? = null,
)

/** Some words of a line and what they mean together. */
data class Phrase(val written: String, val kana: String, val meaning: String)

/** Splits a line into words for display, in kana or as written with its reading for each kanji run. */
object LineWords {
    private const val ENDINGS = "。！？?!"

    /**
     * The words of [reading], at the [cuts] when the line has them and else at its spaces. With [kanji],
     * each word shows its share of [written]; kanji that spans two words joins them, and a line whose
     * spelling cannot be matched to its reading comes back as one word.
     */
    fun of(written: String, reading: String, kanji: Boolean, writing: KanjiWriting?, cuts: List<WordCut> = emptyList()): List<LineWord> {
        if (cuts.isNotEmpty()) return cut(written, reading, kanji, writing, cuts)
        val words = split(reading)
        if (!kanji || written.isEmpty() || (!JapaneseText.hasHan(written) && written.filterNot(JapaneseText::isSpace) == reading.filterNot(JapaneseText::isSpace))) return words
        val whole = listOf(LineWord(0, reading.length, reading, listOf(Piece(written))))
        if (words.size <= 1 && !JapaneseText.hasHan(written)) return whole
        val plan = writing?.segments(written, reading) ?: return whole
        return align(written, reading, words, plan)
    }

    private fun cut(written: String, reading: String, kanji: Boolean, writing: KanjiWriting?, cuts: List<WordCut>): List<LineWord> {
        val body = written.filterNot(JapaneseText::isSpace)
        val parts = if (kanji) parts(body, reading, writing?.segments(body, reading).orEmpty()) else emptyList()
        return cuts.map { c ->
            val kana = reading.substring(c.start, c.end).filterNot(JapaneseText::isSpace)
            val pieces = ArrayList<Piece>()
            for (p in parts) {
                if (p.last <= c.from || p.first >= c.to) continue
                val text = body.substring(maxOf(p.first, c.from), minOf(p.last, c.to))
                val last = pieces.lastOrNull()
                if (p.yomi != null) pieces += Piece(text, reading.substring(maxOf(p.from, c.start), minOf(p.to, c.end)).filterNot(JapaneseText::isSpace))
                else if (last != null && last.ruby == null) pieces[pieces.lastIndex] = Piece(last.text + text)
                else pieces += Piece(text)
            }
            LineWord(c.start, c.end, kana, pieces.ifEmpty { listOf(Piece(kana)) }, c.attached)
        }
    }

    /**
     * The words of a line written as the kanji journey writes it ([KanjiWriting.render]): kanji the
     * learner has unlocked, with furigana when they asked for it, and kana for everything else.
     */
    fun learned(written: String, reading: String, bank: KanjiBank, writing: KanjiWriting?, cuts: List<WordCut> = emptyList()): List<LineWord> {
        val full = bank.mode == KanjiBank.ALL
        val kana = of(written, reading, false, writing, cuts)
        if (!full && (bank.mode == KanjiBank.KANA || JapaneseText.codePoints(written).none(bank::known))) return kana
        val words = of(written, reading, true, writing, cuts)
        if (full && !bank.ruby) return words
        if (!full && words.any { w -> w.pieces.any { it.ruby == null && JapaneseText.hasHan(it.text) } }) return kana
        return words.map { w ->
            w.copy(pieces = w.pieces.map { p ->
                val yomi = p.ruby
                when {
                    yomi == null -> p
                    JapaneseText.hasHan(p.text) && (full || JapaneseText.codePoints(p.text).all { it == "々" || bank.known(it) }) -> if (bank.ruby) p else Piece(p.text)
                    else -> Piece(yomi)
                }
            })
        }
    }

    /**
     * The words of a line for looking up one by one. [tokens] are the line's own words; without them,
     * or for words they do not cover, only the kana and spelling are known.
     */
    fun glossed(written: String, reading: String, tokens: List<Token>, writing: KanjiWriting?): List<GlossedWord> {
        class Span(val token: Token, val start: Int, val end: Int)
        var at = 0
        val spans = tokens.map { t -> Span(t, at, at + t.kana.length).also { at = it.end + 1 } }
        val kana = split(reading)
        val units = if (spans.isNotEmpty() && reading.startsWith(tokens.joinToString(" ") { it.kana })) {
            spans.mapIndexed { i, s -> s.start to if (i == spans.lastIndex) reading.length else s.end }
        } else kana.map { it.start to it.end }
        var shown = of(written, reading, true, writing)
        // A spelling that cannot be split is of no use for one word, so those words show in kana.
        if (shown.size == 1 && units.size > 1) shown = kana
        // Grow each unit until it holds whole display words, joining units that share one.
        val groups = ArrayList<Pair<Int, Int>>()
        for ((start, end) in units) {
            val open = groups.lastOrNull()
            if (open != null && shown.any { it.start < start && it.end > start }) groups[groups.lastIndex] = open.first to end else groups += start to end
        }
        return groups.map { (start, end) ->
            val words = shown.filter { it.start >= start && it.end <= end }
            val own = spans.filter { it.start >= start && it.start < end }.map { it.token }.takeIf { spans.size == units.size }.orEmpty()
            val part = bare(reading.substring(start, end))
            GlossedWord(
                start, end, part, bare(words.joinToString("") { it.written }).ifEmpty { part }, words.flatMap { it.pieces },
                own.map { it.meaning }.filter(IslandPack::isGloss).joinToString(" · "), own.joinToString(" ") { bare(it.romaji) }.ifEmpty { Romanise(part) }, own.singleOrNull()?.pos.orEmpty(),
            )
        }.filter { it.kana.isNotEmpty() }
    }

    /**
     * The single words of a line that was cut into them, each with its dictionary entry in [line]. The
     * course explains its own [tokens], which are words in easy lines and whole phrases in others.
     */
    fun single(written: String, reading: String, tokens: List<Token>, writing: KanjiWriting?, line: CutLine): List<GlossedWord> {
        val shown = of(written, reading, true, writing, line.cuts)
        var at = 0
        val spans = tokens.map { t -> (at to at + t.kana.length).also { at = it.second + 1 } }
        val known = reading.startsWith(tokens.joinToString(" ") { it.kana })
        return shown.mapIndexed { i, w ->
            val gloss = line.cuts[i].gloss?.let(line.glosses::get)
            val kana = bare(w.kana)
            val spelling = bare(w.written).ifEmpty { kana }
            val span = if (known) spans.indexOfLast { it.first <= w.start } else -1
            val inside = if (span < 0) emptyList() else shown.filter { it.start >= spans[span].first && it.start < spans[span].second }
            val token = tokens.getOrNull(span)?.takeIf { IslandPack.isGloss(it.meaning) }
            val whole = token != null && inside.size == 1
            GlossedWord(
                w.start, w.end, kana, spelling, w.pieces,
                meaning = if (whole) checkNotNull(token).meaning else gloss?.meaning.orEmpty(),
                romaji = if (whole) bare(checkNotNull(token).romaji) else romaji(w),
                pos = if (whole) checkNotNull(token).pos else "",
                form = gloss?.takeIf { it.base != spelling && it.base != kana && it.kana.isNotEmpty() },
                phrase = token?.takeIf { inside.size > 1 }?.let { t -> Phrase(bare(inside.joinToString("") { it.written }), bare(t.kana), t.meaning) },
            )
        }.filter { it.kana.isNotEmpty() }
    }

    /** The line with a space only between phrases, so a voice reads each particle with its word: "wa", not "ha". */
    fun phrases(words: List<LineWord>): String = buildString {
        for (w in words) { if (isNotEmpty() && !w.attached) append(' '); append(w.written) }
    }

    /** Romaji with a space between words, which the course's own romaji has only between phrases. */
    fun romaji(words: List<LineWord>): String = words.map(::romaji).filter { it.isNotEmpty() }.joinToString(" ")

    private fun romaji(word: LineWord): String = bare(word.kana).let { kana -> PARTICLE_ROMAJI[kana]?.takeIf { word.attached } ?: Romanise(kana) }

    private val PARTICLE_ROMAJI = mapOf("は" to "wa", "へ" to "e", "を" to "o")

    private fun split(reading: String): List<LineWord> {
        val out = ArrayList<LineWord>()
        var i = 0
        while (i < reading.length) {
            if (JapaneseText.isSpace(reading[i])) { i++; continue }
            var j = i
            while (j < reading.length && !JapaneseText.isSpace(reading[j])) j++
            val word = reading.substring(i, j)
            out += LineWord(i, j, word, listOf(Piece(word)))
            i = j
        }
        return out
    }

    /** A part of the spelling, by place in it ([first], [last]), and the reading characters it covers. */
    internal class Part(val text: String, val yomi: String?, val from: Int, val to: Int, val first: Int, val last: Int)

    /**
     * Every written part of [body], a spelling without spaces, in order. [plan] has a segment for each
     * run of kanji, letters or digits; anything else is a kana read as itself. A 、 the reading leaves
     * out stays with the part before it.
     */
    private fun parts(body: String, reading: String, plan: List<Segment>): List<Part> {
        val parts = ArrayList<Part>()
        var next = 0
        var at = 0
        var place = 0
        for (text in KanjiWriting.split(body)) {
            val first = place
            place += text.length
            val seg = plan.getOrNull(next)
            if (seg != null && seg.part == text) {
                parts += Part(text, seg.yomi, seg.from, seg.to, first, place)
                at = seg.to
                next++
                continue
            }
            while (at < reading.length && JapaneseText.isSpace(reading[at])) at++
            if (at < reading.length && JapaneseText.fold(reading[at].toString()) == JapaneseText.fold(text)) parts += Part(text, null, at, ++at, first, place)
            else parts += Part(text, null, (parts.lastOrNull()?.to ?: 1) - 1, at, first, place)
        }
        return parts
    }

    /** Finds where in the reading a word starts that starts at a known place of the spelling. */
    internal class Borders(private val parts: List<Part>, private val reading: String) {
        /**
         * The reading's place for the word at [at]. In the middle of a run of kanji only the words'
         * own readings can tell: [before], the reading of the word that starts at [start], or [after],
         * the reading of the word itself. Null when neither fits.
         */
        fun at(at: Int, after: String?, before: String?, start: Int): Int? {
            val part = parts.firstOrNull { at < it.last } ?: return null
            if (part.first == at) return part.from
            if (part.yomi == null) return null
            if (before != null) {
                val c = start + before.length
                if (c > part.from && c < part.to && same(reading.substring(start, c), before)) return c
            }
            if (after != null) (part.from + 1 until part.to).filter { c -> c + after.length <= reading.length && same(reading.substring(c, c + after.length), after) }
                .singleOrNull()?.let { return it }
            return null
        }

        private fun same(a: String, b: String) = JapaneseText.fold(a) == JapaneseText.fold(b)
    }

    internal fun borders(body: String, reading: String, writing: KanjiWriting?): Borders? {
        val plan = if (JapaneseText.hasHan(body)) writing?.segments(body, reading) ?: return null else writing?.segments(body, reading).orEmpty()
        return Borders(parts(body, reading, plan), reading)
    }

    private fun align(written: String, reading: String, words: List<LineWord>, plan: List<Segment>): List<LineWord> {
        val parts = parts(written.filterNot(JapaneseText::isSpace).let { if (it.last() in ENDINGS) it.dropLast(1) else it }, reading, plan)
        // Words that share a part are shown, and tapped, as one.
        val groups = ArrayList<IntArray>()
        for (w in words) {
            val open = groups.lastOrNull()
            if (open != null && parts.any { it.yomi != null && it.from < w.start && it.to > w.start }) open[1] = w.end else groups += intArrayOf(w.start, w.end)
        }
        val ending = written.last().takeIf { it in ENDINGS }?.toString() ?: ""
        return groups.mapIndexed { i, (start, end) ->
            val pieces = ArrayList<Piece>()
            fun plain(text: String) {
                val last = pieces.lastOrNull()
                if (last != null && last.ruby == null) pieces[pieces.lastIndex] = Piece(last.text + text) else pieces += Piece(text)
            }
            for (p in parts) {
                val inside = p.from in start until end || (p.from >= end && i == groups.lastIndex)
                if (!inside) continue
                if (p.yomi != null) pieces += Piece(p.text, p.yomi) else plain(p.text)
            }
            if (i == groups.lastIndex && ending.isNotEmpty()) plain(ending)
            LineWord(start, end, reading.substring(start, end), pieces.ifEmpty { listOf(Piece(reading.substring(start, end))) })
        }
    }

    private operator fun IntArray.component1() = this[0]
    private operator fun IntArray.component2() = this[1]

    /** A word without the punctuation around it, for looking up and saving. */
    fun bare(word: String): String = word.trim { JapaneseText.isSpace(it) || it in "。、！？?!…・「」『』，,.\"" }
}
