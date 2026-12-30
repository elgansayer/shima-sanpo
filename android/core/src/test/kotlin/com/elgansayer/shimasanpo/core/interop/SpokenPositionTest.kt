package com.elgansayer.shimasanpo.core.interop

import com.elgansayer.shimasanpo.core.words.LineWords
import com.elgansayer.shimasanpo.core.words.WordCut
import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenPositionTest {
    @Test fun kanjiOffsetsAndClockBothFollowKanaCuts() {
        val cuts = WordCut.read("3/1 -1 2")
        val words = LineWords.of("私も行く", "わたしもいく", false, null, cuts)
        val timing = SpokenPosition.japanese("私も行く", words, cuts)
        assertEquals(3..3, timing.at(20, 600, 1))
        assertEquals(4..5, timing.at(20, 600, 2))
        assertEquals(4..5, timing.at(520, 600, null))
        assertEquals(0..2, timing.at(130, 600, null))
        assertEquals(0..5, timing.at(0, 0, null))
    }

    @Test fun repeatedEnglishWordsUseOffsetsAndSeekBackwards() {
        val timing = SpokenPosition.english("Wait, wait!")
        assertEquals(6..9, timing.at(5, 750, 6))
        assertEquals(6..9, timing.at(749, 750, null))
        assertEquals(0..3, timing.at(1, 750, null))
    }
}
