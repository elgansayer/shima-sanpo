package com.elgansayer.shimasanpo.explain

import com.elgansayer.shimasanpo.core.ai.ExplanationPoint
import com.elgansayer.shimasanpo.core.ai.SentenceExplanation
import com.elgansayer.shimasanpo.core.analysis.AnalysisSpan
import com.elgansayer.shimasanpo.core.analysis.DictionaryEntry
import com.elgansayer.shimasanpo.core.analysis.GlossSource
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.rules.TemporaryFolder
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class SentenceExplanationCacheTest {
    @get:Rule val temp = TemporaryFolder()
    private val sentence = "帰ったら電話してね。"
    private val result = SentenceExplanation("When you get home, call me, okay?", "Time condition followed by a request.", listOf(ExplanationPoint("ね", "Softens the request.", 8, 9)))

    @Test fun cacheIsDisposableAndKeyedBySourceLanguagesAndMeaning() = runBlocking {
        val cache = SentenceExplanationCache(File(temp.root, "analysis/explanations.json"))
        assertNull(cache.get(sentence, "ja", "en", null))
        cache.put(sentence, "ja", "en", null, result)
        assertEquals(result, cache.get(sentence, "ja", "en", null))
        assertNull(cache.get(sentence, "ja", "fr", null))
        assertNull(cache.get(sentence, "en", "fr", null))
        assertNull(cache.get("帰ったら電話して。", "ja", "en", null))
        assertNull(cache.get(sentence, "ja", "en", "Please call."))
        cache.put(sentence, "ja", "en", null, result, "provider-a")
        assertEquals(result, cache.get(sentence, "ja", "en", null, "provider-a"))
        assertNull(cache.get(sentence, "ja", "en", null, "provider-b"))
    }

    @Test fun corruptCacheIsIgnoredAndRepairedByNextValidWrite() = runBlocking {
        val file = File(temp.root, "broken.json").apply { writeText("{broken") }
        val cache = SentenceExplanationCache(file)
        assertNull(cache.get(sentence, "ja", "en", null))
        cache.put(sentence, "ja", "en", null, result)
        assertEquals(result, cache.get(sentence, "ja", "en", null))
    }

    @Test fun batchRetainsEveryAcceptedLineBeyondDefaultCacheLimit() = runBlocking {
        val cache = SentenceExplanationCache(File(temp.root, "bulk.json"))
        val entries = (1..125).map { CachedSentenceExplanation(sentence, "meaning $it", result) }
        cache.putBatch("ja", "en", entries, retainEntries = entries.size)
        for (item in entries) assertEquals(result, cache.get(sentence, "ja", "en", item.suppliedMeaning))
    }

    @Test fun separateCacheInstancesSerializeWritesToTheSameFile() = runBlocking {
        val file = File(temp.root, "shared.json")
        val first = SentenceExplanationCache(file)
        val second = SentenceExplanationCache(file)
        val a = async(Dispatchers.Default) { first.put(sentence, "ja", "en", "A", result) }
        val b = async(Dispatchers.Default) { second.put(sentence, "ja", "en", "B", result) }
        a.await(); b.await()
        assertEquals(result, first.get(sentence, "ja", "en", "A"))
        assertEquals(result, second.get(sentence, "ja", "en", "B"))
    }

    @Test fun localAnalysisCacheRoundTripsAttributionAndKeysLanguagesAndVersion() = runBlocking {
        val cache = SentenceAnalysisCache(File(temp.root, "analysis/tokens.json"))
        val spans = listOf(AnalysisSpan(0, 2, "駅で", "駅で", reading = "えき", meaning = "station", source = GlossSource.DICTIONARY,
            partsOfSpeech = listOf("名詞"), grammarPhrase = false, entry = DictionaryEntry("駅", "えき", listOf("station"), sourceUrl = "https://www.edrdg.org/jmdict/j_jmdict.html", sourceName = "JMdict / EDRDG", licence = "CC-BY-SA-4.0")))
        cache.put("駅で", "ja", "en", "analysis-v1", spans)
        val loaded = cache.get("駅で", "ja", "en", "analysis-v1")
        assertEquals(spans, loaded)
        assertNull(cache.get("駅で", "ja", "fr", "analysis-v1"))
        assertNull(cache.get("駅で", "ja", "en", "analysis-v2"))
    }

    @Test fun teachingNotesAreAttributedAndContainComparisonsAndExamples() {
        val file = File("../../dictionary/ja-teaching.json")
        val notes = file.inputStream().use { JapaneseTeachingNotes.load(it) }
        val tara = notes.first { it.pattern == "〜たら" }
        assertEquals("ja-grammar-tara", tara.id)
        org.junit.Assert.assertTrue(tara.contrast.orEmpty().contains("〜てから"))
        org.junit.Assert.assertTrue(tara.examples.isNotEmpty())
    }
}
