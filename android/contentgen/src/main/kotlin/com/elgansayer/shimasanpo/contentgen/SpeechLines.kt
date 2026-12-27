package com.elgansayer.shimasanpo.contentgen

import com.elgansayer.shimasanpo.core.content.JsonCourseCatalog
import com.elgansayer.shimasanpo.core.content.RiJson
import com.elgansayer.shimasanpo.core.course.CourseBook
import com.elgansayer.shimasanpo.core.exams.PaperBank
import com.elgansayer.shimasanpo.core.offline.OfflineCatalog
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.core.words.KanjiIndex
import com.elgansayer.shimasanpo.core.words.VocabWord
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/**
 * Writes every Japanese text the app speaks from its content, one file per level, for
 * tools/voice-packs/build.py: an object of each text and, for a course line or word, its kana.
 * Usage: SpeechLines <dataDir> <outDir>.
 */
fun main(args: Array<String>) {
    require(args.size == 2) { "usage: SpeechLines <dataDir> <outDir>" }
    fun json(name: String) = RiJson.parseToJsonElement(File(args[0], "$name.json").readText())
    fun words(name: String) = json(name).jsonArray.map { row -> row.jsonArray.map { it.jsonPrimitive.content }.let { VocabWord(it[0], it[1], it[2], it[3]) } }

    val bookJson = json("book").jsonObject
    val course = JsonCourseCatalog(bookJson, json("legacy").jsonObject)
    val book = CourseBook.from(course, bookJson["exams"]!!.jsonObject, bookJson["syllabary"]!!.jsonArray)
    val all = words("words") + words("extra_words")
    // Lines and papers only feed the examples of a kanji, which are not spoken from here.
    val kanji = KanjiIndex(json("characters").jsonObject.mapValues { it.value.jsonPrimitive.content }, all, emptyList(), emptyMap(), book.levels)
    val catalog = OfflineCatalog(book, course::builtinLines, all, kanji, PaperBank.of(json("papers").jsonObject))
    // A word on its own can have two readings (家: いえ, うち). It gets the one the course uses most.
    val kana = course.allSentences.flatMap { course.builtinLines(it.islandId) }.distinctBy { it.id }.flatMap { it.tokens }
        .filter { it.tts.isNotBlank() }.groupBy({ it.tts }, { it.kana })
        .mapValues { (_, readings) -> readings.groupingBy { it }.eachCount().maxBy { it.value }.key } +
        course.allSentences.associate { it.ttsText to it.kana }

    val out = File(args[1]).apply { mkdirs() }
    for (level in book.levels) {
        val texts = catalog.level(level).filter { it.lang == Lang.JA }.map { it.text }
        File(out, "$level.json").writeText(RiJson.encodeToString(JsonObject.serializer(), JsonObject(texts.associateWith { JsonPrimitive(kana[it].orEmpty()) })))
        println("$level: ${texts.size} lines, ${texts.sumOf { it.length }} characters")
    }
}
