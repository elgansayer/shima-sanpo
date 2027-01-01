package com.elgansayer.shimasanpo.explain

import com.elgansayer.shimasanpo.core.providers.HttpRequest
import com.elgansayer.shimasanpo.core.providers.HttpResponse
import com.elgansayer.shimasanpo.core.providers.HttpTransport
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class OptionalDictionaryPackStoreTest {
    @get:Rule val temp = TemporaryFolder()
    private val packsDirectory = File("../../dictionary/packs")
    private val packs = OptionalDictionaryPackStore.readRegistry(
        File(packsDirectory, "index.json").readText(),
    ) { manifest -> File(packsDirectory, manifest).readText() }
    private val packFile = File(packsDirectory, "fr-kaikki-en.jsonl.gz")

    private fun store(directory: File = temp.root, transport: HttpTransport) =
        OptionalDictionaryPackStore(directory, transport, packs)

    @Test fun installsVerifiedPackLooksUpInflectionsAndCanRemoveOffline() = runBlocking {
        val bytes = packFile.readBytes()
        val store = store(transport = FakeTransport(bytes))
        assertEquals(OptionalPackAvailability.DOWNLOAD_AVAILABLE, store.availability("fr"))
        val installed = store.install("fr")
        assertEquals("CC-BY-SA-4.0", installed.licence)
        assertEquals(OptionalPackAvailability.OFFLINE_READY, store.availability("fr"))
        assertEquals("free of charge", store.lookup("fr", "gratuit")!!.senses.first())
        assertEquals("gratuit", store.lookup("fr", "gratuite")!!.written)
        assertTrue(store.attribution("fr")!!.sourceUrl.contains("French/index.html"))
        assertTrue(store.remove("fr"))
        assertEquals(OptionalPackAvailability.DOWNLOAD_AVAILABLE, store.availability("fr"))
        assertNull(store.lookup("fr", "gratuit"))
    }

    @Test fun rejectsBadDigestAndUnsupportedLanguagesWithoutInstalling() = runBlocking {
        val bytes = packFile.readBytes().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        val store = store(transport = FakeTransport(bytes))
        val failure = runCatching { store.install("fr") }.exceptionOrNull()
        assertNotNull(failure)
        assertFalse(store.availability("fr") == OptionalPackAvailability.OFFLINE_READY)
        assertEquals(OptionalPackAvailability.UNSUPPORTED, store.availability("ja"))
        assertNull(store.lookup("ja", "駅"))
    }

    @Test fun eachShippedKaikkiLanguageInstallsAndIsUsableOffline() = runBlocking {
        val cases = mapOf(
            "fr" to ("gratuit" to "gratuite"), "es" to ("hablar" to "hablo"),
            "de" to ("sprechen" to "gesprochen"), "pt" to ("falar" to "falo"),
            "it" to ("parlare" to "parlo"), "nl" to ("spreken" to "gesproken"),
        )
        assertEquals(cases.keys, packs.map { it.studyLanguage }.toSet())
        cases.forEach { (language, sample) ->
            val (headword, form) = sample
            val pack = packs.single { it.studyLanguage == language }
            val file = File(packsDirectory.parentFile, pack.path)
            val store = store(File(temp.root, language), FakeTransport(file.readBytes()))
            val installed = store.install(language)
            assertEquals(pack.sha256, installed.sha256)
            assertEquals(pack.entryCount, installed.entryCount)
            assertEquals(pack.sourceUrlTemplate, installed.sourceUrlTemplate)
            assertEquals(language, pack.studyLanguage)
            assertEquals(headword, store.lookup(language, form)?.written)
            assertEquals(OptionalPackAvailability.OFFLINE_READY, store.availability(language))
            assertTrue(store.remove(language))
            assertNull(store.lookup(language, form))
        }
    }

    private class FakeTransport(private val bytes: ByteArray) : HttpTransport {
        override suspend fun execute(request: HttpRequest) = HttpResponse(200, emptyMap(), bytes)
    }
}
