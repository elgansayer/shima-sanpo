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
}
