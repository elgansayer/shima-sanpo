package com.elgansayer.shimasanpo.explain

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalUriHandler
import com.elgansayer.shimasanpo.core.ai.ExplanationPoint
import com.elgansayer.shimasanpo.core.ai.SentenceExplanation
import com.elgansayer.shimasanpo.core.analysis.AnalysisSpan
import com.elgansayer.shimasanpo.core.analysis.GlossSource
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

    Column(modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(sentence, style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (busy) "Explaining…" else "Explain sentence", modifier = Modifier.clickable(enabled = !busy) { launchExplanation() }.semantics { role = Role.Button }.padding(10.dp))
            if (busy) CircularProgressIndicator()
            if (busy) Text("Cancel", modifier = Modifier.clickable {
                generation++; request?.cancel(); request = null; busy = false
            }.semantics { role = Role.Button }.padding(10.dp))
            Text("Close", modifier = Modifier.clickable(onClick = onDismiss).semantics { role = Role.Button }.padding(10.dp))
        }
        if (onExplainAll != null && bulkLineCount > 1) {
            Text("Explain all $bulkLineCount lines", modifier = Modifier.clickable(enabled = !busy) {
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
            }.semantics { role = Role.Button }.padding(vertical = 8.dp))
        }
        if (spans.isNotEmpty()) {
            Text("Words and phrases", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            spans.forEach { span ->
                Text(
                    text = buildString { append(span.text); span.reading?.let { append(" · "); append(it) }; if (glossAvailable(span)) span.meaning?.let { append(" — "); append(it) }; if (span.base != span.text) append(" · base: ${span.base}"); if (span.grammarPhrase) append(" · grammar phrase") },
                    modifier = Modifier.fillMaxWidth().clickable { selected = span }.semantics {
                        role = Role.Button
                        contentDescription = buildString { append(span.text); span.reading?.let { append(", reading $it") }; if (glossAvailable(span)) span.meaning?.let { append(", meaning $it") }; if (span.grammarPhrase) append(", grammar phrase") }
                    }.padding(horizontal = 8.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            }
        }
        selected?.let { detail ->
            Text("Word details", style = MaterialTheme.typography.titleMedium)
            Text("${detail.text}${detail.reading?.let { " · $it" }.orEmpty()}", style = MaterialTheme.typography.titleLarge)
            if (detail.base != detail.text) Text("Base form ${detail.base}")
            detail.conjugation?.let { Text("Form $it") }
            if (glossAvailable(detail)) detail.meaning?.let { Text(it) }
            explanation?.grammar?.filter { it.sourceStart < detail.end && it.sourceEnd > detail.start }?.forEach { point ->
                if (translationVisible) {
                    Text("AI context", style = MaterialTheme.typography.labelLarge)
                    ExplanationDetail(point)
                }
            }
            Text(when (detail.source) { GlossSource.DICTIONARY -> "Dictionary entry"; GlossSource.RULE -> "Grammar guide"; GlossSource.UNKNOWN -> "No local entry yet" })
            detail.partsOfSpeech.takeIf { it.isNotEmpty() }?.let { Text(it.joinToString(" · ")) }
            detail.entry?.sourceName?.let { Text(it) }
            detail.entry?.sourceUrl?.let { sourceUrl -> Text("Dictionary source", modifier = Modifier.clickable { uri.openUri(sourceUrl) }.semantics { role = Role.Button }) }
            detail.entry?.licence?.let { licence -> Text("Licence · $licence", modifier = Modifier.clickable { uri.openUri(if (licence == "CC-BY-SA-4.0") "https://creativecommons.org/licenses/by-sa/4.0/" else "https://www.apache.org/licenses/LICENSE-2.0") }.semantics { role = Role.Button }) }
            if (glossAvailable(detail)) detail.entry?.senses?.drop(1)?.take(5)?.forEach { Text(it) }
            detail.entry?.examples?.forEach { example ->
                Text(example, modifier = Modifier.clickable { onPlayExample(example) }.semantics { role = Role.Button; contentDescription = "Play example $example" }.padding(vertical = 4.dp))
                Text("Add this example to a personal island", modifier = Modifier.clickable { onAddWordExample(detail, example, "") }.semantics { role = Role.Button }.padding(vertical = 4.dp))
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
                    Text(example.japanese, modifier = Modifier.clickable { onPlayExample(example.japanese) }.semantics { role = Role.Button; contentDescription = "Play example ${example.japanese}" }.padding(vertical = 4.dp))
                    if (translationVisible && meaningLanguage.equals("en", true)) Text(example.meaning)
                    Text("Add example to a personal island", modifier = Modifier.clickable { onAddWordExample(detail, example.japanese, example.meaning) }.semantics { role = Role.Button }.padding(vertical = 4.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Star word", modifier = Modifier.clickable { onStarWord(detail, sentence) }.semantics { role = Role.Button }.padding(8.dp))
                Text("Find in islands", modifier = Modifier.clickable { onFindOccurrences(detail) }.semantics { role = Role.Button }.padding(8.dp))
            }
        }
        if (translationVisible) {
            OutlinedTextField(meaningDraft, { meaningDraft = it; explanation = null; onMeaningChanged(it) }, label = { Text("Meaning${if (editableMeaning) " (editable)" else ""}") }, modifier = Modifier.fillMaxWidth(), enabled = editableMeaning)
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (!translationVisible && explanation != null) Text("Sentence explanation is hidden with translations.")
        explanation?.takeIf { translationVisible }?.let { result ->
            Text("AI explanation", style = MaterialTheme.typography.labelLarge)
            Text(result.naturalMeaning, style = MaterialTheme.typography.titleMedium)
            if (editableMeaning && result.naturalMeaning.isNotBlank()) Text("Use suggested meaning", modifier = Modifier.clickable {
                val suggestedKey = listOf(sentence, studyLanguage, meaningLanguage, result.naturalMeaning, providerRevision).joinToString("\u0000")
                preservedSuggestion = suggestedKey to result
                meaningDraft = result.naturalMeaning; explanation = result; currentSuggest(result.naturalMeaning)
            }.semantics { role = Role.Button }.padding(vertical = 8.dp))
            Text(result.structure)
            result.grammar.forEach { point -> ExplanationDetail(point) }
            result.register?.let { Text(it) }
            result.ambiguity?.let { Text(it) }
        }
    }
}

@Composable
private fun ExplanationDetail(point: ExplanationPoint) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(point.text, style = MaterialTheme.typography.titleSmall)
        Text(point.explanation)
    }
}
