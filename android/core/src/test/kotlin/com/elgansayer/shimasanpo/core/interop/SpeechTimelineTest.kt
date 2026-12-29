package com.elgansayer.shimasanpo.core.interop

import org.junit.Assert.*
import org.junit.Test

class SpeechTimelineTest {
    @Test fun positionSelectsTheCorrectOccurrenceAfterSeekAndPause() {
        val text = "猫猫، é أهلاً"
        val clock = SpeechTimeline(24000, listOf(0 to 0, 6000 to 1, 12000 to 4, 18000 to 7), text)
        assertEquals(listOf(0,1,1,4,7,1), listOf(0,250,250,501,900,320).map(clock::offsetAt))
    }

    @Test fun missingOrAmbiguousFramesUseSentenceFallback() {
        val text = "تجربة"
        for (frames in listOf(emptyList(),listOf(0 to 1),listOf(420 to 0, 420 to 2),listOf(420 to 42))) {
            assertNull(SpeechTimeline(16000,frames,text).offsetAt(1000))
        }
    }
}
