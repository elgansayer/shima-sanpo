package com.elgansayer.shimasanpo.core.interop

import com.elgansayer.shimasanpo.core.backup.BackupException
import com.elgansayer.shimasanpo.core.backup.ContentIds
import com.elgansayer.shimasanpo.core.backup.WebNormaliser
import com.elgansayer.shimasanpo.core.builder.IslandBuilder
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.content.RiJson
import com.elgansayer.shimasanpo.core.content.Sentence
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.text.Normalizer

/**
 * Island packs (spec/island-pack): share islands with other apps and write Anki import files.
 * Port of web/src/pack.js; the two must give the same results for the same input.
 */
object IslandPack {
    const val APP_ID = "renshuu-islands"
    const val APP_NAME = "Shima Sanpo"
    const val MAX_BYTES = 24 * 1024 * 1024
    const val MAX_CATEGORY = 40
    const val NOT_PACK = "This file is not an island pack."
    const val NEWER = "This island pack needs a newer version of $APP_NAME."
    const val NOT_JAPANESE = "This island pack is not for learning Japanese."
    const val TOO_LARGE = "That island pack is too large. Choose a file smaller than 24 MB."

    private val LEVELS = listOf("N5", "N4", "N3", "N2")
    private val HAN = Regex("\\p{sc=Han}")
    private val KANA = Regex("^[\\p{sc=Hiragana}\\p{sc=Katakana}ー・。、！？?!…\\s]+$")
    private val UNSAFE = Regex("[<>\\u0000-\\u001f\\u007f\\u202a-\\u202e\\u2066-\\u2069]")
    /** Unicode White_Space, spelled out so the JVM, Android's ICU and JavaScript agree. */
    private val SPACE = Regex("[\\t\\n\\u000B\\f\\r \\u0085\\u00A0\\u1680\\u2000-\\u200A\\u2028\\u2029\\u202F\\u205F\\u3000]+")
    private val APP = Regex("^[a-z0-9][a-z0-9-]{0,39}$")
    private val ID = Regex("^[A-Za-z0-9_-]{1,128}$")
    private val SENTENCE_ID = Regex("^[-a-zA-Z0-9_]{1,100}$")
    private val LANGUAGE = Regex("^[a-z]{2,3}(-[A-Za-z0-9]{1,8})*$")
    private val URL = Regex("^https?://[^\\s<>\"]+$")
    /** Whether a word's meaning is a real one, not the stand-in given to words of a pasted sentence. */
    fun isGloss(meaning: String): Boolean = meaning.isNotEmpty() && '＿' !in meaning && meaning !in PLACEHOLDER_GLOSS
    private val PLACEHOLDER_GLOSS = setOf("Your phrase", "Part of your sentence")

    @OptIn(ExperimentalSerializationApi::class)
    private val pretty = Json { prettyPrint = true; prettyPrintIndent = "  " }

    private val COLOUR = Regex("^#[0-9a-fA-F]{6}$")
    private fun broken(where: String) = BackupException("This island pack could not be read ($where). Nothing was changed.")
    private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun str(e: JsonElement?, max: Int = 2000): String? = e.text()?.takeIf { it.length <= max }
    private fun optionalStr(e: JsonElement?, max: Int = 2000) = e == null || str(e, max) != null
    private fun nonEmpty(e: JsonElement?) = e.text()?.isNotBlank() == true
    private fun JsonObject.o(key: String) = this[key] as? JsonObject
    private fun JsonObject.a(key: String) = this[key] as? JsonArray

    // ---- Reading ----------------------------------------------------------------------------

    fun parse(bytes: ByteArray): JsonObject {
        if (bytes.size > MAX_BYTES) throw BackupException(TOO_LARGE)
        val text = try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            throw BackupException(NOT_PACK)
        }
        return parse(text)
    }

    fun parse(text: String): JsonObject {
        val root = try { RiJson.parseToJsonElement(text.removePrefix("\uFEFF")) } catch (_: Exception) { throw BackupException(NOT_PACK) }
        return check(root)
    }

    /** Structural checks from the spec. Throws on anything that is not a usable version 1 pack. */
    fun check(raw: JsonElement): JsonObject {
        val o = raw as? JsonObject
        if (o == null || o["format"].text() != "island-pack") throw BackupException(NOT_PACK)
        val version = (o["version"] as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
        if (version == null || version != kotlin.math.floor(version) || version < 1) throw broken("version")
        if (version > 1) throw BackupException(NEWER)
        val language = o["language"].text()
        if (language == null || !LANGUAGE.matches(language)) throw broken("language")
        if (language.substringBefore('-') != "ja") throw BackupException(NOT_JAPANESE)
        val app = o.o("app")
        if (app == null || app["id"].text()?.let(APP::matches) != true || !nonEmpty(app["name"]) || str(app["name"], 80) == null) throw broken("app")
        val islands = o.a("islands")
        if (islands == null || islands.isEmpty() || islands.size > 300) throw broken("islands")
        val islandIds = HashSet<String>()
        islands.forEachIndexed { i, e ->
            val where = "island ${i + 1}"
            val island = e as? JsonObject
            val id = island?.get("id").text()
            if (island == null || id == null || !ID.matches(id) || !islandIds.add(id)) throw broken("$where id")
            if (!nonEmpty(island["name"]) || str(island["name"], 200) == null) throw broken("$where name")
            for (key in listOf("kana", "description", "level")) if (!optionalStr(island[key])) throw broken("$where $key")
            val items = island.a("items")
            if (items == null || items.isEmpty() || items.size > 5000) throw broken("$where items")
            val itemIds = HashSet<String>()
            items.forEachIndexed { j, item -> checkItem(item, itemIds, "$where item ${j + 1}") }
        }
        return o
    }

    private fun checkItem(e: JsonElement, itemIds: MutableSet<String>, where: String) {
        val item = e as? JsonObject
        val id = item?.get("id").text()
        if (item == null || id == null || !ID.matches(id) || !itemIds.add(id)) throw broken("$where id")
        if (item["kind"].text() != "sentence" && item["kind"].text() != "word") throw broken("$where kind")
        if (!nonEmpty(item["kana"]) || str(item["kana"]) == null) throw broken("$where kana")
        val t = item.o("translation")
        if (t == null || t.isEmpty() || t.any { (k, v) -> !LANGUAGE.matches(k) || str(v) == null }) throw broken("$where translation")
        for (key in listOf("text", "romaji", "note", "level", "addedAt")) if (!optionalStr(item[key])) throw broken("$where $key")
        item["tokens"]?.let { tokens ->
            val list = tokens as? JsonArray
            if (list == null || list.size > 200 || list.any { k ->
                    val token = k as? JsonObject
                    token == null || !nonEmpty(token["kana"]) || str(token["kana"], 250) == null ||
                        listOf("surface", "romaji", "gloss", "pos").any { f -> !optionalStr(token[f], 500) }
                }) throw broken("$where tokens")
        }
        item["tags"]?.let { tags ->
            val list = tags as? JsonArray
            if (list == null || list.size > 20 || list.any { str(it, 60) == null }) throw broken("$where tags")
        }
        item["context"]?.let { c ->
            if (c !is JsonObject || listOf("work", "section", "location", "url").any { !optionalStr(c[it], 500) }) throw broken("$where context")
        }
        item["origin"]?.let { c ->
            if (c !is JsonObject || c["app"].text()?.let(APP::matches) != true || c["id"].text()?.let(ID::matches) != true) throw broken("$where origin")
        }
        item["extra"]?.let { if (it !is JsonObject) throw broken("$where extra") }
    }

    /** The source of an imported island or sentence, or null. Used by backup validation too. */
    fun cleanOrigin(e: JsonElement?): JsonObject? {
        val o = e as? JsonObject ?: return null
        val app = o["app"].text()?.takeIf(APP::matches) ?: return null
        val id = o["id"].text()?.takeIf(ID::matches) ?: return null
        return source(app, id)
    }

    private fun source(app: String, id: String) = buildJsonObject { put("app", app); put("id", id) }

    private fun itemOrigin(item: JsonObject, app: String) = cleanOrigin(item["origin"]) ?: source(app, item["id"].text()!!)

    /** A personal island's category as displayed in the library. */
    fun cleanCategory(value: String): String? =
        Normalizer.normalize(clip(value), Normalizer.Form.NFC)
            .takeIf { it.isNotEmpty() && it.length <= MAX_CATEGORY && !UNSAFE.containsMatchIn(it) }
    /** Where a personal sentence came from (series, chapter, panel), or null. */
    fun cleanContext(e: JsonElement?): JsonObject? {
        val c = e as? JsonObject ?: return null
        val out = buildJsonObject {
            for (key in listOf("work", "section", "location")) {
                c[key].text()?.takeIf { it.isNotBlank() && it.length <= 200 && !UNSAFE.containsMatchIn(it) }?.let { put(key, it) }
            }
            c["url"].text()?.takeIf { it.length <= 500 && URL.matches(it) }?.let { put("url", it) }
        }
        return out.takeIf { it.isNotEmpty() }
    }

    // ---- Writing ----------------------------------------------------------------------------

    private fun clip(v: String) = SPACE.replace(v, " ").trim(' ')

    /** One pack from islands and their sentences, in order. Islands without sentences are left out. */
    fun fromIslands(list: List<Pair<Island, List<Sentence>>>, exportedAt: String?): JsonObject = buildJsonObject {
        put("format", "island-pack")
        put("version", 1)
        put("language", "ja")
        put("app", buildJsonObject { put("id", APP_ID); put("name", APP_NAME) })
        if (exportedAt != null) put("exportedAt", exportedAt)
        put("islands", JsonArray(list.filter { it.second.isNotEmpty() }.map { (island, sentences) ->
            buildJsonObject {
                put("id", island.id)
                put("name", island.name)
                if (island.kana.isNotEmpty()) put("kana", island.kana)
                if (island.description.isNotEmpty()) put("description", island.description)
                if (island.level.isNotEmpty()) put("level", island.level)
                put("items", JsonArray(sentences.map(::item)))
                if (island.custom) {
                    val appearance = buildJsonObject {
                        island.color.takeIf(COLOUR::matches)?.let { put("color", it) }
                        island.category?.let { put("category", it) }
                    }
                    if (appearance.isNotEmpty()) put("extra", buildJsonObject { put(APP_ID, appearance) })
                }
            }
        }))
    }

    private fun item(s: Sentence): JsonObject = buildJsonObject {
        val tokens = s.tokens
        put("id", s.id)
        put("kind", "sentence")
        put("kana", s.kana(spacing = true))
        if (s.ttsText.isNotEmpty()) put("text", s.ttsText)
        val romaji = clip(if (tokens.isNotEmpty()) tokens.joinToString(" ") { it.romaji } else s.romaji)
        if (romaji.isNotEmpty()) put("romaji", romaji)
        put("translation", buildJsonObject { put("en", s.english) })
        if (tokens.isNotEmpty()) put("tokens", JsonArray(tokens.map { t ->
            buildJsonObject {
                put("kana", t.kana)
                if (HAN.containsMatchIn(t.tts)) put("surface", t.tts)
                if (t.romaji.isNotEmpty()) put("romaji", t.romaji)
                if (isGloss(t.meaning)) put("gloss", t.meaning)
                if (t.pos.isNotEmpty()) put("pos", t.pos)
            }
        }))
        if (!s.patternNote.isNullOrEmpty()) put("note", s.patternNote)
        if (s.level.isNotEmpty()) put("level", s.level)
        cleanContext(s.raw["context"])?.let { put("context", it) }
        cleanOrigin(s.raw["origin"])?.let { put("origin", it) }
        val blank = s.blankIndex
        if (tokens.isNotEmpty() && blank != null) put("extra", buildJsonObject {
            put(APP_ID, buildJsonObject {
                put("blankIndex", blank)
                put("distractors", JsonArray(s.distractors.map(::JsonPrimitive)))
                put("tts", JsonArray(tokens.map { JsonPrimitive(it.tts.ifEmpty { it.kana }) }))
            })
        })
    }

    fun encode(pack: JsonObject): String = pretty.encodeToString(JsonObject.serializer(), pack) + "\n"

    // ---- Anki text import (spec "Anki export"). The output depends on the pack alone. --------

    private fun esc(v: String) = v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
        .replace(Regex("\\r\\n|\\r|\\n"), "<br>").replace("\t", " ")
    private fun clean(v: String) = Regex(":{2,}").replace(SPACE.replace(v.replace("\"", "'"), " "), ":").trim(' ')
    private fun tag(v: String) = SPACE.replace(v, "_").replace("\"", "")
    private fun bare(v: String) = SPACE.replace(v, "")

    fun anki(pack: JsonObject): String {
        val lang = pack["language"].text() ?: "ja"
        val app = pack.o("app")!!
        val appId = app["id"].text()!!
        val lines = mutableListOf("#separator:tab", "#html:true", "#notetype:Basic", "#guid column:1", "#deck column:2", "#tags column:3",
            "#columns:GUID\tDeck\tTags\tFront\tBack")
        val seen = HashSet<String>()
        for (island in pack.a("islands")!!.map { it as JsonObject }) for (it in island.a("items")!!.map { e -> e as JsonObject }) {
            val origin = it.o("origin")
            val guid = if (origin != null) origin["app"].text() + ":" + origin["id"].text() else appId + ":" + it["id"].text()
            if (!seen.add(guid)) continue
            val level = it["level"].text()?.takeIf(String::isNotEmpty) ?: island["level"].text()?.takeIf(String::isNotEmpty) ?: ""
            val tags = (listOf(appId + "::" + island["id"].text(), level) + (it.a("tags")?.mapNotNull { t -> t.text() } ?: emptyList()))
                .map(::tag).distinct().filter(String::isNotEmpty)
            val t = it.o("translation")!!
            val kana = it["kana"].text()!!
            val back = ArrayList<String>()
            val meaning = t["en"]?.text() ?: t.values.firstOrNull()?.text() ?: ""
            if (meaning.isNotEmpty()) back += "<b>${esc(meaning)}</b>"
            val text = it["text"].text()
            if (!text.isNullOrEmpty() && bare(text) != bare(kana)) back += "<span lang=\"$lang\">${esc(text)}</span>"
            it["romaji"].text()?.takeIf(String::isNotEmpty)?.let { r -> back += "<i>${esc(r)}</i>" }
            it["note"].text()?.takeIf(String::isNotEmpty)?.let { n -> back += "<small>${esc(n)}</small>" }
            val c = it.o("context")
            val where = listOfNotNull(c?.get("work").text(), c?.get("section").text()).filter(String::isNotEmpty).joinToString(" · ")
            if (where.isNotEmpty()) back += "<small>${esc(where)}</small>"
            lines += listOf(guid, clean(app["name"].text()!!) + "::" + clean(island["name"].text()!!), tags.joinToString(" "),
                "<div lang=\"$lang\">${esc(kana)}</div>", back.joinToString("<br>")).joinToString("\t")
        }
        return lines.joinToString("\n") + "\n"
    }

    /** Export a multilingual v2 pack with the same stable Anki GUID, deck, tags and escaping rules. */
    fun anki(pack: StudyPack): String {
        fun guidPart(value: String?) = value?.takeIf { it.matches(Regex("[A-Za-z0-9._-]{1,120}")) }
        val app = pack.source.o("app") ?: error("pack app missing")
        val appId = guidPart(app["id"].text()) ?: APP_ID
        val appName = app["name"].text() ?: APP_NAME
        val rawIslands = pack.source.a("islands").orEmpty().map { it as JsonObject }.associateBy { it["id"].text() }
        val lines = mutableListOf(
            "#separator:tab", "#html:true", "#notetype:Basic", "#guid column:1", "#deck column:2", "#tags column:3",
            "#columns:GUID\tDeck\tTags\tFront\tBack",
        )
        val seen = HashSet<String>()
        for (island in pack.islands) {
            val rawIsland = rawIslands[island.key.substringAfter('/')]
            val rawItems = rawIsland?.a("items").orEmpty().mapNotNull { it as? JsonObject }.associateBy { it["id"].text() }
            for (item in island.items) {
                val raw = rawItems[item.id]
                val origin = raw?.o("origin")
                val originApp = guidPart(origin?.get("app").text())
                val originId = guidPart(origin?.get("id").text())
                val guid = if (originApp != null && originId != null) "$originApp:$originId" else "$appId:${item.id}"
                if (!seen.add(guid)) continue
                val rawLevel = raw?.get("level").text()?.takeIf(String::isNotEmpty)
                    ?: rawIsland?.get("level").text()?.takeIf(String::isNotEmpty).orEmpty()
                val tags = (listOf("$appId::${island.key.substringAfter('/')}", rawLevel) +
                    (raw?.a("tags")?.mapNotNull { it.text() } ?: emptyList()))
                    .map(::tag).distinct().filter(String::isNotEmpty)
                val source = item.forms.getValue("text")
                val translations = item.forms.filterKeys { it.startsWith('@') }
                val back = buildList {
                    translations.forEach { (_, form) ->
                        add("<b><span lang=\"${esc(form.language)}\">${esc(form.text)}</span></b>")
                    }
                    item.forms.filterKeys { it != "text" && !it.startsWith('@') }.values.forEach { form ->
                        add("<small lang=\"${esc(form.language)}\">${esc(form.name)}: ${esc(form.text)}</small>")
                    }
                    raw?.get("note").text()?.takeIf(String::isNotEmpty)?.let { add("<small>${esc(it)}</small>") }
                    val context = raw?.o("context")
                    val where = listOfNotNull(context?.get("work").text(), context?.get("section").text())
                        .filter(String::isNotEmpty).joinToString(" · ")
                    if (where.isNotEmpty()) add("<small>${esc(where)}</small>")
                }
                lines += listOf(
                    guid, clean(appName) + "::" + clean(island.name), tags.joinToString(" "),
                    "<div lang=\"${esc(source.language)}\">${esc(source.text)}</div>", back.joinToString("<br>"),
                ).joinToString("\t")
            }
        }
        return lines.joinToString("\n") + "\n"
    }

    /** A UTF-8 spreadsheet with one row per item and formula-like cells escaped as text. */
    fun csv(pack: JsonObject): String = buildString {
        append('\uFEFF')
        fun row(vararg values: String) {
            append(values.joinToString(",") { value ->
                val formula = value.trimStart().firstOrNull()?.let { it in "=+-@" } == true ||
                    value.firstOrNull()?.let { it in "\t\r\n" } == true
                val text = if (formula) "'$value" else value
                "\"${text.replace("\"", "\"\"")}\""
            }).append("\r\n")
        }
        row("Island", "Category", "Japanese", "Kana", "Romaji", "English", "Level", "Note")
        for (island in pack.a("islands")!!.map { it as JsonObject }) {
            val category = island.o("extra")?.o(APP_ID)?.get("category").text()?.let(::cleanCategory).orEmpty()
            for (item in island.a("items")!!.map { it as JsonObject }) {
                val kana = item["kana"].text().orEmpty()
                val translations = item.o("translation")!!
                row(
                    island["name"].text().orEmpty(), category, item["text"].text().orEmpty().ifEmpty { kana }, kana,
                    item["romaji"].text().orEmpty(), (englishOf(translations) ?: translations.values.firstOrNull()).text().orEmpty(),
                    item["level"].text() ?: island["level"].text().orEmpty(), item["note"].text().orEmpty(),
                )
            }
        }
    }

    // ---- Import: islands become personal islands. Matching ones are updated, never removed. ---

    data class Merge(
        val customIslands: List<JsonObject>,
        val customSentences: List<JsonObject>,
        val added: Int,
        val updated: Int,
        val lines: Int,
        val skipped: List<String>,
    )

    private fun islandIdFor(
        packAppId: String,
        src: JsonObject,
        islands: List<JsonObject>,
        sentences: List<JsonObject>,
        builtinIslandIds: Set<String>,
    ): String {
        val maxLength = 90
        val id = src["id"].text()!!
        val origin = source(packAppId, id)
        val reserved = builtinIslandIds + "saved"
        islands.firstOrNull { it["packSource"] == origin }?.get("id").text()?.let { return it }
        if (packAppId == APP_ID && id.length <= maxLength && id !in reserved) {
            val existing = islands.firstOrNull { it["id"].text() == id }
            if (existing == null || (id.length < maxLength && existing["packSource"] == null)) return id
            // A re-export uses the local sentence IDs and keeps each item's identity.
            val itemOrigins = src.a("items")!!.mapNotNull { item ->
                item as JsonObject
                val identity = if (existing["packSource"] == null) itemOrigin(item, packAppId) else cleanOrigin(item["origin"])
                identity?.let { item["id"].text()!! to it }
            }.toMap()
            if (sentences.any { line ->
                line["islandId"].text() == id && line["id"].text()?.let { lineId ->
                    (cleanOrigin(line["origin"]) ?: source(APP_ID, lineId)) == itemOrigins[lineId]
                } == true
            }) return id
        }
        var base = (if (packAppId == APP_ID) id else "$packAppId-$id").take(maxLength)
        if (base in reserved) base = "my-$base".take(maxLength)
        val legacy = islands.firstOrNull { it["id"].text() == base }
        // Before island provenance was saved, an untruncated ID and a matching item identify a previous import.
        if (base.length < maxLength && base !in reserved && legacy != null && legacy["packSource"] == null) {
            val origins = src.a("items")!!.map { itemOrigin(it as JsonObject, packAppId) }
                .filter { it["app"].text() == packAppId }.toSet()
            if (sentences.any { it["islandId"].text() == base && it["origin"] in origins }) return base
        }
        val taken = islands.mapNotNull { it["id"].text() }.toSet() + reserved
        if (base !in taken) return base
        var n = 2
        while (true) {
            val suffix = "-$n"
            val candidate = base.take(maxLength - suffix.length) + suffix
            if (candidate !in taken) return candidate
            n++
        }
    }

    private fun sentenceIdFor(itemId: String, islandId: String, keep: Boolean, taken: Set<String>, directIds: Set<String>): String {
        fun free(id: String) = SENTENCE_ID.matches(id) && id !in taken
        if (keep && free(itemId)) return itemId
        val base = "$islandId-$itemId".take(100)
        if (free(base) && base !in directIds) return base
        var n = 2
        while (true) {
            val candidate = base.take(100 - n.toString().length - 1) + "-" + n
            if (free(candidate) && candidate !in directIds) return candidate
            n++
        }
    }

    private fun visible(e: JsonElement?, max: Int): String {
        val raw = e.text() ?: return ""
        val text = Normalizer.normalize(SPACE.replace(raw, " ").trim(' '), Normalizer.Form.NFC)
        return if (text.isNotEmpty() && text.length <= max && !HAN.containsMatchIn(text) && !UNSAFE.containsMatchIn(text)) text else ""
    }

    private fun englishOf(t: JsonObject): JsonElement? = t["en"] ?: t.entries.firstOrNull { it.key.startsWith("en-") }?.value

    private fun JsonObject.with(key: String, value: String) = JsonObject(this + (key to JsonPrimitive(value)))

    fun merge(pack: JsonObject, customIslands: List<JsonObject>, customSentences: List<JsonObject>, ids: ContentIds): Merge {
        val islands = customIslands.toMutableList()
        var sentences = customSentences.toList()
        val skipped = ArrayList<String>()
        var added = 0
        var updated = 0
        var lines = 0
        val app = pack.o("app")!!
        val packAppId = app["id"].text()!!
        val own = packAppId == APP_ID
        val builtinSentences = ids.builtinSentenceIds + ids.stories.flatMap { (id, n) -> (0 until n).map { "story-$id-$it" } }
        for (src in pack.a("islands")!!.map { it as JsonObject }) {
            val srcId = src["id"].text()!!
            val islandId = islandIdFor(packAppId, src, islands, sentences, ids.builtinIslandIds)
            val name = listOf(src["name"], src["kana"], JsonPrimitive(app["name"].text() + " island")).map { visible(it, 120) }
                .firstOrNull(String::isNotEmpty) ?: "Imported island"

            class Row(val it: JsonObject, val english: String, val split: IslandBuilder.Split)
            val rows = ArrayList<Row>()
            for (it in src.a("items")!!.map { e -> e as JsonObject }) {
                val english = visible(englishOf(it.o("translation")!!), 1000)
                val label = "$name: “${visible(it["kana"], 80).ifEmpty { it["id"].text()!! }}”"
                if (english.isEmpty()) { skipped += "$label has no English translation this app can show."; continue }
                try { rows += Row(it, english, IslandBuilder.splitKana(it["kana"].text()!!)) } catch (_: BackupException) { skipped += "$label is not written in plain kana." }
            }
            val taken = HashSet(builtinSentences)
            val existingLines = sentences.filter { it["islandId"].text() == islandId }
            val byId = existingLines.associateBy { it["id"].text() }
            val byOrigin = existingLines.groupBy { it["origin"] }
            val matched = HashSet<String>()
            for (s in sentences) s["id"].text()?.let(taken::add)
            val direct = own && islandId == srcId
            val directIds = if (direct) rows.mapTo(HashSet()) { it.it["id"].text()!! } else emptySet()
            val gaps = IslandBuilder.practice(rows.map { it.split.parts })
            val made = ArrayList<JsonObject>()
            rows.forEachIndexed { i, row ->
                val it = row.it
                val itemId = it["id"].text()!!
                val origin = itemOrigin(it, packAppId)
                val previousId = itemId.takeIf { direct && it in byId && it !in matched }
                    ?: byOrigin[origin]?.firstNotNullOfOrNull { s -> s["id"].text()?.takeIf { it !in matched } }
                val id = previousId ?: sentenceIdFor(itemId, islandId, direct, taken, directIds)
                val tokens = IslandBuilder.tokens(row.english, row.split.parts).map { t -> t as JsonObject }.toMutableList()
                val given = it.a("tokens")?.map { t -> t as JsonObject }
                    ?.takeIf { g -> g.size == tokens.size && g.indices.all { j -> g[j]["kana"].text() == tokens[j]["kana"].text() } }
                val ours = it.o("extra")?.o(APP_ID) ?: JsonObject(emptyMap())
                val tts = ours.a("tts")?.takeIf { x -> x.size == tokens.size && x.all { v -> str(v, 500) != null } }?.map { v -> v.text()!! }
                for (j in tokens.indices) {
                    var token = tokens[j]
                    given?.get(j)?.let { t ->
                        visible(t["romaji"], 300).takeIf(String::isNotEmpty)?.let { v -> token = token.with("romaji", v) }
                        visible(t["gloss"], 500).takeIf(String::isNotEmpty)?.let { v -> token = token.with("meaning", v) }
                        visible(t["pos"], 80).takeIf(String::isNotEmpty)?.let { v -> token = token.with("pos", v) }
                        t["surface"].text()?.takeIf { v -> HAN.containsMatchIn(v) && v.length <= 500 }?.let { v -> token = token.with("tts", v) }
                    }
                    if (tts != null) token = token.with("tts", tts[j])
                    tokens[j] = token
                }
                val blank = (ours["blankIndex"] as? JsonPrimitive)?.takeIf { p -> !p.isString }?.doubleOrNull
                val distractors = ours.a("distractors")
                val ownGap = blank != null && blank == kotlin.math.floor(blank) && blank >= 0 && blank < tokens.size &&
                    distractors != null && distractors.isNotEmpty() && distractors.all { d -> str(d, 250)?.let(KANA::matches) == true }
                val text = it["text"].text()?.takeIf { v -> v.length <= 2000 && v.isNotBlank() && !UNSAFE.containsMatchIn(v) }
                    ?: (row.split.parts.joinToString("") + row.split.end)
                val level = it["level"].text()?.takeIf { v -> v in LEVELS } ?: src["level"].text()?.takeIf { v -> v in LEVELS } ?: "N5"
                val sentence = buildJsonObject {
                    put("id", id); put("islandId", islandId); put("level", level); put("english", row.english); put("ttsText", text)
                    put("tokens", JsonArray(tokens))
                    if (ownGap) {
                        put("blankIndex", blank.toInt()); put("distractors", distractors)
                    } else {
                        put("blankIndex", gaps[i].blankIndex); put("distractors", JsonArray(gaps[i].distractors.map(::JsonPrimitive)))
                    }
                    put("patternNote", visible(it["note"], 1000).ifEmpty { IslandBuilder.NOTE })
                    if (!(origin["app"].text() == APP_ID && origin["id"].text() == id)) put("origin", origin)
                    it["context"]?.let { c -> put("context", c) }
                }
                try {
                    made += WebNormaliser.validateSentence(sentence, setOf(islandId), HashSet())
                    taken += id
                    matched += id
                } catch (e: BackupException) {
                    skipped += "$name: “${row.english}” did not pass this app’s checks. ${e.message ?: ""}".trim()
                }
            }
            if (made.isEmpty()) continue
            val existing = islands.indexOfFirst { it["id"].text() == islandId }
            val appearance = src.o("extra")?.o(APP_ID)
            val island = buildJsonObject {
                if (existing >= 0) {
                    islands[existing].forEach { (k, v) -> put(k, v) }
                } else {
                    put("icon", "leaf")
                    put("color", appearance?.get("color").text()?.takeIf(COLOUR::matches) ?: "#9dbb8d")
                    appearance?.get("category").text()?.let(::cleanCategory)?.let { put("category", it) }
                }
                put("id", islandId)
                put("name", name)
                put("kana", src["kana"].text()?.takeIf(KANA::matches) ?: "わたしの しま")
                put("description", visible(src["description"], 300).ifEmpty { (made[0]["english"] as JsonPrimitive).content.take(150) })
                put("track", "personal")
                put("level", src["level"].text()?.takeIf { it in LEVELS } ?: "Mixed")
                if (!own || islandId != srcId) put("packSource", source(packAppId, srcId))
            }
            if (existing >= 0) { islands[existing] = island; updated++ } else { islands += island; added++ }
            val fresh = LinkedHashMap<String, JsonObject>()
            for (s in made) fresh[(s["id"] as JsonPrimitive).content] = s
            sentences = sentences.map { s ->
                val sid = s["id"].text()
                if (s["islandId"].text() != islandId || sid == null || sid !in fresh) s else fresh.remove(sid)!!
            } + fresh.values
            lines += made.size
        }
        if (islands.size > 300) throw BackupException("This pack would take you past 300 personal islands. Nothing was changed.")
        if (sentences.size > 5000) throw BackupException("This pack would take you past 5,000 personal sentences. Nothing was changed.")
        if (added == 0 && updated == 0) throw BackupException(("Nothing in this pack could be added. " + (skipped.firstOrNull() ?: "")).trim())
        return Merge(islands, sentences, added, updated, lines, skipped)
    }

    /** "Island pack imported: 1 new island, 3 sentences. 1 skipped." (`packSummary` in app.js adds the first reason.) */
    fun headline(r: Merge): String {
        val parts = ArrayList<String>()
        if (r.added > 0) parts += "${r.added} new island${if (r.added == 1) "" else "s"}"
        if (r.updated > 0) parts += "${r.updated} updated"
        return "Island pack imported: ${parts.joinToString(", ")}, ${r.lines} sentence${if (r.lines == 1) "" else "s"}." +
            if (r.skipped.isNotEmpty()) " ${r.skipped.size} skipped." else ""
    }
}
