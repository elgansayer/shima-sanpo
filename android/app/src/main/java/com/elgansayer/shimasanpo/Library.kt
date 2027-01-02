package com.elgansayer.shimasanpo

import android.content.Context
import android.system.Os
import android.system.OsConstants
import androidx.core.content.edit
import com.elgansayer.shimasanpo.core.progress.ProgressRecord
import kotlinx.serialization.json.*
import com.elgansayer.shimasanpo.core.interop.*
import java.io.File
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import org.json.JSONObject

const val ORIGIN = "https://elgansayer.github.io/shima-courses/"
data class Course(val id: String, val language: String, val title: String, val size: Long, val sha: String, val path: String, val schema: Int, val digest: String,
    val meanings: List<String> = emptyList(), val activities: Set<String> = emptySet())
fun catalog(raw: String): List<Course> {
    val data = JSONObject(raw)
    require(data.getInt("version") == 1)
    val list = data.getJSONArray("courses")
    return List(list.length()) { i ->
        val item = list.getJSONObject(i)
        fun tags(key: String) = item.getJSONArray(key).let { array -> List(array.length()) { array.getString(it) } }
        Course(item.getString("id"), StudyPack.tag(item.getString("language")), item.getString("title"),
            item.getLong("size"), item.getString("sha256"), item.getString("path"), item.getInt("schema"),
            item.optString("digest"), tags("meanings").map(StudyPack::tag), tags("capabilities").toSet()).also {
            require(it.id.matches(Regex("[a-z0-9-]+")) && it.path.matches(Regex("[a-z0-9-]+\\.(db|json)")))
            require(it.size in 1..64L*1024*1024 && it.schema == 2)
        }
    }
}

class Library(context: Context, private val fixture: ((String) -> InputStream)? = null) {
    val personal = File(context.filesDir, "personal").apply { mkdirs() }
    val courses = File(context.noBackupFilesDir, "courses").apply { mkdirs() }
    val japanese = File(context.noBackupFilesDir, "content/content.db")
    private val cache = File(courses, "catalog")
    private val records = context.getSharedPreferences("library-reviews", Context.MODE_PRIVATE)
    private val practice = context.getSharedPreferences("library-practice", Context.MODE_PRIVATE)

    fun practiceSeconds(language: String, day: String): Int = practice.getInt("$day/$language", 0)

    fun recordPractice(language: String, day: String, seconds: Int) {
        if (seconds <= 0) return
        practice.edit { putInt("$day/$language", practiceSeconds(language, day) + seconds) }
    }
    private val restored = File(personal, "archive")
    internal var syncImportDirectory: (File) -> Unit = { directory ->
        val descriptor = Os.open(directory.path, OsConstants.O_RDONLY, 0)
        try {
            check(OsConstants.S_ISDIR(Os.fstat(descriptor).st_mode))
            Os.fsync(descriptor)
        } finally { Os.close(descriptor) }
    }
    private fun imported() = if (restored.exists()) LibraryArchive.parse(Json.parseToJsonElement(restored.readText()).jsonObject)
        else LibraryArchive(emptyList(), emptyMap())

    private fun files(dir: File) = dir.listFiles().orEmpty().filter { it.extension == "json" }
        .map { it to StudyPack.read(it.readText()) }

    private fun personalPacks(archive: LibraryArchive) =
        (files(personal) + archive.packs.map { restored to it }).distinctBy { it.second.source }

    fun packs() = personalPacks(imported()) + files(courses)

    fun grade(key: String, record: ProgressRecord) {
        records.edit { putString(key, record.compactJson().toString()) }
    }

    fun reviews(): Map<String, ProgressRecord> = imported().reviews + records.all.mapValues { (_, value) ->
        LibraryArchive.record(Json.parseToJsonElement(value as String).jsonObject)
    }

    fun archive(): LibraryArchive {
        val saved = imported()
        return LibraryArchive(personalPacks(saved).map { it.second }, reviews())
    }

    /** A restore is additive. Existing local review records win, including after repeated imports. */
    @Synchronized fun restore(archive: LibraryArchive) {
        val previous = imported()
        val combined = LibraryArchive((previous.packs + archive.packs).distinctBy { it.source },
            archive.reviews + previous.reviews)
        replace(restored) { it.writeText(combined.json().toString()) }
    }

    fun importDocument(raw: String): String? {
        val root = Json.parseToJsonElement(raw.removePrefix("\uFEFF")).jsonObject
        if (root["format"] == JsonPrimitive(LibraryArchive.FORMAT)) {
            restore(LibraryArchive.parse(root))
            return null
        }
        return StudyPack.read(raw).also(::save).language
    }

    fun cached() = if (cache.exists()) catalog(cache.readText()) else emptyList()
    private fun stream(path: String): InputStream {
        fixture?.let { return it(path) }
        val connection = URL(ORIGIN + path).openConnection() as javax.net.ssl.HttpsURLConnection
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 10000
        connection.readTimeout = 30000
        check(connection.responseCode == 200)
        return connection.inputStream
    }
    fun refresh(): List<Course> {
        val raw = stream("catalog.json").use { it.bounded(256 * 1024) }
        val result = catalog(raw)
        replace(cache) { it.writeText(raw) }
        return result
    }
    @Synchronized fun save(pack: StudyPack) {
        pack.checkV1Identities()
        val existing = files(personal) + imported().packs.map { restored to it }
        val namespace = pack.v1Namespace
        if (namespace == null) {
            if (existing.any { it.second.source == pack.source }) return
            val file = File(personal, "${java.util.UUID.randomUUID()}.json")
            replace(file) { it.writeText(pack.source.toString()) }
            return
        }

        // Index each archived or local island once so transitive overlaps cannot turn
        // an untrusted library archive into a quadratic search.
        val ordered = existing.filter { it.second.v1Namespace == namespace }
            .sortedWith(compareBy({ if (it.first == restored) 0L else it.first.lastModified() }, { it.first.name }))
        val keysByPack = ordered.map { it.second.v1IslandKeys }
        val byIsland = mutableMapOf<String, MutableList<Int>>()
        keysByPack.forEachIndexed { index, keys ->
            keys.forEach { byIsland.getOrPut(it) { mutableListOf() }.add(index) }
        }
        val pending = ArrayDeque(pack.v1IslandKeys)
        val matched = mutableSetOf<Int>()
        while (pending.isNotEmpty()) {
            byIsland.remove(pending.removeFirst()).orEmpty().forEach { index ->
                if (matched.add(index)) pending.addAll(keysByPack[index])
            }
        }
        val prior = matched.sorted().map(ordered::get)
        if (prior.size == 1 && prior.single().first != restored && prior.single().second.source == pack.source) return

        val combined = StudyPack.mergeV1(prior.map { it.second }, pack)
        val content = combined.source.toString().toByteArray()
        require(content.size <= IslandPack.MAX_BYTES) {
            "This update would make the island pack too large. Nothing was changed."
        }
        val file = File(personal, "${java.util.UUID.randomUUID()}.json")
        replaceSynced(file, content)
        try {
            syncImportDirectory(personal)
        } catch (error: Exception) {
            // This file belongs to the current operation. Never remove an older copy here.
            if (!file.delete()) android.util.Log.w("Library", "Could not roll back the new island pack.")
            throw error
        }
        // Only prune originals once the replacement data and directory entry are synced.
        prior.filter { it.first != restored }.forEach { (original, _) ->
            if (!original.delete()) android.util.Log.w("Library", "Could not remove a superseded island pack.")
        }
        val replacedArchiveSources = prior.filter { it.first == restored }.map { it.second.source }.toSet()
        if (replacedArchiveSources.isNotEmpty()) {
            try {
                val archive = imported()
                val remaining = LibraryArchive(archive.packs.filterNot { it.source in replacedArchiveSources }, archive.reviews)
                replaceSynced(restored, remaining.json().toString().toByteArray())
                syncImportDirectory(personal)
            } catch (_: Exception) {
                android.util.Log.w("Library", "Could not remove a superseded archived island pack.")
            }
        }
    }

    /** The file name is the local receipt, so a retry after a process death cannot write twice. */
    fun saveCreated(pack: StudyPack, operationId: String) {
        require(operationId.matches(Regex("[a-f0-9]{64}")))
        val file = File(personal, "created-$operationId.json")
        if (!file.exists()) replace(file) { it.writeText(pack.source.toString()) }
    }

    /** Append one stable operation to an editable personal Island Pack island. */
    fun appendCreated(file: File, islandId: String, meaning: String, addition: StudyPack) {
        require(file.parentFile?.canonicalFile == personal.canonicalFile && file.isFile)
        val current = StudyPack.read(file.readText())
        val updated = StudyPack.append(current, islandId, meaning, addition)
        replace(file) { it.writeText(updated.source.toString()) }
    }
    fun install(course: Course) {
        require(course.schema == 2)
        val db = course.id == "ja"
        val target = if (db) japanese else File(courses, course.id + ".json")
        replace(target) { tmp ->
            val hash = MessageDigest.getInstance("SHA-256")
            stream(course.path).use { input ->
                tmp.outputStream().use { output ->
                    val bytes = ByteArray(65536)
                    var total = 0L
                    while (true) {
                        val n = input.read(bytes)
                        if (n == -1) break
                        total += n
                        require(total <= course.size)
                        hash.update(bytes, 0, n)
                        output.write(bytes, 0, n)
                    }
                    require(total == course.size)
                    output.fd.sync()
                }
            }
            require(hash.digest().joinToString("") { "%02x".format(it) } == course.sha)
            if (db) com.elgansayer.shimasanpo.data.ContentStore.validate(tmp, course.digest)
            else {
                val pack = StudyPack.read(tmp.readText())
                require(course.activities.isEmpty() || course.activities == pack.activities)
                require(pack.language == course.language && pack.source["version"].toString() == course.schema.toString())
            }
        }
    }
    private fun replaceSynced(target: File, content: ByteArray) {
        replace(target) { staged ->
            staged.outputStream().use { output ->
                output.write(content)
                output.fd.sync()
            }
        }
    }

    private fun replace(target: File, write: (File) -> Unit) {
        target.parentFile!!.mkdirs()
        val file = File.createTempFile("download", ".part", target.parentFile)
        try {
            write(file)
            android.system.Os.rename(file.path, target.path)
        } finally { file.delete() }
    }
}

fun InputStream.bounded(limit: Int = IslandPack.MAX_BYTES): String {
    val bytes = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val n = read(buffer)
        if (n < 0) break
        require(bytes.size() + n <= limit)
        bytes.write(buffer, 0, n)
    }
    return bytes.toByteArray().decodeToString(throwOnInvalidSequence = true)
}
