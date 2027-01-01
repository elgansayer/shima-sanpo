package com.elgansayer.shimasanpo

import android.content.Context
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.hasScrollAction
import com.elgansayer.shimasanpo.ui.course.CourseData
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.performTextInput
import com.elgansayer.shimasanpo.core.progress.ProgressRecord
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.core.lesson.LessonRules
import com.elgansayer.shimasanpo.core.progress.Progress
import com.elgansayer.shimasanpo.core.words.WordIslands
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

/** Rounds that go on where they were, lines and words kept from any screen, and text sized with two fingers. */
@RunWith(AndroidJUnit4::class)
class LearningFlowTest {
    private val rule = createAndroidComposeRule<MainActivity>()
    private val japaneseCourse = TestRule { next, _ ->
        object : Statement() {
            override fun evaluate() {
                val context = InstrumentationRegistry.getInstrumentation().targetContext
                val library = context.getSharedPreferences("library", Context.MODE_PRIVATE)
                val course = mapOf("ui" to "en", "learn" to "ja", "meaning" to "en")
                val previous = course.keys.associateWith { library.getString(it, null) }
                library.edit().apply { course.forEach { (key, value) -> putString(key, value) } }.commit()
                try {
                    next.evaluate()
                } finally {
                    library.edit().apply {
                        previous.forEach { (key, value) -> if (value == null) remove(key) else putString(key, value) }
                    }.commit()
                }
            }
        }
    }
    @get:Rule val rules: RuleChain = RuleChain.outerRule(japaneseCourse).around(rule)
    private val graph = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ShimaSanpoApp).graph
    private fun state(): UserState = runBlocking { graph.ready.await().repo.state.value }

    @Before fun start(): Unit = runBlocking {
        val learner = LessonRules.withSetting(UserState(), "autoAudio", false)
        graph.ready.await().repo.replaceAll(learner, "test")
        graph.prefs.update { it.copy(onboardingDone = true, display = DisplaySettings(), textScale = 100, examTime = 100) }
    }

    private fun openFirstIsland() {
        rule.waitFor("Your islands", 60_000)
        rule.onAllNodesWithText("Island 1").onFirst().performClick()
        rule.waitFor("Play from line 1")
    }

    private fun tab(name: String) = rule.onAllNodesWithText(name).onFirst().performScrollTo().performClick()

    /** Answers the open practice question with its first option. */
    private fun answer() {
        val below = rule.onNodeWithText("Choose the missing piece.").fetchSemanticsNode().let { it.positionInRoot.y + it.size.height }
        val options = SemanticsMatcher("an answer") { it.config.getOrNull(SemanticsActions.OnClick) != null && it.positionInRoot.y >= below }
        val first = rule.onAllNodes(options).fetchSemanticsNodes().minBy { it.positionInRoot.y }
        rule.runOnUiThread { first.config[SemanticsActions.OnClick].action?.invoke() }
        rule.waitForIdle()
    }

    @Test fun aPracticeRoundGoesOnAfterAnotherTabAndARotation() {
        openFirstIsland()
        tab("Quiz")
        rule.waitFor("Question 1 of 2")
        answer()
        val next = rule.onNodeWithText("Next")
        next.performScrollTo().assertIsDisplayed()
        rule.waitForIdle()
        next.performClick()
        rule.waitFor("Question 2 of 2")
        rule.onNodeWithText("Question 2 of 2").assertIsFocused()
        tab("Lines")
        rule.waitFor("Play from line 1")
        tab("Quiz")
        rule.waitFor("Question 2 of 2")
        rule.activityRule.scenario.recreate()
        rule.waitFor("Question 2 of 2")
        answer()
        val results = rule.onNodeWithText("See results")
        results.performScrollTo().assertIsDisplayed()
        rule.waitForIdle()
        results.performClick()
        rule.waitFor("Start another round")
    }

    @Test fun theRepeatTabOpensWhereItWasLeft() {
        openFirstIsland()
        tab("Repeat")
        repeat(2) { rule.onNodeWithContentDescription("Next sentence").performScrollTo().performClick() }
        val left = runBlocking { graph.ready.await() }.content.let { c -> c.builtinLines(c.courseIslands.first().id) }[2].id
        val screen = "listen:" + state().activeIslandId
        rule.waitUntil(5_000) { runBlocking { graph.prefs.place(screen) } == left }
        // Tapping Islands closes the page for good, as closing the app does.
        rule.openTab("Islands")
        openFirstIsland()
        tab("Repeat")
        val third = SemanticsMatcher("third sentence") {
            it.config.getOrNull(SemanticsProperties.StateDescription)?.startsWith("3 of ") == true
        }
        rule.waitUntil(10_000) { rule.onAllNodes(third).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun aKeyboardOpensTheTabs() {
        rule.waitFor("Your islands", 60_000)
        val keys = InstrumentationRegistry.getInstrumentation()
        fun press(key: Int) {
            for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
                val now = SystemClock.uptimeMillis()
                keys.sendKeySync(KeyEvent(now, now, action, key, 0, KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON))
            }
        }
        press(KeyEvent.KEYCODE_3)
        rule.waitFor(STUDY_HUB)
        press(KeyEvent.KEYCODE_6)
        rule.waitFor(SETTINGS_ROOT)
        press(KeyEvent.KEYCODE_1)
        rule.waitFor("Your islands")
    }

    @Test fun aReviewKeepsItsLinesToTheEnd() {
        val lines = runBlocking { graph.ready.await() }.content.let { c -> c.builtinLines(c.courseIslands.first().id) }.take(3)
        runBlocking {
            graph.ready.await().repo.update { s -> s.copy(progress = lines.fold(s.progress) { p, l -> Progress.recordCheck(p, l.id, false, "2026-01-01", null, null) }) }
        }
        rule.waitFor("Your islands", 60_000)
        rule.openTab("Review")
        rule.waitFor("Review 3 sentences")
        rule.onNodeWithText("Review 3 sentences").performClick()
        for (n in 1..3) {
            rule.waitFor("Question $n of 3")
            answer()
            rule.onNodeWithText(if (n < 3) "Next" else "See results").performScrollTo().performClick()
        }
        rule.waitForIdle()
        assertTrue("the result shows", rule.onAllNodes(SemanticsMatcher("a score") { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.contains("of 3 correct") } }).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun studyChoicesThatHideEverythingCanBeUndone() {
        openFirstIsland()
        runBlocking {
            val ready = graph.ready.await()
            val lines = ready.content.builtinLines(ready.content.courseIslands.first().id)
            ready.repo.update { s ->
                val filtered = LessonRules.withSetting(s, "deckFocus", "review")
                filtered.copy(progress = s.progress.copy(records = s.progress.records + lines.associate {
                    it.id to (s.progress.records[it.id] ?: ProgressRecord()).copy(parked = true)
                }))
            }
        }
        tab("Quiz")
        rule.waitFor("Your study choices hide every line")
        rule.onNodeWithText("Show all lines").performScrollTo().performClick()
        rule.waitFor("Question 1 of 2")
        assertEquals("all", LessonRules.deckFocus(state()))
    }

    @Test fun leavingWithTypedTextAsksFirst() {
        rule.waitFor("Your islands", 60_000)
        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithText("New island").performClick()
        rule.waitFor("Create island")
        rule.onNodeWithText("Island name").performTextInput("Trains")
        rule.onNodeWithContentDescription("Close island builder").performClick()
        rule.waitFor("Leave this screen?")
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Trains").assertExists()
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitFor("Leave this screen?")
        rule.onNodeWithText("Cancel").performClick()
        // The tab the screen was opened from closes it too.
        rule.openTab("Islands")
        rule.waitFor("Leave this screen?")
        rule.onNodeWithText("Discard and leave").performClick()
        rule.waitUntil(5_000) { !rule.shows("Create island") }
    }

    @Test fun theButtonsOfALessonOpenWhatTheySay() {
        rule.waitFor("Your islands", 60_000)
        val ready = runBlocking { graph.ready.await() }
        val unit = ready.content.courseIslands.first().id
        for ((button, tabName) in listOf("Listening quiz" to "Quiz", "Recall cards" to "Cards")) {
            runBlocking { ready.repo.update { s -> CourseData.journey(ready.content).handle(s, "open", unit, "2026-12-28")?.state ?: s } }
            rule.openTab("Study")
            rule.openFromStudy("Course journey")
            rule.waitFor("Course journey")
            rule.waitUntil(30_000) { rule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithContentDescription("Lesson options").performScrollTo().performClick()
            rule.onNodeWithText(button).performClick()
            rule.waitUntil(30_000) { rule.onAllNodes(hasText(tabName) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and isSelected()).fetchSemanticsNodes().isNotEmpty() }
            rule.openTab("Islands")
            rule.waitFor("Your islands")
        }
    }

    @Test fun aWholeLineIsSavedToAnIsland() {
        openFirstIsland()
        rule.onNodeWithContentDescription("More for line 1").performScrollTo().performClick()
        rule.onNodeWithText("Save to an island").performClick()
        rule.waitFor("Islands for this line")
        rule.onNode(hasText("Words island") and hasClickAction()).performClick()
        rule.waitUntil(5_000) { state().sentences.isNotEmpty() }
        val saved = state().sentences.single()
        assertEquals(WordIslands.ID, saved.islandId)
        assertTrue("its words come with it", saved.tokens.size > 1)
        rule.onNodeWithText("Done").performClick()
        rule.waitUntil(5_000) { !rule.shows("Islands for this line") }
    }

    @Test fun wordsOfAnExamQuestionOpenOnceItIsAnswered() {
        rule.waitFor("Your islands", 60_000)
        rule.openFromStudy("Exam centre")
        rule.waitFor("Quick diagnostic")
        rule.onNodeWithText("Practice, paper 1").performScrollTo().performClick()
        rule.waitFor("Flag")
        val opens = SemanticsMatcher("opens a word") { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Look up a word" }
        assertEquals("nothing to look up before the answer", 0, rule.onAllNodes(opens).fetchSemanticsNodes().size)
        rule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).onFirst().performScrollTo().performClick()
        rule.waitUntil(15_000) { rule.onAllNodes(opens).fetchSemanticsNodes().isNotEmpty() }
        // The way on is always in reach, and the app's own tabs have made room for the paper.
        rule.onNodeWithText("Next question").assertIsDisplayed()
        rule.waitUntil(5_000) {
            rule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).fetchSemanticsNodes().isEmpty()
        }
        rule.onAllNodes(opens).onFirst().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        rule.waitFor("In this line", 60_000)
        rule.onNodeWithContentDescription("Next word").performClick()
        rule.waitFor("Hear the word")
        rule.onNodeWithContentDescription("Close").performClick()
        rule.waitUntil(5_000) { !rule.shows("In this line") }
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitFor("Finish and see the result")
        assertTrue("other papers stay closed while an attempt is active", !rule.shows("Practice, paper 1"))
        rule.onNodeWithText("Finish and see the result").performScrollTo().performClick()
        rule.waitFor("Finish paper?")
        rule.onNodeWithText("Finish paper now").performClick()
        rule.waitFor("Review answers")
    }

    @Test fun aTimedPaperGivesTheExtraTimeThatWasChosen() {
        rule.waitFor("Your islands", 60_000)
        rule.openFromStudy("Exam centre")
        rule.waitFor("Quick diagnostic")
        rule.onNodeWithText("Timed mock, paper 1").performScrollTo().performClick()
        rule.waitFor("Start 20 minute section")
        rule.onNodeWithText("150%").performScrollTo().performClick()
        rule.waitFor("Start 30 minute section")
        rule.onNodeWithText("Start 30 minute section").performScrollTo().performClick()
        rule.waitUntil(15_000) { rule.onAllNodes(SemanticsMatcher("the clock") { n -> n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().contains("Time left: about 30 minutes") }).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun twoFingersChangeTheTextSize() {
        rule.waitFor("Your islands", 60_000)
        fun size() = graph.native.value.textScale
        fun spread(from: Float, to: Float) = rule.onAllNodes(isRoot()).onFirst().performTouchInput {
            pinch(center - Offset(from, 0f), center - Offset(to, 0f), center + Offset(from, 0f), center + Offset(to, 0f), 400)
        }
        spread(150f, 220f)
        rule.waitUntil(5_000) { size() > 120 }
        val large = size()
        spread(220f, 160f)
        rule.waitUntil(5_000) { size() < large }
        runBlocking { graph.prefs.update { it.copy(display = it.display.copy(pinch = false), textScale = 100) } }
        rule.waitForIdle()
        spread(150f, 260f)
        rule.waitForIdle()
        assertEquals("switched off", 100, size())
    }
}
