package com.elgansayer.shimasanpo

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Opens every kind of screen and runs [ScreenCheck] on it. The screens that show an answer of the AI
 * helper are checked where they are made, in `AiFlowTest`.
 */
@SdkSuppress(minSdkVersion = 34)
@RunWith(AndroidJUnit4::class)
class AccessibilityTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val graph = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ShimaSanpoApp).graph
    private val screens = ScreenCheck(rule)
    private fun check(screen: String) = screens.check(screen)
    private fun sweep(screen: String) = screens.sweep(screen)
    private fun done() = screens.done()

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
