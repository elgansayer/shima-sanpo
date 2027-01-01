package com.elgansayer.shimasanpo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.data.ContentStore
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.EmptyState
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.islandOf
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.asShown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class Matches(val islands: List<Island>, val lines: List<Sentence>, val preferIslands: Boolean)

@Composable
internal fun IslandSearchScreen(
    model: AppModel,
    onBack: () -> Unit,
    open: (String, String?) -> Unit,
    initialQuery: String = "",
    occurrenceStudyLanguage: String = "",
    occurrenceTerms: List<String> = emptyList(),
) {
    val ready by model.ready.collectAsStateWithLifecycle()
    val content = ready?.content ?: return
    val s by model.learner.collectAsStateWithLifecycle()
    if (occurrenceStudyLanguage.isNotBlank() && occurrenceTerms.isNotEmpty()) {
        IslandOccurrenceSearchScreen(model, occurrenceStudyLanguage, occurrenceTerms, onBack, open)
        return
    }
    val t = Ri.c
    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    val term = remember(query) { ContentStore.fold(query) }
    var islandTab by rememberSaveable(term) { mutableStateOf<Boolean?>(null) }
    var matches by remember(content, term, s.customIslands, s.customSentences) { mutableStateOf<Matches?>(null) }
    LaunchedEffect(content, term, s.customIslands, s.customSentences) {
        if (term.isBlank()) return@LaunchedEffect
        delay(150)
        matches = withContext(Dispatchers.Default) {
            val islands = (s.islands + content.allIslands).filter { island ->
                with(island) {
                    listOfNotNull(name, kana, description, topic, grammar, level).any { term in ContentStore.fold(it) }
                }
            }
            val lines = content.searchLines(term, limit = Int.MAX_VALUE, personal = s.sentences)
            val titleMatch = islands.any { island ->
                with(island) { listOfNotNull(name, kana, level).any { ContentStore.fold(it).startsWith(term) } }
            }
            Matches(islands, lines, preferIslands = titleMatch || lines.isEmpty())
        }
    }
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    Column(Modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(end = Space.gutter, top = Space.xs, bottom = Space.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RiIconButton("Back", Icons.AutoMirrored.Filled.ArrowBack, onBack)
            OutlinedTextField(
                query, { query = it }, Modifier.weight(1f).focusRequester(focus),
                singleLine = true, label = { Text("Search") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { manager.clearFocus() }),
                trailingIcon = if (query.isEmpty()) null else {
                    { RiIconButton("Clear search", Icons.Filled.Close, { query = ""; focus.requestFocus() }) }
                },
            )
        }
        // Back from a result restores the position in each tab. A one-row loading placeholder
        // in the list would clamp the saved index to zero before the search can finish.
        val islands = rememberSaveable(term, saver = LazyListState.Saver) { LazyListState() }
        val sentences = rememberSaveable(term, saver = LazyListState.Saver) { LazyListState() }
        val results = matches
        val showIslands = results != null && results.islands.isNotEmpty() &&
            (results.lines.isEmpty() || (islandTab ?: results.preferIslands))
        if (results == null && term.isNotBlank()) {
            Text("Searching…", Modifier.padding(Space.gutter), color = t.textSecondary)
        } else {
            LazyColumn(
                Modifier.widthIn(max = 720.dp).fillMaxWidth(),
                state = if (showIslands) islands else sentences,
                contentPadding = PaddingValues(horizontal = Space.gutter, vertical = Space.md),
                verticalArrangement = Arrangement.spacedBy(Space.md),
            ) {
                when {
                    results == null -> item {
                        Heading("Search all islands")
                        Text("Try Japanese, English or romaji. Your own phrases are included.", color = t.textSecondary)
                    }
                    results.lines.isEmpty() && results.islands.isEmpty() -> item {
                        EmptyState(Icons.Filled.SearchOff, "No matches", body = "Try a shorter phrase or a different spelling.")
                    }
                    else -> {
                        if (results.islands.isNotEmpty() && results.lines.isNotEmpty()) item {
                            Choices(listOf(true to "Islands", false to "Sentences"), showIslands, {
                                islandTab = it
                                manager.clearFocus()
                            }, group = "Search results")
                        } else item { Heading(if (showIslands) "Islands" else "Sentences") }
                        if (showIslands) {
                            items(results.islands, key = { "island-" + it.id }) { island ->
                                IslandRow(content, s, island, showLevel = true) { open(island.id, null) }
                            }
                        } else {
                            items(results.lines, key = { "line-" + it.id }) { line ->
                                RiCard(onClick = { open(line.islandId, line.id) }) {
                                    content.islandOf(s, line.islandId)?.let {
                                        Text(it.name, style = MaterialTheme.typography.labelMedium, color = t.primary)
                                    }
                                    LineText(model, s, line.asShown(), style = Ri.jp.inline, tappable = false, romaji = false)
                                    // The result opens a line with its own Show English button.
                                    if (Ri.display.englishShown) Text(line.english, style = Ri.english, color = t.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
