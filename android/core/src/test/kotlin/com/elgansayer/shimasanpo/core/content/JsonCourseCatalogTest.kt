package com.elgansayer.shimasanpo.core.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Pins [JsonCourseCatalog]'s handling of inline book/legacy JSON.
 *
 * The JSON inputs carry no schema version field and [JsonCourseCatalog] reads none, so there is
 * no unsupported-version case here.
 */
class JsonCourseCatalogTest {
    private val validBook = """
        {
          "levels": ["N5"],
          "units": [
            {"id": "u1", "name": "Unit 1", "kana": "ユニット", "level": "N5", "track": "course", "number": 1}
          ],
          "sentences": [
            {
              "id": "s1", "islandId": "u1", "level": "N5",
              "ttsText": "こんにちは", "english": "Hello",
              "tokens": [
                {"kana": "こんにちは", "meaning": "hello", "romaji": "konnichiwa", "tts": "こんにちは", "pos": "interjection"}
              ]
            }
          ]
        }
    """.trimIndent()

    private val validLegacy = """
        {
          "islands": [{"id": "l1", "track": "personal"}],
          "sentences": [
            {"id": "ls1", "islandId": "l1", "level": "N5", "ttsText": "はい", "english": "Yes"}
          ]
        }
    """.trimIndent()

    private fun catalog(book: String, legacy: String) = JsonCourseCatalog(parseObject(book), parseObject(legacy))

    private fun assertRejects(bookText: String, legacyText: String) {
        val catalog = try {
            catalog(bookText, legacyText)
        } catch (e: RuntimeException) {
            return
        }
        // Reaching here means construction returned, i.e. a (possibly partial) catalog escaped.
        fail("accepted malformed input: $catalog")
    }

    @Test
    fun validFixtureProducesExpectedCatalog() {
        val c = catalog(validBook, validLegacy)
        assertEquals(listOf("N5"), c.levels)
        assertEquals(listOf("u1"), c.courseIslands.map { it.id })
        assertEquals(listOf("l1"), c.predefinedIslands.map { it.id })
        assertEquals("s1", c.builtinLines("u1").single().id)
        assertEquals("ls1", c.builtinLines("l1").single().id)
        assertEquals(1, c.builtinSentence("s1")?.tokens?.size)
        assertEquals(2, c.allSentences.size)
        assertNull(c.builtinSentence("missing"))
    }

    @Test
    fun rejectsBookWithoutUnits() {
        assertRejects("""{"levels": ["N5"], "sentences": []}""", validLegacy)
    }

    @Test
    fun rejectsBookWithoutSentences() {
        assertRejects("""{"levels": ["N5"], "units": []}""", validLegacy)
    }

    @Test
    fun rejectsUnitWithoutId() {
        assertRejects(
            """{"levels": ["N5"], "units": [{"name": "Unit 1"}], "sentences": []}""",
            validLegacy,
        )
    }

    @Test
    fun rejectsSentenceWithoutId() {
        assertRejects(
            """{"levels": ["N5"], "units": [], "sentences": [{"islandId": "u1"}]}""",
            validLegacy,
        )
    }

    @Test
    fun rejectsSentenceWithoutIslandId() {
        assertRejects(
            """{"levels": ["N5"], "units": [], "sentences": [{"id": "s1"}]}""",
            validLegacy,
        )
    }

    @Test
    fun rejectsUnitWithNonStringId() {
        assertRejects(
            """{"levels": ["N5"], "units": [{"id": 7}], "sentences": []}""",
            validLegacy,
        )
    }

    @Test
    fun rejectsSentenceWithNonStringIslandId() {
        assertRejects(
            """{"levels": ["N5"], "units": [], "sentences": [{"id": "s1", "islandId": 7}]}""",
            validLegacy,
        )
    }

    @Test
    fun rejectsUnitsThatAreNotAnArray() {
        assertRejects("""{"levels": ["N5"], "units": {}, "sentences": []}""", validLegacy)
    }

    @Test
    fun rejectsSentencesThatAreNotAnArray() {
        assertRejects("""{"levels": ["N5"], "units": [], "sentences": {}}""", validLegacy)
    }

    @Test
    fun parseObjectRejectsMalformedJson() {
        for (text in listOf("{", "", "[1,2]")) {
            try {
                parseObject(text)
                fail("parseObject accepted malformed input: ${text.ifEmpty { "<empty>" }}")
            } catch (e: Exception) {
                // Expected: malformed JSON / non-object root does not yield a JsonObject.
            }
        }
    }

    @Test
    fun documentedLenientInputsStayLenient() {
        val c = catalog(
            """{"units": [], "sentences": [{"id": "s1", "islandId": "u1", "tokens": {}}]}""",
            """{}""",
        )
        assertTrue(c.levels.isEmpty())
        assertTrue(c.predefinedIslands.isEmpty())
        assertTrue(c.builtinSentence("s1")!!.tokens.isEmpty())
        assertEquals(1, c.allSentences.size)
    }
}
