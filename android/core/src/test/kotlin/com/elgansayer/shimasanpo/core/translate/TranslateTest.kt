package com.elgansayer.shimasanpo.core.translate

import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.support.TestData
import com.elgansayer.shimasanpo.core.walk.Lang
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class TranslateTest {
    @get:Rule val folder = TemporaryFolder()

    private val words by lazy {
        WordGlosses((TestData.json("words") as JsonArray).map { (it as JsonArray).map { v -> (v as JsonPrimitive).content } }.map { GlossEntry(it[1], it[2], it[3]) })
    }

    @Test fun splitsWrittenJapaneseIntoWords() {
        val split = words.split("私は昨日、駅で魚を食べました。")
        assertEquals(listOf("私", "は", "昨日", "駅", "で", "魚", "を", "食べました"), split.map { it.text })
        assertEquals("わたしは きのう、 えきで さかなを たべました。", words.reading("私は昨日、駅で魚を食べました。"))
        assertEquals("an inflected word is found by its dictionary form", "食べる", split.last().base)
        assertEquals("to eat", split.last().meaning)
        assertEquals("station", split[3].meaning)
        assertTrue(split.all { it.meaning != null })
    }

    @Test fun endingsStayOnTheirWord() {
        assertEquals("ともだちと はなしているのです。", words.reading("友達と話しているのです。"))
        assertEquals("がくせいです。", words.reading("学生です。"))
    }

    @Test fun courseReadingsWinOverTheDictionary() {
        assertEquals("ひとり", words.split("一人です").first().kana)
        assertEquals("みっか", words.split("三日です").first().kana)
    }

    @Test fun unknownWordsHaveNoMeaningAndNoInventedReading() {
        val name = words.split("ジョンに").first()
        assertEquals(Gloss("ジョン", "ジョン", "ジョン", null), name)
        assertNull("a character without a known reading leaves the whole reading open", words.reading("\u4E02に"))
        assertEquals("Latin text and numbers stay as they are", "iPhone 17に", words.reading("iPhone 17 に"))
        assertEquals(emptyList<Gloss>(), words.split("。！ "))
        assertNull(words.reading(" "))
    }

    @Test fun kanaTextIsSplitToo() {
        assertEquals(listOf("えき", "に", "いきます"), words.split("えき に いきます。").map { it.text })
    }

    /** Every course line has an authored reading, which shows how far a put-together one can be trusted. */
    @Test fun readsTheCourseItself() {
        val lines = (TestData.json("book").jsonObject["sentences"] as JsonArray).map { Sentence.from(it.jsonObject) }
        val bare = Regex("[^\\p{L}\\p{N}]")
        val right = lines.count { bare.replace(words.reading(it.ttsText).orEmpty(), "") == bare.replace(it.kana, "") }
        val split = lines.flatMap { words.split(it.ttsText) }
        val explained = split.count { it.meaning != null }
        assertTrue("readings: $right of ${lines.size}", right >= lines.size * 94 / 100)
        assertTrue("meanings: $explained of ${split.size}", explained >= split.size * 90 / 100)
    }

    @Test fun directionFollowsTheScript() {
        assertEquals(Lang.EN, TranslationInput.target("えきは どこ?"))
        assertEquals(Lang.EN, TranslationInput.target("駅"))
        assertEquals(Lang.JA, TranslationInput.target("Where is it?"))
        assertThrows(AiFailure::class.java) { TranslationInput.check(" \n") }
        assertThrows(AiFailure::class.java) { TranslationInput.check("a".repeat(1001)) }
    }

    @Test fun cacheKeepsTheNewestAndSurvivesARestart() {
        val file = File(folder.root, "translations.json")
        val cache = TranslationCache(file, max = 2)
        val t = Translation("駅", null, "station", "")
        cache.put("a", t); cache.put("b", t)
        cache.get("a")
        cache.put("c", t.copy(kana = "えき"))
        val again = TranslationCache(file, max = 2)
        assertEquals(t, again.get("a"))
        assertNull(again.get("b"))
        assertEquals("えき", again.get("c")!!.kana)
        file.writeText("not json")
        assertNull(TranslationCache(file).get("a"))
        cache.clear()
        assertTrue(!file.exists() && cache.get("a") == null)
    }
}
