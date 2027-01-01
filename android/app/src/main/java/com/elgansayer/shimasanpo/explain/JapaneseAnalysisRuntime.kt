package com.elgansayer.shimasanpo.explain

import android.content.Context
import android.util.Log
import java.io.File
import com.elgansayer.shimasanpo.core.analysis.AnalysisSpan
import com.elgansayer.shimasanpo.core.analysis.DictionaryEntry
import com.elgansayer.shimasanpo.core.analysis.JapaneseSentenceAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.BreakIterator
import java.util.Locale
import com.elgansayer.shimasanpo.core.analysis.GlossSource

/** One lazily loaded, process-wide index. Opening Create or the reader never loads it on the UI thread. */
object JapaneseAnalysisRuntime {
    private const val TAG = "JapaneseAnalysisRuntime"
    private val lock = Mutex()
    @Volatile private var loaded: JapaneseSentenceAnalyzer? = null
    @Volatile private var notes: List<JapaneseTeachingNote>? = null
    @Volatile private var cache: SentenceAnalysisCache? = null
    @Volatile private var optionalPacks: OptionalDictionaryPackStore? = null

    private suspend fun analyzer(context: Context): JapaneseSentenceAnalyzer {
        loaded?.let { return it }
        return lock.withLock {
            loaded ?: withContext(Dispatchers.IO + NonCancellable) {
                loaded ?: JapaneseSentenceAnalyzer.fromJmdictGzip(
                    context.applicationContext.assets.open("dictionary/ja-jmdict-common.jsonl.data"),
                ).also { loaded = it }
            }
        }
    }

    suspend fun analyze(context: Context, sentence: String, studyLanguage: String = "ja", meaningLanguage: String = "en"): List<AnalysisSpan> {
        return analyzeInternal(context, sentence, studyLanguage, meaningLanguage, useSentenceCache = true)
    }

    suspend fun lookupJapaneseWord(context: Context, word: String): List<DictionaryEntry> {
        val tokenizer = analyzer(context)
        return withContext(Dispatchers.Default) { tokenizer.lookupWord(word) }
    }

    /** Analyze one sentence without perturbing the small UI-result cache, for bounded background scans. */
    suspend fun analyzeUncached(context: Context, sentence: String, studyLanguage: String = "ja", meaningLanguage: String = "en"): List<AnalysisSpan> {
        return analyzeInternal(context, sentence, studyLanguage, meaningLanguage, useSentenceCache = false)
    }

    private suspend fun analyzeInternal(
        context: Context,
        sentence: String,
        studyLanguage: String,
        meaningLanguage: String,
        useSentenceCache: Boolean,
    ): List<AnalysisSpan> {
        val lang = studyLanguage.lowercase(Locale.ROOT)
        // Japanese analysis is bundled and independent from the optional pack registry.
        // A malformed/missing optional registry must never suppress JMdict tokenization.
        val packStore = if (lang == "ja") null else optionalPacks ?: synchronized(this) {
            optionalPacks ?: runCatching { optionalDictionaryPackStore(context) }
                .onFailure { Log.w(TAG, "Optional dictionary registry unavailable; continuing with local token spans.", it) }
                .getOrNull()?.also { optionalPacks = it }
        }
        val optionalPack = try {
            if (packStore == null) null else withContext(Dispatchers.IO) {
                packStore.supported.firstOrNull { it.studyLanguage == lang && it.meaningLanguage == meaningLanguage.lowercase(Locale.ROOT) }?.takeIf { packStore.attribution(lang) != null }
            }
        } catch (failure: Exception) {
            if (failure is CancellationException) throw failure
            Log.w(TAG, "Optional dictionary metadata unavailable for $lang; continuing without dictionary glosses.", failure)
            null
        }
        val version = if (lang == "ja") JapaneseSentenceAnalyzer.ANALYSIS_VERSION else optionalPack?.sha256 ?: "unavailable-$lang-$meaningLanguage-v1"
        val analysisCache = if (useSentenceCache) cache ?: synchronized(this) {
            cache ?: SentenceAnalysisCache(File(context.applicationContext.noBackupFilesDir, "analysis/local-spans.json")).also { cache = it }
        } else null
        analysisCache?.get(sentence, lang, meaningLanguage, version)
            ?.takeIf { it.isNotEmpty() || sentence.isBlank() }
            ?.let { return it }
        val spans = if (lang == "ja") {
            val tokenizer = analyzer(context)
            withContext(Dispatchers.Default) { tokenizer.analyze(sentence) }
        } else {
            withContext(Dispatchers.IO) {
                val iterator = BreakIterator.getWordInstance(Locale.forLanguageTag(lang))
                iterator.setText(sentence)
                val raw = ArrayList<AnalysisSpan>()
                var start = iterator.first()
                var end = iterator.next()
                while (end != BreakIterator.DONE) {
                    if (end > start) {
                        val text = sentence.substring(start, end)
                        raw += AnalysisSpan(start, end, text, text, source = GlossSource.UNKNOWN)
                    }
                    start = end
                    end = iterator.next()
                }
                val entries = optionalPack?.let {
                    runCatching { packStore?.lookupMany(lang, raw.map { span -> span.text }) }
                        .onFailure { Log.w(TAG, "Optional dictionary lookup failed for $lang; keeping selectable source spans.", it) }
                        .getOrNull()
                }.orEmpty()
                raw.map { span ->
                    val entry = entries[span.text]
                    if (entry == null) span else span.copy(base = entry.written, reading = null, meaning = entry.senses.firstOrNull(), source = GlossSource.DICTIONARY, partsOfSpeech = entry.partsOfSpeech, entry = entry)
                }
            }
        }
        if (analysisCache != null) analysisCache.put(sentence, lang, meaningLanguage, version, spans)
        return spans
    }

    suspend fun teachingNotes(context: Context): List<JapaneseTeachingNote> {
        notes?.let { return it }
        return lock.withLock {
            notes ?: withContext(Dispatchers.IO) {
                JapaneseTeachingNotes.load(context.applicationContext.assets.open("dictionary/ja-teaching.json"))
            }.also { notes = it }
        }
    }
}
