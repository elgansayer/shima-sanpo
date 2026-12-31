package com.elgansayer.shimasanpo.explain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.InputStream

/** Original CC0 teaching material, kept visibly distinct from dictionary records. */
data class TeachingExample(val japanese: String, val meaning: String)
data class JapaneseTeachingNote(
    val id: String,
    val kind: String,
    val pattern: String,
    val title: String,
    val explanation: String,
    val partsOfSpeech: String?,
    val formation: String?,
    val contrast: String?,
    val examples: List<TeachingExample>,
)

object JapaneseTeachingNotes {
    fun load(stream: InputStream): List<JapaneseTeachingNote> = stream.use { input ->
        val root = Json.parseToJsonElement(input.readBytes().decodeToString()).jsonObject
        require(root["schemaVersion"]?.jsonPrimitive?.content == "1") { "Unsupported Japanese teaching notes" }
        root.getValue("entries").jsonArray.mapNotNull { element ->
            runCatching {
                val item = element.jsonObject
                JapaneseTeachingNote(
                    id = item.getValue("id").jsonPrimitive.content,
                    kind = item.getValue("kind").jsonPrimitive.content,
                    pattern = item[itemKey(item, "pattern", "headword")]!!.jsonPrimitive.content,
                    title = item["title"]?.jsonPrimitive?.content ?: item["headword"]?.jsonPrimitive?.content ?: item.getValue("pattern").jsonPrimitive.content,
                    explanation = item.getValue("explanation").jsonPrimitive.content,
                    partsOfSpeech = item["pos"]?.jsonPrimitive?.content,
                    formation = item["formation"]?.jsonPrimitive?.content,
                    contrast = item["contrast"]?.jsonPrimitive?.content,
                    examples = item["examples"]?.jsonArray.orEmpty().map { ex -> ex.jsonObject.let { TeachingExample(it.getValue("ja").jsonPrimitive.content, it.getValue("en").jsonPrimitive.content) } },
                )
            }.getOrNull()
        }
    }

    private fun itemKey(item: kotlinx.serialization.json.JsonObject, preferred: String, fallback: String) = if (item[preferred] != null) preferred else fallback
}
