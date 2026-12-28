package com.elgansayer.shimasanpo.core.words

import com.elgansayer.shimasanpo.core.backup.BackupException
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.content.str
import com.elgansayer.shimasanpo.core.interop.IslandPack
import com.elgansayer.shimasanpo.core.support.Ids
import com.elgansayer.shimasanpo.core.support.TestData
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WordIslandsTest {
    private val sea = WordToSave("海まで", "うみまで、", "to the coast", "umimade,", level = "N3", example = "うみまで いく。 It goes to the coast.")
    private val train = WordToSave("電車", "でんしゃ", "train", level = "N5")

    @Test fun `the first saved word makes the Words island and the second joins it`() {
        val one = WordIslands.save(UserState(), sea, "a")
        val two = WordIslands.save(one.state, train, "b")
        assertEquals(listOf(WordIslands.NAME), two.state.islands.map { it.name })
        val lines = two.state.sentences
        assertEquals(listOf("海まで", "電車"), lines.map { it.ttsText })
        assertEquals(listOf("うみまで", "でんしゃ"), lines.map { it.kana })
        assertEquals(listOf("umimade", "densha"), lines.map { it.romaji })
        assertTrue(lines.all { it.isWord })
        // The other saved word is a wrong answer in practice.
        assertTrue("うみまで" in lines[1].distractors)
    }

    @Test fun `saving again changes nothing and removing frees the word`() {
        val one = WordIslands.save(UserState(), train, "a")
        val again = WordIslands.save(one.state, train.copy(kana = "でんしゃ。"), "b")
        assertSame(one.state, again.state)
        assertEquals(one.lineId, again.lineId)
        assertNull(WordIslands.find(one.state, train.copy(written = "伝射")))
        val gone = WordIslands.removeLine(one.state.copy(favorites = listOf(one.lineId)), one.lineId)
        assertNull(WordIslands.find(gone, train))
        assertEquals(emptyList<String>(), gone.favorites)
        assertEquals(1, gone.islands.size)
    }

    @Test fun `a word can start an island of its own name`() {
        val one = WordIslands.saveToNew(UserState(), train, " Travel ", "a")
        assertEquals(listOf("Travel"), one.state.islands.map { it.name })
        assertEquals("the name of the Words island is free to use", WordIslands.NAME, WordIslands.homeName(one.state))
        assertEquals(one.lineId, WordIslands.find(one.state, train, one.islandId))
        assertNull("the Words island is untouched", WordIslands.find(one.state, train))
        assertThrows(BackupException::class.java) { WordIslands.saveToNew(one.state, sea, "travel", "b") }
        assertThrows(BackupException::class.java) { WordIslands.saveToNew(one.state, sea, "  ", "b") }
    }

    @Test fun `words survive an island pack and a second import`() {
        val state = WordIslands.save(WordIslands.save(UserState(), sea, "a").state, train, "b").state
        val pack = IslandPack.fromIslands(state.islands.map { i -> i to state.sentences.filter { it.islandId == i.id } }, null)
        val ids = Ids.ids
        val read = IslandPack.parse(IslandPack.encode(pack))
        val merged = IslandPack.merge(read, emptyList(), emptyList(), ids)
        assertEquals(state.customSentences.map { it["ttsText"] }, merged.customSentences.map { it["ttsText"] })
        assertTrue(UserState(customSentences = merged.customSentences).sentences.all { it.isWord })
        assertEquals(2, IslandPack.merge(read, merged.customIslands, merged.customSentences, ids).customSentences.size)
    }

    @Test fun `an island can be renamed and recoloured but not to a name in use`() {
        val s = WordIslands.save(UserState(), train, "a").state
        val e = WordIslands.edit(s, WordIslands.ID, "  My trip  ", "#e59ab4", "")
        assertEquals("My trip", e.islands.single().name)
        assertEquals("#e59ab4", e.islands.single().color)
        assertThrows(BackupException::class.java) { WordIslands.edit(s, WordIslands.ID, " ", "#e59ab4", "") }
        assertThrows(BackupException::class.java) { WordIslands.edit(s, WordIslands.ID, "Trip", "red", "") }
        assertThrows(BackupException::class.java) { WordIslands.save(s, train.copy(written = "汽車", kana = "きしゃ"), "c", islandId = "gone") }
        assertThrows(BackupException::class.java) { WordIslands.save(s, train.copy(written = "x", kana = "abc"), "d") }
    }

    @Test fun `an island is sorted into a category and out of it again`() {
        val s = WordIslands.save(UserState(), train, "a").state
        assertEquals("the Words island starts in its own category", "Words", s.islands.single().category)
        fun sorted(category: String) = WordIslands.edit(s, WordIslands.ID, "Trip", "#e59ab4", category).islands.single().category
        assertEquals("Travel", sorted(" Travel "))
        assertEquals("旅行", sorted("旅行"))
        assertNull(sorted(""))
        assertThrows(BackupException::class.java) { sorted("<b>") }
        assertThrows(BackupException::class.java) { sorted("x".repeat(IslandPack.MAX_CATEGORY + 1)) }
        val three = listOf("Zoo", "Travel", "", "Words", "Travel").mapIndexed { i, c -> WordIslands.edit(s, WordIslands.ID, "n$i", "#e59ab4", c).islands.single() }
        assertEquals("offered ones first, then the learner's own", listOf("Words", "Travel", "Zoo"), WordIslands.categories(three))
    }

    @Test fun `a course line is copied whole and only once`() {
        val line = TestData.catalog.courseIslands.first().let { TestData.catalog.builtinLines(it.id).first() }
        val one = WordIslands.saveLine(UserState(), line, "a", WordIslands.ID)
        val copy = one.state.sentences.single()
        assertEquals(line.ttsText, copy.ttsText)
        assertEquals(line.english, copy.english)
        assertEquals(line.tokens, copy.tokens)
        assertEquals(line.blankIndex, copy.blankIndex)
        assertEquals(line.id, (copy.raw["origin"] as JsonObject).str("id"))
        assertEquals(one.lineId, WordIslands.findLine(one.state, line, WordIslands.ID))
        assertSame(one.state, WordIslands.saveLine(one.state, line, "b", WordIslands.ID).state)
        val two = WordIslands.saveLineToNew(one.state, line, "Greetings", "c")
        assertEquals(listOf(WordIslands.NAME, "Greetings"), two.state.islands.map { it.name })
        assertEquals("both copies are one Anki note", 1, IslandPack.anki(IslandPack.fromIslands(two.state.islands.map { i -> i to two.state.sentences.filter { it.islandId == i.id } }, null)).lines().count { it.startsWith("renshuu-islands:") })
        assertNull(WordIslands.findLine(WordIslands.removeLine(two.state, two.lineId), line, two.islandId))
    }

    @Test fun `every course line can be saved`() {
        val failed = TestData.catalog.courseIslands.flatMap { TestData.catalog.builtinLines(it.id) }
            .filter { runCatching { WordIslands.saveLine(UserState(), it, "a", WordIslands.ID) }.isFailure }
        assertEquals(emptyList<String>(), failed.map { it.ttsText })
    }

    @Test fun `a line without words of its own is cut at its spaces, and one without kana is refused`() {
        val reply = Sentence("", "", "N4", "駅で会いましょう。", "Let’s meet at the station.", emptyList(), null, emptyList(), null, null, kanaText = "えきで あいましょう。")
        val s = WordIslands.saveLine(UserState(), reply, "a", WordIslands.ID).state.sentences.single()
        assertEquals("えきで あいましょう。", s.kana)
        assertEquals("駅で会いましょう。", s.ttsText)
        val e = assertThrows(BackupException::class.java) { WordIslands.saveLineToNew(UserState(), reply.copy(kanaText = "駅で"), "New", "a") }
        assertTrue(e.message!!, "kana" in e.message!!)
    }
}
