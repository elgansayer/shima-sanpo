package com.elgansayer.shimasanpo.core.study

import com.elgansayer.shimasanpo.core.analysis.DictionaryEntry
import com.elgansayer.shimasanpo.core.analysis.JapaneseSentenceAnalyzer
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.words.WordIslands
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedStudyTest {
    private val send = "android.intent.action.SEND"
    private val source = "  駅へ行く。\n猫がいる。  "
    private val analyzer = JapaneseSentenceAnalyzer(listOf(
        DictionaryEntry("駅", "えき", listOf("station")),
        DictionaryEntry("猫", "ねこ", listOf("cat")),
        DictionaryEntry("行く", "いく", listOf("to go")),
    ))

    @Test fun `plain text keeps the same preview while invalid shares are rejected`() {
        assertEquals(SharedStudy.Input.Text(source), SharedStudy.input(send, "text/plain", source))
        assertEquals(SharedStudy.Input.Unsupported, SharedStudy.input(send, "image/png", source))
        assertEquals(SharedStudy.Input.Unsupported, SharedStudy.input("android.intent.action.PROCESS_TEXT", "text/plain", source))
        assertEquals(SharedStudy.Input.Unsupported, SharedStudy.input(send, "text/plain", null))
        assertEquals(SharedStudy.Input.Unsupported, SharedStudy.input(send, "text/plain", "English"))
        assertEquals(SharedStudy.Input.Unsupported, SharedStudy.input(send, "text/plain", "https://example.com/日本語"))
        assertEquals(SharedStudy.Input.TooLong, SharedStudy.input(send, "text/plain", "猫".repeat(SharedStudy.MAX_LENGTH + 1)))
    }

    @Test fun `vocabulary carries source positions and an independent dictionary form`() {
        val passage = "  駅へ行った。\n猫がいる。  "
        val draft = SharedStudy.draft(passage, analyzer.analyze(passage))
        assertEquals(passage, draft.source)
        assertEquals(listOf("駅へ行った。", "猫がいる。"), draft.sentences.map { it.text })
        val go = draft.sentences.first().words.single { it.written == "行く" }
        assertEquals("行っ", passage.substring(go.start, go.end))
        assertEquals("いく", go.reading)
        assertEquals("to go", go.gloss)
        assertTrue(draft.sentences.all { it.canSave })
    }

    @Test fun `unknown readings do not invent a pronunciation`() {
        val draft = SharedStudy.draft("𠮷。", emptyList())
        assertEquals("𠮷。", draft.sentences.single().text)
        assertFalse(draft.sentences.single().canSave)
        assertTrue(draft.sentences.single().words.isEmpty())
    }

    @Test fun `an empty selection returns the existing state with no rows`() {
        val state = UserState()
        val draft = SharedStudy.draft(source, analyzer.analyze(source))
        val saved = SharedStudy.save(state, draft, emptySet(), emptySet(), "empty")
        assertSame(state, saved.state)
        assertEquals(SharedStudy.SaveResult(0, 0), saved.result)
    }

    @Test fun `only the selected word and sentence are saved and repeated imports are idempotent`() {
        val draft = SharedStudy.draft(source, analyzer.analyze(source))
        val cat = draft.sentences.last().words.single { it.written == "猫" }
        val first = draft.sentences.first()
        val saved = SharedStudy.save(UserState(), draft, setOf(first.start), setOf(cat.start), "first")

        assertEquals(SharedStudy.SaveResult(2, 0), saved.result)
        val byIsland = saved.state.sentences.associateBy { it.islandId }
        val word = byIsland.getValue(WordIslands.ID)
        assertEquals("猫", word.ttsText)
        assertEquals("ねこ", word.kana)
        assertEquals("cat", word.english)
        assertTrue(word.patternNote.isNullOrEmpty())
        val sentence = byIsland.getValue(SharedStudy.SENTENCES_ISLAND_ID)
        assertEquals("駅へ行く。", sentence.ttsText)
        assertTrue(sentence.english.isBlank())
        assertFalse(saved.state.customSentences.toString().contains("猫がいる"))
        assertSame(saved.state, SharedStudy.save(saved.state, draft, setOf(first.start), setOf(cat.start), "retry").state)
        assertEquals(
            SharedStudy.SaveResult(0, 2),
            SharedStudy.save(saved.state, draft, setOf(first.start), setOf(cat.start), "retry").result,
        )
    }

    @Test fun `a sentence can be saved with the word at its first character`() {
        val draft = SharedStudy.draft(source, analyzer.analyze(source))
        val start = draft.sentences.first().start
        val saved = SharedStudy.save(UserState(), draft, setOf(start), setOf(start), "same-offset")
        assertEquals(SharedStudy.SaveResult(2, 0), saved.result)
        assertEquals(listOf("shared-same-offset-$start", "word-same-offset-$start"), saved.state.sentences.map { it.id })
    }
}
