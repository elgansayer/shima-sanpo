package com.elgansayer.shimasanpo.packs

import com.elgansayer.shimasanpo.core.audio.Wav
import com.elgansayer.shimasanpo.core.packs.VoicePack
import com.elgansayer.shimasanpo.core.playback.RenderRequest
import com.elgansayer.shimasanpo.core.playback.RenderedClip
import com.elgansayer.shimasanpo.core.playback.SpeechFailure
import com.elgansayer.shimasanpo.tts.ClipCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile
import javax.net.ssl.HttpsURLConnection

/**
 * Recorded Japanese voices: the course spoken once by a good voice, downloaded per level and then
 * played free and offline. A pack holds only Japanese the app ships with; any other text needs
 * another voice. The list of packs and their checksums comes with the app, so nothing is asked
 * of the internet until the learner downloads one, and a changed file is refused.
 */
class VoicePacks(
    private val dir: File,
    val catalog: List<VoicePack>,
    private val cache: ClipCache,
    private val open: (url: String, from: Long) -> Source = ::httpsSource,
) {
    /** The rest of a file from byte [from], which is 0 when the server starts it again. */
    class Source(val stream: InputStream, val from: Long)

    private val opened = ConcurrentHashMap<String, ZipFile>()
    private val _installed = MutableStateFlow<Set<String>>(emptySet())
    /** IDs of the packs on this phone. */
    val installed: StateFlow<Set<String>> = _installed

    init {
        dir.mkdirs()
        // An update can bring a new recording or drop one: a file the list no longer names is of no use.
        val known = catalog.associateBy { file(it).name }
        val halves = catalog.map { part(it).name }.toSet()
        dir.listFiles().orEmpty().forEach { f -> if (known[f.name]?.bytes != f.length() && f.name !in halves) f.delete() }
        _installed.value = catalog.filter { file(it).exists() }.map { it.id }.toSet()
    }

    fun name(voice: String): String? = catalog.firstOrNull { it.voice == voice }?.name

    /** The cache key of [text] in [voice] at [speed], or null when no downloaded pack has it. */
    fun key(voice: String, text: String, speed: Float): String? = find(voice, text)?.let { key(it, text, speed) }

    /** Speaks a line with [voice], or returns null when no downloaded pack has it. */
    suspend fun render(voice: String, request: RenderRequest): RenderedClip? = withContext(Dispatchers.IO) {
        val pack = find(voice, request.text) ?: return@withContext null
        val key = key(pack, request.text, request.speed)
        cache.lookup(key)?.let { (file, info) -> return@withContext RenderedClip(file.toURI().toString(), info.durationMs, key, fromCache = true) }
        if (cache.usableBytes() < MIN_FREE_BYTES) {
            cache.trim(extraNeeded = MIN_FREE_BYTES)
            if (cache.usableBytes() < MIN_FREE_BYTES) throw SpeechFailure.LowStorage("Your phone is almost out of storage. Free some space, then tap Play.")
        }
        val tmp = cache.newTempFile()
        try {
            val zip = zip(pack) ?: return@withContext null
            ClipDecoder.toWav(zip.getInputStream(zip.getEntry(VoicePack.clipName(request.text))).use { it.readBytes() }, request.speed, tmp)
            val (file, info) = cache.publish(key, tmp)
            RenderedClip(file.toURI().toString(), info.durationMs, key)
        } catch (e: Exception) {
            // The learner can remove a pack while a line is being prepared with it.
            if (pack.id !in _installed.value) return@withContext null
            if (e is IOException || e is Wav.Invalid || e is IllegalStateException || e is IllegalArgumentException) {
                throw SpeechFailure.CorruptAudio("A clip of ${pack.name} could not be played. Remove ${pack.level} in Online voices, then download it again.")
            }
            throw e
        } finally {
            tmp.delete()
        }
    }

    /**
     * Downloads [pack], carrying on where an earlier try stopped, and checks it byte for byte before
     * it can be used. [progress] gets the bytes so far.
     */
    suspend fun download(pack: VoicePack, progress: (Long) -> Unit) = withContext(Dispatchers.IO) {
        if (pack.id in _installed.value) return@withContext
        val part = part(pack)
        if (cache.usableBytes() < pack.bytes - part.length() + MIN_FREE_BYTES) throw SpeechFailure.LowStorage("There is not enough free space for ${pack.name} ${pack.level}.")
        try {
            // A finished half that was never checked (the app was closed at that moment) needs no request.
            if (part.length() < pack.bytes) {
                val source = open(pack.url, part.length())
                source.stream.use { input ->
                    FileOutputStream(part, source.from > 0).use { out ->
                        val buf = ByteArray(64 * 1024)
                        var total = source.from
                        while (total <= pack.bytes) {
                            ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            total += n
                            progress(total)
                        }
                    }
                }
            }
        } catch (_: IOException) {
            throw SpeechFailure.Provider("The download stopped. Check the internet connection and the free space.", true)
        }
        if (part.length() != pack.bytes || sha256(part) != pack.sha256) {
            part.delete()
            progress(0)
            throw SpeechFailure.CorruptAudio("The downloaded file is not the one this app expects, so it was deleted.")
        }
        if (!part.renameTo(file(pack))) throw SpeechFailure.LowStorage("The download could not be saved on this phone.")
        _installed.update { it + pack.id }
    }

    suspend fun remove(pack: VoicePack) = withContext(Dispatchers.IO) {
        _installed.update { it - pack.id }
        opened.remove(pack.id)?.close()
        file(pack).delete()
        Unit
    }

    private fun file(pack: VoicePack) = File(dir, "${pack.sha256}.zip")
    private fun part(pack: VoicePack) = File(dir, "${pack.sha256}.part")

    private fun sha256(file: File): String {
        val sha = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = input.read(buf); if (n < 0) break; sha.update(buf, 0, n) }
        }
        return sha.digest().joinToString("") { "%02x".format(it) }
    }

    private fun find(voice: String, text: String): VoicePack? {
        val name = VoicePack.clipName(text)
        return catalog.firstOrNull { it.voice == voice && it.id in _installed.value && zip(it)?.has(name) == true }
    }

    private fun ZipFile.has(name: String): Boolean = try { getEntry(name) != null } catch (_: IllegalStateException) { false } // closed by remove()

    private fun zip(pack: VoicePack): ZipFile? = try {
        opened.computeIfAbsent(pack.id) { ZipFile(file(pack)) }
    } catch (_: IOException) { null }

    private fun key(pack: VoicePack, text: String, speed: Float): String =
        listOf(KEY + pack.voice, pack.sha256.take(12), "%.2f".format(Locale.ROOT, speed), "wav16", text).joinToString("|")

    companion object {
        /** Every key of a recorded clip starts with this. */
        const val KEY = "v1|pack|"
        private const val MIN_FREE_BYTES = 40L * 1024 * 1024

        /** GitHub answers with a redirect to its file store. The platform never follows one from HTTPS to HTTP. */
        private fun httpsSource(url: String, from: Long): Source {
            val conn = URL(url).openConnection() as HttpsURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("User-Agent", "ShimaSanpo-Android")
            conn.setRequestProperty("Accept-Encoding", "identity")
            if (from > 0) conn.setRequestProperty("Range", "bytes=$from-")
            return when (conn.responseCode) {
                200 -> Source(conn.inputStream, 0)
                206 -> Source(conn.inputStream, from)
                else -> { conn.disconnect(); throw IOException("HTTP ${conn.responseCode}") }
            }
        }
    }
}
