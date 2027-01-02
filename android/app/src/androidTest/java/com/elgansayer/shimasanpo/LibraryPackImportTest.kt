package com.elgansayer.shimasanpo

import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.interop.LibraryArchive
import com.elgansayer.shimasanpo.core.interop.StudyPack
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory

class LibraryPackImportTest {
    private fun withLibrary(test: (Library, () -> Library) -> Unit) {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = createTempDirectory(target.cacheDir.toPath(), "pack-reimport-").toFile()
        try {
            val privateFiles = object : ContextWrapper(target) {
                override fun getFilesDir() = File(dir, "files")
                override fun getNoBackupFilesDir() = File(dir, "excluded")
            }
            test(Library(privateFiles)) { Library(privateFiles) }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun reimportUpdatesOneStoredV1PackAndRetainsOlderItems() = withLibrary { library, recreate ->
        val old = pack("2026-01-01T10:00:00Z", "Old translation", ",$unrelated")
        val update = pack("2026-01-02T10:00:00Z", "Updated translation")
        // Model a pack written by the previous release.
        File(library.personal, "old-uuid.json").writeText(old)
        assertEquals("ja", library.importDocument(update).language)
        assertEquals("ja", library.importDocument(update).language)
        val recreated = recreate()
        assertEquals(1, recreated.personal.listFiles().orEmpty().count { it.extension == "json" })
        val stored = recreated.packs().single().second.islands.single().items
        assertEquals(listOf("bird", "old-item"), stored.map { it.id })
        assertEquals("Updated translation", stored.first().forms.getValue("@en").text)
        assertEquals("Unrelated text", stored.last().forms.getValue("@en").text)

        val before = recreated.packs().single().second
        assertThrows(Exception::class.java) {
            recreated.importDocument(update.replaceFirst(""""id":"bird",""", ""))
        }
        assertEquals(before, recreated.packs().single().second)
        val v2 = StudyPack.create("fr", "en", "Greeting", "Bonjour|Hello")
        recreated.importDocument(v2.source.toString())
        assertEquals(listOf("fr", "ja"), recreated.packs().map { it.second.language }.sorted())
    }

    @Test fun reimportConsumesOnlyMatchingArchivedSourcesAndPreservesSubsequentRestores() = withLibrary { library, _ ->
        val old = pack("2026-01-01T10:00:00Z", "Old", ",$unrelated")
        val other = StudyPack.read(old.replace("garden", "park"))
        File(library.personal, "old-uuid.json").writeText(old)
        library.restore(LibraryArchive(listOf(StudyPack.read(old), other), emptyMap()))

        library.importDocument(pack("2026-01-02T10:00:00Z", "Update"))
        assertEquals(2, library.packs().size)
        assertTrue(library.packs().any { it.second == other })
        val restoredLater = StudyPack.read(pack("2026-01-03T10:00:00Z", "Later backup"))
        library.restore(LibraryArchive(listOf(restoredLater), emptyMap()))
        assertTrue(library.archive().packs.any { it == restoredLater })
    }

    @Test fun failedDirectorySyncKeepsOriginalsAndRollsBackOnlyTheNewFile() = withLibrary { library, recreate ->
        val old = pack("2026-01-01T10:00:00Z", "Old")
        val before = StudyPack.read(old)
        val original = File(library.personal, "previous.json").apply { writeText(old) }
        val archive = StudyPack.read(old.replace("garden", "park"))
        library.restore(LibraryArchive(listOf(archive), emptyMap()))
        val update = pack("2026-01-02T10:00:00Z", "Update")
        library.syncImportDirectory = { throw IOException("fixture directory sync failure") }
        assertThrows(IOException::class.java) { library.importDocument(update) }
        assertEquals(listOf(original.name), library.personal.listFiles().orEmpty().filter { it.extension == "json" }.map { it.name })
        assertEquals(old, original.readText())
        assertEquals(listOf(before, archive), recreate().packs().map { it.second })

        val reopened = recreate()
        assertEquals("ja", reopened.importDocument(update).language)
        assertEquals(1, reopened.personal.listFiles().orEmpty().count { it.extension == "json" })
        assertEquals("Update", reopened.packs().first().second.islands.single().items.single().forms.getValue("@en").text)
    }

    private fun pack(time: String, translation: String, rest: String = "") =
        """{"format":"island-pack","version":1,"exportedAt":"$time","language":"ja",
            "app":{"id":"screen-reader","name":"Reader"},"islands":[{"id":"garden","name":"Garden",
            "items":[{"id":"bird","kind":"sentence","kana":"とり が います。","translation":{"en":"$translation"}}$rest]}]}""".trim()

    private val unrelated =
        """{"id":"old-item","kind":"sentence","kana":"いぬ が います。","translation":{"en":"Unrelated text"}}"""
}
