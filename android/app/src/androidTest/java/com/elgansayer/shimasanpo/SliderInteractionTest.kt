package com.elgansayer.shimasanpo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipe
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.elgansayer.shimasanpo.ui.SliderRow
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SliderInteractionTest {
    @get:Rule val rule = createComposeRule()

    private val drafts = mutableListOf<Int>()
    private val commits = mutableListOf<Int>()
    private val ticks = mutableListOf<HapticFeedbackType>()
    private val feedback = object : HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
            ticks += hapticFeedbackType
        }
    }

    @Composable
    private fun WithFeedback(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalHapticFeedback provides feedback) { ShimaSanpoTheme(content = content) }
    }

    private fun duration() {
        var value by mutableStateOf(5)
        rule.setContent {
            WithFeedback {
                SliderRow("Duration", value, 5..60, 5, { "$it min" }, live = false, onDraft = { drafts += it }) {
                    value = it
                    commits += it
                }
            }
        }
    }

    @Test fun dragPreviewsSeveralStopsAndCommitsOnlyOnRelease() {
        duration()
        rule.onNodeWithContentDescription("Duration").performTouchInput {
            // The semantics bounds extend beyond the slider. Start on the thumb inside the track.
            swipe(percentOffset(.08f, .5f), centerRight, durationMillis = 600)
        }
        rule.waitForIdle()
        assertTrue("Drag previewed $drafts, committed $commits", drafts.distinct().size > 1)
        assertEquals("Drag previewed $drafts", listOf(60), commits)
        rule.onNodeWithText("60 min").assertExists()
        assertEquals(drafts.map { HapticFeedbackType.SegmentTick }, ticks)
    }

    @Test fun rightArrowCommitsExactlyOneStep() {
        duration()
        rule.onNodeWithContentDescription("Duration")
            .performSemanticsAction(SemanticsActions.RequestFocus)
            .performKeyInput { pressKey(Key.DirectionRight) }
        rule.onNodeWithText("10 min").assertExists()
        assertEquals(listOf(10), commits)
    }

    @Test fun aShorterLessonNeverLooksUpTheOldSection() {
        var story by mutableStateOf(true)
        rule.setContent {
            WithFeedback {
                val sections = if (story) List(7) { "Story $it" } else List(6) { "Lesson $it" }
                SliderRow("Section", if (story) 6 else 0, sections.indices, 1, sections::get, live = false) {
                    commits += it
                }
            }
        }
        rule.onNodeWithText("Story 6").assertExists()
        rule.runOnIdle { story = false }
        rule.onNodeWithText("Lesson 0").assertExists()
        assertTrue(commits.isEmpty())
        assertTrue(ticks.isEmpty())
    }
}
