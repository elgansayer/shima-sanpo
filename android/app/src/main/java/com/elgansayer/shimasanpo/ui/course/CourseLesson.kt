package com.elgansayer.shimasanpo.ui.course

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.course.Act
import com.elgansayer.shimasanpo.core.course.Course
import com.elgansayer.shimasanpo.core.course.CourseUnit
import com.elgansayer.shimasanpo.core.words.JapaneseText
import com.elgansayer.shimasanpo.data.ContentStore
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.Kicker
import com.elgansayer.shimasanpo.ui.MenuItem
import com.elgansayer.shimasanpo.ui.OverflowMenu
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.EnglishText
import com.elgansayer.shimasanpo.ui.words.Expandable
import com.elgansayer.shimasanpo.ui.words.Jp
import com.elgansayer.shimasanpo.ui.words.LineShown
import com.elgansayer.shimasanpo.ui.words.Romaji
import com.elgansayer.shimasanpo.ui.words.asShown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A unit's lines with tokens and grammar notes (loaded off the main thread). */
@Composable
internal fun rememberFullLines(content: ContentStore, unitId: String?): State<Map<String, Sentence>> =
    produceState(emptyMap(), content, unitId) {
        value = if (unitId == null) emptyMap() else withContext(Dispatchers.IO) { content.fullLines(unitId).associateBy { it.id } }
    }

/** The Study card and the lesson slider must describe the same saved section. */
internal fun sectionLabel(stops: List<Int>, part: Int): String {
    val index = part.coerceIn(0, stops.lastIndex)
    return if (index == stops.lastIndex) "Your turn" else "Lines ${stops[index] + 1}–${stops[index + 1]}"
}

/** journey.js:259 `pageLesson()`: one group of lines, or the "Your turn" page. */
internal fun LazyListScope.lessonView(ctl: CourseController, s: UserState, c: Course, writer: Writer, full: Map<String, Sentence>) {
    val book = ctl.book
    val j = ctl.journey
    val u = book.unit(c.unit) ?: return
    val p = c.part.coerceIn(0, book.lastPart(u))
    val end = book.lastPart(u)
    val a = book.stops(u)
    val d = c.memory[u.id]
    val title = if (u.story && p < 3) "pair" else "group"
    val lines = book.lines(u)
    block("lesson-head") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Heading(u.name, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            val kanji = remember(lines, s.kanji) { kanjiLabel(s, lines) }
            OverflowMenu(
                buildList {
                    j.firstFor(s, c, u.id, lines)?.let { first ->
                        add(MenuItem("Play from here") { ctl.act("walk", first) })
                    }
                    add(MenuItem("Listen and repeat") { ctl.act("study", "shadow") })
                    add(MenuItem("Recall cards") { ctl.act("study", "recall") })
                    add(MenuItem("Listening quiz") { ctl.act("study", "practice") })
                    if (kanji != null) add(MenuItem(kanji) { ctl.act("kanji-open") })
                    add(MenuItem(if (c.kanji) "Use my writing setting" else "Show all kanji") { ctl.act("kanji") })
                },
                label = "Lesson options",
            )
        }
        Para(writer.plain(u.description))
        // Use authored section boundaries, including the speaking exercise at the end.
        // Jump once on release so a drag never steps through intermediate lessons.
        if (end > 0) SliderRow(
            "Section", p, 0..end, 1, { sectionLabel(a, it) }, live = false,
        ) { ctl.act("part", it.toString()) }
        ActionGrid { cell ->
            if (p < end) {
                ActButton(Act("Play $title", "audio", "pair", true), ctl, icon = Icons.Filled.Headphones, modifier = cell)
                ActButton(Act("English $title", "audio", "english-pair"), ctl, icon = Icons.AutoMirrored.Filled.VolumeUp, modifier = cell)
            } else {
                ActButton(Act("Play all 15", "audio", "whole", true), ctl, icon = Icons.Filled.Headphones, modifier = cell)
                ActButton(Act("English · all 15", "audio", "english-whole"), ctl, icon = Icons.AutoMirrored.Filled.VolumeUp, modifier = cell)
            }
        }
    }
    if (p == end) {
        item("yours") {
            Card {
                Kicker("Make it yours · Optional")
                Heading(writer.plain(u.prompt))
                Para("Say two connected sentences from memory. Change a detail and try again.")
                ActionGrid { cell ->
                    val said = u.id in c.spoken
                    ActButton(Act(if (said) "Reply practised" else "I said my reply", "speak", u.id), ctl, selected = said, icon = if (said) Icons.Filled.Check else null, modifier = cell)
                    ActButton(Act("Retell & respond", "retell", u.id), ctl, modifier = cell)
                }
            }
        }
        item("check") {
            Card {
                Heading("Can you follow a different situation?")
                Para("One reading question and one listening question. Use the written version if you need it.")
                ActButton(Act("Check my understanding", "unit", u.id, true), ctl, modifier = Modifier.fillMaxWidth())
            }
        }
    } else {
        book.segment(u, p).forEachIndexed { k, line ->
            item("line-${line.id}") { LineCard(ctl, s, c, writer, full[line.id] ?: line, a[p] + k + 1) }
        }
        block("pair-actions") {
            ActGroup(
                listOf(
                    Act("I follow this · " + if (p == end - 1) "Your turn" else "Next group", "follow", u.id, true),
                    Act("Try the check now", "unit", u.id),
                    Act("Check grammar", "grammar-test", u.id),
                    Act("Retell & respond", "retell", u.id),
                ),
                ctl,
            )
        }
    }
    item("concept") { Card { Concept(ctl, s, c, u, writer) } }
    if (d?.due != null) block("next-review") {
        Para("Next review · ${d.due}")
        if (j.reviewDue(c, u, ctl.model.today())) Buttons { ActButton(Act("Review now", if (d.needs) "unit" else "later", u.id), ctl) }
    }
    block("study-links") {
        Small("${j.reached(s, c, u)} / 15 lines covered · ${j.heard(s, u)} heard")
        ActionGrid { cell ->
            WalkButton(ctl, lines.firstOrNull()?.id, "Play from line 1", modifier = cell)
            SkipButton(ctl, c, u.id, u.name, modifier = cell)
        }
        val linked = s.islands.filter { c.links[it.id] == u.id && !j.retired(c, it.id) }
        if (linked.isNotEmpty()) Buttons { for (x in linked) SecondaryButton("Practise · ${x.name}", { ctl.act("choose-island", x.id) }) }
    }
}

/** journey.js:139 `concept(u)`: the grammar focus with its example and a variation. */
@Composable
private fun Concept(ctl: CourseController, s: UserState, c: Course, u: CourseUnit, writer: Writer) {
    val hidden = u.id in c.grammar
    val ex = ctl.book.lines(u).getOrNull(u.focusIndex)
    Expandable((if (hidden) "Grammar set aside" else "Grammar") + " · " + writer.plain(u.grammar), false) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Heading(u.focusTitle, style = MaterialTheme.typography.titleMedium)
            Buttons { ActButton(Act(if (hidden) "Restore grammar" else "I know this grammar", "grammar-known", u.id), ctl, description = (if (hidden) "Restore grammar" else "I know this grammar") + " · ${u.name}") }
            Para(writer.plain(u.focusExplain))
            if (ex != null) {
                JpLine(ctl.model, s, writer, ex.asShown())
                EnglishText(ex.english, ex.id)
                ActionGrid { cell ->
                    ActButton(Act("Japanese", "audio", ex.id), ctl, icon = Icons.AutoMirrored.Filled.VolumeUp, modifier = cell, description = "Hear Japanese example · ${ex.english}")
                    EnglishButton(ctl, ex, modifier = cell, spoken = "Hear example in English: ${ex.english}")
                    ActButton(Act("Check the grammar", "grammar-test", u.id), ctl, modifier = cell, description = "Check the grammar · ${u.name}")
                }
            }
            Heading("Change one detail", style = MaterialTheme.typography.titleSmall)
            Para(writer.plain(u.focusVary))
        }
    }
}

@Composable
private fun LineCard(ctl: CourseController, s: UserState, c: Course, writer: Writer, line: Sentence, number: Int) {
    val j = ctl.journey
    val parked = j.parked(s, line.id)
    val state = when {
        parked -> " · Set aside"
        j.seen(s, c, line) -> " · Covered"
        (s.progress.records[line.id]?.listens ?: 0) > 0 -> " · Heard"
        else -> ""
    } + if (!parked && s.walk.id == line.id && !s.walk.done) " · Audio bookmark" else ""
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Kicker("Line $number$state", Modifier.weight(1f))
            if (!parked) OverflowMenu(
                listOf(
                    MenuItem("Play from here") { ctl.act("walk", line.id) },
                    MenuItem("I know this") { ctl.act("park", line.id) },
                ),
                label = "More for line $number",
            )
        }
        if (parked) {
            if (Ri.display.englishShown) Para(line.english) else JpLine(ctl.model, s, writer, line.asShown())
        } else {
            JpLine(ctl.model, s, writer, line.asShown(), Ri.jp.hero)
            if (s.settingBool("romaji")) Romaji(line.romaji)
            Expandable("Meaning & grammar · line $number", false) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Para(line.english)
                    if (JapaneseText.hasHan(line.ttsText)) Buttons { SecondaryButton("Kanji in this line", { ctl.openKanji(line.ttsText, "Kanji in line $number") }, spoken = "Kanji in this line · line $number") }
                    line.patternNote?.takeIf { it.isNotEmpty() }?.let { Para(writer.plain(it), muted = true) }
                    for (t in line.tokens) Row(horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Jp(t.kana, Modifier.weight(1f), style = Ri.jp.inline)
                        Text(t.meaning, Modifier.weight(1f), style = Ri.english, color = Ri.c.textSecondary)
                    }
                }
            }
        }
        ActionGrid { cell ->
            if (!parked) {
                ActButton(Act("Japanese", "audio", line.id), ctl, icon = Icons.AutoMirrored.Filled.VolumeUp, description = "Japanese · line $number", modifier = cell)
                EnglishButton(ctl, line, modifier = cell)
            } else {
                ActButton(Act("Bring back", "park", line.id), ctl, description = "Bring back · line $number", modifier = cell)
            }
        }
    }
}

/** kanji.js:162 `islandButton`: kanji on this island the learner has unlocked. */
private fun kanjiLabel(s: UserState, lines: List<Sentence>): String? {
    val set = JapaneseText.han(lines.joinToString("") { it.ttsText })
    if (set.isEmpty()) return null
    val bank = com.elgansayer.shimasanpo.core.words.KanjiBank.from(s.kanji)
    val all = JapaneseText.codePoints(set)
    return "Kanji · ${all.count(bank::known)} / ${all.size}"
}

/** journey.js:244 `retell(u)`: say it from memory, then answer a question back. */
internal fun LazyListScope.retellView(ctl: CourseController, s: UserState, c: Course, u: CourseUnit, writer: Writer) {
    val ui = ctl.ui
    val d = c.memory[u.id]
    val set = ctl.book.lines(u).filter { !ctl.journey.parked(s, it.id) }
    block("retell-head") { PageHeading(u.name) }
    item("retell-1") {
        Card {
            Kicker("Step 1 · From memory")
            Heading(writer.plain(u.prompt))
            RetellRecorder(ctl, u.id)
            Para("Say two or three connected sentences out loud. Add one true detail. Use the prompt only if you get stuck.")
            ActionGrid { cell ->
                ActButton(Act("Show examples", "model"), ctl, expanded = ui.model, modifier = cell)
                ActButton(Act("Return to lesson", "open", u.id), ctl, modifier = cell)
            }
            if (ui.model) set.take(3).forEachIndexed { index, line ->
                JpLine(ctl.model, s, writer, line.asShown())
                EnglishText(line.english, line.id, lineNumber = index + 1)
                Buttons { EnglishButton(ctl, line) }
            }
        }
    }
    item("retell-2") {
        Card {
            Kicker("Step 2 · A question back")
            Heading("Listen and answer in your own words")
            ActionGrid { cell ->
                ActButton(Act("Hear the question", "ask", u.id, true), ctl, icon = Icons.AutoMirrored.Filled.VolumeUp, modifier = cell)
                ActButton(Act("Show question", "show-ask"), ctl, expanded = ui.showAsk, modifier = cell)
            }
            if (ui.showAsk) {
                JpLine(ctl.model, s, writer, LineShown(u.follow, u.followKana, u.followEn))
                Expandable("English", false) {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        Para(u.followEn)
                        ActButton(Act("Hear English", "audio", "follow-english"), ctl, icon = Icons.AutoMirrored.Filled.VolumeUp)
                    }
                }
            }
            Para("How did it go? This is your own assessment. Using examples makes this a rehearsal. Your recording stays on this phone until you record another.")
            ActionGrid { cell ->
                ActButton(Act("Needed help", "rating", "help"), ctl, modifier = cell)
                ActButton(Act("Retold it", "rating", "said"), ctl, enabled = !ui.model, modifier = cell)
                ActButton(Act("Also answered the follow-up", "rating", "both"), ctl, enabled = !ui.model && (ui.showAsk || ui.heardAsk), modifier = cell)
            }
            Small("${d?.retells ?: 0} days of independent retelling" + if (d?.active == true) " · Active" else "")
        }
    }
}
