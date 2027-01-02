package com.elgansayer.shimasanpo.core.interop

import kotlinx.serialization.json.*
import java.util.Locale
import java.util.UUID

/** The source document stays intact for export, including origin, extensions and v1 tokens. */
data class StudyPack(val source: JsonObject, val language: String, val islands: List<StudyIsland>) {
    val activities = source["capabilities"]?.jsonArray?.map { it.jsonPrimitive.content }?.toSet() ?: setOf("read", "walk", "review")
    val v1Namespace get() = if (source["version"]?.jsonPrimitive?.intOrNull == 1) "$language/$writer" else null
    private val writer get() = source.getValue("app").jsonObject.getValue("id").jsonPrimitive.content
    val v1IslandKeys get() = if (v1Namespace == null) emptySet() else islands.mapTo(mutableSetOf()) { it.key }

    fun overlapsV1(other: StudyPack) = v1Namespace != null && v1Namespace == other.v1Namespace &&
        v1IslandKeys.intersect(other.v1IslandKeys).isNotEmpty()

    class V1ImportConflict : IllegalArgumentException("Repeated item origins cannot be merged safely.")

    fun checkV1Identities() {
        if (v1Namespace != null && islands.any { island ->
                island.items.map { it.key }.toSet().size != island.items.size
            }) throw V1ImportConflict()
    }

    /** Updating an island keeps existing items and their review identities. */
    fun updateV1(incoming: StudyPack): StudyPack = mergeV1(listOf(this), incoming)

    private class V1IslandUpdate(var fields: JsonObject) {
        val items = linkedMapOf<String, JsonObject>()
        val reserved = mutableSetOf<String>()
        val nextSuffix = mutableMapOf<String, Int>()

        fun add(key: String, item: JsonObject, writer: String) {
            val id = item.getValue("id").jsonPrimitive.content
            val old = items[key]
            val stableId = if (old != null) old.getValue("id").jsonPrimitive.content else {
                var candidate = id
                val prefix = id.take(118)
                var suffix = nextSuffix[prefix] ?: 2
                while (!reserved.add(candidate)) candidate = "$prefix-${suffix++}"
                nextSuffix[prefix] = suffix
                candidate
            }
            val fields = if (old == null) item else mergeFields(old, item, listOf("translation", "context", "extra"))
            items[key] = if (id == stableId) fields else {
                val origin = item["origin"] ?: buildJsonObject { put("app", writer); put("id", id) }
                JsonObject(fields + ("id" to JsonPrimitive(stableId)) + ("origin" to origin))
            }
        }
    }

    companion object {
        const val MAX_LINES = 5000

        fun mergeV1(previous: List<StudyPack>, incoming: StudyPack): StudyPack {
            val namespace = incoming.v1Namespace
            require(namespace != null)
            incoming.checkV1Identities()
            if (previous.isEmpty()) return incoming
            val combined = linkedMapOf<String, V1IslandUpdate>()
            var envelope = JsonObject(emptyMap())
            for (pack in previous + incoming) {
                require(pack.v1Namespace == namespace)
                envelope = mergeFields(envelope, JsonObject(pack.source - "islands"), listOf("app"))
                for ((index, entry) in pack.source.getValue("islands").jsonArray.withIndex()) {
                    val island = entry.jsonObject
                    val id = island.getValue("id").jsonPrimitive.content
                    val fields = JsonObject(island - "items")
                    val merged = combined.getOrPut(id) { V1IslandUpdate(fields) }
                    merged.fields = mergeFields(merged.fields, fields, listOf("extra"))
                    val seen = mutableMapOf<String, JsonObject>()
                    for ((itemIndex, node) in island.getValue("items").jsonArray.withIndex()) {
                        val item = node.jsonObject
                        val key = pack.islands[index].items[itemIndex].key
                        val first = seen.putIfAbsent(key, item)
                        if (first == null) merged.add(key, item, pack.writer)
                        else if (first - "id" - "origin" != item - "id" - "origin") throw V1ImportConflict()
                        // An equivalent legacy row has the same review key. Keep its first local id.
                    }
                }
            }
            val merged = combined.values.map { JsonObject(it.fields + ("items" to JsonArray(it.items.values.toList()))) }
            return read(JsonObject(envelope + ("islands" to JsonArray(merged))).toString())
        }

        private fun mergeFields(previous: JsonObject, incoming: JsonObject, maps: List<String>): JsonObject {
            val merged = (previous + incoming).toMutableMap()
            for (key in maps) {
                val old = previous[key] as? JsonObject ?: continue
                val next = incoming[key] as? JsonObject ?: continue
                // A supplied extension namespace replaces its older opaque value.
                merged[key] = JsonObject(old + next)
            }
            return JsonObject(merged)
        }

        fun tag(value: String): String {
            require(value.isNotBlank())
            Locale.Builder().setLanguageTag(value)
            return value.lowercase(Locale.ROOT)
        }

        fun create(language: String, meaning: String, title: String, lines: String, operationId: String? = null): StudyPack {
            val rows = lines.lineSequence().filter { it.isNotBlank() }.map { line ->
                line.substringBefore('|') to line.substringAfter('|', "").takeIf { it.isNotBlank() }
            }.toList()
            return createLines(language, meaning, title, rows, operationId)
        }

        /** Creates rows from paired values without treating a pipe inside learner text as a separator. */
        fun createLines(language: String, meaning: String, title: String, lines: List<Pair<String, String?>>, operationId: String? = null): StudyPack {
            tag(meaning)
            fun id(seed: String) = operationId?.let { UUID.nameUUIDFromBytes("$it:$seed".toByteArray()).toString() } ?: UUID.randomUUID().toString()
            val items = lines.filter { it.first.isNotBlank() }.mapIndexed { index, (source, translation) ->
                buildJsonObject {
                    put("id", id("line:$index"))
                    put("kind", "sentence")
                    put("text", source)
                    putJsonObject("translation") {
                        translation?.takeIf { it.isNotBlank() }?.let { put(tag(meaning), it) }
                    }
                }
            }.toList()
            return read(buildJsonObject {
                put("format", "island-pack")
                put("version", 2)
                put("language", language)
                putJsonObject("app") { put("id", IslandPack.APP_ID); put("name", IslandPack.APP_NAME) }
                putJsonArray("islands") {
                    addJsonObject { put("id", id("island")); put("name", title); put("items", JsonArray(items)) }
                }
            }.toString())
        }

        /** Merge a stable creation operation into one island, making a retried append idempotent. */
        fun append(current: StudyPack, islandId: String, meaning: String, addition: StudyPack): StudyPack {
            require(current.language == addition.language)
            require(meaning.isNotBlank())
            val original = current.source.getValue("islands").jsonArray
            val incoming = addition.source.getValue("islands").jsonArray.single().jsonObject.getValue("items").jsonArray
            var found = false
            val merged = original.map { element ->
                val island = element.jsonObject
                if (island["id"]?.jsonPrimitive?.content != islandId) element else {
                    found = true
                    val lines = current.islands.first { it.key.substringAfter('/') == islandId }.items
                    val selectedMeaning = "@${meaning.lowercase(Locale.ROOT)}"
                    require(lines.all { line ->
                        val existingMeanings = line.forms.keys.filter { it.startsWith('@') }
                        existingMeanings.isEmpty() || selectedMeaning in existingMeanings
                    })
                    val items = island.getValue("items").jsonArray
                    val ids = items.map { it.jsonObject.getValue("id").jsonPrimitive.content }.toSet()
                    JsonObject(island + ("items" to JsonArray(items + incoming.filterNot { it.jsonObject.getValue("id").jsonPrimitive.content in ids })))
                }
            }
            require(found)
            return read(JsonObject(current.source + ("islands" to JsonArray(merged))).toString())
        }

        fun read(raw: String): StudyPack {
            require(raw.toByteArray().size <= IslandPack.MAX_BYTES)
            val root = Json.parseToJsonElement(raw.removePrefix("\uFEFF")).jsonObject
            require(root.string("format") == "island-pack")
            val version = root.getValue("version").jsonPrimitive.int
            require(version in 1..2) { IslandPack.NEWER }
            if (version == 1) IslandPack.check(root)
            val language = tag(root.string("language"))
            val app = root.getValue("app").jsonObject.id()
            val islands = root.getValue("islands").jsonArray.map { entry ->
                val island = entry.jsonObject
                val items = island.getValue("items").jsonArray.map { item ->
                    val row = item.jsonObject
                    val forms = linkedMapOf<String, StudyForm>()
                    val original = if (version == 1) {
                        val kana = row.string("kana")
                        forms["kana"] = StudyForm("Kana", language, kana)
                        row["romaji"]?.let { forms["romaji"] = StudyForm("Rōmaji", language, it.jsonPrimitive.content, true) }
                        row["text"]?.jsonPrimitive?.content ?: kana.replace(" ", "")
                    } else row.string("text")
                    forms["text"] = StudyForm("Original", language, original)
                    row["forms"]?.jsonObject?.forEach { (key, value) ->
                        require(key != "text" && key.matches(ID))
                        val form = value.jsonObject
                        val formLanguage = tag(form.string("tag"))
                        forms[key] = StudyForm(form.string("system"), formLanguage, form.string("text"), form["latin"]?.jsonPrimitive?.boolean == true)
                    }
                    row["translation"]?.jsonObject?.forEach { (locale, _) ->
                        val key = tag(locale)
                        forms["@$key"] = StudyForm(locale, key, row.getValue("translation").jsonObject.string(locale))
                    }
                    row["audio"]?.jsonObject?.forEach { (key, rawTrack) ->
                        val form = forms.getValue(key)
                        val track = rawTrack.jsonObject
                        fun encoded(value: JsonElement): String {
                            val data = value.jsonPrimitive.content
                            require(data.length in 4..2_000_000 && data.length % 4 == 0)
                            require(value.jsonPrimitive.isString && data.dropLastWhile { it == '=' }.length >= data.length - 2)
                            require(data.trimEnd('=').all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it in "+/" })
                            return data
                        }
                        val marks = track["marks"]?.jsonArray.orEmpty().map {
                            val pair = it.jsonArray
                            require(pair.size == 2)
                            pair[0].jsonPrimitive.int to pair[1].jsonPrimitive.int
                        }
                        val words = track["words"]?.jsonObject.orEmpty().map { (at, data) ->
                            at.toInt() to encoded(data)
                        }.toMap()
                        forms[key] = form.copy(audio = StudyAudio(encoded(track.getValue("data")), marks, words))
                    }
                    val legacy = if (version == 1) row["tokens"]?.jsonArray.orEmpty() else emptyList()
                    val spans = if (legacy.isNotEmpty()) align(legacy, forms) else row["spans"]?.jsonArray.orEmpty().map { token ->
                        token.jsonObject.mapKeys { (k, _) -> if (k.startsWith("@")) k.lowercase() else k }.mapValues { (k, v) ->
                            val (start, end) = v.jsonArray.map { it.jsonPrimitive.int }
                            val text = forms.getValue(k).text
                            require(start in 0 until end && end <= text.length && !text[start].isLowSurrogate() && text.getOrNull(end)?.isLowSurrogate() != true)
                            start until end
                        }
                    }
                    forms.keys.forEach { k ->
                        require(spans.mapNotNull { it[k] }.sortedBy { it.first }.zipWithNext().all { (a,b) -> a.last < b.first })
                    }
                    forms.forEach { (key, form) ->
                        form.audio?.let { track ->
                            val starts = spans.mapNotNull { it[key]?.first }.toSet()
                            require(track.words.keys.all { it in starts })
                            require(track.marks.all { (ms, offset) -> ms >= 0 && offset in starts })
                            require(track.marks.zipWithNext().all { (a, b) -> a.first < b.first && a.second < b.second })
                        }
                    }
                    val origin = row["origin"]?.jsonObject
                    StudyLine(row.id(), if (origin == null) "$app/${row.id()}" else "${origin.string("app").also { require(it.matches(ID)) }}/${origin.id()}", forms, spans, legacy.map { it.jsonObject["gloss"]?.jsonPrimitive?.content })
                }
                require(items.size in 1..MAX_LINES && items.distinctBy { it.id }.size == items.size)
                StudyIsland("$app/${island.id()}", island.string("name"), items)
            }
            require(islands.size in 1..300 && islands.distinctBy { it.key }.size == islands.size)
            return StudyPack(root, language, islands)
        }

        /** A v1 form is safe to align only when every token matches in order. */
        private fun align(tokens: List<JsonElement>, forms: Map<String, StudyForm>): List<Map<String, IntRange>> {
            val result = tokens.map { mutableMapOf<String, IntRange>() }
            for (key in listOf("text", "kana", "romaji")) {
                val text = forms[key]?.text ?: continue
                val parts = tokens.map {
                    val token = it.jsonObject
                    (if (key == "text") token["surface"] ?: token["kana"] else token[key])?.jsonPrimitive?.content.orEmpty()
                }
                var offset = 0
                val ranges = mutableListOf<IntRange>()
                for (part in parts) {
                    while (offset < text.length && text[offset].isWhitespace()) offset++
                    if (part.isEmpty() || !text.startsWith(part, offset)) break
                    ranges.add(offset until offset + part.length)
                    offset += part.length
                }
                if (ranges.size == parts.size && text.drop(offset).none { it.isLetterOrDigit() }) {
                    ranges.forEachIndexed { index, range -> result[index][key] = range }
                }
            }
            return result
        }

        private val ID = Regex("[A-Za-z0-9_-]{1,128}")
        private fun JsonObject.id() = string("id").also { require(it.matches(ID)) }
        private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.let {
            require(it.isString && it.content.isNotBlank())
            it.content
        }
    }
}

data class StudyIsland(val key: String, val name: String, val items: List<StudyLine>)
data class StudyAudio(val data: String, val marks: List<Pair<Int, Int>> = emptyList(), val words: Map<Int, String> = emptyMap())
data class StudyForm(val name: String, val language: String, val text: String, val latin: Boolean = false, val audio: StudyAudio? = null) {
    fun word(range: IntRange) = copy(text = text.substring(range), audio = audio?.words?.get(range.first)?.let { StudyAudio(it) })
}
data class StudyLine(val id: String, val key: String, val forms: Map<String, StudyForm>, val spans: List<Map<String, IntRange>>, val glosses: List<String?> = emptyList()) {
    fun gloss(token: Map<String, IntRange>?, meaning: String): String? =
        if (token == null || meaning != "@en") null else glosses.getOrNull(spans.indexOf(token))
    fun token(form: String, offset: Int) = spans.singleOrNull { it[form]?.contains(offset) == true }
    fun highlight(spoken: String, offset: Int?, visible: String): IntRange? {
        val token = offset?.let { token(spoken, it) }
        // Speech providers can time unannotated personal text. Never infer a
        // cross-language alignment or change what a tap means from timing alone.
        if (spoken == visible && offset != null && spans.none { spoken in it }) {
            val form = forms[spoken] ?: return null
            if (offset in form.text.indices) {
                val words = java.text.BreakIterator.getWordInstance(Locale.forLanguageTag(form.language))
                words.setText(form.text)
                val start = words.preceding(offset + 1)
                val end = words.following(offset)
                if (start >= 0 && end > start && form.text.substring(start, end).any(Char::isLetterOrDigit))
                    return start until end
            }
        }
        return token?.get(visible) ?: if (visible == spoken || (!spoken.startsWith("@") && !visible.startsWith("@")))
            forms[visible]?.text?.indices else null
    }
}

fun StudyLine.canShowRuby(): Boolean {
    if (forms["text"]?.language?.substringBefore('-') != "ja" || "kana" !in forms) return false
    val original = spans.filter { "text" in it }
    return original.isNotEmpty() && original.all { "kana" in it }
}
