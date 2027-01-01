package com.elgansayer.shimasanpo.core.study

import com.elgansayer.shimasanpo.core.analysis.AnalysisSpan
import com.elgansayer.shimasanpo.core.backup.BackupException
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.backup.WebNormaliser
import com.elgansayer.shimasanpo.core.builder.IslandBuilder
import com.elgansayer.shimasanpo.core.builder.Romanise
import com.elgansayer.shimasanpo.core.content.str
import com.elgansayer.shimasanpo.core.words.JapaneseText
import com.elgansayer.shimasanpo.core.words.WordIslands
import com.elgansayer.shimasanpo.core.words.WordToSave
import java.text.BreakIterator
import java.text.Normalizer
import java.util.Locale
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Builds an in-memory preview and applies only the explicitly selected study items. */
object SharedStudy {
    const val MAX_LENGTH = 2_000
    const val SENTENCES_ISLAND_ID = "shared-sentences"
    private const val MAX_ISLANDS = 300
    private const val MAX_LINES = 5_000
    private const val MAX_TOKENS = 50
    private val link = Regex("(?:https?://|www\\.)\\S+", RegexOption.IGNORE_CASE)
    private val lineBreaks = Regex("[\\r\\n\\u2028\\u2029]+")
    private val kana = Regex("[\\p{sc=Hiragana}\\p{sc=Katakana}ー・]+")

    sealed interface Input {
        data class Text(val source: String) : Input
        data object Unsupported : Input
        data object TooLong : Input
    }

    fun input(action: String?, mimeType: String?, raw: CharSequence?): Input {
        if (action != "android.intent.action.SEND" || mimeType != "text/plain" || raw == null) return Input.Unsupported
        if (raw.length > MAX_LENGTH) return Input.TooLong
        val source = raw.toString()
        if (source.any { Character.isISOControl(it) && it !in "\t\r\n" }) return Input.Unsupported
        if (link.matches(source.trim()) || !hasJapanese(source)) return Input.Unsupported
        return Input.Text(source)
    }

    data class Draft(val source: String, val sentences: List<Sentence>)
    class Sentence internal constructor(
        val start: Int,
        val text: String,
        val words: List<Word>,
        internal val tokens: List<SentenceToken>,
    ) {
        val canSave: Boolean get() = tokens.isNotEmpty()
    }

    /** Offsets are UTF-16 positions in [Draft.source], including for inflected surface forms. */
    data class Word(val start: Int, val end: Int, val written: String, val reading: String, val gloss: String)
    internal data class SentenceToken(val text: String, val reading: String, val gloss: String)

    fun draft(source: String, analyzed: List<AnalysisSpan>): Draft {
        val boundaries = sortedSetOf(0, source.length)
        val breaks = BreakIterator.getSentenceInstance(Locale.JAPANESE).apply { setText(source) }
        var end = breaks.first()
        while (end != BreakIterator.DONE) {
            boundaries += end
            end = breaks.next()
        }
        lineBreaks.findAll(source).forEach { boundaries += it.range.first }
        val sentences = boundaries.zipWithNext().mapNotNull { (left, right) ->
            val segment = source.substring(left, right)
            val text = segment.trim()
            if (!hasJapanese(text)) return@mapNotNull null
            val start = left + segment.indexOf(text)
            val spans = analyzed.filter { !it.grammarPhrase && it.start >= start && it.end <= start + text.length }
            Sentence(start, text, spans.mapNotNull(::word), sentenceTokens(spans))
        }
        return Draft(source, sentences)
    }

    data class SaveResult(val added: Int, val duplicates: Int)
    data class Saved(val state: UserState, val result: SaveResult)

    fun save(state: UserState, draft: Draft, sentenceStarts: Set<Int>, wordStarts: Set<Int>, idSeed: String): Saved {
        var next = state
        var added = 0
        var duplicates = 0
        for (sentence in draft.sentences) {
            if (sentence.canSave && sentence.start in sentenceStarts) {
                val saved = saveSentence(next, sentence, "$idSeed-${sentence.start}")
                if (saved === next) duplicates++ else added++
                next = saved
            }
            for (word in sentence.words) {
                if (word.start !in wordStarts) continue
                val saved = WordIslands.save(next, WordToSave(word.written, word.reading, word.gloss), "$idSeed-${word.start}").state
                if (saved === next) duplicates++ else added++
                next = saved
            }
        }
        return Saved(next, SaveResult(added, duplicates))
    }

    private fun word(span: AnalysisSpan): Word? {
        val entry = span.entry ?: return null
        val gloss = entry.senses.firstNotNullOfOrNull(::safeGloss) ?: return null
        val reading = usableReading(entry.reading) ?: usableReading(entry.written) ?: return null
        return Word(span.start, span.end, entry.written, reading, gloss)
    }

    private fun sentenceTokens(spans: List<AnalysisSpan>): List<SentenceToken> {
        val japanese = spans.filter { hasJapanese(it.text) }
        if (japanese.size !in 1..MAX_TOKENS) return emptyList()
        return japanese.map { span ->
            val reading = usableReading(span.reading) ?: usableReading(span.text)
                ?: span.entry?.reading?.takeIf { span.base == span.text }?.let(::usableReading)
                ?: return emptyList()
            SentenceToken(span.text, reading, safeGloss(span.meaning).orEmpty())
        }
    }

    private fun saveSentence(state: UserState, sentence: Sentence, idSeed: String): UserState {
        val key = sentenceKey(sentence.text)
        if (state.customSentences.any {
            it.str("islandId") == SENTENCES_ISLAND_ID && it.str("ttsText")?.let(::sentenceKey) == key
        }) return state
        if (state.customSentences.size >= MAX_LINES) throw BackupException("You have reached the limit of 5,000 personal lines.")
        val islands = if (state.customIslands.any { it.str("id") == SENTENCES_ISLAND_ID }) state.customIslands else {
            if (state.customIslands.size >= MAX_ISLANDS) throw BackupException("You have reached the limit of 300 personal islands.")
            state.customIslands + buildJsonObject {
                put("id", SENTENCES_ISLAND_ID)
                put("name", "Shared sentences")
                put("kana", "シェアした ぶん")
                put("description", "Sentences you saved from shared text.")
                put("icon", "leaf")
                put("color", "#a0b5df")
                put("track", "personal")
                put("level", "Mixed")
                put("category", "Study")
            }
        }
        val practice = IslandBuilder.practice(listOf(sentence.tokens.map { it.reading })).single()
        val raw = buildJsonObject {
            put("id", "shared-$idSeed")
            put("islandId", SENTENCES_ISLAND_ID)
            put("english", "")
            put("ttsText", sentence.text)
            put("blankIndex", practice.blankIndex)
            put("distractors", JsonArray(practice.distractors.map(::JsonPrimitive)))
            put("tokens", JsonArray(sentence.tokens.map { token ->
                buildJsonObject {
                    put("kana", token.reading)
                    put("romaji", Romanise(token.reading).take(300))
                    put("pos", "word")
                    put("meaning", token.gloss)
                    put("tts", token.text)
                }
            }))
        }
        val line = WebNormaliser.validateSentence(raw, setOf(SENTENCES_ISLAND_ID), state.customSentences.mapNotNull { it.str("id") }.toHashSet())
        return state.copy(customIslands = islands, customSentences = state.customSentences + line)
    }

    private fun sentenceKey(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFKC)
        .trim().replace(Regex("[。.!?]+$"), "")

    private fun usableReading(value: String?): String? =
        value?.let(JapaneseText::fold)?.takeIf { it.length <= 250 && kana.matches(it) }

    private fun safeGloss(value: String?): String? =
        value?.trim()?.takeIf { it.isNotEmpty() && it.length <= 500 && !JapaneseText.hasHan(it) && '<' !in it && '>' !in it }

    private fun hasJapanese(text: String): Boolean = text.codePoints().anyMatch {
        when (Character.UnicodeScript.of(it)) {
            Character.UnicodeScript.HIRAGANA, Character.UnicodeScript.KATAKANA, Character.UnicodeScript.HAN -> true
            else -> false
        }
    }
}
