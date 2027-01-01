package com.elgansayer.shimasanpo

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.lifecycle.ViewModelProvider
import android.content.Context
import androidx.core.content.edit
import androidx.core.view.children
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.interop.StudyForm
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.elgansayer.shimasanpo.ui.AppModel

/**
 * Product flows through the real screens, on synthetic data: the personal-island builder and a
 * full exam run (quick diagnostic to results and history). The rules behind them are covered by
 * the core tests; these check that the screens drive them and that the results are saved.
 */
@RunWith(AndroidJUnit4::class)
class ProductFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val graph get() = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as ShimaSanpoApp).graph
    private fun state(): UserState = runBlocking { graph.ready.await().repo.state.value }
    private fun appModel(): AppModel {
        var value: AppModel? = null
        rule.activityRule.scenario.onActivity { value = ViewModelProvider(it)[AppModel::class.java] }
        return requireNotNull(value)
    }
    private fun input(label: String, value: String) {
        rule.onNode(hasSetTextAction() and hasText(label, substring = true)).performScrollTo().performTextInput(value)
    }

    @After
    fun stopPlaybackBetweenProductFlows() {
        val model = appModel()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            if (model.player.view.value.playWhenReady) model.player.pause()
            StudySpeech.current?.finish()
            StudySpeech.pending = emptyList()
        }
        // The next test's Activity launches before its @Before fixture reset.
        InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("library", Context.MODE_PRIVATE).edit {
            putString("learn", "ja")
            putString("meaning", "en")
        }
    }

    @Before
    fun cleanStart(): Unit = runBlocking {
        graph.ready.await().repo.replaceAll(UserState(), "test")
        graph.prefs.update { it.copy(onboardingDone = false) }
        InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("library", Context.MODE_PRIVATE).edit {
            putString("ui", "en"); putString("learn", "ja"); putString("meaning", "en"); putString("target", "new")
        }
        InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("create-draft", Context.MODE_PRIVATE).edit { clear() }
    }

    @Test
    fun builderCreatesAPersonalIslandFromTheScreen() {
        rule.finishOnboarding()
        rule.openFromStudy("New personal island")
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Create island").fetchSemanticsNodes().isNotEmpty() }
        input("Island name", "Station phrases")
        input("English | kana | note", "I walk. | あるきます。\nLet’s go. | いきましょう。 | Suggest a plan")
        rule.onNodeWithText("Create island").performScrollTo().performClick()

        // The new island opens, and both sentences are saved with it.
        rule.waitUntil(15_000) { rule.onAllNodesWithContentDescription("Island options").fetchSemanticsNodes().isNotEmpty() }
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Station phrases").fetchSemanticsNodes().isNotEmpty() }
        val s = state()
        val island = s.customIslands.single()
        assertEquals("Station phrases", (island["name"] as JsonPrimitive).content)
        assertEquals(2, s.customSentences.size)
        assertTrue(s.customSentences.all { (it["islandId"] as JsonPrimitive).content == (island["id"] as JsonPrimitive).content })
    }

    @Test
    fun mainCreateDestinationRecoversDraftAndOffersListening() {
        InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("library", Context.MODE_PRIVATE).edit {
            putString("ui", "en"); putString("learn", "es"); putString("meaning", "fr")
        }
        rule.finishOnboarding()
        val model = appModel()
        val ready = runBlocking { graph.ready.await() }
        val bookmarkedLine = ready.content.allIslands.first().let { ready.content.builtinLines(it.id).first() }.id
        runBlocking {
            val before = ready.repo.state.value
            ready.repo.replaceAll(before.copy(walk = before.walk.copy(id = bookmarkedLine)), "test")
        }
        rule.waitUntil(5_000) { model.learner.value.walk.id == bookmarkedLine }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model.player.start(bookmarkedLine, null, play = true)
        }
        rule.waitUntil(20_000) {
            model.player.view.value.lineId == bookmarkedLine && model.player.view.value.playWhenReady
        }
        rule.openTab("Create")
        rule.waitFor("Original · Spanish")
        rule.onNodeWithText("Edit as list").performClick()
        input(rule.activity.getString(R.string.lib_lines), "¡Hola! | Bonjour !\nGracias | Merci !")
        input(rule.activity.getString(R.string.lib_title), "Created from Create")
        rule.activityRule.scenario.recreate()
        rule.waitFor("Save")
        rule.onNode(hasSetTextAction() and hasText("Created from Create", substring = true)).assertExists()
        rule.onNode(hasText("¡Hola!", substring = true) and !hasSetTextAction()).assertExists()
        rule.onNode(hasText("Bonjour !", substring = true) and !hasSetTextAction()).assertExists()
        val preservedQueue = listOf(Cue(4, "text", StudyForm("Test", "ja", "bookmark audio")))
        val preservedSpeaking = Speaking(Cue(4, "text", StudyForm("Test", "ja", "bookmark audio")), paused = true)
        StudySpeech.pending = preservedQueue
        StudySpeech.state.value = preservedSpeaking
        rule.onNodeWithText("Preview voice").performClick()
        assertEquals(preservedQueue, StudySpeech.pending)
        assertEquals(preservedSpeaking, StudySpeech.state.value)
        rule.onNodeWithText("Save").performClick()
        rule.waitFor("Created from Create")
        rule.waitFor("Start listening")
        assertEquals(bookmarkedLine, model.learner.value.walk.id)
        assertTrue("saving leaves the active walk playing until an explicit switch", model.player.view.value.playWhenReady)
        val activeLessonLine = requireNotNull(model.player.view.value.lineId)
        val savedPack = Library(InstrumentationRegistry.getInstrumentation().targetContext).packs()
            .first { (_, pack) -> pack.islands.any { it.name == "Created from Create" } }.second
        assertEquals("Bonjour !", savedPack.islands.single { it.name == "Created from Create" }.items.first().forms["@fr"]?.text?.trim())
        rule.onNodeWithText("Start listening").performClick()
        rule.waitUntil(12_000) {
            StudySpeech.pending.firstOrNull()?.speech?.text?.trim() == "¡Hola!" ||
                StudySpeech.state.value.cue?.speech?.text?.trim() == "¡Hola!" || StudySpeech.state.value.missing != null
        }
        val spanishCue = StudySpeech.pending.firstOrNull()?.speech?.text ?: StudySpeech.state.value.cue?.speech?.text
        rule.waitUntil(5_000) { !model.player.view.value.playWhenReady }
        assertEquals("explicit island switch preserves the exact active lesson line", activeLessonLine, model.player.view.value.lineId)
        if (spanishCue == null) assertTrue("Spanish voice is unavailable on this test image: ${StudySpeech.state.value.missing}", StudySpeech.state.value.missing != null)
        else {
            assertEquals("¡Hola!", spanishCue.trim())
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync { model.resumeAudio() }
        rule.waitUntil(5_000) { StudySpeech.state.value.cue == null && !StudySpeech.state.value.paused }
        rule.waitUntil(20_000) { model.player.view.value.lineId == activeLessonLine && model.player.view.value.playWhenReady }
    }

    @Test
    fun nativeCourseWordOccurrenceOpensTheExactMatchingLine(): Unit = runBlocking<Unit> {
        rule.finishOnboarding()
        val content = graph.ready.await().content
        val island = requireNotNull(content.courseIslands.firstOrNull()) { "The instrumented current Japanese course fixture is missing." }
        val line = requireNotNull(content.builtinLines(island.id).firstOrNull()) { "The native course fixture has no lines." }
        val span = com.elgansayer.shimasanpo.explain.JapaneseAnalysisRuntime.analyze(
            InstrumentationRegistry.getInstrumentation().targetContext, line.ttsText, "ja", "en",
        ).firstOrNull { !it.grammarPhrase && it.text.any(Char::isLetterOrDigit) }
            ?: throw AssertionError("The first native course line had no selectable word span: ${line.id}")

        rule.openTab("Islands")
        rule.onNodeWithText(island.name).performScrollTo().performClick()
        rule.waitUntil(10_000) { rule.onAllNodesWithContentDescription("More for line 1").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("More for line 1").performClick()
        rule.onNodeWithText("Explain sentence").performClick()
        rule.waitFor("Words and phrases", 20_000)
        rule.onNode(hasText(span.text, substring = true) and hasClickAction()).performClick()
        rule.waitFor("Word details")
        rule.onNodeWithText("Find in islands").performScrollTo().performClick()
        rule.waitFor("Occurrences", 20_000)
        val resultTag = "occurrence-native-${line.id}"
        rule.waitUntil(30_000) { rule.onAllNodesWithTag(resultTag).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag(resultTag).performClick()
        val openedLineTag = "island-line-${line.id}"
        rule.waitUntil(10_000) { rule.onAllNodesWithTag(openedLineTag).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag(openedLineTag).assertIsDisplayed()
    }

    @Test
    fun freshCreateStartsWithSentenceAndMeaningFieldsAndRestoresThem() {
        rule.finishOnboarding()
        rule.openTab("Create")
        rule.waitFor("Original · Japanese")
        rule.onNode(hasText("Original · Japanese") and hasSetTextAction()).assertExists()
        input(rule.activity.getString(R.string.lib_original) + " · Japanese", "帰ったら電話してね")
        input(rule.activity.getString(R.string.lib_mean) + " · English", "Call me when you get home")
        val prefs = InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("create-draft", Context.MODE_PRIVATE)
        rule.waitUntil(5_000) { prefs.getString("snapshot", null)?.contains("帰ったら電話してね") == true }

        rule.activityRule.scenario.recreate()
        rule.waitFor("Save")
        rule.onNode(hasText("帰ったら電話してね", substring = true) and hasSetTextAction()).assertExists()
        rule.onNode(hasText("Call me when you get home", substring = true) and hasSetTextAction()).assertExists()

        rule.onNodeWithText("Back").performClick()
        assertTrue(prefs.getString("snapshot", null)?.contains("帰ったら電話してね") == true)
    }

    @Test
    fun japaneseCreatePreviewCanExploreThenSaveWithoutLosingTheLine() {
        InstrumentationRegistry.getInstrumentation().targetContext.getSharedPreferences("library", Context.MODE_PRIVATE).edit {
            putString("ui", "en"); putString("learn", "ja"); putString("meaning", "en")
        }
        rule.finishOnboarding()
        val model = appModel()
        val ready = runBlocking { graph.ready.await() }
        val bookmarkedLine = ready.content.allIslands.first().let { ready.content.builtinLines(it.id).first() }.id
        runBlocking {
            val before = ready.repo.state.value
            ready.repo.replaceAll(before.copy(walk = before.walk.copy(id = bookmarkedLine)), "test")
        }
        rule.waitUntil(5_000) { model.learner.value.walk.id == bookmarkedLine }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            model.player.start(bookmarkedLine, null, play = false)
        }
        rule.waitUntil(5_000) { model.player.view.value.lineId == bookmarkedLine }
        rule.openTab("Create")
        rule.waitFor("Original · Japanese")
        rule.onNodeWithText("Edit as list").performClick()
        input(rule.activity.getString(R.string.lib_lines), "帰ったら電話してね。 | Call me when you get back.\n駅で待っています。")
        input(rule.activity.getString(R.string.lib_title), "Call when you are back")
        // Local analysis runs off the UI thread; wait for the preview to list its spans.
        rule.waitUntil(20_000) {
            rule.onAllNodesWithText("Tap a word or grammar phrase for details.").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Tap a word or grammar phrase for details."))
        rule.onNodeWithText("Tap a word or grammar phrase for details.").assertIsDisplayed()
        rule.onNodeWithText("たら · grammar").performScrollTo().assertIsDisplayed().performClick()
        rule.waitFor("Word details")
        rule.onNodeWithText("Close").assertIsDisplayed().performClick()
        val preservedQueue = listOf(Cue(4, "text", StudyForm("Test", "ja", "bookmark audio")))
        val preservedSpeaking = Speaking(Cue(4, "text", StudyForm("Test", "ja", "bookmark audio")), paused = true)
        StudySpeech.pending = preservedQueue
        StudySpeech.state.value = preservedSpeaking
        rule.onNodeWithText("Preview voice").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(preservedQueue, StudySpeech.pending)
        assertEquals(preservedSpeaking, StudySpeech.state.value)
        rule.onNodeWithText("Save").assertIsDisplayed().performClick()
        rule.waitFor("Call when you are back")
        rule.waitFor("Start listening")
        assertEquals(bookmarkedLine, model.learner.value.walk.id)
        assertEquals(bookmarkedLine, model.player.view.value.lineId)
        val savedPack = Library(InstrumentationRegistry.getInstrumentation().targetContext).packs()
            .first { (_, pack) -> pack.islands.any { it.name == "Call when you are back" } }.second
        val savedLines = savedPack.islands.single { it.name == "Call when you are back" }.items
        assertEquals("Call me when you get back.", savedLines.first().forms["@en"]?.text?.trim())
        assertNull(savedLines.last().forms["@en"])
        rule.onNodeWithText("Start listening").performClick()
        rule.waitUntil(12_000) { StudySpeech.state.value.cue?.speech?.text?.trim() == "帰ったら電話してね。" }
        val activeCue = StudySpeech.state.value.cue
        assertEquals("帰ったら電話してね。", activeCue?.speech?.text?.trim())
        assertTrue(StudySpeech.current != null)
        InstrumentationRegistry.getInstrumentation().runOnMainSync { StudySpeech.current?.pause() }
        try {
            rule.waitUntil(5_000) { StudySpeech.state.value.paused }
        } catch (failure: Throwable) {
            throw AssertionError("Pause state after service pause: ${StudySpeech.state.value}", failure)
        }
        assertEquals(activeCue?.line, StudySpeech.state.value.cue?.line)
        assertEquals(activeCue?.form, StudySpeech.state.value.cue?.form)
        assertEquals(activeCue?.speech?.text, StudySpeech.state.value.cue?.speech?.text)
        rule.waitForIdle()
        rule.onNodeWithText("Explore sentence").performScrollTo().assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        rule.waitFor("Close")
        rule.onNodeWithText("Close").performClick()
        assertTrue(StudySpeech.state.value.paused)
        assertEquals(activeCue?.line, StudySpeech.state.value.cue?.line)
        assertEquals(activeCue?.form, StudySpeech.state.value.cue?.form)
        assertEquals(activeCue?.speech?.text, StudySpeech.state.value.cue?.speech?.text)
    }

    @Test
    fun quickDiagnosticRunsToResultsAndIsSavedInHistory() {
        rule.finishOnboarding()
        rule.openFromStudy("Exam centre")
        rule.waitUntil(30_000) { rule.onAllNodesWithText("Quick diagnostic").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Quick diagnostic").performScrollTo().performClick()

        // Step through every question (unanswered questions count as wrong), then submit.
        var done = false
        repeat(200) {
            if (done) return@repeat
            rule.waitForIdle()
            val confirm = listOf("Finish paper now", "Submit section now").firstOrNull { has(it) }
            when {
                has(" correct", substring = true) && !has("Next question") -> done = true
                confirm != null -> rule.onNodeWithText(confirm).assertIsDisplayed().performClick()
                has("Next question") -> rule.onNodeWithText("Next question").assertIsDisplayed().performClick()
                has("Finish paper") -> rule.onNodeWithText("Finish paper").assertIsDisplayed().performClick()
                has("Submit section") -> rule.onNodeWithText("Submit section").assertIsDisplayed().performClick()
                else -> Thread.sleep(300)
            }
        }
        rule.waitUntil(30_000) { has(" correct", substring = true) }
        val history = state().exams["history"] as JsonArray
        assertEquals("the finished run is saved in the exam history", 1, history.size)
    }

    @Test
    fun practiceOpensWordLookupAfterAnAnswer() {
        rule.finishOnboarding()
        rule.openFromStudy("Exam centre")
        rule.waitFor("Quick diagnostic")
        rule.onNodeWithText("Practice, paper 1").performScrollTo().performClick()
        rule.waitFor("Flag")
        assertScreenAwake(false)

        val lookup = SemanticsMatcher("opens a word") {
            it.config.getOrNull(SemanticsActions.OnClick)?.label == "Look up a word"
        }
        assertTrue(rule.onAllNodes(lookup).fetchSemanticsNodes().isEmpty())
        val answer = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        rule.onAllNodes(answer).onFirst().performScrollTo().performClick()
        rule.waitUntil(15_000) { rule.onAllNodes(lookup).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Next question").assertIsDisplayed()
        rule.onAllNodes(lookup).onFirst().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        rule.waitFor("In this line", 60_000)
        rule.onNodeWithContentDescription("Close").performClick()
        rule.onNodeWithText("Next question").assertIsDisplayed()
    }

    @Test
    fun timedSectionKeepsScreenAwakeUntilLeavingOrTakingABreak() {
        rule.finishOnboarding()
        rule.openFromStudy("Exam centre")
        rule.waitFor("Quick diagnostic")
        rule.onNodeWithText("Timed mock, paper 1").performScrollTo().performClick()
        rule.waitFor("Start 20 minute section")
        assertScreenAwake(false)
        rule.onNodeWithText("Start 20 minute section").performScrollTo().performClick()
        rule.waitFor("Flag")
        assertScreenAwake(true)

        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        rule.waitFor("Resume")
        assertScreenAwake(false)
        rule.onNodeWithText("Resume").performScrollTo().performClick()
        rule.waitFor("Flag")
        assertScreenAwake(true)

        rule.onNodeWithText("Question list", substring = true).performScrollTo().performClick()
        rule.onNodeWithText("Submit section").performScrollTo().performClick()
        rule.onNodeWithText("Submit section now").assertIsDisplayed().performClick()
        rule.waitFor("Start 40 minutes")
        assertScreenAwake(false)
    }

    private fun assertScreenAwake(expected: Boolean) {
        rule.waitForIdle()
        rule.activityRule.scenario.onActivity {
            assertEquals("whether the exam requests the screen stay on", expected, requestsKeepingScreenOn(it.window.decorView))
        }
    }

    private fun requestsKeepingScreenOn(view: View): Boolean =
        view.isShown && (view.keepScreenOn || (view is ViewGroup && view.children.any(::requestsKeepingScreenOn)))

    private fun has(text: String, substring: Boolean = false) =
        rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty()
}
