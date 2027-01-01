package com.elgansayer.shimasanpo.core.words

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordDetailsTest {
    @Test fun relationshipsRespectReadingAndSenseRestrictions() {
        val words = """
            {"h":"1","k":["厚い","篤い"],"r":["あつい","あちい"],"rk":{"あちい":["篤い"]},"s":[{"i":1,"k":["厚い"],"g":["thick"],"a":[{"h":"2","i":2,"k":"薄い","r":"うすい"}]},{"i":2,"k":["篤い"],"r":["あつい"],"g":["cordial"]}]}
            {"h":"2","k":["薄い"],"r":["うすい"],"s":[{"i":1,"g":["weak"]},{"i":2,"g":["thin"]}]}
            {"h":"3","k":["熱い"],"r":["あつい"],"s":[{"i":1,"g":["hot"]}]}
            {"h":"4","k":["本"],"r":["ほん","もと"],"s":[{"i":1,"r":["ほん"],"g":["counter for long things"],"p":["ctr"]},{"i":2,"r":["もと"],"g":["basis"]}]}
            {"h":"5","k":["架空"],"r":["かくう"],"s":[{"i":1,"g":["imagined"],"a":[{"h":"999"},{"h":"2","i":3}]}]}
            {"h":"6","k":["想像"],"r":["そうぞう"],"s":[{"i":1,"g":["imagination"],"a":[{"h":"4","k":"本"}]}]}
        """.trimIndent()
        val kanji = """{"u":"学","m":["learning"],"o":["ガク"],"k":["まな.ぶ"]}"""
        val details = WordDetails(words.byteInputStream(), kanji.byteInputStream())
        val thick = details.lookup("厚い", "アツイ").single()
        assertEquals("1", thick.id)
        assertEquals(listOf(WordOpposite(DictionaryWord("2", "薄い", "うすい", listOf("thin")), "thick", "1")), thick.opposites)
        assertTrue(details.lookup("厚い", "あちい").isEmpty())
        assertTrue(details.lookup("篤い", "あちい").single().opposites.isEmpty())
        assertTrue(details.lookup("熱い", "あつい").single().opposites.isEmpty())
        assertEquals(listOf("counter for long things"), details.lookup("本", "ほん").single().counters)
        assertTrue(details.lookup("本", "もと").single().counters.isEmpty())
        assertTrue(details.lookup("架空", "かくう").single().opposites.isEmpty())
        assertEquals("ほん", details.lookup("想像", "そうぞう").single().opposites.single().word.reading)
        assertEquals(KanjiDetail(listOf("learning"), listOf("ガク"), listOf("まな.ぶ")), details.kanji["学"])
    }

    @Test fun bundledLexicalDataContainsAttestedExamples() {
        val packs = File("../../dictionary/packs")
        val details = WordDetails(
            packs.resolve("ja-jmdict-common.jsonl.gz").inputStream(),
            packs.resolve("ja-kanjidic2-common.jsonl.gz").inputStream(),
        )
        val hot = details.lookup("暑い", "あつい").flatMap { it.opposites }
        assertTrue(hot.any { it.word.written == "寒い" && it.word.reading == "さむい" })
        assertTrue(details.lookup("厚い", "あつい").all { it.opposites.isEmpty() })
        assertTrue(details.lookup("カ国", "かこく").any { it.id == "2086750" && it.counters.isNotEmpty() })
        assertTrue("ガク" in details.kanji.getValue("学").on)
    }
}
