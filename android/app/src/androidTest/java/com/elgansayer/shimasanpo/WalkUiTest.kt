package com.elgansayer.shimasanpo

import android.os.SystemClock
import android.view.KeyEvent
import android.view.KeyboardShortcutGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.backup.ContentIdsBuilder
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.progress.Progress
import com.elgansayer.shimasanpo.core.progress.ProgressState
import com.elgansayer.shimasanpo.core.session.Study
import com.elgansayer.shimasanpo.core.time.Days
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.core.walk.WalkScope
import com.elgansayer.shimasanpo.core.words.DailyQuizHistory
import com.elgansayer.shimasanpo.core.words.Skill
import com.elgansayer.shimasanpo.core.words.WordBank
import com.elgansayer.shimasanpo.core.words.WordRecord
import com.elgansayer.shimasanpo.data.ContentStore
import com.elgansayer.shimasanpo.playback.Cmd
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.PreviewPlayer
import com.elgansayer.shimasanpo.ui.withSetting
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WalkUiTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun assertCreateTabSelected() {
        rule.onAllNodes(
            hasText("Create") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and
                SemanticsMatcher.expectValue(SemanticsProperties.Selected, true),
        ).onFirst().assertIsSelected()
    }

    private lateinit var model: AppModel
    private lateinit var saved: UserState
    private var savedDailyQuiz: DailyQuizHistory? = null

    @Before
    fun start() {
        rule.finishOnboarding()
        model = rule.runOnUiThread { ViewModelProvider(rule.activity)[AppModel::class.java] }
        rule.waitUntil(30_000) { model.player.view.value.ready }
        val ready = runBlocking { model.graph.ready.await() }
        saved = ready.repo.state.value
        val line = ready.content.builtinLines(ready.content.courseIslands.first().id)[1]
        rule.runOnUiThread {
            model.player.stop()
            model.player.start(line.id, WalkScope.ISLAND, play = false)
        }
        rule.waitUntil(20_000) {
            val v = model.player.view.value
            v.lineId == line.id && v.scope == WalkScope.ISLAND.web && !v.playWhenReady
        }
        rule.waitFor("Resume audio")
    }

    @After
    fun restore() {
        if (!::saved.isInitialized) return
        rule.runOnUiThread { model.preview.stop(); model.player.stop() }
        runBlocking {
            savedDailyQuiz?.let { history -> model.graph.prefs.updateDailyQuiz { history } }
            model.graph.ready.await().repo.update { saved }
        }
        rule.runOnUiThread { model.player.send(Cmd.RELOAD) }
    }

    @Test
    fun keyboardSkipsTheIslandListAndFindsSearch() {
        val keyboard = InstrumentationRegistry.getInstrumentation()
        fun shortcut(code: Int, shift: Boolean = false) {
            val modifiers = KeyEvent.META_CTRL_ON or (if (shift) KeyEvent.META_SHIFT_ON else 0)
            rule.runOnUiThread {
                val groups = mutableListOf<KeyboardShortcutGroup>()
                rule.activity.onProvideKeyboardShortcuts(groups, null, -1)
                assertTrue(groups.flatMap { it.items }.any { it.keycode == code && it.modifiers == modifiers })
            }
            val now = SystemClock.uptimeMillis()
            val key = KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, modifiers)
            keyboard.sendKeySync(key)
            keyboard.sendKeySync(KeyEvent.changeAction(key, KeyEvent.ACTION_UP))
        }
        // In touch mode there may be no focused Compose item to preview the first shortcut.
        rule.onNodeWithText("Your islands").performTouchInput { click() }
        shortcut(KeyEvent.KEYCODE_TAB)
        assertCreateTabSelected()
        rule.waitFor("Save")
        shortcut(KeyEvent.KEYCODE_TAB)
        rule.waitFor(STUDY_HUB)
        shortcut(KeyEvent.KEYCODE_TAB, shift = true)
        assertCreateTabSelected()
        shortcut(KeyEvent.KEYCODE_TAB, shift = true)
        rule.waitFor("Resume audio")

        keyboard.sendKeyDownUpSync(KeyEvent.KEYCODE_TAB)
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Island 30"))
        rule.onNodeWithText("Island 30").performSemanticsAction(SemanticsActions.RequestFocus)
        shortcut(KeyEvent.KEYCODE_TAB)
        assertCreateTabSelected()
        rule.waitFor("Save")
        shortcut(KeyEvent.KEYCODE_TAB)
        rule.waitFor(STUDY_HUB)
        shortcut(KeyEvent.KEYCODE_TAB, shift = true)
        assertCreateTabSelected()
        shortcut(KeyEvent.KEYCODE_TAB, shift = true)
        rule.waitFor("Island 30")
        shortcut(KeyEvent.KEYCODE_F)
        rule.waitFor("Search")
        byName("Back")
        rule.waitFor("Island 30")

        shortcut(KeyEvent.KEYCODE_3)
        rule.waitFor(STUDY_HUB)
        shortcut(KeyEvent.KEYCODE_6)
        rule.waitFor(SETTINGS_ROOT)
        shortcut(KeyEvent.KEYCODE_1)
        rule.waitFor("Island 30")
    }

    @Test
    fun greetingDoesNotPauseAnUnstartedWalk() {
        val content = runBlocking { model.graph.ready.await() }.content
        val first = content.builtinLines(content.courseIslands.first().id).first()
        rule.runOnUiThread { model.player.start(first.id, WalkScope.ISLAND, play = false) }
        rule.waitUntil(20_000) {
            val view = model.player.view.value
            view.lineId == first.id && !view.playWhenReady && !view.sleepEndOfIsland
        }
        assertEquals("NONE", model.player.view.value.pauseReason)
        rule.runOnUiThread {
            model.preview.play("sample", listOf(PreviewPlayer.Part("おはようございます。", Lang.JA, null)))
            // The timer is a second command on the same controller. Wait for it so the
            // assertion cannot pass before the preview’s pause reaches the service.
            model.player.sleep(0, true)
        }
        rule.waitUntil(10_000) { model.player.view.value.sleepEndOfIsland }
        val after = model.player.view.value
        assertEquals("A greeting is not a paused lesson", "NONE", after.pauseReason)
        assertEquals(first.id, after.lineId)
        assertFalse(after.playWhenReady)
    }

    @Test
    fun timerCanBeAdjustedWithoutStarting() {
        byName("Start a timed walk")
        rule.waitFor("Take a short walk")
        byName("Increase duration")
        rule.waitFor("Listen for 10 min")
        byName("Close")
        rule.waitFor("Your islands")
        assertEquals(0L, model.player.view.value.sleepDeadlineMs)
        assertFalse(model.player.view.value.playWhenReady)
    }

    @Test
    fun timedWalkCanBeChangedAndCancelledOnThePlayer() {
        byName("Start a timed walk")
        rule.waitFor("Listen for 5 min")
        byName("Increase duration")
        tap("Listen for 10 min")
        rule.waitFor("Sleep timer")
        rule.waitUntil(20_000) { model.player.view.value.let { it.sleepDeadlineMs > 0 && it.playWhenReady } }
        byName("Pause")
        rule.waitUntil(10_000) { !model.player.view.value.playWhenReady }
        tap("Sleep timer")
        rule.waitFor("Set for 10 min")
        tap("End of island")
        rule.waitUntil(10_000) { model.player.view.value.sleepEndOfIsland }
        rule.waitFor("Pauses at the end of this island")
        tap("Sleep timer")
        rule.waitFor("Turn off timer")
        tap("Turn off timer")
        rule.waitUntil(10_000) { model.player.view.value.let { !it.sleepEndOfIsland && it.sleepDeadlineMs == 0L } }
        assertFalse(model.player.view.value.playWhenReady)
    }

    @Test
    fun searchIncludesPersonalLinesAndFindsMoreThanOnePage() {
        val content = runBlocking { model.graph.ready.await() }.content
        val line = content.builtinLines(content.courseIslands.first().id).first()
        val personal = line.copy(id = "my-line", english = "Coffee at the station", ttsText = "駅でコーヒー")
        assertEquals(personal, content.searchLines(" ＣＯＦＦＥＥ ", 1, listOf(personal)).single())
        assertEquals(personal, content.searchLines("こーひー", 1, listOf(personal)).single())
        assertEquals(ContentStore.fold("コーヒー"), ContentStore.fold("ｺｰﾋｰ"))
        val matches = content.searchLines("の", 80)
        assertEquals(80, matches.size)
        assertEquals(matches.take(5), content.searchLines("ノ", 5))
        assertTrue(content.searchLines("　", 1, listOf(personal)).isEmpty())
    }

    @Test
    fun searchOpensTheMatchedLineAndKeepsTheBookmark() {
        val before = model.player.view.value.lineId
        byName("Search all islands")
        rule.waitFor("Search")
        rule.onNode(hasSetTextAction()).performTextInput("coffee")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitFor("I drink coffee at home.")
        tap("I drink coffee at home.")
        rule.waitFor("Line 2 · search result")
        rule.onNodeWithText("I drink coffee at home.").assertIsDisplayed()
        assertEquals(before, model.player.view.value.lineId)
        byName("Back")
        rule.waitFor("coffee")
    }

    @Test
    fun vocabularyExampleOpensInPlaceAndBackKeepsItVisible() {
        val before = model.player.view.value.lineId
        rule.openFromStudy("Vocabulary")
        rule.waitFor("Find a word", 30_000)
        rule.onNode(hasSetTextAction()).performTextInput("医者")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Examples,", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Examples,", substring = true).onFirst().performScrollTo().performClick()
        val example = "Meeting your neighbours: My older brother is a doctor."
        rule.waitFor(example)
        rule.onNodeWithText(example).performScrollTo().performClick()
        rule.waitFor("Line 13 · example")
        rule.onNodeWithText("My older brother is a doctor.").assertIsDisplayed()
        byName("Back")
        rule.waitFor("Matching lines")
        rule.onNodeWithText("My older brother is a doctor.").assertIsDisplayed()
        assertEquals(before, model.player.view.value.lineId)
    }

    @Test
    fun sharedKanjiAndWordMeaningHasOneAudioAction() {
        openCharacter("山")
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Check reading & spelling"))
        rule.onNodeWithText("mountain").assertExists()
        rule.onNodeWithText("Kanji meaning").assertDoesNotExist()
        rule.onNodeWithText("Hear meaning").assertDoesNotExist()
        rule.onAllNodesWithText("English", substring = true).onFirst().assertExists()
    }

    private fun openCharacter(character: String) {
        rule.openFromStudy("Kanji journey")
        rule.waitFor("Search", 30_000)
        rule.onNode(hasSetTextAction()).performTextInput(character)
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.onNode(hasText(character) and hasClickAction() and !hasSetTextAction()).performScrollTo().performClick()
        rule.waitFor("Character study")
    }

    @Test
    fun kanjiExampleOpensInPlaceWithoutSeeking() {
        val before = model.player.view.value.lineId
        openCharacter("医")
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Kanji meaning"))
        rule.onNodeWithText("Kanji meaning").assertExists()
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Open island", substring = true))
        rule.onAllNodesWithText("Open island", substring = true).onFirst().performScrollTo().performClick()
        rule.waitFor("Line 13 · example")
        rule.onNodeWithText("My older brother is a doctor.").assertIsDisplayed()
        assertEquals(before, model.player.view.value.lineId)
    }

    @Test
    fun aFavouriteOpensInPlaceWithoutSeeking() {
        val before = model.player.view.value.lineId
        runBlocking {
            model.graph.ready.await().repo.update { it.copy(favorites = listOf("n5-hello-13")) }
        }
        rule.openTab("Review")
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Open island", substring = true).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Open island", substring = true).onFirst().performScrollTo().performClick()
        rule.waitFor("Line 13 · from review")
        rule.onNodeWithText("My older brother is a doctor.").assertIsDisplayed()
        assertEquals(before, model.player.view.value.lineId)
    }

    @Test
    fun backFromADeepSearchResultReturnsToTheSameItem() {
        byName("Search all islands")
        rule.waitFor("Search")
        rule.onNode(hasSetTextAction()).performTextInput("the")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitFor("Sentences")
        tap("Sentences")
        val hit = "In this town there is a library."
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText(hit))
        tap(hit)
        rule.waitFor("Line 1 · search result")
        byName("Back")
        rule.waitFor("the")
        rule.waitFor(hit)
        rule.onNodeWithText(hit).assertIsDisplayed()
    }

    @Test
    fun pausedWalkStaysOffSettingsAndItsSubpages() {
        rule.openFromSettings("Practice and reminders")
        rule.waitFor("Island lessons")
        tap("Island lessons")
        rule.waitFor("Just listen")
        rule.onNodeWithContentDescription("Next line").assertDoesNotExist()
        byName("Back")
        rule.waitFor("Practice rounds")
        byName("Back")
        rule.waitFor(SETTINGS_ROOT)
        tap("Playback routine")
        rule.waitFor("Breaks and extras")
        tap("Breaks and extras")
        rule.waitFor("Include personal islands")
        rule.onNodeWithContentDescription("Next line").assertDoesNotExist()
        byName("Back")
        rule.waitFor("How each line plays")
    }

    @Test
    fun tappingIslandsAgainReturnsToTheWalk() {
        rule.onNodeWithContentDescription("Next line").assertDoesNotExist()
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Island 70"))
        rule.onNodeWithText("Island 70").assertIsDisplayed()
        rule.onNodeWithContentDescription("Next line").assertDoesNotExist()
        rule.openTab("Islands")
        rule.waitFor("Resume audio")
        rule.onNodeWithText("Resume audio").assertIsDisplayed()
    }

    @Test
    fun savedPhraseRespectsHiddenEnglish() {
        val content = runBlocking { model.graph.ready.await() }.content
        val line = content.builtinLines(content.courseIslands.first().id)[1]
        val original = model.native.value.display.englishShown
        fun showEnglish(show: Boolean) = runBlocking {
            model.graph.prefs.update { it.copy(display = it.display.copy(englishShown = show)) }
        }
        try {
            showEnglish(true)
            rule.waitFor(line.english)
            showEnglish(false)
            rule.waitUntil(10_000) { !rule.shows(line.english) }
            rule.onNodeWithText("Resume audio").assertIsDisplayed()

            byName("Search all islands")
            rule.waitFor("Search")
            rule.onNode(hasSetTextAction()).performTextInput("coffee")
            rule.onNode(hasSetTextAction()).performImeAction()
            rule.waitFor("Daily routine")
            rule.onNodeWithText("I drink coffee at home.").assertDoesNotExist()
            tap("Daily routine")
            rule.waitFor("Line 2 · search result")
            rule.onNodeWithText("I drink coffee at home.").assertDoesNotExist()
            rule.onNodeWithContentDescription("Show English for line 2").assertIsDisplayed().performClick()
            rule.waitFor("I drink coffee at home.")
            rule.onNodeWithText("I take a shower before breakfast.").assertDoesNotExist()
            assertEquals(line.id, model.player.view.value.lineId)
        } finally {
            showEnglish(original)
        }
    }

    /** Start with part of the sentence above the viewport, like a reader using the tools below. */
    private fun scrollPastPrompt(child: SemanticsMatcher): SemanticsNodeInteraction {
        val key = SemanticsProperties.VerticalScrollAxisRange
        val column = rule.onNode(SemanticsMatcher.keyIsDefined(key) and hasAnyDescendant(child))
        // A large tablet can already fit the whole column.
        if (column.fetchSemanticsNode().config[key].maxValue() > 0f) {
            column.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 330f) }
            rule.waitForIdle()
            assertTrue(column.fetchSemanticsNode().config[key].value() > 0f)
        }
        return column
    }

    private fun assertPromptAtTop(column: SemanticsNodeInteraction) {
        rule.waitForIdle()
        val offset = column.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()
        assertEquals("A manual seek should reveal the new sentence", 0f, offset, .5f)
    }

    @Test
    fun spokenWordAdvancesInVisiblePlayer() {
        tap("Resume audio")
        rule.waitFor("Sleep timer")
        val offsets = mutableMapOf<String, MutableSet<String>>()
        val active = SemanticsMatcher("spoken Japanese") {
            it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith("speech-offset-") == true
        }
        rule.waitUntil(40_000) {
            for (node in rule.onAllNodes(active, useUnmergedTree = true).fetchSemanticsNodes()) {
                val text = node.config[SemanticsProperties.Text].first().text
                offsets.getOrPut(text) { mutableSetOf() }.add(node.config[SemanticsProperties.TestTag])
            }
            offsets.values.any { it.size >= 2 }
        }
        rule.runOnUiThread { model.player.stop() }
        rule.waitUntil(10_000) { rule.onAllNodes(active, useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun resumeKeepsScopeAndSeekingKeepsPausedPlaybackPaused() {
        tap("Resume audio")
        rule.waitFor("Sleep timer")
        rule.waitUntil(15_000) { model.player.view.value.playWhenReady }
        byName("Pause")
        rule.waitUntil(15_000) { !model.player.view.value.playWhenReady }
        assertEquals(WalkScope.ISLAND, model.learner.value.walk.scope)
        val oldScale = model.native.value.textScale
        try {
            runBlocking { model.graph.prefs.update { it.copy(textScale = 200) } }
            rule.waitUntil(10_000) { model.native.value.textScale == 200 }
            val reading = scrollPastPrompt(hasText(model.player.view.value.islandName))
            rule.onNodeWithContentDescription("Line").performSemanticsAction(SemanticsActions.SetProgress) { it(5f) }
            rule.waitUntil(15_000) { model.player.view.value.lineInIsland == 5 }
            assertPromptAtTop(reading)
        } finally {
            runBlocking { model.graph.prefs.update { it.copy(textScale = oldScale) } }
        }
        assertFalse(model.player.view.value.playWhenReady)
        assertEquals(WalkScope.ISLAND.web, model.player.view.value.scope)
        tap(model.player.view.value.islandName)
        rule.waitFor("Line 5 · your place")
        rule.onNodeWithText("I’m an English teacher.").assertIsDisplayed()
        assertFalse(model.player.view.value.playWhenReady)
    }

    @Test
    fun reviewKeepsAllFiveQuestionsAndTheLastAnswer() {
        val ready = runBlocking { model.graph.ready.await() }
        val lines = ready.content.fullLines(ready.content.courseIslands.first().id)
            .filter { it.blankIndex != null && it.distractors.isNotEmpty() }.take(5)
        assertEquals(5, lines.size)
        var progress = ProgressState()
        lines.forEachIndexed { i, line ->
            progress = Progress.recordCheck(progress, line.id, false, "2001-01-0${i + 1}", "blank", false)
        }
        runBlocking {
            ready.repo.update { it.copy(progress = progress).withSetting("practiceRound", "2").withSetting("autoAudio", false) }
        }
        rule.openTab("Review")
        rule.waitFor("Review 5 sentences")
        tap("Review 5 sentences")
        lines.forEachIndexed { i, line ->
            rule.waitFor("Question ${i + 1} of 5")
            val right = line.tokens[requireNotNull(line.blankIndex)].kana
            rule.onNode(hasText(right) and hasClickAction()).performScrollTo().performClick()
            rule.waitFor("Correct!")
            rule.waitUntil(10_000) { !Progress.due(model.learner.value.progress, line.id, model.today()) }
            rule.onNodeWithText("Correct!").assertExists()
            tap(if (i == lines.lastIndex) "See results" else "Next")
        }
        rule.waitFor("Review complete")
        rule.onNodeWithText("5 of 5 correct · 100%").assertExists()
        tap("Done")
        rule.waitFor("No reviews due")
    }

    @Test
    fun feedbackSurvivesRecreationAndAMissedSentenceCanBeRetried() {
        val ready = runBlocking { model.graph.ready.await() }
        val line = ready.content.fullLines(ready.content.courseIslands.first().id)
            .first { it.blankIndex != null && it.distractors.isNotEmpty() }
        val right = line.tokens[requireNotNull(line.blankIndex)].kana
        val wrong = line.distractors.first { it != right }
        val progress = Progress.recordCheck(ProgressState(), line.id, false, "2001-01-01", Study.Mode.BLANK.web, false)
        runBlocking { ready.repo.update { it.copy(progress = progress).withSetting("autoAudio", false) } }
        rule.openTab("Review")
        rule.waitFor("Review 1 sentence")
        tap("Review 1 sentence")
        rule.waitFor("Question 1 of 1")
        tap(wrong)
        rule.waitFor("Here’s the answer.")
        rule.activityRule.scenario.recreate()
        rule.waitFor("Here’s the answer.", 30_000)
        rule.waitFor("Your answer", 30_000)
        rule.waitFor(wrong, 30_000)
        tap("See results")
        rule.waitFor("Review missed")
        tap("Review missed")
        rule.waitFor("Question 1 of 1")
        tap(right)
        rule.waitFor("Correct!")
        tap("See results")
        rule.waitFor("1 of 1 correct · 100%")
    }

    @Test
    fun openOverdueSentenceAndReturnToMap() {
        val ready = runBlocking { model.graph.ready.await() }
        val line = ready.content.builtinLines(ready.content.courseIslands.first().id).first()
        val progress = Progress.recordCheck(ProgressState(), line.id, false, "2001-01-01", Study.Mode.LISTENING.web, false)
        runBlocking {
            ready.repo.update { it.copy(progress = progress).withSetting("autoAudio", false) }
        }
        val before = model.player.view.value.lineId
        rule.openFromStudy("Course journey")
        rule.waitFor("Lines 1–2", 30_000)
        byName("Island map")
        rule.waitFor("Find my level")
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Review 1 due sentence"))
        tap("Review 1 due sentence")
        rule.waitFor("Question 1 of 1")
        tap("Reveal kana hint")
        tap(line.english)
        rule.waitFor("Correct!")
        rule.activityRule.scenario.recreate()
        rule.waitFor("See results")
        tap("See results")
        rule.waitFor("Review complete")
        tap("Done")
        rule.waitFor("Find my level")
        assertEquals(before, model.player.view.value.lineId)
    }

    @Test
    fun lessonSliderChangesSectionsWithoutMovingAudio() {
        val before = model.player.view.value.lineId
        rule.openTab("Study")
        rule.waitFor("N5 · Lines 1–2")
        tap("Course journey")
        rule.waitFor("Lines 1–2", 30_000)
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasContentDescription("Increase section"))
        byName("Increase section")
        rule.waitFor("Lines 3–4")
        rule.openTab("Study")
        rule.waitFor("N5 · Lines 3–4")
        tap("Course journey")
        rule.waitFor("Lines 3–4")
        for ((action, tab, target) in listOf(
            Triple("Listen and repeat", "Repeat", "Study choices"),
            Triple("Recall cards", "Cards", "Reveal answer"),
            Triple("Listening quiz", "Quiz", "Listen, then choose the meaning."),
        )) {
            byName("Lesson options")
            rule.waitFor("Recall cards")
            rule.onNodeWithText(action).performClick()
            rule.waitFor(target)
            rule.onNodeWithText(tab).assertIsSelected()
            rule.onNodeWithContentDescription("Next line").assertDoesNotExist()
            // Line 3 is the first sentence in the section we chose. The quiz offers it as an answer.
            rule.waitFor("Ken, are you a student?")
            assertEquals(before, model.player.view.value.lineId)
            byName("Back")
            rule.waitFor("Lines 3–4")
        }
        byName("Decrease section")
        rule.waitFor("Lines 1–2")
        assertEquals(before, model.player.view.value.lineId)
    }

    @Test
    fun studySettingsAdjustTheCurrentLessonWithoutStartingAPlayer() {
        val before = model.player.view.value.lineId
        rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("Island 1"))
        rule.onAllNodesWithText("Island 1").onFirst().performClick()
        rule.waitFor("Play from line 1")
        val tabRow = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)
        rule.onNode(hasText("Repeat") and hasAnyAncestor(tabRow)).performScrollTo().performClick()
        rule.waitFor("Study choices")
        fun waitForSentence(n: Int) {
            val value = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "$n of 15")
            rule.waitUntil(10_000) {
                rule.onAllNodes(hasContentDescription("Sentence") and value).fetchSemanticsNodes().isNotEmpty()
            }
        }
        val reading = scrollPastPrompt(hasContentDescription("Sentence"))
        rule.onNodeWithContentDescription("Sentence").performSemanticsAction(SemanticsActions.SetProgress) { it(4f) }
        waitForSentence(4)
        assertPromptAtTop(reading)
        rule.waitFor("No, I’m not a student.")
        byName("Previous sentence")
        waitForSentence(3)
        rule.waitFor("Ken, are you a student?")
        byName("Next sentence")
        waitForSentence(4)
        tap("Study choices")
        rule.waitFor("Listening stage")
        rule.onNodeWithContentDescription("Japanese plays").performSemanticsAction(SemanticsActions.SetProgress) { it(4f) }
        rule.onNodeWithContentDescription("Your speaking time").performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        rule.waitFor("Speak along")
        tap("Just listen")
        rule.waitFor("Each sentence plays once while Just listen is on.")
        assertFalse(rule.shows("Speak along"))
        tap("Just listen")
        rule.waitFor("Speak along")
        rule.onNodeWithContentDescription("Close study choices").performScrollTo().performClick()
        rule.waitFor("Shadow with the voice")
        assertEquals(4, model.learner.value.practice.shadowReps)
        assertEquals(0, model.learner.value.practice.shadowGap)
        assertEquals(before, model.player.view.value.lineId)
        assertFalse(model.player.view.value.playWhenReady)
    }

    @Test
    fun openingDetailsAtTheBottomRevealsTheFirstResult() {
        rule.openTab("Progress")
        rule.waitFor("Last 7 days")
        val firstMeter = hasContentDescription("N5:", substring = true) and
            hasContentDescription("lines heard", substring = true)
        rule.onNode(firstMeter).assertDoesNotExist()
        tap("Course coverage")
        rule.onNodeWithText("Course coverage").assertIsDisplayed()
        rule.onNodeWithText("N5").assertIsDisplayed()
        rule.onNode(firstMeter).assertIsDisplayed()
    }

    @Test
    fun dictionaryPreviewsPagesWithoutTurningThemUntilConfirmed() {
        rule.openFromStudy("Vocabulary")
        rule.waitFor("Find a word", 30_000)
        fun showPage(number: Int) {
            val label = hasText("Page $number of ", substring = true)
            rule.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(label)
            rule.onNode(label).performScrollTo().assertIsDisplayed()
        }
        showPage(1)
        rule.onNode(hasText("Page 1 of ", substring = true)).performClick()
        rule.waitFor("Jump to a page")
        rule.onNodeWithContentDescription("Page").performSemanticsAction(SemanticsActions.SetProgress) { it(3f) }
        rule.waitFor("Show page 3")
        rule.onNodeWithText("Show page 3").assertIsDisplayed()
        rule.onNode(hasText("Starts with ", substring = true)).assertExists()
        byName("Close page picker")
        showPage(1)

        rule.onNode(hasText("Page 1 of ", substring = true)).performClick()
        rule.waitFor("Show page 1")
        byName("Increase page")
        rule.onNodeWithText("Show page 2").assertIsDisplayed().performClick()
        rule.waitFor("Find a word")
        showPage(2)
        byName("Previous page")
        rule.waitFor("Find a word")
        showPage(1)
    }

    @Test
    fun wordLookupAndPracticeStayAvailableWithFiltersClosed() {
        rule.openFromStudy("Vocabulary")
        rule.waitFor("Find a word", 30_000)
        tap("Filters")
        rule.waitFor("Show")
        tap("Filters")
        rule.onNode(hasSetTextAction()).performTextInput("zzz_none_zzz")
        rule.onNode(hasSetTextAction()).performImeAction()
        rule.waitFor("No matching words")
        tap("Search all words")
        byName("Clear search")
        rule.waitFor("Practise words")
        tap("Practise words")
        rule.waitFor("Meaning")
        tap("Meaning")
        rule.waitFor("What does it mean?")
    }

    @Test
    fun dailyWordQuizRestoresResultsAndRetriesOneMissWithoutMovingTheWalk() {
        val rain = ContentIdsBuilder.wordId("N5", "雨", "あめ")
        val me = ContentIdsBuilder.wordId("N5", "私", "わたし")
        val today = model.today()
        val tomorrow = Days.add(today, 1)
        val words = runBlocking { model.graph.ready.await().content.words }.filter { it.level == "N5" && !it.extra }
        val parked = WordBank.entryJson(WordRecord(parked = true))
        val parkedWords = words.associate { ContentIdsBuilder.wordId(it.level, it.written, it.reading) to parked }
        var rows = JsonObject(parkedWords - setOf(rain, me))
        for ((id, tested) in listOf(rain to Skill.READING, me to Skill.MEANING)) {
            for (skill in Skill.entries.filter { it != tested }) rows = WordBank.answer(rows, id, skill, true, today)
        }
        rows = WordBank.answer(rows, rain, Skill.READING, false, Days.add(today, -1))
        rows = WordBank.answer(rows, me, Skill.MEANING, false, today)
        runBlocking {
            savedDailyQuiz = model.graph.prefs.dailyQuiz.first()
            model.graph.prefs.updateDailyQuiz { DailyQuizHistory() }
            model.update { it.copy(dictionary = rows, course = JsonObject(it.course + ("level" to JsonPrimitive("N5")))) }.join()
        }
        val walk = model.player.view.value
        fun wordBank() = WordBank.from(model.learner.value.dictionary)
        rule.openFromStudy("Vocabulary")
        rule.waitFor("Daily word quiz", 30_000)
        tap("Daily word quiz")
        rule.waitFor("Daily word quiz · 1 / 2")
        rule.waitFor("How do you read this?")
        val otherReadings = words.map { it.reading }.toSet() - "あめ"
        val wrongReading = SemanticsMatcher("a different reading") { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text in otherReadings } == true
        }
        rule.onAllNodes(wrongReading and hasClickAction()).onFirst().performScrollTo().performClick()
        rule.waitUntil(10_000) { wordBank().review(rain, Skill.READING)?.last == today }
        rule.waitFor("Review this word")
        rule.waitFor("Next word")
        rule.activityRule.scenario.recreate()
        rule.waitFor("Review this word")
        tap("Next word")
        rule.waitFor("Daily word quiz · 2 / 2")
        rule.waitFor("What does it mean?")
        tap("I, me")
        rule.waitUntil(10_000) { wordBank().review(me, Skill.MEANING)?.step == 1 }
        tap("Finish")
        rule.waitFor("Daily word quiz results")
        val nextReview = hasText("Next review $tomorrow")
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(nextReview)
        rule.onNode(nextReview).assertIsDisplayed()
        val beforeRetry = wordBank().rows

        byName("Back to word list")
        rule.waitFor("Find a word")
        rule.activityRule.scenario.recreate()
        rule.waitFor("Today's quiz results", 30_000)
        tap("Today's quiz results")
        rule.waitFor("Daily word quiz results")
        val retryRain = hasContentDescription("Retry 雨")
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(retryRain)
        rule.onNode(retryRain).performScrollTo().performClick()
        rule.waitFor("How do you read this?")
        tap("あめ")
        rule.waitUntil(10_000) { wordBank().review(rain, Skill.READING)?.step == 1 }
        tap("Finish")
        rule.waitFor("Daily word quiz results")
        rule.waitFor("2 / 2 correct")
        val afterRetry = wordBank().rows
        assertEquals(tomorrow, afterRetry.getValue(rain).reviews.getValue(Skill.READING).due)
        assertEquals(beforeRetry.getValue(rain).reviews - Skill.READING, afterRetry.getValue(rain).reviews - Skill.READING)
        assertEquals(beforeRetry - rain, afterRetry - rain)

        byName("Back to word list")
        rule.waitFor("Daily word quiz")
        tap("Daily word quiz")
        rule.waitFor("No words due for a quiz in this level.")
        rule.openTab("Islands")
        rule.waitFor("Resume audio")
        val resumed = model.player.view.value
        assertEquals(walk.lineId, resumed.lineId)
        assertEquals(walk.scope, resumed.scope)
        assertFalse(resumed.playWhenReady)
    }

    private fun tap(text: String) {
        rule.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun byName(desc: String) {
        rule.onNodeWithContentDescription(desc).performClick()
    }
}
