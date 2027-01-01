package com.elgansayer.shimasanpo.core.content

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private data class Fixture(
    val book: JsonObject,
    val legacy: JsonObject,
    val words: JsonArray,
    val characters: JsonObject,
    val extraWords: JsonArray,
    val papers: JsonObject,
)

private fun buildCourseUnits(): JsonArray {
    val x = ContentSchema.Expected
    val perLevel = listOf("N5", "N4", "N3", "N2").flatMap { level ->
        List(x.ISLANDS_PER_LEVEL.getValue(level)) { level }
    }
    require(perLevel.size == x.ISLANDS) { "fixture level counts do not sum to ${x.ISLANDS}" }
    val questionsPerUnit = x.QUESTIONS / x.ISLANDS
    val laterPerUnit = x.LATER / x.ISLANDS
    require(questionsPerUnit * x.ISLANDS == x.QUESTIONS)
    require(laterPerUnit * x.ISLANDS == x.LATER)
    require(x.CONTEXT <= x.ISLANDS)
    return JsonArray(
        perLevel.mapIndexed { i, level ->
            buildJsonObject {
                put("id", "u$i")
                put("level", level)
                put("questions", JsonArray(List(questionsPerUnit) { JsonPrimitive("q$i") }))
                put("later", JsonArray(List(laterPerUnit) { JsonPrimitive("l$i") }))
                put("context", JsonArray(List(if (i < x.CONTEXT) 1 else 0) { JsonPrimitive("c$i") }))
            }
        },
    )
}

private fun buildCourseSentences(): JsonArray {
    val x = ContentSchema.Expected
    val lines = ArrayList<JsonObject>(x.LINES)
    for (i in 0 until x.ISLANDS) {
        for (j in 0 until x.LINES_PER_ISLAND) {
            lines += buildJsonObject {
                put("id", "s${i}_$j")
                put("islandId", "u$i")
                put("ttsText", "てすと")
                put("english", "test")
                put("tokens", JsonArray(listOf(JsonPrimitive("て"))))
            }
        }
    }
    require(lines.size == x.LINES) { "fixture island line counts do not sum to ${x.LINES}" }
    return JsonArray(lines)
}

private fun buildBook(): JsonObject = buildJsonObject {
    put("levels", JsonArray(listOf("N5", "N4", "N3", "N2").map { JsonPrimitive(it) }))
    put("units", buildCourseUnits())
    put("sentences", buildCourseSentences())
}

private fun buildLegacy(): JsonObject = buildJsonObject {
    put("islands", JsonArray(listOf(buildJsonObject { put("id", "legacy-island-1") })))
    put(
        "sentences",
        JsonArray(
            listOf(
                buildJsonObject {
                    put("id", "legacy-line-1")
                    put("islandId", "legacy-island-1")
                },
            ),
        ),
    )
}

private fun buildWords(count: Int): JsonArray = JsonArray(
    List(count) { i ->
        JsonArray(
            listOf(
                JsonPrimitive("N5"),
                JsonPrimitive("w$i"),
                JsonPrimitive("w$i"),
                JsonPrimitive("m"),
            ),
        )
    },
)

private fun buildCharacters(): JsonObject = JsonObject(
    (0 until ContentSchema.Expected.CHARACTERS).associate { "k$it" to JsonPrimitive("v") },
)

private fun buildPapers(): JsonObject {
    val x = ContentSchema.Expected
    require(x.PAPERS > 0)
    val base = x.PAPER_ITEMS / x.PAPERS
    val extra = x.PAPER_ITEMS % x.PAPERS
    val groups = (0 until x.PAPERS).map { p ->
        val size = base + if (p < extra) 1 else 0
        JsonArray(
            List(size) {
                buildJsonObject {
                    put("options", JsonArray(listOf(JsonPrimitive("a"), JsonPrimitive("b"))))
                }
            },
        )
    }
    require(groups.size == x.PAPERS)
    require(groups.sumOf { it.size } == x.PAPER_ITEMS)
    return JsonObject(mapOf("papers" to JsonArray(groups)))
}

private val validFixture: Fixture by lazy {
    Fixture(
        book = buildBook(),
        legacy = buildLegacy(),
        words = buildWords(ContentSchema.Expected.WORDS),
        characters = buildCharacters(),
        extraWords = buildWords(ContentSchema.Expected.EXTRA_WORDS),
        papers = buildPapers(),
    )
}

private fun validateFixture(
    book: JsonObject = validFixture.book,
    legacy: JsonObject = validFixture.legacy,
    words: JsonArray = validFixture.words,
    characters: JsonObject = validFixture.characters,
    extraWords: JsonArray = validFixture.extraWords,
    papers: JsonObject = validFixture.papers,
): ContentValidator.Report = ContentValidator.validate(book, legacy, words, characters, extraWords, papers)

private fun JsonObject.withoutKey(key: String): JsonObject = JsonObject(this - key)
private fun JsonObject.withKey(key: String, value: JsonElement): JsonObject = JsonObject(this + (key to value))

private fun JsonArray.withAt(index: Int, value: JsonElement): JsonArray =
    JsonArray(mapIndexed { i, element -> if (i == index) value else element })

private fun JsonArray.withoutAt(index: Int): JsonArray =
    JsonArray(filterIndexed { i, _ -> i != index })

private fun JsonArray.updateObject(index: Int, transform: (JsonObject) -> JsonObject): JsonArray =
    JsonArray(mapIndexed { i, element -> if (i == index) transform(element as JsonObject) else element })

class ContentValidatorTest {
    private val x = ContentSchema.Expected

    private fun assertHasError(report: ContentValidator.Report, fragment: String) {
        assertTrue(
            "expected an error containing <$fragment>, got ${report.errors}",
            report.errors.any { it.contains(fragment) },
        )
    }

    @Test
    fun `valid content passes`() {
        val report = validateFixture()
        assertEquals(emptyList<String>(), report.errors)
        assertEquals(
            mapOf(
                "islands" to x.ISLANDS,
                "lines" to x.LINES,
                "questions" to x.QUESTIONS,
                "later" to x.LATER,
                "context" to x.CONTEXT,
                "legacyIslands" to 1,
                "legacyLines" to 1,
                "papers" to x.PAPERS,
                "items" to x.PAPER_ITEMS,
                "words" to x.WORDS,
                "characters" to x.CHARACTERS,
                "extraWords" to x.EXTRA_WORDS,
            ),
            report.summary,
        )
    }

    @Test
    fun `missing book units is reported`() {
        val report = validateFixture(book = validFixture.book.withoutKey("units"))
        assertHasError(report, "book.units missing")
    }

    @Test
    fun `missing book sentences is reported`() {
        val report = validateFixture(book = validFixture.book.withoutKey("sentences"))
        assertHasError(report, "book.sentences missing")
    }

    @Test
    fun `wrong level order is reported`() {
        val levels = JsonArray(listOf("N5", "N4", "N3").map { JsonPrimitive(it) })
        val report = validateFixture(book = validFixture.book.withKey("levels", levels))
        assertHasError(report, "levels are [N5, N4, N3]")
    }

    @Test
    fun `wrong island count is reported`() {
        val units = validFixture.book.arr("units")!!
        val report = validateFixture(
            book = validFixture.book.withKey("units", units.withoutAt(units.size - 1)),
        )
        assertHasError(report, "expected ${x.ISLANDS} islands, found ${x.ISLANDS - 1}")
    }

    @Test
    fun `wrong line count is reported`() {
        val sentences = validFixture.book.arr("sentences")!!
        val report = validateFixture(
            book = validFixture.book.withKey("sentences", sentences.withoutAt(sentences.size - 1)),
        )
        assertHasError(report, "expected ${x.LINES} lines, found ${x.LINES - 1}")
    }

    @Test
    fun `duplicate island IDs are reported`() {
        val units = validFixture.book.arr("units")!!
        val duplicated = units.updateObject(1) { it.withKey("id", JsonPrimitive("u0")) }
        val report = validateFixture(book = validFixture.book.withKey("units", duplicated))
        assertHasError(report, "duplicate or missing island IDs")
    }

    @Test
    fun `duplicate line IDs are reported`() {
        val sentences = validFixture.book.arr("sentences")!!
        val firstId = (sentences[0] as JsonObject).str("id")!!
        val duplicated = sentences.updateObject(1) { it.withKey("id", JsonPrimitive(firstId)) }
        val report = validateFixture(book = validFixture.book.withKey("sentences", duplicated))
        assertHasError(report, "duplicate or missing line IDs")
    }

    @Test
    fun `wrong island count for a level is reported`() {
        val units = validFixture.book.arr("units")!!
        val moved = units.updateObject(0) { it.withKey("level", JsonPrimitive("N4")) }
        val expected = x.ISLANDS_PER_LEVEL.getValue("N5")
        val report = validateFixture(book = validFixture.book.withKey("units", moved))
        assertHasError(report, "level N5 expected $expected islands, found ${expected - 1}")
    }

    @Test
    fun `dangling line island is reported`() {
        val sentences = validFixture.book.arr("sentences")!!
        val dangling = sentences.updateObject(0) {
            it.withKey("islandId", JsonPrimitive("missing-island"))
        }
        val report = validateFixture(book = validFixture.book.withKey("sentences", dangling))
        assertHasError(report, "line island missing-island is not a course island")
    }

    @Test
    fun `wrong line count for an island is reported`() {
        val sentences = validFixture.book.arr("sentences")!!
        val moved = sentences.updateObject(0) { it.withKey("islandId", JsonPrimitive("u1")) }
        val report = validateFixture(book = validFixture.book.withKey("sentences", moved))
        assertHasError(report, "island u0 has ${x.LINES_PER_ISLAND - 1} lines")
    }

    @Test
    fun `blank ttsText is reported`() {
        val sentences = validFixture.book.arr("sentences")!!
        val blank = sentences.updateObject(0) { it.withKey("ttsText", JsonPrimitive("")) }
        val report = validateFixture(book = validFixture.book.withKey("sentences", blank))
        assertHasError(report, "has no ttsText")
    }

    @Test
    fun `blank English is reported`() {
        val sentences = validFixture.book.arr("sentences")!!
        val blank = sentences.updateObject(0) { it.withKey("english", JsonPrimitive("")) }
        val report = validateFixture(book = validFixture.book.withKey("sentences", blank))
        assertHasError(report, "has no English")
    }

    @Test
    fun `empty tokens are reported`() {
        val sentences = validFixture.book.arr("sentences")!!
        val empty = sentences.updateObject(0) {
            it.withKey("tokens", JsonArray(emptyList<JsonElement>()))
        }
        val report = validateFixture(book = validFixture.book.withKey("sentences", empty))
        assertHasError(report, "has no tokens")
    }

    @Test
    fun `wrong question count is reported`() {
        val units = validFixture.book.arr("units")!!
        val fewer = units.updateObject(0) {
            it.withKey("questions", it.arr("questions")!!.withoutAt(0))
        }
        val report = validateFixture(book = validFixture.book.withKey("units", fewer))
        assertHasError(report, "expected ${x.QUESTIONS} questions, found ${x.QUESTIONS - 1}")
    }

    @Test
    fun `wrong later prompt count is reported`() {
        val units = validFixture.book.arr("units")!!
        val fewer = units.updateObject(0) {
            it.withKey("later", it.arr("later")!!.withoutAt(0))
        }
        val report = validateFixture(book = validFixture.book.withKey("units", fewer))
        assertHasError(report, "expected ${x.LATER} later prompts, found ${x.LATER - 1}")
    }

    @Test
    fun `wrong context count is reported`() {
        val units = validFixture.book.arr("units")!!
        val empty = units.updateObject(0) {
            it.withKey("context", JsonArray(emptyList<JsonElement>()))
        }
        val report = validateFixture(book = validFixture.book.withKey("units", empty))
        assertHasError(report, "expected ${x.CONTEXT} context items, found ${x.CONTEXT - 1}")
    }

    @Test
    fun `legacy island duplicating a course island is reported`() {
        val legacyIslands = validFixture.legacy.arr("islands")!!
        val duplicate = buildJsonObject { put("id", JsonPrimitive("u0")) }
        val mutated = validFixture.legacy.withKey(
            "islands",
            JsonArray(listOf(legacyIslands[0], duplicate)),
        )
        val report = validateFixture(legacy = mutated)
        assertHasError(report, "legacy island u0 duplicates a course island")
    }

    @Test
    fun `legacy line without id is reported`() {
        val legacySentences = validFixture.legacy.arr("sentences")!!
        val noId = (legacySentences[0] as JsonObject).withoutKey("id")
        val mutated = validFixture.legacy.withKey("sentences", JsonArray(listOf(noId)))
        val report = validateFixture(legacy = mutated)
        assertHasError(report, "legacy line null is missing or duplicated")
    }

    @Test
    fun `legacy line reusing a course line id is reported`() {
        val legacySentences = validFixture.legacy.arr("sentences")!!
        val duplicated = (legacySentences[0] as JsonObject).withKey("id", JsonPrimitive("s0_0"))
        val mutated = validFixture.legacy.withKey("sentences", JsonArray(listOf(duplicated)))
        val report = validateFixture(legacy = mutated)
        assertHasError(report, "legacy line s0_0 is missing or duplicated")
    }

    @Test
    fun `legacy line with unknown island is reported`() {
        val legacySentences = validFixture.legacy.arr("sentences")!!
        val dangling = (legacySentences[0] as JsonObject).withKey(
            "islandId",
            JsonPrimitive("missing-legacy-island"),
        )
        val mutated = validFixture.legacy.withKey("sentences", JsonArray(listOf(dangling)))
        val report = validateFixture(legacy = mutated)
        assertHasError(report, "legacy line legacy-line-1 has unknown island missing-legacy-island")
    }

    @Test
    fun `wrong word count is reported`() {
        val report = validateFixture(words = validFixture.words.withoutAt(0))
        assertHasError(report, "expected ${x.WORDS} word entries, found ${x.WORDS - 1}")
    }

    @Test
    fun `wrong character count is reported`() {
        val report = validateFixture(characters = JsonObject(validFixture.characters - "k0"))
        assertHasError(report, "expected ${x.CHARACTERS} character keys, found ${x.CHARACTERS - 1}")
    }

    @Test
    fun `wrong extra word count is reported`() {
        val report = validateFixture(extraWords = validFixture.extraWords.withoutAt(0))
        assertHasError(
            report,
            "expected ${x.EXTRA_WORDS} extra word entries, found ${x.EXTRA_WORDS - 1}",
        )
    }

    @Test
    fun `word entry shorter than four fields is reported`() {
        val short = JsonArray(listOf(JsonPrimitive("N5"), JsonPrimitive("w"), JsonPrimitive("w")))
        val report = validateFixture(words = validFixture.words.withAt(0, short))
        assertHasError(report, "word entry 0 is not [level, written, reading, meaning]")
    }

    @Test
    fun `non-array word entry is reported`() {
        val report = validateFixture(words = validFixture.words.withAt(0, JsonPrimitive("bad")))
        assertHasError(report, "word entry 0 is not [level, written, reading, meaning]")
    }

    @Test
    fun `wrong paper count is reported`() {
        val groups = validFixture.papers.arr("papers")!!
        val mutated = validFixture.papers.withKey("papers", groups.withoutAt(0))
        val report = validateFixture(papers = mutated)
        assertHasError(report, "expected ${x.PAPERS} papers, found ${x.PAPERS - 1}")
    }

    @Test
    fun `wrong paper item count is reported`() {
        val groups = validFixture.papers.arr("papers")!!
        val firstGroup = groups[0] as JsonArray
        val mutated = validFixture.papers.withKey("papers", groups.withAt(0, firstGroup.withoutAt(0)))
        val report = validateFixture(papers = mutated)
        assertHasError(report, "expected ${x.PAPER_ITEMS} paper items, found ${x.PAPER_ITEMS - 1}")
    }

    @Test
    fun `paper item with fewer than two options is reported`() {
        val groups = validFixture.papers.arr("papers")!!
        val firstGroup = groups[0] as JsonArray
        val badItem = (firstGroup[0] as JsonObject).withKey(
            "options",
            JsonArray(listOf(JsonPrimitive("a"))),
        )
        val mutatedGroup = firstGroup.withAt(0, badItem)
        val mutated = validFixture.papers.withKey("papers", groups.withAt(0, mutatedGroup))
        val report = validateFixture(papers = mutated)
        assertHasError(report, "paper item 0 has fewer than two options")
    }
}
