package com.elgansayer.shimasanpo.core.words

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.io.BufferedInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

data class DictionaryWord(val id: String, val written: String, val reading: String, val glosses: List<String>)
data class WordOpposite(val word: DictionaryWord, val sense: String, val sourceId: String)
data class DictionaryDetail(val id: String, val counters: List<String>, val opposites: List<WordOpposite>)
data class KanjiDetail(val meanings: List<String>, val on: List<String>, val kun: List<String>)

/** Offline JMdict relationships resolved by source entry, spelling, reading and sense. */
class WordDetails(words: InputStream, characters: InputStream) {
    private data class Reference(val id: String, val sense: Int?, val written: String?, val reading: String?)
    private data class Sense(
        val number: Int, val glosses: List<String>, val counter: Boolean, val opposites: List<Reference>,
        val spellings: List<String>, val readings: List<String>,
    ) {
        fun applies(written: String, reading: String): Boolean =
            (spellings.isEmpty() || written in spellings) && (readings.isEmpty() || reading in readings)
    }

    private data class Entry(
        val id: String, val spellings: List<String>, val readings: List<String>,
        val restrictedReadings: Map<String, List<String>>, val senses: List<Sense>,
    ) {
        fun forms() = sequence {
            for (reading in readings) {
                val forms = restrictedReadings[reading] ?: spellings
                for (written in forms.ifEmpty { listOf(reading) }) yield(written to reading)
            }
        }
    }

    private val entries = readRecords(words) { row ->
        val id = checkNotNull(row.string("h"))
        val senses = row.objects("s").mapIndexed { index, sense ->
            Sense(
                sense.number("i") ?: index + 1, sense.strings("g"), "ctr" in sense.strings("p"),
                sense.objects("a").mapNotNull { target ->
                    target.string("h")?.let { Reference(it, target.number("i"), target.string("k"), target.string("r")) }
                },
                sense.strings("k"), sense.strings("r"),
            )
        }
        id to Entry(
            id, row.strings("k"), row.strings("r"),
            (row["rk"] as? JsonObject).orEmpty().mapValues { (_, forms) -> (forms as? JsonArray).strings() }, senses,
        )
    }.toMap()
    private val bySpelling = entries.values.flatMap { entry ->
        entry.forms().map { (written, _) -> JapaneseText.fold(written) to entry }.distinct().toList()
    }.groupBy({ it.first }, { it.second })

    val kanji: Map<String, KanjiDetail> = readRecords(characters) { row ->
        checkNotNull(row.string("u")) to KanjiDetail(row.strings("m"), row.strings("o"), row.strings("k"))
    }.toMap()

    fun lookup(written: String, reading: String): List<DictionaryDetail> {
        val spellingKey = JapaneseText.fold(written)
        val readingKey = JapaneseText.fold(reading)
        if (spellingKey.isBlank() || readingKey.isBlank()) return emptyList()
        return bySpelling[spellingKey].orEmpty().mapNotNull { entry ->
            val forms = entry.forms().filter { (w, r) -> JapaneseText.fold(w) == spellingKey && JapaneseText.fold(r) == readingKey }.toList()
            if (forms.isEmpty()) return@mapNotNull null
            val senses = entry.senses.filter { sense -> forms.any { (w, r) -> sense.applies(w, r) } }
            val counters = senses.filter { it.counter }.flatMap { it.glosses }.distinct()
            val opposites = senses.flatMap { sense ->
                val gloss = sense.glosses.firstOrNull() ?: return@flatMap emptyList()
                sense.opposites.mapNotNull { target -> resolve(target)?.let { WordOpposite(it, gloss, entry.id) } }
            }.distinct()
            DictionaryDetail(entry.id, counters, opposites)
        }
    }

    private fun resolve(reference: Reference): DictionaryWord? {
        val entry = entries[reference.id] ?: return null
        val senses = entry.senses.filter { reference.sense == null || it.number == reference.sense }
        // A reference can identify a sense without specifying how its spelling is read.
        // Use the first reading in the source that meets all the reference and sense restrictions.
        val form = entry.forms().firstOrNull { (w, r) ->
            (reference.written == null || w == reference.written) &&
                (reference.reading == null || r == reference.reading) &&
                senses.any { it.applies(w, r) }
        } ?: return null
        val glosses = senses.filter { it.applies(form.first, form.second) }.flatMap { it.glosses }.distinct()
        if (glosses.isEmpty()) return null
        return DictionaryWord(entry.id, form.first, form.second, glosses.take(3))
    }
}

private fun JsonObject.string(name: String): String? = (get(name) as? JsonPrimitive)?.contentOrNull
private fun JsonObject.number(name: String): Int? = (get(name) as? JsonPrimitive)?.intOrNull
private fun JsonObject.objects(name: String): List<JsonObject> = (get(name) as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
private fun JsonObject.strings(name: String): List<String> = (get(name) as? JsonArray).strings()
private fun JsonArray?.strings(): List<String> = orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }

private fun <T> readRecords(stream: InputStream, row: (JsonObject) -> T): List<T> {
    val buffered = BufferedInputStream(stream)
    buffered.mark(2)
    val gzip = buffered.read() == 0x1f && buffered.read() == 0x8b
    buffered.reset()
    val records = if (gzip) GZIPInputStream(buffered) else buffered
    return records.bufferedReader().useLines { lines -> lines.map { row(Json.parseToJsonElement(it) as JsonObject) }.toList() }
}
