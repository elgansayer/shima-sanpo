package com.elgansayer.shimasanpo.core.words

import com.elgansayer.shimasanpo.core.content.Sentence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LessonExamplesTest {
    private fun line(id: String, written: String, kana: String, cuts: String, glosses: Map<Int, WordGloss> = emptyMap()) =
        Sentence(id, "lesson-$id", "N5", written, "", emptyList(), null, emptyList(), null, null, kanaText = kana) to
            CutLine(WordCut.read(cuts), glosses)

    @Test fun spellingAndReadingMustMatchTheSameWholeWord() {
        val examples = LessonExamples(sequenceOf(
            line("wrong-reading", "一日", "ついたち", "4/2"),
            line("split", "一日 一人", "ついたち いちにん", "5/2 4/2"),
            line("compound", "一日中", "いちにちじゅう", "7/3"),
            line("exact", "一日。", "いちにち。", "5/3"),
        ))
        assertEquals(listOf("exact"), examples.matching("一日", "イチニチ").map { it.line.id })
        assertTrue(examples.matching("日", "ひ").isEmpty())
        assertTrue(examples.matching("未知", "みち").isEmpty())
    }

    @Test fun attestedInflectionsFollowExactExamplesAndDuplicateLessonsAreHidden() {
        val inflected = line("past", "食べました。", "たべました。", "6:0", mapOf(0 to WordGloss("食べる", "たべる", "eat")))
        val exact = line("original", "食べる。", "たべる。", "4")
        val otherExact = line("exact", "朝 食べる。", "あさ たべる。", "3/1 4")
        val duplicate = otherExact.first.copy(id = "copy") to otherExact.second
        val examples = LessonExamples(sequenceOf(inflected, exact, otherExact, duplicate))
        val result = LessonExamples.select(examples.matching("食べる", "たべる").asSequence(), original = "original")
        assertEquals(listOf("exact", "past"), result.map { it.line.id })
        assertEquals(listOf(false, true), result.map { it.inflected })
        assertEquals(3, result.first().at)
        assertEquals(listOf("past"), examples.matching("食べました", "たべました").map { it.line.id })
    }

    @Test fun anUnmatchedGlossReadingDoesNotInventAnInflection() {
        val wrong = line("wrong", "明いた", "あいた", "3:0", mapOf(0 to WordGloss("明く", "ひらく", "open")))
        assertTrue(LessonExamples(sequenceOf(wrong)).matching("明く", "ひらく").isEmpty())
    }
}
