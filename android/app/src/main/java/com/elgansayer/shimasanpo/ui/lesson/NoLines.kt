package com.elgansayer.shimasanpo.ui.lesson

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.runtime.Composable
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.lesson.LessonRules
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.EmptyState

/**
 * Shown by Study, Recall and Practice when there is no line to work on: either the island has none,
 * or the study choices hide them all, and then one button brings them back.
 */
@Composable
internal fun NoLines(model: AppModel, s: UserState, deck: List<Sentence>, onChange: () -> Unit = {}) {
    if (deck.isEmpty()) {
        EmptyState(Icons.Filled.Edit, "This island has no lines yet", body = "Tap a word in any line and save it here, or save a whole line from its menu.")
        return
    }
    val focus = LessonRules.DECK_FOCUS.first { it.first == LessonRules.deckFocus(s) }.second
    val level = LessonRules.LEVELS.firstOrNull { it.first == LessonRules.levelFilter(s) }?.second
    EmptyState(
        Icons.Filled.FilterAltOff, "Your study choices hide every line",
        body = "They are set to " + listOfNotNull(focus, level).joinToString(" and ") { "“$it”" } + ". You can change them in the Listen tab.",
        action = "Show all lines",
        onAction = {
            model.update { LessonRules.withSetting(LessonRules.withSetting(it, "deckFocus", "all"), "levelFilter", "all") }
            onChange()
        },
    )
}
