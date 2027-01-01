package com.elgansayer.shimasanpo.core.words

import org.junit.Assert.assertEquals
import org.junit.Test

class WordConnectionsTest {
    private fun word(written: String, kana: String, meaning: String = "meaning", level: String = "N5") =
        VocabWord(level, written, kana, meaning)

    @Test fun `compares words by normalized reading and excludes entries already shown`() {
        val bridge = word("橋", "はし")
        val chopsticks = word("箸", "はし")
        val end = word("端", "はし")
        val vocab = Vocabulary(
            listOf(bridge, chopsticks, chopsticks.copy(level = "N4"), end, word("橋脚", "きょうきゃく"), word("箸置き", "はしおき")),
            emptyList(),
        )

        val connections = vocab.connections("「橋」", "ハシ", alreadyShown = listOf(end))
        assertEquals(listOf(chopsticks), connections.sameReading)
        assertEquals(listOf("橋脚"), connections.sharedKanji.map { it.jp })
    }

    @Test fun `ranks shared characters by overlap and only shows three words`() {
        val vocab = Vocabulary(
            listOf(word("食物", "しょくもつ"), word("料理", "りょうり"), word("食料品", "しょくりょうひん"), word("食堂", "しょくどう")),
            emptyList(),
        )

        assertEquals(listOf("食料品", "食物", "料理"), vocab.connections("食料", "しょくりょう").sharedKanji.map { it.jp })
    }

    @Test fun `leaves a one kana particle alone and ignores the iteration mark`() {
        val vocab = Vocabulary(listOf(word("歯", "は"), word("日々", "ひび")), emptyList())
        assertEquals(WordConnections(emptyList(), emptyList()), vocab.connections("は", "は"))
        assertEquals(WordConnections(emptyList(), emptyList()), vocab.connections("人々", "ひとびと"))
    }
}
