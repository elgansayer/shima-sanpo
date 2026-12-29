package com.elgansayer.shimasanpo.ui.screens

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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import com.elgansayer.shimasanpo.ui.theme.Radius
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
import com.elgansayer.shimasanpo.ui.Tag
import com.elgansayer.shimasanpo.ui.islandColor
import com.elgansayer.shimasanpo.ui.line
import com.elgansayer.shimasanpo.ui.linesOf
import com.elgansayer.shimasanpo.ui.retire
import com.elgansayer.shimasanpo.ui.theme.JA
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
fun IslandsScreen(model: AppModel, openIsland: (String) -> Unit, openPlayer: () -> Unit, openBuilder: () -> Unit) {
    val ready by model.ready.collectAsStateWithLifecycle()
    val s by model.learner.collectAsStateWithLifecycle()
    val content = ready?.content ?: return
    val t = Ri.c
    val filter = s.settingString("levelFilter").ifEmpty { "all" }
    var tab by rememberSaveable { mutableStateOf(if (filter == "all") s.courseLevel else filter) }
    var query by rememberSaveable { mutableStateOf("") }
    val term = query.trim()
    var lineHits by remember(content, term) { mutableStateOf<List<Sentence>?>(null) }
    LaunchedEffect(content, term) {
        lineHits = if (term.length >= 2) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            content.searchLines(term, 30)
        } else emptyList()
    }
    val sentences = lineHits.orEmpty()
    val retired = s.retired
    val islands: List<Island> = remember(tab, s.customIslands, content) {
        if (tab == "mine") s.islands else content.courseIslands.filter { it.level == tab }
    }
    val q = ContentStore.fold(query.trim())
    val shown = if (q.isEmpty()) islands else (content.courseIslands + s.islands).filter {
        ContentStore.fold(it.name + " " + it.kana + " " + it.description + " " + (it.topic ?: "") + " " + (it.grammar ?: "")).contains(q)
    }
    val (active, skipped) = shown.partition { it.id !in retired }
    var showSkipped by rememberSaveable { mutableStateOf(false) }
    val pickPack = rememberPackPicker(model)
    var exporting by rememberSaveable { mutableStateOf(false) }
    if (exporting) IslandExportDialog(model, null) { exporting = false }

    LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = Space.gutter, vertical = Space.lg),
        verticalArrangement = Arrangement.spacedBy(Space.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(Modifier.widthIn(max = MAX).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                ScreenHeader("Your islands") {
                    DisplayButton(model)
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
                )
                if (tab == "mine") {
                    SecondaryButton("New island", openBuilder, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
                    EqualButtons {
                        SecondaryButton("Import islands", pickPack, icon = Icons.Filled.Upload)
                        SecondaryButton("Export islands", { exporting = true }, icon = Icons.Filled.Download, enabled = s.customSentences.isNotEmpty())
                    }
                }
            }
        }
        if (sentences.isNotEmpty()) {
            item { Heading("Sentences", Modifier.widthIn(max = MAX).fillMaxWidth().padding(top = Space.sm), style = MaterialTheme.typography.titleMedium) }
            items(sentences.take(12), key = { "line-" + it.id }) { l ->
                RiCard(Modifier.widthIn(max = MAX), onClick = { openIsland(l.islandId) }) {
                    LineText(model, s, l.asShown(), style = Ri.jp.inline, tappable = false, romaji = false)
                    Text(l.english, style = Ri.english, color = t.textSecondary)
                }
            }
            if (shown.isNotEmpty()) item { Heading("Islands", Modifier.widthIn(max = MAX).fillMaxWidth().padding(top = Space.sm), style = MaterialTheme.typography.titleMedium) }
        }
        if (shown.isEmpty() && sentences.isEmpty() && (term.length < 2 || lineHits != null)) item {
            if (tab == "mine" && q.isEmpty()) EmptyState(
                Icons.Filled.Landscape, "No personal islands yet", modifier = Modifier.widthIn(max = MAX),
                body = "Create one with phrases you wish you’d had, import one, or tap a word in any line and save it to your Words island.",
            )
            else EmptyState(Icons.Filled.SearchOff, "No islands match that search", modifier = Modifier.widthIn(max = MAX), body = "Try part of a word, the English meaning or another level.")
        }
        items(active, key = { it.id }) { island ->
            IslandRow(content, s, island, Modifier.widthIn(max = MAX)) { openIsland(island.id) }
        }
        if (skipped.isNotEmpty()) {
            item {
                Row(Modifier.widthIn(max = MAX).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Skipped islands · ${skipped.size}", Modifier.weight(1f), color = t.textSecondary)
                    QuietButton(if (showSkipped) "Hide" else "Show", { showSkipped = !showSkipped })
                }
            }
            if (showSkipped) items(skipped, key = { "skip-" + it.id }) { island ->
                Row(Modifier.widthIn(max = MAX).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(island.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
                    QuietButton("Bring back", { model.update { it.retire(island.id, false) } })
                }
            }
        }
        item { Spacer(Modifier.height(Space.xl)) }
    }
}

private val MAX = 720.dp

@Composable
private fun ContinueCard(model: AppModel, content: ContentStore, s: UserState, openIsland: (String) -> Unit, openPlayer: () -> Unit) {
    val t = Ri.c
    val bookmark = content.line(s, s.walk.id)
    val savedIsland = bookmark?.let { content.island(it.islandId) ?: s.islands.firstOrNull { i -> i.id == it.islandId } }
    val island = savedIsland ?: content.courseIslands.firstOrNull { it.level == s.courseLevel } ?: content.courseIslands.first()
    val resuming = savedIsland != null
    RiCard(highlighted = true) {
        WalkPostcard(island)
        Spacer(Modifier.height(Space.md))
        Heading(island.name, style = MaterialTheme.typography.headlineSmall)
        val detail = if (bookmark != null && resuming) {
            val lineNumber = content.linesOf(s, island.id).indexOfFirst { it.id == bookmark.id } + 1
            if (s.walk.done) "End of playlist" else "${island.level} · Line $lineNumber · ${bookmark.english}"
        } else {
            "${island.level} · Listen, say it, then hear it again."
        }
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
        Spacer(Modifier.height(Space.md))
        PrimaryButton(
            when {
                !resuming -> "Start listening"
                s.walk.done -> "Open player"
                else -> "Resume audio"
            },
            {
                if (!resuming) model.playFrom(content.builtinLines(island.id).first().id)
                else if (!s.walk.done) model.player.start(null, null, true)
                openPlayer()
            },
            Modifier.fillMaxWidth(),
            icon = Icons.Filled.PlayArrow,
        )
        if (resuming) QuietButton("Open island", { openIsland(island.id) }, Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun WalkPostcard(island: Island) {
    val arrival = remember { Animatable(0f) }
    LaunchedEffect(Unit) { arrival.animateTo(1f, tween(850)) }
    Box(
        Modifier.fillMaxWidth().height(112.dp).clip(Radius.md).background(
            Brush.verticalGradient(listOf(Color(0xFFFFEAAA), Color(0xFFFFF7D8), Color(0xFF99DED9))),
        ),
        contentAlignment = Alignment.Center,
    ) {
        IslandArtwork(islandColor(island.color, island.level), island.level, Modifier.size(width = 192.dp, height = 112.dp))
        // The ferry arrives once. Compose follows the system animator duration scale.
        Canvas(Modifier.matchParentSize().semantics {}) {
            val x = size.width * (0.12f + arrival.value * 0.13f)
            val y = size.height * 0.81f
            val u = 1.dp.toPx()
            drawLine(Color.White.copy(alpha = 0.85f), Offset(x - 21 * u, y + 5 * u), Offset(x - 5 * u, y + 5 * u), 2 * u)
            drawOval(Color(0xFFCC594B), Offset(x - 9 * u, y), Size(21 * u, 7 * u))
            drawPath(Path().apply {
                moveTo(x, y - 15 * u)
                lineTo(x + 9 * u, y - 2 * u)
                lineTo(x, y - 2 * u)
                close()
            }, Color(0xFFFFFAED))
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
                    LevelTag(if (island.custom) "mine" else island.level, if (island.custom) "${island.level} · your island" else island.level)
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

