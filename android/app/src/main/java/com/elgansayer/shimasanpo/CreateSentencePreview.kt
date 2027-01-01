package com.elgansayer.shimasanpo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.words.WordToSave
import com.elgansayer.shimasanpo.core.ai.SentenceExplanation
import com.elgansayer.shimasanpo.explain.JapaneseAnalysisRuntime
import com.elgansayer.shimasanpo.explain.OptionalDictionaryPacksPanel
import com.elgansayer.shimasanpo.explain.optionalDictionaryPackStore
import com.elgansayer.shimasanpo.explain.SentenceExplainPanel
import com.elgansayer.shimasanpo.explain.SentenceExplanationCache
import com.elgansayer.shimasanpo.explain.CachedSentenceExplanation
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.ui.PreviewPlayer
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.Toggle
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.StudyText
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import android.speech.tts.TextToSpeech
import android.widget.Toast
import java.util.Locale

private fun explanationProviderRevision(service: String, model: String, serverUrl: String?): String {
    val endpoint = serverUrl.orEmpty().toByteArray(Charsets.UTF_8)
    val endpointHash = java.security.MessageDigest.getInstance("SHA-256").digest(endpoint)
        .joinToString("") { "%02x".format(it) }
    return "$service|$model|$endpointHash"
}

@Composable
internal fun CreateSentencePreview(
    model: AppModel?, studyLanguage: String, meaningLanguage: String,
    sentence: String, suppliedMeaning: String, lineCount: Int,
    localAnalysis: CreateLocalAnalysisState,
    refreshAnalysis: () -> Unit,
    detailsOpen: Boolean,
    selectedSpan: com.elgansayer.shimasanpo.core.analysis.AnalysisSpan?,
    onOpenDetails: (com.elgansayer.shimasanpo.core.analysis.AnalysisSpan?) -> Unit,
    onCloseDetails: () -> Unit,
    onMeaningEdited: (String) -> Unit,
    lineIndex: Int, onSelectLine: (Int) -> Unit, allSentences: List<Pair<String, String?>>,
    onAddExample: (String, String) -> Unit, onFindWord: (String, List<String>) -> Unit,
) {
    if (sentence.isBlank()) return
    val context = LocalContext.current
    DisposableEffect(Unit) { onDispose { DeviceVoicePreview.stop() } }
    var aiAssisted by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var aiExplanation by remember(sentence, studyLanguage, meaningLanguage) { mutableStateOf<SentenceExplanation?>(null) }
    var aiError by remember(sentence, studyLanguage, meaningLanguage) { mutableStateOf<String?>(null) }
    var aiBusy by remember(sentence, studyLanguage, meaningLanguage) { mutableStateOf(false) }
    val spans = localAnalysis.spans
    val notes by produceState(emptyList(), studyLanguage) {
        value = if (studyLanguage.equals("ja", true)) runCatching { JapaneseAnalysisRuntime.teachingNotes(context) }.getOrDefault(emptyList()) else emptyList()
    }
    val cache = remember(context) { SentenceExplanationCache(File(context.noBackupFilesDir, "analysis/explanations.json")) }
    val providerRevision by produceState("", model) {
        val prefs = model?.graph?.aiPrefs ?: return@produceState
        prefs.state.collect { state ->
            value = explanationProviderRevision(
                state.service.id,
                state.models[state.service.id].orEmpty(),
                state.serverUrl.takeIf { state.service == com.elgansayer.shimasanpo.core.ai.AiService.SERVER },
            )
        }
    }
    val optionalDictionaryStore = remember(context, studyLanguage) {
        if (studyLanguage.equals("ja", true)) null else optionalDictionaryPackStore(context)
    }
    LaunchedEffect(aiAssisted, sentence, studyLanguage, meaningLanguage, suppliedMeaning, model, providerRevision) {
        aiExplanation = null
        aiError = null
        if (!aiAssisted) return@LaunchedEffect
        val app = model ?: run { aiError = "AI is unavailable in this view."; return@LaunchedEffect }
        aiBusy = true
        try {
            delay(350)
            val cached = cache.get(sentence, studyLanguage, meaningLanguage, suppliedMeaning.takeIf(String::isNotBlank), providerRevision)
            val result = cached ?: app.graph.ai.ask { client, access ->
                client.explainSentence(sentence, studyLanguage, meaningLanguage, suppliedMeaning.takeIf(String::isNotBlank), access)
            }.also { cache.put(sentence, studyLanguage, meaningLanguage, suppliedMeaning.takeIf(String::isNotBlank), it, providerRevision) }
            aiExplanation = result
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            aiError = failure.message ?: "Could not explain this line. You can retry from Explain sentence."
        } finally {
            aiBusy = false
        }
    }
    RiCard {
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Heading("Preview")
            if (lineCount > 1) FlowRow(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm),
                verticalArrangement = Arrangement.spacedBy(Space.xs),
            ) {
                SecondaryButton("Previous line", { onSelectLine((lineIndex - 1).coerceAtLeast(0)) }, enabled = lineIndex > 0)
                Text("Line ${lineIndex + 1} of $lineCount", modifier = Modifier.padding(top = 12.dp), color = Ri.c.textSecondary)
                SecondaryButton("Next line", { onSelectLine((lineIndex + 1).coerceAtMost(lineCount - 1)) }, enabled = lineIndex < lineCount - 1)
            }
            if (!localAnalysis.ready) Text("Loading local analysis…", color = Ri.c.textSecondary)
            else {
                val previewStyle = if (studyLanguage.equals("ja", true)) Ri.jp.hero else MaterialTheme.typography.headlineSmall
                StudyText(sentence, studyLanguage, Modifier.testTag("create-preview-sentence"), style = previewStyle)
                if (localAnalysis.failed) Text(
                    "Local analysis is unavailable. You can still explain and save this sentence.",
                    color = Ri.c.textSecondary,
                )
            }
            if (localAnalysis.ready && !localAnalysis.failed && spans.isNotEmpty()) {
                Text("Tap a word or grammar phrase for details.", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = Ri.c.textSecondary)
                val clickableSpans = spans.filter { it.start >= 0 && it.end <= sentence.length && it.start < it.end && it.text.any(Char::isLetterOrDigit) }
                    .distinctBy { Triple(it.start, it.end, it.grammarPhrase) }
                    .sortedWith(compareBy<com.elgansayer.shimasanpo.core.analysis.AnalysisSpan> { it.start }.thenByDescending { it.grammarPhrase }.thenByDescending { it.end - it.start })
                FlowRow(
                    Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.xs),
                    verticalArrangement = Arrangement.spacedBy(Space.xs),
                ) {
                    clickableSpans.forEach { span ->
                        val label = if (span.grammarPhrase) "${span.text} · grammar" else span.text
                        SecondaryButton(label, { onOpenDetails(span) }, selected = selectedSpan == span)
                    }
                }
            }
            if (suppliedMeaning.isNotBlank() && Ri.display.englishShown) {
                StudyText(suppliedMeaning, meaningLanguage, style = Ri.english, color = Ri.c.textSecondary)
            }
            Toggle("Include AI explanation in preview", aiAssisted) { aiAssisted = it }
            if (aiBusy) Text("Explaining this line…", color = Ri.c.textSecondary)
            aiError?.let { Text(it, color = Ri.c.danger) }
            aiExplanation?.let { result ->
                Text("AI explanation", style = androidx.compose.material3.MaterialTheme.typography.titleSmall)
                if (Ri.display.englishShown) {
                    StudyText(result.naturalMeaning, meaningLanguage, style = Ri.english)
                    StudyText(result.structure, meaningLanguage)
                    result.grammar.forEach { point ->
                        StudyText(point.text, studyLanguage)
                        StudyText(point.explanation, meaningLanguage)
                    }
                    SecondaryButton("Use suggested meaning", { onMeaningEdited(result.naturalMeaning) })
                } else Text("Explanation hidden with meanings.", color = Ri.c.textSecondary)
            }
            if (model != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    SecondaryButton("Preview voice", {
                        previewStudyVoice(model, context, sentence, studyLanguage)
                    })
                    PrimaryButton("Explore words and explain", { onOpenDetails(null) })
                }
            }
            if (studyLanguage.equals("ja", true)) Text(
                if (!localAnalysis.ready) "Loading bundled Japanese dictionary…"
                else if (localAnalysis.failed) "Bundled Japanese dictionary unavailable"
                else "Bundled Japanese dictionary · ${spans.size} words and phrases",
                color = Ri.c.textSecondary,
            )
            else OptionalDictionaryPacksPanel(
                studyLanguage, aiExplanationAvailable = null, store = requireNotNull(optionalDictionaryStore),
                meaningLanguage = meaningLanguage, onPackChanged = refreshAnalysis,
            )
        }
    }
    if (detailsOpen) SentenceDetailsDialog(
        model, sentence, studyLanguage, meaningLanguage, suppliedMeaning, spans, notes, cache,
        onMeaningEdited, onAddExample, onDismiss = onCloseDetails, lineCount = lineCount, allSentences = allSentences,
        selectedSpan = selectedSpan,
        onMeaningChanged = onMeaningEdited,
        onFindOccurrences = { span -> onFindWord(studyLanguage, listOf(span.base, span.text).distinct()) },
        onAddWordExample = { _, example, exampleMeaning ->
            onAddExample(example, exampleMeaning.takeIf { meaningLanguage.equals("en", true) }.orEmpty())
        },
    )
}

internal data class CreateLocalAnalysisState(
    val ready: Boolean,
    val spans: List<com.elgansayer.shimasanpo.core.analysis.AnalysisSpan>,
    val failed: Boolean,
)

@Composable
internal fun SentenceDetailsDialog(
    model: AppModel?, sentence: String, studyLanguage: String, meaningLanguage: String,
    suppliedMeaning: String?, spans: List<com.elgansayer.shimasanpo.core.analysis.AnalysisSpan>,
    notes: List<com.elgansayer.shimasanpo.explain.JapaneseTeachingNote>,
    cache: SentenceExplanationCache, onMeaningEdited: (String) -> Unit,
    onAddExample: (String, String) -> Unit, onDismiss: () -> Unit,
    lineCount: Int = 0, allSentences: List<Pair<String, String?>> = emptyList(),
    onFindOccurrences: (com.elgansayer.shimasanpo.core.analysis.AnalysisSpan) -> Unit = {},
    translationVisible: Boolean = Ri.display.englishShown,
    editableMeaning: Boolean = true,
    selectedSpan: com.elgansayer.shimasanpo.core.analysis.AnalysisSpan? = null,
    onAddWordExample: (com.elgansayer.shimasanpo.core.analysis.AnalysisSpan, String, String) -> Unit = { _, example, meaning -> onAddExample(example, meaning) },
    onMeaningChanged: (String) -> Unit = {},
) {
    val providerRevision by produceState("", model) {
        val prefs = model?.graph?.aiPrefs ?: return@produceState
        prefs.state.collect { state ->
            value = explanationProviderRevision(
                state.service.id,
                state.models[state.service.id].orEmpty(),
                state.serverUrl.takeIf { state.service == com.elgansayer.shimasanpo.core.ai.AiService.SERVER },
            )
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        val context = LocalContext.current
        RiCard(Modifier.fillMaxWidth().padding(8.dp)) {
            SentenceExplainPanel(
                sentence = sentence, studyLanguage = studyLanguage, meaningLanguage = meaningLanguage,
                suppliedMeaning = suppliedMeaning, spans = spans, translationVisible = translationVisible,
                explain = { source, study, meaning, supplied ->
                    requireNotNull(model) { "Connect an AI provider to explain this sentence." }.graph.ai.ask { client, access ->
                        client.explainSentence(source, study, meaning, supplied, access)
                    }
                },
                onMeaningSuggested = onMeaningEdited,
                onStarWord = { span, source ->
                    val read = span.reading ?: span.base
                    model?.toggleWord(WordToSave(span.base, read, span.meaning.orEmpty(), pos = span.partsOfSpeech.joinToString(" · "), example = source))
                },
                onFindOccurrences = onFindOccurrences,
                onAddExample = onAddExample,
                onAddWordExample = onAddWordExample,
                onPlayExample = { example ->
                    previewStudyVoice(model, context, example, studyLanguage)
                },
                onDismiss = onDismiss, cache = cache, teachingNotes = notes,
                editableMeaning = editableMeaning,
                selectedSpan = selectedSpan,
                onMeaningChanged = onMeaningChanged,
                providerRevision = providerRevision,
                bulkLineCount = lineCount,
                onExplainAll = if (allSentences.size > 1) ({ count ->
                    require(count == allSentences.size)
                    val app = requireNotNull(model) { "Connect an AI provider to explain these sentences." }
                    val selectedMeaning = suppliedMeaning?.takeIf { it.isNotBlank() }
                    val currentIndex = allSentences.indexOfFirst { (source, meaning) ->
                        source == sentence && meaning?.takeIf { it.isNotBlank() } == selectedMeaning
                    }
                    require(currentIndex >= 0) { "The selected line changed. Select it again before explaining the list." }
                    val ordered = listOf(allSentences[currentIndex]) + allSentences.filterIndexed { index, _ -> index != currentIndex }
                    val accepted = mutableListOf<CachedSentenceExplanation>()
                    var flushed = 0
                    try {
                        ordered.forEach { (source, supplied) ->
                            val result = cache.get(source, studyLanguage, meaningLanguage, supplied, providerRevision)
                                ?: app.graph.ai.ask { client, access -> client.explainSentence(source, studyLanguage, meaningLanguage, supplied, access) }
                            accepted += CachedSentenceExplanation(source, supplied, result)
                            if (accepted.size - flushed >= 10) {
                                cache.putBatch(studyLanguage, meaningLanguage, accepted.drop(flushed), context = providerRevision, retainEntries = accepted.size)
                                flushed = accepted.size
                            }
                        }
                    } finally {
                        if (accepted.size > flushed) {
                            cache.putBatch(studyLanguage, meaningLanguage, accepted.drop(flushed), context = providerRevision, retainEntries = accepted.size)
                        }
                    }
                    accepted.firstOrNull()?.result
                }) else null,
            )
        }
    }
}

internal fun previewStudyVoice(model: AppModel?, context: android.content.Context, text: String, language: String) {
    when (language.substringBefore('-').lowercase(Locale.ROOT)) {
        "ja" -> model?.preview?.play("create-preview/ja/${text.hashCode()}", listOf(PreviewPlayer.Part(text, Lang.JA, null)))
            ?: DeviceVoicePreview.speak(context, text, language, model?.learner?.value?.speed ?: 1f)
        "en" -> model?.preview?.play("create-preview/en/${text.hashCode()}", listOf(PreviewPlayer.Part(text, Lang.EN, null)))
            ?: DeviceVoicePreview.speak(context, text, language, model?.learner?.value?.speed ?: 1f)
        else -> DeviceVoicePreview.speak(context, text, language, model?.learner?.value?.speed ?: 1f)
    }
}

/** A private device TTS preview for languages outside the routed JA/EN provider path. */
private object DeviceVoicePreview {
    private var generation = 0
    private var engine: TextToSpeech? = null

    fun speak(context: android.content.Context, text: String, language: String, rate: Float) {
        val request = synchronized(this) {
            generation += 1
            engine?.stop()
            engine?.shutdown()
            engine = null
            generation
        }
        val next = TextToSpeech(context.applicationContext) { status ->
            val current = synchronized(this) { if (request == generation) engine else null } ?: return@TextToSpeech
            if (status != TextToSpeech.SUCCESS) {
                Toast.makeText(context, "A speech voice could not be started.", Toast.LENGTH_SHORT).show()
                return@TextToSpeech
            }
            val availability = current.setLanguage(Locale.forLanguageTag(language))
            if (availability < TextToSpeech.LANG_AVAILABLE) {
                Toast.makeText(context, "No installed voice is available for $language.", Toast.LENGTH_SHORT).show()
                return@TextToSpeech
            }
            current.setSpeechRate(rate.coerceIn(0.5f, 2f))
            current.speak(text, TextToSpeech.QUEUE_FLUSH, null, "create-voice-preview-$request")
        }
        synchronized(this) {
            if (request == generation) engine = next else next.shutdown()
        }
    }

    fun stop() = synchronized(this) {
        generation += 1
        engine?.stop()
        engine?.shutdown()
        engine = null
    }
}
