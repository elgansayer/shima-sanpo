package com.elgansayer.shimasanpo.ui.lesson

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Island
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.lesson.LessonRules
import com.elgansayer.shimasanpo.core.lesson.Stage
import com.elgansayer.shimasanpo.core.progress.Progress
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.EmptyState
import com.elgansayer.shimasanpo.ui.Grow
import com.elgansayer.shimasanpo.ui.Kicker
import com.elgansayer.shimasanpo.ui.LevelTag
import com.elgansayer.shimasanpo.ui.Meter
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.Tag
import com.elgansayer.shimasanpo.ui.isFavourite
import com.elgansayer.shimasanpo.ui.screens.RecordPanel
import com.elgansayer.shimasanpo.ui.screens.kanaOnly
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.toggleFavourite
import com.elgansayer.shimasanpo.ui.words.Expandable
import com.elgansayer.shimasanpo.ui.words.Jp
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.asShown
import com.elgansayer.shimasanpo.ui.words.tagged
import kotlinx.coroutines.launch

/** Session state of the Study tab (the web's `ui.stage`, `ui.index`, `ui.peek`, `ui.word`). */
@Stable
class StudyUi(chosen: Int = 0, index: Int = 0, peek: Boolean = false, word: Int = -1) {
    /** Stage picked in this session (1..3), or 0 to follow the saved `settings.listeningStage`. */
    var chosen by mutableIntStateOf(chosen)
    var index by mutableIntStateOf(index)
    var peek by mutableStateOf(peek)
    /** Selected word chip, or -1. */
    var word by mutableIntStateOf(word)

    /** The web's `ui.stage`: starts from the saved setting; `jump` can change it without saving. */
    fun stage(s: UserState): Int = if (chosen in 1..3) chosen else LessonRules.listeningStage(s)

    companion object {
        val Saver = listSaver<StudyUi, Int>({ listOf(it.chosen, it.index, if (it.peek) 1 else 0, it.word) }, { StudyUi(it[0], it[1], it[2] == 1, it[3]) })
    }
}

@Composable
fun rememberStudyUi(): StudyUi = rememberSaveable(saver = StudyUi.Saver) { StudyUi() }

/** Japanese as shown on the island: kana with the learner's spacing, or the written form. */
fun shown(line: Sentence, s: UserState): String = if (s.kanaOnly()) LessonRules.kana(line, LessonRules.spacing(s)) else line.ttsText

/**
 * The web's Study tab (`shadow`, app.js:535): stage picker, one sentence with English support,
 * the listen-and-repeat loop, "I understand this", difficulty, recording, the word breakdown and
 * the island's line list (`jump`). [deck] is the island's full line list with tokens.
 */
@Composable
fun StudyTab(
    model: AppModel,
    s: UserState,
    island: Island,
    deck: List<Sentence>,
    ui: StudyUi,
    runner: LessonRunner,
    focus: Boolean,
    onDeckChange: () -> Unit,
    onExploreIslands: () -> Unit,
) {
    val t = Ri.c
    val day = model.today()
    val stage = ui.stage(s)
    val list = LessonRules.currentDeck(s, deck, stage, day)
    val at = LessonRules.clamp(ui.index, list.size)
    val line = list.getOrNull(at)
    val latestDeck by rememberUpdatedState(deck)
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    // A slider or step can be visible below a partially hidden sentence. Bring back
    // the prompt on an explicit move, leaving automatic repeats and scrolling alone.
    fun showSentence() {
        if (scroll.value > 0) scope.launch { scroll.animateScrollTo(0) }
    }

    // Accept an absolute index. A retained reference to a relative action must not keep the
    // position from the first composition when a learner alternates the slider and buttons.
    fun seek(index: Int) {
        runner.stop()
        ui.index = index
        ui.word = -1
        ui.peek = false
        showSentence()
    }

    // app.js:536 `shadowLoop`: credit each completed Japanese repeat; stop on the session size.
    fun shadowLoop() {
        if (runner.kind == "shadow") { runner.stop(); return }
        runner.start("shadow") {
            var completed = 0
            while (true) {
                val st = model.learner.value
                val today = model.today()
                val stg = ui.stage(st)
                val cur = LessonRules.currentDeck(st, latestDeck, stg, today)
                val index = LessonRules.clamp(ui.index, cur.size)
                val l = cur.getOrNull(index) ?: break
                for (n in 0 until LessonRules.reps(st)) {
                    status = LessonRules.repLabel(st, n); fraction = 0f
                    if (!speak("study-${l.id}-$n", l.ttsText, Lang.JA)) return@start
                    model.update { LessonRules.heard(it, l.id, LessonRules.touchKind(st), today) }
                    pause(LessonRules.gapMs(st), LessonRules.gapLabel(st))
                }
                completed++
                val a = LessonRules.afterSentence(index, cur.size, completed, LessonRules.sessionSize(st), stg)
                ui.index = a.index
                if (a.stop) { a.toast?.let(model::toast); break }
                ui.word = -1; ui.peek = false
            }
            status = ""; fraction = 0f
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(scroll).padding(Space.gutter),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 860.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            if (line == null) EmptyStudy(stage, ui, runner, model, onExploreIslands)
            else StudyCard(model, s, line, at, list.size, ui, runner, ::seek, ::shadowLoop)
            StudyChoices(
                model, s, stage, onStop = runner::stop,
                onStage = { v ->
                    runner.stop()
                    ui.chosen = v
                    ui.index = 0
                    ui.peek = false
                    ui.word = -1
                    model.update { LessonRules.setStage(it, v) }
                },
                onDeckChange = {
                    runner.stop()
                    ui.index = 0
                    ui.word = -1
                    ui.peek = false
                    onDeckChange()
                },
            )
            if (line != null) {
                DifficultyCard(model, s, line, deck, ui, runner, onDeckChange)
                if (!s.settingBool("inputOnly")) RecordPanel(model, line)
                if (line.tokens.isNotEmpty() || !line.patternNote.isNullOrBlank()) Breakdown(model, line, ui, runner)
            }
            if (!focus) IslandQueue(model, s, deck, line?.id, ui, runner, ::showSentence)
            Spacer(Modifier.height(Space.xl))
        }
    }
}

@Composable
private fun EmptyStudy(stage: Int, ui: StudyUi, runner: LessonRunner, model: AppModel, onExploreIslands: () -> Unit) {
    val known = stage == Stage.KNOWN.value
    val backToStudy: () -> Unit = {
        runner.stop(); ui.chosen = Stage.STUDY.value; ui.index = 0; ui.peek = false
        model.update { LessonRules.setStage(it, Stage.STUDY.value) }
    }
    EmptyState(
        Icons.Filled.Headphones,
        if (known) "A playlist you already understand." else "A little island of your own.",
        body = if (known) "Mark a sentence as known yourself, or pass an unaided listening check on two different days. Previous known marks are kept and labelled."
        else "This filter has no sentences. Show all sentences, change the level, or choose another island.",
        action = if (known) "Return to Study" else "Explore islands",
        onAction = if (known) backToStudy else onExploreIslands,
    )
}

@Composable
private fun StudyCard(
    model: AppModel, s: UserState, line: Sentence, at: Int, size: Int,
    ui: StudyUi, runner: LessonRunner, seek: (Int) -> Unit, play: () -> Unit,
) {
    val t = Ri.c
    val status = Progress.status(s.progress.record(line.id))
    RiCard {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth >= 500.dp) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.lg)) {
                    Column(Modifier.weight(1f)) { StudyLine(model, s, line, ui, runner) }
                    Column(Modifier.weight(1f)) { StudyControls(model, s, line, at, size, runner, seek, play) }
                }
            } else {
                Column {
                    StudyLine(model, s, line, ui, runner)
                    StudyControls(model, s, line, at, size, runner, seek, play)
                }
            }
        }
        QuietButton(if (status.known) status.label else "I understand this without English", {
            model.update { LessonRules.understood(it, line.id, model.today()) }
            model.toast(LessonRules.UNDERSTOOD_TOAST)
        }, Modifier.fillMaxWidth(), icon = Icons.Filled.Check, color = if (status.known) t.primary else t.textSecondary)
    }
}

@Composable
private fun StudyLine(model: AppModel, s: UserState, line: Sentence, ui: StudyUi, runner: LessonRunner) {
    // On a short screen the instruction and favourite button can take up the
    // whole left column at large type sizes. Keep the sentence level with Play.
    val textFirst = Ri.fontScale > 1.3f
    val running = runner.kind == "shadow"
    val stage = ui.stage(s)
    if (!textFirst) StudyLineDetails(model, s, line, runner, stage)
    LineText(model, s, line.asShown(), style = Ri.jp.hero)
    val english = ui.peek || (LessonRules.showEnglish(stage, false) && Ri.display.englishShown)
    if (english) Text(tagged(line.english), color = Ri.c.textSecondary, style = Ri.english)
    else QuietButton("Reveal English", { ui.peek = true }, icon = Icons.Filled.Visibility)
    if (running) Meter(runner.fraction, Modifier.padding(top = Space.sm))
    if (textFirst) StudyLineDetails(model, s, line, runner, stage)
}

@Composable
private fun StudyLineDetails(model: AppModel, s: UserState, line: Sentence, runner: LessonRunner, stage: Int) {
    val fav = s.isFavourite(line.id)
    val running = runner.kind == "shadow"
    val listens = s.passes[line.id] ?: 0
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        LevelTag(line.level)
        Column(Modifier.weight(1f)) {
            Kicker(runner.status.takeIf { running && it.isNotEmpty() } ?: LessonRules.overline(s, stage))
            if (listens > 0) {
                Text(if (listens == 1) "1 listen" else "$listens listens", style = MaterialTheme.typography.labelMedium, color = Ri.c.textSecondary)
            }
        }
        RiIconButton(
            if (fav) "Remove from favourites" else "Add to favourites", if (fav) Icons.Filled.Star else Icons.Filled.StarBorder,
            { model.update { it.toggleFavourite(line.id) } }, tint = Ri.c.warning,
        )
    }
}

@Composable
private fun StudyControls(
    model: AppModel, s: UserState, line: Sentence, at: Int, size: Int,
    runner: LessonRunner, seek: (Int) -> Unit, play: () -> Unit,
) {
    val running = runner.kind == "shadow"
    val transport: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
            if (size > 1) RiIconButton("Previous sentence", Icons.Filled.SkipPrevious, { seek(LessonRules.nav(at, -1, size)) })
            PrimaryButton(
                LessonRules.playLabel(s, running), play,
                Modifier.weight(1f).semantics { stateDescription = if (running) "Playing" else "Stopped" },
                icon = when {
                    Ri.fontScale > 1.5f -> null
                    running -> Icons.Filled.Pause
                    else -> Icons.Filled.PlayArrow
                },
            )
            if (size > 1) RiIconButton("Next sentence", Icons.Filled.SkipNext, { seek(LessonRules.nav(at, 1, size)) })
        }
    }
    if (size > 1) {
        key(size) {
            SliderRow(
                "Sentence", at + 1, 1..size, 1, { "$it of $size" }, live = false, stepControls = transport,
                compactValue = if (Ri.fontScale > 1.3f) { n -> "$n / $size" } else null,
            ) { seek(it - 1) }
        }
    } else transport()
    EqualButtons(Modifier.padding(top = Space.sm)) {
        // Single previews never count as a completed listen.
        QuietButton("Japanese", { model.single(runner, "${line.id}/replay", line.ttsText, Lang.JA) }, icon = Icons.AutoMirrored.Filled.VolumeUp)
        QuietButton("English", { model.single(runner, "${line.id}/en-GB", line.english, Lang.EN) }, icon = Icons.AutoMirrored.Filled.VolumeUp)
    }
}

/** app.js:499 `sentenceDifficulty` and the `difficulty` action (app.js:700-707). */
@Composable
private fun DifficultyCard(model: AppModel, s: UserState, line: Sentence, deck: List<Sentence>, ui: StudyUi, runner: LessonRunner, onDeckChange: () -> Unit) {
    val t = Ri.c
    val record = s.progress.record(line.id)
    val status = Progress.status(record)
    fun choose(value: String) {
        val d = LessonRules.difficulty(s, line.id, value, model.today()) ?: return
        runner.stop()
        model.update { LessonRules.difficulty(it, line.id, value, model.today())?.state ?: it }
        if (d.needsSupport) { ui.chosen = Stage.STUDY.value; ui.peek = true }
        ui.index = LessonRules.clamp(ui.index, LessonRules.currentDeck(d.state, deck, ui.stage(d.state), model.today()).size)
        onDeckChange()
        model.toast(d.toast)
    }
    RiCard {
        Expandable("Does this sentence fit?", initiallyOpen = false, summary = status.label) {
            Text("${status.label}. ${LessonRules.statusReason(s, line.id)}", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
            EqualButtons(Modifier.padding(vertical = Space.sm)) {
                val kept = record.difficulty == "just-right"
                SecondaryButton("Too easy · park it", { choose("easy") })
                SecondaryButton("Keep practising", { choose("restore") }, icon = if (kept) Icons.Filled.Check else null, selected = kept)
                SecondaryButton("Needs support", { choose("hard") })
            }
            Text("Parked sentences leave your learning sessions and stay available in Known only or All. You can bring them back at any time.",
                style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
        }
    }
}

/** app.js:463 `words`: tap a word to hear it (no listening credit) and see its meaning. */
@Composable
private fun Breakdown(model: AppModel, line: Sentence, ui: StudyUi, runner: LessonRunner) {
    val t = Ri.c
    RiCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("A sentence, piece by piece", style = MaterialTheme.typography.titleSmall, color = t.textPrimary, modifier = Modifier.weight(1f).semantics { heading() })
            if (line.tokens.isNotEmpty()) Text("Tap to listen", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
        }
        if (line.tokens.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm), modifier = Modifier.padding(vertical = Space.sm)) {
                line.tokens.forEachIndexed { i, tk ->
                    val on = ui.word == i
                    SecondaryButton(tk.kana, {
                        ui.word = i
                        model.single(runner, "word-${line.id}-$i", tk.tts.ifEmpty { tk.kana }, Lang.JA)
                    }, Modifier.semantics { contentDescription = "${tk.kana} — ${tk.meaning}"; selected = on }, icon = if (on) Icons.Filled.Check else null, selected = on)
                }
            }
            val tk = line.tokens.getOrNull(ui.word)
            if (tk != null) {
                Jp(tk.kana, style = Ri.jp.body)
                Text("${tk.romaji} · ${tk.pos}", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                Text(tk.meaning, style = Ri.english, color = t.textPrimary)
                QuietButton("English", { model.single(runner, "token-${line.id}-${ui.word}", tk.meaning, Lang.EN) }, icon = Icons.AutoMirrored.Filled.VolumeUp)
            } else Text("Tap a word to hear it and explore its meaning.", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
        }
        line.patternNote?.takeIf { it.isNotBlank() }?.let {
            Row(Modifier.padding(top = Space.sm)) {
                Icon(Icons.Filled.AutoAwesome, null, tint = t.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(Space.sm))
                Text(tagged(it), color = t.textSecondary, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** app.js:465 sidebar "On this island": every line of the island, tap to `jump` to it. */
@Composable
private fun IslandQueue(
    model: AppModel, s: UserState, deck: List<Sentence>, currentId: String?, ui: StudyUi, runner: LessonRunner,
    onSelect: () -> Unit,
) {
    val t = Ri.c
    val known = deck.count { LessonRules.known(s, it.id) }
    RiCard(padding = Space.md) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("On this island", style = MaterialTheme.typography.titleSmall, color = t.textPrimary, modifier = Modifier.semantics { heading() })
            Grow()
            Tag("${deck.size}")
        }
        Text("$known / ${deck.size} familiar sentences. Known marks are separate from speaking confidence.", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
        deck.forEachIndexed { i, l ->
            val parked = s.progress.records[l.id]?.parked == true
            val isKnown = LessonRules.known(s, l.id)
            val active = l.id == currentId
            // The sentence being studied has a 2dp edge as well as its fill, so it never rests on colour alone.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(Radius.sm)
                    .then(if (active) Modifier.background(t.surface2).border(2.dp, t.primary, Radius.sm) else Modifier)
                    .clickable(role = Role.Button, onClickLabel = "Study this sentence") {
                        runner.stop()
                        val stage = ui.stage(s)
                        val j = LessonRules.jump(s, deck, l.id, fromStudyTab = true, stage = stage, day = model.today())
                        model.update { LessonRules.jump(it, deck, l.id, true, stage, model.today()).state }
                        ui.chosen = j.stage; ui.index = j.index; ui.word = -1; ui.peek = false
                        onSelect()
                    }
                    .semantics { selected = active; stateDescription = listOfNotNull(if (isKnown) "Known" else null, if (parked) "Parked" else null).joinToString(", ") }
                    .padding(horizontal = Space.sm, vertical = Space.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("%02d".format(i + 1), style = MaterialTheme.typography.labelMedium, color = if (active) t.textPrimary else t.textSecondary, modifier = Modifier.padding(end = Space.md))
                Column(Modifier.weight(1f)) {
                    if (Ri.display.englishShown) Text(l.english, color = t.textPrimary, style = Ri.english)
                    else LineText(model, s, l.asShown(), style = Ri.jp.inline, tappable = false, romaji = false)
                    if (parked) Text("Parked", style = MaterialTheme.typography.labelSmall, color = t.textSecondary)
                }
                if (isKnown) Icon(Icons.Filled.Check, null, tint = t.primary, modifier = Modifier.size(20.dp))
            }
        }
    }
}
