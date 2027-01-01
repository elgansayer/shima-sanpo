package com.elgansayer.shimasanpo

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo

/** Text that is only on the Study tab's first screen. */
const val STUDY_HUB = "Listen and speak"

/** Text that is only on the Settings tab's first screen. */
const val SETTINGS_ROOT = "Reading and appearance"

fun ComposeTestRule.shows(text: String) = onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

/** Taps a navigation tab. A screen title can share the tab's label, so this matches the tab role too. */
fun ComposeTestRule.openTab(label: String) {
    onNode(hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
}

fun ComposeTestRule.openFromStudy(link: String) {
    openTab("Study")
    waitUntil(15_000) { shows(STUDY_HUB) }
    onNodeWithText(link).performScrollTo().performClick()
}

fun ComposeTestRule.openFromSettings(link: String) {
    openTab("Settings")
    waitFor(SETTINGS_ROOT)
    openSettingsLink(link)
}

/** A row's subtitle can match the title of a different row. */
fun ComposeTestRule.openSettingsLink(title: String) {
    val rowTitle = SemanticsMatcher("Settings link titled $title") {
        it.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text == title
    }
    val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    onNode(rowTitle and button).performScrollTo().performClick()
}

/** Waits for [text]; when it never comes, says what was on screen instead. */
fun ComposeTestRule.waitFor(text: String, millis: Long = 15_000) {
    try { waitUntil(millis) { shows(text) } } catch (e: Throwable) {
        val seen = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes().flatMap { it.config[SemanticsProperties.Text] }.map { it.text }
        throw AssertionError("“$text” did not appear. On screen: ${seen.take(40)}", e)
    }
}

/** Voice detection is optional. Reading is available as soon as the welcome page appears. */
fun ComposeTestRule.finishOnboarding() {
    waitUntil(60_000) { shows("Your islands") || shows("Start learning") }
    if (!shows("Your islands")) {
        onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("Your islands", 30_000)
    }
}
