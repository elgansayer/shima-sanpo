package com.elgansayer.shimasanpo.explain

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.input.key.Key
import com.elgansayer.shimasanpo.core.ai.ExplanationPoint
import com.elgansayer.shimasanpo.core.ai.SentenceExplanation
import com.elgansayer.shimasanpo.core.analysis.AnalysisSpan
import com.elgansayer.shimasanpo.core.analysis.GlossSource
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SentenceExplainPanelTest {
    @get:Rule val rule = createComposeRule()
    private val base = SentenceExplanation("When you get home, call me, okay?", "A time condition followed by a request.", listOf(ExplanationPoint("たら", "Here this means when.", 2, 4), ExplanationPoint("して", "A request form.", 6, 8)))

    @Test fun grammarAndWordDetailsAreAccessibleAndCloseReturnsThroughCallback() {
        var closed = false
        rule.setContent { ShimaSanpoTheme { SentenceExplainPanel("帰ったら電話してね。", "ja", "en", null, listOf(AnalysisSpan(2, 4, "たら", meaning = "if; when", source = GlossSource.RULE, grammarPhrase = true)), true, { _, _, _, _ -> base }, {}, { _, _ -> }, {}, { _, _ -> }, {}, { closed = true }) } }
        rule.onNodeWithContentDescription("たら, meaning if; when, grammar phrase").assertHasClickAction()
        rule.onNodeWithContentDescription("たら, meaning if; when, grammar phrase").performClick()
        rule.onNodeWithContentDescription("たら, meaning if; when, grammar phrase").performKeyInput { pressKey(Key.Enter) }
        rule.onNodeWithText("Word details").assertExists()
        rule.onNodeWithText("Grammar guide").assertExists()
        rule.onNodeWithText("Close").performClick()
        rule.runOnIdle { assertTrue(closed) }
    }

    @Test fun providerFailureCanRetryAndSuggestedMeaningIsEditable() {
        var calls by mutableIntStateOf(0)
        var suggested = ""
        rule.setContent { ShimaSanpoTheme { SentenceExplainPanel("帰ったら電話してね。", "ja", "fr", null, emptyList(), true, { _, _, _, _ -> calls++; if (calls == 1) error("No connection. Try again.") else base }, { suggested = it }, { _, _ -> }, {}, { _, _ -> }, {}, {}, bulkLineCount = 3, onExplainAll = { assertEquals(3, it); base }) } }
        rule.onNodeWithText("Explain sentence").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("No connection. Try again.").assertExists()
        rule.onNodeWithText("Explain sentence").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("When you get home, call me, okay?").assertExists()
        rule.onNodeWithText("Use suggested meaning").performClick()
        rule.onAllNodes(hasSetTextAction())[0].performTextReplacement("I will call after I arrive.")
        rule.runOnIdle { assertEquals("When you get home, call me, okay?", suggested); assertEquals(2, calls) }
        rule.onNodeWithText("Explain all 3 lines").performClick()
    }

    @Test fun editedSentenceCancelsInflightExplanationAndDropsStaleReply() {
        var source by mutableStateOf("帰ったら電話してね。")
        var began by mutableStateOf(false)
        val pending = CompletableDeferred<SentenceExplanation>()
        rule.setContent {
            ShimaSanpoTheme {
                Column {
                    androidx.compose.material3.Text(source)
                    SentenceExplainPanel(source, "ja", "en", null, emptyList(), true, { _, _, _, _ -> began = true; pending.await() }, {}, { _, _ -> }, {}, { _, _ -> }, {}, {})
                }
            }
        }
        rule.onNodeWithText("Explain sentence").performClick()
        rule.waitUntil(2000) { began }
        rule.runOnIdle { source = "帰ったら電話して。" }
        pending.complete(base)
        rule.waitForIdle()
        rule.onNodeWithText("When you get home, call me, okay?").assertDoesNotExist()
        rule.onAllNodesWithText("帰ったら電話して。", substring = true).assertCountEquals(2)
    }

    @Test fun cancelControlStopsAnInFlightExplanation() {
        val pending = CompletableDeferred<SentenceExplanation>()
        var cancelled by mutableStateOf(false)
        rule.setContent {
            ShimaSanpoTheme {
                SentenceExplainPanel("帰ったら電話してね。", "ja", "en", null, emptyList(), true, { _, _, _, _ ->
                    try { pending.await() } catch (cancel: CancellationException) { cancelled = true; throw cancel }
                }, {}, { _, _ -> }, {}, { _, _ -> }, {}, {})
            }
        }
        rule.onNodeWithText("Explain sentence").performClick()
        rule.onNodeWithText("Cancel").performClick()
        rule.waitForIdle()
        rule.runOnIdle { assertTrue(cancelled) }
        rule.onNodeWithText("Explain sentence").assertExists()
    }

    @Test fun explicitBulkShowsSelectedLineResultWithoutRepeatingSingleRequest() {
        var singleCalls by mutableIntStateOf(0)
        var bulkCalls by mutableIntStateOf(0)
        val selected = SentenceExplanation("Selected line explanation", "The selected line is cached.", emptyList())
        rule.setContent {
            ShimaSanpoTheme {
                SentenceExplainPanel(
                    sentence = "帰ったら電話してね。", studyLanguage = "ja", meaningLanguage = "en",
                    suppliedMeaning = null, spans = emptyList(), translationVisible = true,
                    explain = { _, _, _, _ -> singleCalls++; base },
                    onMeaningSuggested = {}, onStarWord = { _, _ -> }, onFindOccurrences = {},
                    onAddExample = { _, _ -> }, onPlayExample = {}, onDismiss = {},
                    bulkLineCount = 3,
                    onExplainAll = { count -> assertEquals(3, count); bulkCalls++; selected },
                )
            }
        }
        rule.onNodeWithText("Explain all 3 lines").performClick()
        rule.waitUntil(2_000) { bulkCalls == 1 }
        rule.onNodeWithText("Selected line explanation").assertExists()
        rule.runOnIdle { assertEquals(0, singleCalls) }
    }

    @Test fun hiddenTranslationsHideDictionaryAndSentenceMeanings() {
        rule.setContent { ShimaSanpoTheme { SentenceExplainPanel("駅へ行きます。", "ja", "en", null, listOf(AnalysisSpan(0, 1, "駅", reading = "えき", meaning = "station", source = GlossSource.DICTIONARY)), false, { _, _, _, _ -> base }, {}, { _, _ -> }, {}, { _, _ -> }, {}, {}) } }
        rule.onNodeWithContentDescription("駅, reading えき").assertExists()
        rule.onNodeWithText("station").assertDoesNotExist()
        rule.onNodeWithText("Meaning (editable)").assertDoesNotExist()
    }

    @Test fun englishOnlyDictionaryGlossDoesNotPretendToBeFrench() {
        val entry = com.elgansayer.shimasanpo.core.analysis.DictionaryEntry("駅", "えき", listOf("station"), language = "en")
        rule.setContent { ShimaSanpoTheme { SentenceExplainPanel("駅へ行きます。", "ja", "fr", null, listOf(AnalysisSpan(0, 1, "駅", reading = "えき", meaning = "station", source = GlossSource.DICTIONARY, entry = entry)), true, { _, _, _, _ -> base }, {}, { _, _ -> }, {}, { _, _ -> }, {}, {}) } }
        rule.onNodeWithContentDescription("駅, reading えき").performClick()
        rule.onNodeWithText("station").assertDoesNotExist()
        rule.onNodeWithText("Dictionary entry").assertExists()
    }
}
