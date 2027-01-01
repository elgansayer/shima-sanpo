package com.elgansayer.shimasanpo

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackHandoffTest {
    @Test fun startingStudySpeechPausesTheLessonAndKeepsItsCueBeforeReplacingSpeech() {
        val events = mutableListOf<String>()
        PlaybackHandoff.toStudySpeech(
            pauseLesson = { events += "pause lesson at current cue" },
            stopLessonSpeech = { events += "finish prior study queue" },
            start = { events += "start selected study island" },
        )
        assertEquals(
            listOf("pause lesson at current cue", "finish prior study queue", "start selected study island"),
            events,
        )
    }

    @Test fun startingCoursePlaybackFinishesStudySpeechBeforeStartingTheLessonCue() {
        val events = mutableListOf<String>()
        PlaybackHandoff.toLessonPlayer(
            stopStudySpeech = { events += "finish study queue" },
            start = { events += "start lesson cue" },
        )
        assertEquals(listOf("finish study queue", "start lesson cue"), events)
    }
}
