package com.elgansayer.shimasanpo.contentgen

import com.elgansayer.shimasanpo.core.content.ContentSchema
import com.elgansayer.shimasanpo.core.content.ContentValidator
import com.elgansayer.shimasanpo.core.content.RiJson
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.content.int
import com.elgansayer.shimasanpo.core.content.str
import com.elgansayer.shimasanpo.core.translate.GlossEntry
import com.elgansayer.shimasanpo.core.translate.WordGlosses
import com.elgansayer.shimasanpo.core.words.KanjiWriting
import com.elgansayer.shimasanpo.core.words.VocabWord
import com.elgansayer.shimasanpo.core.words.WordCut
import com.elgansayer.shimasanpo.core.words.WordSplitter
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.security.MessageDigest
import java.sql.DriverManager

/**
 * Builds the read-only content database from the course compiler's JSON output.
 * Usage: contentgen <dataDir> <outDir>. Fails the build on any validation error.
 */
fun main(args: Array<String>) {
    require(args.size == 2) { "usage: contentgen <dataDir> <outDir>" }
    val dataDir = File(args[0])
    val outDir = File(args[1], "content").apply { mkdirs() }
    val files = listOf("book", "legacy", "words", "characters", "extra_words", "papers", "counts")
        .associateWith { File(dataDir, "$it.json").readText(Charsets.UTF_8) }
    val book = RiJson.parseToJsonElement(files.getValue("book")).jsonObject
    val legacy = RiJson.parseToJsonElement(files.getValue("legacy")).jsonObject
    val words = RiJson.parseToJsonElement(files.getValue("words")).jsonArray
    val characters = RiJson.parseToJsonElement(files.getValue("characters")).jsonObject
    val extra = RiJson.parseToJsonElement(files.getValue("extra_words")).jsonArray
    val papers = RiJson.parseToJsonElement(files.getValue("papers")).jsonObject

    val report = ContentValidator.validate(book, legacy, words, characters, extra, papers)
    report.errors.forEach { System.err.println("content error: $it") }
    check(report.errors.isEmpty()) { "content validation failed (${report.errors.size} errors)" }
    println("content ok: ${report.summary}")

    val splitter = (words + extra).map { row -> row.jsonArray.map { it.jsonPrimitive.content } }.let { rows ->
        WordSplitter(WordGlosses(rows.map { GlossEntry(it[1], it[2], it[3]) }), KanjiWriting(rows.map { VocabWord(it[0], it[1], it[2], it[3]) }))
    }
    val sentences = legacy["sentences"]!!.jsonArray.map { it.jsonObject to "legacy" } + book["sentences"]!!.jsonArray.map { it.jsonObject to "book" }
    val cuts = sentences.associate { (o, _) -> Sentence.from(o).let { it.id to splitter.cut(it.ttsText, it.kana) } }
    val uncut = cuts.filterValues { it.isEmpty() }.keys
    check(uncut.size <= sentences.size / 100) { "${uncut.size} lines could not be split into words: ${uncut.take(10)}" }
    println("words ok: ${cuts.values.sumOf { it.size }} in ${cuts.size - uncut.size} lines, ${splitter.glosses.size} entries, ${uncut.size} lines kept whole")

    // The phone installs the database again when this changes, so everything that goes into it counts.
    val digest = MessageDigest.getInstance("SHA-256").run {
        update("schema ${ContentSchema.VERSION}".toByteArray())
        files.toSortedMap().forEach { (k, v) -> update(k.toByteArray()); update(v.toByteArray()) }
        cuts.forEach { (id, cut) -> update((id + WordCut.write(cut)).toByteArray()) }
        update(splitter.glosses.toString().toByteArray())
        digest().joinToString("") { "%02x".format(it) }
    }

    val tmp = File(outDir, "content.db.tmp").apply { delete() }
    DriverManager.getConnection("jdbc:sqlite:${tmp.absolutePath}").use { c ->
        c.autoCommit = false
        c.createStatement().use { st -> ContentSchema.CREATE.forEach(st::execute) }
        fun meta(k: String, v: String) = c.prepareStatement("INSERT INTO meta VALUES (?,?)").use { it.setString(1, k); it.setString(2, v); it.executeUpdate() }
        meta("schema", ContentSchema.VERSION.toString())
        meta("sha256", digest)
        meta("levels", RiJson.encodeToString(JsonArray.serializer(), book["levels"]!!.jsonArray))
        report.summary.forEach { (k, v) -> meta("count.$k", v.toString()) }

        val unitSql = "INSERT INTO units VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)"
        var ord = 0
        fun unit(o: JsonObject, source: String) = c.prepareStatement(unitSql).use { p ->
            p.setString(1, o.str("id")); p.setInt(2, ord++); p.setString(3, source)
            p.setString(4, o.str("level") ?: ""); p.setString(5, o.str("track") ?: "course")
            val n = o.int("number"); if (n == null) p.setNull(6, java.sql.Types.INTEGER) else p.setInt(6, n)
            p.setString(7, o.str("name") ?: ""); p.setString(8, o.str("kana") ?: "")
            p.setString(9, o.str("description") ?: ""); p.setString(10, o.str("color") ?: "#adc788")
            p.setString(11, o.str("icon") ?: "sun"); p.setString(12, o.str("topic")); p.setString(13, o.str("grammar"))
            p.setString(14, o.toString()); p.executeUpdate()
        }
        book["units"]!!.jsonArray.forEach { unit(it.jsonObject, "book") }
        legacy["islands"]!!.jsonArray.forEach { unit(it.jsonObject, "legacy") }

        val sentSql = "INSERT INTO sentences VALUES (?,?,?,?,?,?,?,?,?,?,?)"
        var sOrd = 0
        fun sentence(o: JsonObject, source: String) = c.prepareStatement(sentSql).use { p ->
            val s = Sentence.from(o)
            p.setString(1, s.id); p.setInt(2, sOrd++); p.setString(3, source); p.setString(4, s.islandId)
            p.setString(5, s.level); p.setString(6, s.ttsText); p.setString(7, s.english)
            p.setString(8, s.kana); p.setString(9, s.romaji); p.setString(10, o.toString())
            p.setString(11, WordCut.write(cuts.getValue(s.id))); p.executeUpdate()
        }
        // Legacy lines first, matching RI_DATA.sentences order; IDs never overlap (validated).
        sentences.forEach { (o, source) -> sentence(o, source) }
        splitter.glosses.forEach { (id, g) ->
            c.prepareStatement("INSERT INTO glosses VALUES (?,?,?,?)").use { p -> p.setInt(1, id); p.setString(2, g.base); p.setString(3, g.kana); p.setString(4, g.meaning); p.executeUpdate() }
        }

        var wOrd = 0
        fun word(o: kotlinx.serialization.json.JsonElement, source: String) = c.prepareStatement("INSERT INTO words VALUES (?,?,?)").use { p ->
            p.setInt(1, wOrd++); p.setString(2, source); p.setString(3, o.toString()); p.executeUpdate()
        }
        words.forEach { word(it, "words") }
        extra.forEach { word(it, "extra") }
        characters.forEach { (k, v) ->
            c.prepareStatement("INSERT INTO characters VALUES (?,?)").use { p -> p.setString(1, k); p.setString(2, v.toString()); p.executeUpdate() }
        }
        papers.forEach { (level, list) ->
            list.jsonArray.forEachIndexed { i, paper ->
                c.prepareStatement("INSERT INTO papers VALUES (?,?,?)").use { p -> p.setString(1, level); p.setInt(2, i); p.setString(3, paper.toString()); p.executeUpdate() }
            }
        }
        fun doc(name: String, json: String) = c.prepareStatement("INSERT INTO documents VALUES (?,?)").use { p -> p.setString(1, name); p.setString(2, json); p.executeUpdate() }
        doc("syllabary", book["syllabary"].toString())
        doc("exams", book["exams"].toString())
        doc("levels", book["levels"].toString())
        for (k in listOf("verbs", "monologues", "escalator")) legacy[k]?.let { doc("legacy.$k", it.toString()) }
        c.commit()
        c.createStatement().use { st ->
            st.executeQuery("PRAGMA foreign_key_check").use { rs -> check(!rs.next()) { "foreign key violation in content db" } }
            st.executeQuery("PRAGMA integrity_check").use { rs -> rs.next(); check(rs.getString(1) == "ok") }
        }
        c.autoCommit = true
        c.createStatement().use { it.execute("VACUUM") }
    }
    val out = File(outDir, "content.db")
    check(tmp.renameTo(out) || (out.delete() && tmp.renameTo(out))) { "could not publish content.db" }
    File(outDir, "content.sha256").writeText(digest)
    println("wrote ${out.absolutePath} (${out.length()} bytes)")
}
