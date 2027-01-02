package com.elgansayer.shimasanpo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.Library
import com.elgansayer.shimasanpo.occurrenceSearchTerms
import com.elgansayer.shimasanpo.matchesOccurrence
import com.elgansayer.shimasanpo.previewStudyVoice
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.interop.StudyForm
import com.elgansayer.shimasanpo.core.interop.StudyLine
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.EmptyState
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.islandOf
import com.elgansayer.shimasanpo.ui.linesOf
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.StudyText
import com.elgansayer.shimasanpo.ui.words.asShown
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

private sealed interface OccurrenceHit {
    val source: String
    data class Native(val island: Island, val line: Sentence) : OccurrenceHit { override val source get() = line.ttsText }
    data class Pack(
        val packName: String,
        val islandName: String,
        val sourceKind: String,
        val line: StudyLine,
        val form: StudyForm,
    ) : OccurrenceHit { override val source get() = form.text }
}

private data class OccurrenceResults(val hits: List<OccurrenceHit>, val scanned: Int, val truncated: Boolean)

/** Exact token/base-form lookup across native lessons and imported/personal Island Packs. */
@Composable
internal fun IslandOccurrenceSearchScreen(
    model: AppModel,
    studyLanguage: String,
    terms: List<String>,
    onBack: () -> Unit,
    open: (String, String?) -> Unit,
) {
    val ready by model.ready.collectAsStateWithLifecycle()
    val content = ready?.content ?: return
    val state by model.learner.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val wanted = remember(terms) { occurrenceSearchTerms(terms) }
    var maxLines by remember(terms, studyLanguage) { mutableStateOf(500) }
    var maxResults by remember(terms, studyLanguage) { mutableStateOf(100) }
    var result by remember(terms, studyLanguage, maxLines, maxResults) { mutableStateOf<OccurrenceResults?>(null) }
    LaunchedEffect(content, state.customIslands, state.customSentences, studyLanguage, wanted, maxLines, maxResults) {
        if (wanted.isEmpty()) return@LaunchedEffect
        result = null
        try {
            result = withContext(Dispatchers.IO) {
                val hits = mutableListOf<OccurrenceHit>()
                var scanned = 0
                fun hit(spans: List<com.elgansayer.shimasanpo.core.analysis.AnalysisSpan>) = matchesOccurrence(spans, wanted)
                for (island in (content.allIslands + state.islands).distinctBy { it.id }) {
                    if (!studyLanguage.equals("ja", true)) break
                    val lines = content.linesOf(state, island.id)
                    for (line in lines) {
                        currentCoroutineContext().ensureActive()
                        val source = line.ttsText
                        if (source.isBlank()) continue
                        if (++scanned > maxLines || hits.size >= maxResults) return@withContext OccurrenceResults(hits, scanned - 1, true)
                        val spans = com.elgansayer.shimasanpo.explain.JapaneseAnalysisRuntime.analyzeUncached(context, source, "ja", "en")
                        if (hit(spans)) hits += OccurrenceHit.Native(island, line)
                        if (scanned % 20 == 0) yield()
                    }
                }
                val library = Library(context)
                val packs = library.packs()
                for ((file, pack) in packs) {
                    if (!pack.language.equals(studyLanguage, true)) continue
                    for (island in pack.islands) for (line in island.items) {
                        currentCoroutineContext().ensureActive()
                        val form = line.forms["text"] ?: continue
                        if (form.text.isBlank()) continue
                        if (++scanned > maxLines || hits.size >= maxResults) return@withContext OccurrenceResults(hits, scanned - 1, true)
                        val spans = com.elgansayer.shimasanpo.explain.JapaneseAnalysisRuntime.analyzeUncached(
                            context, form.text, pack.language, "en",
                        )
                        if (hit(spans)) {
                            val sourceKind = when (file.parentFile?.canonicalFile) {
                                library.personal.canonicalFile -> "Personal island"
                                library.courses.canonicalFile -> "Downloaded course"
                                else -> "Imported island"
                            }
                            hits += OccurrenceHit.Pack(file.name, island.name, sourceKind, line, form)
                        }
                        if (scanned % 20 == 0) yield()
                    }
                }
                OccurrenceResults(hits, scanned, false)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            android.util.Log.w("IslandOccurrences", "Token occurrence search failed", failure)
            result = OccurrenceResults(emptyList(), 0, false)
        }
    }

    Column(Modifier.fillMaxSize(), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
        Row(
            Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = Space.gutter, vertical = Space.xs),
            horizontalArrangement = Arrangement.spacedBy(Space.sm),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            RiIconButton("Back", Icons.AutoMirrored.Filled.ArrowBack, onBack)
            Column {
                Heading("Occurrences")
                StudyText(terms.distinct().joinToString(" · "), studyLanguage, color = Ri.c.textSecondary)
            }
        }
        val shown = result
        if (shown == null) {
            Text("Searching lines…", Modifier.padding(Space.gutter), color = Ri.c.textSecondary)
        } else if (shown.hits.isEmpty()) {
            EmptyState(Icons.Filled.SearchOff, "No occurrences", body = "No matching base form or surface form was found in this study language.")
        } else {
            LazyColumn(
                Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = Space.gutter, vertical = Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                items(shown.hits, key = { hit -> when (hit) {
                    is OccurrenceHit.Native -> "native/${hit.island.id}/${hit.line.id}"
                    is OccurrenceHit.Pack -> "pack/${hit.packName}/${hit.islandName}/${hit.line.id}"
                } }) { hit ->
                    val openResult: (() -> Unit)? = (hit as? OccurrenceHit.Native)?.let { native ->
                        { open(native.island.id, native.line.id) }
                    }
                    val resultTag = when (hit) {
                        is OccurrenceHit.Native -> "occurrence-native-${hit.line.id}"
                        is OccurrenceHit.Pack -> "occurrence-pack-${hit.packName}-${hit.line.id}"
                    }
                    RiCard(modifier = Modifier.testTag(resultTag), onClick = openResult) {
                        when (hit) {
                            is OccurrenceHit.Native -> {
                                Text(hit.island.name, style = MaterialTheme.typography.labelMedium, color = Ri.c.primary)
                                LineText(model, state, hit.line.asShown(), style = Ri.jp.inline, tappable = false, romaji = false)
                            }
                            is OccurrenceHit.Pack -> {
                                Text("${hit.islandName} · ${hit.sourceKind}", style = MaterialTheme.typography.labelMedium, color = Ri.c.primary)
                                StudyText(hit.source, hit.form.language, style = MaterialTheme.typography.bodyLarge)
                                PrimaryButton("Preview voice", { previewStudyVoice(model, context, hit.source, hit.form.language) })
                            }
                        }
                    }
                }
                if (shown.truncated) item {
                    Text("Showing ${shown.hits.size} matches from the first ${shown.scanned} lines.", color = Ri.c.textSecondary)
                    PrimaryButton("Search more lines", { maxLines += 500; maxResults += 100 })
                }
            }
        }
    }
}
