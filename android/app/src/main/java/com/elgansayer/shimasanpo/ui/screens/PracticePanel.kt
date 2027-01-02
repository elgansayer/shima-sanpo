package com.elgansayer.shimasanpo.ui.screens

import com.elgansayer.shimasanpo.ui.startsHere
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.lesson.LessonRules
import com.elgansayer.shimasanpo.core.session.Study
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.AnswerMark
import com.elgansayer.shimasanpo.ui.EmptyNote
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.Kicker
import com.elgansayer.shimasanpo.ui.Meter
import com.elgansayer.shimasanpo.ui.OtterCard
import com.elgansayer.shimasanpo.ui.PreviewPlayer
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.isParked
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.Jp
import com.elgansayer.shimasanpo.ui.words.LineShown
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.Picker
import com.elgansayer.shimasanpo.ui.words.asShown
import com.elgansayer.shimasanpo.ui.words.tagged

@Composable
fun PracticePanel(
    model: AppModel, s: UserState, lines: List<Sentence>, pool: List<Sentence>,
    /** False when [lines] is already the web's `studyDeck` (which keeps parked lines for "All"). */
    excludeParked: Boolean = true,
    initialMode: Study.Mode? = null,
    firstId: String? = null,
    finishReview: (() -> Unit)? = null,
) {
    val t = Ri.c
    val open = remember(lines, s.progress, excludeParked) {
        if (excludeParked) lines.filterNot { s.isParked(it.id) } else lines
    }
    var selectedMode by rememberSaveable { mutableStateOf(initialMode ?: Study.Mode.BLANK) }
    fun newRound(startAt: String? = null): List<String> {
        val ids = open.map { it.id }
        if (finishReview != null) return ids
        val order = if (startAt != null && startAt in ids) listOf(startAt) + (ids - startAt).shuffled() else ids.shuffled()
        return order.take(roundSize(s))
    }
    var roundIds by rememberSaveable(selectedMode) { mutableStateOf(newRound(firstId)) }
    val round = remember(open, roundIds) {
        val byId = open.associateBy { it.id }
        roundIds.mapNotNull(byId::get)
    }
    var at by rememberSaveable(selectedMode) { mutableIntStateOf(0) }
    var correct by rememberSaveable(selectedMode) { mutableIntStateOf(0) }
    var missed by rememberSaveable(selectedMode) { mutableStateOf(listOf<String>()) }
    if (open.isEmpty()) { EmptyNote("This island needs some sentences."); return }
    Column(Modifier.padding(if (finishReview == null) Space.gutter else 0.dp).widthIn(max = 860.dp), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        if (finishReview == null) {
            Picker("Question type", Study.Mode.entries.map { it to it.label }, selectedMode, { selectedMode = it })
        }
        if (at >= round.size) {
            val pct = if (round.isEmpty()) 0 else Math.round(correct * 100.0 / round.size).toInt()
            fun start(ids: List<String>) {
                roundIds = ids
                at = 0
                correct = 0
                missed = emptyList()
            }
            val finish = remember { BringIntoViewRequester() }
            LaunchedEffect(Unit) { finish.bringIntoView() }
            Column(Modifier.bringIntoViewRequester(finish)) {
                OtterCard(celebrate = true) {
                    Heading(if (finishReview != null) "Review complete" else "Round complete")
                    Text("$correct of ${round.size} correct · $pct%", color = t.textSecondary)
                    if (finishReview != null) PrimaryButton("Done", finishReview, Modifier.fillMaxWidth())
                    else PrimaryButton("Start another round", { start(newRound()) }, Modifier.fillMaxWidth())
                    if (missed.isNotEmpty()) {
                        SecondaryButton("Review missed", { start(missed.distinct()) }, Modifier.fillMaxWidth())
                    }
                }
            }
            return@Column
        }
        val l = round[at]
        // A personal line can lack the tokens or distractors needed for a useful blank or builder.
        val mode = when {
            selectedMode == Study.Mode.BLANK && ((l.blankIndex ?: -1) !in l.tokens.indices || l.distractors.isEmpty()) -> Study.Mode.MEANING
            selectedMode == Study.Mode.BUILDER && l.tokens.size < 2 -> Study.Mode.MEANING
            else -> selectedMode
        }
        var chosen by rememberSaveable(selectedMode, l.id) { mutableStateOf<String?>(null) }
        var placed by rememberSaveable(selectedMode, l.id) { mutableStateOf(listOf<Int>()) }
        var heard by rememberSaveable(selectedMode, l.id) { mutableStateOf(false) }
        var hinted by rememberSaveable(selectedMode, l.id) { mutableStateOf(false) }
        val q = remember(l, mode) { Study.question(l, mode, pool, kotlin.random.Random(l.id.hashCode() xor mode.ordinal)) }
        val answer = chosen
        val question = remember { BringIntoViewRequester() }
        LaunchedEffect(at, answer) {
            if (at > 0 || answer != null) question.bringIntoView()
        }
        Kicker("Question ${at + 1} of ${round.size}", Modifier.bringIntoViewRequester(question).startsHere(l.id, now = at > 0))
        if (round.size > 1) {
            val completed = if (answer == null) at else at + 1
            val progress by animateFloatAsState(completed.toFloat() / round.size, tween(300), label = "Practice progress")
            Meter(progress)
        }
        fun isCorrect(value: String) = if (mode == Study.Mode.BUILDER) Study.builderCorrect(l, placed) else value == q.correct
        if (answer != null) {
            AnswerFeedback(model, s, q, mode, answer, isCorrect(answer))
            PrimaryButton(
                if (at + 1 < round.size) "Next" else "See results",
                { model.preview.stop(); at++ }, Modifier.fillMaxWidth(),
            )
            return@Column
        }
        fun submit(value: String) {
            if (chosen != null) return
            chosen = value
            val ok = isCorrect(value)
            if (ok) correct++ else missed = missed + l.id
            model.update { st -> Study.answer(st, l.id, ok, mode, hinted, model.today()) }
            if (mode != Study.Mode.BUILDER && s.settingBool("autoAudio")) model.preview.line(l, Lang.JA)
        }
        RiCard {
            when (mode) {
                Study.Mode.BLANK -> {
                    Text("Choose the missing piece.", color = t.textSecondary)
                    // app.js:554: words joined with the learner's spacing, then 。
                    val gap = if (LessonRules.spacing(s)) " " else ""
                    val prompt = l.tokens.mapIndexed { i, tk -> if (i == l.blankIndex) "•••" else tk.kana }.joinToString(gap) + "。"
                    // TalkBack says "blank" where the dots are.
                    Jp(prompt, Modifier.semantics { contentDescription = prompt.replace("•••", " blank ") }, style = Ri.jp.body)
                    Text(l.english, style = Ri.english, color = t.textSecondary)
                }
                Study.Mode.BUILDER -> {
                    Text("Rebuild the study sentence.", color = t.textSecondary)
                    Text(l.english, style = Ri.english, color = t.textPrimary)
                    val built = placed.joinToString(if (LessonRules.spacing(s)) " " else "") { l.tokens[it].kana }
                    Jp(built.ifEmpty { "…" }, Modifier.semantics { liveRegion = LiveRegionMode.Polite; if (built.isEmpty()) contentDescription = "Nothing placed yet" }, style = Ri.jp.body, color = t.primary)
                }
                Study.Mode.MEANING -> {
                    // Words open only once the question is answered; before that they would give it away.
                    LineText(model, s, l.asShown(), tappable = false)
                    QuietButton("Listen", { model.preview.line(l, Lang.JA) }, icon = Icons.AutoMirrored.Filled.VolumeUp)
                }
                Study.Mode.LISTENING -> {
                    Text("Listen, then choose the meaning.", color = t.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton("Play", {
                            // app.js practice listening: heard (and credited) only once the play completes.
                            model.preview.play("practice-${l.id}", listOf(PreviewPlayer.Part(l.ttsText, Lang.JA, l.id))) { ok -> if (ok) heard = true }
                        }, icon = Icons.AutoMirrored.Filled.VolumeUp)
                        SecondaryButton("Reveal kana hint", { hinted = true }, enabled = !hinted)
                    }
                    if (hinted) Jp(LessonRules.kana(l, LessonRules.spacing(s)), style = Ri.jp.body, color = t.reading)
                }
            }
        }
        if (mode == Study.Mode.BUILDER) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in q.tokenOrder) if (i !in placed) {
                    SecondaryButton(l.tokens[i].kana, { if (i !in placed) placed = placed + i })
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                if (placed.isNotEmpty()) {
                    QuietButton("Undo", { placed = placed.dropLast(1) })
                    QuietButton("Clear", { placed = emptyList() })
                }
                PrimaryButton("Check sentence", {
                    submit(placed.joinToString(" ") { l.tokens[it].kana })
                }, enabled = placed.size == l.tokens.size)
            }
        } else {
            val locked = mode == Study.Mode.LISTENING && !heard && !hinted
            q.options.forEach { option ->
                SecondaryButton(option, { submit(option) }, Modifier.fillMaxWidth(), enabled = !locked)
            }
        }
    }
}

/** Replace the choices with one readable answer. There are no stale buttons to tap twice. */
@Composable
private fun AnswerFeedback(model: AppModel, s: UserState, q: Study.Question, mode: Study.Mode, answer: String, ok: Boolean) {
    val t = Ri.c
    val line = q.sentence
    RiCard(highlighted = ok) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                AnswerMark(ok)
                Text(
                    if (ok) "Correct!" else "Here’s the answer.",
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = if (ok) t.primary else t.textPrimary, style = MaterialTheme.typography.titleMedium,
                )
            }
            if (!ok) {
                if (mode == Study.Mode.BLANK || mode == Study.Mode.BUILDER) {
                    Text("Your answer", color = t.textSecondary)
                    LineText(model, s, LineShown(answer, answer), style = Ri.jp.body, color = t.textSecondary, romaji = false)
                } else Text(tagged("Your answer · $answer"), color = t.textSecondary)
            }
            if (mode == Study.Mode.BLANK) {
                Text("Missing word", color = t.primary, style = MaterialTheme.typography.titleMedium)
                LineText(model, s, LineShown(q.correct, q.correct), style = Ri.jp.body, color = t.primary, romaji = false)
            }
            LineText(model, s, line.asShown())
            Text(line.english, style = Ri.english, color = t.textSecondary)
            line.patternNote?.takeIf { it.isNotBlank() }?.let {
                Text(tagged(it), color = t.textSecondary, style = MaterialTheme.typography.bodyMedium)
            }
            QuietButton("Listen again", { model.preview.line(line, Lang.JA) }, icon = Icons.AutoMirrored.Filled.VolumeUp)
        }
    }
}

private fun roundSize(s: UserState): Int = when (s.settingString("practiceRound")) { "5" -> 5; "10" -> 10; "continuous" -> 1000; else -> 2 }
