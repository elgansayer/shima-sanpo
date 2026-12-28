package com.elgansayer.shimasanpo.ui.screens

import androidx.compose.ui.semantics.heading
import com.elgansayer.shimasanpo.ui.words.LineShown
import com.elgansayer.shimasanpo.ui.lesson.PracticePanel
import com.elgansayer.shimasanpo.ui.lesson.NoLines
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.elgansayer.shimasanpo.core.words.WordIslands
import com.elgansayer.shimasanpo.ui.words.tagged
import com.elgansayer.shimasanpo.ui.words.asShown
import com.elgansayer.shimasanpo.ui.words.EnglishText
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.RiIconButton
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.ai.AiIslands
import com.elgansayer.shimasanpo.core.ai.AiReport
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.lesson.LessonRules
import com.elgansayer.shimasanpo.core.progress.Progress
import com.elgansayer.shimasanpo.core.session.Study
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.offline.OfflineDownloads
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.EmptyNote
import com.elgansayer.shimasanpo.ui.IslandArtwork
import com.elgansayer.shimasanpo.ui.LevelTag
import com.elgansayer.shimasanpo.ui.PreviewPlayer
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.isFavourite
import com.elgansayer.shimasanpo.ui.isParked
import com.elgansayer.shimasanpo.ui.islandColor
import com.elgansayer.shimasanpo.ui.islandOf
import com.elgansayer.shimasanpo.ui.lesson.EqualButtons
import com.elgansayer.shimasanpo.ui.lesson.PatternsTab
import com.elgansayer.shimasanpo.ui.lesson.RecallTab
import com.elgansayer.shimasanpo.ui.lesson.StudyTab
import com.elgansayer.shimasanpo.ui.lesson.rememberLessonRunner
import com.elgansayer.shimasanpo.ui.lesson.rememberPatternsUi
import com.elgansayer.shimasanpo.ui.lesson.rememberStudyUi
import com.elgansayer.shimasanpo.ui.linesOf
import com.elgansayer.shimasanpo.ui.retire
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.toggleFavourite
import com.elgansayer.shimasanpo.ui.ai.ReportAiDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import com.elgansayer.shimasanpo.ui.ScreenHeader
import com.elgansayer.shimasanpo.ui.OverflowMenu
import com.elgansayer.shimasanpo.ui.MenuItem
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.ConfirmDialog

fun UserState.kanaOnly(): Boolean = (course["kanji"] as? JsonPrimitive)?.booleanOrNull != true

@Composable
fun IslandScreen(
    model: AppModel, islandId: String, onBack: () -> Unit, openPlayer: () -> Unit, openVoices: () -> Unit,
    /**
     * Optional start point (web actions that open the island page): "study", "study:<lineId>"
     * (`jump`), "patterns", "two-story" or "short-listening-check".
     */
    entry: String? = null,
    /** Focus mode changed (app.js:604): the app shell can hide its own navigation bar. */
    onFocusChange: (Boolean) -> Unit = {},
) {
    val ready by model.ready.collectAsStateWithLifecycle()
    val s by model.learner.collectAsStateWithLifecycle()
    val content = ready?.content ?: return
    val island = content.islandOf(s, islandId)
    val t = Ri.c
    if (island == null) { EmptyNote("This island is no longer available."); return }
    val lines = remember(islandId, s.customSentences) { content.linesOf(s, islandId) }
    // Study, Recall and Practice need tokens, blanks and notes, which the light catalogue omits.
    val full by produceState<List<Sentence>?>(null, islandId, s.customSentences) {
        value = withContext(Dispatchers.IO) {
            val built = runCatching { content.fullLines(islandId) }.getOrDefault(emptyList()).ifEmpty { content.builtinLines(islandId) }
            built + s.sentences.filter { it.islandId == islandId }
        }
    }
    val deck = full ?: lines
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var focus by rememberSaveable { mutableStateOf(false) }
    /** Bumped when the deck settings or a line's difficulty change: Recall and Practice restart (app.js:706, 828). */
    var deckGen by rememberSaveable { mutableIntStateOf(0) }
    var practiceStart by rememberSaveable { mutableStateOf<String?>(null) }
    val study = rememberStudyUi()
    val patterns = rememberPatternsUi()
    val runner = rememberLessonRunner(model)
    val tabs = rememberSaveableStateHolder()
    val context = LocalContext.current
    var deleting by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var exporting by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }

    fun selectTab(i: Int) {
        if (i == tab) return
        runner.stop()
        tab = i
        WEB_TABS[i]?.let { w -> if (model.learner.value.tab != w) model.update { it.copy(tab = w) } }
    }

    fun jumpTo(id: String) {
        runner.stop()
        val j = LessonRules.jump(model.learner.value, deck, id, fromStudyTab = tab == STUDY, stage = study.stage(model.learner.value), day = model.today())
        model.update { LessonRules.jump(it, deck, id, tab == STUDY, study.stage(it), model.today()).state }
        study.chosen = j.stage; study.index = j.index; study.word = -1; study.peek = false
        selectTab(STUDY)
    }

    // app.js:72 `setIsland`: this island becomes the active one; a level filter it cannot match is cleared.
    LaunchedEffect(islandId) {
        val cur = model.learner.value
        val next = LessonRules.levelFilterOnOpen(cur, lines).let { if (it.activeIslandId != islandId) it.copy(activeIslandId = islandId) else it }
        if (next != cur) model.update { st -> LessonRules.levelFilterOnOpen(st, lines).copy(activeIslandId = islandId) }
    }
    var entryDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(entry, deck) {
        if (entryDone || entry == null) return@LaunchedEffect
        if (entry.startsWith("study:") && deck.none { it.id == entry.removePrefix("study:") }) return@LaunchedEffect
        entryDone = true
        when {
            entry == "study" -> selectTab(STUDY)
            entry.startsWith("study:") -> jumpTo(entry.removePrefix("study:"))
            entry == "patterns" -> selectTab(PATTERNS)
            entry == "recall" -> selectTab(RECALL)
            entry == "practice" -> selectTab(PRACTICE)
            entry == "two-story" -> { patterns.twoStory(); selectTab(PATTERNS) }
            entry == "short-listening-check" -> {
                // app.js:709: a two-question listening round. The learner's own round size stays as it is.
                practiceStart = Study.Mode.LISTENING.web; deckGen++
                selectTab(PRACTICE)
            }
        }
    }
    // Listen and Patterns open where they were left, also after the app was closed. A line that is no longer
    // in the learner's set, and an entry that names its own place, start as before.
    var placed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(full != null) {
        if (full == null || placed) return@LaunchedEffect
        val prefs = model.graph.prefs
        if (entry == null || entry == "study") {
            val left = prefs.place("listen:$islandId")
            val at = LessonRules.currentDeck(model.learner.value, deck, study.stage(model.learner.value), model.today()).indexOfFirst { it.id == left }
            if (at > 0 && study.index == 0) study.index = at
        }
        if (entry == null || entry == "patterns") prefs.place("patterns")?.let(patterns::goTo)
        placed = true
    }
    if (placed && tab == STUDY) {
        val here = LessonRules.currentDeck(s, deck, study.stage(s), model.today()).let { it.getOrNull(LessonRules.clamp(study.index, it.size)) }?.id
        LaunchedEffect(here) { if (here != null) model.graph.prefs.savePlace("listen:$islandId", here) }
    }
    if (placed && tab == PATTERNS) {
        val here = patterns.place()
        LaunchedEffect(here) { model.graph.prefs.savePlace("patterns", here) }
    }
    // app.js:865: Escape (Back) leaves focus mode first.
    BackHandler(enabled = focus) { focus = false }
    val focusChanged by rememberUpdatedState(onFocusChange)
    LaunchedEffect(focus) { focusChanged(focus) }
    DisposableEffect(Unit) { onDispose { focusChanged(false) } }

    Column {
        if (focus) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(TABS[tab], Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.labelLarge, color = t.textSecondary)
                SecondaryButton("Exit focus", { focus = false }, icon = Icons.Filled.CenterFocusStrong)
            }
        } else {
            val skipped = island.id in s.retired
            ScreenHeader(island.name, onBack = onBack) {
                OverflowMenu(
                    listOfNotNull(
                        // app.js:604 `focus`: hide the page chrome and keep the practice.
                        MenuItem("Focus mode") { focus = true },
                        if (island.custom) MenuItem("Name, colour and category") { editing = true } else null,
                        MenuItem("Export or share island") {
                            if (lines.isEmpty()) model.toast("This island has no lines to export yet.") else exporting = true
                        },
                        MenuItem("Download island audio") {
                            model.graph.offline.start(context, listOf(OfflineDownloads.ISLAND + island.id), island.name)
                            model.toast("Downloading this island's audio. The notification shows progress.")
                        },
                        MenuItem(if (skipped) "Bring back this island" else "I know this island · skip it") {
                            model.update { it.retire(island.id, !skipped) }; deckGen++
                            model.toast(if (skipped) "Island brought back." else "Island skipped. You can bring it back from Islands.")
                        },
                        if (island.custom) MenuItem("Report AI content") { reporting = true } else null,
                        if (island.custom) MenuItem("Delete this personal island", destructive = true) { deleting = true } else null,
                    ),
                    label = "Island options",
                )
            }
            PrimaryScrollableTabRow(selectedTabIndex = tab, containerColor = t.bg, edgePadding = 12.dp) {
                TABS.forEachIndexed { i, label -> Tab(tab == i, { selectTab(i) }, text = { Text(label) }) }
            }
        }
        val deckKey = listOf(deckGen, LessonRules.deckFocus(s), LessonRules.levelFilter(s), LessonRules.sessionSize(s))
        val day = model.today()
        // A round of Recall or Practice, and the place in a list, are still there after a look at another tab.
        tabs.SaveableStateProvider(tab) {
            when (tab) {
                LINES -> LinesTab(model, s, island, lines, openPlayer, onStudy = ::jumpTo, onParkChange = { study.index = 0; deckGen++ })
                STUDY -> StudyTab(model, s, island, deck, study, runner, focus, onDeckChange = { deckGen++ })
                // Their questions need the words of each line, which arrive a moment after the lines.
                RECALL -> if (full != null) key(deckKey) { RecallTab(model, s, deck, LessonRules.studyDeck(s, deck, day)) }
                // Scrolls like Recall. Review shows the same panel on a page that scrolls already, so the panel itself does not.
                PRACTICE -> if (full != null) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    val open = LessonRules.studyDeck(s, deck, day)
                    key(deckKey) {
                        // A round that is under way goes on when its own answers empty the list, as in "Due for review".
                        var begun by rememberSaveable { mutableStateOf(open.isNotEmpty()) }
                        LaunchedEffect(open.isNotEmpty()) { if (open.isNotEmpty()) begun = true }
                        if (!begun && open.isEmpty()) NoLines(model, s, deck) { deckGen++ }
                        else PracticePanel(
                            model, s, open, lines + content.courseIslands.filter { it.level == island.level }.take(8).flatMap { content.builtinLines(it.id) }, source = deck,
                            initialMode = Study.Mode.entries.firstOrNull { it.web == practiceStart }, firstRound = if (practiceStart != null) 2 else null,
                        )
                    }
                }
                else -> PatternsTab(model, s, patterns, runner, focus)
            }
        }
    }
    if (exporting) IslandExportDialog(model, island.id) { exporting = false }
    if (editing) IslandEditDialog(model, island) { editing = false }
    if (deleting) {
        ConfirmDialog(
            "Delete ${island.name}?", "Its lines and their progress are removed from this phone. Export the island first to keep a copy.",
            "Delete island", onConfirm = {
                model.update { st -> AiIslands.removeIsland(st, island.id) }
                onBack()
            }, onDismiss = { deleting = false },
        )
    }
    if (reporting) {
        ReportAiDialog(
            model, AiReport.Feature.ISLAND, AiIslands.reportText(s, island.id) ?: island.name, removes = true,
            onDismiss = { reporting = false },
        ) {
            reporting = false
            model.update { st -> AiIslands.removeIsland(st, island.id) }
            onBack()
        }
    }
}

private const val LINES = 0
private const val STUDY = 1
private const val RECALL = 2
private const val PRACTICE = 3
private const val PATTERNS = 4
private val TABS = listOf("Lines", "Listen", "Recall", "Practice", "Patterns")
/** The web's `S.tab` for each tab (saved so the website opens the same place); Lines has none. */
private val WEB_TABS = listOf(null, "shadow", "recall", "practice", "patterns")

@Composable
private fun LinesTab(
    model: AppModel, s: UserState, island: Island, lines: List<Sentence>, openPlayer: () -> Unit,
    onStudy: (String) -> Unit, onParkChange: () -> Unit,
) {
    val t = Ri.c
    val playing by model.preview.playing.collectAsStateWithLifecycle()
    var removing by remember { mutableStateOf<Sentence?>(null) }
    LazyColumn(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            // The one-line header can shorten a long name, so the island's full name opens its page.
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                Text(island.name, style = MaterialTheme.typography.headlineSmall, color = t.textPrimary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IslandArtwork(islandColor(island.color, island.level), island.level, Modifier.size(width = 120.dp, height = 80.dp))
                    Column(Modifier.weight(1f).padding(start = Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        LevelTag(if (island.custom) "mine" else island.level, if (island.custom) "Personal island" else island.level)
                        LineText(model, s, LineShown(island.kana, island.kana, island.name), style = Ri.jp.inline, color = t.reading)
                        Text("${lines.size} ${if (lines.size == 1) "line" else "lines"}", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    }
                }
                if (island.description.isNotBlank()) Text(tagged(island.description), style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
                island.grammar?.takeIf { it.isNotBlank() }?.let { Text(tagged("Grammar · $it"), color = t.info, style = MaterialTheme.typography.bodyMedium) }
                val first = lines.firstOrNull { !s.isParked(it.id) }
                Spacer(Modifier.height(Space.xs))
                PrimaryButton("Play from line 1", { first?.let { model.playFrom(it.id); openPlayer() } }, Modifier.fillMaxWidth(), icon = Icons.Filled.Headphones, enabled = first != null)
                SecondaryButton("Play this island only", { first?.let { model.playFrom(it.id, com.elgansayer.shimasanpo.core.walk.WalkScope.ISLAND); openPlayer() } }, Modifier.fillMaxWidth(), enabled = first != null)
                when {
                    lines.isEmpty() -> Text("This island has no lines yet. Tap a word in any line and save it here, or save a whole line from its menu.", style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
                    first == null -> Text("These lines are set aside. Bring one back to listen.", style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
                    else -> Text("Tap any word to see what it means, hear it or save it.", style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
                }
            }
        }
        itemsIndexed(lines, key = { _, l -> l.id }) { i, l ->
            val parked = s.isParked(l.id)
            val n = i + 1
            RiCard(Modifier.widthIn(max = 720.dp), highlighted = s.walk.id == l.id) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Says in words what the card's edge and the dimmer text show.
                    Text(
                        listOfNotNull("Line $n", if (s.walk.id == l.id) "your place" else null, if (parked) "set aside" else null).joinToString(" · "),
                        Modifier.weight(1f).semantics { heading() }, color = if (s.walk.id == l.id) t.primary else t.textSecondary, style = MaterialTheme.typography.labelLarge,
                    )
                    val fav = s.isFavourite(l.id)
                    RiIconButton(
                        if (fav) "Remove line $n from favourites" else "Add line $n to favourites", if (fav) Icons.Filled.Star else Icons.Filled.StarBorder,
                        { model.update { it.toggleFavourite(l.id) } }, tint = t.warning,
                    )
                    OverflowMenu(
                        listOfNotNull(
                            MenuItem("Play from here") { model.playFrom(l.id); openPlayer() },
                            // app.js:726 `jump`: open this line in the Listen tab.
                            MenuItem("Listen and repeat") { onStudy(l.id) },
                            MenuItem("Save to an island") { model.savingLine.value = l.asShown() },
                            MenuItem(if (parked) "Bring back" else "I know this") {
                                model.update { st ->
                                    val p = Progress.mark(st.progress, l.id, if (parked) "restore" else "easy", model.today())
                                    val c = if (parked) st.comprehension else st.comprehension + (l.id to maxOf(2, st.comprehension[l.id] ?: 0))
                                    st.copy(progress = p, comprehension = c)
                                }
                                // journey.js:533 `park` restarts the Study, Recall and Practice positions.
                                onParkChange()
                            },
                            if (l.custom && island.id != "saved") MenuItem("Remove this line", destructive = true) { removing = l } else null,
                        ),
                        label = "More for line $n",
                    )
                }
                LineText(model, s, l.asShown(), color = if (parked) t.textSecondary else t.textPrimary)
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    EnglishText(l.english, l.id)
                    l.patternNote?.takeIf { it.isNotBlank() }?.let { Text(tagged(it), color = t.textSecondary, style = MaterialTheme.typography.bodyMedium) }
                }
                Spacer(Modifier.height(Space.sm))
                EqualButtons {
                    // A course lesson's "Japanese" (journey.js `audio` -> app.js `listenCourse`): a completed
                    // play is a listen and the first one schedules tomorrow's review. Never a known mark.
                    SecondaryButton(if (playing == "${l.id}/ja-JP") "Playing…" else "Japanese", {
                        model.preview.play("${l.id}/ja-JP", listOf(PreviewPlayer.Part(l.ttsText, Lang.JA, null))) { done ->
                            if (done) model.update { LessonRules.heardCourse(it, l.id, model.today()) }
                        }
                    }, icon = Icons.AutoMirrored.Filled.VolumeUp, spoken = "Hear line $n in Japanese")
                    SecondaryButton("English", { model.preview.line(l, Lang.EN) }, icon = Icons.AutoMirrored.Filled.VolumeUp, spoken = "Hear line $n in English")
                }
            }
        }
    }
    removing?.let { l ->
        ConfirmDialog(
            "Remove this line?", "“${l.english}” is removed from ${island.name}, with its progress.", "Remove line",
            onConfirm = { model.update { WordIslands.removeLine(it, l.id) }; onParkChange() }, onDismiss = { removing = null },
        )
    }
}
