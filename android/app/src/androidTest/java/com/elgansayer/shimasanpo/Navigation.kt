package com.elgansayer.shimasanpo

import kotlinx.coroutines.runBlocking
import com.elgansayer.shimasanpo.ui.course.CourseData
import com.elgansayer.shimasanpo.core.words.WordIslands
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsActions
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
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToNodeAction
import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry

/** Text that is only on the Study tab's first screen. */
const val STUDY_HUB = "Listen and speak"

/** Text that is only on the Settings tab's first screen. */
const val SETTINGS_ROOT = "Reading and appearance"

/** Whether [text] is on screen. While an activity is being started again there is no screen, which is not a failure. */
fun ComposeTestRule.shows(text: String) = try {
    onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
} catch (_: IllegalStateException) { false }

/** Brings a row of a long list, which is only built once it is near, onto the screen. */
fun ComposeTestRule.scrollTo(text: String) {
    waitUntil(30_000) { runCatching { onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(text)) }.isSuccess }
}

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
fun ComposeTestRule.waitFor(text: String, millis: Long = 30_000) {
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

/**
 * Opens the screens that lie deeper than a link: an exam question before and after its answer, the word
 * window, a timed paper, a result, a course lesson and the windows of a personal island. Calls [visit] on each.
 */
fun ComposeTestRule.visitDeepScreens(graph: AppGraph, back: () -> Unit, visit: (String) -> Unit) {
    val ready = runBlocking { graph.ready.await() }
    openFromStudy("Exam centre")
    waitFor("Quick diagnostic")
    onNodeWithText("Practice, paper 1").performScrollTo().performClick()
    waitFor("Flag")
    visit("Exam question")
    onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).onFirst().performScrollTo().performClick()
    waitFor("Hear explanation")
    visit("Exam question, answered")
    val opens = SemanticsMatcher("opens its words") { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Look up its words" }
    onAllNodes(opens).onFirst().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
    waitFor("In this line", 60_000)
    visit("Word window")
    onNodeWithContentDescription("Close").performClick()
    waitUntil(30_000) { !shows("In this line") }
    back()
    waitFor("Finish and see the result")
    visit("Exam centre with an open paper")
    onNodeWithText("Finish and see the result").performScrollTo().performClick()
    waitFor("Review answers")
    visit("Exam result")
    back()
    waitFor("Quick diagnostic")
    onNodeWithText("Timed mock, paper 1").performScrollTo().performClick()
    waitFor("Ready for the timed mock?")
    visit("Timed mock")
    onNode(hasText("minute section", substring = true) and hasClickAction()).performScrollTo().performClick()
    waitFor("Flag")
    visit("Timed question")
    back()
    waitFor("Discard")
    onNodeWithText("Discard").performScrollTo().performClick()
    onNodeWithText("Discard this attempt").performScrollTo().performClick()
    waitFor("Quick diagnostic")
    back()
    waitFor(STUDY_HUB)
    runBlocking { ready.repo.update { s -> CourseData.journey(ready.content).handle(s, "open", ready.content.courseIslands.first().id, "2026-12-28")?.state ?: s } }
    openFromStudy("Course journey")
    waitUntil(30_000) { !shows(STUDY_HUB) }
    visit("Course lesson")
    val line = ready.content.builtinLines(ready.content.courseIslands.first().id).first().let { checkNotNull(ready.content.fullSentence(it.id)) }
    runBlocking { ready.repo.update { s -> WordIslands.saveLine(s, line, "deep", WordIslands.ID).state } }
    openTab("Islands")
    waitFor("Your islands")
    onNodeWithText("My islands").performScrollTo().performClick()
    scrollTo("Words island")
    onNodeWithText("Words island").performClick()
    waitFor("Play from line 1")
    for ((item, title) in listOf("Export or share island" to "Export this island", "Name, colour and category" to "Island name")) {
        onNodeWithContentDescription("Island options").performClick()
        onNodeWithText(item).performClick()
        waitFor(title)
        visit(item)
        onNodeWithText("Cancel").performClick()
        waitUntil(30_000) { !shows(title) }
    }
}

/**
 * Keeps a picture of the whole screen when the run was started with `-e shots true`; read them with
 * `adb exec-out run-as com.elgansayer.shimasanpo tar -c files/shots`.
 */
fun shoot(name: String) {
    if (InstrumentationRegistry.getArguments().getString("shots") != "true") return
    val dir = InstrumentationRegistry.getInstrumentation().targetContext.filesDir.resolve("shots").apply { mkdirs() }
    // The test goes on as soon as the screen is composed, which is before the phone has drawn it.
    Thread.sleep(400)
    val picture = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
    dir.resolve(name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-') + ".png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
}
