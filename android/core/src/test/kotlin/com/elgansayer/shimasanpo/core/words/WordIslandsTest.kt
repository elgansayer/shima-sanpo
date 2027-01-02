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
        val e = WordIslands.edit(s, WordIslands.ID, "  My trip  ", "#e59ab4", "  Rail  trips  ")
        assertEquals("My trip", e.islands.single().name)
        assertEquals("#e59ab4", e.islands.single().color)
        assertEquals("Rail trips", e.islands.single().category)
        assertEquals(null, WordIslands.edit(e, WordIslands.ID, "My trip", "#e59ab4", "").islands.single().category)
        val other = WordIslands.saveToNew(s, sea, "Trip", "b").state
        assertThrows(BackupException::class.java) { WordIslands.edit(other, WordIslands.ID, " trip ", "#e59ab4", "") }
        assertThrows(BackupException::class.java) { WordIslands.edit(s, WordIslands.ID, " ", "#e59ab4", "") }
        assertThrows(BackupException::class.java) { WordIslands.edit(s, WordIslands.ID, "Trip", "red", "") }
        assertThrows(BackupException::class.java) { WordIslands.edit(s, WordIslands.ID, "Trip", "#e59ab4", "<invalid>") }
        assertThrows(BackupException::class.java) { WordIslands.save(s, train.copy(written = "汽車", kana = "きしゃ"), "c", islandId = "gone") }
        assertThrows(BackupException::class.java) { WordIslands.save(s, train.copy(written = "x", kana = "abc"), "d") }
    }

    @Test fun `a category can be assigned cleared and reused`() {
        val s = WordIslands.save(UserState(), train, "a").state
        assertEquals("Words", s.islands.single().category)
        fun edit(state: UserState, category: String) = WordIslands.edit(state, WordIslands.ID, "Trip", "#e59ab4", category)
        val edited = edit(s, "  旅行  計画  ")
        assertEquals("旅行 計画", edited.islands.single().category)
        assertEquals(s.customSentences, edited.customSentences)
        assertNull(edit(edited, " ").islands.single().category)
        val available = listOf("Zoo", "Travel", "", "Words", "Travel").map { edit(s, it).islands.single() }
        assertEquals(listOf("Words", "Travel", "Zoo"), WordIslands.categories(available))
        assertThrows(BackupException::class.java) { edit(s, "<invalid>") }
        assertThrows(BackupException::class.java) { edit(s, "x".repeat(IslandPack.MAX_CATEGORY + 1)) }
    }
}
