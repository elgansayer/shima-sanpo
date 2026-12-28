package com.elgansayer.shimasanpo

import com.elgansayer.shimasanpo.core.backup.UserState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.disableAccessibilityChecks
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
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
    private val problems = ArrayList<String>()
    // The framework takes a list row cut off by the edge of the screen for one without a name;
    // [check] looks at names itself, from the whole row.
    private val validator = AccessibilityValidator().setRunChecksFromRootView(true).setCaptureScreenshots(true).setSuppressingResultMatcher(matchesCheck(SpeakableTextPresentCheck::class.java))

    @Before fun start() { runBlocking { graph.prefs.update { it.copy(onboardingDone = false, themeMode = "", textScale = 100) } } }

    @After fun restore() { runBlocking { graph.prefs.update { it.copy(themeMode = "", textScale = 100) } } }

    @Test fun everyScreenPasses() {
        rule.waitFor("Make it comfortable to read")
        check("Onboarding")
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
            sweep("Study, $link")
            rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        }
        rule.waitFor(STUDY_HUB)
        sweep("Study")
        done()
    }

    @Test fun papersLessonsAndIslandWindowsPass() {
        runBlocking { graph.ready.await().repo.replaceAll(UserState(), "test") }
        rule.finishOnboarding()
        rule.visitDeepScreens(graph, { rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() } }) { check(it) }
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
        for (tab in listOf("Listen", "Recall", "Practice", "Patterns")) {
            rule.onAllNodesWithText(tab).onFirst().performScrollTo().performClick()
            rule.waitForIdle()
            check("Island, $tab")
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
        shoot("normal $screen")
        rule.enableAccessibilityChecks(validator)
        val roots = rule.onAllNodes(isRoot())
        for (i in roots.fetchSemanticsNodes().indices) {
            try { roots[i].tryPerformAccessibilityChecks() } catch (e: Throwable) { problems += "$screen: ${e.message}" }
        }
        rule.disableAccessibilityChecks()
        val min = 48 * rule.density.density - 1
        // TalkBack reads Japanese with an English voice, as nonsense, unless the text itself is tagged; a content description cannot be.
        for (n in rule.onAllNodes(SemanticsMatcher("any") { true }).fetchSemanticsNodes()) {
            n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().filter(JAPANESE::containsMatchIn).forEach { problems += "$screen: the description “$it” holds Japanese" }
            for (text in n.config.getOrNull(SemanticsProperties.Text).orEmpty()) for (run in JAPANESE.findAll(text.text)) {
                if (text.spanStyles.none { it.item.localeList?.firstOrNull()?.language == "ja" && it.start <= run.range.first && it.end > run.range.last }) problems += "$screen: “${run.value}” in “${text.text.take(60)}” is not tagged as Japanese"
            }
        }
        rule.onAllNodes(androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes().map(::named).groupingBy { it }.eachCount().filter { it.key.isNotBlank() && it.value > 1 }
            .forEach { (name, n) -> problems += "$screen: $n buttons are called “$name”" }
        for (n in rule.onAllNodes(androidx.compose.ui.test.hasClickAction()).fetchSemanticsNodes()) {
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
        private val JAPANESE = Regex("[\\p{sc=Han}\\p{sc=Hiragana}\\p{sc=Katakana}ー]+")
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
