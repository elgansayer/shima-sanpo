package com.elgansayer.shimasanpo.ui.screens

import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import com.elgansayer.shimasanpo.ui.RiIconButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.elgansayer.shimasanpo.core.words.WordIslands
import com.elgansayer.shimasanpo.ui.ChipRow
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import com.elgansayer.shimasanpo.ui.lesson.EqualButtons
import com.elgansayer.shimasanpo.ui.words.asShown
import com.elgansayer.shimasanpo.ui.words.Jp
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.MenuItem
import com.elgansayer.shimasanpo.ui.OverflowMenu
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.progress.Progress
import com.elgansayer.shimasanpo.data.ContentStore
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.EmptyState
import com.elgansayer.shimasanpo.ui.LevelTag
import com.elgansayer.shimasanpo.ui.ScreenHeader
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.IslandArtwork
import com.elgansayer.shimasanpo.ui.Meter
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.islandColor
import com.elgansayer.shimasanpo.ui.line
import com.elgansayer.shimasanpo.ui.linesOf
import com.elgansayer.shimasanpo.ui.retire
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.withSetting
import com.elgansayer.shimasanpo.ui.theme.Space

private val STAGES = mapOf("N5" to "First conversations", "N4" to "Everyday plans", "N3" to "Connected stories", "N2" to "Opinions & inference")

data class IslandStats(val heard: Int, val known: Int, val total: Int)

fun stats(content: ContentStore, s: UserState, islandId: String): IslandStats {
    val lines = content.linesOf(s, islandId)
    var heard = 0; var known = 0
    for (l in lines) {
        val r = s.progress.records[l.id]
        if ((s.passes[l.id] ?: 0) > 0 || (r?.listens ?: 0) > 0) heard++
        if (r != null && Progress.status(r).known) known++
    }
    return IslandStats(heard, known, lines.size)
}

@Composable
fun IslandsScreen(model: AppModel, openIsland: (String) -> Unit, openLine: (Sentence) -> Unit, openPlayer: () -> Unit, openBuilder: () -> Unit) {
    val ready by model.ready.collectAsStateWithLifecycle()
    val s by model.learner.collectAsStateWithLifecycle()
    val content = ready?.content ?: return
    val t = Ri.c
    val filter = s.settingString("levelFilter").ifEmpty { "all" }
    var tab by rememberSaveable { mutableStateOf(if (filter == "all") s.courseLevel else filter) }
    var query by rememberSaveable { mutableStateOf("") }
    /** What was searched for and what it found; until they match [query], the search is still running. */
    var found by remember { mutableStateOf("" to emptyList<Sentence>()) }
    var showing by rememberSaveable(query) { mutableIntStateOf(HITS) }
    val asked = query.trim().takeIf { it.length >= 2 }.orEmpty()
    LaunchedEffect(asked) {
        found = asked to if (asked.isEmpty()) emptyList() else withContext(Dispatchers.Default) { content.searchLines(asked) }
    }
    val searching = found.first != asked
    val lineHits = if (searching) emptyList() else found.second
    val focusManager = LocalFocusManager.current
    val retired = s.retired
    val mine = remember(s.customIslands) { s.islands }
    val categories = remember(mine) { WordIslands.categories(mine) }
    var picked by rememberSaveable { mutableStateOf("") }
    val category = picked.takeIf { it in categories }
    val islands: List<Island> = remember(tab, mine, category, content) {
        if (tab == "mine") mine.filter { category == null || it.category == category } else content.courseIslands.filter { it.level == tab }
    }
    val q = ContentStore.fold(query.trim())
    val every = remember(content, mine) {
        lazy(LazyThreadSafetyMode.NONE) { (content.courseIslands + mine).map { it to ContentStore.fold(it.name + " " + it.kana + " " + it.description + " " + (it.topic ?: "") + " " + (it.grammar ?: "")) } }
    }
    val shown = if (q.isEmpty()) islands else remember(q, every) { every.value.filter { q in it.second }.map { it.first } }
    val (active, skipped) = shown.partition { it.id !in retired }
    var showSkipped by rememberSaveable { mutableStateOf(false) }
    val pickPack = rememberPackPicker(model)
    var exporting by rememberSaveable { mutableStateOf(false) }
    if (exporting) IslandExportDialog(model, null) { exporting = false }

    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val pairs = width >= 840.dp * maxOf(1f, Ri.fontScale)
    val max = if (pairs) 1080.dp else 720.dp
    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Space.gutter, vertical = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(Modifier.widthIn(max = max).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                ScreenHeader("Your islands") {
                    OverflowMenu(
                        listOf(
                            MenuItem("New island", onClick = openBuilder),
                            MenuItem("Import islands", onClick = pickPack),
                            MenuItem("Export my islands") { exporting = true },
                        ),
                    )
                }
                ContinueCard(model, content, s, openIsland, openPlayer)
                Choices(
                    listOf("N5", "N4", "N3", "N2").map { it to it } + ("mine" to "My islands"),
                    tab,
                    { v -> tab = v; if (v != "mine") model.update { it.withSetting("levelFilter", v) } },
                )
                if (tab != "mine") Text(STAGES[tab] ?: "", color = t.textSecondary, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth(),
                    label = { Text("Find an island or a sentence", maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    trailingIcon = if (query.isEmpty()) null else ({ RiIconButton("Clear the search", Icons.Filled.Close, { query = "" }) }),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                )
                if (tab == "mine") {
                    if (categories.isNotEmpty() && q.isEmpty()) {
                        Text("Category", style = MaterialTheme.typography.titleSmall, color = t.textPrimary)
                        ChipRow(listOf("" to "All") + categories.map { it to it }, category.orEmpty(), { picked = it })
                    }
                    SecondaryButton("New island", openBuilder, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
                    EqualButtons {
                        SecondaryButton("Import islands", pickPack, icon = Icons.Filled.Upload)
                        SecondaryButton("Export islands", { exporting = true }, icon = Icons.Filled.Download, enabled = s.customSentences.isNotEmpty())
                    }
                }
            }
        }
        if (searching) item {
            Text("Searching the sentences…", Modifier.widthIn(max = max).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, color = t.textSecondary, style = MaterialTheme.typography.bodyLarge)
        }
        if (lineHits.isNotEmpty()) {
            val first = minOf(showing, lineHits.size)
            item { Heading(if (first < lineHits.size) "Sentences · $first of ${lineHits.size}" else "Sentences · $first", Modifier.widthIn(max = max).fillMaxWidth().padding(top = Space.sm), style = MaterialTheme.typography.titleMedium) }
            items(lineHits.take(first), key = { "line-" + it.id }) { l ->
                RiCard(Modifier.widthIn(max = max), onClick = { focusManager.clearFocus(); openLine(l) }) {
                    LineText(model, s, l.asShown(), style = Ri.jp.inline, tappable = false, romaji = false)
                    Text(l.english, style = Ri.english, color = t.textSecondary)
                    content.island(l.islandId)?.let { Text("${it.level} · ${it.name}", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary) }
                }
            }
            if (first < lineHits.size) item {
                SecondaryButton("Show more sentences", { showing += HITS }, Modifier.widthIn(max = max).fillMaxWidth())
            }
            item { Heading("Islands", Modifier.widthIn(max = max).fillMaxWidth().padding(top = Space.sm), style = MaterialTheme.typography.titleMedium) }
        }
        if (active.isEmpty() && skipped.isEmpty() && !searching) item {
            if (tab == "mine" && q.isEmpty()) EmptyState(
                Icons.Filled.Landscape, "No personal islands yet", modifier = Modifier.widthIn(max = max),
                body = "Create one with phrases you wish you’d had, import one, or tap a word in any line and save it to your Words island.",
            )
            else if (lineHits.isNotEmpty()) Text("No island has it in its name or topic.", Modifier.widthIn(max = max).fillMaxWidth(), color = t.textSecondary, style = MaterialTheme.typography.bodyLarge)
            else EmptyState(Icons.Filled.SearchOff, "Nothing matches that search", modifier = Modifier.widthIn(max = max), body = "Try part of a word, the English meaning or another level.")
        }
        // Two next to each other where a tablet or a phone on its side has the room for it.
        if (pairs) items(active.chunked(2), key = { it.first().id }) { row ->
            Row(Modifier.widthIn(max = max).fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                for (island in row) IslandRow(content, s, island, Modifier.weight(1f).fillMaxHeight()) { openIsland(island.id) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        else items(active, key = { it.id }) { island ->
            IslandRow(content, s, island, Modifier.widthIn(max = max)) { openIsland(island.id) }
        }
        if (skipped.isNotEmpty()) {
            item {
                Row(Modifier.widthIn(max = max).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Skipped islands · ${skipped.size}", Modifier.weight(1f), color = t.textSecondary)
                    QuietButton(if (showSkipped) "Hide" else "Show", { showSkipped = !showSkipped }, expanded = showSkipped, spoken = "Skipped islands")
                }
            }
            if (showSkipped) items(skipped, key = { "skip-" + it.id }) { island ->
                Row(Modifier.widthIn(max = max).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(island.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
                    QuietButton("Bring back", { model.update { it.retire(island.id, false) } }, spoken = "Bring back ${island.name}")
                }
            }
        }
        item { Spacer(Modifier.height(Space.xl)) }
    }
}

/** Sentences shown at first, and added by each "Show more". */
private const val HITS = 12

@Composable
private fun ContinueCard(model: AppModel, content: ContentStore, s: UserState, openIsland: (String) -> Unit, openPlayer: () -> Unit) {
    val t = Ri.c
    val bookmark = content.line(s, s.walk.id)
    val island = bookmark?.let { content.island(it.islandId) ?: s.islands.firstOrNull { i -> i.id == it.islandId } }
    RiCard(highlighted = bookmark != null) {
        if (bookmark == null || island == null) {
            Text("Start listening", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
            Text("Guided bilingual practice plays each line in Japanese, gives you the meaning, waits for your answer, then plays the Japanese again.", color = t.textSecondary, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(Space.md))
            val first = content.courseIslands.firstOrNull { it.level == s.courseLevel } ?: content.courseIslands.first()
            PrimaryButton("Start ${first.level} · ${first.name}", { model.playFrom(content.builtinLines(first.id).first().id); openPlayer() }, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IslandArtwork(islandColor(island.color, island.level), island.level, Modifier.size(72.dp))
                Spacer(Modifier.width(Space.md))
                Column(Modifier.weight(1f)) {
                    Text(if (s.walk.done) "End of playlist" else "Continue", style = MaterialTheme.typography.labelLarge, color = t.primary)
                    Text(island.name, style = MaterialTheme.typography.titleMedium, color = t.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val n = content.linesOf(s, island.id).indexOfFirst { it.id == bookmark.id } + 1
                    Text("${island.level} · Line $n · ${bookmark.english}", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(Space.md))
            val resume = if (s.walk.done) "Open player" else "Resume audio"
            val onResume = {
                if (!s.walk.done) model.player.start(null, null, true)
                openPlayer()
            }
            PrimaryButton(resume, onResume, Modifier.fillMaxWidth(), icon = Icons.Filled.PlayArrow)
            Spacer(Modifier.height(Space.sm))
            SecondaryButton("Open island", { openIsland(island.id) }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun IslandRow(content: ContentStore, s: UserState, island: Island, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val t = Ri.c
    val st = remember(island.id, s.progress, s.passes) { stats(content, s, island.id) }
    val current = s.activeIslandId == island.id
    RiCard(modifier.semantics { if (current) stateDescription = "Current island" }, onClick = onClick, highlighted = current) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IslandArtwork(islandColor(island.color, island.level), island.level, Modifier.size(width = 96.dp, height = 64.dp))
            Spacer(Modifier.width(Space.md))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    LevelTag(if (island.custom) "mine" else island.level, if (island.custom) "${island.category ?: island.level} · your island" else island.level)
                    island.number?.takeIf { it > 0 }?.let { Text("Island $it", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary) }
                }
                Text(island.name, style = MaterialTheme.typography.titleMedium, color = t.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Jp(island.kana, color = t.reading)
                Text("${st.heard} / ${st.total} heard · ${st.known} known", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                Spacer(Modifier.height(Space.sm))
                Meter(if (st.total == 0) 0f else st.heard.toFloat() / st.total, color = t.level(if (island.custom) "mine" else island.level).fg, label = "${st.heard} of ${st.total} lines heard")
            }
        }
    }
}

