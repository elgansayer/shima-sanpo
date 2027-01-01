package com.elgansayer.shimasanpo.core.interop

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class StudyPackReimportTest {
    private fun pack(writer: String = "reader", date: String = "2026-01-01T10:00:00Z", vararg islands: String) =
        StudyPack.read("""{"format":"island-pack","version":1,"language":"ja",
            "exportedAt":"$date","app":{"id":"$writer","name":"Reader"},"islands":[${islands.joinToString(",")}]}""")

    private fun island(id: String, vararg items: String) =
        """{"id":"$id","name":"$id","items":[${items.joinToString(",")}]}"""

    private fun item(id: String, english: String, metadata: String = "") =
        """{"id":"$id","kind":"sentence","kana":"とり が います。","translation":{"en":"$english"}$metadata}"""

    @Test fun repeatedExportMatchesDespiteEnvelopeTimeAndPreservesUnrelatedIslands() {
        val old = pack(islands = arrayOf(island("garden", item("bird", "Bird")), island("park", item("line", "Park"))))
        val new = pack(date = "2026-01-02T00:00:00Z", islands = arrayOf(island("garden", item("bird", "Bird"))))
        assertTrue(old.overlapsV1(new))
        val merged = old.updateV1(new)
        assertEquals(listOf("reader/garden", "reader/park"), merged.islands.map { it.key })
        assertEquals(old.islands, merged.islands)
        assertEquals(new.source["exportedAt"], merged.source["exportedAt"])
        assertEquals(merged, merged.updateV1(new))
    }

    @Test fun changedItemIdKeepsLocalIdReviewKeyAndOmittedSourceMetadata() {
        val origin = ""","origin":{"app":"sender","id":"bird"}"""
        val old = pack(islands = arrayOf(island("garden",
            item("local", "Old", origin + ""","context":{"work":"Comic"},"extra":{"other":{"tag":"keep"}}"""),
            item("other", "Unrelated"))))
        val new = pack(islands = arrayOf(island("garden", item("renamed", "New", origin))))
        val result = old.updateV1(new)
        val lines = result.islands.single().items
        assertEquals(listOf("local", "other"), lines.map { it.id })
        assertEquals(old.islands.single().items.first().key, lines.first().key)
        assertEquals(StudyReviews(old.islands.single(), "en").key(0), StudyReviews(result.islands.single(), "en").key(0))
        assertEquals("New", lines.first().forms.getValue("@en").text)
        val data = result.source.getValue("islands").jsonArray.single().jsonObject
            .getValue("items").jsonArray.first().jsonObject
        assertEquals("Comic", data.getValue("context").jsonObject.getValue("work").jsonPrimitive.content)
        assertEquals("keep", data.getValue("extra").jsonObject.getValue("other").jsonObject
            .getValue("tag").jsonPrimitive.content)
    }

    @Test fun differentOriginsReusingOneLocalIdRemainDistinctAndRepeatByOrigin() {
        val old = pack(islands = arrayOf(island("garden",
            item("line", "First", ""","origin":{"app":"sender","id":"first"}"""))))
        val new = pack(islands = arrayOf(island("garden", item("line", "Second"))))
        val merged = old.updateV1(new)
        assertEquals(listOf("line", "line-2"), merged.islands.single().items.map { it.id })
        assertEquals(listOf("sender/first", "reader/line"), merged.islands.single().items.map { it.key })
        assertEquals(merged, merged.updateV1(new))
        assertFalse(merged.overlapsV1(pack(writer = "another-writer", islands = arrayOf(island("garden", item("line", "New"))))))
    }

    @Test fun ambiguousRepeatedOriginsAreRefusedBeforeUpdatingExistingData() {
        val origin = ""","origin":{"app":"sender","id":"same"}"""
        val old = pack(islands = arrayOf(island("garden", item("bird", "Original"))))
        val bad = pack(islands = arrayOf(island("garden", item("a", "First", origin), item("b", "Second", origin))))
        assertThrows(IllegalArgumentException::class.java) { bad.checkV1Identities() }
        assertThrows(IllegalArgumentException::class.java) { old.updateV1(bad) }
        assertEquals("Original", old.islands.single().items.single().forms.getValue("@en").text)
    }

    @Test fun mergeOverTheIslandLimitIsRejected() {
        val old = pack(islands = Array(300) { index -> island("garden-$index", item("line", "Old")) })
        val incoming = pack(islands = arrayOf(island("garden-0", item("line", "Update")),
            island("garden-300", item("line", "New"))))
        assertThrows(Exception::class.java) { old.updateV1(incoming) }
        assertEquals(300, old.islands.size)
        assertEquals("Old", old.islands.first().items.first().forms.getValue("@en").text)
    }

    @Test fun equivalentLegacyOriginsCoalesceWithoutLosingTheReviewKey() {
        val origin = ""","origin":{"app":"sender","id":"same"}"""
        val old = pack(islands = arrayOf(island("garden", item("a", "Old", origin), item("b", "Old", origin))))
        val incoming = pack(islands = arrayOf(island("garden", item("incoming", "Updated", origin))))
        val reviews = StudyReviews(old.islands.single(), "en")
        assertEquals(reviews.key(0), reviews.key(1))
        val merged = old.updateV1(incoming)
        assertEquals("a", merged.islands.single().items.single().id)
        assertEquals(reviews.key(0), StudyReviews(merged.islands.single(), "en").key(0))
        assertEquals("Updated", merged.islands.single().items.single().forms.getValue("@en").text)
    }

    @Test fun conflictingLegacyOriginsAreRefusedWithoutLosingEitherVersion() {
        val origin = ""","origin":{"app":"sender","id":"same"}"""
        val old = pack(islands = arrayOf(island("garden", item("a", "First", origin), item("b", "Second", origin))))
        val incoming = pack(islands = arrayOf(island("garden", item("incoming", "Updated", origin))))
        assertThrows(StudyPack.V1ImportConflict::class.java) { old.updateV1(incoming) }
        assertEquals(listOf("First", "Second"), old.islands.single().items.map { it.forms.getValue("@en").text })
    }
}
