package com.elgansayer.shimasanpo

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KeyboardTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val ui get() = instrumentation.uiAutomation
    private val graph get() = (instrumentation.targetContext.applicationContext as ShimaSanpoApp).graph
    private var originalFlags = 0
    private var originalTextScale = 100

    @Before fun start() {
        originalFlags = ui.serviceInfo.flags
        ui.serviceInfo = ui.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
        originalTextScale = runBlocking { graph.prefs.current().textScale }
    }

    @After fun restore() {
        ui.serviceInfo = ui.serviceInfo.apply { flags = originalFlags }
        runBlocking { graph.prefs.update { it.copy(textScale = originalTextScale) } }
    }

    @Test fun editorsKeepFocusedFieldsAboveTheIme() = checkEditors(100)

    @Test fun editorsKeepFocusedFieldsAboveTheImeAtLargestText() = checkEditors(200)

    private fun checkEditors(scale: Int) {
        runBlocking { graph.prefs.update { it.copy(textScale = scale) } }
        rule.finishOnboarding()
        rule.openFromStudy("New personal island")
        checkField("Island name")
        rule.onNodeWithContentDescription("Close island builder").performClick()
        rule.waitFor(STUDY_HUB)
        rule.waitUntil(10_000) { keyboardTop() == null }

        rule.openFromStudy("Lab (optional AI)")
        checkField("Topic")
    }

    private fun checkField(label: String) {
        rule.waitFor(label)
        val field = rule.onNode(hasSetTextAction() and hasText(label))
        field.performScrollTo().performTouchInput { click() }.assertIsFocused()

        // An IME window starts reporting bounds before its entrance animation completes.
        var stableTop: Int? = null
        var topChangedAt = SystemClock.uptimeMillis()
        rule.waitUntil(15_000) {
            val top = keyboardTop()
            val now = SystemClock.uptimeMillis()
            if (top != stableTop) {
                stableTop = top
                topChangedAt = now
            }
            top != null && now - topChangedAt >= 400
        }
        rule.waitForIdle()
        val top = requireNotNull(stableTop)
        val node = field.assertIsDisplayed().fetchSemanticsNode()
        val bottom = node.positionOnScreen.y + node.size.height
        assertTrue("$label ends at $bottom px and the keyboard starts at $top px", bottom <= top + 1)
    }

    private fun keyboardTop(): Int? = ui.windows
        .firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }
        ?.let { window -> Rect().also(window::getBoundsInScreen).top }
        ?.takeIf { it > 0 }
}
