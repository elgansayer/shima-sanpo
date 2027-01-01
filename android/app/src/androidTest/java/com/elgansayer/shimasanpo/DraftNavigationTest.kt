package com.elgansayer.shimasanpo

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DraftNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun builderKeepsTextWhenLeavingIsCancelled() {
        rule.finishOnboarding()
        rule.openFromStudy("New personal island")
        val name = "Phrases for the morning train"
        edit("Island name", name)

        rule.onNodeWithContentDescription("Close island builder").performClick()
        rule.waitFor("Leave this screen?")
        rule.onNodeWithText("Cancel").performClick()
        rule.onNode(hasSetTextAction() and hasText(name)).assertExists()

        rule.openTab("Study")
        rule.waitFor("Leave this screen?")
        rule.onNodeWithText("Leave").performClick()
        rule.waitFor(STUDY_HUB)
        rule.openFromStudy("New personal island")
        rule.waitFor("Island name")
        rule.onNode(hasSetTextAction() and hasText(name)).assertDoesNotExist()
    }

    @Test fun labRetainsDraftAcrossTabsAndAsksBeforeBack() {
        rule.finishOnboarding()
        rule.openFromStudy("Lab (optional AI)")
        val topic = "How to ask for a window seat"
        edit("What would you like to talk about?", topic)

        rule.openTab("Settings")
        rule.waitFor(SETTINGS_ROOT)
        rule.openTab("Study")
        rule.waitFor("What would you like to talk about?")
        rule.onNode(hasSetTextAction() and hasText(topic)).assertExists()

        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitFor("Leave this screen?")
        rule.onNodeWithText("Cancel").performClick()
        rule.onNode(hasSetTextAction() and hasText(topic)).assertExists()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitFor("Leave this screen?")
        rule.onNodeWithText("Leave").performClick()
        rule.waitFor(STUDY_HUB)
    }

    private fun edit(label: String, text: String) {
        rule.waitFor(label)
        rule.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextReplacement(text)
        // Leave the field value in place while making the navigation controls available.
        val ime = WindowInsetsCompat.Type.ime()
        val decor = rule.runOnUiThread {
            val window = rule.activity.window
            window.decorView.also { WindowCompat.getInsetsController(window, it).hide(ime) }
        }
        rule.waitUntil(5_000) { rule.runOnUiThread { ViewCompat.getRootWindowInsets(decor)?.isVisible(ime) != true } }
    }
}
