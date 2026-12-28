package com.elgansayer.shimasanpo.core.content

import com.elgansayer.shimasanpo.core.support.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LineSearchTest {
    private val catalog = TestData.catalog
    private val search = LineSearch(catalog.courseIslands.flatMap { catalog.builtinLines(it.id) })

    private fun has(word: String, text: String) = " $word " in LineSearch.spaced(text)

    @Test fun wholeWordsComeFirst() {
        for (word in listOf("hot", "rain", "eat", "tea")) {
            val hits = search.find(word)
            val whole = hits.takeWhile { has(word, it.english) }
            assertTrue("$word: ${hits.take(3).map { it.english }}", whole.isNotEmpty())
            assertEquals("no whole word after the others", 0, hits.drop(whole.size).count { has(word, it.english) })
        }
    }

    @Test fun findsPhrasesKanaWritingAndRomaji() {
        val l = catalog.builtinLines(catalog.courseIslands.first().id).first()
        for (query in listOf(l.english, l.english.uppercase(), l.kana, l.kana.replace(" ", ""), l.ttsText, l.romaji)) assertTrue(query, l in search.find(query))
        assertTrue(search.find("bus stop").isNotEmpty())
        assertEquals("either kana finds the same", search.find("バス").map { it.id }, search.find("ばす").map { it.id })
    }

    @Test fun nothingComesFromAnEmptyOrStrangeSearch() {
        assertEquals(0, search.find("  ").size)
        assertEquals(0, search.find("。、").size)
        assertEquals(0, search.find("zzqx").size)
    }

    @Test fun wordsAreSetApartInAnyScript() {
        assertEquals(" dont stop ", LineSearch.spaced("Don’t  stop!"))
        assertEquals(" きょう は ばす ", LineSearch.spaced("きょう は バス。"))
        assertEquals(" ", LineSearch.spaced(""))
    }
}
