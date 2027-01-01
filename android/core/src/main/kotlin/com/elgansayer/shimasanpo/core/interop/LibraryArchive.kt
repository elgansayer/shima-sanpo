package com.elgansayer.shimasanpo.core.interop

import com.elgansayer.shimasanpo.core.backup.WebNormaliser
import com.elgansayer.shimasanpo.core.progress.Progress
import com.elgansayer.shimasanpo.core.progress.ProgressRecord
import com.elgansayer.shimasanpo.core.progress.ProgressState
import kotlinx.serialization.json.*

/** Only authored material and study records travel. Never embed a downloaded course or device voice. */
data class LibraryArchive(val packs: List<StudyPack>, val reviews: Map<String, ProgressRecord>) {
    fun json() = buildJsonObject {
        put("format", FORMAT)
        put("version", 1)
        putJsonArray("packs") { packs.distinctBy { it.source }.forEach { add(it.source) } }
        putJsonObject("reviews") { reviews.forEach { (key, value) -> put(key, value.compactJson()) } }
    }

    companion object {
        const val FORMAT = "island-library"
        fun parse(root: JsonObject): LibraryArchive {
            require(root["format"] == JsonPrimitive(FORMAT) && root["version"] == JsonPrimitive(1))
            val packs = root.getValue("packs").jsonArray.map { StudyPack.read(it.toString()) }
            val reviews = root.getValue("reviews").jsonObject.mapValues { (key, value) ->
                require(key.length in 1..1024 && key.count { it == '/' } == 5)
                record(value.jsonObject)
            }
            return LibraryArchive(packs, reviews)
        }

        fun record(value: JsonObject): ProgressRecord {
            val raw = buildJsonObject { putJsonObject("records") { put("item", value) } }
            return WebNormaliser.normaliseProgress(raw, setOf("item"), emptyMap()).record("item")
        }
    }
}

/** Scheduler indices are temporary. Persist by island, origin, learning and meaning language. */
class StudyReviews(val island: StudyIsland, private val meaning: String) {
    val ids = island.items.indices.map { it.toString() }
    fun key(index: Int): String {
        val line = island.items[index]
        return "${island.key}/${line.key}/${line.forms.getValue("text").language}/${meaning.lowercase()}"
    }

    fun load(records: Map<String, ProgressRecord>) = ProgressState(
        records = island.items.indices.mapNotNull { i -> records[key(i)]?.let { ids[i] to it } }.toMap(),
    )

    fun grade(state: ProgressState, index: Int, correct: Boolean, day: String) =
        Progress.recordCheck(state, ids[index], correct, day, "recall", false)

    fun next(state: ProgressState, day: String, after: Int): Int {
        val start = (after + 1) % ids.size
        return Progress.rank(state, ids.drop(start) + ids.take(start), day).first().toInt()
    }
}
