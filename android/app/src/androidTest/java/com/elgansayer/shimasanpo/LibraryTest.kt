package com.elgansayer.shimasanpo

import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.interop.StudyPack
import com.elgansayer.shimasanpo.data.ContentStore
import org.junit.Assert.*
import org.junit.Test

class LibraryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val bytes = instrumentation.context.assets.open("hola.json").use { it.readBytes() }
    private val course = Course("pilot", "es", "Saludos", bytes.size.toLong(), ContentStore.sha256(bytes), "hola.json", 2, "")

    @Test fun failedUpdatesAreAtomicAndDeletionKeepsPersonalContent() {
        val requests = mutableListOf<String>()
        var body = bytes
        val library = Library(context) { requests += it; body.inputStream() }
        val personal = StudyPack.create("fi","ar","Terve","Kiitos!|شكرًا!")
        library.save(StudyPack.read(personal.source.toString()))
        library.save(personal)
        assertEquals(1, library.packs().count { it.second == personal })
        assertTrue(requests.isEmpty())
        library.install(course)
        val file = library.courses.resolve("pilot.json")
        fun failed(update: Course) {
            assertTrue(runCatching { library.install(update) }.isFailure)
            assertArrayEquals(bytes,file.readBytes())
            assertFalse(library.archive().packs.any { it.language == "es" && it.islands.first().name == "Saludos" })
            assertFalse(library.courses.listFiles()!!.any { it.extension == "part" })
        }
        body = bytes.copyOf(12)
        failed(course)
        body = bytes
        failed(course.copy(sha="bad"))
        failed(course.copy(schema=3))
        library.install(course)
        assertEquals(List(4) { "hola.json" }, requests)
        val offline = Library(context) { error("unexpected HTTP") }
        assertTrue(offline.packs().any { it.first == file })
        assertTrue(file.delete())
        assertTrue(offline.packs().any { it.second == personal })
    }

    @Test fun kanapanelReplayIgnoresOnlyExportTimeAndRetainsEdits() {
        val library = Library(context)
        fun export(name: String) =
            instrumentation.context.assets.open("island-pack/examples/interop/$name").bufferedReader().use { it.readText() }

        val first = export("kanapanel-ja-v1.json")
        val replay = export("kanapanel-ja-replay-v1.json")
        val edited = export("kanapanel-ja-amended-v1.json")
        val original = StudyPack.read(first)
        val revised = StudyPack.read(edited)
        val key = original.islands.single().key
        fun copies() = library.packs().filter { (_, pack) -> pack.islands.singleOrNull()?.key == key }
        try {
            val saved = library.importDocument(first)
            assertEquals("ja", saved.language)
            assertTrue(saved.added)
            assertTrue(saved.firstIslandKey?.contains("/kanapanel/") == true)
            assertEquals(saved.copy(added = false), library.importDocument(replay))
            assertEquals(original.source, copies().single().second.source)
            val amended = library.importDocument(edited)
            assertEquals("ja", amended.language)
            assertTrue(amended.added)
            // An update now merges into the stored copy and keeps one file.
            assertEquals(1, copies().size)
            val updated = copies().single().second
            assertEquals(
                revised.islands.single().items.single().forms.getValue("@en").text,
                updated.islands.single().items.single().forms.getValue("@en").text,
            )
        } finally {
            copies().filter { (file, _) -> file.parentFile == library.personal && file.extension == "json" }
                .forEach { (file, _) -> file.delete() }
        }
    }

    @Test fun savedExamplesKeepLanguageAndMeaningAndReportExactRepeats() {
        val library = Library(context)
        val before = library.personal.listFiles().orEmpty().toSet()
        val token = "café · " + System.nanoTime()
        fun saved() = library.packs().filter { (file, _) -> file.parentFile == library.personal && file !in before }
        try {
            assertTrue(library.saveExample("cy-GB", "en", token, "First context"))
            assertFalse(library.saveExample("CY-gb", "EN", token, "First context"))
            assertTrue(library.saveExample("ga-IE", "en", token, "First context"))
            assertTrue(library.saveExample("cy-GB", "en", token, "A different meaning"))
            val packs = saved().map { it.second }
            assertEquals(setOf("cy-gb", "ga-ie"), packs.map { it.language }.toSet())
            val welsh = packs.single { it.language == "cy-gb" }.islands.single().items
            assertEquals(listOf(token, token), welsh.map { it.forms.getValue("text").text })
            assertEquals(listOf("First context", "A different meaning"), welsh.map { it.forms.getValue("@en").text })
            assertEquals(1, packs.single { it.language == "ga-ie" }.islands.single().items.size)
        } finally {
            saved().forEach { (file, _) -> file.delete() }
        }
    }

    @Test fun importedNamesAndUnrelatedReceiptsCannotTakeOverSavedExamples() {
        val library = Library(context)
        val before = library.personal.listFiles().orEmpty().toSet()
        val token = "bòrd · " + System.nanoTime()
        val imported = StudyPack.createLines("gd", "en", "Examples", listOf(token to null))
        fun made() = library.packs().filter { (file, _) -> file.parentFile == library.personal && file !in before }
        try {
            library.save(imported)
            val source = made().single().first
            val sourceBytes = source.readBytes()
            assertTrue(library.saveExample("gd", "en", token, ""))
            assertTrue(library.saveExample("gd", "fr", token, ""))
            assertFalse(library.saveExample("gd", "en", token, ""))
            assertFalse(library.saveExample("gd", "fr", token, ""))
            assertEquals(3, made().size)
            assertArrayEquals(sourceBytes, source.readBytes())
            val receipt = made().first { (_, pack) ->
                pack.source.toString().contains("\"examplesMeaningLanguage\":\"en\"")
            }.first
            receipt.writeBytes(sourceBytes)
            assertThrows(IllegalStateException::class.java) { library.saveExample("gd", "en", token, "") }
            assertArrayEquals(sourceBytes, receipt.readBytes())
        } finally {
            library.personal.listFiles().orEmpty().filter { it !in before }.forEach { it.delete() }
        }
    }

    @Test fun createdPackSaveAndAppendAreRetrySafe() {
        val library = Library(context)
        val op = "a".repeat(64)
        val created = StudyPack.create("es", "fr", "Voyage", "Hola|Bonjour", operationId = op)
        library.saveCreated(created, op)
        library.saveCreated(created, op)
        val file = library.personal.resolve("created-$op.json")
        val original = StudyPack.read(file.readText())
        assertEquals(1, original.islands.single().items.size)

        val appendId = "b".repeat(64)
        val addition = StudyPack.createLines("es", "fr", "Voyage", listOf("Gracias" to "Merci"), operationId = appendId)
        val initialBytes = file.readBytes()
        assertTrue(runCatching { library.appendCreated(file, "missing-island", "fr", addition) }.isFailure)
        assertArrayEquals(initialBytes, file.readBytes())
        repeat(2) { library.appendCreated(file, original.islands.single().key.substringAfter('/'), "fr", addition) }
        val merged = StudyPack.read(file.readText())
        assertEquals(listOf("Hola", "Gracias"), merged.islands.single().items.map { it.forms.getValue("text").text })
        file.delete()
    }
}
