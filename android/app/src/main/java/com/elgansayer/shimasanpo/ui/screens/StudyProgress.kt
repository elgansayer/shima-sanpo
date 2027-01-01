package com.elgansayer.shimasanpo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.backup.WebNormaliser
import com.elgansayer.shimasanpo.core.exams.ExamCentre
import com.elgansayer.shimasanpo.core.exams.PaperBank
import com.elgansayer.shimasanpo.core.progress.ListeningLog
import com.elgansayer.shimasanpo.core.words.KanjiBank
import com.elgansayer.shimasanpo.core.words.WordBank
import com.elgansayer.shimasanpo.data.ContentStore
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.LinkRow
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.Expandable
import com.elgansayer.shimasanpo.ui.words.count
import com.elgansayer.shimasanpo.ui.words.plural
import com.elgansayer.shimasanpo.ui.words.rememberWordsData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class ExamSummary(val current: String?, val recent: List<String>)

/** One useful number or a way to get started. Load the full vocabulary only on request. */
@Composable
internal fun StudyProgress(model: AppModel, content: ContentStore, s: UserState, day: String, onOpen: (String) -> Unit) {
    val t = Ri.c
    val trend = remember(s.listening, day) { ListeningLog.trend(s.listening, day) }
    val kanji = remember(s.kanji, day) { KanjiBank.from(s.kanji).summary(day) }
    val bank = remember(s.dictionary) { WordBank.from(s.dictionary) }
    val exams by produceState<ExamSummary?>(null, s.exams, content, day) {
        value = if (s.exams == WebNormaliser.defaultExams()) ExamSummary(null, emptyList()) else withContext(Dispatchers.IO) {
            val centre = ExamCentre(PaperBank.of(content.papers))
            val saved = centre.load(s.exams, model.graph.clock.nowMs(), day)
            ExamSummary(
                saved.active?.let { "${ExamCentre.label(it)} · In progress" },
                saved.history.take(4).map { run ->
                    val score = centre.score(run)
                    "${ExamCentre.label(run)}\n${run.date} · ${score.yes} / ${run.ids.size} correct"
                },
            )
        }
    }

    RiCard(padding = 0.dp) {
        val listening = if (s.listening.isEmpty()) "Time a video or podcast" else {
            "${trend.sessionsThisWeek} ${plural(trend.sessionsThisWeek, "session", "sessions")} · ${trend.minutesThisWeek} min this week" +
                (trend.recent?.let { " · ${ListeningLog.label(it)}" } ?: "")
        }
        LinkRow("Native listening", listening, Icons.Filled.Headphones, t.blue) { onOpen("listening") }
        HorizontalDivider(color = t.borderSubtle)
        LinkRow(
            "Kanji journey", if (kanji.unlocked == 0 && kanji.due == 0) "Learn up to five characters"
            else "${kanji.unlocked} unlocked · ${kanji.due} due",
            Icons.Filled.Translate, t.violet,
        ) { onOpen("kanji") }
        HorizontalDivider(color = t.borderSubtle)
        val exam = exams
        LinkRow(
            "Exam history", if (exam == null) "Loading results…" else exam.current ?: exam.recent.firstOrNull() ?: "Try a short diagnostic",
            Icons.Filled.School, t.amber,
        ) { onOpen("exams") }
        HorizontalDivider(color = t.borderSubtle)
        val due = remember(bank, day) { bank.rows.keys.count { !bank.parked(it) && bank.anyDue(it, day) } }
        LinkRow(
            "Vocabulary", if (due > 0) "$due ${plural(due, "word", "words")} due" else "Search and practise words",
            Icons.AutoMirrored.Filled.LibraryBooks, t.blue,
        ) { onOpen("dictionary") }
    }
    Expandable("Results by skill", initiallyOpen = false) {
        val words = rememberWordsData(model)
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Heading("Kanji", style = MaterialTheme.typography.titleMedium)
            Text("${kanji.marked} marked by you · ${kanji.retained} checked on separate days", color = t.textSecondary)
            if (!exams?.recent.isNullOrEmpty()) {
                Heading("Recent exams", style = MaterialTheme.typography.titleMedium)
                exams?.recent?.forEach { Text(it, color = t.textSecondary) }
            }
            Heading("Vocabulary", style = MaterialTheme.typography.titleMedium)
            if (words == null) Text("Loading words…", color = t.textSecondary) else {
                val summary = remember(words, bank) { words.vocab.summary(bank) }
                Text("${count(summary.entries)} entries · ${summary.setAside} set aside", color = t.textSecondary)
                summary.checked.forEach { (skill, n) ->
                    Text("${skill.title} · $n checked on separate days", color = t.textSecondary)
                }
            }
        }
    }
}
