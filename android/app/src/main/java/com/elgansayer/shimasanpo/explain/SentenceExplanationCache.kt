package com.elgansayer.shimasanpo.explain

import com.elgansayer.shimasanpo.core.ai.ExplanationPoint
import com.elgansayer.shimasanpo.core.ai.SentenceExplanation
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import android.util.AtomicFile
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CachedSentenceExplanation(val sentence: String, val suppliedMeaning: String?, val result: SentenceExplanation)

/** Disposable explanation cache. The key includes all source inputs and the parser version. */
class SentenceExplanationCache(private val file: File) {
    private val writeLock = synchronized(fileLocks) { fileLocks.getOrPut(file.absolutePath) { Any() } }

    suspend fun get(sentence: String, studyLanguage: String, meaningLanguage: String, suppliedMeaning: String?, context: String = ""): SentenceExplanation? = withContext(Dispatchers.IO) {
        runCatching {
            val key = key(sentence, studyLanguage, meaningLanguage, suppliedMeaning, context)
            val root = AtomicFile(file).openRead().bufferedReader(Charsets.UTF_8).use { Json.parseToJsonElement(it.readText()).jsonObject }
            decode(root[key]?.jsonObject)?.takeIf { explanation -> explanation.grammar.all { point -> point.sourceStart >= 0 && point.sourceEnd <= sentence.length && point.sourceEnd > point.sourceStart && sentence.substring(point.sourceStart, point.sourceEnd) == point.text } }
        }.getOrNull()
    }

    suspend fun put(sentence: String, studyLanguage: String, meaningLanguage: String, suppliedMeaning: String?, result: SentenceExplanation, context: String = "", retainEntries: Int = 100) =
        putBatch(studyLanguage, meaningLanguage, listOf(CachedSentenceExplanation(sentence, suppliedMeaning, result)), context, retainEntries)

    suspend fun putBatch(studyLanguage: String, meaningLanguage: String, entries: List<CachedSentenceExplanation>, context: String = "", retainEntries: Int = 100) = withContext(Dispatchers.IO + NonCancellable) {
        synchronized(writeLock) {
            runCatching {
                if (entries.isEmpty()) return@runCatching
                val atomic = AtomicFile(file)
                // A malformed disposable cache is a miss; the next valid write replaces it cleanly.
                val current = runCatching {
                    atomic.openRead().bufferedReader(Charsets.UTF_8).use { Json.parseToJsonElement(it.readText()).jsonObject.toMutableMap() }
                }.getOrDefault(mutableMapOf())
                val priorLimit = current[CAPACITY_KEY]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0
                val keep = maxOf(100, retainEntries, priorLimit)
                val bounded = current.filterKeys { it != CAPACITY_KEY }.toMutableMap()
                entries.forEach { item ->
                    val cacheKey = key(item.sentence, studyLanguage, meaningLanguage, item.suppliedMeaning, context)
                    bounded.remove(cacheKey)
                    bounded[cacheKey] = encode(item.result)
                }
                val trimmed = bounded.entries.toList().takeLast(keep).associate { it.key to it.value }.toMutableMap()
                trimmed[CAPACITY_KEY] = JsonPrimitive(keep)
                file.parentFile?.mkdirs()
                var stream: FileOutputStream? = null
                try {
                    stream = atomic.startWrite()
                    stream.write(JsonObjectBuilder.build(trimmed).toByteArray(Charsets.UTF_8))
                    atomic.finishWrite(stream)
                    stream = null
                } finally {
                    stream?.let(atomic::failWrite)
                }
            }
        }
    }

    private fun key(sentence: String, study: String, meaning: String, supplied: String?, context: String): String {
        val fields = listOf(VERSION, context, study, meaning, supplied.orEmpty(), sentence)
        val bytes = fields.joinToString(separator = "") { "${it.length}:$it" }.toByteArray(Charsets.UTF_8)
        return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }

    private fun encode(value: SentenceExplanation) = buildJsonObject {
        put("naturalMeaning", value.naturalMeaning); put("structure", value.structure)
        put("grammar", buildJsonArray { value.grammar.forEach { p -> add(buildJsonObject { put("text", p.text); put("explanation", p.explanation); put("sourceStart", p.sourceStart); put("sourceEnd", p.sourceEnd) }) } })
        value.register?.let { put("register", it) } ?: put("register", JsonNull)
        value.ambiguity?.let { put("ambiguity", it) } ?: put("ambiguity", JsonNull)
    }

    private fun decode(root: kotlinx.serialization.json.JsonObject?): SentenceExplanation? = runCatching {
        root ?: return null
        val grammar = root["grammar"]?.jsonArray?.map { item -> item.jsonObject.let { ExplanationPoint(it.getValue("text").jsonPrimitive.content, it.getValue("explanation").jsonPrimitive.content, it.getValue("sourceStart").jsonPrimitive.content.toInt(), it.getValue("sourceEnd").jsonPrimitive.content.toInt()) } } ?: return null
        SentenceExplanation(root.getValue("naturalMeaning").jsonPrimitive.content, root.getValue("structure").jsonPrimitive.content, grammar,
            root["register"]?.jsonPrimitive?.contentOrNull, root["ambiguity"]?.jsonPrimitive?.contentOrNull)
    }.getOrNull()

    companion object {
        const val VERSION = "sentence-explanation-v2"
        private const val CAPACITY_KEY = "__cacheCapacity"
        private val fileLocks = mutableMapOf<String, Any>()
    }
}

private object JsonObjectBuilder {
    fun build(fields: Map<String, kotlinx.serialization.json.JsonElement>): String = kotlinx.serialization.json.JsonObject(fields).toString()
}
