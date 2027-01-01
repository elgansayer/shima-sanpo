package com.elgansayer.shimasanpo.core.words

import com.elgansayer.shimasanpo.core.backup.BackupException
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.backup.WebNormaliser
import com.elgansayer.shimasanpo.core.builder.IslandBuilder
import com.elgansayer.shimasanpo.core.builder.Romanise
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.content.str
import com.elgansayer.shimasanpo.core.interop.IslandPack
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A word ready to be saved. [example] is the line it came from, in kana, with its meaning. */
data class WordToSave(
    val written: String, val kana: String, val meaning: String, val romaji: String = "", val pos: String = "word",
    val level: String = "", val example: String = "",
)

/**
 * Saved words and edits to personal islands. A saved word is an ordinary one-word line of a personal
 * island, so study, the Player, backups, island packs, Anki and the website all handle it already.
 */
object WordIslands {
    /** The island words are saved to unless the learner picks another one. */
    const val ID = "words-island"
    const val NAME = "Words island"
    private const val MAX_ISLANDS = 300
    private const val MAX_LINES = 5000

    /** Colours a personal island can take: the key the website stores, and its name. */
    val COLOURS = listOf(
        "#9dbb8d" to "Leaf", "#7fbdb6" to "Lagoon", "#a0b5df" to "Sky", "#c3a6dd" to "Wisteria",
        "#e59ab4" to "Blossom", "#d9ac72" to "Sand", "#d98a72" to "Clay", "#a9b0ab" to "Stone",
    )

    val CATEGORIES = listOf("Words", "Everyday", "Travel", "Food", "Work", "Study", "People", "Stories")

    /** Categories in use, with suggested categories first and custom categories in name order. */
    fun categories(islands: List<Island>): List<String> {
        val used = islands.mapNotNull { it.category }.toSet()
        return CATEGORIES.filter { it in used } + (used - CATEGORIES.toSet()).sorted()
    }

    data class Saved(val state: UserState, val islandId: String, val lineId: String)

    /** The saved line for this word on [islandId], or null. Spelling and reading must both match. */
    fun find(state: UserState, word: WordToSave, islandId: String = ID): String? {
        val kana = JapaneseText.fold(LineWords.bare(word.kana))
        val written = LineWords.bare(word.written).ifEmpty { LineWords.bare(word.kana) }
        return state.customSentences.firstOrNull { s ->
            val tokens = s["tokens"] as? JsonArray
            s.str("islandId") == islandId && tokens?.size == 1 &&
                JapaneseText.fold(LineWords.bare((tokens[0] as? JsonObject)?.str("kana").orEmpty())) == kana &&
                LineWords.bare(s.str("ttsText").orEmpty()) == written
        }?.str("id")
    }

    /** Saves [word] to [islandId]; the Words island is created on first use. Saving twice changes nothing. */
    fun save(state: UserState, word: WordToSave, idSeed: String, islandId: String = ID): Saved {
        find(state, word, islandId)?.let { return Saved(state, islandId, it) }
        if (state.customSentences.size >= MAX_LINES) throw BackupException("You have reached the limit of 5,000 personal lines.")
        val islands = when {
            state.customIslands.any { it.str("id") == islandId } -> state.customIslands
            islandId == ID -> withIsland(state, ID, NAME)
            else -> throw BackupException("That island is no longer there. Choose another one.")
        }
        val kana = LineWords.bare(word.kana).split(Regex("\\s+")).joinToString(" ")
        val written = LineWords.bare(word.written).ifEmpty { kana }
        val others = state.customSentences.filter { it.str("islandId") == islandId }
            .mapNotNull { ((it["tokens"] as? JsonArray)?.singleOrNull() as? JsonObject)?.str("kana") }.filter { it != kana }.takeLast(3)
        val wrong = (others + IslandBuilder.practice(listOf(listOf(kana))).single().distractors).distinct().take(3)
        val id = "word-$idSeed"
        val raw = buildJsonObject {
            put("id", id); put("islandId", islandId); put("level", word.level); put("english", word.meaning.trim())
            put("ttsText", written); put("blankIndex", 0); put("distractors", JsonArray(wrong.map(::JsonPrimitive)))
            put("patternNote", word.example.take(1000))
            put("tokens", JsonArray(listOf(buildJsonObject {
                put("kana", kana); put("romaji", word.romaji.trim().trimEnd(',', '.', '!', '?').ifEmpty { Romanise(kana) }.take(300))
                put("pos", word.pos.ifEmpty { "word" }); put("meaning", word.meaning.trim().take(500)); put("tts", written)
            })))
        }
        val ids = state.customSentences.mapNotNull { it.str("id") }.toHashSet()
        val line = try {
            WebNormaliser.validateSentence(raw, islands.mapNotNull { it.str("id") }.toSet(), ids)
        } catch (_: BackupException) {
            throw BackupException("This word cannot be saved.")
        }
        return Saved(state.copy(customIslands = islands, customSentences = state.customSentences + line), islandId, id)
    }

    /** Makes an island called [name] with [word] as its first line. */
    fun saveToNew(state: UserState, word: WordToSave, name: String, idSeed: String): Saved {
        val id = "words-$idSeed"
        return save(state.copy(customIslands = withIsland(state, id, IslandBuilder.checkName(name, state.customIslands))), word, idSeed, id)
    }

    /** What the learner calls the Words island. */
    fun homeName(state: UserState): String = state.customIslands.firstOrNull { it.str("id") == ID }?.str("name") ?: NAME

    private fun withIsland(state: UserState, id: String, name: String): List<JsonObject> {
        if (state.customIslands.size >= MAX_ISLANDS) throw BackupException("You have reached the limit of 300 personal islands.")
        return state.customIslands + buildJsonObject {
            put("id", id); put("name", name); put("kana", "ことばの しま"); put("description", "Words you saved while reading and listening.")
            put("icon", "leaf"); put("color", "#a0b5df"); put("track", "personal"); put("level", "Mixed")
            if (id == ID) put("category", CATEGORIES.first())
        }
    }

    /** Removes one personal line, and its star. The island stays even when it is empty. */
    fun removeLine(state: UserState, lineId: String): UserState = state.copy(
        customSentences = state.customSentences.filter { it.str("id") != lineId },
        favorites = state.favorites - lineId,
    )

    /** Edits a personal island's name, colour and category. A blank category clears it. */
    fun edit(state: UserState, islandId: String, name: String, colour: String, category: String): UserState {
        val island = state.customIslands.firstOrNull { it.str("id") == islandId }
            ?: throw BackupException("That island is no longer there.")
        val clean = IslandBuilder.checkName(name, state.customIslands.filter { it.str("id") != islandId })
        if (COLOURS.none { it.first == colour } && island.str("color") != colour) {
            throw BackupException("Choose one of the colours.")
        }
        val cleanCategory = IslandPack.cleanCategory(JsonPrimitive(category))
        if (cleanCategory == null && category.isNotBlank()) {
            throw BackupException("Use up to ${IslandPack.MAX_CATEGORY} characters of plain text for the category.")
        }
        val edited = buildJsonObject {
            island.forEach { (key, value) -> if (key != "category") put(key, value) }
            put("name", clean)
            put("color", colour)
            cleanCategory?.let { put("category", it) }
        }
        return state.copy(customIslands = state.customIslands.map {
            if (it === island) edited else it
        })
    }
}
