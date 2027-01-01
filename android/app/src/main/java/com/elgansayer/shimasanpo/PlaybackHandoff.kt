package com.elgansayer.shimasanpo

/** Orders an explicit switch between the lesson player and the StudySpeech queue. */
internal object PlaybackHandoff {
    fun toStudySpeech(pauseLesson: () -> Unit, stopLessonSpeech: () -> Unit, start: () -> Unit) {
        pauseLesson()
        stopLessonSpeech()
        start()
    }

    fun toLessonPlayer(stopStudySpeech: () -> Unit, start: () -> Unit) {
        stopStudySpeech()
        start()
    }
}
