package com.elgansayer.shimasanpo.core.analysis

import com.atilika.kuromoji.ipadic.Tokenizer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.io.BufferedReader
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

/** Source of a gloss, kept explicit so generated interpretations never look like dictionary facts. */
enum class GlossSource { DICTIONARY, RULE, UNKNOWN }

/** A dictionary record normalized from an offline pack. */
data class DictionaryEntry(
    val written: String,
    val reading: String = "",
    val senses: List<String>,
    val partsOfSpeech: List<String> = emptyList(),
    val language: String = "en",
    val examples: List<String> = emptyList(),
    val forms: List<String> = emptyList(),
    val sourceUrl: String? = null,
    val sourceName: String? = null,
    val licence: String? = null,
)

data class OfflineDictionaryPack(
    val studyLanguage: String,
    val meaningLanguage: String,
    val entries: List<DictionaryEntry>,
    val sourceName: String,
    val sourceUrl: String,
    val licence: String,
    val licenceUrl: String,
) {
    private val byForm = entries.flatMap { entry -> (listOf(entry.written) + entry.forms).map { it.lowercase() to entry } }.toMap()
    fun lookup(form: String): DictionaryEntry? = byForm[form.lowercase()]
}

/** Reads the compact JSONL format used by the optional, English-gloss Kaikki packs. */
object KaikkiPackReader {
    fun readGzip(stream: InputStream, studyLanguage: String, section: String, maxInflatedBytes: Long = 64L * 1024 * 1024): OfflineDictionaryPack {
        val entries = ArrayList<DictionaryEntry>()
        forEachGzip(stream, studyLanguage, section, maxInflatedBytes) { entries += it }
        return OfflineDictionaryPack(studyLanguage, "en", entries, "Kaikki / English Wiktionary", "https://kaikki.org/dictionary/$section/index.html", "CC-BY-SA-4.0", "https://creativecommons.org/licenses/by-sa/4.0/")
    }

    /** Parses each row immediately so Android can build an indexed on-disk pack without retaining the dump. */
    fun forEachGzip(stream: InputStream, studyLanguage: String, section: String, maxInflatedBytes: Long = 64L * 1024 * 1024, consume: (DictionaryEntry) -> Unit): Int {
        require(studyLanguage in sections && sections[studyLanguage] == section) { "No local dictionary pack is available for $studyLanguage" }
        var count = 0
        var inflated = 0L
        GZIPInputStream(stream).use { gzip ->
            BufferedReader(InputStreamReader(gzip, Charsets.UTF_8)).useLines { lines ->
                lines.forEach { line ->
                    inflated += line.toByteArray(Charsets.UTF_8).size + 1
                    require(inflated <= maxInflatedBytes) { "Dictionary pack exceeded its expanded size limit" }
                    require(line.length <= 16_384) { "Dictionary pack record is too large" }
                    if (line.isBlank()) return@forEach
                    val root = Json.parseToJsonElement(line).jsonObject
                    val word = root.string("w")?.takeIf { it.isNotBlank() } ?: return@forEach
                    val pos = root.string("p").orEmpty()
                    val forms = root["f"]?.jsonArray.orEmpty().mapNotNull { it.jsonPrimitive.contentOrNull }.distinct().take(8)
                    val senses = root["s"]?.jsonArray.orEmpty().flatMap { sense ->
                        (sense as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
                    }.filter { it.isNotBlank() }.distinct().take(4)
                    if (senses.isEmpty()) return@forEach
                    val encoded = java.net.URLEncoder.encode(word.replace(' ', '_'), "UTF-8").replace("+", "%20")
                    val url = "https://en.wiktionary.org/wiki/$encoded#$section"
                    consume(DictionaryEntry(word, senses = senses, partsOfSpeech = listOf(pos).filter { it.isNotBlank() }, language = "en", forms = forms, sourceUrl = url, sourceName = "Kaikki / English Wiktionary", licence = "CC-BY-SA-4.0"))
                    count++
                    require(count <= 200_000) { "Dictionary pack has too many entries" }
                }
            }
        }
        return count
    }

    private val sections = mapOf(
        "fr" to "French", "es" to "Spanish", "de" to "German",
        "pt" to "Portuguese", "it" to "Italian", "nl" to "Dutch",
    )
    private fun JsonObject.string(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull
}

/** A selectable source span, in JVM UTF-16 offsets, retaining every original character. */
data class AnalysisSpan(
    val start: Int,
    val end: Int,
    val text: String,
    val base: String = text,
    val reading: String? = null,
    val meaning: String? = null,
    val source: GlossSource = GlossSource.UNKNOWN,
    val partsOfSpeech: List<String> = emptyList(),
    val conjugation: String? = null,
    val grammarPhrase: Boolean = false,
    val entry: DictionaryEntry? = null,
)

/** Local Japanese segmentation and dictionary lookup. Unknown words and punctuation remain selectable. */
class JapaneseSentenceAnalyzer(entries: Collection<DictionaryEntry>, private val version: String = "jmdict-1") {
    private val tokenizer = Tokenizer()
    private val byWritten = entries.groupBy { it.written }
    private val byReading = entries.filter { it.reading.isNotEmpty() }.groupBy { hiragana(it.reading) }

    /** Spelling matches take precedence, followed by homophones when queried by reading. */
    fun lookupWord(word: String): List<DictionaryEntry> =
        (byWritten[word].orEmpty() + byReading[hiragana(word)].orEmpty()).distinct()

    fun analyze(sentence: String): List<AnalysisSpan> {
        if (sentence.isEmpty()) return emptyList()
        val out = ArrayList<AnalysisSpan>()
        var offset = 0
        tokenizer.tokenize(sentence).forEach { token ->
            val surface = token.surface
            val start = sentence.indexOf(surface, offset).takeIf { it >= 0 } ?: offset
            val end = (start + surface.length).coerceAtMost(sentence.length)
            offset = end
            val base = token.baseForm.takeUnless { it == "*" } ?: surface
            val reading = token.reading.takeUnless { it == "*" }
            val pos = listOf(token.partOfSpeechLevel1, token.partOfSpeechLevel2, token.partOfSpeechLevel3)
                .filter { it != "*" }
            val particles = setOf("助詞", "記号")
            val exact = (byWritten[base].orEmpty() + byWritten[surface].orEmpty()).distinct()
            val isProperName = pos.any { it == "固有名詞" }
            val isParticle = pos.firstOrNull() in particles
            val entry = if (isParticle) null else exact.firstOrNull() ?: reading?.takeIf { !isProperName && surface.none { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.HAN } }
                ?.let { key -> byReading[hiragana(key)].orEmpty().firstOrNull { hiragana(it.reading) == hiragana(key) } }
            val localGrammar = GRAMMAR[base] ?: GRAMMAR[surface]
            val meaning = entry?.senses?.firstOrNull() ?: localGrammar
            val conjugation = if (base != surface && pos.firstOrNull() in setOf("動詞", "形容詞", "助動詞")) "$surface → $base" else null
            out += AnalysisSpan(start, end, surface, base, reading, meaning, when { entry != null -> GlossSource.DICTIONARY; localGrammar != null -> GlossSource.RULE; else -> GlossSource.UNKNOWN }, pos, conjugation, entry = entry)
        }
        return withGrammarPhrases(out)
    }

    private fun withGrammarPhrases(words: List<AnalysisSpan>): List<AnalysisSpan> {
        val phrases = listOf("なければならない", "てしまう", "てから", "でから", "ている", "という", "たら", "なら", "ても", "て", "ね")
        val additions = buildList {
            words.forEachIndexed { index, first ->
                if (first.text.isBlank() || first.text.none(Character::isLetterOrDigit)) return@forEachIndexed
                if (first.partsOfSpeech.none { it in setOf("助詞", "助動詞") }) return@forEachIndexed
                if (first.text in setOf("て", "で", "たら", "ても", "てから", "でから", "ている", "てしまう")) {
                    val prior = words.getOrNull(index - 1) ?: return@forEachIndexed
                    if (prior.end != first.start || prior.partsOfSpeech.none { it == "動詞" || it == "形容詞" }) return@forEachIndexed
                }
                val joined = StringBuilder()
                for (endIndex in index until minOf(words.size, index + 8)) {
                    val part = words[endIndex]
                    if (part.start != first.start + joined.length) break
                    joined.append(part.text)
                    val value = joined.toString()
                    if (value in phrases) add(AnalysisSpan(first.start, part.end, value, value, null, GRAMMAR[value], GlossSource.RULE, listOf("grammar"), grammarPhrase = true))
                    if (phrases.none { it.startsWith(value) }) break
                }
            }
        }
        return (words + additions).sortedWith(compareBy<AnalysisSpan> { it.start }.thenByDescending { it.end - it.start })
    }

    companion object {
        const val ANALYSIS_VERSION = "ja-local-2"
        private val GRAMMAR = mapOf("は" to "topic marker", "が" to "subject or contrast", "を" to "object marker", "に" to "destination, time or recipient", "で" to "place of action or means", "と" to "and, with or quotation", "も" to "also, too", "ね" to "seeks shared understanding", "から" to "from; because", "まで" to "until", "て" to "joins actions; can make a request", "てから" to "after doing", "でから" to "after doing", "たら" to "if; when", "なら" to "if; as for", "ても" to "even if", "ている" to "ongoing action or state", "てしまう" to "completion or regret", "なければならない" to "must; have to", "という" to "called; that")
        private fun hiragana(value: String) = buildString { value.forEach { append(if (it in 'ァ'..'ヶ') it - 0x60 else it) } }

        /** Opens the compact JMdict JSONL gzip pack; ownership of [stream] passes to this call. */
        fun fromJmdictGzip(stream: InputStream, version: String = ANALYSIS_VERSION): JapaneseSentenceAnalyzer {
            val entries = ArrayList<DictionaryEntry>()
            val buffered = BufferedInputStream(stream)
            buffered.mark(2)
            val first = buffered.read()
            val second = buffered.read()
            buffered.reset()
            val records = if (first == 0x1f && second == 0x8b) GZIPInputStream(buffered) else buffered
            records.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).useLines { lines ->
                    lines.forEach { line ->
                        val root = Json.parseToJsonElement(line).jsonObject
                        val spellings = root.stringArray("k")
                        val readings = root.stringArray("r")
                        val senses = root["s"]?.jsonArray.orEmpty().flatMap { sense ->
                            sense.jsonObject.stringArray("g")
                        }
                        val pos = root["s"]?.jsonArray.orEmpty().flatMap { sense ->
                            sense.jsonObject.stringArray("p")
                        }.distinct()
                        if (senses.isNotEmpty()) {
                            val forms = if (spellings.isEmpty()) readings else spellings
                            forms.forEach { written ->
                                val reading = readings.firstOrNull().orEmpty()
                                entries += DictionaryEntry(written, reading, senses.distinct(), pos, "en", sourceUrl = "https://www.edrdg.org/jmdict/j_jmdict.html", sourceName = "JMdict / EDRDG", licence = "CC-BY-SA-4.0")
                            }
                        }
                    }
                }
            }
            return JapaneseSentenceAnalyzer(entries, version)
        }

        private fun JsonObject.stringArray(name: String): List<String> = (this[name] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()
    }
}
