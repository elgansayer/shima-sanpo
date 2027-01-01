package com.elgansayer.shimasanpo.core.exams

import com.elgansayer.shimasanpo.core.translate.GlossEntry
import com.elgansayer.shimasanpo.core.translate.WordGlosses
import com.elgansayer.shimasanpo.core.words.JapaneseText
import com.elgansayer.shimasanpo.core.words.WordSplitter
import com.elgansayer.shimasanpo.core.words.WordsFixture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamWordsTest {
    private val dictionary = Dictionary.value
    private val splitter = WordSplitter(dictionary, WordsFixture.writing)
    private fun item(passage: String, ask: String = "", options: List<String> = listOf(""), why: String = "") = ExamItem("Vocabulary", "", passage, ask, options, why, null)
    private fun lines(item: ExamItem, text: String = item.passage) = ExamWords.lines(item, text, dictionary, splitter)

    /** The word a tap on [on] in [text] opens, in kana. */
    private fun tapped(item: ExamItem, on: String, text: String = item.passage): String {
        val lines = lines(item, text)
        val (i, at) = checkNotNull(ExamWords.find(lines, text.indexOf(on)))
        return lines[i].kana.drop(at).substringBefore(' ')
    }

    @Test fun `a gap is filled with the answer and opens it`() {
        val q = item("父（　）いっしょに写真をとりました。", "（　）に入るものはどれですか。", listOf("と", "の"))
        assertEquals(listOf("父といっしょに写真をとりました。"), lines(q).map { it.written })
        assertTrue(tapped(q, "写真").startsWith("しゃしん"))
        assertTrue(tapped(q, "父").startsWith("ちち"))
    }

    @Test fun `the marks around a tested word are left out`() {
        val q = item("かさをさしました。外は【雨】です。")
        assertEquals(listOf("かさをさしました。", "外は雨です。"), lines(q).map { it.written })
        assertTrue(tapped(q, "雨").startsWith("あめ"))
    }

    @Test fun `a sentence to put together is whole`() {
        val q = item(
            "品質を ★  ＿  ＿  ＿ 判断するべきだ。", "四つをならべると、★に入るものはどれですか。", listOf("考慮", "に", "入れた", "上で"),
            "Reconstruct the sentence in this order. 品質を考慮に入れた上で判断するべきだ。 The starred slot is number 1.",
        )
        assertEquals("品質を考慮に入れた上で判断するべきだ。", lines(q).joinToString("") { it.written })
    }

    @Test fun `the other gaps of a text do not give their answers away`() {
        val q = item("春になる（1）花が咲きます。花を見に行け（2）。", "（2）に入るものはどれですか。", listOf("ませんでした", "ます"))
        assertEquals(listOf("春になる花が咲きます。", "花を見に行けませんでした。"), lines(q).map { it.written })
    }

    @Test fun `a real prompt keeps its blank and opens its words`() {
        val bank = PaperBank.of(WordsFixture.papers)
        for ((form, index, answer) in listOf(Triple(0, 10, "舗"), Triple(3, 12, "識"))) {
            val q = bank.paper("N2", form)[index]
            assertEquals("（　）に入る漢字はどれですか。", q.ask)
            assertEquals(answer, q.options.first())
            val passage = lines(q, q.passage).joinToString("") { it.written }
            assertTrue(passage, passage.contains(answer))
            val prompt = lines(q, q.ask).joinToString("") { it.written }
            assertFalse(prompt, prompt.contains(answer))
            assertEquals("に入る漢字はどれですか。", prompt)
            assertTrue(tapped(q, "入", q.ask).startsWith("はいる"))
        }
    }

    private object Dictionary {
        val value by lazy { WordGlosses((WordsFixture.words + WordsFixture.extra).map { GlossEntry(it.jp, it.k, it.meaning) }) }
    }

    @Test fun `every question of every paper opens as words`() {
        val bank = PaperBank.of(WordsFixture.papers)
        var pieces = 0
        var letters = 0
        var covered = 0
        for (item in bank.papers.values.flatten().flatten().distinct()) for (text in listOf(item.passage, item.ask) + item.options) {
            val lines = lines(item, text)
            pieces += lines.size
            for (l in lines) {
                assertTrue(l.written, l.kana.isNotEmpty() && !JapaneseText.hasHan(l.kana))
                assertFalse(l.written, l.written.any { it in "【】（）★＿" })
            }
            for (i in text.indices) if (JapaneseText.hasHan(text[i].toString())) {
                letters++
                if (lines.any { i in it.from..it.to }) covered++
                ExamWords.find(lines, i)?.let { (n, at) -> assertTrue(at in lines[n].kana.indices) }
            }
        }
        assertTrue("$covered of $letters kanji open", covered >= letters * 98 / 100)
        assertTrue("$pieces lines", pieces > 5000)
    }
}
