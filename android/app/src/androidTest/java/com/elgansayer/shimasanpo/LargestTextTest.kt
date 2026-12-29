package com.elgansayer.shimasanpo

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * With app text at its largest, every control is either whole on the screen or inside something that
 * scrolls. A page that forgets to scroll hides its last buttons, which no contrast or name check sees.
 */
@RunWith(AndroidJUnit4::class)
class LargestTextTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val graph = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ShimaSanpoApp).graph
    private val problems = LinkedHashSet<String>()

    @Before fun start() { runBlocking { graph.prefs.update { it.copy(onboardingDone = false, textScale = 200) } } }

    @After fun restore() { runBlocking { graph.prefs.update { it.copy(textScale = 100) } } }

    @Test fun everyLessonControlCanBeReached() {
        rule.finishOnboarding()
        check("Islands")
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Island 1"))
        rule.onAllNodesWithText("Island 1").onFirst().performClick()
        rule.waitFor("Play from line 1")
        check("Lines")
        for (tab in listOf("Repeat", "Cards", "Patterns", "Quiz")) {
            rule.onAllNodesWithText(tab).onFirst().performScrollTo().performClick()
            check(tab)
        }
        for (mode in listOf("Builder", "Listening", "Meaning")) {
            rule.onNodeWithText("Question type").performScrollTo().performClick()
            rule.waitFor(mode)
            rule.onNodeWithText(mode).performScrollTo().performClick()
            check("Practice, $mode")
        }
        // The answer that is right does not matter: both show the result and the way on.
        rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().last { inScroll(it) }.let { n -> rule.runOnUiThread { n.config[SemanticsActions.OnClick].action?.invoke() } }
        rule.waitFor("Next")
        check("Practice, answered")
        rule.onNodeWithText("Next").performScrollTo().performClick()
        rule.waitFor("Question 2 of 2")
        rule.onNodeWithContentDescription("Text and display options").performClick()
        rule.waitFor("Text and display")
        check("Display panel")
        done()
    }

    /** The full button can fit even when its last few letters are outside the label. */
    @Test fun tabLabelsFitEachButton() {
        rule.finishOnboarding()
        for (label in listOf("Islands", "Study", "Review", "Progress", "Settings")) {
            val results = mutableListOf<TextLayoutResult>()
            rule.onNodeWithText(label, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            val text = results.single()
            // The last visible glyph can fit while the rest of the word is cut off.
            // Compare the intrinsic width of the complete label with its own button.
            val tab = rule.onNode(hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            val width = tab.fetchSemanticsNode().boundsInRoot.width
            val line = text.multiParagraph.maxIntrinsicWidth
            if (line > width + 1 || text.lineCount != 1 || text.isLineEllipsized(0) || text.getLineEnd(0) < label.length) {
                problems += "Tab label “$label” is ${line}px wide in a ${width}px button"
            }
        }
        done()
    }

    @Test fun everyToolAndSettingCanBeReached() {
        rule.finishOnboarding()
        for (link in AccessibilityTest.STUDY) {
            rule.openFromStudy(link)
            rule.waitUntil(15_000) { !rule.shows(STUDY_HUB) }
            check(link)
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        }
        for (link in AccessibilityTest.SETTINGS) {
            rule.openFromSettings(link)
            rule.waitUntil(15_000) { !rule.shows(SETTINGS_ROOT) }
            check(link)
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        }
        for (tab in listOf("Review", "Progress")) { rule.openTab(tab); check(tab) }
        done()
    }

    private fun inScroll(n: SemanticsNode) = generateSequence(n.parent) { it.parent }.any { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) != null }

    private fun check(screen: String) {
        rule.waitForIdle()
        for (n in rule.onAllNodes(hasClickAction()).fetchSemanticsNodes()) {
            if (generateSequence(n.parent) { it.parent }.any { it.config.getOrNull(SemanticsActions.ScrollBy) != null }) continue
            val name = (n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ")
            val cut = n.boundsInRoot.height < n.size.height - 1 || n.boundsInRoot.width < n.size.width - 1
            // A column with no room left squeezes what is below instead of cutting it.
            if (cut || n.size.height < 24 * rule.density.density) problems += "$screen: “$name” is cut off and nothing scrolls to it"
        }
    }

    private fun done() = assertEquals(problems.joinToString("\n"), 0, problems.size)
}
