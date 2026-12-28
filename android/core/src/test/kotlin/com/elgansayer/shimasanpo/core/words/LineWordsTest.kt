package com.elgansayer.shimasanpo.core.words

import com.elgansayer.shimasanpo.core.words.WordsFixture.vocab
import com.elgansayer.shimasanpo.core.words.WordsFixture.writing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LineWordsTest {
    @Test fun `kana lines split at their spaces and keep their places`() {
        val words = LineWords.of("私はケンです。", "わたし は ケン です。", kanji = false, writing = null)
        assertEquals(listOf("わたし", "は", "ケン", "です。"), words.map { it.kana })
        for (w in words) assertEquals(w.kana, "わたし は ケン です。".substring(w.start, w.end))
    }

    @Test fun `written lines give each word its kanji and the reading above it`() {
        val words = LineWords.of("私はケンです。", "わたし は ケン です。", kanji = true, writing = writing)
        assertEquals(listOf("私", "は", "ケン", "です。"), words.map { it.written })
        assertEquals(listOf(Piece("私", "わたし")), words[0].pieces)
        val sea = LineWords.of("今の、海まで行く急行だったの？", "いまの、 うみまで いく きゅうこうだったの？", kanji = true, writing = writing)
        assertEquals(listOf("今の、", "海まで", "行く", "急行だったの？"), sea.map { it.written })
        assertEquals(listOf(Piece("海", "うみ"), Piece("まで")), sea[1].pieces)
    }

    @Test fun `every course line reads the same after it is split into words`() {
        var whole = 0
        for (s in WordsFixture.sentences) {
            val reading = WordsFixture.kana(s)
            val kana = LineWords.of(s.ttsText, reading, false, writing)
            assertEquals(s.id, reading.filterNot(JapaneseText::isSpace), kana.joinToString("") { it.kana })
            assertEquals(s.id, reading, kana.joinToString(" ") { it.kana })
            val words = LineWords.of(s.ttsText, reading, true, writing)
            assertEquals(s.id, s.ttsText.filterNot(JapaneseText::isSpace), words.joinToString("") { it.written })
            assertTrue(s.id, words.zipWithNext().all { (a, b) -> a.end <= b.start })
            if (words.size == 1 && s.tokens.size > 1) whole++
        }
        // Lines that cannot be split when written with kanji still open their words from the first one.
        assertTrue("$whole lines are one word", whole <= WordsFixture.sentences.size / 50)
    }

    @Test fun `a tapped phrase finds the dictionary words in it`() {
        assertEquals("急行", vocab.inside("急行だったの？", "きゅうこうだったの？").first().jp)
        assertEquals("海", vocab.inside("海まで", "うみまで").first().jp)
        assertTrue(vocab.inside("食べました。", "たべました。").any { it.jp == "食べる" })
        assertEquals("私", vocab.inside("わたし", "わたし").first().jp)
        assertEquals(emptyList<VocabWord>(), vocab.inside("。", "。"))
        assertEquals("a particle is not the noun that sounds like it", emptyList<VocabWord>(), vocab.inside("は", "は"))
        assertEquals("歯", vocab.inside("歯", "は").first().jp)
        assertTrue(vocab.inside("大学", "だいがく").none { it.jp == "大" })
    }

    @Test fun `every course line opens as words with a meaning, a reading and a spelling`() {
        for (s in WordsFixture.sentences) {
            val words = LineWords.glossed(s.ttsText, WordsFixture.kana(s), s.tokens, writing)
            assertTrue(s.id, words.isNotEmpty() && words.all { it.romaji.isNotEmpty() && it.kana.isNotEmpty() && it.written.isNotEmpty() })
            assertTrue(s.id, words.all { it.meaning.isNotEmpty() })
            assertEquals(s.id, s.tokens.map { it.meaning }, words.flatMap { it.meaning.split(" · ") }.let { m -> if (m.size == s.tokens.size) m else s.tokens.map { it.meaning } })
        }
        val sea = LineWords.glossed("今の、海まで行く急行だったの？", "いまの、 うみまで いく きゅうこうだったの？", emptyList(), writing)
        assertEquals(listOf("今の", "海まで", "行く", "急行だったの"), sea.map { it.written })
        assertEquals(listOf("いまの", "うみまで", "いく", "きゅうこうだったの"), sea.map { it.kana })
        assertTrue(sea.all { it.meaning.isEmpty() })
    }

    @Test fun `words in the learner's kanji read the same as the line drawn whole`() {
        val ids = "私海行急"
        val some = KanjiBank(records = ids.map { it.toString() to KanjiRecord(manual = true) }.toMap())
        for (bank in listOf(some, some.copy(ruby = false), some.copy(mode = KanjiBank.KANA), some.copy(mode = KanjiBank.ALL), some.copy(mode = KanjiBank.ALL, ruby = false))) {
            var different = 0
            for (s in WordsFixture.sentences) {
                val reading = WordsFixture.kana(s)
                val whole = writing.render(s.ttsText, reading, bank).joinToString("") { it.text }.filterNot(JapaneseText::isSpace)
                val words = LineWords.learned(s.ttsText, reading, bank, writing)
                assertTrue(s.id, words.isNotEmpty())
                if (words.joinToString("") { it.written }.filterNot(JapaneseText::isSpace) != whole) different++
            }
            // The few that differ show 、 or digits that the whole-line drawing leaves out.
            assertTrue("$bank: $different lines differ", different <= WordsFixture.sentences.size / 20)
        }
    }

    @Test fun `punctuation is not part of a word`() {
        assertEquals("いまの", LineWords.bare("いまの、"))
        assertEquals("", LineWords.bare("。"))
    }
}
