package com.elgansayer.shimasanpo

import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DraftNavigationTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun islandBuilderProtectsTypedTextFromTabsKeyboardAndBack() {
        rule.finishOnboarding()
        rule.openFromStudy("New personal island")
        rule.onNodeWithContentDescription("Island level, N5").assertIsDisplayed()
        val name = rule.onNode(hasSetTextAction() and hasText("Island name", substring = true))
        val sentences = rule.onNode(hasSetTextAction() and hasText("English | kana | note", substring = true))
        name.performScrollTo().performTextInput("Station phrases")
        sentences.performScrollTo().assertIsDisplayed().performTextInput("I walk. | あるきます。")

        rule.openTab("Settings")
        rule.waitFor("Leave this screen?")
        rule.onNodeWithText("Cancel").performClick()
        name.assertTextContains("Station phrases")
        sentences.assertTextContains("I walk. | あるきます。")

        val now = SystemClock.uptimeMillis()
        val tab = KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_TAB, 0, KeyEvent.META_CTRL_ON)
        InstrumentationRegistry.getInstrumentation().apply {
            sendKeySync(tab)
            sendKeySync(KeyEvent.changeAction(tab, KeyEvent.ACTION_UP))
        }
        rule.waitFor("Leave this screen?")
        rule.onNodeWithText("Cancel").performClick()
        name.assertTextContains("Station phrases")

        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitFor("Leave this screen?")
        rule.onNodeWithText("Discard and leave").performClick()
        rule.waitFor(STUDY_HUB)
        rule.openFromStudy("New personal island")
        rule.onAllNodesWithText("Station phrases").assertCountEquals(0)
    }
}
