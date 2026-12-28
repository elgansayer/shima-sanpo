package com.elgansayer.shimasanpo.ui.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.lesson.LessonRules
import com.elgansayer.shimasanpo.core.session.Study
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.Kicker
import com.elgansayer.shimasanpo.ui.PreviewPlayer
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.startsHere
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.Jp
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.asShown
import com.elgansayer.shimasanpo.ui.words.tagged
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Practice questions on [lines]: missing piece, sentence builder, meaning and listening. A round
 * outlives a rotation and a look at another tab, so it is kept as line ids; [source] holds every line
 * it can still ask for once [lines] has changed. [firstRound] is the size of the first round when the
 * learner's own setting does not decide it, and [onward] is offered at the end of a round while there are lines left.
 */
@Composable
fun PracticePanel(
    model: AppModel, s: UserState, lines: List<Sentence>, pool: List<Sentence>, source: List<Sentence> = lines, initialMode: Study.Mode? = null, firstRound: Int? = null,
    onward: @Composable (again: () -> Unit) -> Unit = { again -> PrimaryButton("Start another round", again) },
) {
    val t = Ri.c
    var mode by rememberSaveable { mutableStateOf(initialMode ?: Study.Mode.BLANK) }
    fun draw(size: Int) = lines.map { it.id }.shuffled().take(size)
    var round by rememberSaveable(mode) { mutableStateOf(draw(firstRound ?: roundSize(s))) }
    var at by rememberSaveable(mode) { mutableIntStateOf(0) }
    var chosen by rememberSaveable(mode, at) { mutableStateOf<String?>(null) }
    var laid by rememberSaveable(mode, at) { mutableStateOf(listOf<Int>()) }
    var heard by rememberSaveable(mode, at) { mutableStateOf(false) }
    var hinted by rememberSaveable(mode, at) { mutableStateOf(false) }
    var correct by rememberSaveable(mode) { mutableIntStateOf(0) }
    var missed by rememberSaveable(mode) { mutableStateOf(listOf<String>()) }
    fun start(ids: List<String>) { round = ids; at = 0; correct = 0; missed = emptyList(); chosen = null; laid = emptyList(); heard = false; hinted = false }
    Column(Modifier.padding(Space.gutter).widthIn(max = 860.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.md)) {
        Choices(Study.Mode.entries.map { it to it.label }, mode, { mode = it })
        if (at >= round.size) {
            val pct = if (round.isEmpty()) 0 else (correct * 100.0 / round.size).roundToInt()
            Heading("$pct%", Modifier.startsHere(at, now = at > 0))
            Text("$correct of ${round.size} correct · ${missed.distinct().size} sentences to revisit", style = MaterialTheme.typography.bodyLarge, color = t.textSecondary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                if (lines.isNotEmpty()) onward { start(draw(roundSize(s))) }
                if (missed.isNotEmpty()) SecondaryButton("Review missed", { start(missed.distinct()) })
            }
            return@Column
        }
        val l = source.firstOrNull { it.id == round[at] }
        if (l == null) {
            // Its line was removed meanwhile.
            LaunchedEffect(round, at) { round = round - round[at] }
            return@Column
        }
        // An import can change the line meanwhile, so its words are read from it each time.
        val placed = laid.filter { it in l.tokens.indices }
        val q = remember(l, mode) { Study.question(l, mode, if (mode == Study.Mode.BLANK) source else pool, Random(l.id.hashCode() xor mode.ordinal)) }
        val answered = chosen != null
        fun answer(value: String, ok: Boolean) {
            chosen = value
            if (ok) correct++ else missed = missed + l.id
            model.update { st -> Study.answer(st, l.id, ok, mode, hinted, model.today()) }
        }
        // At a large text size an answer and the next question are off screen, so each comes into view.
        val result = remember { BringIntoViewRequester() }
        LaunchedEffect(answered) { if (answered) result.bringIntoView() }
        Kicker("Question ${at + 1} of ${round.size}", Modifier.startsHere(at))
        RiCard {
            when (mode) {
                Study.Mode.BLANK -> {
                    Text("Choose the missing piece.", color = t.textSecondary)
                    // app.js:554: words joined with the learner's spacing, then 。
                    val gap = if (LessonRules.spacing(s)) " " else ""
                    val prompt = l.tokens.mapIndexed { i, tk -> if (i == l.blankIndex) "•••" else tk.kana }.joinToString(gap) + "。"
                    // TalkBack says "blank" where the dots are, and the rest in Japanese.
                    Jp(prompt, Modifier.clearAndSetSemantics { text = tagged(prompt.replace("•••", " blank ")) }, style = Ri.jp.body)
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
                    LineText(model, s, l.asShown(), tappable = answered)
                    QuietButton("Listen", { model.preview.line(l, Lang.JA) }, icon = Icons.AutoMirrored.Filled.VolumeUp)
                }
                Study.Mode.LISTENING -> {
                    Text("Listen, then choose the meaning.", color = t.textSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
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
            // A placed word keeps its button, so nothing moves under the finger and TalkBack stays where it is.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                for (i in q.tokenOrder) SecondaryButton(l.tokens[i].kana, { laid = placed + i }, enabled = !answered && i !in placed)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                val undo = placed.isNotEmpty() && !answered
                SecondaryButton("Undo", { laid = placed.dropLast(1) }, enabled = undo)
                SecondaryButton("Clear", { laid = emptyList() }, enabled = undo)
                PrimaryButton("Check sentence", {
                    val ok = Study.builderCorrect(l, placed)
                    answer(if (ok) q.correct else "x", ok)
                }, enabled = placed.size == l.tokens.size && !answered)
            }
        } else {
            val locked = mode == Study.Mode.LISTENING && !heard && !hinted
            if (locked) Text("Play the sentence first. The answers open when it has finished.", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
            q.options.forEach { o ->
                val right = answered && o == q.correct
                val wrong = answered && o == chosen && o != q.correct
                SecondaryButton(
                    o + if (right) "  ✓" else if (wrong) "  ✗" else "",
                    {
                        if (answered || locked) return@SecondaryButton
                        answer(o, o == q.correct)
                        if (s.settingBool("autoAudio")) model.preview.line(l, Lang.JA)
                    },
                    Modifier.fillMaxWidth(), enabled = !locked, selected = right, spoken = o,
                    state = if (right) "Correct answer" else if (wrong) "Your answer, incorrect" else null,
                )
            }
        }
        if (answered) Column(Modifier.bringIntoViewRequester(result), verticalArrangement = Arrangement.spacedBy(Space.md)) {
            val ok = chosen == q.correct
            Text(if (ok) "Correct. Nicely connected." else "Not this time. Keep this one, it will get easier.", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = if (ok) t.primary else t.danger, style = MaterialTheme.typography.titleMedium)
            LineText(model, s, l.asShown())
            Text(l.english, style = Ri.english, color = t.textSecondary)
            l.patternNote?.takeIf { it.isNotBlank() }?.let { Text(tagged(it), color = t.textSecondary, style = MaterialTheme.typography.bodyMedium) }
            PrimaryButton(if (at < round.lastIndex) "Next question" else "See the result", { at++ }, Modifier.fillMaxWidth())
        }
    }
}

private fun roundSize(s: UserState): Int = when (s.settingString("practiceRound")) { "5" -> 5; "10" -> 10; "continuous" -> 1000; else -> 2 }
