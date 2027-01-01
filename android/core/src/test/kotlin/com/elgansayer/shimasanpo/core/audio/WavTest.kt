package com.elgansayer.shimasanpo.core.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The finite lesson audio export (island WAV). Port of the header checks in
 * web/tests/background.test.mjs:80 ("prepares one real mono WAV ... bakes ... silence"):
 * RIFF/WAVE, PCM format 1, 24 kHz, 16-bit mono, real silence between clips.
 */
class WavTest {
    private fun clip(rate: Int, ms: Int, value: Short): File {
        val frames = rate * ms / 1000
        val f = File.createTempFile("clip", ".wav").apply { deleteOnExit() }
        f.outputStream().use { o ->
            o.write(Wav.header(rate, 1, frames * 2L))
            val b = ByteBuffer.allocate(frames * 2).order(ByteOrder.LITTLE_ENDIAN)
            repeat(frames) { b.putShort(value) }
            o.write(b.array())
        }
        return f
    }

    @Test fun lessonIsOneMono16BitWavWithBakedSilence() {
        val a = clip(48_000, 250, 6000)
        val pcm = Wav.readMono(a, Wav.inspect(a), 24_000)
        assertEquals("resampled from 48 kHz to 24 kHz", 6000, pcm.size)

        val out = ByteArrayOutputStream()
        val ms = Wav.writeLesson(out, 24_000, listOf(pcm to 1000L, pcm to 0L))
        assertEquals(1500L, ms)
        val wav = out.toByteArray()
        val v = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals(1, v.getShort(20).toInt())        // PCM
        assertEquals(1, v.getShort(22).toInt())        // mono
        assertEquals(24_000, v.getInt(24))
        assertEquals(16, v.getShort(34).toInt())
        val frames = 6000 + 24_000 + 6000
        assertEquals(frames * 2, v.getInt(40))
        assertEquals(44 + frames * 2, wav.size)
        // Speech, then exactly one second of digital silence, then speech again.
        assertEquals(6000, v.getShort(44 + 5999 * 2).toInt())
        assertEquals(0, v.getShort(44 + 6000 * 2).toInt())
        assertEquals(0, v.getShort(44 + (6000 + 23_999) * 2).toInt())
        assertEquals(6000, v.getShort(44 + (6000 + 24_000) * 2).toInt())

        val f = File.createTempFile("lesson", ".wav").apply { deleteOnExit(); writeBytes(wav) }
        val info = Wav.inspect(f)
        assertEquals(1500L, info.durationMs)
    }

    @Test fun rejectsFilesThatAreNotWav() {
        val f = File.createTempFile("bad", ".wav").apply { deleteOnExit(); writeBytes(ByteArray(100) { 7 }) }
        assertThrows(Wav.Invalid::class.java) { Wav.inspect(f) }
    }

    @Test fun streamedPcmTracksItsByteCountAndRejectsAnOversizeWav() {
        val out = ByteArrayOutputStream()
        val writer = Wav.MonoPcmWriter(out, 24_000)
        writer.write(shortArrayOf(256, -1), 100)
        writer.write(shortArrayOf(7), 0)
        assertEquals(4_806L, writer.dataBytes)
        val wav = Wav.header(24_000, 1, writer.dataBytes) + out.toByteArray()
        val v = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(4_806, v.getInt(40))
        assertEquals(256, v.getShort(44).toInt())
        assertEquals(-1, v.getShort(46).toInt())
        assertEquals(0, v.getShort(48).toInt())
        assertEquals(7, v.getShort(44 + 4_804).toInt())
        assertThrows(IllegalArgumentException::class.java) { writer.write(null, 100_000_000L) }
        assertEquals(4_806L, writer.dataBytes)
    }
}
