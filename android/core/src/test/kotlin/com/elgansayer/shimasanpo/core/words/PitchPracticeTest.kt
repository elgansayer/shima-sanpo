package com.elgansayer.shimasanpo.core.words

import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PitchPracticeTest {
    private fun sine(hz: Double, durationMs: Int, amplitude: Double = 0.5, sr: Int = PitchPractice.SAMPLE_RATE_HZ): ShortArray {
        val count = sr * durationMs / 1000
        return ShortArray(count) { i ->
            (sin(2.0 * PI * hz * i / sr) * amplitude * Short.MAX_VALUE).toInt().toShort()
        }
    }

    @Test
    fun tracksSteadySineWavePitch() {
        val samples = sine(220.0, 200)
        val hz = PitchPractice.estimateFramePitchHz(samples, 0)
        assertNotNull(hz)
        assertTrue("expected ~220Hz, got $hz", hz!! in 209.0..231.0)
    }

    @Test
    fun leavesSilenceAndNoiseBlank() {
        val silence = ShortArray(PitchPractice.SAMPLE_RATE_HZ / 2)
        val silentResult = PitchPractice.analyzeContour(silence)
        assertFalse(silentResult.hasUsablePitch)
        assertTrue(silentResult.frameHz.all { it == null })
        assertTrue(silentResult.confidenceNote.contains("blank", ignoreCase = true))

        val rng = Random(42)
        val noise = ShortArray(PitchPractice.SAMPLE_RATE_HZ / 2) { rng.nextInt(-1800, 1800).toShort() }
        val noiseResult = PitchPractice.analyzeContour(noise)
        assertFalse(noiseResult.hasUsablePitch)
        assertTrue(noiseResult.confidenceNote.contains("uncertain", ignoreCase = true) || noiseResult.confidenceNote.contains("blank", ignoreCase = true))
    }

    @Test
    fun preservesSilentGapAsNullDuringVoicedWord() {
        val voiced = sine(180.0, 180)
        val gap = ShortArray(PitchPractice.SAMPLE_RATE_HZ * 180 / 1000)
        val high = sine(260.0, 180)
        val combined = voiced + gap + high
        val analysis = PitchPractice.analyzeContour(combined)
        assertTrue(analysis.hasUsablePitch)
        assertTrue("expected blank unvoiced gap frames", analysis.normalized.any { it == null })
        val aligned = PitchPractice.alignToMoras(analysis, 3)
        assertEquals(3, aligned.size)
        assertNotNull(aligned[0])
        assertNull("middle silent mora must stay blank", aligned[1])
        assertNotNull(aligned[2])
        assertTrue("second voiced tone should be higher than first", aligned[2]!! > aligned[0]!!)
    }

    @Test
    fun requiresVerifiedReferencePattern() {
        assertFalse(PitchPractice.hasVerifiedReference(emptyList()))
        val index = PitchAccent.parse("雨\tあめ\t1\n")
        val patterns = index.lookup("雨", "あめ")
        assertTrue(PitchPractice.hasVerifiedReference(patterns))
        val text = PitchPractice.describeComparison(patterns.first(), listOf(0.8, null))
        assertTrue(text.contains("あ ref high you higher"))
        assertTrue(text.contains("め ref low you blank"))
    }
}
