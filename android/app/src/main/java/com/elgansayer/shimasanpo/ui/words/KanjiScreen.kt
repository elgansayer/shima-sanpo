package com.elgansayer.shimasanpo.ui.words

import com.elgansayer.shimasanpo.ui.startsHere
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.core.words.KanjiBank
import com.elgansayer.shimasanpo.core.words.KanjiJourney
import com.elgansayer.shimasanpo.core.words.KanjiMove
import com.elgansayer.shimasanpo.core.words.KanjiPage
import com.elgansayer.shimasanpo.core.words.KanjiQuestion
import com.elgansayer.shimasanpo.core.words.KanjiSource
import com.elgansayer.shimasanpo.core.words.KanjiStep
import com.elgansayer.shimasanpo.core.words.VocabWord
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.EmptyState
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.Kicker
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlin.random.Random
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The kanji journey (kanji.js): character list, study, reading and spelling checks, and sets. */
@Composable
fun KanjiScreen(
    model: AppModel, onBack: () -> Unit, onOpenIsland: (String, String?) -> Unit,
    /** A focused selection (web `kanji-text`), e.g. characters from missed exam questions. */
    chars: List<String> = emptyList(), title: String = "",
    /** Opens the "Exam mistakes" list for this level (web `kanji-missed`). */
    missedLevel: String? = null,
) {
    val data = rememberWordsData(model)
    if (data == null) {
        Column(Modifier.fillMaxSize()) { WordsTopBar("Kanji journey", "Back", onBack); Loading() }
        return
    }
    val entry = when {
        missedLevel != null -> KanjiEntry(emptyList(), "", missedLevel)
        chars.isNotEmpty() -> KanjiEntry(chars, title)
        else -> null
    }
    KanjiJourneyView(model, data, entry = entry, backLabel = "Back", embedded = false, onBack = onBack, onOpenIsland = onOpenIsland)
}

@Suppress("UNCHECKED_CAST")
private val pageSaver = listSaver<KanjiPage, Any?>(
    save = { p ->
        listOf(
            p.source.key, p.level, p.query, p.page, ArrayList(p.set), p.title, p.current, p.word, p.linePage, p.wordPage,
            p.q?.step?.name, p.q?.options?.let { ArrayList(it) }, p.q?.answer, p.q?.choice, p.complete?.let { ArrayList(it) },
        )
    },
    restore = { l ->
        KanjiPage(
            source = KanjiSource.entries.first { it.key == l[0] }, level = l[1] as String, query = l[2] as String, page = l[3] as Int,
            set = l[4] as List<String>, title = l[5] as String, current = l[6] as String?, word = l[7] as Int,
            linePage = l[8] as Int, wordPage = l[9] as Int,
            q = (l[10] as String?)?.let { KanjiQuestion(KanjiStep.valueOf(it), l[11] as List<String>, l[12] as String, l[13] as Int?) },
            complete = l[14] as List<String>?,
        )
    },
)

/**
 * The journey shared by [KanjiScreen] and the vocabulary's "Learn kanji" links. [entry] opens a
 * focused selection; [embedded] makes system back leave the journey from the list too.
 */
@Composable
internal fun KanjiJourneyView(
    model: AppModel, data: WordsData, entry: KanjiEntry?, backLabel: String, embedded: Boolean,
    onBack: () -> Unit, onOpenIsland: (String, String?) -> Unit,
) {
    val learner by model.learner.collectAsState()
    val journey = data.journey
    val stored = remember(learner.kanji) { KanjiBank.from(learner.kanji) }
    // Changes show at once; the saved state replaces this copy as soon as it arrives.
    var local by remember { mutableStateOf<KanjiBank?>(null) }
    LaunchedEffect(stored) { local = null }
    val bank = local ?: stored
    var page by rememberSaveable(stateSaver = pageSaver) {
        mutableStateOf(
            when {
                entry?.missedLevel != null -> journey.fromMistakes(entry.missedLevel)
                entry != null && entry.chars.isNotEmpty() -> journey.listFrom(bank, entry.chars, entry.title).page
                else -> KanjiPage()
            },
        )
    }
    val today = model.today()
    val exams = learner.exams

    fun commit(m: KanjiMove, resetPreview: Boolean = false) {
        val before = bank
        page = m.page
        if (m.bank != before || resetPreview) {
            local = m.bank
            model.update { s ->
                val kanji = KanjiBank.from(s.kanji).rebase(before, m.bank).toJson()
                if (resetPreview) s.copy(kanji = kanji, course = JsonObject(s.course + ("kanji" to JsonPrimitive(false)))) else s.copy(kanji = kanji)
            }
        }
        m.toast?.let(model::toast)
    }
    fun act(f: () -> KanjiMove) { model.preview.stop(); commit(f()) }
    fun go(p: KanjiPage) { model.preview.stop(); page = p }

    // A selection that opens one character records it as the last one viewed.
    LaunchedEffect(Unit) { page.current?.let { k -> if (bank.last != k) commit(KanjiMove(page, bank.copy(last = k))) } }

    val inner = page.current != null || page.complete != null
    val goUp = { if (inner) go(journey.list(page)) else { model.preview.stop(); onBack() } }
    BackHandler(enabled = embedded || inner) { goUp() }

    val list = rememberLazyListState()
    ScrollTopOn(list, "${page.current}:${page.complete}:${page.q?.step}:${page.source}")

    val prefs: @Composable () -> Unit = {
        Preferences(bank, onMode = { m -> commit(KanjiMove(page, bank.copy(mode = m)), resetPreview = true) },
            onRuby = { commit(KanjiMove(page, bank.copy(ruby = !bank.ruby)), resetPreview = true) })
    }
    val current = page.current
    val complete = page.complete
    // One pinned header per view; its context line carries the counts or the character's status.
    val title: String
    val back: String
    val context: String?
    when {
        current != null -> {
            val part = journey.sessionPart(page, bank)
            title = part?.let { "Character ${it.at + 1} of ${it.keys.size}" } ?: "Character study"
            back = "Kanji list"
            context = data.kanji.info(current)?.let { "${it.level} · ${bank.status(current, today)}" }
        }
        complete != null -> { title = "Kanji journey"; back = "Kanji list"; context = null }
        else -> {
            val summary = bank.summary(today)
            title = if (page.focus) page.title.ifEmpty { page.source.label } else "Kanji journey"
            back = backLabel
            context = "${summary.unlocked} unlocked · ${summary.due} due"
        }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        WordsTopBar(title, back, goUp, context = context)
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f), list, contentPadding = PaddingValues(top = Space.sm, bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.md), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when {
                current != null -> study(model, data, page, bank, today, learner, ::act, ::go, onOpenIsland)
                complete != null -> item {
                    Column(Narrow.padding(horizontal = Space.gutter)) {
                        RiCard {
                            val missed = complete.filter { !bank.known(it) }
                            Heading("${complete.size - missed.size} / ${complete.size} unlocked", style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(Space.sm))
                            Body(if (missed.isNotEmpty()) "Characters you missed are ready to practise again." else "You’ll see these kanji in study when you know the whole group.")
                            Spacer(Modifier.height(Space.md))
                            Actions { for (k in complete) SecondaryButton("$k · ${bank.status(k, today)}", { act { journey.choose(page, bank, k) } }) }
                            Spacer(Modifier.height(Space.lg))
                            prefs()
                            Spacer(Modifier.height(Space.md))
                            Actions {
                                SecondaryButton("Kanji list", { go(journey.list(page)) })
                                if (missed.isNotEmpty()) PrimaryButton("Retry missed", { act { journey.again(page, bank) } })
                                else PrimaryButton("Study more", { act { journey.batch(page, bank, model.today(), exams) } })
                            }
                        }
                    }
                }
                else -> hub(model, data, page, bank, today, exams, ::act, ::go, prefs)
            }
        }
    }
}

@Composable
private fun Preferences(bank: KanjiBank, onMode: (String) -> Unit, onRuby: () -> Unit) {
    Text("Japanese writing in study", style = MaterialTheme.typography.labelMedium, color = Ri.c.textSecondary)
    Spacer(Modifier.height(Space.sm))
    Choices(listOf(KanjiBank.KANA to "Kana only", KanjiBank.LEARNED to "Learned kanji", KanjiBank.ALL to "All kanji"), bank.mode, onMode)
    Spacer(Modifier.height(Space.sm))
    com.elgansayer.shimasanpo.ui.Toggle("Show furigana", bank.ruby) { onRuby() }
}

private fun LazyListScope.hub(
    model: AppModel, data: WordsData, page: KanjiPage, bank: KanjiBank, today: String, exams: JsonObject,
    act: (() -> KanjiMove) -> Unit, go: (KanjiPage) -> Unit, prefs: @Composable () -> Unit,
) {
    val journey = data.journey
    val index = data.kanji
    val summary = bank.summary(today)
    val home = !page.focus && page.source == KanjiSource.PATH && page.level == "all" && page.query.isEmpty()
    if (home) item(key = "kanji-next") {
        val next = remember(bank, today, exams) { journey.next(bank, today, exams) }
        val missed = remember(exams) { index.missed(exams, "all") }
        val glyph = next.key ?: bank.last ?: index.start[0]
        val qs = bank.session
        Column(Narrow.padding(horizontal = Space.gutter)) {
            RiCard(highlighted = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Jp(
                        glyph, Modifier.background(Ri.c.violet.container, Radius.md).padding(Space.md),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = MaterialTheme.typography.displaySmall.fontSize * 1.5f),
                        color = Ri.c.violet.fg,
                    )
                    Spacer(Modifier.width(Space.lg))
                    Column(Modifier.weight(1f)) {
                        Kicker(next.kicker)
                        Heading(index.cue(glyph), style = MaterialTheme.typography.titleLarge)
                        Small("${index.start.count(bank::known)} / ${index.start.size} starter characters unlocked")
                    }
                }
                Spacer(Modifier.height(Space.md))
                Actions {
                    if (qs != null) PrimaryButton("Continue set · ${qs.at + 1} / ${qs.keys.size}", { act { journey.continueSet(page, bank) } })
                    else if (next.key != null) PrimaryButton("Learn up to 5", { act { journey.start(page, bank, model.today(), exams) } })
                    if (summary.due > 0) SecondaryButton("Review ${summary.due}", { go(journey.filter(page, KanjiSource.DUE)) })
                    if (missed.isNotEmpty()) SecondaryButton("From mistakes · ${missed.size}", { go(journey.filter(page, KanjiSource.MISSED)) })
                    val last = bank.last
                    if (last != null) QuietButton("Last character", { act { journey.choose(page, bank, last) } })
                }
            }
        }
    }
    item(key = "kanji-display") {
        Column(Narrow.padding(horizontal = Space.gutter)) {
            Expandable("Reading options", initiallyOpen = false) {
                prefs()
                Spacer(Modifier.height(Space.md))
                Body("Check a word’s reading and spelling or mark the character known. A word stays in kana until you know all its kanji. Furigana show the reading above the word. Reading tests keep the original script.")
                Spacer(Modifier.height(Space.sm))
                Body("Review on a later day to strengthen recall. Missing a check brings the character back for study.")
            }
        }
    }
    if (page.source == KanjiSource.MISSED) item {
        Body("Tested characters come first. Others are here for context. Skip any you know.", Narrow.padding(horizontal = Space.gutter))
    }
    item(key = "kanji-search") {
        val pool = remember(page.source, page.level, page.query, page.set, bank, today, exams) { journey.pool(page, bank, today, exams) }
        val n = pool.size
        val p = journey.clampPage(page.page, n)
        val pages = (n + KanjiJourney.PER_PAGE - 1) / KanjiJourney.PER_PAGE
        Column(Narrow.padding(horizontal = Space.gutter)) {
            RiCard(padding = Space.card) {
                Heading(if (page.focus) "Characters to study" else "Find a character", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(Space.md))
                LookupField("Search", "Kanji, kana or English", page.query) {
                    go(page.copy(query = it.take(120), page = 0))
                }
                Spacer(Modifier.height(Space.md))
                val level = if (page.level == "all") "All levels" else page.level
                Expandable("Filters", initiallyOpen = false, summary = "${page.source.label} · $level") {
                    PickerRow(minWidth = 220.dp) { each ->
                        Picker(
                            "Collection", KanjiSource.entries.filter { it != KanjiSource.SET || page.set.isNotEmpty() }.map { it to it.label }, page.source,
                            { go(page.copy(source = it, title = "", page = 0)) }, each,
                        )
                        Picker(
                            "Level", listOf("all" to "All levels") + index.levels.map { it to it }, page.level,
                            { go(page.copy(level = it, page = 0)) }, each,
                        )
                    }
                }
                Spacer(Modifier.height(Space.md))
                // The button moves under the count when both do not fit on one line.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${count(n)} characters · ${pool.count(bank::known)} unlocked", style = MaterialTheme.typography.titleSmall, color = Ri.c.textPrimary)
                    if (n > 0) {
                        val study = { act { journey.batch(page, bank, model.today(), exams) } }
                        if (home) SecondaryButton("Practise this list", study)
                        else PrimaryButton("Study up to 5", study)
                    }
                }
                Spacer(Modifier.height(Space.md))
                if (n == 0) EmptyState(if (page.source == KanjiSource.DUE) Icons.Filled.CheckCircle else Icons.Filled.Search, journey.emptyText(page))
                Grid(pool.drop(p * KanjiJourney.PER_PAGE).take(KanjiJourney.PER_PAGE)) { k ->
                    Tile(k, index.cue(k), "${index.info(k)?.level} · ${bank.status(k, today)}") { act { journey.choose(page, bank, k) } }
                }
                Spacer(Modifier.height(Space.sm))
                Pager(p, pages, { go(page.copy(page = it)) }) { pool[it * KanjiJourney.PER_PAGE] }
            }
            Spacer(Modifier.height(Space.sm))
            Small("The levels organise examples in this app. They are study suggestions, not official JLPT lists. Includes the repeat mark 々.")
        }
    }
}

/**
 * Tiles in as many columns as fit (two on a phone, more on a tablet or in landscape). Larger text
 * needs wider tiles, so a large font scale gives fewer columns.
 */
@Composable
private fun Grid(keys: List<String>, tile: @Composable (String) -> Unit) {
    val scale = Ri.fontScale.coerceAtLeast(1f)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cols = (maxWidth / (168.dp * scale)).toInt().coerceIn(1, 4)
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            for (row in keys.chunked(cols)) {
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    for (k in row) Column(Modifier.weight(1f).fillMaxHeight()) { tile(k) }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun Tile(k: String, cue: String, meta: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = Radius.md, color = Ri.c.surface2, border = BorderStroke(1.dp, Ri.c.borderStrong),
        modifier = Modifier.fillMaxSize().heightIn(min = 48.dp).semantics { role = Role.Button },
    ) {
        Row(Modifier.padding(Space.md), verticalAlignment = Alignment.CenterVertically) {
            Jp(k, style = Ri.jp.hero)
            Spacer(Modifier.width(Space.md))
            Column(Modifier.weight(1f)) {
                Text(cue, style = MaterialTheme.typography.titleSmall, color = Ri.c.textPrimary)
                Small(meta)
            }
        }
    }
}

/** Japanese and English audio for one of a character's words (`wordMedia`). */
@Composable
private fun WordMedia(model: AppModel, w: VocabWord) {
    val name = if (w.jp == w.k) w.jp else "${w.jp} (${w.k})"
    AudioButton("Japanese", { model.say("kanji-word:${w.jp}:ja", w.k, Lang.JA) }, spoken = "Hear $name in Japanese")
    AudioButton("English", { model.say("kanji-word:${w.jp}:en", w.meaning, Lang.EN) }, spoken = "Hear $name in English")
}

private fun LazyListScope.study(
    model: AppModel, data: WordsData, page: KanjiPage, bank: KanjiBank, today: String, learner: UserState,
    act: (() -> KanjiMove) -> Unit, go: (KanjiPage) -> Unit, onOpenIsland: (String, String?) -> Unit,
) {
    val journey = data.journey
    val index = data.kanji
    val k = page.current ?: return
    val info = index.info(k) ?: return
    val selected = page.word.takeIf { it in info.words.indices } ?: 0
    val w = info.words.getOrNull(selected) ?: return
    val cue = index.cue(k)
    val sameMeaning = cue.trim().equals(w.meaning.trim(), ignoreCase = true)
    val part = journey.sessionPart(page, bank)
    val q = page.q
    if (q != null) {
        item { Column(Narrow.padding(horizontal = Space.gutter)) { Quiz(model, data, page, bank, k, w, q, act, go) } }
        return
    }
    item {
        val known = bank.known(k)
        val others = index.chars(w.jp).filter { it != k }
        Column(Narrow.padding(horizontal = Space.gutter)) {
            RiCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Jp(k, style = MaterialTheme.typography.displaySmall.copy(fontSize = MaterialTheme.typography.displaySmall.fontSize * 1.8f))
                    Spacer(Modifier.width(Space.lg))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Heading(cue, style = MaterialTheme.typography.headlineSmall)
                        if (!sameMeaning && cue.isNotBlank()) {
                            AudioButton("Kanji meaning", { model.say("cue:$k", cue, Lang.EN) })
                        }
                        bank.records[k]?.due?.let { Small("Next review · $it") }
                    }
                }
                Spacer(Modifier.height(Space.lg))
                WordTitle(w.jp, w.k)
                if (!sameMeaning) Body(w.meaning)
                Spacer(Modifier.height(Space.sm))
                Actions { WordMedia(model, w) }
                if (others.isNotEmpty()) {
                    Spacer(Modifier.height(Space.md))
                    Body("Also in this word")
                    Spacer(Modifier.height(Space.sm))
                    Actions { for (ch in others) SecondaryButton("$ch · ${index.cue(ch)}", { act { journey.choose(page, bank, ch) } }) }
                }
                Spacer(Modifier.height(Space.lg))
                Actions {
                    PrimaryButton("Check reading & spelling", { go(journey.check(page, Random)) })
                    if (known) SecondaryButton("Learn again", { act { journey.reset(page, bank, model.today()) } })
                    else SecondaryButton("I know this kanji", { act { journey.markKnown(page, bank, model.today()) } })
                    if (known && part != null) SecondaryButton("Continue set", { act { journey.advance(page, bank) } })
                }
                Spacer(Modifier.height(Space.sm))
                Body(
                    when {
                        !known -> "Both checks unlock this character. Mark it known if you already recognise it."
                        bank.mode == KanjiBank.KANA -> "Unlocked. To see it in study, select Learned kanji."
                        else -> "Unlocked in study. Words with other kanji appear when you know the whole group."
                    },
                    muted = true,
                )
            }
        }
    }
    if (info.words.size > 1) item {
        // Keep the original word indices for journey.choose after removing the featured word.
        val words = info.words.indices.filter { it != selected }
        val pages = (words.size + KanjiJourney.WORDS_PER_PAGE - 1) / KanjiJourney.WORDS_PER_PAGE
        val wp = page.wordPage.coerceIn(0, maxOf(0, pages - 1))
        Column(Narrow.padding(horizontal = Space.gutter)) {
            RiCard {
                Heading("Other words with $k", style = MaterialTheme.typography.titleMedium)
                words.drop(wp * KanjiJourney.WORDS_PER_PAGE).take(KanjiJourney.WORDS_PER_PAGE).forEach { n ->
                    val x = info.words[n]
                    Spacer(Modifier.height(Space.md))
                    HorizontalDivider(color = Ri.c.borderSubtle)
                    Spacer(Modifier.height(Space.md))
                    WordTitle(x.jp, x.k)
                    Body(x.meaning)
                    Spacer(Modifier.height(Space.sm))
                    Actions {
                        WordMedia(model, x)
                        SecondaryButton("Study this word", { act { journey.choose(page, bank, k, n) } }, spoken = "Study ${x.jp} · ${x.k}")
                    }
                }
                Spacer(Modifier.height(Space.sm))
                Pager(wp, pages, { go(page.copy(wordPage = it)) })
            }
        }
    }
    item {
        val lines = info.lines
        val islands = lines.map { it.islandId }.toSet().size
        val pages = (lines.size + KanjiJourney.LINES_PER_PAGE - 1) / KanjiJourney.LINES_PER_PAGE
        val lp = page.linePage.coerceIn(0, maxOf(0, pages - 1))
        Column(Narrow.padding(horizontal = Space.gutter)) {
            RiCard {
                Heading("${count(lines.size)} ${plural(lines.size, "line", "lines")} in $islands ${plural(islands, "island", "islands")}", style = MaterialTheme.typography.titleMedium)
                lines.drop(lp * KanjiJourney.LINES_PER_PAGE).take(KanjiJourney.LINES_PER_PAGE).forEachIndexed { index, s ->
                    val u = data.content.island(s.islandId)
                    Spacer(Modifier.height(Space.md))
                    HorizontalDivider(color = Ri.c.borderSubtle)
                    Spacer(Modifier.height(Space.md))
                    Kicker("${u?.level ?: s.level} · ${u?.name ?: s.islandId} · Line ${s.id.substringAfterLast('-')}")
                    LineText(model, learner, data.content.builtinSentence(s.id)?.asShown() ?: LineShown(s.ttsText, s.kana, s.english, id = s.id, level = s.level), kanji = true, mark = k)
                    EnglishText(s.english, s.id, lineNumber = s.id.substringAfterLast('-').toIntOrNull() ?: (index + 1))
                    Spacer(Modifier.height(Space.sm))
                    Actions {
                        AudioButton("Japanese", { model.sayLine(s.id, Lang.JA) }, spoken = "Hear in Japanese: ${s.english}")
                        AudioButton("English", { model.sayLine(s.id, Lang.EN) }, spoken = "Hear in English: ${s.english}")
                        if (s.islandId in learner.retired) Small("Island set aside", Modifier.padding(vertical = Space.md))
                        else SecondaryButton("Open island", { model.preview.stop(); onOpenIsland(s.islandId, s.id) }, spoken = "Open island of: ${s.english}")
                    }
                }
                if (lines.isEmpty()) Body("This character has no island sentence yet. Use the words above for practice.", muted = true)
                Spacer(Modifier.height(Space.sm))
                Pager(lp, pages, { go(page.copy(linePage = it)) })
                if (info.papers.isNotEmpty()) {
                    Spacer(Modifier.height(Space.sm))
                    Expandable("Found in ${info.papers.size} mock ${plural(info.papers.size, "paper", "papers")}", initiallyOpen = false) {
                        Body("These papers use the character in a question, passage or answer choice. It may be part of a name.")
                        for (l in index.levels) {
                            val ns = info.papers.filter { it.startsWith(l) }.map { it.takeLast(1) }
                            if (ns.isNotEmpty()) Body("$l · ${plural(ns.size, "Paper", "Papers")} ${ns.joinToString(", ")}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Quiz(
    model: AppModel, data: WordsData, page: KanjiPage, bank: KanjiBank, k: String, w: VocabWord, q: KanjiQuestion,
    act: (() -> KanjiMove) -> Unit, go: (KanjiPage) -> Unit,
) {
    val journey = data.journey
    val read = q.step == KanjiStep.READ
    val yes = q.correct
    val part = journey.sessionPart(page, bank)
    val end = part != null && part.at + 1 == part.keys.size
    RiCard {
        Kicker(if (read) "1 · Reading" else "2 · Spelling")
        Heading(if (read) "How do you read this word?" else "Which spelling is right?", Modifier.startsHere("${page.current}/${q.step}", now = !read), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(Space.md))
        Jp(if (read) w.jp else w.k, style = MaterialTheme.typography.displaySmall)
        Body(w.meaning)
        if (!read && !q.answered) {
            Spacer(Modifier.height(Space.sm))
            Actions { WordMedia(model, w) }
        }
        Spacer(Modifier.height(Space.lg))
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            q.options.forEachIndexed { i, v ->
                val mark = when { !q.answered -> Mark.NONE; v == q.answer -> Mark.CORRECT; i == q.choice -> Mark.WRONG; else -> Mark.NONE }
                OptionButton(v, mark, enabled = !q.answered, japanese = true) { act { journey.answer(page, bank, i, model.today()) } }
            }
        }
        if (q.answered) {
            Spacer(Modifier.height(Space.lg))
            HorizontalDivider(color = Ri.c.borderSubtle)
            Spacer(Modifier.height(Space.md))
            Text(
                when {
                    !yes -> "Let’s practise that word again"
                    read -> "Correct. Now pick the spelling."
                    (bank.records[k]?.step ?: 0) >= 2 -> "Remembered on another day"
                    else -> "Character unlocked"
                },
                Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleLarge, color = if (yes) Ri.c.primary else Ri.c.danger,
            )
            if (!(yes && read)) {
                Spacer(Modifier.height(Space.sm))
                Jp("${w.jp}　${w.k} · ${w.meaning}", style = Ri.jp.inline)
                Spacer(Modifier.height(Space.sm))
                Actions { WordMedia(model, w) }
            }
            if (yes && !read) bank.records[k]?.due?.let { Body("Next review · $it") }
            Spacer(Modifier.height(Space.md))
            Actions {
                when {
                    yes && read -> PrimaryButton("Check spelling", { go(journey.spell(page, Random)) })
                    yes -> PrimaryButton(if (end) "Finish set" else if (part != null) "Next character" else "See where it’s used", { act { journey.advance(page, bank) } })
                    else -> PrimaryButton("Review word", { go(page.copy(q = null)) })
                }
                if (!yes && part != null) SecondaryButton("Come back later", { act { journey.advance(page, bank) } })
            }
        }
    }
}
