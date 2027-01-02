package com.elgansayer.shimasanpo.core.words

import com.elgansayer.shimasanpo.core.time.Days
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class DailyQuizOutcome { CORRECT, MISSED, SKIPPED }

data class DailyQuizItem(val wordId: String, val skill: Skill, val outcome: DailyQuizOutcome)

data class DailyQuizSummary(val day: String, val level: String, val items: List<DailyQuizItem>)

/** One local review summary and the dates on which the learner finished a scored round. */
data class DailyQuizHistory(val latest: DailyQuizSummary? = null, val practiceDays: Set<String> = emptySet()) {
    fun summary(today: String): DailyQuizSummary? = latest?.takeIf { it.day == today }

    fun record(summary: DailyQuizSummary): DailyQuizHistory = copy(
        latest = summary,
        practiceDays = if (summary.items.any { it.outcome != DailyQuizOutcome.SKIPPED }) practiceDays + summary.day else practiceDays,
    )

    fun recordRetry(summary: DailyQuizSummary): DailyQuizHistory {
        val previous = latest?.takeIf { it.day == summary.day && it.level == summary.level } ?: return this
        val items = previous.items.map { item ->
            if (item.outcome != DailyQuizOutcome.MISSED) item else summary.items.firstOrNull {
                it.wordId == item.wordId && it.skill == item.skill && it.outcome != DailyQuizOutcome.SKIPPED
            } ?: item
        }
        return copy(latest = previous.copy(items = items))
    }

    /** Keep yesterday's streak visible until the learner has had the chance to practise today. */
    fun streak(today: String): Int {
        if (!Days.isDate(today)) return 0
        var day = if (today in practiceDays) today else Days.add(today, -1)
        var length = 0
        while (day in practiceDays) {
            length++
            day = Days.add(day, -1)
        }
        return length
    }

    fun toJson(): JsonObject = buildJsonObject {
        put("practiceDays", JsonArray(practiceDays.sorted().map(::JsonPrimitive)))
        latest?.let { summary ->
            put("latest", buildJsonObject {
                put("day", summary.day)
                put("level", summary.level)
                put("items", JsonArray(summary.items.map { item ->
                    JsonArray(listOf(item.wordId, item.skill.key, item.outcome.name).map(::JsonPrimitive))
                }))
            })
        }
    }

    companion object {
        fun from(json: JsonObject?): DailyQuizHistory {
            val days = (json?.get("practiceDays") as? JsonArray).orEmpty().mapNotNull { it.string() }
                .filter(Days::isDate).toSet()
            val latest = (json?.get("latest") as? JsonObject)?.let(::readSummary)
            return DailyQuizHistory(latest, days)
        }

        private fun readSummary(json: JsonObject): DailyQuizSummary? {
            val day = json["day"].string()?.takeIf(Days::isDate) ?: return null
            val level = json["level"].string()?.takeIf { it in setOf("all", "N5", "N4", "N3", "N2") } ?: return null
            val items = (json["items"] as? JsonArray).orEmpty().take(Vocabulary.DAILY_QUESTIONS).mapNotNull { item ->
                val fields = item as? JsonArray ?: return@mapNotNull null
                val wordId = fields.getOrNull(0).string()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val skill = Skill.entries.firstOrNull { it.key == fields.getOrNull(1).string() } ?: return@mapNotNull null
                val outcome = DailyQuizOutcome.entries.firstOrNull { it.name == fields.getOrNull(2).string() } ?: return@mapNotNull null
                DailyQuizItem(wordId, skill, outcome)
            }.distinctBy { it.wordId }
            return DailyQuizSummary(day, level, items).takeIf { items.isNotEmpty() }
        }

        private fun kotlinx.serialization.json.JsonElement?.string(): String? =
            (this as? JsonPrimitive)?.takeIf { it.isString }?.content
    }
}
