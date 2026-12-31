package com.elgansayer.shimasanpo.explain

import android.database.sqlite.SQLiteDatabase
import android.content.Context
import com.elgansayer.shimasanpo.core.analysis.DictionaryEntry
import com.elgansayer.shimasanpo.core.analysis.KaikkiPackReader
import com.elgansayer.shimasanpo.core.providers.HttpRequest
import com.elgansayer.shimasanpo.core.providers.HttpTransport
import com.elgansayer.shimasanpo.core.providers.UrlConnectionTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class OptionalDictionaryPack(
    val id: String,
    val studyLanguage: String,
    val meaningLanguage: String,
    val section: String,
    val path: String,
    val entryCount: Int,
    val expandedBytes: Long,
    val bytes: Long,
    val sha256: String,
    val downloadUrl: String,
    val sourceUrl: String,
    val sourceUrlTemplate: String,
    val licence: String,
    val licenceUrl: String,
    val termsUrl: String,
) {
    val attribution: String get() = "Dictionary data from Kaikki and English Wiktionary, licensed under $licence."
}

/** Small, verified, optional offline indexes. Unsupported pairs stay available to AI/manual entry. */
class OptionalDictionaryPackStore(
    private val directory: File,
    private val http: HttpTransport,
    val supported: List<OptionalDictionaryPack>,
) {

    fun availability(studyLanguage: String): OptionalPackAvailability = when {
        supported.none { it.studyLanguage == studyLanguage } -> OptionalPackAvailability.UNSUPPORTED
        installed(studyLanguage) -> OptionalPackAvailability.OFFLINE_READY
        else -> OptionalPackAvailability.DOWNLOAD_AVAILABLE
    }

    suspend fun install(studyLanguage: String): OptionalDictionaryPack = withContext(Dispatchers.IO) {
        val pack = supported.firstOrNull { it.studyLanguage == studyLanguage } ?: throw IllegalArgumentException("Offline dictionary is not available for this study language.")
        directory.mkdirs()
        val response = http.execute(HttpRequest("GET", pack.downloadUrl, timeoutMs = 120_000))
        require(response.status in 200..299) { "Dictionary download failed (${response.status}). Try again when online." }
        require(response.body.size.toLong() == pack.bytes) { "Dictionary download had an unexpected size. Nothing was installed." }
        require(sha256(response.body) == pack.sha256) { "Dictionary download failed its integrity check. Nothing was installed." }
        val temp = File(directory, pack.id + ".db.part")
        val target = File(directory, pack.id + ".db")
        try {
            buildIndex(pack, response.body, temp)
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally { temp.delete() }
        pack
    }

    fun remove(studyLanguage: String): Boolean {
        val pack = supported.firstOrNull { it.studyLanguage == studyLanguage } ?: return false
        return File(directory, pack.id + ".db").delete()
    }

    fun lookup(studyLanguage: String, form: String): DictionaryEntry? {
        val pack = supported.firstOrNull { it.studyLanguage == studyLanguage } ?: return null
        val dbFile = File(directory, pack.id + ".db")
        if (!dbFile.isFile) return null
        val db = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
        return try {
            db.rawQuery("SELECT headword,pos,glosses,source_url FROM entries WHERE form = ? COLLATE NOCASE LIMIT 1", arrayOf(form)).use { cursor ->
                if (!cursor.moveToFirst()) null else {
                    val glosses = Json.parseToJsonElement(cursor.getString(2)).jsonArray.map { it.jsonPrimitive.content }
                    DictionaryEntry(cursor.getString(0), senses = glosses, partsOfSpeech = listOf(cursor.getString(1)).filter { it.isNotEmpty() }, language = "en", sourceUrl = cursor.getString(3), sourceName = "Kaikki / English Wiktionary", licence = pack.licence)
                }
            }
        } finally { db.close() }
    }

    fun lookupMany(studyLanguage: String, forms: List<String>): Map<String, DictionaryEntry> {
        val pack = supported.firstOrNull { it.studyLanguage == studyLanguage } ?: return emptyMap()
        val dbFile = File(directory, pack.id + ".db")
        if (!dbFile.isFile) return emptyMap()
        val db = SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY)
        return try {
            forms.distinct().associateWith { form ->
                db.rawQuery("SELECT headword,pos,glosses,source_url FROM entries WHERE form = ? COLLATE NOCASE ORDER BY headword LIMIT 1", arrayOf(form)).use { cursor ->
                    if (!cursor.moveToFirst()) null else DictionaryEntry(cursor.getString(0), senses = Json.parseToJsonElement(cursor.getString(2)).jsonArray.map { it.jsonPrimitive.content }, partsOfSpeech = listOf(cursor.getString(1)).filter { it.isNotEmpty() }, language = "en", sourceUrl = cursor.getString(3), sourceName = "Kaikki / English Wiktionary", licence = pack.licence)
                }
            }.filterValues { it != null }.mapValues { it.value!! }
        } finally { db.close() }
    }

    fun attribution(studyLanguage: String): OptionalDictionaryPack? = supported.firstOrNull { it.studyLanguage == studyLanguage }?.takeIf { installed(studyLanguage) }

    private fun installed(language: String): Boolean {
        val pack = supported.firstOrNull { it.studyLanguage == language } ?: return false
        val file = File(directory, pack.id + ".db")
        if (!file.isFile) return false
        val db = runCatching { SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY) }.getOrNull() ?: return false
        return try { db.rawQuery("SELECT value FROM metadata WHERE key='sha256'", null).use { it.moveToFirst() && it.getString(0) == pack.sha256 } } catch (_: Exception) { false } finally { db.close() }
    }

    private suspend fun buildIndex(pack: OptionalDictionaryPack, bytes: ByteArray, output: File) {
        val context = coroutineContext
        output.delete()
        val db = SQLiteDatabase.openOrCreateDatabase(output, null)
        try {
            db.execSQL("CREATE TABLE metadata (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            db.execSQL("CREATE TABLE entries (form TEXT NOT NULL, headword TEXT NOT NULL, pos TEXT NOT NULL, glosses TEXT NOT NULL, source_url TEXT NOT NULL, PRIMARY KEY(form,headword))")
            db.beginTransaction()
            try {
                val count = KaikkiPackReader.forEachGzip(ByteArrayInputStream(bytes), pack.studyLanguage, pack.section, pack.expandedBytes) { entry ->
                    context.ensureActive()
                    val glosses = buildJsonArray { entry.senses.forEach { add(JsonPrimitive(it)) } }.toString()
                    val forms = (listOf(entry.written) + entry.forms).distinct()
                    forms.forEach { form -> db.execSQL("INSERT OR REPLACE INTO entries(form,headword,pos,glosses,source_url) VALUES(?,?,?,?,?)", arrayOf(form, entry.written, entry.partsOfSpeech.firstOrNull().orEmpty(), glosses, entry.sourceUrl)) }
                }
                require(count == pack.entryCount) { "Dictionary download had an unexpected entry count. Nothing was installed." }
                db.execSQL("INSERT INTO metadata(key,value) VALUES('sha256',?)", arrayOf(pack.sha256))
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
            db.execSQL("CREATE INDEX entry_form ON entries(form COLLATE NOCASE)")
            db.version = 1
        } finally { db.close() }
    }

    private fun sha256(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }


    companion object {
        /** Reads expected hashes, sizes, source URLs and licence data from the bundled registry. */
        fun readRegistry(indexJson: String, manifestJson: (String) -> String): List<OptionalDictionaryPack> {
            val index = Json.parseToJsonElement(indexJson).jsonObject
            require(index["schemaVersion"]?.jsonPrimitive?.content == "1") { "Unsupported dictionary pack registry." }
            val rows = index["packs"]?.jsonArray ?: throw IllegalArgumentException("Dictionary pack registry is incomplete.")
            require(rows.size <= 32) { "Dictionary pack registry exceeds its size limit." }
            val seen = mutableSetOf<String>()
            return rows.map { item ->
                val row = item.jsonObject
                val manifestName = row["manifest"]?.jsonPrimitive?.content.orEmpty()
                require(Regex("^[a-z]{2,3}-kaikki-en\\.manifest\\.json$").matches(manifestName)) { "Invalid dictionary manifest name." }
                val manifest = Json.parseToJsonElement(manifestJson(manifestName)).jsonObject
                fun string(name: String) = manifest[name]?.jsonPrimitive?.content.orEmpty()
                fun long(name: String) = manifest[name]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L
                val study = string("studyLanguage")
                val meaning = string("meaningLanguage")
                val path = string("path")
                val id = string("id")
                require(study == row["studyLanguage"]?.jsonPrimitive?.content && meaning == row["meaningLanguage"]?.jsonPrimitive?.content)
                require(study.matches(Regex("^[a-z]{2,3}$")) && meaning == "en" && seen.add(study))
                require(id == "$study-kaikki-en" && string("license") == "CC-BY-SA-4.0")
                require(path == "packs/$id.jsonl.gz" && string("sourceUrlTemplate").contains("{encodedHeadword}"))
                val sourceUrl = string("sourceUrl")
                val sourceTemplate = string("sourceUrlTemplate")
                require(sourceUrl.startsWith("https://kaikki.org/dictionary/") && sourceTemplate.startsWith("https://en.wiktionary.org/wiki/"))
                OptionalDictionaryPack(
                    id, study, meaning, string("sectionName"), path,
                    long("entryCount").toInt().also { require(it > 0) }, long("uncompressedBytes"), long("compressedBytes"),
                    string("sha256").also { require(it.matches(Regex("^[a-f0-9]{64}$"))) },
                    "https://raw.githubusercontent.com/elgansayer/shima-sanpo/main/dictionary/$path",
                    sourceUrl, sourceTemplate, string("license"), string("licenseUrl"), string("wiktionaryTerms"),
                ).also { require(it.expandedBytes in 1..(64L * 1024 * 1024) && it.bytes in 1..(4L * 1024 * 1024)) }
            }
        }
    }
}

fun optionalDictionaryPackStore(context: Context): OptionalDictionaryPackStore = OptionalDictionaryPackStore(
    File(context.applicationContext.noBackupFilesDir, "dictionary-packs"),
    UrlConnectionTransport(maxResponseBytes = 4 * 1024 * 1024, userAgent = "ShimaSanpo-Android"),
    OptionalDictionaryPackStore.readRegistry(
        context.applicationContext.assets.open("dictionary/packs/index.json").bufferedReader().use { it.readText() },
    ) { name -> context.applicationContext.assets.open("dictionary/packs/$name").bufferedReader().use { it.readText() } },
)

enum class OptionalPackAvailability { UNSUPPORTED, DOWNLOAD_AVAILABLE, OFFLINE_READY }

@Composable
fun OptionalDictionaryPacksPanel(
    studyLanguage: String,
    aiExplanationAvailable: Boolean?,
    store: OptionalDictionaryPackStore,
    meaningLanguage: String = "en",
    onPackChanged: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    var refresh by remember { mutableIntStateOf(0) }
    val status by produceState(store.availability(studyLanguage), studyLanguage, store, refresh) {
        value = withContext(Dispatchers.IO) { store.availability(studyLanguage) }
    }
    var working by rememberCoroutineState()
    var message by rememberCoroutineMessage()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(when (aiExplanationAvailable) { true -> "AI sentence explanations are available."; false -> "AI sentence explanations need a selected, authorised provider."; null -> "AI explanation availability is checked when requested." }, style = MaterialTheme.typography.bodyMedium)
        if (!meaningLanguage.equals("en", true) && store.supported.any { it.studyLanguage == studyLanguage }) {
            Text("This offline dictionary has English glosses. Select English as the meaning language to use its entries.")
        }
        when (status) {
            OptionalPackAvailability.UNSUPPORTED -> Text("No offline dictionary pack is available for $studyLanguage. Sentence creation and AI explanation can still be used.")
            OptionalPackAvailability.DOWNLOAD_AVAILABLE -> {
                val pack = store.supported.first { it.studyLanguage == studyLanguage }
                Text("Offline dictionary · ${pack.meaningLanguage.uppercase()} glosses · ${(pack.bytes / (1024 * 1024.0)).formatOne()} MB")
                Text("Download dictionary pack", modifier = Modifier.clickable(enabled = !working) {
                    working = true; message = null
                    scope.launch { try { store.install(studyLanguage); message = "Offline dictionary ready."; refresh++; onPackChanged() } catch (failure: Exception) { message = failure.message ?: "Could not download this dictionary." } finally { working = false } }
                }.semantics { role = Role.Button })
                AttributionLinks(pack, uri)
            }
            OptionalPackAvailability.OFFLINE_READY -> {
                val pack = store.supported.first { it.studyLanguage == studyLanguage }
                Text("Offline dictionary ready · ${pack.meaningLanguage.uppercase()} glosses")
                AttributionLinks(pack, uri)
                Text("Remove offline dictionary", modifier = Modifier.clickable { store.remove(studyLanguage); message = "Offline dictionary removed."; refresh++; onPackChanged() }.semantics { role = Role.Button })
            }
        }
        if (working) CircularProgressIndicator()
        message?.let { Text(it) }
    }
}

@Composable
private fun AttributionLinks(pack: OptionalDictionaryPack, uriHandler: androidx.compose.ui.platform.UriHandler) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Kaikki / Wiktionary source", modifier = Modifier.clickable { uriHandler.openUri(pack.sourceUrl) }.semantics { role = Role.Button })
        Text("CC BY-SA 4.0 licence", modifier = Modifier.clickable { uriHandler.openUri(pack.licenceUrl) }.semantics { role = Role.Button })
        Text("Wikimedia terms", modifier = Modifier.clickable { uriHandler.openUri(pack.termsUrl) }.semantics { role = Role.Button })
    }
}

@Composable
private fun rememberCoroutineState() = androidx.compose.runtime.remember { mutableStateOf(false) }
@Composable
private fun rememberCoroutineMessage() = androidx.compose.runtime.remember { mutableStateOf<String?>(null) }
private fun Double.formatOne() = String.format(java.util.Locale.ROOT, "%.1f", this)

private const val WIKTIONARY_TERMS = "https://foundation.wikimedia.org/wiki/Policy:Terms_of_Use#7._Licensing_of_Content"
