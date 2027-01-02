package com.elgansayer.shimasanpo.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.progress.Progress
import com.elgansayer.shimasanpo.core.session.Study
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.data.ContentStore
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.LevelTag
import com.elgansayer.shimasanpo.ui.Meter
import com.elgansayer.shimasanpo.ui.OtterCard
import com.elgansayer.shimasanpo.ui.Page
import com.elgansayer.shimasanpo.ui.PresetSlider
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.StarOtter
import com.elgansayer.shimasanpo.ui.StatGrid
import com.elgansayer.shimasanpo.ui.line
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.withSetting
import com.elgansayer.shimasanpo.ui.words.EnglishText
import com.elgansayer.shimasanpo.ui.words.Expandable
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.Picker
import com.elgansayer.shimasanpo.ui.words.asShown
import com.elgansayer.shimasanpo.ui.words.plural
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The course opens a listening round in place. Review also lets the learner pick the question type. */
@Composable
internal fun ReviewRound(
    model: AppModel, s: UserState, content: ContentStore, selected: List<String>,
    mode: Study.Mode = Study.Mode.LISTENING, onFinish: () -> Unit,
) {
    val finish = { model.preview.stop(); onFinish() }
    BackHandler(onBack = finish)
    Page("Review", onBack = finish, backLabel = "Finish review") {
        val round by produceState<List<Sentence>?>(null, content, selected, s.customSentences) {
            val ids = selected
            value = withContext(Dispatchers.IO) {
                ids.mapNotNull { id -> content.fullSentence(id) ?: content.line(s, id) }
            }
        }
        val lines = round
        when {
            lines == null -> Text("Getting your sentences…", color = Ri.c.textSecondary)
            lines.isEmpty() -> PrimaryButton("Return to reviews", finish)
            else -> {
                val pool = remember(lines) { lines + content.courseIslands.take(20).flatMap { content.builtinLines(it.id) } }
                PracticePanel(model, s, lines, pool, initialMode = mode, finishReview = finish)
            }
        }
    }
}

@Composable
fun ReviewScreen(model: AppModel, openIsland: (Sentence) -> Unit, openIslands: () -> Unit) {
    val ready by model.ready.collectAsStateWithLifecycle()
    val s by model.learner.collectAsStateWithLifecycle()
    val content = ready?.content ?: return
    val t = Ri.c
    val day = model.today()
    // Keep this round independent of the live due queue. A correct answer can remove its
    // sentence from that queue before the learner has seen the answer or the finish screen.
    var selected by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var mode by rememberSaveable { mutableStateOf(Study.Mode.BLANK) }
    if (selected.isNotEmpty()) {
        ReviewRound(model, s, content, selected, mode) { selected = emptyList() }
        return
    }
    val due = remember(content, s.progress, day, s.customSentences) {
        val ids = s.progress.records.keys.filter { Progress.due(s.progress, it, day) }
        Progress.rank(s.progress, ids, day).mapNotNull { content.line(s, it) }
    }
    Page("Review") {
        if (due.isEmpty()) {
            val started = s.progress.records.isNotEmpty()
            OtterCard(celebrate = started) {
                Heading("No reviews due")
                Text(
                    if (started) "You’re caught up for now." else "Practise on an island. Your reviews will appear here.",
                    color = t.textSecondary, textAlign = TextAlign.Center,
                )
                PrimaryButton("Go to your islands", openIslands, Modifier.fillMaxWidth())
            }
        } else {
            val count = minOf(5, due.size)
            RiCard {
                Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                    Heading(if (due.size == 1) "1 sentence is due" else "${due.size} sentences are due")
                    Picker("Question type", Study.Mode.entries.map { it to it.label }, mode, { mode = it })
                    PrimaryButton(
                        if (count == 1) "Review 1 sentence" else "Review $count sentences",
                        { selected = due.take(count).map { it.id } }, Modifier.fillMaxWidth(),
                    )
                }
            }
            Expandable("Preview due sentences", initiallyOpen = false) {
                LineList(due.take(30)) { l, index ->
                    LineSummary(model, s, l, tappable = false, Modifier.clickable(role = Role.Button, onClickLabel = "Open its island") { openIsland(l) }, lineNumber = index + 1) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = t.textSecondary)
                    }
                }
                if (due.size > 30) Text("Showing the first 30. The rest come up as you review.", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
            }
        }
        val favs = remember(content, s.favorites, s.customSentences) { s.favorites.mapNotNull { content.line(s, it) } }
        Section("Favourites") {
            if (favs.isEmpty()) Text("Tap the star on a line to keep it here.", color = t.textSecondary)
            else {
                var limit by rememberSaveable { mutableIntStateOf(10) }
                LineList(favs.take(limit)) { l, index ->
                    Column {
                        LineSummary(model, s, l, tappable = true, lineNumber = index + 1)
                        FlowRow(Modifier.fillMaxWidth().padding(start = Space.sm, end = Space.sm, bottom = Space.sm)) {
                            QuietButton("Japanese", { model.preview.line(l, Lang.JA) }, icon = Icons.AutoMirrored.Filled.VolumeUp, spoken = "Hear in Japanese: ${l.english}")
                            QuietButton("Open island", { openIsland(l) }, spoken = "Open island of: ${l.english}")
                        }
                    }
                }
                if (limit < favs.size) QuietButton("Show more favourites", { limit += 10 })
            }
        }
        Expandable("How reviews work", initiallyOpen = false) {
            Text(
                "When you answer correctly, a sentence comes back after a day, then a week. Listening alone never marks it as known.",
                style = MaterialTheme.typography.bodyMedium, color = t.textSecondary,
            )
        }
    }
}

/** Lines in one card, divided by hairlines. */
@Composable
private fun LineList(lines: List<Sentence>, row: @Composable (Sentence, Int) -> Unit) {
    RiCard(padding = 0.dp) {
        lines.forEachIndexed { i, l ->
            if (i > 0) HorizontalDivider(color = Ri.c.borderSubtle)
            row(l, i)
        }
    }
}

/** A line and its meaning, with an optional trailing control. Its words open unless the row itself is a button. */
@Composable
private fun LineSummary(
    model: AppModel, s: UserState, l: Sentence, tappable: Boolean, modifier: Modifier = Modifier,
    lineNumber: Int? = null, trailing: @Composable () -> Unit = {},
) {
    Row(modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = Space.card, vertical = Space.md), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            LineText(model, s, l.asShown(), tappable = tappable)
            // Inside a row that is a button, a second button for the English would be hard to reach.
            if (tappable) EnglishText(l.english, "review-" + l.id, lineNumber = lineNumber)
            else if (Ri.display.englishShown) Text(l.english, style = Ri.english, color = Ri.c.textSecondary)
        }
        trailing()
    }
}

@Composable
fun ProgressScreen(model: AppModel, onOpen: (route: String) -> Unit = {}) {
    val ready by model.ready.collectAsStateWithLifecycle()
    val s by model.learner.collectAsStateWithLifecycle()
    val content = ready?.content ?: return
    val t = Ri.c
    val day = model.today()
    val native by model.native.collectAsStateWithLifecycle()
    val goal = s.settingNumber("dailyGoal").toInt()
    val ids = remember(content) { content.contentIds.coreSentenceIds }
    val o = remember(s.progress, s.activity, s.customSentences, day, goal, ids) { Progress.overview(s.progress, s.activity, ids + s.sentences.map { it.id }, day, goal) }
    Page("Progress") {
        val minutesGoal = s.settingString("minutesGoal").toIntOrNull()?.takeIf { it > 0 } ?: native.practice.minutes
        val complete = o.today >= o.goal
        val timeReached = minutesGoal > 0 && o.minutesToday >= minutesGoal
        RiCard {
            Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                        val status = when {
                            complete -> "Sentence goal reached"
                            timeReached -> "Time goal reached"
                            else -> "Today"
                        }
                        Text(status, style = MaterialTheme.typography.labelLarge, color = t.primary)
                        Heading(
                            if (complete) "${o.today} ${plural(o.today, "sentence", "sentences")} today"
                            else "${o.today} of ${o.goal} ${plural(o.goal, "sentence", "sentences")}",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                    if (complete || timeReached) StarOtter(Modifier.size(80.dp))
                }
                val fraction by animateFloatAsState((o.today.toFloat() / o.goal).coerceAtMost(1f), tween(350), label = "Daily goal")
                Meter(fraction)
                Text(
                    when {
                        timeReached -> "${o.minutesToday} minutes today · Goal met"
                        minutesGoal > 0 -> "${o.minutesToday} of $minutesGoal minutes today"
                        else -> "${o.minutesToday} ${plural(o.minutesToday, "minute", "minutes")} today"
                    },
                    style = MaterialTheme.typography.titleMedium, color = t.textPrimary,
                )
                if (minutesGoal > 0) Meter(o.minutesToday.toFloat() / minutesGoal, color = t.blue.fg)
                HorizontalDivider(color = t.borderSubtle)
                val targets = "$goal ${plural(goal, "sentence", "sentences")}" + if (minutesGoal > 0) " · $minutesGoal min" else ""
                Expandable("Edit daily goals", initiallyOpen = false, summary = targets.takeIf { complete || timeReached }) {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
                        PresetSlider("Sentences", goal, listOf(2, 5, 10), Int::toString) { g ->
                            model.update { it.withSetting("dailyGoal", g) }
                        }
                        PresetSlider("Practice time", minutesGoal, listOf(0, 5, 10, 15, 30, 45, 60), { if (it == 0) "Off" else "$it min" }) { g ->
                            model.native { it.copy(practice = it.practice.copy(minutes = g)) }
                            model.update { it.withSetting("minutesGoal", g.toString()) }
                        }
                        Text(
                            "Each sentence counts once a day. Time includes playback, active study and listening you log. You can keep going past your goal or take a day off.",
                            style = MaterialTheme.typography.bodySmall, color = t.textSecondary,
                        )
                    }
                }
            }
        }
        RiCard {
            Heading("Last 7 days", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(Space.md))
            if (o.last7.all { it.second == 0 }) {
                Text("Listen or practise to add a sentence here.", color = t.textSecondary)
            } else {
                WeekChart(o.last7)
            }
        }

        Expandable(
            "Totals", initiallyOpen = false,
            summary = "${o.known} known · ${o.activeDays} active ${plural(o.activeDays, "day", "days")}",
        ) {
            StatGrid(
                listOf(
                    "${o.known}" to "Known lines",
                    "${o.checkedKnown}" to "Known from checks",
                    "${o.parked}" to "Set aside",
                    "${o.listens}" to "Listens",
                    (if (o.attempts > 0) "${Math.round(o.correct * 100.0 / o.attempts)}%" else "–") to "Check accuracy",
                    "${o.activeDays}" to "Active days",
                    "${o.automatic}" to "Said at once",
                ),
            )
            Spacer(Modifier.height(Space.sm))
            Text(
                "“Said at once” counts lines you recalled within three seconds and rated Easy without hints on two different days.",
                style = MaterialTheme.typography.bodySmall, color = t.textSecondary,
            )
        }

        Section("Your study") {
            StudyProgress(model, content, s, day, onOpen)
            Expandable("Island skills and checkpoints", initiallyOpen = false) {
                com.elgansayer.shimasanpo.ui.course.CourseSummary(model) { onOpen("course") }
            }
        }

        Expandable("Course coverage", initiallyOpen = false) {
            val levels = remember(content, s.passes, s.progress) {
                listOf("N5", "N4", "N3", "N2").map { lv ->
                    val lines = content.courseIslands.filter { it.level == lv }.flatMap { content.builtinLines(it.id) }
                    val heard = lines.count { (s.passes[it.id] ?: 0) > 0 || (s.progress.records[it.id]?.listens ?: 0) > 0 }
                    Triple(lv, heard, lines.size)
                }
            }
            Spacer(Modifier.height(Space.sm))
            RiCard {
                levels.forEachIndexed { i, (lv, heard, total) ->
                    if (i > 0) Spacer(Modifier.height(Space.md))
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        LevelTag(lv)
                        Text("$heard / $total heard", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    }
                    Spacer(Modifier.height(Space.xs))
                    Meter(heard.toFloat() / total.coerceAtLeast(1), color = t.level(lv).fg, label = "$lv: $heard of $total lines heard")
                }
            }
        }
    }
}

/** Switch to rows before the weekday labels or counts can be clipped at large text sizes. */
@Composable
private fun WeekChart(days: List<Pair<String, Int>>) {
    val t = Ri.c
    val max = days.maxOf { it.second }.coerceAtLeast(1)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stack = maxWidth < 320.dp || Ri.fontScale > 1.2f || max >= 1000
        if (stack) {
            Column {
                days.forEach { (d, n) ->
                    val (short, long) = dayLabels(d)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 32.dp)
                            .clearAndSetSemantics { contentDescription = "$long, $n ${plural(n, "sentence", "sentences")}" },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(short, Modifier.widthIn(min = 64.dp), color = t.textSecondary, style = MaterialTheme.typography.bodyMedium)
                        Meter(n.toFloat() / max, Modifier.weight(1f).padding(horizontal = Space.sm))
                        Text("$n", Modifier.widthIn(min = 24.dp), color = t.textPrimary, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End)
                    }
                }
            }
        } else {
            Row(Modifier.fillMaxWidth()) {
                days.forEach { (d, n) ->
                    val (short, long) = dayLabels(d)
                    Column(
                        Modifier.weight(1f).clearAndSetSemantics { contentDescription = "$long, $n ${plural(n, "sentence", "sentences")}" },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.xs),
                    ) {
                        Text("$n", style = MaterialTheme.typography.labelLarge, color = t.textPrimary)
                        Box(Modifier.width(20.dp).height(76.dp).clip(CircleShape).background(t.surface3), contentAlignment = Alignment.BottomCenter) {
                            if (n > 0) Box(
                                Modifier.fillMaxWidth().fillMaxHeight(n.toFloat() / max)
                                    .clip(CircleShape).background(t.primary),
                            )
                        }
                        Text(short.substringBefore(' '), style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    }
                }
            }
        }
    }
}

/** "Sun 20" for the chart and "Sunday 20 December" for TalkBack; the ISO date if it does not parse. */
private fun dayLabels(iso: String): Pair<String, String> = runCatching {
    val d = java.time.LocalDate.parse(iso)
    d.format(java.time.format.DateTimeFormatter.ofPattern("EEE d")) to d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM"))
}.getOrElse { iso.takeLast(5) to iso }
