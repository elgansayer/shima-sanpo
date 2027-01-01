package com.elgansayer.shimasanpo.core.analysis

import java.io.FileInputStream
import java.io.File
import kotlin.system.measureTimeMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JapaneseSentenceAnalyzerTest {
    private val analyzer = JapaneseSentenceAnalyzer(listOf(
        DictionaryEntry("帰る", "かえる", listOf("to return"), listOf("verb")),
        DictionaryEntry("電話", "でんわ", listOf("telephone; phone call"), listOf("noun")),
        DictionaryEntry("駅", "えき", listOf("station")),
    ))

    @Test fun keepsExactSpansPunctuationAndUnknownNames() {
        val source = "駅でミナトに会った！"
        val words = analyzer.analyze(source)
        assertEquals(source, words.filterNot { it.grammarPhrase }.joinToString("") { it.text })
        assertTrue(words.any { it.text == "！" })
        assertTrue(words.any { it.text == "ミナト" && it.source == GlossSource.UNKNOWN })
        words.filterNot { it.grammarPhrase }.forEach { assertEquals(it.text, source.substring(it.start, it.end)) }
    }

    @Test fun exactLookupIncludesWholeCompoundAndReadingMatches() {
        val compound = DictionaryEntry("電話番号", "でんわばんごう", listOf("phone number"))
        val kana = DictionaryEntry("でんわばんごう", "でんわばんごう", listOf("telephone number"))
        val lookup = JapaneseSentenceAnalyzer(listOf(compound, kana))
        assertEquals(listOf(compound), lookup.lookupWord("電話番号"))
        assertEquals(listOf(kana, compound), lookup.lookupWord("でんわばんごう"))
        assertEquals(listOf(compound, kana), lookup.lookupWord("デンワバンゴウ"))
        assertTrue(lookup.lookupWord("電話").isEmpty())
    }

    @Test fun linksInflectionToDictionaryFormAndAddsGrammarUnit() {
        val source = "帰ったら電話してね。"
        val spans = analyzer.analyze(source)
        val returnVerb = spans.first { it.text == "帰っ" }
        assertEquals("帰る", returnVerb.base)
        assertEquals("帰る", returnVerb.entry?.written)
        assertNotNull(returnVerb.conjugation)
        val phrase = spans.first { it.grammarPhrase && it.text == "たら" }
        assertEquals("if; when", phrase.meaning)
        assertEquals("。", spans.first { it.text == "。" }.text)
    }

    @Test fun dictionaryAndRuleSourcesAreDifferent() {
        val spans = analyzer.analyze("駅から帰る")
        assertTrue(spans.any { it.text == "駅" && it.source == GlossSource.DICTIONARY })
        assertTrue(spans.filter { it.text == "から" }.all { it.source != GlossSource.DICTIONARY })
    }

    @Test fun grammarPhrasesFollowTokenizerBoundaries() {
        listOf("あたらしい", "さよなら", "とても").forEach { word ->
            assertTrue("$word must not be split into a grammar phrase", analyzer.analyze(word).none { it.grammarPhrase })
        }
        val actual = analyzer.analyze("食べてから駅へ行く")
        assertTrue(actual.any { it.grammarPhrase && it.text == "てから" })
    }

    @Test fun particlesDoNotInheritUnrelatedDictionaryHomophones() {
        val homophone = JapaneseSentenceAnalyzer(listOf(DictionaryEntry("葉", "は", listOf("leaf"))))
        val spans = homophone.analyze("葉は青い")
        assertTrue(spans.any { it.text == "葉" && it.meaning == "leaf" && it.source == GlossSource.DICTIONARY })
        assertTrue(spans.any { it.text == "は" && it.meaning == "topic marker" && it.source == GlossSource.RULE })
        assertTrue(homophone.analyze("未知のミナト").any { it.text == "ミナト" && it.source == GlossSource.UNKNOWN })
    }

    @Test fun bundledJmdictPackLoadsAndAnalyzesRealSentences() {
        val pack = File("../../dictionary/packs/ja-jmdict-common.jsonl.gz")
        assertTrue("JMdict common pack must be present for this test", pack.isFile)
        lateinit var analyzer: JapaneseSentenceAnalyzer
        val loadMs = measureTimeMillis { analyzer = JapaneseSentenceAnalyzer.fromJmdictGzip(FileInputStream(pack)) }
        val source = "帰ったら電話してね。"
        val spans = analyzer.analyze(source)
        assertEquals(source, spans.filterNot { it.grammarPhrase }.joinToString("") { it.text })
        assertTrue(spans.any { it.base == "帰る" && it.source == GlossSource.DICTIONARY })
        assertTrue(spans.any { it.base == "電話" && it.source == GlossSource.DICTIONARY })
        assertTrue(spans.any { it.grammarPhrase && it.text == "たら" })
        assertTrue(spans.any { it.text == "。" })
        assertTrue(analyzer.analyze("ミナト駅").any { it.text == "ミナト" })
        println("JMdict gzip=${pack.length()} bytes load=${loadMs}ms; analysis spans=${spans.size}")
    }

    @Test fun realKaikkiPackKeepsFormsGlossLanguageAndSourcePages() {
        val packFile = File("../../dictionary/packs/fr-kaikki-en.jsonl.gz")
        assertTrue("French Kaikki pack must be available for this test", packFile.isFile)
        val pack = packFile.inputStream().use { KaikkiPackReader.readGzip(it, "fr", "French") }
        assertEquals("fr", pack.studyLanguage)
        assertEquals("en", pack.meaningLanguage)
        assertTrue(pack.entries.size > 100_000)
        val grat = pack.lookup("gratuit")
        assertNotNull(grat)
        assertTrue(grat!!.senses.first().contains("free"))
        assertTrue(grat.forms.contains("gratuite"))
        assertTrue(grat.sourceUrl!!.startsWith("https://en.wiktionary.org/wiki/gratuit#French"))
        assertEquals("CC-BY-SA-4.0", pack.licence)
    }
}
