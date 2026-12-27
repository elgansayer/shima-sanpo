package com.elgansayer.shimasanpo.core.translate

import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.ai.AiText
import com.elgansayer.shimasanpo.core.walk.Lang
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import java.io.File

/**
 * One text in both languages. [japanese] is ordinary Japanese, which is what a voice reads.
 * [kana] is its reading with a space between words, or null when it is not known for certain.
 */
data class Translation(val japanese: String, val kana: String?, val english: String, val note: String = "")

/** Rules for the learner's text before it goes to any translator. */
object TranslationInput {
    const val MAX = 1000

    /** Japanese text goes to English and everything else to Japanese, so nobody has to choose. */
    fun target(text: String): Lang = if (JAPANESE.containsMatchIn(text)) Lang.EN else Lang.JA

    fun check(text: String): String {
        val t = AiText.jsTrim(text)
        if (t.isEmpty()) throw AiFailure("Say or type something first.", AiFailure.Kind.INPUT)
        if (t.length > MAX) throw AiFailure("Translate up to $MAX characters at a time.", AiFailure.Kind.INPUT)
        return t
    }

    private val JAPANESE = Regex("[\\p{sc=Han}\\p{sc=Hiragana}\\p{sc=Katakana}]")
}

/**
 * Translations this phone already has, so that nobody pays or waits twice for the same text. Kept
 * in one small file that is not backed up; the oldest unused entries go first.
 */
class TranslationCache(private val file: File, private val max: Int = 2000) {
    private var loaded: LinkedHashMap<String, Translation>? = null

    @Synchronized
    fun get(key: String): Translation? {
        val all = entries()
        // Taken out and put back, so that it counts as the newest.
        return all.remove(key)?.also { all[key] = it }
    }

    @Synchronized
    fun put(key: String, value: Translation) {
        val all = entries()
        all.remove(key)
        all[key] = value
        while (all.size > max) all.remove(all.keys.first())
        val json = buildJsonArray {
            all.forEach { (k, t) ->
                add(buildJsonArray { listOf(k, t.japanese, t.kana, t.english, t.note).forEach { add(if (it == null) JsonNull else JsonPrimitive(it)) } })
            }
        }
        // Losing the file only means asking again.
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            tmp.writeText(json.toString())
            if (!tmp.renameTo(file)) tmp.delete()
        }
    }

    @Synchronized
    fun clear() {
        loaded = LinkedHashMap()
        file.delete()
    }

    private fun entries(): LinkedHashMap<String, Translation> = loaded ?: LinkedHashMap<String, Translation>().also { map ->
        loaded = map
        runCatching {
            if (file.exists()) (Json.parseToJsonElement(file.readText()) as JsonArray).forEach { row ->
                val f = (row as JsonArray).map { v -> (v as? JsonPrimitive)?.takeIf { it.isString }?.content }
                map[f[0]!!] = Translation(f[1]!!, f[2], f[3]!!, f[4]!!)
            }
        }
    }
}
