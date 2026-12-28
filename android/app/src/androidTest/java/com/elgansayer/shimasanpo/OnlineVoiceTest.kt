package com.elgansayer.shimasanpo

import com.elgansayer.shimasanpo.core.providers.ProviderCatalog
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.lesson.LessonRules
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.playback.RenderRequest
import com.elgansayer.shimasanpo.core.providers.ProviderId
import com.elgansayer.shimasanpo.core.walk.Lang
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.net.URI
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A line spoken by a voice from the network, on this version of Android, by a stand-in for the VOICEVOX engine. */
@RunWith(AndroidJUnit4::class)
class OnlineVoiceTest {
    private val graph = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ShimaSanpoApp).graph
    private val server = MockServer()

    @Before fun choose(): Unit = runBlocking {
        server.answer = { if (it.line.contains("/synthesis")) tone() else "{}".toByteArray() }
        graph.providerPrefs.setConsent(ProviderId.VOICEVOX, true, ProviderCatalog.of(ProviderId.VOICEVOX).consentVersion)
        graph.ready.await().repo.replaceAll(UserState(), "test")
        graph.ready.await().repo.update { s ->
            listOf("provider" to "voicevox", "voicevoxUrl" to server.base, "voicevoxSpeaker" to "3").fold(s) { st, (k, v) -> LessonRules.withSetting(st, k, v) }
        }
    }

    @After fun restore(): Unit = runBlocking {
        graph.ready.await().repo.replaceAll(UserState(), "test")
        graph.providerPrefs.setConsent(ProviderId.VOICEVOX, false, "test")
        server.close()
    }

    @Test fun aLineIsAskedForAndKept(): Unit = runBlocking {
        val clip = graph.renderer.render(RenderRequest("ねこ と いぬ ${System.nanoTime()}", Lang.JA, 1f))
        assertTrue("about half a second, but ${clip.durationMs} ms", clip.durationMs in 300..1_000)
        assertTrue(File(URI(clip.uri)).length() > 44)
        assertEquals(listOf("audio_query", "synthesis"), server.requests.map { it.line.substringAfter("/").substringBefore("?") })
        assertTrue("the text is in the address, encoded", server.requests.first().line.contains("%E3%81%AD%E3%81%93%20%E3%81%A8"))
    }

    /** Half a second of a square wave, 24 kHz mono. */
    private fun tone(): ByteArray {
        val samples = 12_000
        val b = ByteBuffer.allocate(44 + samples * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + samples * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(24_000).putInt(48_000).putShort(2).putShort(16).put("data".toByteArray()).putInt(samples * 2)
        repeat(samples) { b.putShort(if (it / 30 % 2 == 0) 6000 else -6000) }
        return b.array()
    }
}
