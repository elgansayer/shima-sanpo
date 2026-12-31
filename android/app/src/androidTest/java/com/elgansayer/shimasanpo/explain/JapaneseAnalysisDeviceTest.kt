package com.elgansayer.shimasanpo.explain

import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.analysis.GlossSource
import com.elgansayer.shimasanpo.core.analysis.JapaneseSentenceAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.os.Debug

@RunWith(AndroidJUnit4::class)
class JapaneseAnalysisDeviceTest {
    @Test fun runtimeUsesBundledJapaneseAnalyzerWithoutOptionalPackRegistry() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val sentence = "帰ったら電話してね。"
        val spans = JapaneseAnalysisRuntime.analyze(context, sentence, "ja", "en")
        assertTrue("The Create runtime must return Japanese spans", spans.isNotEmpty())
        assertEquals(sentence, spans.filterNot { it.grammarPhrase }.joinToString("") { it.text })
        assertTrue(spans.any { it.grammarPhrase && it.text.contains("たら") })
    }

    @Test fun realJmdictAnalysisLatencyAndRepresentativeSpans() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val beforeHeap = usedHeap()
        val loadStart = System.nanoTime()
        val analyzer = JapaneseSentenceAnalyzer.fromJmdictGzip(context.assets.open("dictionary/ja-jmdict-common.jsonl.data"))
        val loadMs = (System.nanoTime() - loadStart) / 1_000_000
        val samples = listOf("帰ったら電話してね。", "駅でミナトに会った。", "新しい駅へ行く。", "とても素敵です。", "葉は青い。")
        val tokenizeStart = System.nanoTime()
        val all = samples.map(analyzer::analyze)
        val analyzeMs = (System.nanoTime() - tokenizeStart) / 1_000_000
        val first = all.first()
        assertTrue(first.any { it.base == "帰る" && it.source == GlossSource.DICTIONARY })
        assertTrue(first.any { it.base == "電話" && it.source == GlossSource.DICTIONARY })
        assertTrue(first.any { it.grammarPhrase && it.text == "たら" })
        assertTrue(all[1].any { it.text == "ミナト" && it.source == GlossSource.UNKNOWN })
        assertTrue(all[2].none { it.grammarPhrase })
        assertTrue(all[3].none { it.grammarPhrase })
        assertTrue(all[4].any { it.text == "は" && it.meaning == "topic marker" })
        samples.zip(all).forEach { (source, spans) -> assertEquals(source, spans.filterNot { it.grammarPhrase }.joinToString("") { it.text }) }
        println("JMdict device=${android.os.Build.MODEL} API=${android.os.Build.VERSION.SDK_INT} asset=1,019,395B gzip load=${loadMs}ms fiveSentences=${analyzeMs}ms heapDelta=${usedHeap() - beforeHeap}B")
    }

    private fun usedHeap() = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() } + Debug.getNativeHeapAllocatedSize()
}
