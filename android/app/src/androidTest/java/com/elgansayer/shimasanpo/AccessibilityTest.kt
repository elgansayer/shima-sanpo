package com.elgansayer.shimasanpo

import android.content.Context
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.disableAccessibilityChecks
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.core.content.edit
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.ai.AiPrompts
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResultUtils.matchesCheck
import com.google.android.apps.common.testing.accessibility.framework.checks.SpeakableTextPresentCheck
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Opens every kind of screen and runs Google's Accessibility Test Framework on it (names, contrast,
 * touch size, duplicate actions), plus this app's own rules: everything that can be tapped has a
 * name and is at least 48dp each way.
 */
@SdkSuppress(minSdkVersion = 34)
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val graph = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ShimaSanpoApp).graph
    private val libraryPrefs get() = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("library", Context.MODE_PRIVATE)
    private var previousLearn: String? = null
    private var previousMeaning: String? = null
    private val problems = ArrayList<String>()
    // The framework takes a list row cut off by the edge of the screen for one without a name;
    // [check] looks at names itself, from the whole row.
    private val validator = AccessibilityValidator().setRunChecksFromRootView(true).setCaptureScreenshots(true).setSuppressingResultMatcher(matchesCheck(SpeakableTextPresentCheck::class.java))

    @Before fun start() {
        previousLearn = libraryPrefs.getString("learn", null)
        previousMeaning = libraryPrefs.getString("meaning", null)
        runBlocking { graph.prefs.update { it.copy(onboardingDone = false, themeMode = "", textScale = 100) } }
    }

    @After fun restore() {
        libraryPrefs.edit {
            putString("learn", previousLearn)
            putString("meaning", previousMeaning)
        }
        runBlocking { graph.prefs.update { it.copy(themeMode = "", textScale = 100) } }
    }

    @Test fun libraryAndPersonalLessonPass() {
        rule.finishOnboarding()
        rule.onNodeWithText("Settings").performClick()
        check("Settings")
        rule.onNodeWithText("Change learning language").performClick()
        rule.waitFor("Language name or code")
        check("Language picker")
        rule.onNode(hasSetTextAction()).performTextReplacement("es")
        rule.onNodeWithText("Spanish").performClick()
        rule.waitFor("Settings")
        rule.onNodeWithText("Islands").performClick()
        check("Library")
        rule.onAllNodesWithText("Create").onFirst().performClick()
        rule.waitFor("Save")
        check("Personal island editor")
        val name = "En ruta " + System.nanoTime().toString().takeLast(6)
        if (rule.shows("New island")) rule.onNodeWithText("New island").performScrollTo().performClick()
        rule.onNodeWithText("Island name").performScrollTo().performTextReplacement(name)
        // Paste into either an existing pair field or list field; the editor promotes delimiters
        // to list mode and preserves the pasted bilingual lines.
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement("Hola|Hello\nAdiós|Goodbye")
        rule.waitFor("Text | meaning")
        rule.onNodeWithText("Save").performClick()
        rule.waitFor("Start listening")
        rule.waitFor(name)
        rule.onNodeWithText("Start listening").performClick()
        rule.waitFor("Review")
        check("Personal island reader")
        rule.onNodeWithText("Hola").performClick()
        rule.waitFor("Listen · Spanish")
        check("Sentence details")
        rule.onNodeWithText("Close").performClick()
        rule.waitUntil(15_000) { !rule.shows("Listen · Spanish") }
        val reviewAction = hasText("Review") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        rule.onNode(reviewAction).performScrollTo().performClick()
        rule.waitFor("Reveal")
        check("Personal island question")
        rule.onNodeWithText("Reveal").performScrollTo().performClick()
        rule.waitFor("Remembered")
        check("Personal island answer")
        done()
    }

    @Test fun everyScreenPasses() {
        rule.finishOnboarding()
        check("Islands")
        for (link in SETTINGS) {
            rule.openFromSettings(link)
            rule.waitUntil(15_000) { !rule.shows(SETTINGS_ROOT) }
            sweep("Settings, $link")
            rule.onNodeWithContentDescription("Back").performClick()
        }
        rule.waitFor(SETTINGS_ROOT)
        sweep("Settings")
        rule.openTab("Review"); sweep("Review")
        rule.openTab("Progress"); sweep("Progress")
        done()
    }

    @Test fun everyStudyToolPasses() {
        rule.finishOnboarding()
        for (link in STUDY) {
            rule.openFromStudy(link)
            rule.waitUntil(15_000) { !rule.shows(STUDY_HUB) }
            if (link == "Vocabulary") rule.waitFor("Find a word", 30_000)
            sweep("Study, $link")
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        }
        rule.waitFor(STUDY_HUB)
        sweep("Study")
        done()
    }

    @Test fun labHasOneAccessibleControlPerChallengeLevel() {
        rule.finishOnboarding()
        rule.openFromStudy("Lab (optional AI)")
        rule.waitFor("Challenge level")
        val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        for ((_, label) in AiPrompts.LEVEL_CHOICES) {
            val choice = hasText(label) and hasClickAction() and radio
            rule.onAllNodes(choice).assertCountEquals(1)
            rule.onNode(choice).performScrollTo().performClick().assertIsSelected()
        }
        check("Lab challenge level")
        done()
    }

    @Test fun searchAndPagePickerPass() {
        rule.finishOnboarding()
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasContentDescription("Search all islands"))
        rule.onNodeWithContentDescription("Search all islands").performClick()
        rule.waitFor("Search")
        rule.onNode(hasSetTextAction()).performTextInput("coffee")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitFor("I drink coffee at home.", 30_000)
        check("Sentence results")
        rule.onNodeWithContentDescription("Back").performClick()
        rule.waitFor("Your islands")
        rule.openFromStudy("Vocabulary")
        rule.waitFor("Find a word", 30_000)
        val first = hasText("Page 1 of ", substring = true)
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(first)
        rule.onNode(first).performScrollTo().performClick()
        rule.waitFor("Jump to a page")
        check("Page picker")
        done()
    }

    @Test fun readingScreensPassInEveryTheme() {
        rule.finishOnboarding()
        rule.onAllNodesWithText("Island 1").onFirst().performClick()
        rule.waitFor("Play from line 1")
        for (mode in ThemeMode.entries) {
            runBlocking { graph.prefs.update { it.copy(themeMode = mode.key) } }
            rule.waitForIdle()
            check("Lines, ${mode.label}")
        }
        for (tab in listOf("Repeat", "Cards", "Quiz", "Patterns")) {
            rule.onAllNodesWithText(tab).onFirst().performScrollTo().performClick()
            rule.waitForIdle()
            check("Island, $tab")
            if (tab == "Repeat") {
                rule.waitFor("Study choices")
                rule.onNodeWithText("Study choices").performScrollTo().performClick()
                rule.waitFor("Listening stage")
                check("Study choices")
                rule.onNodeWithContentDescription("Close study choices").performClick()
                rule.waitUntil(15_000) { !rule.shows("Listening stage") }
            }
            if (tab == "Patterns") {
                rule.waitFor("Listen to Plain in English")
                for (label in listOf("Listen to Plain in English", "Listen to Polite in English")) {
                    rule.onAllNodes(hasClickAction() and hasText(label)).assertCountEquals(1)
                }
                rule.onNodeWithText("Connected stories").performScrollTo().performClick()
                rule.onNodeWithText("Show English support").performScrollTo().performClick()
                for (label in listOf("Hear sentence 1 in English", "Hear sentence 2 in English")) {
                    rule.onAllNodes(hasClickAction() and hasText(label)).assertCountEquals(1)
                }
            }
        }
        rule.onNodeWithContentDescription("Text and display options").performClick()
        rule.waitFor("Text and display")
        check("Display panel")
        rule.onNodeWithContentDescription("Close").performClick()
        rule.waitUntil(15_000) { !rule.shows("Text and display") }
        rule.onAllNodesWithText("Lines").onFirst().performScrollTo().performClick()
        rule.onNodeWithText("Play from line 1").performScrollTo().performClick()
        rule.waitFor("Sleep timer")
        check("Player")
        rule.onNodeWithText("Sleep timer").performScrollTo().performClick()
        rule.waitFor("When time’s up, the line finishes and your place is saved.")
        assertEquals(0, rule.onAllNodesWithContentDescription("Text and display options").fetchSemanticsNodes().size)
        check("Sleep timer")
        done()
    }

    /** Checks a whole page, one screenful after another. */
    private fun sweep(screen: String) {
        check(screen)
        repeat(6) {
            val before = places()
            rule.onAllNodes(isRoot()).onFirst().performTouchInput { swipeUp(height * 0.75f, height * 0.3f, 400) }
            rule.waitForIdle()
            if (places() == before) return
            check(screen)
        }
    }

    private fun places() = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes().map { it.config[SemanticsProperties.Text].toString() to it.positionInRoot }

    /** Runs the checks on every window that is open, and keeps going so one run lists every problem. */
    private fun check(screen: String) {
        rule.waitForIdle()
        rule.enableAccessibilityChecks(validator)
        val roots = rule.onAllNodes(isRoot())
        for (i in roots.fetchSemanticsNodes().indices) {
            try { roots[i].tryPerformAccessibilityChecks() } catch (e: Throwable) { problems += "$screen: ${e.message}" }
        }
        rule.disableAccessibilityChecks()
        val min = 48 * rule.density.density - 1
        val controls = rule.onAllNodes(androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes()
        controls.map(::named).filter { it.isNotBlank() }.groupingBy { it }.eachCount().filter { it.value > 1 }
            .forEach { (name, n) -> problems += "$screen: $n buttons are called “$name”" }
        for (n in controls) {
            if (named(n).isBlank()) problems += "$screen: a control at ${n.boundsInRoot} has no name"
            val t = n.touchBoundsInRoot
            val whole = n.boundsInRoot.width >= n.size.width && n.boundsInRoot.height >= n.size.height
            if (whole && (t.width < min || t.height < min)) problems += "$screen: “${named(n)}” is only ${(t.width / rule.density.density).toInt()} by ${(t.height / rule.density.density).toInt()} dp"
        }
    }

    private fun named(n: SemanticsNode): String =
        (n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(n.config.getOrNull(SemanticsProperties.EditableText)?.text)).joinToString(" ")

    private fun done() = assertEquals(problems.distinct().joinToString("\n"), 0, problems.size)

    internal companion object {
        val SETTINGS = listOf(
            "Text and size", "Japanese", "Colours", "Practice and reminders", "Playback routine", "AI and translation",
            "Speed and playback", "Offline voices", "Online voices (optional)", "Offline downloads", "Backup & restore", "About",
        )
        val STUDY = listOf(
            "Course journey", "Vocabulary", "Kanji journey", "Exam centre", "Translate and talk", "Native listening",
            "Coach (optional AI)", "Lab (optional AI)", "New personal island",
        )
    }
}
