package com.elgansayer.shimasanpo.packs

import android.media.MediaCodec
import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.elgansayer.shimasanpo.core.audio.Wav
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Turns a recorded clip into the WAV the player, the exporter and the clip cache use. */
internal object ClipDecoder {
    private const val RATE = 24_000
    private const val STEP_US = 10_000L
    private const val LIMIT_NS = 20_000_000_000L

    private class Pcm(val bytes: ByteArray, val rate: Int, val channels: Int)

    /** Writes [encoded] (Ogg Opus) to [out] at [speed]; the pitch stays the same. */
    fun toWav(encoded: ByteArray, speed: Float, out: File) {
        val pcm = spoken(decode(encoded), speed)
        out.outputStream().use { it.write(Wav.header(pcm.rate, pcm.channels, pcm.bytes.size.toLong())); it.write(pcm.bytes) }
    }

    private fun decode(encoded: ByteArray): Pcm {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(Memory(encoded))
            if (extractor.trackCount == 0) throw IOException("no audio in the clip")
            val format = extractor.getTrackFormat(0)
            extractor.selectTrack(0)
            val decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME) ?: throw IOException("unknown audio")).also { codec = it }
            decoder.configure(format, null, null, 0)
            decoder.start()
            val out = ByteArrayOutputStream()
            val info = MediaCodec.BufferInfo()
            val deadline = System.nanoTime() + LIMIT_NS
            var fed = false
            while (true) {
                if (System.nanoTime() > deadline) throw IOException("the clip took too long to decode")
                if (!fed) {
                    val i = decoder.dequeueInputBuffer(STEP_US)
                    if (i >= 0) {
                        val n = extractor.readSampleData(decoder.getInputBuffer(i)!!, 0)
                        fed = n < 0
                        decoder.queueInputBuffer(i, 0, maxOf(n, 0), if (fed) 0 else extractor.sampleTime, if (fed) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0)
                        if (!fed) extractor.advance()
                    }
                }
                val o = decoder.dequeueOutputBuffer(info, STEP_US)
                if (o < 0) continue
                val chunk = ByteArray(info.size)
                decoder.getOutputBuffer(o)!!.apply { position(info.offset); get(chunk) }
                out.write(chunk)
                decoder.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
            val decoded = decoder.outputFormat
            return Pcm(out.toByteArray(), decoded.getInteger(MediaFormat.KEY_SAMPLE_RATE), decoded.getInteger(MediaFormat.KEY_CHANNEL_COUNT))
        } finally {
            codec?.release()
            extractor.release()
        }
    }

    /** Opus always decodes at 48 kHz; the recordings hold nothing above 12 kHz, so half the samples are enough. */
    @OptIn(UnstableApi::class)
    private fun spoken(pcm: Pcm, speed: Float): Pcm {
        val sonic = SonicAudioProcessor()
        sonic.setSpeed(speed.coerceIn(0.5f, 2f))
        sonic.setOutputSampleRateHz(RATE)
        val format = sonic.configure(AudioProcessor.AudioFormat(pcm.rate, pcm.channels, C.ENCODING_PCM_16BIT))
        if (!sonic.isActive) return pcm
        sonic.flush(AudioProcessor.StreamMetadata.DEFAULT)
        sonic.queueInput(ByteBuffer.allocateDirect(pcm.bytes.size).order(ByteOrder.nativeOrder()).apply { put(pcm.bytes); flip() })
        sonic.queueEndOfStream()
        val out = ByteArrayOutputStream()
        while (!sonic.isEnded) {
            val b = sonic.output
            if (!b.hasRemaining()) break
            out.write(ByteArray(b.remaining()).also(b::get))
        }
        return Pcm(out.toByteArray(), format.sampleRate, format.channelCount)
    }

    private class Memory(private val bytes: ByteArray) : MediaDataSource() {
        override fun getSize(): Long = bytes.size.toLong()
        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            if (position >= bytes.size) return -1
            val n = minOf(size.toLong(), bytes.size - position).toInt()
            bytes.copyInto(buffer, offset, position.toInt(), position.toInt() + n)
            return n
        }
        override fun close() {}
    }
}
