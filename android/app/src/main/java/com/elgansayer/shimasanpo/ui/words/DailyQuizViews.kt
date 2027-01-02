package com.elgansayer.shimasanpo.ui.words

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.core.words.DailyQuizItem
import com.elgansayer.shimasanpo.core.words.DailyQuizOutcome
import com.elgansayer.shimasanpo.core.words.DailyQuizSummary
import com.elgansayer.shimasanpo.core.words.LineRef
import com.elgansayer.shimasanpo.core.words.VocabWord
import com.elgansayer.shimasanpo.core.words.Vocabulary
import com.elgansayer.shimasanpo.core.words.WordBank
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Check the chosen voice without preparing clips or disturbing the walk player. */
internal suspend fun AppModel.quizAudio(speed: Float): (VocabWord) -> Boolean {
    val key = try {
        withTimeoutOrNull(2_000L) { graph.renderer.keys(Lang.JA, speed) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
    return { word -> key != null && runCatching { key(word.k) }.isSuccess }
}

internal fun quizScore(summary: DailyQuizSummary): String {
    val correct = summary.items.count { it.outcome == DailyQuizOutcome.CORRECT }
    val answered = summary.items.count { it.outcome != DailyQuizOutcome.SKIPPED }
    return if (answered == 0) "No questions scored" else "$correct / $answered correct"
}

internal fun practiceStreak(days: Int) = "$days-day practice streak"

@Composable
internal fun DailyQuizResults(
    model: AppModel, vocab: Vocabulary, summary: DailyQuizSummary, bank: WordBank,
    streak: Int, speed: Float, close: () -> Unit, retryMisses: (() -> Unit)?, retry: (DailyQuizItem) -> Unit,
) {
    val available by produceState<(VocabWord) -> Boolean>({ false }, model, speed) { value = model.quizAudio(speed) }
    val skipped = summary.items.count { it.outcome == DailyQuizOutcome.SKIPPED }
    val level = if (summary.level == "all") "All levels" else summary.level
    val rows = summary.items.sortedBy { it.outcome != DailyQuizOutcome.MISSED }
    Column(Modifier.fillMaxSize()) {
        WordsTopBar("Vocabulary", "Back to word list", close, context = "$level · ${summary.day}")
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(top = Space.sm, bottom = Space.xl),
            verticalArrangement = Arrangement.spacedBy(Space.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Column(Narrow.padding(horizontal = Space.gutter), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                    Heading("Daily word quiz results", style = MaterialTheme.typography.headlineSmall)
                    Body(quizScore(summary))
                    if (skipped > 0) Small("$skipped ${plural(skipped, "question", "questions")} skipped")
                    if (streak > 0) Small(practiceStreak(streak))
                    if (retryMisses != null) SecondaryButton("Retry missed", retryMisses)
                }
            }
            items(rows, key = { it.wordId }) { item ->
                val word = vocab.byId[item.wordId] ?: return@items
                val result = when (item.outcome) {
                    DailyQuizOutcome.CORRECT -> "Correct"
                    DailyQuizOutcome.MISSED -> "Missed"
                    DailyQuizOutcome.SKIPPED -> "Skipped"
                }
                RiCard(Narrow.padding(horizontal = Space.gutter)) {
                    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                        WordTitle(word.jp, word.k)
                        Body(word.meaning)
                        Small("${item.skill.title} · $result")
                        val due = bank.review(word.id, item.skill)?.due
                        Small(if (due != null) "Next review $due" else "No review scheduled")
                        val canReplay = available(word)
                        if (canReplay || item.outcome == DailyQuizOutcome.MISSED) Actions {
                            if (canReplay) AudioButton("Replay", { model.say("quiz-review:${word.id}", word.k, Lang.JA) }, spoken = "Replay ${word.jp}")
                            if (item.outcome == DailyQuizOutcome.MISSED) SecondaryButton("Retry", { retry(item) }, spoken = "Retry ${word.jp}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DailyWordSpotlight(
    model: AppModel, vocab: Vocabulary, bank: WordBank, level: String, today: String,
    onOpenIsland: (String, String?) -> Unit,
) {
    val result by produceState<Pair<VocabWord, LineRef>?>(null, vocab, bank, level, today) {
        value = withContext(Dispatchers.Default) { vocab.wordOfDay(level, bank, today) }
    }
    val (word, example) = result ?: return
    Expandable("Word of the day", initiallyOpen = false, summary = word.jp) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            WordTitle(word.jp, word.k)
            Body(word.meaning)
            Jp(example.ttsText)
            if (example.english.isNotBlank()) Body(example.english)
            SecondaryButton("Open course example", {
                model.preview.stop()
                onOpenIsland(example.islandId, example.id)
            })
        }
    }
}
