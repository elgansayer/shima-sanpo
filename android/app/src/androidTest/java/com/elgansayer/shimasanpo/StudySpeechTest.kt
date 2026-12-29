package com.elgansayer.shimasanpo

import android.content.Intent
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.elgansayer.shimasanpo.core.interop.StudyForm
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class StudySpeechTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(inst)

    private fun begin(tag: String, text: String) {
        val context = inst.targetContext
        inst.runOnMainSync {
            StudySpeech.state.value = Speaking()
            StudySpeech.pending = listOf(Cue(0,"text",StudyForm("Original",tag,text)))
            context.startForegroundService(Intent(context,StudySpeech::class.java))
        }
        val deadline = SystemClock.elapsedRealtime() + 20000
        while (SystemClock.elapsedRealtime() < deadline) {
            val state = StudySpeech.state.value
            if (state.duration > 0 || state.missing != null) return
            SystemClock.sleep(50)
        }
        fail("No playback or voice status")
    }

    @Test fun missingVoiceClearsHighlight() {
        begin("qaa", "No installed voice")
        assertNull(StudySpeech.state.value.cue)
        assertNotNull(StudySpeech.state.value.missing)
    }

    @Test fun playbackClockContinuesWithDisplayOff() {
        try {
            begin("es", "¡Hola, María! Muchas gracias. ¡Hasta mañana! ".repeat(5))
            assumeTrue("No installed Spanish voice", StudySpeech.state.value.missing == null)
            inst.runOnMainSync { StudySpeech.current!!.pause() }
            val paused = StudySpeech.state.value.position
            SystemClock.sleep(200)
            assertTrue(kotlin.math.abs(StudySpeech.state.value.position - paused) < 180)
            inst.runOnMainSync {
                StudySpeech.current!!.seek(1200)
                StudySpeech.current!!.rate(0.75f)
                StudySpeech.current!!.play()
            }
            device.sleep()
            val before = StudySpeech.state.value.position
            SystemClock.sleep(1500)
            assertFalse(device.isScreenOn)
            assertTrue(StudySpeech.state.value.position > before + 400)
            assertTrue(StudySpeech.state.value.position > 1200)
        } finally {
            device.wakeUp()
            inst.runOnMainSync { StudySpeech.current?.finish() }
        }
    }
}
