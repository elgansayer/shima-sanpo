package com.elgansayer.shimasanpo

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.accessibility.disableAccessibilityChecks
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResultUtils.matchesCheck
import com.google.android.apps.common.testing.accessibility.framework.checks.SpeakableTextPresentCheck
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator
import org.junit.Assert.assertEquals

/**
 * Google's Accessibility Test Framework on what is on screen (names, contrast, touch size, duplicate
 * actions), plus this app's own rules: everything that can be tapped has a name that no other control
 * on the screen has, is at least 48dp each way, and Japanese is tagged as Japanese. Needs Android 14.
 */
class ScreenCheck(private val rule: AndroidComposeTestRule<*, *>) {
    private val problems = ArrayList<String>()
    // The framework takes a list row cut off by the edge of the screen for one without a name;
    // [check] looks at names itself, from the whole row.
    private val validator = AccessibilityValidator().setRunChecksFromRootView(true).setCaptureScreenshots(true).setSuppressingResultMatcher(matchesCheck(SpeakableTextPresentCheck::class.java))

    /** Checks a whole page, one screenful after another. */
    fun sweep(screen: String) {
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
    fun check(screen: String) {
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
        rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().map(::named).groupingBy { it }.eachCount().filter { it.key.isNotBlank() && it.value > 1 }
            .forEach { (name, n) -> problems += "$screen: $n buttons are called “$name”" }
        for (n in rule.onAllNodes(hasClickAction()).fetchSemanticsNodes()) {
            if (named(n).isBlank()) problems += "$screen: a control at ${n.boundsInRoot} has no name"
            val t = n.touchBoundsInRoot
            val whole = n.boundsInRoot.width >= n.size.width && n.boundsInRoot.height >= n.size.height
            if (whole && (t.width < min || t.height < min)) problems += "$screen: “${named(n)}” is only ${(t.width / rule.density.density).toInt()} by ${(t.height / rule.density.density).toInt()} dp"
        }
    }

    private fun named(n: SemanticsNode): String =
        (n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            listOfNotNull(n.config.getOrNull(SemanticsProperties.EditableText)?.text)).joinToString(" ")

    fun done() = assertEquals(problems.distinct().joinToString("\n"), 0, problems.size)

    private companion object {
        val JAPANESE = Regex("[\\p{sc=Han}\\p{sc=Hiragana}\\p{sc=Katakana}ー]+")
    }
}
