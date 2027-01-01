package com.elgansayer.shimasanpo.tts

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.elgansayer.shimasanpo.core.walk.Lang
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VoiceRulesTest {
    private fun voice(name: String, locale: Locale, quality: Int, network: Boolean = false, features: Set<String> = emptySet()) =
        Voice(name, locale, quality, Voice.LATENCY_NORMAL, network, features)

    @Test fun automaticUsesQualityThenCourseAccentAndHonoursExplicitChoices() {
        val uk = voice("uk", Locale.UK, Voice.QUALITY_NORMAL)
        val us = voice("us", Locale.US, Voice.QUALITY_HIGH)
        val betterUk = voice("better-uk", Locale.UK, Voice.QUALITY_HIGH)
        assertEquals(us, VoiceRules.choose(listOf(uk, us), Lang.EN, ""))
        val all = listOf(uk, us, betterUk)
        assertEquals(listOf(betterUk, us, uk), VoiceRules.ranked(all, Lang.EN))
        assertEquals(uk, VoiceRules.choose(all, Lang.EN, "uk"))
    }

    @Test fun evenSavedNamesCannotSelectOnlineMissingOrWrongLanguageVoices() {
        val local = voice("local", Locale.JAPAN, Voice.QUALITY_NORMAL)
        val all = listOf(
            local,
            voice("online", Locale.JAPAN, Voice.QUALITY_HIGH, network = true),
            voice("missing", Locale.JAPAN, Voice.QUALITY_HIGH, features = setOf(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)),
            voice("english", Locale.US, Voice.QUALITY_HIGH),
        )
        assertEquals(listOf(local), VoiceRules.ranked(all, Lang.JA))
        all.forEach { assertEquals(local, VoiceRules.choose(all, Lang.JA, it.name)) }
    }

    @Test fun rejectedVoicesAreSkippedOnceInPreferenceOrder() {
        val saved = voice("saved", Locale.UK, Voice.QUALITY_LOW)
        val best = voice("best", Locale.US, Voice.QUALITY_HIGH)
        val usable = voice("usable", Locale.UK, Voice.QUALITY_NORMAL)
        val tried = mutableListOf<Voice>()
        val selected = VoiceRules.choose(listOf(usable, saved, best), Lang.EN, saved.name) {
            tried.add(it)
            it == usable
        }
        assertEquals(listOf(saved, best, usable), tried)
        assertEquals(usable, selected)
    }
}
