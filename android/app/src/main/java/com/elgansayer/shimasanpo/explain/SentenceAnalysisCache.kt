package com.elgansayer.shimasanpo.explain

import com.elgansayer.shimasanpo.core.analysis.AnalysisSpan
import com.elgansayer.shimasanpo.core.analysis.DictionaryEntry
import com.elgansayer.shimasanpo.core.analysis.GlossSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.security.MessageDigest

/** Disposable local token cache keyed by sentence, language pair, and analysis version. */
class SentenceAnalysisCache(private val file: File) {
    suspend fun get(sentence: String, studyLanguage: String, meaningLanguage: String, version: String): List<AnalysisSpan>? = withContext(Dispatchers.IO) {
        runCatching {
            val root = Json.parseToJsonElement(file.readText()).jsonObject
            val spans = root[key(sentence, studyLanguage, meaningLanguage, version)]?.jsonArray?.map(::decode) ?: return@runCatching null
            spans.takeIf { values -> values.all { it.start >= 0 && it.end <= sentence.length && it.end > it.start && sentence.substring(it.start, it.end) == it.text } }
        }.getOrNull()
    }

    suspend fun put(sentence: String, studyLanguage: String, meaningLanguage: String, version: String, spans: List<AnalysisSpan>) = withContext(Dispatchers.IO) {
        synchronized(this@SentenceAnalysisCache) {
            runCatching {
                val entries = if (file.isFile) Json.parseToJsonElement(file.readText()).jsonObject.toList().takeLast(199).associate { it.first to it.second }.toMutableMap() else mutableMapOf()
                entries[key(sentence, studyLanguage, meaningLanguage, version)] = buildJsonArray { spans.forEach { add(encode(it)) } }
                file.parentFile?.mkdirs()
                val tmp = File(file.parentFile, file.name + ".part")
                tmp.writeText(JsonObject(entries).toString())
                if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
            }
        }
    }

    private fun encode(span: AnalysisSpan) = buildJsonObject {
        put("start", span.start); put("end", span.end); put("text", span.text); put("base", span.base)
        put("reading", span.reading); put("meaning", span.meaning); put("source", span.source.name)
        put("pos", buildJsonArray { span.partsOfSpeech.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
        put("conjugation", span.conjugation); put("grammarPhrase", span.grammarPhrase)
        span.entry?.let { entry -> put("entry", buildJsonObject {
            put("written", entry.written); put("reading", entry.reading); put("senses", buildJsonArray { entry.senses.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
            put("pos", buildJsonArray { entry.partsOfSpeech.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }); put("language", entry.language)
            put("examples", buildJsonArray { entry.examples.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } }); put("forms", buildJsonArray { entry.forms.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) } })
            put("sourceUrl", entry.sourceUrl); put("sourceName", entry.sourceName); put("licence", entry.licence)
        }) }
    }

    private fun decode(value: kotlinx.serialization.json.JsonElement): AnalysisSpan {
        val obj = value.jsonObject
        fun string(key: String) = obj[key]?.jsonPrimitive?.contentOrNull
        fun strings(key: String) = obj[key]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
        val entry = obj["entry"]?.takeUnless { it == JsonNull }?.jsonObject?.let { item ->
            DictionaryEntry(item.getValue("written").jsonPrimitive.content, item["reading"]?.jsonPrimitive?.content.orEmpty(), item["senses"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(), item["pos"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(), item["language"]?.jsonPrimitive?.content ?: "en", item["examples"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(), item["forms"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty(), item["sourceUrl"]?.jsonPrimitive?.contentOrNull, item["sourceName"]?.jsonPrimitive?.contentOrNull, item["licence"]?.jsonPrimitive?.contentOrNull)
        }
        return AnalysisSpan(obj.getValue("start").jsonPrimitive.content.toInt(), obj.getValue("end").jsonPrimitive.content.toInt(), obj.getValue("text").jsonPrimitive.content, string("base").orEmpty(), string("reading"), string("meaning"), string("source")?.let { GlossSource.valueOf(it) } ?: GlossSource.UNKNOWN, strings("pos"), string("conjugation"), obj["grammarPhrase"]?.jsonPrimitive?.content == "true", entry)
    }

    private fun key(sentence: String, study: String, meaning: String, version: String): String =
        MessageDigest.getInstance("SHA-256").digest("$version\u0000$study\u0000$meaning\u0000$sentence".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}
