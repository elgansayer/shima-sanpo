package com.elgansayer.shimasanpo.ui.screens

import com.elgansayer.shimasanpo.ui.lesson.NoLines
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.ai.AiIslands
import com.elgansayer.shimasanpo.core.ai.AiReport
import com.elgansayer.shimasanpo.core.backup.BackupException
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.interop.IslandPack
import com.elgansayer.shimasanpo.core.interop.StudyPack
import com.elgansayer.shimasanpo.core.lesson.LessonRules
import com.elgansayer.shimasanpo.core.progress.Progress
import com.elgansayer.shimasanpo.core.session.Study
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.core.words.WordIslands
import com.elgansayer.shimasanpo.offline.OfflineDownloads
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.ChipRow
import com.elgansayer.shimasanpo.ui.ConfirmDialog
import com.elgansayer.shimasanpo.ui.EmptyNote
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.LevelTag
import com.elgansayer.shimasanpo.ui.LineLink
import com.elgansayer.shimasanpo.ui.MenuItem
import com.elgansayer.shimasanpo.ui.OverflowMenu
import com.elgansayer.shimasanpo.ui.PreviewPlayer
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiDialog
import com.elgansayer.shimasanpo.ui.FavouriteButton
import com.elgansayer.shimasanpo.ui.ScreenHeader
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.ai.ReportAiDialog
import com.elgansayer.shimasanpo.ui.isFavourite
import com.elgansayer.shimasanpo.ui.isParked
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
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.Library
import com.elgansayer.shimasanpo.CreateSentencePreview
import com.elgansayer.shimasanpo.explain.JapaneseAnalysisRuntime
import com.elgansayer.shimasanpo.SentenceDetailsDialog
import com.elgansayer.shimasanpo.explain.SentenceExplanationCache
import com.elgansayer.shimasanpo.ui.toggleFavourite
import com.elgansayer.shimasanpo.ui.words.EnglishText
import com.elgansayer.shimasanpo.ui.words.Expandable
import com.elgansayer.shimasanpo.ui.words.Jp
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.asShown
import com.elgansayer.shimasanpo.ui.words.tagged
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

fun UserState.kanaOnly(): Boolean = (course["kanji"] as? JsonPrimitive)?.booleanOrNull != true

@Composable
fun IslandScreen(
    model: AppModel, islandId: String, onBack: () -> Unit, openPlayer: () -> Unit, openVoices: () -> Unit,
    /**
     * Optional start point (web actions that open the island page): "study", "study:<lineId>"
     * (`jump`), a [LineLink] to read a particular line, a course mode and line ID (e.g. "recall:n5-3"),
     * "patterns", "two-story" or "short-listening-check".
     */
    entry: String? = null,
    /** Focus mode changed (app.js:604): the app shell can hide its own navigation bar. */
    onFocusChange: (Boolean) -> Unit = {},
    onSearchWord: (String, List<String>) -> Unit = { _, _ -> },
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
    val courseTab = WEB_TABS.indexOf(entry?.substringBefore(':')).takeIf { it in STUDY..PRACTICE }
    val courseLine = entry?.substringAfter(':', "")?.takeIf { courseTab != null && it.isNotEmpty() }
    var tab by rememberSaveable { mutableIntStateOf(courseTab ?: LINES) }
    var titleShortened by remember(island.name) { mutableStateOf(false) }
    var focus by rememberSaveable { mutableStateOf(false) }
    /** Bumped when the deck settings or a line's difficulty change: Recall and Practice restart (app.js:706, 828). */
    var deckGen by rememberSaveable { mutableIntStateOf(0) }
    var practiceStart by rememberSaveable { mutableStateOf<String?>(null) }
    val study = rememberStudyUi()
    val patterns = rememberPatternsUi()
    val tabs = rememberSaveableStateHolder()
    val preferences = model.graph.prefs
    val repeatPlace = "listen:$islandId"
    var restoredPlace by rememberSaveable(islandId, entry) { mutableStateOf(false) }
    LaunchedEffect(full, entry) {
        if (full == null || restoredPlace) return@LaunchedEffect
        if (entry == null) {
            val current = model.learner.value
            val savedLine = preferences.place(repeatPlace)
            val choices = LessonRules.currentDeck(current, deck, study.stage(current), model.today())
            val index = choices.indexOfFirst { it.id == savedLine }
            if (study.index == 0 && index >= 0) study.index = index
            preferences.place("patterns")?.let(patterns::goTo)
        }
        restoredPlace = true
    }
    if (restoredPlace && tab == STUDY) {
        val choices = LessonRules.currentDeck(s, deck, study.stage(s), model.today())
        val line = choices.getOrNull(LessonRules.clamp(study.index, choices.size))?.id
        LaunchedEffect(line) { if (line != null) preferences.savePlace(repeatPlace, line) }
    }
    if (restoredPlace && tab == PATTERNS) {
        val place = patterns.place()
        LaunchedEffect(place) { preferences.savePlace("patterns", place) }
    }
    val runner = rememberLessonRunner(model)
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
    LaunchedEffect(entry, full) {
        if (entryDone || entry == null) return@LaunchedEffect
        if (courseTab != null) {
            // Load the tokens before seeding a round. Restarting with the full deck would reshuffle it.
            if (full == null) return@LaunchedEffect
            val day = model.today()
            val start = LessonRules.courseLesson(model.learner.value, deck, courseLine, day)
            study.chosen = start.stage
            study.index = start.index
            if (courseTab == PRACTICE) practiceStart = Study.Mode.LISTENING.web
            model.update {
                LessonRules.courseLesson(it, deck, courseLine, day).state.copy(tab = WEB_TABS[courseTab]!!)
            }.join()
            entryDone = true
            return@LaunchedEffect
        }
        if (entry.startsWith("study:") && deck.none { it.id == entry.removePrefix("study:") }) return@LaunchedEffect
        entryDone = true
        when {
            entry == "study" -> selectTab(STUDY)
            entry.startsWith("study:") -> jumpTo(entry.removePrefix("study:"))
            entry == "patterns" -> selectTab(PATTERNS)
            entry == "two-story" -> { patterns.twoStory(); selectTab(PATTERNS) }
            entry == "short-listening-check" -> {
                // app.js:709: a two-question listening round.
                model.update { LessonRules.withSetting(it, "practiceRound", "2") }
                practiceStart = Study.Mode.LISTENING.web; deckGen++
                selectTab(PRACTICE)
            }
        }
    }
    // app.js:865: Escape (Back) leaves focus mode first.
    BackHandler(enabled = focus) { focus = false }
    val focusChanged by rememberUpdatedState(onFocusChange)
    LaunchedEffect(focus) { focusChanged(focus) }
    DisposableEffect(Unit) { onDispose { focusChanged(false) } }

    // The widest lessons pair the sentence and controls in an 860dp row.
    val lessonWidth = 860.dp + Space.gutter * 2
    val bar = Modifier.widthIn(max = lessonWidth).fillMaxWidth()
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (focus) {
            Row(bar.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(TABS[tab], Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.labelLarge, color = t.textSecondary)
                SecondaryButton("Exit focus", { focus = false }, icon = Icons.Filled.CenterFocusStrong)
            }
        } else {
            val skipped = island.id in s.retired
            ScreenHeader(island.name, onBack = onBack, maxWidth = lessonWidth, onTitleOverflow = { titleShortened = it }) {
                DisplayButton(model)
                OverflowMenu(
                    listOfNotNull(
                        // app.js:604 `focus`: hide the page chrome and keep the practice.
                        MenuItem("Focus mode") { focus = true },
                        if (island.custom) MenuItem("Edit island") { editing = true } else null,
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
            BoxWithConstraints(bar) {
                // Share the row. Long labels expand and scroll at larger font sizes.
                val minimum = ((maxWidth - 2.dp) / TABS.size).coerceAtLeast(56.dp)
                PrimaryScrollableTabRow(selectedTabIndex = tab, containerColor = t.bg, edgePadding = 0.dp, minTabWidth = minimum) {
                    TABS.forEachIndexed { i, label ->
                        Tab(
                            tab == i, { selectTab(i) }, Modifier.heightIn(min = 48.dp),
                            selectedContentColor = t.primary, unselectedContentColor = t.textSecondary,
                        ) {
                            Text(
                                label, Modifier.padding(horizontal = 6.dp, vertical = Space.sm),
                                style = MaterialTheme.typography.labelLarge, softWrap = false,
                            )
                        }
                    }
                }
            }
        }
        if ((courseTab != null && !entryDone) || (full == null && (tab == RECALL || tab == PRACTICE))) {
            EmptyNote("Getting your sentences…")
            return@Column
        }
        val deckKey = listOf(deckGen, LessonRules.deckFocus(s), LessonRules.levelFilter(s), LessonRules.sessionSize(s))
        val day = model.today()
        tabs.SaveableStateProvider(tab) {
            when (tab) {
                LINES -> LinesTab(
                    model, s, island, lines, openPlayer, onStudy = ::jumpTo, onParkChange = { study.index = 0; deckGen++ },
                    entry = entry, showTitle = titleShortened || focus, onSearchWord = onSearchWord,
                )
                STUDY -> StudyTab(model, s, island, deck, study, runner, focus, onDeckChange = { deckGen++ }, onExploreIslands = onBack)
                RECALL -> key(deckKey) {
                    RecallTab(model, s, deck, LessonRules.studyDeck(s, deck, day), firstId = courseLine.takeIf { courseTab == RECALL })
                }
                // Scrolls like Recall. Review shows the same panel on a page that scrolls already, so the panel itself does not.
                PRACTICE -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    key(deckKey) {
                        val available = LessonRules.studyDeck(s, deck, day)
                        if (available.isEmpty()) NoLines(model, s, deck) { deckGen++ }
                        else PracticePanel(
                            model, s, available,
                            lines + content.courseIslands.filter { it.level == island.level }.take(8).flatMap { content.builtinLines(it.id) },
                            excludeParked = false, initialMode = Study.Mode.entries.firstOrNull { it.web == practiceStart },
                            firstId = courseLine.takeIf { courseTab == PRACTICE },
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
private val TABS = listOf("Lines", "Repeat", "Cards", "Quiz", "Patterns")
/** The web's `S.tab` for each tab (saved so the website opens the same place); Lines has none. */
private val WEB_TABS = listOf(null, "shadow", "recall", "practice", "patterns")

@Composable
private fun LinesTab(
    model: AppModel, s: UserState, island: Island, lines: List<Sentence>, openPlayer: () -> Unit,
    onStudy: (String) -> Unit, onParkChange: () -> Unit, entry: String?, showTitle: Boolean, onSearchWord: (String, List<String>) -> Unit,
) {
    val t = Ri.c
    val playing by model.preview.playing.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var removing by remember { mutableStateOf<Sentence?>(null) }
    var explaining by remember { mutableStateOf<Sentence?>(null) }
    var pausedForDetails by remember { mutableStateOf<String?>(null) }
    val link = entry?.let { value -> LineLink.entries.find { value.startsWith("${it.prefix}:") } }
    val target = entry?.takeIf { link != null }?.substringAfter(':')
    // Index zero is the island introduction. A missing or deleted line opens there too.
    val initial = remember(lines, target) { if (target == null) 0 else 1 + lines.indexOfFirst { it.id == target } }
    LazyColumn(
        Modifier.fillMaxWidth(),
        state = androidx.compose.foundation.lazy.rememberLazyListState(initialFirstVisibleItemIndex = initial),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = Space.gutter, end = Space.gutter, top = Space.sm, bottom = Space.xl),
        verticalArrangement = Arrangement.spacedBy(Space.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            // Repeat the full name only when the pinned heading is shortened or hidden.
            Column(Modifier.widthIn(max = 720.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                if (showTitle) Heading(island.name, style = MaterialTheme.typography.headlineSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    LevelTag(if (island.custom) "mine" else island.level, if (island.custom) "Personal island" else island.level)
                    Text("${lines.size} ${if (lines.size == 1) "line" else "lines"}", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    if (island.kana.isNotBlank()) Jp(island.kana, style = Ri.jp.inline, color = t.reading)
                }
                val start = lines.indexOfFirst { !s.isParked(it.id) }
                val first = lines.getOrNull(start)
                if (first != null) {
                    EqualButtons {
                        PrimaryButton("Play from line ${start + 1}", { model.playFrom(first.id); openPlayer() })
                        SecondaryButton("Play this island only", {
                            model.playFrom(first.id, com.elgansayer.shimasanpo.core.walk.WalkScope.ISLAND)
                            openPlayer()
                        })
                    }
                }
                if (island.description.isNotBlank() || !island.grammar.isNullOrBlank()) {
                    Expandable("About this island", initiallyOpen = false) {
                        if (island.description.isNotBlank()) Text(tagged(island.description), style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
                        island.grammar?.takeIf { it.isNotBlank() }?.let { Text(tagged("Grammar · $it"), color = t.info, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
                Text(
                    when {
                        lines.isEmpty() -> "Tap a word in any sentence to save it here."
                        first == null -> "These lines are set aside. Bring one back to listen."
                        else -> "Tap a word to hear it, see its meaning or save it."
                    },
                    style = MaterialTheme.typography.bodyMedium, color = t.textSecondary,
                )
            }
        }
        itemsIndexed(lines, key = { _, l -> l.id }) { i, l ->
            val parked = s.isParked(l.id)
            val origin = link?.label?.takeIf { target == l.id }
            RiCard(Modifier.widthIn(max = 720.dp).testTag("island-line-${l.id}"), highlighted = s.walk.id == l.id || origin != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Says in words what the card's edge and the dimmer text show.
                    Text(
                        listOfNotNull(
                            "Line ${i + 1}", origin,
                            if (s.walk.id == l.id) "your place" else null, if (parked) "set aside" else null,
                        ).joinToString(" · "),
                        Modifier.weight(1f), color = if (s.walk.id == l.id) t.primary else t.textSecondary, style = MaterialTheme.typography.labelLarge,
                    )
                    val fav = s.isFavourite(l.id)
                    FavouriteButton(l.id, fav, "line ${i + 1}") { model.update { it.toggleFavourite(l.id) } }
                    OverflowMenu(
                        listOfNotNull(
                            MenuItem("Save to an island") { model.savingLine.value = l.asShown() },
                            MenuItem("Play from here") { model.playFrom(l.id); openPlayer() },
                            // app.js:726 `jump`: open this line in the Study tab.
                            MenuItem("Study this line") { onStudy(l.id) },
                            MenuItem("Explain sentence") {
                                val player = model.player.view.value
                                if (player.lineId == l.id && player.playWhenReady) {
                                    pausedForDetails = listOf(player.lineId, player.clipIndex.toString(), player.clipPhase, player.clipText).joinToString("\u0000")
                                    model.player.pause()
                                }
                                explaining = l
                            },
                            MenuItem(if (parked) "Bring back" else "I know this") {
                                model.update { st ->
                                    val p = Progress.mark(st.progress, l.id, if (parked) "restore" else "easy", model.today())
                                    val c = if (parked) st.comprehension else st.comprehension + (l.id to maxOf(2, st.comprehension[l.id] ?: 0))
                                    st.copy(progress = p, comprehension = c)
                                }
                                // journey.js:533 `park` restarts the Study, Recall and Practice positions.
                                onParkChange()
                            },
                            if (island.custom) MenuItem("Remove this line", destructive = true) { removing = l } else null,
                        ),
                        label = "More for line ${i + 1}",
                    )
                }
                LineText(model, s, l.asShown(), color = if (parked) t.textSecondary else t.textPrimary)
                EnglishText(l.english, l.id, lineNumber = i + 1)
                l.patternNote?.takeIf { it.isNotBlank() }?.let { Text(tagged(it), color = t.textSecondary, style = MaterialTheme.typography.bodyMedium) }
                Spacer(Modifier.height(Space.sm))
                EqualButtons {
                    // A course lesson's "Japanese" (journey.js `audio` -> app.js `listenCourse`): a completed
                    // play is a listen and the first one schedules tomorrow's review. Never a known mark.
                    SecondaryButton(if (playing == "${l.id}/ja-JP") "Playing…" else "Japanese", {
                        model.preview.play("${l.id}/ja-JP", listOf(PreviewPlayer.Part(l.ttsText, Lang.JA, null))) { done ->
                            if (done) model.update { LessonRules.heardCourse(it, l.id, model.today()) }
                        }
                    }, Modifier.semantics {
                        contentDescription = if (playing == "${l.id}/ja-JP") "Playing line ${i + 1}" else "Japanese · line ${i + 1}"
                    }, icon = Icons.AutoMirrored.Filled.VolumeUp)
                    SecondaryButton("English", { model.preview.line(l, Lang.EN) }, Modifier.semantics {
                        contentDescription = "English · line ${i + 1}"
                    }, icon = Icons.AutoMirrored.Filled.VolumeUp)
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
    explaining?.let { line ->
        val source = line.raw["sourceText"]?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }
            ?.takeIf(String::isNotBlank) ?: line.ttsText
        val context = LocalContext.current
        val spans by produceState(emptyList(), source) {
            value = runCatching { JapaneseAnalysisRuntime.analyze(context, source, "ja", "en") }.getOrDefault(emptyList())
        }
        val notes by produceState(emptyList(), Unit) {
            value = runCatching { JapaneseAnalysisRuntime.teachingNotes(context) }.getOrDefault(emptyList())
        }
        val cache = remember(context) { SentenceExplanationCache(File(context.noBackupFilesDir, "analysis/explanations.json")) }
        val saveExample: (String, String) -> Unit = { example, exampleMeaning ->
            scope.launch {
                val outcome = runCatching {
                    withContext(Dispatchers.IO) {
                        val library = Library(context)
                        val destinationMeaning = "en"
                        val op = java.security.MessageDigest.getInstance("SHA-256")
                            .digest("example\u0000ja\u0000$destinationMeaning\u0000$example\u0000$exampleMeaning".toByteArray())
                            .joinToString("") { "%02x".format(it) }
                        val addition = StudyPack.createLines("ja", destinationMeaning, "Examples", listOf(example to exampleMeaning.takeIf(String::isNotBlank)), op)
                        val target = library.packs().firstOrNull { (file, pack) ->
                            file.parentFile?.canonicalFile == library.personal.canonicalFile && pack.language.equals("ja", true) &&
                                pack.islands.any { island -> island.name == "Examples" && island.items.isNotEmpty() && island.items.all { row ->
                                    val available = row.forms.keys.filter { it.startsWith('@') }
                                    available.isEmpty() || "@$destinationMeaning" in available
                                } }
                        }
                        if (target == null) library.saveCreated(addition, op)
                        else {
                            val island = target.second.islands.first { item -> item.name == "Examples" && item.items.isNotEmpty() && item.items.all { row ->
                                val available = row.forms.keys.filter { it.startsWith('@') }
                                available.isEmpty() || "@$destinationMeaning" in available
                            } }
                            library.appendCreated(target.first, island.key.substringAfterLast('/'), destinationMeaning, addition)
                        }
                    }
                }
                model.toast(if (outcome.isSuccess) "Added the example to your Examples island." else "Could not save this example: ${outcome.exceptionOrNull()?.message ?: "try again"}")
            }
        }
        SentenceDetailsDialog(
            model = model, sentence = source, studyLanguage = "ja", meaningLanguage = "en",
            suppliedMeaning = line.english, spans = spans, notes = notes, cache = cache,
            onMeaningEdited = {}, onDismiss = {
                explaining = null
                val expected = pausedForDetails
                pausedForDetails = null
                if (expected != null) {
                    val current = model.player.view.value
                    val stillSame = listOf(current.lineId, current.clipIndex.toString(), current.clipPhase, current.clipText).joinToString("\u0000") == expected
                    if (stillSame && current.status == "PAUSED" && !current.playWhenReady) model.player.resume()
                }
            },
            editableMeaning = false,
            onAddExample = saveExample,
            onAddWordExample = { _, example, exampleMeaning -> saveExample(example, exampleMeaning) },
            onFindOccurrences = { span -> onSearchWord("ja", listOf(span.base, span.text).distinct()) },
        )
    }
}

/** Edits the name, colour and category of a personal island. */
@Composable
private fun IslandEditDialog(model: AppModel, island: Island, close: () -> Unit) {
    val t = Ri.c
    var name by rememberSaveable { mutableStateOf(island.name) }
    var colour by rememberSaveable { mutableStateOf(island.color) }
    var category by rememberSaveable { mutableStateOf(island.category.orEmpty()) }
    val categories = remember { (WordIslands.CATEGORIES + WordIslands.categories(model.learner.value.islands)).distinct() }
    var problem by remember { mutableStateOf<String?>(null) }
    RiDialog(
        onDismiss = close,
        title = "Edit island",
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                problem?.let { Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = t.danger) }
                OutlinedTextField(
                    name, { name = it.take(120); problem = null }, Modifier.fillMaxWidth(), label = { Text("Island name") }, singleLine = true,
                )
                Heading("Colour", style = MaterialTheme.typography.titleMedium)
                FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    for ((hex, label) in WordIslands.COLOURS) {
                        val on = hex == colour
                        Row(
                            Modifier.heightIn(min = 48.dp).clip(Radius.sm).background(if (on) t.primaryContainer else t.surface2)
                                .border(if (on) 2.dp else 1.dp, if (on) t.primary else t.borderStrong, Radius.sm)
                                .selectable(on, role = Role.RadioButton) { colour = hex; problem = null }.padding(horizontal = Space.md),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm),
                        ) {
                            Box(Modifier.size(24.dp).clip(CircleShape).background(Color(hex.toColorInt())).border(1.dp, t.borderStrong, CircleShape))
                            Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) t.onPrimaryContainer else t.textPrimary)
                            if (on) Icon(Icons.Filled.Check, null, Modifier.size(18.dp), tint = t.onPrimaryContainer)
                        }
                    }
                }
                Heading("Category", style = MaterialTheme.typography.titleMedium)
                ChipRow(listOf("" to "None") + categories.map { it to it }, category.trim(), {
                    category = it
                    problem = null
                })
                OutlinedTextField(
                    category, { category = it.take(IslandPack.MAX_CATEGORY); problem = null }, Modifier.fillMaxWidth(),
                    label = { Text("Island category") }, singleLine = true,
                )
            }
        },
        confirmButton = {
            PrimaryButton("Save", {
                try {
                    WordIslands.edit(model.learner.value, island.id, name, colour, category)
                    model.update { st ->
                        try {
                            WordIslands.edit(st, island.id, name, colour, category)
                        } catch (e: BackupException) {
                            model.toast(e.message.orEmpty())
                            st
                        }
                    }
                    close()
                } catch (e: BackupException) { problem = e.message }
            })
        },
        dismissButton = { QuietButton("Cancel", close) },
    )
}
