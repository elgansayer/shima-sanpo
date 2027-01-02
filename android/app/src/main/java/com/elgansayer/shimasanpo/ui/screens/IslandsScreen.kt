package com.elgansayer.shimasanpo.ui.screens

import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.words.WordIslands
import com.elgansayer.shimasanpo.core.progress.Progress
import com.elgansayer.shimasanpo.data.ContentStore
import com.elgansayer.shimasanpo.playback.PlayerView
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.ChipRow
import com.elgansayer.shimasanpo.ui.EmptyState
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.IslandPostcard
import com.elgansayer.shimasanpo.ui.LevelChoices
import com.elgansayer.shimasanpo.ui.LevelTag
import com.elgansayer.shimasanpo.ui.MenuItem
import com.elgansayer.shimasanpo.ui.Meter
import com.elgansayer.shimasanpo.ui.MiniPlayer
import com.elgansayer.shimasanpo.ui.OverflowMenu
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.ScreenHeader
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.beforeFirstListen
import com.elgansayer.shimasanpo.ui.islandOf
import com.elgansayer.shimasanpo.ui.islandProgress
import com.elgansayer.shimasanpo.ui.line
import com.elgansayer.shimasanpo.ui.lesson.EqualButtons
import com.elgansayer.shimasanpo.ui.linesOf
import com.elgansayer.shimasanpo.ui.retire
import com.elgansayer.shimasanpo.ui.showActionFirst
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.withSetting
import com.elgansayer.shimasanpo.ui.words.Jp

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
fun IslandsScreen(
    model: AppModel, list: LazyListState, openIsland: (String) -> Unit, openPlayer: () -> Unit, openBuilder: () -> Unit, openSearch: () -> Unit,
) {
    val ready by model.ready.collectAsStateWithLifecycle()
    val s by model.learner.collectAsStateWithLifecycle()
    val v by model.player.view.collectAsStateWithLifecycle()
    val content = ready?.content ?: return
    val t = Ri.c
    val native by model.native.collectAsStateWithLifecycle()
    val viewport = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val width = with(androidx.compose.ui.platform.LocalDensity.current) { viewport.width.toDp() }
    val grid = Ri.tuning.grid && width >= 350.dp && Ri.fontScale <= 1.3f && Ri.unitScale <= 1.15f
    val level = native.practice.level.uppercase().takeIf { it in STAGES }
    val filter = s.settingString("levelFilter").ifEmpty { "all" }
    var tab by rememberSaveable { mutableStateOf(if (filter == "all") level ?: s.courseLevel else filter) }
    val current = remember(content, v.islandId, s.walk.id, s.customIslands, s.customSentences, s.courseLevel) {
        val id = v.islandId ?: content.line(s, s.walk.id)?.islandId
        content.islandOf(s, id) ?: content.courseIslands.firstOrNull { it.level == s.courseLevel } ?: content.courseIslands.first()
    }
    val mine = remember(s.customIslands) { s.islands }
    val categories = remember(mine) { WordIslands.categories(mine) }
    var pickedCategory by rememberSaveable { mutableStateOf("") }
    val category = pickedCategory.takeIf { it in categories }
    val (active, skipped) = remember(tab, mine, category, content, s.retired, current.id) {
        val islands = if (tab == "mine") mine.filter { category == null || it.category == category }
        else content.courseIslands.filter { it.level == tab }
        islands.filter { it.id != current.id || it.id in s.retired }.partition { it.id !in s.retired }
    }
    var showSkipped by rememberSaveable(tab) { mutableStateOf(false) }
    val pickPack = rememberPackPicker(model)
    var exporting by rememberSaveable { mutableStateOf(false) }
    if (exporting) IslandExportDialog(model, null) { exporting = false }
    val pastCard by remember { derivedStateOf { list.firstVisibleItemIndex > 1 } }
    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
    val pairs = width >= 840.dp * maxOf(1f, Ri.fontScale)
    val max = if (pairs) 1080.dp else MAX
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), state = list,
            contentPadding = PaddingValues(horizontal = Space.gutter, vertical = Space.sm),
            verticalArrangement = Arrangement.spacedBy(Space.cardGap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "header") {
                ScreenHeader("Your islands", Modifier.widthIn(max = MAX)) {
                    DisplayButton(model)
                    OverflowMenu(
                        listOfNotNull(
                            if (v.ready && v.lineId != null && !v.playWhenReady) MenuItem("Open player", onClick = openPlayer) else null,
                            MenuItem("New island", onClick = openBuilder),
                            MenuItem("Import islands", onClick = pickPack),
                            MenuItem("Export my islands") { exporting = true },
                        ),
                    )
                }
            }
            item(key = "listening") {
                ContinueCard(model, content, s, v, current, openIsland, openPlayer)
            }
            item(key = "browse") {
                Column(Modifier.widthIn(max = MAX).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Heading(STAGES[tab] ?: "My islands", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        RiIconButton("Search all islands", Icons.Filled.Search, openSearch)
                    }
                    LevelChoices(
                        STAGES.keys.map { it to it } + ("mine" to "My islands"), tab,
                        { next ->
                            tab = next
                            if (next != "mine") model.update { it.withSetting("levelFilter", next) }
                        },
                    )
                    if (tab == "mine") {
                        if (categories.isNotEmpty()) {
                            Heading("Category", style = MaterialTheme.typography.titleSmall)
                            ChipRow(listOf("" to "All") + categories.map { it to it }, category.orEmpty(), { pickedCategory = it })
                        }
                        SecondaryButton("New island", openBuilder, Modifier.fillMaxWidth(), icon = Icons.Filled.Add)
                    }
                }
            }
            if (tab == "mine" && s.customIslands.isEmpty()) item {
                EmptyState(
                    Icons.Filled.Landscape, "No personal islands yet", modifier = Modifier.widthIn(max = MAX),
                    body = "Save a word from a sentence, import an island from the menu or make your own.",
                )
            }
            if (grid) {
                items(active.chunked(2), key = { "tiles-" + it.first().id }) { islands ->
                    Row(Modifier.widthIn(max = MAX).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.cardGap)) {
                        islands.forEach { island ->
                            RiCard(Modifier.weight(1f), onClick = { openIsland(island.id) }) {
                                Heading(island.name, style = MaterialTheme.typography.titleMedium)
                                val summary = stats(content, s, island.id)
                                Text("${summary.total} sentences", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                            }
                        }
                        if (islands.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            } else if (pairs) items(active.chunked(2), key = { "island-" + it.first().id }) { row ->
                Row(Modifier.widthIn(max = max).fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(Space.md)) {
                    for (island in row) IslandRow(content, s, island, Modifier.weight(1f).fillMaxHeight()) { openIsland(island.id) }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            } else {
                items(active, key = { "island-" + it.id }) { island ->
                    IslandRow(content, s, island, Modifier.widthIn(max = MAX)) { openIsland(island.id) }
                }
            }
            if (skipped.isNotEmpty()) {
                item {
                    Row(Modifier.widthIn(max = MAX).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Skipped islands · ${skipped.size}", Modifier.weight(1f), color = t.textSecondary)
                        QuietButton(if (showSkipped) "Hide" else "Show", { showSkipped = !showSkipped }, spoken = if (showSkipped) "Hide skipped islands" else "Show skipped islands")
                    }
                }
                if (showSkipped) items(skipped, key = { "skip-" + it.id }) { island ->
                    Row(Modifier.widthIn(max = MAX).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(island.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
                        QuietButton("Bring back", { model.update { it.retire(island.id, false) } }, spoken = "Bring back ${island.name}")
                    }
                }
            }
            item { Spacer(Modifier.height(Space.xl)) }
        }
        if (pastCard) MiniPlayer(model, openPlayer)
    }
}

private val MAX = 720.dp

@Composable
private fun ContinueCard(
    model: AppModel, content: ContentStore, s: UserState, v: PlayerView, island: Island, openIsland: (String) -> Unit, openPlayer: () -> Unit,
) {
    val t = Ri.c
    val hasRoute = v.ready && v.lineId != null
    val timer = timerSummary(v)
    var showTimer by rememberSaveable { mutableStateOf(false) }
    val first = v.beforeFirstListen(s)
    val readFirst = first && hasRoute && v.error != null
    // A returning learner can recognise the saved phrase. Keep it out of the first lesson,
    // hidden-English sessions and the moving playback state.
    val preview = if (hasRoute && !first && !v.playWhenReady && !v.done && v.error == null && Ri.display.englishShown) {
        content.line(s, v.lineId)?.english?.takeIf { it.isNotBlank() }
    } else null
    val summary = when {
        v.ready && !hasRoute -> "No lines in this playlist"
        v.done -> "End of playlist"
        v.pauseReason == "SLEEP_TIMER" -> "Walk complete"
        readFirst -> "Audio unavailable"
        v.error != null -> "Audio stopped"
        hasRoute -> "${island.level} · Line ${v.lineInIsland} of ${v.islandLineCount}"
        else -> "Open this island"
    }
    fun listen() {
        model.resumeAudio()
        openPlayer()
    }
    IslandPostcard(v.islandProgress, Modifier.widthIn(max = MAX), island.id) {
        Column(Modifier.padding(Space.card), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            val actionFirst = showActionFirst()
            if (!actionFirst) CurrentTitle(island, summary, preview, openIsland)
            if (readFirst) {
                EqualButtons {
                    PrimaryButton("Read island", { openIsland(island.id) })
                    SecondaryButton("Audio help", openPlayer)
                }
            } else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalAlignment = Alignment.CenterVertically) {
                val empty = v.ready && !hasRoute
                val open = v.playWhenReady || v.done || v.error != null
                PrimaryButton(
                    when {
                        empty -> "Open island"
                        open -> "Open player"
                        first -> "Start listening"
                        else -> "Resume audio"
                    },
                    {
                        when {
                            empty -> openIsland(island.id)
                            open -> openPlayer()
                            else -> listen()
                        }
                    }, Modifier.weight(1f),
                    icon = when {
                        Ri.fontScale > 1.5f -> null
                        empty -> Icons.Filled.Landscape
                        open -> Icons.Filled.Headphones
                        else -> Icons.Filled.PlayArrow
                    },
                    enabled = v.ready,
                )
                if (v.playWhenReady) {
                    RiIconButton("Pause", Icons.Filled.Pause, model.player::pause, outlined = true)
                } else if (!open && !empty) {
                    RiIconButton(
                        if (timer == null) "Start a timed walk" else "Change timer", Icons.Filled.Timer,
                        { showTimer = true }, enabled = hasRoute, outlined = true, state = timer, tint = t.violet.fg,
                    )
                }
            }
            if (actionFirst) CurrentTitle(island, summary, preview, openIsland)
            if (timer != null) Text(timer, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
        }
    }
    if (showTimer) WalkTimerSheet(model, v, onDismiss = { showTimer = false }, onStartWalk = ::listen)
}

@Composable
private fun CurrentTitle(island: Island, summary: String, preview: String?, openIsland: (String) -> Unit) {
    val t = Ri.c
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(Radius.md)
            .clickable(role = Role.Button, onClickLabel = "Open island") { openIsland(island.id) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Heading(island.name, style = MaterialTheme.typography.headlineSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                IslandNumber(island)
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
            }
            if (preview != null) Text(
                preview, style = Ri.english, color = t.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = t.textSecondary)
    }
}

@Composable
private fun IslandNumber(island: Island) {
    val number = island.number
    when {
        island.custom -> LevelTag("mine", island.category ?: "My island")
        number != null && number > 0 -> LevelTag(island.level, "Island $number")
        else -> LevelTag(island.level)
    }
}

@Composable
internal fun IslandRow(
    content: ContentStore, s: UserState, island: Island, modifier: Modifier = Modifier, showLevel: Boolean = false, onClick: () -> Unit,
) {
    val t = Ri.c
    val st = remember(island.id, s.progress, s.passes, s.customSentences) { stats(content, s, island.id) }
    val current = s.activeIslandId == island.id
    RiCard(modifier.semantics { if (current) stateDescription = "Current island" }, onClick = onClick, highlighted = current) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    IslandNumber(island)
                    val count = when {
                        st.heard > 0 || st.known > 0 -> "${st.heard} of ${st.total} heard · ${st.known} known"
                        st.total == 1 -> "1 line"
                        else -> "${st.total} lines"
                    }
                    Text(
                        if (showLevel || island.custom) "${island.level} · $count" else count,
                        style = MaterialTheme.typography.bodyMedium, color = t.textSecondary,
                    )
                }
                Heading(island.name, style = MaterialTheme.typography.titleMedium)
                if (island.kana.isNotBlank()) Jp(island.kana, color = t.reading)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = t.textSecondary)
        }
        if (st.heard > 0 && st.total > 0) {
            Spacer(Modifier.height(Space.sm))
            Meter(st.heard.toFloat() / st.total, color = t.level(if (island.custom) "mine" else island.level).fg)
        }
    }
}
