package com.elgansayer.shimasanpo.core.translate

import com.atilika.kuromoji.ipadic.Token
import com.atilika.kuromoji.ipadic.Tokenizer
import com.elgansayer.shimasanpo.core.words.JapaneseText

/**
 * One word of a text. [base] is its dictionary form (食べる for 食べました). [kana] is null when
 * nobody knows the reading, and [meaning] is null when the course does not have the word.
 */
data class Gloss(val text: String, val base: String, val kana: String?, val meaning: String?)

/** One word of the vocabulary list: its written form, its reading and its meaning. */
data class GlossEntry(val written: String, val kana: String, val meaning: String)

/**
 * Splits any Japanese text into words with reading and meaning, on the phone and at once. The
 * splitting and the readings come from the Kuromoji dictionary, the meanings from the course's own
 * vocabulary. Building one takes a moment and some 40 MB of memory, so build it on first use and
 * off the main thread.
 */
class WordGlosses(vocabulary: List<GlossEntry>) {
    private val tokenizer = Tokenizer()
    private val entries = vocabulary.mapTo(HashSet()) { it.written }.let { known -> vocabulary + CommonWords.entries.filter { it.written !in known } }
    private val byWritten = entries.groupBy { it.written }
    private val byKana = entries.groupBy { hiragana(it.kana) }

    /** The words of [text] in order, without punctuation. */
    fun split(text: String): List<Gloss> = pieces(text).map { it.gloss }.filter { isWord(it.text) }

    /**
     * [text] in kana, spaced as the course does with particles and endings on their word (えきに
     * いきます), or null when some word's reading is not known.
     * It is put together word by word, so it can be wrong where a reading depends on context.
     */
    fun reading(text: String): String? {
        val out = StringBuilder()
        for (p in pieces(text)) {
            if (isWord(p.gloss.text) && !p.attached && out.isNotEmpty()) out.append(' ')
            out.append(p.gloss.kana ?: return null)
        }
        return out.toString().ifEmpty { null }
    }

    /** A word, or the punctuation between two. [attached]: written on to the word before it. */
    class Piece(val gloss: Gloss, val attached: Boolean = false)

    /** The vocabulary entry that explains [word], by its spelling or, for a word in kana, by its reading. */
    fun entry(word: String): GlossEntry? = (byWritten[word] ?: byKana[hiragana(word)].takeUnless { JapaneseText.hasHan(word) })?.first()

    /** [text] cut up completely: put together again, the pieces give the text without its spaces.
     *  Spaces are kept as borders: kana with a space between words is easy to cut wrongly without them. */
    fun pieces(text: String): List<Piece> = text.split(SPACE).filter { it.isNotEmpty() }.flatMap { part ->
        val word = part.trimEnd { !it.isLetterOrDigit() && it != 'ー' }
        val listed = byKana[hiragana(word)]
        if (listed == null || JapaneseText.hasHan(word) || GRAMMAR.containsKey(word)) words(part)
        else listOf(Piece(Gloss(word, word, word, meaning(listed)))) + words(part.substring(word.length))
    }

    private fun words(text: String): List<Piece> {
        val tokens = tokenizer.tokenize(text)
        // Text in kana alone is cut badly, so there the vocabulary's readings join words as well.
        val kana = !JapaneseText.hasHan(text)
        val out = ArrayList<Piece>()
        var i = 0
        while (i < tokens.size) {
            val prefixed = i > 0 && tokens[i - 1].partOfSpeechLevel1 == "接頭詞"
            // The course knows whole words that the dictionary cuts up, such as 一人 and 三日.
            // After a word, は + い is not はい and で + も is not でも: a short join may not start with a particle.
            val particle = tokens[i].partOfSpeechLevel1 == PARTICLE && i > 0 && isWord(tokens[i - 1].surface)
            val whole = (minOf(tokens.size, i + MAX_PARTS) downTo i + 2).firstOrNull { end ->
                surface(tokens, i, end).let { whole(it, kana) != null && !(particle && it.length <= 2) }
            }
            if (whole != null) {
                val written = surface(tokens, i, whole)
                val listed = whole(written, kana).orEmpty()
                out += Piece(Gloss(written, written, if (byWritten.containsKey(written)) listed.first().kana else written, meaning(listed)), prefixed)
                i = whole
                continue
            }
            // An inflected word stays in one piece with its endings: 食べ + まし + た.
            var end = i + 1
            if (tokens[i].partOfSpeechLevel1 in INFLECTED || tokens[i].partOfSpeechLevel1 == COPULA) while (end < tokens.size && isEnding(tokens[end])) end++
            out += Piece(gloss(tokens.subList(i, end), tokens.getOrNull(end)), prefixed || leans(tokens[i]))
            i = end
        }
        return out
    }

    private fun whole(text: String, kana: Boolean): List<GlossEntry>? = byWritten[text] ?: if (kana) byKana[hiragana(text)] else null

    private fun gloss(parts: List<Token>, next: Token?): Gloss {
        val head = parts.first()
        val text = parts.joinToString("") { it.surface }
        val base = head.baseForm.takeIf { it != UNKNOWN } ?: head.surface
        val listed = byWritten[base] ?: byWritten[text] ?: byKana[hiragana(base)].takeUnless { JapaneseText.hasHan(base) }
        // A single written word reads as the course teaches it, 私 as わたし, but not when it is an
        // ending or a counter: 中 is なか alone and ちゅう in 入院中.
        val taught = byWritten[text]?.first()?.kana?.takeUnless { head.partOfSpeechLevel2 == SUFFIX }
        val kana = when {
            text == "何" && next != null && (next.partOfSpeechLevel3 == COUNTER || next.surface.first() in "でだとの度") -> "なん"
            taught != null -> taught
            else -> parts.map(::kanaOf).let { all -> if (all.any { it == null }) null else all.joinToString("") }
        }
        val small = GRAMMAR[base]
        val grammatical = head.partOfSpeechLevel1 == PARTICLE || head.partOfSpeechLevel1 == COPULA
        return Gloss(text, base, kana, small.takeIf { grammatical } ?: listed?.let(::meaning) ?: small ?: potential(base))
    }

    /** 使える is "can use": the vocabulary only has 使う. */
    private fun potential(base: String): String? {
        val row = if (base.length > 2 && base.endsWith("る")) POTENTIAL.indexOf(base[base.length - 2]) else -1
        val verb = if (row < 0) null else byWritten[base.dropLast(2) + PLAIN[row]]
        return verb?.first()?.let { "can " + it.meaning.trim().removePrefix("to ") }
    }

    private fun kanaOf(t: Token): String? = when {
        !JapaneseText.hasHan(t.surface) -> t.surface
        t.reading == UNKNOWN -> null
        else -> hiragana(t.reading)
    }

    private fun meaning(entries: List<GlossEntry>): String = entries.map { it.meaning.trim() }.distinct().take(MEANINGS).joinToString("; ")

    private fun surface(tokens: List<Token>, from: Int, to: Int): String = (from until to).joinToString("") { tokens[it].surface }

    private fun isEnding(t: Token): Boolean = t.partOfSpeechLevel1 == COPULA ||
        (t.partOfSpeechLevel1 == VERB && t.partOfSpeechLevel2 == SUFFIX) ||
        (t.partOfSpeechLevel1 == PARTICLE && t.partOfSpeechLevel2 == "接続助詞" && t.surface in setOf("て", "で", "ば"))

    /** Particles, endings, です, の in いくのです and いる in たべている. */
    private fun leans(t: Token): Boolean = t.partOfSpeechLevel1 == PARTICLE || t.partOfSpeechLevel1 == COPULA || t.partOfSpeechLevel2 == SUFFIX ||
        (t.partOfSpeechLevel2 == "非自立" && (t.partOfSpeechLevel1 in INFLECTED || t.surface == "の" || t.surface == "ん"))

    private fun isWord(text: String): Boolean = text.any(Character::isLetterOrDigit)

    private companion object {
        const val UNKNOWN = "*"
        const val MAX_PARTS = 5
        const val MEANINGS = 3
        const val VERB = "動詞"
        const val COPULA = "助動詞"
        const val PARTICLE = "助詞"
        const val SUFFIX = "接尾"
        const val COUNTER = "助数詞"
        const val POTENTIAL = "えけげせてねべめれ"
        const val PLAIN = "うくぐすつぬぶむる"
        val SPACE = Regex("[\\s\\u3000]+")
        val INFLECTED = setOf(VERB, "形容詞")

        /** The small words that hold a sentence together. The vocabulary list does not have them. */
        val GRAMMAR = mapOf(
            "は" to "marks the topic", "が" to "marks the subject; but", "を" to "marks the object", "に" to "to, at, in", "へ" to "towards",
            "で" to "at, in; by, with", "と" to "and, with; quotes", "も" to "also, too", "の" to "of, ’s", "や" to "and (among others)",
            "か" to "makes a question; or", "ね" to "right?, isn’t it?", "よ" to "you know (stress)", "から" to "from; because", "まで" to "until, as far as",
            "より" to "than; from", "だけ" to "only", "しか" to "only (with a negative)", "ので" to "because", "のに" to "although", "けど" to "but",
            "て" to "and then (joins actions)", "だ" to "is, are", "です" to "is, are (polite)",
            "ない" to "not", "たい" to "want to", "こと" to "thing, fact", "もの" to "thing", "よう" to "like, as if; so that", "ん" to "explains",
            "という" to "called; that", "について" to "about", "として" to "as", "ため" to "for; because of", "ばかり" to "only; just now",
            "つもり" to "intention", "ほか" to "other", "ほう" to "side; rather", "ほど" to "as much as", "かも" to "maybe", "さえ" to "even",
            "こそ" to "indeed", "では" to "then; in, at", "わけ" to "reason", "お" to "makes it polite", "ご" to "makes it polite",
        )

        fun hiragana(kana: String): String = buildString(kana.length) { kana.forEach { append(if (it in 'ァ'..'ヶ') it - 0x60 else it) } }
    }
}
