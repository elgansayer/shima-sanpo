package com.elgansayer.shimasanpo

import android.content.Context
<<<<<<< HEAD
import android.system.Os
import android.system.OsConstants
||||||| 5d0509b
=======
import android.net.Uri
>>>>>>> pr108
import androidx.core.content.edit
import com.elgansayer.shimasanpo.core.backup.BackupException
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

/** Re-export time does not change a pack's study content. Keep the source itself for export. */
private fun StudyPack.importKey(): JsonObject = JsonObject(source - "exportedAt")

private val personalLibraryWriteLock = Any()
private const val examplesName = "Examples"

/** Two deliveries from the same content provider can refer to different revisions. */
internal class IslandPackRequest(val uri: Uri)

internal data class LibraryImportResult(val language: String?, val added: Boolean, val firstIslandKey: String? = null)

internal class LibraryImportRejected(message: String) : Exception(message)

private inline fun <T> readImport(block: () -> T): T = try {
    block()
} catch (error: BackupException) {
    val cause = error.message?.takeIf { it == IslandPack.NOT_JAPANESE || it == IslandPack.TOO_LARGE }
    throw LibraryImportRejected(cause ?: IslandPack.NOT_PACK)
} catch (_: Exception) {
    throw LibraryImportRejected(IslandPack.NOT_PACK)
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
        (files(personal) + archive.packs.map { restored to it }).distinctBy { it.second.importKey() }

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
<<<<<<< HEAD
    @Synchronized fun restore(archive: LibraryArchive) {
||||||| 5d0509b
    fun restore(archive: LibraryArchive) {
=======
    fun restore(archive: LibraryArchive): Boolean = synchronized(personalLibraryWriteLock) {
>>>>>>> pr108
        val previous = imported()
        val combined = LibraryArchive((previous.packs + archive.packs).distinctBy { it.importKey() },
            archive.reviews + previous.reviews)
        if (combined == previous) return@synchronized false
        replace(restored) { it.writeText(combined.json().toString()) }
        true
    }

    internal fun importDocument(raw: String): LibraryImportResult {
        val root = readImport { Json.parseToJsonElement(raw.removePrefix("\uFEFF")).jsonObject }
        if (root["format"] == JsonPrimitive(LibraryArchive.FORMAT)) {
            val archive = readImport { LibraryArchive.parse(root) }
            return LibraryImportResult(null, restore(archive))
        }
        val version = (root["version"] as? JsonPrimitive)?.intOrNull
        if (root["format"] == JsonPrimitive("island-pack") && version != null && version > 2) {
            throw LibraryImportRejected(IslandPack.NEWER)
        }
        val pack = readImport { StudyPack.read(raw) }
        val (file, added) = save(pack)
        val key = pack.islands.firstOrNull()?.let { "${file.name}/${it.key}" }
        return LibraryImportResult(pack.language, added, key)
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
<<<<<<< HEAD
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
||||||| 5d0509b
    fun save(pack: StudyPack) {
        if (personalPacks(imported()).any { it.second.source == pack.source }) return
        val file = File(personal, java.util.UUID.randomUUID().toString() + ".json")
        replace(file) { it.writeText(pack.source.toString()) }
=======
    fun save(pack: StudyPack): Pair<File, Boolean> = synchronized(personalLibraryWriteLock) {
        val key = pack.importKey()
        val existing = personalPacks(imported()).firstOrNull { it.second.importKey() == key }
        if (existing != null) return@synchronized existing.first to false
        val file = File(personal, java.util.UUID.randomUUID().toString() + ".json")
        replace(file) { it.writeText(pack.source.toString()) }
        file to true
>>>>>>> pr108
    }

    /** The file name is the local receipt, so a retry after a process death cannot write twice. */
    fun saveCreated(pack: StudyPack, operationId: String): Unit = synchronized(personalLibraryWriteLock) {
        require(operationId.matches(Regex("[a-f0-9]{64}")))
        val file = File(personal, "created-$operationId.json")
        if (!file.exists()) replace(file) { it.writeText(pack.source.toString()) }
    }

    /** Append one stable operation to an editable personal Island Pack island. */
    fun appendCreated(file: File, islandId: String, meaning: String, addition: StudyPack): Unit = synchronized(personalLibraryWriteLock) {
        require(file.parentFile?.canonicalFile == personal.canonicalFile && file.isFile)
        val current = StudyPack.read(file.readText())
        val updated = StudyPack.append(current, islandId, meaning, addition)
        if (updated.source != current.source) replace(file) { it.writeText(updated.source.toString()) }
    }

    private fun exampleOperation(language: String, meaning: String, text: String, gloss: String?) =
        MessageDigest.getInstance("SHA-256")
            .digest("example\u0000$language\u0000$meaning\u0000$text\u0000${gloss.orEmpty()}".toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun examplesIsland(file: File, pack: StudyPack, meaning: String): StudyIsland? {
        if ((pack.source["app"] as? JsonObject)?.get("id") != JsonPrimitive(IslandPack.APP_ID)) return null
        val island = pack.islands.singleOrNull()?.takeIf { it.name == examplesName } ?: return null
        val editable = file.parentFile == personal && file.name.startsWith("created-") && file.extension == "json"
        if (!editable && file != restored) return null
        val extra = (pack.source["extra"] as? JsonObject)?.get(IslandPack.APP_ID) as? JsonObject
        val marked = extra?.get("examplesMeaningLanguage")
        if (marked != null) return island.takeIf { marked == JsonPrimitive(meaning) }
        if (!editable) return null
        // Earlier versions had no marker. Their first line and language choice
        // must match the exact receipt used by the example action.
        val first = island.items.first()
        val text = first.forms.getValue("text").text
        val gloss = first.forms["@$meaning"]?.text
        val receipt = exampleOperation(pack.language, meaning, text, gloss)
        if (file.name != "created-$receipt.json") return null
        val expected = StudyPack.createLines(pack.language, meaning, examplesName, listOf(text to gloss), receipt)
            .islands.single()
        return island.takeIf { it.key == expected.key && first.id == expected.items.single().id }
    }

    /** Keeps an exact example once per study and meaning language. Call from the app's IO scope. */
    fun saveExample(study: String, meaning: String, text: String, gloss: String): Boolean = synchronized(personalLibraryWriteLock) {
        val language = StudyPack.tag(study)
        val target = StudyPack.tag(meaning)
        val translation = gloss.takeIf(String::isNotBlank)
        val form = "@$target"
        val candidates = personalPacks(imported()).filter { (_, pack) -> pack.language == language }
            .mapNotNull { (file, pack) -> examplesIsland(file, pack, target)?.let { file to it } }
        if (candidates.any { (_, island) -> island.items.any { it.forms["text"]?.text == text && it.forms[form]?.text == translation } }) {
            return@synchronized false
        }
        val operation = exampleOperation(language, target, text, translation)
        val addition = StudyPack.createLines(language, target, examplesName, listOf(text to translation), operation)
        val destination = candidates.firstOrNull { (file, _) -> file != restored }
        if (destination == null) {
            val receipt = File(personal, "created-$operation.json")
            check(!receipt.exists()) { "An unrelated file occupies the saved example’s receipt." }
            val extra = buildJsonObject {
                put(IslandPack.APP_ID, buildJsonObject { put("examplesMeaningLanguage", target) })
            }
            val scoped = addition.copy(source = JsonObject(addition.source + ("extra" to extra)))
            saveCreated(scoped, operation)
        } else {
            appendCreated(destination.first, destination.second.key.substringAfter('/'), target, addition)
        }
        true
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
