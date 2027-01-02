package com.elgansayer.shimasanpo.core.interop

import com.elgansayer.shimasanpo.core.backup.BackupException
import com.elgansayer.shimasanpo.core.backup.WebNormaliser
import com.elgansayer.shimasanpo.core.builder.IslandBuilder
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.support.Ids
import com.elgansayer.shimasanpo.core.support.TestData
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

class IslandPackTest {
    private val examples = File(System.getProperty("ri.specDir") ?: "../../spec", "island-pack/examples")
    private fun example(name: String) = File(examples, name).readText()
    private val ids = Ids.ids
    private fun JsonObject.s(key: String) = this[key]!!.jsonPrimitive.content
    private fun rejects(text: String, message: String) {
        try { IslandPack.parse(text); fail("accepted: $text") } catch (e: BackupException) { assertTrue(e.message, e.message!!.contains(message)) }
    }

    @Test fun `each example pack gives exactly its Anki conformance file`() {
        for (name in listOf("kanapanel", "renshuu-islands")) {
            assertEquals(name, example("$name.anki.txt"), IslandPack.anki(IslandPack.parse(example("$name.json"))))
        }
    }

    @Test fun `live KanaPanel export keeps its Anki notes and rejects Thai v1`() {
        val japanese = IslandPack.parse(example("interop/kanapanel-ja-v1.json"))
        assertEquals(example("interop/kanapanel-ja-v1.anki.txt"), IslandPack.anki(japanese))
        val installed = IslandPack.merge(japanese, emptyList(), emptyList(), ids)
        assertEquals("灯台のノート", installed.customIslands.single().s("name"))
        val island = japanese.getValue("islands").jsonArray.single().jsonObject
        val lines = island.getValue("items").jsonArray.toMutableList()
        val mixed = "Find the 灯台 marker KP-42."
        lines[0] = JsonObject(lines[0].jsonObject + ("translation" to buildJsonObject { put("en", mixed) }))
        val withMixed = JsonObject(japanese + ("islands" to JsonArray(listOf(JsonObject(island + ("items" to JsonArray(lines)))))))
        val amended = IslandPack.merge(withMixed, installed.customIslands, installed.customSentences, ids)
        val item = lines[0].jsonObject.s("id")
        val source = installed.customSentences.single { it["origin"]?.jsonObject?.s("id") == item }
        assertEquals(mixed, amended.customSentences.single { it.s("id") == source.s("id") }.s("english"))
        assertTrue(amended.skipped.isEmpty())
        val rejected = assertThrows(BackupException::class.java) {
            IslandPack.parse(example("interop/kanapanel-th-v1.json"))
        }
        assertEquals(IslandPack.NOT_JAPANESE, rejected.message)
    }

    @Test fun `files that are not usable version 1 Japanese packs are refused whole`() {
        val ok = example("kanapanel.json")
        IslandPack.parse("\uFEFF" + ok)
        rejects("{}", IslandPack.NOT_PACK)
        rejects("not json", IslandPack.NOT_PACK)
        rejects(ok.replace("\"version\": 1", "\"version\": 2"), IslandPack.NEWER)
        rejects(ok.replace("\"language\": \"ja\"", "\"language\": \"ko\""), IslandPack.NOT_JAPANESE)
        rejects(ok.replace("\"id\": \"kaze-to-ki\"", "\"id\": \"hoshi-no-machi\""), "island 2 id")
        rejects(ok.replace("\"translation\": { \"en\": \"star\" }", "\"translation\": {}"), "island 1 item 2 translation")
        rejects(ok.replace("\"kind\": \"word\"", "\"kind\": \"phrase\""), "island 1 item 2 kind")
        rejects(ok.replace("\"id\": \"kanapanel\"", "\"id\": \"Kana Panel\""), "(app)")
    }

    @Test fun `KanaPanel lines become personal islands that keep their origin, and re-import updates in place`() {
        val pack = IslandPack.parse(example("kanapanel.json"))
        val r = IslandPack.merge(pack, emptyList(), emptyList(), ids)
        assertEquals(listOf("kanapanel-hoshi-no-machi", "kanapanel-kaze-to-ki"), r.customIslands.map { it.s("id") })
        assertEquals(listOf("ほしの まち", "Wind & Trees"), r.customIslands.map { it.s("name") })
        assertEquals(2 to 0, r.added to r.updated)
        assertEquals(3, r.lines)
        // 「」 brackets are not plain kana for this app's tiles; the line is skipped and reported, not fatal.
        assertEquals(1, r.skipped.size)
        assertTrue(r.skipped[0], r.skipped[0].contains("is not written in plain kana"))
        val wait = r.customSentences.first()
        assertEquals("kanapanel-hoshi-no-machi-sentence_1a2b3c4d5e6f7a8b", wait.s("id"))
        assertEquals("Please wait!", wait.s("english"))
        assertEquals("待ってください！", wait.s("ttsText"))
        assertEquals(listOf("まって", "ください"), wait["tokens"]!!.jsonArray.map { it.jsonObject.s("kana") })
        assertEquals(buildJsonObject { put("app", "kanapanel"); put("id", "sentence_1a2b3c4d5e6f7a8b") }, wait["origin"])
        assertEquals("第1話", wait["context"]!!.jsonObject.s("section"))
        val word = r.customSentences[1]
        assertEquals("star", word["tokens"]!!.jsonArray.single().jsonObject.s("meaning"))
        // The note with angle brackets is not shown; the island gets the builder's default note instead.
        assertEquals(IslandBuilder.NOTE, r.customSentences[2].s("patternNote"))
        assertEquals("N4", r.customSentences[2].s("level"))

        val again = IslandPack.merge(pack, r.customIslands, r.customSentences, ids)
        assertEquals(0 to 2, again.added to again.updated)
        assertEquals(r.customIslands, again.customIslands)
        assertEquals(r.customSentences, again.customSentences)
    }

    @Test fun `an import never removes the learner's own lines from a matching island`() {
        val pack = IslandPack.parse(example("kanapanel.json"))
        val first = IslandPack.merge(pack, emptyList(), emptyList(), ids)
        val mine = buildJsonObject {
            put("id", "sentence-mine"); put("islandId", "kanapanel-kaze-to-ki"); put("english", "I walk."); put("ttsText", "あるきます。")
            put("tokens", JsonArray(listOf(buildJsonObject { put("kana", "あるきます"); put("romaji", "arukimasu"); put("pos", "word"); put("meaning", "walk"); put("tts", "あるきます") })))
            put("blankIndex", 0); put("distractors", JsonArray(listOf(JsonPrimitive("わかります")))); put("patternNote", ""); put("level", "N5")
        }
        val again = IslandPack.merge(pack, first.customIslands, first.customSentences + mine, ids)
        assertTrue(again.customSentences.any { it.s("id") == "sentence-mine" })
        assertEquals(first.customSentences.size + 1, again.customSentences.size)
    }

    @Test fun `long island and item IDs stay distinct when imported again in a different order`() {
        val example = IslandPack.parse(example("kanapanel.json"))
        val sample = example["islands"]!!.jsonArray.first().jsonObject["items"]!!.jsonArray.first().jsonObject
        val prefix = "source".repeat(16)
        fun row(suffix: String, english: String) = JsonObject(sample + mapOf(
            "id" to JsonPrimitive(prefix + suffix),
            "translation" to buildJsonObject { put("en", english) },
        ))
        fun island(suffix: String, vararg rows: JsonObject) = buildJsonObject {
            put("id", prefix + suffix)
            put("name", "Island $suffix")
            put("items", JsonArray(rows.toList()))
        }
        fun pack(vararg islands: JsonObject) = IslandPack.check(JsonObject(example + ("islands" to JsonArray(islands.toList()))))
        val first = IslandPack.merge(
            pack(island("one", row("a", "First"), row("b", "Second")), island("two", row("c", "Third"))),
            emptyList(), emptyList(), ids,
        )
        assertEquals(2 to 0, first.added to first.updated)
        assertEquals(2, first.customIslands.map { it.s("id") }.toSet().size)
        assertEquals(3, first.customSentences.map { it.s("id") }.toSet().size)
        val backup = buildJsonObject {
            put("version", 1); put("customIslands", JsonArray(first.customIslands)); put("customSentences", JsonArray(first.customSentences))
        }
        val restored = WebNormaliser.normalise(backup, ids).state
        val again = IslandPack.merge(
            pack(island("two", row("c", "Third revised")), island("one", row("b", "Second revised"), row("a", "First revised"))),
            restored.customIslands, restored.customSentences, ids,
        )
        assertEquals(0 to 2, again.added to again.updated)
        assertEquals(first.customIslands.map { it.s("id") }, again.customIslands.map { it.s("id") })
        assertEquals(first.customSentences.map { it.s("id") to it.s("islandId") }, again.customSentences.map { it.s("id") to it.s("islandId") })
        assertEquals(listOf("First revised", "Second revised", "Third revised"), again.customSentences.map { it.s("english") })
    }

    @Test fun `legacy imports can be reclaimed when their item origins match`() {
        val pack = IslandPack.parse(example("kanapanel.json"))
        val first = IslandPack.merge(pack, emptyList(), emptyList(), ids)
        val legacy = first.customIslands.map { JsonObject(it - "packSource") }
        val again = IslandPack.merge(pack, legacy, first.customSentences, ids)
        assertEquals(0 to 2, again.added to again.updated)
        assertEquals(first.customIslands, again.customIslands)
        assertEquals(first.customSentences, again.customSentences)
    }

    @Test fun `a long native ID cannot claim another native island with its exact prefix`() {
        val example = IslandPack.parse(example("renshuu-islands.json"))
        val sample = example["islands"]!!.jsonArray.first().jsonObject
        val prefix = "source".repeat(15)
        val long = JsonObject(sample + ("id" to JsonPrimitive(prefix + "-long")))
        val exact = JsonObject(sample + mapOf(
            "id" to JsonPrimitive(prefix),
            "items" to JsonArray(sample["items"]!!.jsonArray.map {
                JsonObject(it.jsonObject + ("id" to JsonPrimitive("exact-${it.jsonObject.s("id")}")))
            }),
        ))
        val pack = IslandPack.check(JsonObject(example + ("islands" to JsonArray(listOf(long, exact)))))
        val first = IslandPack.merge(pack, emptyList(), emptyList(), ids)
        assertEquals(2 to 0, first.added to first.updated)
        assertEquals(2, first.customIslands.map { it.s("id") }.toSet().size)
        val again = IslandPack.merge(pack, first.customIslands, first.customSentences, ids)
        assertEquals(0 to 2, again.added to again.updated)
        assertEquals(first.customIslands, again.customIslands)
        assertEquals(first.customSentences, again.customSentences)
    }

    @Test fun `a native island preserves remapped line IDs on repeat imports`() {
        val example = IslandPack.parse(example("renshuu-islands.json"))
        val island = example["islands"]!!.jsonArray.first().jsonObject
        val item = island["items"]!!.jsonArray.first().jsonObject
        val longItemId = "source".repeat(19)
        val builtinId = ids.builtinSentenceIds.first()
        val directId = "native-lines-$longItemId".take(100)
        val items = listOf(longItemId, builtinId, directId).map { id ->
            JsonObject(item + mapOf(
                "id" to JsonPrimitive(id),
                "translation" to buildJsonObject { put("en", if (id == directId) "Direct ID" else "Remapped ID") },
            ))
        }
        fun pack(rows: List<JsonObject>): JsonObject {
            val native = JsonObject(island + mapOf("id" to JsonPrimitive("native-lines"), "items" to JsonArray(rows)))
            return IslandPack.check(JsonObject(example + ("islands" to JsonArray(listOf(native)))))
        }
        val first = IslandPack.merge(pack(items), emptyList(), emptyList(), ids)
        assertEquals(3, first.customSentences.size)
        assertTrue(first.customSentences.none { it.s("id") in setOf(longItemId, builtinId) })
        assertEquals("Direct ID", first.customSentences.single { it.s("id") == directId }.s("english"))
        val again = IslandPack.merge(pack(items.reversed()), first.customIslands, first.customSentences, ids)
        assertEquals(first.customSentences, again.customSentences)
    }

    @Test fun `an exact length native ID preserves legacy islands with matching local lines only`() {
        val example = IslandPack.parse(example("renshuu-islands.json"))
        val sample = example["islands"]!!.jsonArray.first().jsonObject
        val prefix = "source".repeat(15)
        fun pack(id: String, name: String): JsonObject {
            val island = JsonObject(sample + mapOf("id" to JsonPrimitive(id), "name" to JsonPrimitive(name)))
            return IslandPack.check(JsonObject(example + ("islands" to JsonArray(listOf(island)))))
        }

        val original = pack(prefix, "Exact island")
        val grouped = IslandPack.merge(original, emptyList(), emptyList(), ids)
        assertEquals(0 to 1, IslandPack.merge(original, grouped.customIslands, grouped.customSentences, ids).let { it.added to it.updated })

        val older = IslandPack.merge(pack(prefix + "-long", "Different island"), emptyList(), emptyList(), ids)
        val unmarked = older.customIslands.map { JsonObject(it - "packSource") }
        val both = IslandPack.merge(original, unmarked, older.customSentences, ids)
        assertEquals(1 to 0, both.added to both.updated)
        assertEquals(listOf("Different island", "Exact island"), both.customIslands.map { it.s("name") })
        assertEquals(2, both.customIslands.map { it.s("id") }.toSet().size)
    }

    @Test fun `a personal island survives the trip out and back exactly`() {
        val built = IslandBuilder.create(
            "My commute", "N5", "I take the train. | でんしゃ に のります。\nI get off at Ueno. | うえの で おります。 | で marks the place.",
            emptyList(), emptyList(), "seed",
        )
        val island = Island.from(built.island, custom = true)
        val pack = IslandPack.fromIslands(listOf(island to built.sentences.map { Sentence.from(it, custom = true) }), "2026-12-20T12:00:00Z")
        val text = IslandPack.encode(pack)
        assertFalse(text.startsWith("\uFEFF"))
        val back = IslandPack.merge(IslandPack.parse(text), emptyList(), emptyList(), ids)
        assertEquals(listOf(built.island["id"]), back.customIslands.map { it["id"] })
        assertEquals(built.sentences, back.customSentences)
        val again = IslandPack.merge(IslandPack.parse(text), listOf(built.island), built.sentences, ids)
        assertEquals(0 to 1, again.added to again.updated)
        assertEquals(built.sentences, again.customSentences)
    }

    @Test fun `the colour of a personal island travels with it, and a bad one is ignored`() {
        val built = IslandBuilder.create("My commute", "N5", "I take the train. | でんしゃ に のります。", emptyList(), emptyList(), "seed")
        val island = Island.from(JsonObject(built.island + ("color" to JsonPrimitive("#c3a6dd"))), custom = true)
        val text = IslandPack.encode(IslandPack.fromIslands(listOf(island to built.sentences.map { Sentence.from(it, custom = true) }), null))
        fun colour(pack: String, mine: List<JsonObject> = emptyList()) = (IslandPack.merge(IslandPack.parse(pack), mine, emptyList(), ids).customIslands.single()["color"] as JsonPrimitive).content
        assertEquals("#c3a6dd", colour(text))
        assertEquals("#9dbb8d", colour(text.replace("#c3a6dd", "javascript:1")))
        // An island the learner already has keeps the colour they chose.
        assertEquals("#7fbdb6", colour(text, listOf(JsonObject(built.island + ("color" to JsonPrimitive("#7fbdb6"))))))
    }

    @Test fun `categories survive a backup and pack while repeat imports keep local categories`() {
        val built = IslandBuilder.create("My commute", "N5", "I take the train. | でんしゃ に のります。", emptyList(), emptyList(), "seed")
        val rawIsland = JsonObject(built.island + ("category" to JsonPrimitive(" Rail  trips ")))
        val backup = buildJsonObject {
            put("version", 1)
            put("customIslands", JsonArray(listOf(rawIsland)))
            put("customSentences", JsonArray(built.sentences))
        }
        val restored = WebNormaliser.normalise(backup, ids).state
        val island = restored.islands.single()
        assertEquals("Rail trips", island.category)
        val text = IslandPack.encode(IslandPack.fromIslands(listOf(island to restored.sentences), null))
        fun category(pack: String, mine: List<JsonObject> = emptyList()): String? {
            val imported = IslandPack.merge(IslandPack.parse(pack), mine, emptyList(), ids).customIslands.single()
            return Island.from(imported, custom = true).category
        }
        assertEquals("Rail trips", category(text))
        assertEquals(null, category(text.replace("Rail trips", "<invalid>")))
        assertEquals("Commute", category(text, listOf(JsonObject(rawIsland + ("category" to JsonPrimitive("Commute"))))))
    }

    @Test fun `CSV export quotes each line and escapes spreadsheet formulas`() {
        val built = IslandBuilder.create(
            "Trip, part 1", "N5", "I take the train. | でんしゃ に のります。\nI get off. | おります。 | で marks it.",
            emptyList(), emptyList(), "seed",
        )
        val island = Island.from(JsonObject(built.island + ("category" to JsonPrimitive("Travel"))), custom = true)
        val formula = JsonObject(built.sentences.first() - "patternNote" + ("english" to JsonPrimitive(" =SUM(1,2) \"now\"")))
        val sentences = listOf(formula, built.sentences.last()).map { Sentence.from(it, custom = true) }
        val rows = IslandPack.csv(IslandPack.fromIslands(listOf(island to sentences), null)).split("\r\n")

        assertEquals(
            listOf(
                "\uFEFF\"Island\",\"Category\",\"Japanese\",\"Kana\",\"Romaji\",\"English\",\"Level\",\"Note\"",
                "\"Trip, part 1\",\"Travel\",\"でんしゃにのります。\",\"でんしゃ に のります。\",\"densha ni norimasu\",\"' =SUM(1,2) \"\"now\"\"\",\"N5\",\"\"",
                "\"Trip, part 1\",\"Travel\",\"おります。\",\"おります。\",\"orimasu\",\"I get off.\",\"N5\",\"で marks it.\"",
                "",
            ),
            rows,
        )
    }

    @Test fun `a course island exports with its glosses and comes back as a renamed personal copy`() {
        val unit = TestData.catalog.courseIslands.first()
        val lines = TestData.catalog.builtinLines(unit.id)
        val pack = IslandPack.fromIslands(listOf(unit to lines), null)
        val first = pack["islands"]!!.jsonArray.single().jsonObject["items"]!!.jsonArray.first().jsonObject
        assertEquals(lines.first().id, first.s("id"))
        assertTrue(first["tokens"]!!.jsonArray.all { it.jsonObject.containsKey("gloss") })
        assertTrue(IslandPack.anki(pack).contains("\nrenshuu-islands:${lines.first().id}\t${IslandPack.APP_NAME}::${unit.name}\trenshuu-islands::${unit.id} ${unit.level}\t"))
        val copy = IslandPack.merge(IslandPack.parse(IslandPack.encode(pack)), emptyList(), emptyList(), ids)
        assertEquals("my-${unit.id}", copy.customIslands.single().s("id"))
        assertTrue(copy.customSentences.none { it.s("id") in ids.builtinSentenceIds })
        // A copy remembers the course line it came from, so Anki keeps one note per line.
        assertEquals(lines.first().id, copy.customSentences.first()["origin"]!!.jsonObject.s("id"))
    }

    @Test fun `a KanaPanel line exported again from here keeps the same Anki note`() {
        val r = IslandPack.merge(IslandPack.parse(example("kanapanel.json")), emptyList(), emptyList(), ids)
        val islands = r.customIslands.map { Island.from(it, custom = true) }
        val sentences = r.customSentences.map { Sentence.from(it, custom = true) }
        val pack = IslandPack.fromIslands(islands.map { u -> u to sentences.filter { it.islandId == u.id } }, null)
        val kanaPanelGuids = example("kanapanel.anki.txt").lines().drop(7).filter(String::isNotEmpty).map { it.substringBefore('\t') }.toSet()
        val ourGuids = IslandPack.anki(pack).lines().drop(7).filter(String::isNotEmpty).map { it.substringBefore('\t') }
        assertEquals(3, ourGuids.size)
        assertTrue(ourGuids.toString(), kanaPanelGuids.containsAll(ourGuids))

        val nativeImport = IslandPack.merge(IslandPack.check(pack), r.customIslands, r.customSentences, ids)
        assertEquals(0 to 2, nativeImport.added to nativeImport.updated)
        assertEquals(r.customIslands.map { it["packSource"] }, nativeImport.customIslands.map { it["packSource"] })
        val repeat = IslandPack.merge(IslandPack.parse(example("kanapanel.json")), nativeImport.customIslands, nativeImport.customSentences, ids)
        assertEquals(0 to 2, repeat.added to repeat.updated)
        assertEquals(r.customSentences, repeat.customSentences)
    }

    @Test fun `categories survive backups and packs and appear in quoted UTF-8 CSV rows`() {
        val built = IslandBuilder.create("My commute", "N5", "I take the train. | でんしゃ に のります。", emptyList(), emptyList(), "seed")
        val rawIsland = JsonObject(built.island + ("category" to JsonPrimitive("Rail trips")))
        val backup = buildJsonObject {
            put("version", 1); put("customIslands", JsonArray(listOf(rawIsland))); put("customSentences", JsonArray(built.sentences))
        }
        val restored = WebNormaliser.normalise(backup, ids).state
        val line = Sentence.from(JsonObject(built.sentences.single() + ("english" to JsonPrimitive(" =SUM(1,2) \"train\""))), custom = true)
        val pack = IslandPack.fromIslands(listOf(restored.islands.single() to listOf(line)), null)
        assertEquals("Rail trips", IslandPack.merge(IslandPack.check(pack), emptyList(), emptyList(), ids).customIslands.single().s("category"))
        val csv = IslandPack.csv(pack)
        assertTrue(csv.startsWith("\uFEFF\"Island\",\"Category\",\"Japanese\",\"Kana\",\"Romaji\",\"English\",\"Level\",\"Note\"\r\n"))
        assertTrue(csv.contains("\"My commute\",\"Rail trips\",\"でんしゃにのります。\""))
        assertTrue(csv.contains("\"' =SUM(1,2) \"\"train\"\"\""))
        assertTrue(csv.endsWith("\r\n"))
    }

    @Test fun `backups keep a line's origin and context`() {
        val r = IslandPack.merge(IslandPack.parse(example("kanapanel.json")), emptyList(), emptyList(), ids)
        val raw = buildJsonObject {
            put("version", 1); put("customIslands", JsonArray(r.customIslands)); put("customSentences", JsonArray(r.customSentences))
        }
        val state = WebNormaliser.normalise(raw, ids).state
        assertEquals(r.customSentences.map { it["origin"] }, state.customSentences.map { it["origin"] })
        assertEquals(r.customSentences.map { it["context"] }, state.customSentences.map { it["context"] })
    }

    @Test fun `the same GUID is written once`() {
        val pack = IslandPack.parse(example("renshuu-islands.json"))
        val twice = JsonObject(pack + ("islands" to JsonArray(pack["islands"]!!.jsonArray + pack["islands"]!!.jsonArray.map {
            JsonObject(it.jsonObject + ("id" to JsonPrimitive("copy")))
        })))
        assertEquals(IslandPack.anki(pack), IslandPack.anki(twice))
    }
}
