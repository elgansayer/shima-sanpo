package com.elgansayer.shimasanpo.packs

import com.elgansayer.shimasanpo.core.packs.VoicePack
import com.elgansayer.shimasanpo.core.playback.SpeechFailure
import com.elgansayer.shimasanpo.tts.ClipCache
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random

class VoicePacksTest {
    @get:Rule val tmp = TemporaryFolder()
    private val dir by lazy { tmp.newFolder("packs") }
    private val zip = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { z -> z.putNextEntry(ZipEntry(VoicePack.clipName("おはよう。"))); z.write(Random(1).nextBytes(50_000)) }
    }.toByteArray()
    private val pack = VoicePack(
        "v-n5", "v", "Aoi", "N5", "Aoi Studio", "おはよう。", 1, zip.size.toLong(),
        MessageDigest.getInstance("SHA-256").digest(zip).joinToString("") { "%02x".format(it) }, "https://example.com/v-n5.zip",
    )

    /** The first byte the last request asked for. */
    private var asked = -1L

    /** A server that starts the file again whatever it is asked for, unless [resumes]. */
    private fun packs(resumes: Boolean = false, served: () -> InputStream = { zip.inputStream() }) =
        VoicePacks(dir, listOf(pack), ClipCache(File(tmp.root, "speech")) { 1_000_000 }) { url, from ->
            assertEquals(pack.url, url)
            asked = from
            val at = if (resumes) from else 0
            VoicePacks.Source(served().also { it.skip(at) }, at)
        }

    @Test fun aCheckedDownloadIsUsedAndSurvivesARestart() = runBlocking {
        val packs = packs()
        assertNull(packs.key("v", "おはよう。", 1f))
        var last = 0L
        packs.download(pack) { last = it }
        assertEquals(pack.bytes, last)
        assertNotNull(packs.key("v", "おはよう。", 1f))
        assertNull("a line the pack does not hold", packs.key("v", "こんばんは。", 1f))
        assertNull("another voice", packs.key("w", "おはよう。", 1f))

        val again = packs { throw AssertionError("nothing to download") }
        assertEquals(setOf("v-n5"), again.installed.value)
        again.download(pack) {}
        again.remove(pack)
        assertNull(again.key("v", "おはよう。", 1f))
        assertEquals(0, dir.list()!!.size)
    }

    @Test fun aChangedShortOrLongFileIsDeleted() {
        val changed = zip.clone().also { it[100] = (it[100] + 1).toByte() }
        for (served in listOf(changed, zip.copyOf(zip.size - 1), zip + 1)) {
            val packs = packs { served.inputStream() }
            assertThrows(SpeechFailure.CorruptAudio::class.java) { runBlocking { packs.download(pack) {} } }
            assertTrue(packs.installed.value.isEmpty())
            assertEquals(0, dir.list()!!.size)
        }
    }

    @Test fun aBrokenDownloadCarriesOnWhereItStopped() {
        class Cut(private val inner: InputStream, private var left: Int) : InputStream() {
            override fun read(): Int = throw AssertionError("reads whole buffers")
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (left == 0) throw IOException("connection lost")
                return inner.read(b, off, minOf(len, left)).also { left -= it }
            }
        }
        for (resumes in listOf(true, false)) {
            val e = assertThrows(SpeechFailure.Provider::class.java) { runBlocking { packs { Cut(zip.inputStream(), 30_000) }.download(pack) {} } }
            assertTrue(e.message!!.contains("internet connection"))
            val packs = packs(resumes)
            assertTrue("a half file is not a voice", packs.installed.value.isEmpty())
            runBlocking { packs.download(pack) {} }
            assertEquals(30_000L, asked)
            assertNotNull(packs.key("v", "おはよう。", 1f))
            runBlocking { packs.remove(pack) }
        }
    }

    @Test fun filesTheListNoLongerNamesAreDeleted() {
        File(dir.apply { mkdirs() }, "${"b".repeat(64)}.zip").writeBytes(zip)
        File(dir, "${pack.sha256}.zip").writeBytes(ByteArray(3))
        assertTrue(packs().installed.value.isEmpty())
        assertEquals(0, dir.list()!!.size)
    }

    @Test fun theBundledListIsValid() {
        val packs = VoicePack.catalog(File("src/main/assets/voice-packs.json").readText())
        assertFalse(packs.any { it.bytes > 500_000_000 })
    }
}
