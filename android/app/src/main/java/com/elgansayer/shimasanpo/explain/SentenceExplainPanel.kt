package com.elgansayer.shimasanpo.explain

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.focusable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalUriHandler
import com.elgansayer.shimasanpo.core.ai.ExplanationPoint
import com.elgansayer.shimasanpo.core.ai.SentenceExplanation
import com.elgansayer.shimasanpo.core.analysis.AnalysisSpan
import com.elgansayer.shimasanpo.core.analysis.GlossSource
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.words.StudyText
import com.elgansayer.shimasanpo.ui.words.studyTextStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Reusable Create and reader panel for local word lookup and on-demand sentence explanation. */
@Composable
@OptIn(ExperimentalLayoutApi::class)
fun SentenceExplainPanel(
    sentence: String,
    studyLanguage: String,
    meaningLanguage: String,
    suppliedMeaning: String?,
    spans: List<AnalysisSpan>,
    translationVisible: Boolean,
    explain: suspend (String, String, String, String?) -> SentenceExplanation,
    onMeaningSuggested: (String) -> Unit,
    onStarWord: (AnalysisSpan, String) -> Unit,
    onFindOccurrences: (AnalysisSpan) -> Unit,
    onAddExample: (String, String) -> Unit,
    onPlayExample: (String) -> Unit,
    onDismiss: () -> Unit,
    onAddWordExample: (AnalysisSpan, String, String) -> Unit = { _, example, meaning -> onAddExample(example, meaning) },
    cache: SentenceExplanationCache? = null,
    teachingNotes: List<JapaneseTeachingNote> = emptyList(),
    selectedSpan: AnalysisSpan? = null,
    editableMeaning: Boolean = true,
    providerRevision: String = "",
    bulkLineCount: Int = 0,
    onExplainAll: (suspend (Int) -> SentenceExplanation?)? = null,
    onMeaningChanged: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val detailFocusRequester = remember { FocusRequester() }
    var request by remember { mutableStateOf<Job?>(null) }
    var explanation by remember { mutableStateOf<SentenceExplanation?>(null) }
    var selected by remember(sentence, studyLanguage, meaningLanguage, selectedSpan) { mutableStateOf(selectedSpan) }
    var meaningDraft by remember(sentence, studyLanguage, meaningLanguage, suppliedMeaning) { mutableStateOf(suppliedMeaning.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var generation by remember { mutableIntStateOf(0) }
    var preservedSuggestion by remember { mutableStateOf<Pair<String, SentenceExplanation>?>(null) }
    val key = listOf(sentence, studyLanguage, meaningLanguage, meaningDraft, providerRevision).joinToString("\u0000")
    val currentKey by rememberUpdatedState(key)
    val currentExplain by rememberUpdatedState(explain)
    val currentSuggest by rememberUpdatedState(onMeaningSuggested)
    val currentBulk by rememberUpdatedState(onExplainAll)
    val uri = LocalUriHandler.current
    fun glossAvailable(span: AnalysisSpan) = translationVisible && when {
        span.entry != null -> span.entry?.language?.equals(meaningLanguage, true) == true
        span.source == GlossSource.RULE -> meaningLanguage.equals("en", true)
        else -> true
    }
    val selectSpan: (AnalysisSpan) -> Unit = { span ->
        selected = span
        scope.launch {
            scrollState.animateScrollTo(0)
            withFrameNanos { }
            detailFocusRequester.requestFocus()
        }
    }

    LaunchedEffect(key) {
        generation++
        request?.cancel(); request = null
        error = null; busy = false
        val preserved = preservedSuggestion?.takeIf { it.first == key }?.second
        explanation = preserved
        if (preserved == null) explanation = cache?.get(sentence, studyLanguage, meaningLanguage, meaningDraft, providerRevision)
    }
    DisposableEffect(Unit) { onDispose { request?.cancel() } }

    val launchExplanation: () -> Unit = {
        request?.cancel()
        val source = sentence
        val study = studyLanguage
        val meaning = meaningLanguage
        val supplied = meaningDraft.takeIf { it.isNotBlank() }
        val requestedKey = key
        val requestedGeneration = generation
        busy = true; error = null
        request = scope.launch {
            try {
                val result = cache?.get(source, study, meaning, supplied, providerRevision) ?: currentExplain(source, study, meaning, supplied)
                if (currentKey == requestedKey && generation == requestedGeneration) {
                    explanation = result
                    cache?.put(source, study, meaning, supplied, result, providerRevision)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (currentKey == requestedKey && generation == requestedGeneration) error = failure.message ?: "Could not explain this sentence. Try again."
            } finally {
                if (currentKey == requestedKey && generation == requestedGeneration) busy = false
            }
        }
    }

    Column(modifier.verticalScroll(scrollState).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StudyText(sentence, studyLanguage, style = MaterialTheme.typography.headlineSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SecondaryButton(if (busy) "Explaining…" else "Explain sentence", launchExplanation, enabled = !busy)
            if (busy) {
                CircularProgressIndicator()
                QuietButton("Cancel", {
                    generation++
                    request?.cancel()
                    request = null
                    busy = false
                })
            }
            QuietButton("Close", onDismiss)
        }
        if (onExplainAll != null && bulkLineCount > 1) {
            SecondaryButton("Explain all $bulkLineCount lines", {
                request?.cancel(); generation++
                val myGeneration = generation; val requestedKey = key
                val source = sentence
                val study = studyLanguage
                val meaning = meaningLanguage
                val supplied = meaningDraft.takeIf { it.isNotBlank() }
                busy = true; error = null
                request = scope.launch { try {
                    val selectedResult = currentBulk?.invoke(bulkLineCount)
                        ?: cache?.get(source, study, meaning, supplied, providerRevision)
                        ?: currentExplain(source, study, meaning, supplied)
                    if (generation == myGeneration && currentKey == requestedKey) {
                        explanation = selectedResult
                        error = null
                    }
                }
                    catch (cancelled: CancellationException) { throw cancelled }
                    catch (failure: Exception) { if (generation == myGeneration && currentKey == requestedKey) error = failure.message ?: "Could not explain the lines. Try again." }
                    finally { if (generation == myGeneration && currentKey == requestedKey) busy = false } }
            }, enabled = !busy)
        }
        selected?.let { detail ->
            Text(
                "Word details",
                modifier = Modifier.focusRequester(detailFocusRequester).focusable().semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
            StudyText(detail.text, studyLanguage, style = MaterialTheme.typography.titleLarge)
            detail.reading?.let { StudyText(it, studyLanguage, color = Ri.c.textSecondary) }
            if (detail.base != detail.text) {
                Text("Base form", style = MaterialTheme.typography.labelMedium)
                StudyText(detail.base, studyLanguage)
            }
            detail.conjugation?.let { Text("Form $it") }
            if (glossAvailable(detail)) detail.meaning?.let { StudyText(it, meaningLanguage, style = Ri.english) }
            explanation?.grammar?.filter { it.sourceStart < detail.end && it.sourceEnd > detail.start }?.forEach { point ->
                if (translationVisible) {
                    Text("AI context", style = MaterialTheme.typography.labelLarge)
                    ExplanationDetail(point, studyLanguage, meaningLanguage)
                }
            }
            Text(when (detail.source) { GlossSource.DICTIONARY -> "Dictionary entry"; GlossSource.RULE -> "Grammar guide"; GlossSource.UNKNOWN -> "No local entry yet" })
            detail.partsOfSpeech.takeIf { it.isNotEmpty() }?.let { Text(it.joinToString(" · ")) }
            detail.entry?.sourceName?.let { Text(it) }
            detail.entry?.sourceUrl?.let { sourceUrl -> QuietButton("Dictionary source", { uri.openUri(sourceUrl) }) }
            detail.entry?.licence?.let { licence ->
                val licenceUrl = when (licence) {
                    "CC-BY-SA-4.0" -> "https://creativecommons.org/licenses/by-sa/4.0/"
                    "Apache-2.0" -> "https://www.apache.org/licenses/LICENSE-2.0"
                    else -> null
                }
                if (licenceUrl == null) Text("Licence · $licence")
                else QuietButton("Licence · $licence", { uri.openUri(licenceUrl) })
            }
            if (glossAvailable(detail)) detail.entry?.senses?.drop(1)?.take(5)?.forEach { StudyText(it, meaningLanguage, style = Ri.english) }
            detail.entry?.examples?.forEach { example ->
                PlayStudyExample(example, studyLanguage, onPlayExample)
                QuietButton("Add this example to a personal island", { onAddWordExample(detail, example, "") })
            }
            val teaching = teachingNotes.filter { note ->
                val clean = note.pattern.removePrefix("〜").removePrefix("~").removeSuffix("〜").removeSuffix("~")
                clean == detail.text || clean == detail.base
            }
            teaching.forEach { note ->
                Text("Teaching note · ${note.title}", style = MaterialTheme.typography.titleSmall)
                note.partsOfSpeech?.let { Text(it) }
                if (translationVisible && meaningLanguage.equals("en", true)) Text(note.explanation)
                note.formation?.let { Text("Formation · $it") }
                if (translationVisible && meaningLanguage.equals("en", true)) note.contrast?.let { Text("Usage comparison · $it") }
                note.examples.forEach { example ->
                    PlayStudyExample(example.japanese, "ja", onPlayExample)
                    if (translationVisible && meaningLanguage.equals("en", true)) StudyText(example.meaning, "en", style = Ri.english)
                    QuietButton("Add example to a personal island", { onAddWordExample(detail, example.japanese, example.meaning) })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                QuietButton("Star word", { onStarWord(detail, sentence) })
                QuietButton("Find in islands", { onFindOccurrences(detail) })
            }
        }
        if (translationVisible) {
            OutlinedTextField(
                meaningDraft, { meaningDraft = it; explanation = null; onMeaningChanged(it) },
                label = { Text("Meaning${if (editableMeaning) " (editable)" else ""}") },
                modifier = Modifier.fillMaxWidth(), enabled = editableMeaning,
                textStyle = studyTextStyle(meaningLanguage, Ri.english),
            )
        }
        error?.let {
            Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = MaterialTheme.colorScheme.error)
        }
        if (!translationVisible && explanation != null) Text("Sentence explanation is hidden with translations.")
        explanation?.takeIf { translationVisible }?.let { result ->
            Text("AI explanation", style = MaterialTheme.typography.labelLarge)
            StudyText(result.naturalMeaning, meaningLanguage, style = MaterialTheme.typography.titleMedium)
            if (editableMeaning && result.naturalMeaning.isNotBlank()) QuietButton("Use suggested meaning", {
                val suggestedKey = listOf(sentence, studyLanguage, meaningLanguage, result.naturalMeaning, providerRevision).joinToString("\u0000")
                preservedSuggestion = suggestedKey to result
                meaningDraft = result.naturalMeaning; explanation = result; currentSuggest(result.naturalMeaning)
            })
            StudyText(result.structure, meaningLanguage)
            result.grammar.forEach { point -> ExplanationDetail(point, studyLanguage, meaningLanguage) }
            result.register?.let { StudyText(it, meaningLanguage) }
            result.ambiguity?.let { StudyText(it, meaningLanguage) }
        }
        if (spans.isNotEmpty()) {
            Text("Words and phrases", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            spans.forEach { span ->
                Text(
                    text = buildString { append(span.text); span.reading?.let { append(" · "); append(it) }; if (glossAvailable(span)) span.meaning?.let { append(" — "); append(it) }; if (span.base != span.text) append(" · base: ${span.base}"); if (span.grammarPhrase) append(" · grammar phrase") },
                    modifier = Modifier.heightIn(min = 48.dp).clickable { selectSpan(span) }.semantics {
                        role = Role.Button
                        contentDescription = buildString { append(span.text); span.reading?.let { append(", reading $it") }; if (glossAvailable(span)) span.meaning?.let { append(", meaning $it") }; if (span.grammarPhrase) append(", grammar phrase") }
                    }.padding(horizontal = 8.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            }
        }
    }
}

@Composable
private fun PlayStudyExample(text: String, language: String, play: (String) -> Unit) {
    StudyText(
        text, language,
        Modifier.heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClickLabel = "Play example") { play(text) }
            .padding(vertical = 10.dp),
        style = MaterialTheme.typography.bodyLarge,
    )
}

@Composable
private fun ExplanationDetail(point: ExplanationPoint, studyLanguage: String, meaningLanguage: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        StudyText(point.text, studyLanguage, style = MaterialTheme.typography.titleSmall)
        StudyText(point.explanation, meaningLanguage)
    }
}
