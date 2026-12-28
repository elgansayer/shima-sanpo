package com.elgansayer.shimasanpo.core.words

import com.elgansayer.shimasanpo.core.translate.GlossEntry
import com.elgansayer.shimasanpo.core.translate.WordGlosses
import com.elgansayer.shimasanpo.core.words.WordsFixture.writing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WordSplitterTest {
    private fun line(id: String) = WordsFixture.sentences.first { it.id == id }

    private fun single(written: String, reading: String, tokens: List<com.elgansayer.shimasanpo.core.content.Token> = emptyList()): List<GlossedWord> =
        LineWords.single(written, reading, tokens, writing, CutLine(splitter.cut(written, reading), splitter.glosses))

    @Test fun `every course line opens as single words that are explained`() {
        var words = 0
        var explained = 0
        for (s in WordsFixture.sentences) {
            val reading = WordsFixture.kana(s)
            val cuts = splitter.cut(s.ttsText, reading)
            assertTrue(s.id, cuts.isNotEmpty())
            assertEquals(s.id, cuts, WordCut.read(WordCut.write(cuts)))
            val kana = LineWords.of(s.ttsText, reading, false, writing, cuts)
            assertEquals(s.id, reading.filterNot(JapaneseText::isSpace), kana.joinToString("") { it.kana })
            val written = LineWords.of(s.ttsText, reading, true, writing, cuts)
            assertEquals(s.id, s.ttsText.filterNot(JapaneseText::isSpace), written.joinToString("") { it.written })
            val over = written.joinToString("") { w -> w.pieces.joinToString("") { it.ruby ?: it.text } }
            assertEquals("${s.id}: the readings above the kanji", sound(reading), sound(over))
            val open = LineWords.single(s.ttsText, reading, s.tokens, writing, CutLine(cuts, splitter.glosses))
            assertTrue(s.id, open.isNotEmpty() && open.all { it.kana.isNotEmpty() && it.written.isNotEmpty() && it.romaji.isNotEmpty() })
            words += open.size
            explained += open.count { it.meaning.isNotEmpty() }
        }
        assertTrue("$explained of $words words have a meaning", explained >= words * 99 / 100)
        assertTrue("$words words", words > WordsFixture.sentences.size * 9)
        assertTrue("${splitter.glosses.size} entries", splitter.glosses.size < 4000)
    }

    @Test fun `a phrase of the course opens as its words and keeps the phrase`() {
        val s = WordsFixture.sentences.first { it.ttsText == "この自転車が乗りやすいからといって、丈夫だとは限らない。" }
        val words = single(s.ttsText, WordsFixture.kana(s), s.tokens)
        assertEquals(listOf("この", "自転車", "が", "乗り", "やすい"), words.take(5).map { it.written })
        val bicycle = words[1]
        assertEquals("じてんしゃ", bicycle.kana)
        assertEquals("bicycle", bicycle.meaning)
        assertEquals("Just because this bicycle is easy to ride", checkNotNull(bicycle.phrase).meaning.trimEnd(','))
        assertEquals("the dictionary form of an ending", "乗る", checkNotNull(words[3].form).base)
        assertEquals("ga", words[2].romaji)
    }

    @Test fun `a voice gets each particle with its word`() {
        val s = WordsFixture.sentences.first { it.ttsText == "私は学生です。" || WordsFixture.kana(it).filterNot(JapaneseText::isSpace).startsWith("わたしは") }
        val words = LineWords.of(s.ttsText, WordsFixture.kana(s), false, writing, splitter.cut(s.ttsText, WordsFixture.kana(s)))
        assertTrue(LineWords.phrases(words), LineWords.phrases(words).startsWith("わたしは "))
        assertEquals(WordsFixture.kana(s).filterNot(JapaneseText::isSpace), LineWords.phrases(words).filterNot(JapaneseText::isSpace))
    }

    @Test fun `the course's own meaning of a whole word wins`() {
        val s = line("n5-hello-3")
        val words = single(s.ttsText, WordsFixture.kana(s), s.tokens)
        val student = words.first { it.kana == "がくせい" }
        assertEquals(s.tokens.first { it.kana == "がくせい" }.meaning, student.meaning)
        assertNull(student.phrase)
        assertEquals("は after a word is said wa", "wa", words.first { it.kana == "は" }.romaji)
    }

    @Test fun `particles are written on to their word and long kanji runs come apart`() {
        val cuts = splitter.cut("市は長期計画を見直した。", "しは ちょうきけいかくを みなおした。")
        val words = LineWords.of("市は長期計画を見直した。", "しは ちょうきけいかくを みなおした。", true, writing, cuts)
        assertEquals(listOf("市", "は", "長期", "計画", "を", "見直した。"), words.map { it.written })
        assertEquals(listOf(false, true, false, false, true, false), words.map { it.attached })
        assertEquals(listOf(Piece("長期", "ちょうき")), words[2].pieces)
        assertEquals("shi wa chouki keikaku o minaoshita", LineWords.romaji(words))
        assertEquals(listOf("は", "いつ", "です"), splitter.cut("旅行はいつですか。", "りょこうは いつですか。").let { c -> LineWords.of("旅行はいつですか。", "りょこうは いつですか。", false, writing, c) }.map { LineWords.bare(it.kana) }.subList(1, 4))
    }

    @Test fun `a learner's own line works the same and a wrong reading does no harm`() {
        val own = single("明日、友達と映画を見ます！", "あした ともだちと えいがを みます！")
        assertEquals(listOf("明日", "友達", "と", "映画", "を", "見ます"), own.map { it.written })
        assertEquals("見る", checkNotNull(own.last().form).base)
        assertEquals(emptyList<WordCut>(), splitter.cut("明日行きます。", "さようなら。"))
        assertEquals(listOf("えき", "に"), single("えきに いきます。", "えきに いきます。").take(2).map { it.written })
    }

    /** What is read aloud: the course leaves some 、 out of its readings. */
    private fun sound(text: String) = JapaneseText.fold(text).filterNot { it in "、。？！?!" }

    private companion object {
        val splitter by lazy { WordSplitter(WordGlosses((WordsFixture.words + WordsFixture.extra).map { GlossEntry(it.jp, it.k, it.meaning) }), writing) }
    }
}
