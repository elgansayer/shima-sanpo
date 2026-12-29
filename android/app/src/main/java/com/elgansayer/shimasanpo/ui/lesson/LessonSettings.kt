package com.elgansayer.shimasanpo.ui.lesson

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.lesson.LessonRules
import com.elgansayer.shimasanpo.core.lesson.Stage
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.LinkRow
import com.elgansayer.shimasanpo.ui.PresetSlider
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiIconButton
import com.elgansayer.shimasanpo.ui.RiSheet
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.SpeedSlider
import com.elgansayer.shimasanpo.ui.Toggle
import com.elgansayer.shimasanpo.ui.secondsLabel
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.Picker
import kotlin.math.roundToInt

/**
 * Island session settings use the same keys as the web backup. The listen-only switch
 * affects Study, so it belongs beside the sentence set and session size.
 */
@Composable
fun LessonSettingsSection(model: AppModel) {
    val s by model.learner.collectAsStateWithLifecycle()
    val t = Ri.c
    RiCard {
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Text("Island lessons", style = MaterialTheme.typography.titleSmall, color = t.textPrimary, modifier = Modifier.semantics { heading() })
            Text("Sentence set", color = t.textPrimary)
            Choices(LessonRules.DECK_FOCUS, LessonRules.deckFocus(s), { v -> model.update { LessonRules.withDeckSetting(it, "deckFocus", v) } }, Modifier.semantics { selectableGroup() })
            SessionSize(model, s)
            Text(
                "Session size sets how many sentences you repeat or answer on cards. " +
                    "Parked lines are still available in Known only and All.",
                style = MaterialTheme.typography.bodyMedium, color = t.textSecondary,
            )
            JustListen(model, s)
        }
    }
}

@Composable
private fun JustListen(model: AppModel, s: UserState, onStop: () -> Unit = {}) {
    Toggle("Just listen", s.settingBool("inputOnly"), help = "Hear each sentence once and hide the recorder.") { on ->
        onStop()
        model.update { LessonRules.withSetting(it, "inputOnly", on) }
    }
}

/** A new deck restarts the session. Switching to listening keeps the current sentence. */
@Composable
private fun LearningControls(model: AppModel, s: UserState, onDeckChange: () -> Unit, onStop: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        SessionSize(model, s, onDeckChange)
        Picker("Sentence set", LessonRules.DECK_FOCUS, LessonRules.deckFocus(s), { v ->
            model.update { LessonRules.withDeckSetting(it, "deckFocus", v) }; onDeckChange()
        }, Modifier.fillMaxWidth())
        Picker("Level", LessonRules.LEVELS, LessonRules.levelFilter(s), { v ->
            model.update { LessonRules.withDeckSetting(it, "levelFilter", v) }; onDeckChange()
        }, Modifier.fillMaxWidth())
        JustListen(model, s, onStop)
    }
}

@Composable
private fun SessionSize(model: AppModel, s: UserState, onDeckChange: () -> Unit = {}) {
    val options = LessonRules.SESSION_SIZE
    PresetSlider("Session size", LessonRules.sessionSize(s), options.map { it.first }, { key ->
        options.first { it.first == key }.second
    }) { value ->
        model.update { LessonRules.withDeckSetting(it, "sessionSize", value) }
        onDeckChange()
    }
}

/** The current sentence stays in front. Only a committed change interrupts a running loop. */
@Composable
internal fun StudyChoices(
    model: AppModel, s: UserState, stage: Int, onStop: () -> Unit, onStage: (Int) -> Unit, onDeckChange: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val inputOnly = s.settingBool("inputOnly")
    val speed = s.settingNumber("speed")
    val speedLabel = "${(speed * 100).roundToInt()}%"
    val session = LessonRules.SESSION_SIZE.first { it.first == LessonRules.sessionSize(s) }.second
    val mode = if (inputOnly) "Just listen" else Stage.of(stage).label
    RiCard(padding = 0.dp) {
        LinkRow("Study choices", "$mode · $session · $speedLabel", Icons.Filled.Tune, Ri.c.blue) { open = true }
    }
    if (!open) return
    fun change(key: String, value: Number) {
        onStop()
        model.update { LessonRules.withSetting(it, key, value) }
    }
    RiSheet({ open = false }, Ri.c.bg) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(Space.gutter),
            verticalArrangement = Arrangement.spacedBy(Space.md),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Heading("Study choices", Modifier.weight(1f))
                RiIconButton("Close study choices", Icons.Filled.Close, { open = false })
            }
            RiCard {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    SpeedSlider(speed) { change("speed", it) }
                    if (inputOnly) {
                        Text("Each sentence plays once while Just listen is on.", color = Ri.c.textSecondary)
                    } else {
                        SliderRow("Japanese plays", LessonRules.reps(s), 1..5, 1, Int::toString, live = false) {
                            change("shadowReps", it)
                        }
                        PresetSlider("Your speaking time", LessonRules.gapMs(s), (0..4000 step 500).toList(), {
                            if (it == 0) "Speak along" else secondsLabel(it)
                        }) { change("shadowGap", it) }
                    }
                }
            }
            StagePicker(stage, onStage)
            LearningControls(model, s, onDeckChange, onStop)
            PrimaryButton("Done", { open = false }, Modifier.fillMaxWidth())
        }
    }
}

/** app.js:467 `stagePicker`: Study / Listen / Known only, a single choice saved as `listeningStage`. */
@Composable
fun StagePicker(stage: Int, onStage: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text("Listening stage", style = MaterialTheme.typography.labelLarge, color = Ri.c.textSecondary)
        Choices(Stage.entries.map { it.value to "${it.value} · ${it.label}" }, stage, onStage, Modifier.semantics { selectableGroup() })
    }
}

/** Above this font scale, [EqualButtons] always stack. */
private const val SIDE_BY_SIDE_MAX_FONT_SCALE = 1.3f

/**
 * Two or three related buttons at equal width, in a column of bounded width. They sit side by side
 * when every label fits its share on one line; otherwise, and always above a 1.3 font scale, they
 * stack full width, so no label is squeezed or broken mid-word.
 */
@Composable
internal fun EqualButtons(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val stack = Ri.fontScale > SIDE_BY_SIDE_MAX_FONT_SCALE
    Layout(content, modifier.fillMaxWidth()) { items, constraints ->
        val gap = Space.sm.roundToPx()
        val width = constraints.maxWidth
        val share = if (items.isEmpty()) width else (width - gap * (items.size - 1)) / items.size
        val side = !stack && items.all { it.maxIntrinsicWidth(Constraints.Infinity) <= share }
        val each = if (side) share else width
        val placed = items.map { it.measure(Constraints(minWidth = each, maxWidth = each, maxHeight = constraints.maxHeight)) }
        val gaps = gap * (placed.size - 1).coerceAtLeast(0)
        val height = if (side) placed.maxOfOrNull { it.height } ?: 0 else placed.sumOf { it.height } + gaps
        layout(width, height) {
            var x = 0
            var y = 0
            for (p in placed) {
                p.place(x, y)
                if (side) x += each + gap else y += p.height + gap
            }
        }
    }
}
