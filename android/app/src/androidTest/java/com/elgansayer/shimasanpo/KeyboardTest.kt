package com.elgansayer.shimasanpo

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Rect
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.core.words.WordIslands
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The keyboard takes its own room: the field being typed in stays in view, with no empty band between the two. */
@RunWith(AndroidJUnit4::class)
class KeyboardTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val graph = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ShimaSanpoApp).graph

    @Before fun start(): Unit = runBlocking {
        val (repo, content) = graph.ready.await().let { it.repo to it.content }
        repo.replaceAll(UserState(), "test")
        val line = checkNotNull(content.fullSentence(content.builtinLines(content.courseIslands.first().id).first().id))
        repo.update { s -> WordIslands.saveLine(s, line, "keyboard", WordIslands.ID).state }
        graph.prefs.update { it.copy(onboardingDone = true, display = DisplaySettings(), textScale = 100) }
        ui.serviceInfo = ui.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
    }

    @After fun restore() { runBlocking { graph.prefs.update { it.copy(textScale = 100) } } }

    @Test fun fieldsStayAboveTheKeyboard() = fields(100)

    @Test fun fieldsStayAboveTheKeyboardAtTheLargestText() = fields(200)

    private fun fields(scale: Int) {
        runBlocking { graph.prefs.update { it.copy(textScale = scale) } }
        rule.waitFor("Your islands", 60_000)
        rule.openFromStudy("New personal island")
        rule.waitFor("Island name")
        typing("Island name, $scale%", rule.onNode(hasText("Island name") and hasSetTextAction()))
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.openTab("Islands")
        rule.waitFor("Your islands")
        rule.onNodeWithText("My islands").performScrollTo().performClick()
        rule.waitFor("Words island")
        rule.onNodeWithText("Words island").performScrollTo().performClick()
        rule.waitFor("Play from line 1")
        rule.onNodeWithContentDescription("More options").performClick()
        rule.onNodeWithText("Name, colour and category").performClick()
        rule.waitFor("Or type your own")
        typing("Category, $scale%", rule.onNode(hasText("Or type your own") and hasSetTextAction()))
    }

    private fun typing(name: String, field: SemanticsNodeInteraction) {
        field.performScrollTo().performClick()
        val top = keyboardTop(name)
        rule.waitForIdle()
        shoot("Keyboard, $name")
        val node = field.fetchSemanticsNode()
        val bottom = node.positionOnScreen.y + node.size.height
        // A field taller than the room that is left shows the line being typed instead of all of itself.
        assertTrue("$name: the field ends at $bottom, the keyboard starts at $top", bottom <= top + 1 || node.positionOnScreen.y < top / 3)
    }

    /** Where the keyboard starts once it has stopped moving. */
    private fun keyboardTop(name: String): Int {
        var last = -1
        var still = 0
        val end = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < end) {
            val top = ui.windows.firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }?.let { w -> Rect().also(w::getBoundsInScreen).top } ?: -1
            still = if (top > 0 && top == last) still + 1 else 0
            if (still >= 4) return top
            last = top
            Thread.sleep(250)
        }
        throw AssertionError("$name: the keyboard did not open")
    }
}
