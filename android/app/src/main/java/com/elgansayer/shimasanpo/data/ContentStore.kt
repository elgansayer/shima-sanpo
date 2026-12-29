package com.elgansayer.shimasanpo.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import com.elgansayer.shimasanpo.core.backup.ContentIds
import com.elgansayer.shimasanpo.core.backup.ContentIdsBuilder
import com.elgansayer.shimasanpo.core.content.ContentSchema
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.content.Question
import com.elgansayer.shimasanpo.core.content.RiJson
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.content.objects
import com.elgansayer.shimasanpo.core.content.parseArray
import com.elgansayer.shimasanpo.core.content.parseObject
import com.elgansayer.shimasanpo.core.content.questions
import com.elgansayer.shimasanpo.core.walk.CourseCatalog
import com.elgansayer.shimasanpo.core.words.JapaneseText
import com.elgansayer.shimasanpo.core.words.WordGloss
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.security.MessageDigest

/** A dictionary row: [level, written, reading, meaning] in the reference data. */
data class WordEntry(val ord: Int, val level: String, val written: String, val reading: String, val meaning: String, val extra: Boolean) {
    val id: String get() = ContentIdsBuilder.wordId(level, written, reading)
}

/**
 * Read-only bundled course content. The database is built at compile time, copied from assets,
 * validated, then published atomically; learner records live in a separate database.
 */
class ContentStore private constructor(private val db: SQLiteDatabase, val sha256: String) : CourseCatalog {

    override val levels: List<String>
    override val courseIslands: List<Island>
    override val predefinedIslands: List<Island>
    private val islandsById: Map<String, Island>
    private val linesByIsland: Map<String, List<Sentence>>
    private val linesById: Map<String, Sentence>
    val coreSentenceIds: Set<String>

    init {
        levels = parseArray(document("levels") ?: "[]").map { (it as JsonPrimitive).content }
        val course = ArrayList<Island>()
        val legacy = ArrayList<Island>()
        db.rawQuery("SELECT json, source FROM units ORDER BY ord", null).use { c ->
            while (c.moveToNext()) {
                val island = Island.from(parseObject(c.getString(0)))
                if (c.getString(1) == "book") course += island else legacy += island
            }
        }
        courseIslands = course
        predefinedIslands = legacy
        islandsById = (course + legacy).associateBy { it.id }
        val byIsland = LinkedHashMap<String, MutableList<Sentence>>()
        val byId = HashMap<String, Sentence>(10_000)
        val core = HashSet<String>(9_400)
        db.rawQuery("SELECT id, island_id, level, tts_text, english, kana, romaji, source, cuts FROM sentences ORDER BY ord", null).use { c ->
            while (c.moveToNext()) {
                val s = Sentence(
                    id = c.getString(0), islandId = c.getString(1), level = c.getString(2), ttsText = c.getString(3),
                    english = c.getString(4), tokens = emptyList(), blankIndex = null, distractors = emptyList(),
                    patternNote = null, end = null, kanaText = c.getString(5), romajiText = c.getString(6), cuts = c.getString(8),
                )
                byIsland.getOrPut(s.islandId) { mutableListOf() }.add(s)
                byId[s.id] = s
                if (c.getString(7) == "book") core += s.id
            }
        }
        linesByIsland = byIsland
        linesById = byId
        coreSentenceIds = core
    }

    override fun builtinLines(islandId: String): List<Sentence> = linesByIsland[islandId] ?: emptyList()
    override fun builtinSentence(id: String): Sentence? = linesById[id]
    fun island(id: String): Island? = islandsById[id]
    val allIslands: Collection<Island> get() = islandsById.values
    val lineCount: Int get() = linesById.size

    /** Full line with tokens, distractors, notes and legacy fields (loaded on demand). */
    fun fullSentence(id: String): Sentence? = db.rawQuery("SELECT json, cuts FROM sentences WHERE id = ?", arrayOf(id)).use { c ->
        if (c.moveToFirst()) Sentence.from(parseObject(c.getString(0))).copy(cuts = c.getString(1)) else null
    }

    fun fullLines(islandId: String): List<Sentence> = db.rawQuery("SELECT json, cuts FROM sentences WHERE island_id = ? ORDER BY ord", arrayOf(islandId)).use { c ->
        buildList { while (c.moveToNext()) add(Sentence.from(parseObject(c.getString(0))).copy(cuts = c.getString(1))) }
    }

    /** The dictionary entries behind a line's words, by the numbers in its cuts. */
    fun glosses(ids: Collection<Int>): Map<Int, WordGloss> = if (ids.isEmpty()) emptyMap() else
        db.rawQuery("SELECT id, base, kana, meaning FROM glosses WHERE id IN (${ids.distinct().joinToString()})", null).use { c ->
            buildMap { while (c.moveToNext()) put(c.getInt(0), WordGloss(c.getString(1), c.getString(2), c.getString(3))) }
        }

    fun unitQuestions(islandId: String, key: String): List<Question> = island(islandId)?.raw?.questions(key) ?: emptyList()

    fun document(name: String): String? = db.rawQuery("SELECT json FROM documents WHERE name = ?", arrayOf(name)).use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }

    fun meta(key: String): String? = db.rawQuery("SELECT value FROM meta WHERE key = ?", arrayOf(key)).use { c ->
        if (c.moveToFirst()) c.getString(0) else null
    }

    val words: List<WordEntry> by lazy {
        db.rawQuery("SELECT ord, json, source FROM words ORDER BY ord", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val a = parseArray(c.getString(1))
                    add(WordEntry(c.getInt(0), a[0].str(), a[1].str(), a[2].str(), a[3].str(), c.getString(2) == "extra"))
                }
            }
        }
    }

    val characters: Map<String, String> by lazy {
        db.rawQuery("SELECT key, json FROM characters ORDER BY rowid", null).use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), (RiJson.parseToJsonElement(c.getString(1)) as JsonPrimitive).content) }
        }
    }

    /** papers[level] = list of papers, each a list of item objects. */
    val papers: Map<String, List<List<JsonObject>>> by lazy {
        val out = LinkedHashMap<String, MutableList<List<JsonObject>>>()
        db.rawQuery("SELECT level, json FROM papers ORDER BY level, idx", null).use { c ->
            while (c.moveToNext()) out.getOrPut(c.getString(0)) { mutableListOf() }.add(parseArray(c.getString(1)).objects())
        }
        levels.associateWith { out[it] ?: emptyList() }
    }

    val monologues: JsonArray by lazy { parseArray(document("legacy.monologues") ?: "[]") }
    val exams: JsonObject by lazy { parseObject(document("exams") ?: "{}") }
    val syllabary: JsonArray by lazy { parseArray(document("syllabary") ?: "[]") }

    val contentIds: ContentIds by lazy {
        ContentIdsBuilder.build(
            courseIslands, predefinedIslands, linesById.values, coreSentenceIds, monologues, characters.keys,
            JsonArray(words.filter { !it.extra }.map { JsonArray(listOf(JsonPrimitive(it.level), JsonPrimitive(it.written), JsonPrimitive(it.reading), JsonPrimitive(it.meaning))) }),
            JsonObject(papers.mapValues { (_, list) -> JsonArray(list.map { JsonArray(it) }) }),
        )
    }

    // Build only on the first search. Keep field boundaries so the end of a translation
    // never matches the beginning of the reading. Personal lines can change between queries.
    private fun Sentence.searchKey() = fold("$english\u0000$kana\u0000$ttsText\u0000$romaji")
    private val searchIndex by lazy {
        linesByIsland.values.flatten().map { it to it.searchKey() }
    }

    /** Case and kana-insensitive substring search over lines (NFKC, katakana folded to hiragana). */
    fun searchLines(query: String, limit: Int = 60, personal: List<Sentence> = emptyList()): List<Sentence> {
        val q = fold(query)
        if (q.isEmpty()) return emptyList()
        // Give personal phrases a chance to appear even for a common word. Use course order
        // for the remaining matches, so the same search works across phones and restarts.
        val own = personal.asSequence().filter { q in it.searchKey() }
        val bundled = searchIndex.asSequence().filter { q in it.second }.map { it.first }
        return (own + bundled).take(limit).toList()
    }

    fun close() = db.close()

    companion object {
        private const val TAG = "ContentStore"

        fun fold(v: String): String = JapaneseText.fold(v)

        private fun kotlinx.serialization.json.JsonElement.str() = (this as JsonPrimitive).content

        /**
         * Installs (if needed) and opens the bundled content. A new asset is copied to a temp file,
         * validated (integrity, schema, reference counts) and only then swapped in, so a damaged
         * copy never replaces a working database.
         */
        fun open(context: Context): ContentStore {
            val dir = File(context.noBackupFilesDir, "content").apply { mkdirs() }
            val target = File(dir, "content.db")
            val assetSha = context.assets.open("content/content.sha256").use { it.readBytes().decodeToString().trim() }
            val installed = File(dir, "content.sha256").takeIf { it.exists() }?.readText()?.trim()
            if (!target.exists() || installed != assetSha) {
                val tmp = File(dir, "content.db.tmp")
                context.assets.open(ContentSchema.ASSET_PATH).use { input -> tmp.outputStream().use { input.copyTo(it) } }
                validate(tmp, assetSha)
                if (!tmp.renameTo(target)) {
                    target.delete()
                    check(tmp.renameTo(target)) { "could not publish content" }
                }
                File(dir, "content.sha256").writeText(assetSha)
                Log.i(TAG, "installed content $assetSha")
            }
            val db = SQLiteDatabase.openDatabase(target.path, null, SQLiteDatabase.OPEN_READONLY)
            return ContentStore(db, assetSha)
        }

        internal fun validate(file: File, expectedSha: String) {
            val db = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
            try {
                db.rawQuery("PRAGMA integrity_check", null).use { c -> c.moveToFirst(); check(c.getString(0) == "ok") { "content integrity" } }
                fun meta(k: String) = db.rawQuery("SELECT value FROM meta WHERE key=?", arrayOf(k)).use { c -> if (c.moveToFirst()) c.getString(0) else null }
                check(meta("schema") == ContentSchema.VERSION.toString()) { "content schema" }
                check(meta("sha256") == expectedSha) { "content digest" }
                fun count(sql: String) = db.rawQuery(sql, null).use { c -> c.moveToFirst(); c.getInt(0) }
                check(count("SELECT COUNT(*) FROM units WHERE source='book'") == ContentSchema.Expected.ISLANDS)
                check(count("SELECT COUNT(*) FROM sentences WHERE source='book'") == ContentSchema.Expected.LINES)
                check(count("SELECT COUNT(*) FROM sentences s LEFT JOIN units u ON u.id = s.island_id WHERE u.id IS NULL") == 0)
                check(count("SELECT COUNT(*) FROM words WHERE source='words'") == ContentSchema.Expected.WORDS)
                check(count("SELECT COUNT(*) FROM characters") == ContentSchema.Expected.CHARACTERS)
            } finally {
                db.close()
            }
        }

        fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
