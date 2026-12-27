package com.elgansayer.shimasanpo

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.audio.Wav
import com.elgansayer.shimasanpo.core.packs.VoicePack
import com.elgansayer.shimasanpo.core.playback.RenderRequest
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.packs.VoicePacks
import com.elgansayer.shimasanpo.tts.ClipCache
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs

/** The phone's own Opus decoder turns a recorded clip into a WAV of the right length, pitch and speed. */
@RunWith(AndroidJUnit4::class)
class VoicePackDecodeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val root = File(instrumentation.targetContext.cacheDir, "voice-pack-test")

    @After fun clean() { root.deleteRecursively() }

    @Test fun speaksARecordedClipAtEverySpeed(): Unit = runBlocking {
        root.deleteRecursively()
        val tone = instrumentation.context.assets.open("tone.opus").use { it.readBytes() }
        val zip = ByteArrayOutputStream().also { out -> ZipOutputStream(out).use { z -> z.putNextEntry(ZipEntry(VoicePack.clipName("トーン"))); z.write(tone) } }.toByteArray()
        val sha = MessageDigest.getInstance("SHA-256").digest(zip).joinToString("") { "%02x".format(it) }
        val pack = VoicePack("tone-n5", "tone", "Tone", "N5", "Test", "トーン", 1, zip.size.toLong(), sha, "https://example.com/tone.zip")
        val packs = VoicePacks(File(root, "packs"), listOf(pack), ClipCache(File(root, "speech")) { 10_000_000 }) { _, _ -> VoicePacks.Source(zip.inputStream(), 0) }
        packs.download(pack) {}

        for (speed in listOf(0.5f, 1f, 1.5f)) {
            val clip = packs.render("tone", RenderRequest("トーン", Lang.JA, speed))!!
            assertTrue("$speed: ${clip.durationMs} ms", abs(clip.durationMs - 1000 / speed) < 60)
            val file = File(Uri.parse(clip.uri).path!!)
            val pcm = Wav.inspect(file).let { Wav.readMono(file, it, it.sampleRate) }
            // A 440 Hz tone crosses zero 880 times a second at any speed.
            val middle = pcm.toList().subList(pcm.size / 4, pcm.size * 3 / 4)
            val crossings = middle.zipWithNext().count { (a, b) -> (a < 0) != (b < 0) }
            assertEquals("pitch at $speed", 880.0, crossings / (middle.size / 24_000.0), 25.0)
        }
        assertTrue(packs.render("tone", RenderRequest("トーン", Lang.JA, 1f))!!.fromCache)
        assertNull(packs.render("tone", RenderRequest("ほかの文", Lang.JA, 1f)))
    }
}
