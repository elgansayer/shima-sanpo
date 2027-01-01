package com.elgansayer.shimasanpo.ui.words

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.core.words.DailyQuizHistory
import com.elgansayer.shimasanpo.core.words.DailyQuizOutcome
import com.elgansayer.shimasanpo.core.words.KanjiBank
import com.elgansayer.shimasanpo.core.words.LessonExample
import com.elgansayer.shimasanpo.core.words.LessonExamples
import com.elgansayer.shimasanpo.core.words.Review
import com.elgansayer.shimasanpo.core.words.Skill
import com.elgansayer.shimasanpo.core.words.VocabWord
import com.elgansayer.shimasanpo.core.words.Vocabulary
import com.elgansayer.shimasanpo.core.words.WordBank
import com.elgansayer.shimasanpo.core.words.WordDrill
import com.elgansayer.shimasanpo.core.words.WordFilter
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.EmptyState
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.LevelTag
import com.elgansayer.shimasanpo.ui.LinkRow
import com.elgansayer.shimasanpo.ui.MenuItem
import com.elgansayer.shimasanpo.ui.OverflowMenu
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.RiSheet
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.islandOf
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** The Vocabulary screen (dictionary.js): the word list, its filters and the word drills. */
@Composable
fun DictionaryScreen(
    model: AppModel, onBack: () -> Unit, onOpenIsland: (String, String?) -> Unit,
    /** dictionary.js:99 `course-map` / `course-words`: open the course journey on "map" or "words". */
    onOpenCourse: ((view: String) -> Unit)? = null,
) {
    val data = rememberWordsData(model)
    if (data == null) {
        Column(Modifier.fillMaxSize()) { WordsTopBar("Vocabulary", "Back", onBack); Loading() }
        return
    }
    DictionaryContent(model, data, onBack, onOpenIsland, onOpenCourse)
}

/** Characters to open in the kanji journey from a word ("Learn kanji"); empty opens the hub. */
internal data class KanjiEntry(val chars: List<String>, val title: String, val missedLevel: String? = null)

private data class DictUi(
    val query: String = "",
    /** Chosen level ("all" or N5–N2); null follows the course level (`ui.wordLevel || course.level`). */
    val level: String? = null,
    val filter: WordFilter = WordFilter.ACTIVE,
    val page: Int = 0,
    /** Word whose examples are open. */
    val example: String? = null,
    val drill: WordDrill? = null,
    val kanji: KanjiEntry? = null,
    val summaryDay: String? = null,
)

@Suppress("UNCHECKED_CAST")
private fun dictSaver(vocab: Vocabulary) = listSaver<DictUi, Any?>(
    save = { u ->
        val d = u.drill
        listOf(
            u.query, u.level, u.filter.key, u.page, u.example,
            d?.skill?.key, d?.words?.map { it.id }?.let { ArrayList(it) }, d?.at, d?.misses?.map { it.id }?.let { ArrayList(it) }, d?.unit,
            d?.options?.let { ArrayList(it) }, d?.answer, d?.choice, d?.heard, d?.review?.let { arrayListOf(it.due, it.step.toString(), it.last) },
            u.kanji?.chars?.let { ArrayList(it) }, u.kanji?.title,
            d?.dailySkills?.let { skills -> ArrayList(skills.flatMap { (id, skill) -> listOf(id, skill.key) }) },
            d?.dailyLevel, d?.skipped?.let { ArrayList(it) }, d?.dailyRetryDay, u.summaryDay,
        )
    },
    restore = { l ->
        fun words(i: Int) = (l[i] as List<String>?)?.mapNotNull { vocab.byId[it] } ?: emptyList()
        val drill = (l[5] as String?)?.let { key ->
            val r = l[14] as List<String>?
            val dailySkills = (l.getOrNull(17) as List<String>?).orEmpty().chunked(2)
            WordDrill(
                Skill.entries.first { it.key == key }, words(6), l[7] as Int, words(8), l[9] as String?,
                l[10] as List<String>, l[11] as String, l[12] as Int?, l[13] as Boolean,
                r?.let { Review(it[0], it[1].toInt(), it[2]) },
                dailySkills = dailySkills.mapNotNull { pair ->
                    Skill.entries.firstOrNull { it.key == pair.getOrNull(1) }?.let { pair[0] to it }
                }.toMap(),
                dailyLevel = l.getOrNull(18) as String?,
                skipped = (l.getOrNull(19) as List<String>?).orEmpty().toSet(),
                dailyRetryDay = l.getOrNull(20) as String?,
            )
        }
        DictUi(
            l[0] as String, l[1] as String?, WordFilter.entries.first { it.key == l[2] }, l[3] as Int, l[4] as String?, drill,
            (l[15] as List<String>?)?.let { KanjiEntry(it, l[16] as String) },
            l.getOrNull(21) as String?,
        )
    },
)

@Composable
private fun DictionaryContent(model: AppModel, data: WordsData, onBack: () -> Unit, onOpenIsland: (String, String?) -> Unit, onOpenCourse: ((String) -> Unit)?) {
    val learner by model.learner.collectAsState()
    val vocab = data.vocab
    var ui by rememberSaveable(stateSaver = dictSaver(vocab)) { mutableStateOf(DictUi()) }
    val bank = remember(learner.dictionary) { WordBank.from(learner.dictionary) }
    val today by produceState(model.today(), model) {
        while (true) {
            value = model.today()
            delay(60_000L - Math.floorMod(model.graph.clock.nowMs(), 60_000L))
        }
    }
    val savedHistory by model.graph.prefs.dailyQuiz.collectAsState(initial = null as DailyQuizHistory?)
    val list = rememberLazyListState()

    val open = ui.kanji
    if (open != null) {
        KanjiJourneyView(model, data, open, backLabel = "Back to vocabulary", embedded = true, onBack = { ui = ui.copy(kanji = null) }, onOpenIsland = onOpenIsland)
        return
    }
    val learnKanji: (String) -> Unit = { jp ->
        model.preview.stop()
        ui = ui.copy(kanji = KanjiEntry(data.kanji.chars(jp), "Kanji in this word"))
    }
    val drill = ui.drill
    if (drill != null && !(drill.finished && drill.dailyLevel != null)) {
        val close = {
            model.preview.stop()
            ui = ui.copy(drill = null, example = null, summaryDay = ui.summaryDay.takeIf { drill.dailyRetryDay != null })
        }
        BackHandler(onBack = close)
        DrillView(model, data, drill, bank, learner.settingBool("spacing"), ui.example,
            setDrill = { ui = ui.copy(drill = it) },
            advance = { next ->
                val day = model.today()
                val completed = vocab.dailySummary(next, day)
                if (completed != null) model.recordDailyQuiz(completed, retry = next.dailyRetryDay != null)
                ui = ui.copy(drill = next, example = null, summaryDay = completed?.day)
            },
            setExample = { ui = ui.copy(example = it) },
            close = close,
            learnKanji = learnKanji, onOpenIsland = onOpenIsland,
        )
        return
    }

    // The completed drill survives rotation, so the result is visible while DataStore saves it.
    val completed = if (ui.summaryDay == today) drill?.let { vocab.dailySummary(it, today) } else null
    val stored = savedHistory ?: DailyQuizHistory()
    val history = when {
        completed == null -> stored
        drill?.dailyRetryDay != null -> stored.recordRetry(completed)
        else -> stored.record(completed)
    }
    val summary = history.summary(today)
    if (ui.summaryDay == today && (summary != null || savedHistory == null)) {
        val close = { model.preview.stop(); ui = ui.copy(drill = null, summaryDay = null) }
        BackHandler(onBack = close)
        if (summary == null) {
            Column(Modifier.fillMaxSize()) { WordsTopBar("Vocabulary", "Back to word list", close); Loading() }
        } else {
            val startRetry: (WordDrill?) -> Unit = { retry ->
                if (retry != null && summary.day == model.today()) {
                    model.preview.stop()
                    ui = ui.copy(drill = retry, example = null)
                } else model.toast("This word is no longer available to retry today.")
            }
            val retryMisses: (() -> Unit)? = if (summary.items.count { it.outcome == DailyQuizOutcome.MISSED } > 1) {
                { startRetry(vocab.retryDailyMisses(summary, bank, Random)) }
            } else null
            DailyQuizResults(model, vocab, summary, bank, history.streak(today), learner.speed, close, retryMisses) { item ->
                startRetry(vocab.retryDailyItem(summary, item, bank, Random))
            }
        }
        return
    }

    val level = ui.level ?: learner.courseLevel
    val matches = remember(ui.query, level, ui.filter, bank, today) { vocab.matches(bank, ui.query, level, ui.filter, today) }
    val pages = (matches.size + Vocabulary.PER_PAGE - 1) / Vocabulary.PER_PAGE
    val page = ui.page.coerceIn(0, maxOf(0, pages - 1))
    val start = page * Vocabulary.PER_PAGE
    val shown = matches.subList(start, minOf(matches.size, start + Vocabulary.PER_PAGE))
    val dueOn = today.takeIf { ui.filter == WordFilter.DUE }
    val skills = remember(matches, bank, dueOn) { vocab.skillsFor(matches, bank, dueOn) }
    val scope = rememberCoroutineScope()
    var startingQuiz by remember { mutableStateOf(false) }
    var practise by rememberSaveable { mutableStateOf(false) }
    if (practise) PracticeSheet(skills, onDismiss = { practise = false }) { skill ->
        model.preview.stop()
        practise = false
        val d = vocab.startDrill(skill, matches, bank, ui.filter, model.today(), Random)
        if (d == null) model.toast(Vocabulary.NONE_DUE) else ui = ui.copy(drill = d, example = null, summaryDay = null)
    }
    ScrollTopOn(list, "page:$page")
    val levels = listOf("all" to "All levels") + data.content.levels.map { it to it }

    val links = buildList {
        if (onOpenCourse != null) {
            add(MenuItem("Island map") { model.preview.stop(); onOpenCourse("map") })
            add(MenuItem("Search sentences") { model.preview.stop(); onOpenCourse("words") })
        }
        add(MenuItem("Learn kanji") { model.preview.stop(); ui = ui.copy(kanji = KanjiEntry(emptyList(), "")) })
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        WordsTopBar("Vocabulary", "Back", onBack, actions = { OverflowMenu(links) })
        LazyColumn(Modifier.fillMaxWidth().weight(1f), list, contentPadding = PaddingValues(top = Space.sm, bottom = Space.xl), horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Column(Narrow.padding(horizontal = Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    LookupField("Find a word", "English, kana or kanji", ui.query) {
                        ui = ui.copy(query = it, page = 0)
                    }
                    val levelName = levels.firstOrNull { it.first == level }?.second ?: level
                    Expandable("Filters", initiallyOpen = false, summary = "$levelName · ${ui.filter.label}") {
                        PickerRow { each ->
                            Picker("Level", levels, level, { ui = ui.copy(level = it, page = 0) }, each)
                            Picker("Show", WordFilter.entries.map { it to it.label }, ui.filter, { ui = ui.copy(filter = it, page = 0) }, each)
                        }
                    }
                    val quizContext = if (startingQuiz) "Checking audio…" else "Up to ${Vocabulary.DAILY_QUESTIONS} words · $levelName"
                    LinkRow("Daily word quiz", quizContext, Icons.Filled.Quiz, Ri.c.violet) {
                        if (!startingQuiz) {
                            startingQuiz = true
                            scope.launch {
                                try {
                                    val available = model.quizAudio(learner.speed)
                                    val currentBank = WordBank.from(model.learner.value.dictionary)
                                    val day = model.today()
                                    val daily = withContext(Dispatchers.Default) { vocab.startDailyQuiz(level, currentBank, day, Random, available) }
                                    if (daily == null) model.toast("No words due for a quiz in this level.")
                                    else if (ui.drill?.finished != false && ui.summaryDay != day && ui.kanji == null) {
                                        model.preview.stop()
                                        ui = ui.copy(drill = daily, example = null, summaryDay = null)
                                    }
                                } finally {
                                    startingQuiz = false
                                }
                            }
                        }
                    }
                    if (summary != null) LinkRow("Today's quiz results", quizScore(summary), Icons.AutoMirrored.Filled.LibraryBooks, Ri.c.violet) {
                        model.preview.stop()
                        ui = ui.copy(summaryDay = summary.day, drill = null, example = null)
                    }
                    val streak = history.streak(today)
                    if (streak > 0) Small(practiceStreak(streak))
                    DailyWordSpotlight(model, vocab, bank, level, today, onOpenIsland)
                    FlowRow(
                        Modifier.fillMaxWidth().padding(bottom = Space.sm),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(Space.sm),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        val total = "${count(matches.size)} ${plural(matches.size, "word", "words")}"
                        Heading(
                            if (page == 0) total else "$total · Page ${page + 1}",
                            Modifier.padding(end = Space.sm), style = MaterialTheme.typography.titleMedium,
                        )
                        if (skills.isNotEmpty()) PrimaryButton("Practise words", { practise = true })
                    }
                }
            }
            items(shown, key = { it.id }) { w ->
                WordRow(model, data, w, bank, today, ui.example == w.id, learner.settingBool("spacing"),
                    onPark = { model.preview.stop(); model.update { s -> s.copy(dictionary = WordBank.togglePark(s.dictionary, w.id)) } },
                    onExamples = { model.preview.stop(); ui = ui.copy(example = if (ui.example == w.id) null else w.id) },
                    learnKanji = learnKanji, onOpenIsland = onOpenIsland,
                )
            }
            if (matches.isEmpty()) item {
                EmptyState(
                    Icons.Filled.Search, "No matching words", Narrow.padding(horizontal = Space.gutter),
                    body = if (ui.query.isEmpty()) "Try a different level or filter." else "Try a shorter word or a different spelling.",
                    action = if (level != "all" || ui.filter != WordFilter.ALL) "Search all words" else null,
                    onAction = { ui = ui.copy(level = "all", filter = WordFilter.ALL, page = 0) },
                )
            }
            item {
                Column(Narrow.padding(horizontal = Space.gutter)) {
                    if (shown.isNotEmpty()) HorizontalDivider(color = Ri.c.borderSubtle)
                    Spacer(Modifier.height(Space.lg))
                    Pager(page, pages, { model.preview.stop(); ui = ui.copy(page = it) }) { index ->
                        val word = matches[index * Vocabulary.PER_PAGE]
                        "${word.jp} · ${word.meaning}"
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticeSheet(skills: List<Skill>, onDismiss: () -> Unit, onStart: (Skill) -> Unit) {
    val t = Ri.c
    RiSheet(onDismiss, t.bg) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Space.gutter),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading("Practise words", Modifier.weight(1f))
                RiIconButton("Close", Icons.Filled.Close, onDismiss)
            }
            Body("Up to ten words from this list. Reviews come first.", muted = true)
            RiCard(padding = 0.dp) {
                skills.forEachIndexed { i, skill ->
                    if (i > 0) HorizontalDivider(color = t.borderSubtle)
                    when (skill) {
                        Skill.MEANING -> LinkRow(skill.title, "Match Japanese to English", Icons.AutoMirrored.Filled.LibraryBooks, t.blue) { onStart(skill) }
                        Skill.READING -> LinkRow(skill.title, "Choose the reading in kana", Icons.Filled.Translate, t.violet) { onStart(skill) }
                        Skill.LISTENING -> LinkRow(skill.title, "Listen and pick the meaning", Icons.Filled.Headphones, t.green) { onStart(skill) }
                    }
                }
            }
            Expandable("How reviews work", initiallyOpen = false) {
                Body("Reading, meaning and listening each have their own schedule. Listening leaves out ambiguous readings.")
            }
        }
    }
}

@Composable
private fun WordRow(
    model: AppModel, data: WordsData, w: VocabWord, bank: WordBank, today: String, expanded: Boolean, spacing: Boolean,
    onPark: () -> Unit, onExamples: () -> Unit, learnKanji: (String) -> Unit, onOpenIsland: (String, String?) -> Unit,
) {
    val learner by model.learner.collectAsState()
    val r = bank[w.id]
    val evidence = Skill.entries.filter { r?.reviews?.containsKey(it) == true }.joinToString(" / ") { s ->
        s.title + " · " + when { bank.due(w.id, s, today) -> "due"; bank.checked(w.id, s) -> "checked"; else -> "learning" }
    }
    Column(Narrow.padding(horizontal = Space.gutter)) {
        HorizontalDivider(color = Ri.c.borderSubtle)
        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                WordTitle(w.jp, w.k, Modifier.weight(1f))
                SaveWordIcon(model, learner, w.toSave())
                OverflowMenu(
                    buildList {
                        if (data.kanji.chars(w.jp).isNotEmpty()) add(MenuItem("Learn kanji") { learnKanji(w.jp) })
                        add(MenuItem(if (r?.parked == true) "Bring back" else "I know this", onClick = onPark))
                    },
                    label = "More for ${w.jp}",
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                LevelTag(w.level)
                Text(w.meaning, style = MaterialTheme.typography.bodyMedium, color = Ri.c.textSecondary)
            }
            if (evidence.isNotEmpty()) Text(evidence, style = MaterialTheme.typography.labelMedium, color = Ri.c.textSecondary)
            Spacer(Modifier.height(Space.xs))
            Actions {
                val name = if (w.jp == w.k) w.k else "${w.jp} (${w.k})"
                AudioButton("Japanese", { model.say("word:${w.id}:ja", w.k, Lang.JA) }, spoken = "Hear in Japanese, $name")
                AudioButton("English", { model.say("word:${w.id}:en", w.meaning, Lang.EN) }, spoken = "Hear in English, $name")
                SecondaryButton("Examples", onExamples, selected = expanded, spoken = "Examples, $name")
            }
            if (expanded) {
                PitchAccentDetails(w.jp, w.k)
                Examples(model, data, w, spacing, onOpenIsland)
            }
        }
    }
}

/** Up to three installed lesson lines that attest this spelling and reading. */
@Composable
private fun Examples(model: AppModel, data: WordsData, w: VocabWord, spacing: Boolean, onOpenIsland: (String, String?) -> Unit) {
    val learner by model.learner.collectAsState()
    val personal = rememberPersonalExamples(model, data, learner)
    val examples by produceState<List<LessonExample>?>(null, w.id, data, personal) {
        value = withContext(Dispatchers.IO) {
            val matching = data.lessonExamples.matching(w.jp, w.k).asSequence() + personal?.matching(w.jp, w.k).orEmpty()
            LessonExamples.select(matching, original = null)
        }
    }
    // A nested area, so the examples read as part of this word rather than as the next row.
    Column(Modifier.fillMaxWidth().padding(top = Space.md).clip(Radius.md).background(Ri.c.surface2).padding(Space.md)) {
        val lines = examples
        if (lines == null) {
            Body("Looking for examples…", muted = true)
            return@Column
        }
        if (lines.isEmpty()) {
            Body("No examples of this word in installed lessons.", muted = true)
            return@Column
        }
        Text("Matching lines", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = Ri.c.textPrimary)
        lines.forEachIndexed { i, example ->
            val s = example.line
            if (i > 0) HorizontalDivider(Modifier.padding(top = Space.md), color = Ri.c.borderSubtle)
            Spacer(Modifier.height(Space.md))
            if (example.inflected) Body("Inflected form", muted = true)
            LineText(model, learner, s.asShown(), highlight = example.at)
            EnglishText(s.english, s.id, lineNumber = i + 1)
            Spacer(Modifier.height(Space.sm))
            Actions {
                AudioButton("Japanese", { model.preview.line(s, Lang.JA) }, spoken = "Hear example ${i + 1} in Japanese")
                if (s.english.isNotBlank()) AudioButton("English", { model.preview.line(s, Lang.EN) }, spoken = "Hear example ${i + 1} in English")
                data.content.islandOf(learner, s.islandId)?.let { u ->
                    SecondaryButton(u.name, { model.preview.stop(); onOpenIsland(u.id, s.id) }, spoken = "${u.name}: ${s.english}")
                }
            }
        }
    }
}

@Composable
private fun DrillView(
    model: AppModel, data: WordsData, d: WordDrill, bank: WordBank, spacing: Boolean, example: String?,
    setDrill: (WordDrill) -> Unit, advance: (WordDrill) -> Unit, setExample: (String?) -> Unit, close: () -> Unit,
    learnKanji: (String) -> Unit, onOpenIsland: (String, String?) -> Unit,
) {
    val vocab = data.vocab
    val learner by model.learner.collectAsState()
    val list = rememberLazyListState()
    ScrollTopOn(list, "${d.skill}:${d.at}:${d.words.joinToString(",") { it.id }}")
    val label = when {
        d.dailyRetryDay != null -> "Retry missed word"
        d.dailyLevel != null || d.dailySkills.isNotEmpty() -> "Daily word quiz"
        else -> d.skill.title
    }
    Column(Modifier.fillMaxSize()) {
        WordsTopBar("Vocabulary", "Back to word list", close, context = "$label · ${minOf(d.at + 1, d.words.size)} / ${d.words.size}")
        LazyColumn(Modifier.fillMaxWidth().weight(1f), list, contentPadding = PaddingValues(top = Space.sm, bottom = Space.xl), horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Column(Narrow.padding(horizontal = Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    val unit = d.unit
                    if (unit != null) SecondaryButton("Return to island", { model.preview.stop(); onOpenIsland(unit, null) })
                    if (d.finished) {
                        RiCard {
                            Heading("${d.words.size - d.misses.size} / ${d.words.size} correct", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(Space.sm))
                            Body("Missed words stay due. Get a word right on a different day to extend its review interval.")
                            Spacer(Modifier.height(Space.md))
                            Actions {
                                if (d.misses.isNotEmpty()) PrimaryButton("Retry missed", {
                                    vocab.retry(d, bank, model.today(), Random)?.let(setDrill); setExample(null)
                                })
                                SecondaryButton("Study more", close)
                            }
                        }
                    } else {
                        Question(model, data, d, learner.kanji, learner.course, example, spacing, bank,
                            setDrill = setDrill, advance = advance, setExample = setExample, learnKanji = learnKanji, onOpenIsland = onOpenIsland)
                    }
                }
            }
        }
    }
}

@Composable
private fun Question(
    model: AppModel, data: WordsData, d: WordDrill, kanjiJson: kotlinx.serialization.json.JsonObject, course: kotlinx.serialization.json.JsonObject,
    example: String?, spacing: Boolean, bank: WordBank,
    setDrill: (WordDrill) -> Unit, advance: (WordDrill) -> Unit, setExample: (String?) -> Unit,
    learnKanji: (String) -> Unit, onOpenIsland: (String, String?) -> Unit,
) {
    val vocab = data.vocab
    val w = d.word ?: return
    val skill = d.skillFor(w)
    val audio = skill == Skill.LISTENING
    val reading = skill == Skill.READING
    RiCard {
        Heading(
            when { reading -> "How do you read this?"; audio -> "Which meaning did you hear?"; else -> "What does it mean?" },
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(Space.md))
        if (!(audio || (!d.answered && reading))) {
            SecondaryButton("Listen", { model.say("word:${w.id}:ja", w.k, Lang.JA) })
            Spacer(Modifier.height(Space.md))
        }
        if (audio) {
            ListeningPrompt(model, d, w, setDrill) {
                model.preview.stop()
                advance(vocab.skipListening(d, Random))
            }
        } else if (reading) {
            Jp(w.jp, style = MaterialTheme.typography.displaySmall)
        } else if (vocab.ambiguous(w)) {
            Jp(w.jp + "　" + w.k, style = MaterialTheme.typography.displaySmall)
        } else {
            val preview = (course["kanji"] as? kotlinx.serialization.json.JsonPrimitive)?.content == "true"
            val pieces = remember(w.id, kanjiJson, preview, spacing) { data.writing.render(w.jp, w.k, KanjiBank.from(kanjiJson), preview, spacing) }
            RubyText(pieces, MaterialTheme.typography.displaySmall)
        }
        Spacer(Modifier.height(Space.lg))
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            d.options.forEachIndexed { i, x ->
                val mark = when { !d.answered -> Mark.NONE; x == d.answer -> Mark.CORRECT; i == d.choice -> Mark.WRONG; else -> Mark.NONE }
                OptionButton(x, mark, enabled = d.canAnswer, japanese = reading) {
                    model.preview.stop()
                    val today = model.today()
                    val next = vocab.answer(d, i, bank, today) ?: return@OptionButton
                    setDrill(next)
                    model.update { s -> s.copy(dictionary = WordBank.answer(s.dictionary, w.id, skill, next.correct, today)) }
                }
            }
        }
        if (d.answered) {
            Spacer(Modifier.height(Space.lg))
            HorizontalDivider(color = Ri.c.borderSubtle)
            Spacer(Modifier.height(Space.md))
            Text(
                if (d.correct) "Correct" else "Review this word",
                Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleLarge, color = if (d.correct) Ri.c.primary else Ri.c.danger,
            )
            Jp(w.jp + "　" + w.k, style = Ri.jp.body)
            Body(w.meaning + (d.review?.let { " · Next review ${it.due}" } ?: ""))
            Spacer(Modifier.height(Space.md))
            Actions {
                PrimaryButton(if (d.at == d.words.size - 1) "Finish" else "Next word", {
                    model.preview.stop()
                    advance(vocab.next(d, Random))
                })
                if (data.kanji.chars(w.jp).isNotEmpty()) SecondaryButton("Learn kanji", { learnKanji(w.jp) })
                AudioButton("Hear English", { model.say("word:${w.id}:en", w.meaning, Lang.EN) })
                SecondaryButton("Examples", { setExample(if (example == w.id) null else w.id) }, selected = example == w.id)
            }
            if (example == w.id) Examples(model, data, w, spacing, onOpenIsland)
            // Native addition: a word that keeps slipping gets a memory-hook suggestion.
            if (!d.correct && bank.sticky(w.id)) StickyWord(model, w, bank.misses(w.id))
        }
    }
}

@Composable
private fun ListeningPrompt(model: AppModel, d: WordDrill, word: VocabWord, setDrill: (WordDrill) -> Unit, skip: () -> Unit) {
    val key = "hear:${word.id}:${d.at}"
    val playing by model.preview.playing.collectAsState()
    val current by rememberUpdatedState(d)
    var interrupted by rememberSaveable(key) { mutableStateOf(false) }
    DisposableEffect(model, key) {
        onDispose { if (model.preview.playing.value == key) model.preview.stop() }
    }
    Actions {
        AudioButton(when { playing == key -> "Stop audio"; d.heard -> "Replay"; else -> "Listen" }, {
            if (playing == key) model.preview.stop() else {
                interrupted = false
                model.say(key, word.k, Lang.JA) { done ->
                    val active = current
                    if (active.word?.id == word.id && active.at == d.at) {
                        if (done) setDrill(active.copy(heard = true)) else interrupted = true
                    }
                }
            }
        }, primary = true)
        if (d.dailyLevel != null && !d.answered) SecondaryButton("Skip listening", skip)
    }
    if (interrupted) {
        Spacer(Modifier.height(Space.sm))
        Body("Playback stopped. You can try again.", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, muted = true)
    }
}

@Composable
private fun StickyWord(model: AppModel, w: VocabWord, misses: Int) {
    val session: com.elgansayer.shimasanpo.ui.ai.AiSession = androidx.lifecycle.viewmodel.compose.viewModel()
    Spacer(Modifier.height(Space.lg))
    HorizontalDivider(color = Ri.c.borderSubtle)
    Spacer(Modifier.height(Space.md))
    Text("This word keeps slipping", style = MaterialTheme.typography.titleMedium, color = Ri.c.textPrimary)
    Body("Missed $misses times. Picture something vivid that sounds like ${w.k} and links it to \"${w.meaning}\".", muted = true)
    Spacer(Modifier.height(Space.sm))
    com.elgansayer.shimasanpo.ui.ai.MemoryHookEditor(model, session, w.k, w.meaning)
}
