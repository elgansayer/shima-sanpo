package com.elgansayer.shimasanpo.data

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

data class PracticeProfile(val level: String = "", val goal: String = "", val minutes: Int = 0) {
    internal fun toJson() = buildJsonObject {
        put("level", level)
        put("goal", goal)
        put("minutes", minutes)
    }

    companion object {
        internal val LEVELS = listOf("", "beginner", "intermediate", "advanced", "n5", "n4", "n3", "n2")
        internal val GOALS = listOf("", "listening", "reading", "review")
        internal val MINUTES = listOf(0, 5, 10, 15, 30, 45, 60)

        internal fun fromJson(o: JsonObject?, base: PracticeProfile) = base.copy(
            level = (o?.get("level") as? JsonPrimitive)?.content?.takeIf { it in LEVELS } ?: base.level,
            goal = (o?.get("goal") as? JsonPrimitive)?.content?.takeIf { it in GOALS } ?: base.goal,
            minutes = (o?.get("minutes") as? JsonPrimitive)?.intOrNull?.takeIf { it in MINUTES } ?: base.minutes,
        )
    }
}
