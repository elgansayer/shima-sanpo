package com.elgansayer.shimasanpo.core.interop

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class StudyPackTest {
    @Test fun frenchAndSpanishHaveDifferentWordOrder() {
        val raw = File(System.getProperty("ri.specDir"), "courses/hola.json").readText()
        val lines = StudyPack.read(raw).islands.single().items
        assertEquals(6..13, lines[1].highlight("text", 0, "@fr"))
        assertEquals(7..13, lines[1].highlight("@fr", 0, "text"))
        assertEquals("¡Hasta mañana!".indices, lines.last().highlight("text", null, "text"))
        assertNull(lines.first().token("text", 5))
    }

    @Test fun courseNarrationUsesAuthoredOffsetsOnly() {
        val raw = File(System.getProperty("ri.specDir"), "courses/hola.json").readText()
        val track = """{"text":{"data":"YWJj","marks":[[0,1],[505,7]],"words":{"1":"ZGVm"}}}"""
        val narrated = raw.replaceFirst(""""spans":""", """"audio":$track,"spans":""")
        val forms = StudyPack.read(narrated).islands.single().items.first().forms
        val original = forms.getValue("text")
        assertEquals("ZGVm", original.word(1..4).audio?.data)
        assertNull(original.word(7..11).audio)
        assertNull(forms.getValue("@fr").audio)
        for (bad in listOf("[0,7]", "[505,6]")) {
            assertThrows(IllegalArgumentException::class.java) {
                StudyPack.read(narrated.replace("[505,7]", bad))
            }
        }
    }

    @Test fun unalignedPersonalTextUsesVoiceOffsetOnlyInItsOwnLanguage() {
        val pack = StudyPack.create("es", "fr", "Preguntas", "¿Cómo estás?|Comment vas-tu ?")
        val line = pack.islands.single().items.single()
        assertEquals(6..10, line.highlight("text", 6, "text"))
        assertEquals(0..6, line.highlight("@fr", 0, "@fr"))
        assertNull(line.highlight("text", 6, "@fr"))
        assertNull(line.token("text", 6))
        assertEquals("¿Cómo estás?".indices, line.highlight("text", null, "text"))
    }

    @Test fun personalRoundTrip() {
        val pack = StudyPack.create("ar-EG", "zh-Hant", "درس", "أهلاً!|你好！\né")
        val copy = StudyPack.read(pack.source.toString())
        assertEquals(pack, copy)
        assertEquals("你好！", copy.islands.single().items.first().forms["@zh-hant"]?.text)
        assertFalse(copy.islands.single().items.last().forms.containsKey("@zh-hant"))
    }

    @Test fun createdOperationIdsAreStableAndAppendRetriesDoNotDuplicateLines() {
        val original = StudyPack.create("es", "fr", "Voyage", "Hola|Bonjour", operationId = "operation-one")
        val first = StudyPack.create("es", "fr", "Ignored title", "Gracias|Merci", operationId = "operation-two")
        val retry = StudyPack.create("es", "fr", "Ignored title", "Gracias|Merci", operationId = "operation-two")
        assertEquals(first.islands.single().items.single().id, retry.islands.single().items.single().id)
        val islandId = original.islands.single().key.substringAfter('/')
        val once = StudyPack.append(original, islandId, "fr", first)
        val twice = StudyPack.append(once, islandId, "fr", retry)
        assertEquals(listOf("Hola", "Gracias"), twice.islands.single().items.map { it.forms.getValue("text").text })
        assertEquals(once, twice)
    }

    @Test fun alignedV1TokensKeepTheirGlossAndOriginalDocument() {
        val raw = File(System.getProperty("ri.specDir"), "island-pack/examples/renshuu-islands.json").readText()
        val pack = StudyPack.read(raw)
        val line = pack.islands.first().items.first()
        assertEquals(line.token("text", 1), line.token("romaji", 0))
        assertEquals("train", line.gloss(line.token("kana", 0), "@en"))
        assertNull(line.gloss(line.token("kana", 0), "@fr"))
        assertEquals(IslandPack.anki(IslandPack.parse(raw)), IslandPack.anki(pack.source))
    }

    @Test fun archivedRecallSurvivesReorderingAndDoesNotCrossLanguages() {
        val pack = StudyPack.create("fi", "ar", "Kiitos", "Hei|مرحبا\nKiitos|شكرا")
        val island = pack.islands.first()
        val schedule = StudyReviews(island, "ar")
        val state = schedule.grade(schedule.load(emptyMap()), 0, true, "2026-12-29")
        assertEquals(1, schedule.next(state, "2026-12-29", -1))
        val archive = LibraryArchive(listOf(pack), mapOf(schedule.key(0) to state.record("0")))
        val copy = LibraryArchive.parse(archive.json())
        assertEquals(archive, copy)
        val reversed = StudyReviews(island.copy(items = island.items.reversed()), "ar")
        assertEquals("2026-12-30", reversed.load(copy.reviews).record("1").nextReview)
        assertTrue(StudyReviews(island,"fr").load(copy.reviews).records.isEmpty())
    }
}
