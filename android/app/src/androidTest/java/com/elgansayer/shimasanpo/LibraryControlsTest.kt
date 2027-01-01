package com.elgansayer.shimasanpo

import android.content.Context
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import android.view.KeyEvent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.content.edit
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.elgansayer.shimasanpo.core.interop.StudyForm
import com.elgansayer.shimasanpo.core.interop.StudyLine
import com.elgansayer.shimasanpo.core.interop.StudyIsland
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.words.LineText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class LibraryControlsTest {
    @get:Rule val rule = createComposeRule()

    @Test fun aNewLearnerCanFindCoursesWithoutEnteringACode() {
        var intent = ""
        rule.setContent {
            ShimaSanpoTheme {
                Column {
                    LibraryLanding(
                        Locale.ENGLISH, emptyList(), false,
                        languagePair = { LanguagePair("", "en", Locale.ENGLISH) { intent = it.name } },
                        find = { intent = "find" }, create = {}, load = {}, backup = {},
                    )
                }
            }
        }
        rule.onNodeWithText("Choose a language").performClick()
        rule.runOnIdle { assertEquals("Learning", intent) }
        rule.onNodeWithText("Find courses").performClick()
        rule.runOnIdle { assertEquals("find", intent) }
    }

    @Test fun languageNamesWorkWithoutAccentsAndOnlyStudyAcceptsCustomTags() {
        var target by mutableStateOf(LanguageTarget.Interface)
        var selection = ""
        rule.setContent {
            ShimaSanpoTheme {
                Column {
                    LanguagePicker(target, Locale.ENGLISH, "en", emptyList(), {}) { selection = it }
                }
            }
        }
        val input = rule.onNode(hasSetTextAction())
        input.performTextReplacement("francais")
        rule.onNodeWithText("Français").performClick()
        rule.runOnIdle { assertEquals("fr", selection) }
        input.performTextReplacement("es-MX")
        rule.onNodeWithText("No matching language").assertExists()
        rule.runOnIdle { target = LanguageTarget.Learning }
        rule.onNodeWithText("es-mx").performClick()
        rule.runOnIdle { assertEquals("es-mx", selection) }
        input.performTextReplacement("zh-Hant")
        rule.onNodeWithText("zh-hant").performClick()
        rule.runOnIdle { assertEquals("zh-hant", selection) }
        input.performTextReplacement("----")
        rule.onNodeWithText("No matching language").assertExists()
    }

    @Test fun courseCardLeadsWithTheChosenMeaningAndDisclosesTheRest() {
        val course = Course("basic", "es", "Lo básico", 3_000_000, "", "", 2, "", listOf("en", "ja", "fr"))
        var selected by mutableStateOf<Course?>(null)
        var downloads = 0
        rule.setContent {
            ShimaSanpoTheme {
                CourseList(Locale.ENGLISH, "fr", listOf(course), false, false, {}, {}) { selected = it }
                selected?.let {
                    DownloadDialog(it, Locale.ENGLISH, "fr", { selected = null }) { downloads++ }
                }
            }
        }
        rule.onNodeWithText("French +2", substring = true).performClick()
        rule.onNodeWithText("Japanese", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Meanings · French +2").performClick()
        rule.onNodeWithText("French · English · Japanese").assertExists()
        rule.runOnIdle { assertEquals(0, downloads) }
        rule.onNodeWithText("Download").performClick()
        rule.runOnIdle { assertEquals(1, downloads) }
    }

    @Test fun aFailedSearchOffersRetryAndKeepsCachedCoursesUsable() {
        var failed by mutableStateOf(true)
        var created = false
        var selected = ""
        val course = Course("pilot", "es", "Saludos · es → fr", 155000, "", "", 2, "", listOf("fr"))
        rule.setContent {
            ShimaSanpoTheme {
                CourseList(
                    Locale.ENGLISH, "en", if (failed) listOf(course) else emptyList(), false, failed,
                    retry = { failed = false }, create = { created = true },
                ) { selected = it.id }
            }
        }
        rule.onNodeWithText("No course found").assertDoesNotExist()
        rule.onNodeWithText("Saludos").performClick()
        rule.runOnIdle { assertEquals("pilot", selected) }
        rule.onNodeWithText("Try again").performClick()
        rule.onNodeWithText("No course found").assertExists()
        rule.onNodeWithText("Create").performClick()
        rule.runOnIdle { assertTrue(created) }
    }

    @Test fun aPastedBilingualListIsVisibleBeforeItCanBeSaved() {
        val draft = IslandDraft()
        val raw = "Hola|Bonjour\nGracias|Merci"
        var saved = ""
        rule.setContent {
            ShimaSanpoTheme {
                IslandEditor(draft, "es", "fr", false, {}, {}) { _, value -> saved = value }
            }
        }
        // Provide the required island title, then paste into the source field. The editor promotes
        // the multi-line bilingual content into list mode without altering it.
        rule.onNodeWithText("Island name").performTextReplacement("Viaje")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(raw)
        rule.waitFor("Edit as pairs")
        val pasted = rule.onAllNodes(hasSetTextAction()).onFirst().fetchSemanticsNode()
        assertEquals(raw, pasted.config[SemanticsProperties.EditableText].text)
        rule.onNodeWithText("Save").performClick()
        rule.runOnIdle { assertEquals(raw, saved) }
    }

    @Test fun saveStaysReachableInAShortViewport() {
        val draft = IslandDraft().apply {
            title.setTextAndPlaceCursorAtEnd("En voyage")
            repeat(5) { phrases.add(Phrase("Hola", "Bonjour")) }
        }
        var submitted = ""
        rule.setContent {
            ShimaSanpoTheme {
                Column(Modifier.size(285.dp, 300.dp)) {
                    IslandEditor(draft, "es", "fr", false, {}, {}) { _, text -> submitted = text }
                }
            }
        }
        rule.onNodeWithText("Save").assertIsDisplayed().performClick()
        rule.runOnIdle { assertEquals(draft.text(), submitted) }
    }

    @Test fun sentenceActionSpeaksTheSourceAndTapStillUsesTheOriginalWordOffset() {
        val source = "Hola Luna"
        val line = StudyLine(
            "one", "demo/one", mapOf("text" to StudyForm("Original", "es", source)),
            listOf(mapOf("text" to 0..3), mapOf("text" to 5..8)),
        )
        var opened = -2
        rule.setContent {
            ShimaSanpoTheme {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LineText(line, "text", null, 26.sp, spaced = true, markers = true, ruby = false) { opened = it }
                }
            }
        }
        val sentence = rule.onNodeWithText(source)
        sentence.assertHasClickAction().performSemanticsAction(SemanticsActions.OnClick)
        rule.runOnIdle { assertEquals(-1, opened) }
        sentence.performTouchInput { click(percentOffset(.8f, .5f)) }
        rule.runOnIdle { assertEquals(5, opened) }
        val keyboard = InstrumentationRegistry.getInstrumentation()
        keyboard.sendKeyDownUpSync(KeyEvent.KEYCODE_TAB)
        sentence.assertIsFocused()
        keyboard.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
        rule.runOnIdle { assertEquals(-1, opened) }
    }

    @Test fun wordSelectorUsesAlignmentWhenTheTranslationReversesTheWords() {
        val line = StudyLine(
            "two", "demo/two", mapOf(
                "text" to StudyForm("Original", "es", "Muchas gracias."),
                "@fr" to StudyForm("French", "fr", "Merci beaucoup."),
            ),
            listOf(
                mapOf("text" to 0..5, "@fr" to 6..13),
                mapOf("text" to 7..13, "@fr" to 0..4),
            ),
        )
        val island = StudyIsland("demo/words", "Saludos", listOf(line))
        rule.setContent {
            ShimaSanpoTheme {
                Column { Reader(island, "fr", LocalContext.current, setOf("read")) }
            }
        }
        rule.onNodeWithText("Muchas gracias.").performSemanticsAction(SemanticsActions.OnClick)
        val next = rule.onNodeWithContentDescription("Increase word")
        next.performClick()
        rule.onNodeWithText("Muchas").assertExists()
        rule.onNodeWithText("beaucoup").assertExists()
        next.performClick()
        rule.onNodeWithText("gracias").assertExists()
        rule.onNodeWithText("Merci").assertExists()
        next.assertIsNotEnabled()
        rule.onNodeWithContentDescription("Word").performSemanticsAction(SemanticsActions.SetProgress) {
            assertTrue(it(0f))
        }
        rule.onNodeWithText("Sentence").assertExists()
        rule.onNodeWithText("Close").performClick()
        rule.onNodeWithText("Muchas gracias.").assertExists()
    }

    @Test fun meaningSizeInheritsTheLegacyReadingSizeAndCanThenChangeIndependently() {
        val study = "zh-Hans-SG"
        val line = StudyLine(
            "one", "display/one", mapOf(
                "text" to StudyForm("Original", study, "早上好。"),
                "latin" to StudyForm("Pinyin", "zh-Latn", "Zǎoshang hǎo."),
                "@en" to StudyForm("English", "en", "Good morning."),
            ), emptyList(),
        )
        val island = StudyIsland("display/meaning-size", "Morning greetings", listOf(line))
        val prefs = InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("study", Context.MODE_PRIVATE)
        val readingKey = readerPreference(study, "aidSize")
        val meaningKey = readerPreference(study, "meaningSize")
        val priorSizes = prefs.all.filterKeys { it == readingKey || it == meaningKey }
        prefs.edit { putInt(readingKey, 24); remove(meaningKey) }
        var session by mutableIntStateOf(0)

        fun assertSize(text: String, sp: Int) {
            val layouts = mutableListOf<TextLayoutResult>()
            val measurable = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)
            rule.onNode(hasText(text) and measurable, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(sp.sp, layouts.single().layoutInput.style.fontSize)
        }

        try {
            rule.setContent {
                ShimaSanpoTheme {
                    key(session) {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            Reader(island, "en", LocalContext.current, setOf("read"))
                        }
                    }
                }
            }
            assertSize("Zǎoshang hǎo.", 24)
            assertSize("Good morning.", 24)
            rule.onNodeWithText("Text options").performScrollTo().performClick()
            val switch = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
            for (section in listOf("Line", "Word", "Sentence")) {
                rule.onAllNodes(hasText("$section · Pinyin") and switch).assertCountEquals(1)
                rule.onAllNodes(hasText("$section · Meanings · English") and switch).assertCountEquals(1)
            }
            val linePinyin = rule.onNode(hasText("Line · Pinyin") and switch)
            linePinyin.performScrollTo().performClick().assertIsOff()
            rule.onNode(hasText("Word · Pinyin") and switch).assertIsOn()
            linePinyin.performScrollTo().performClick().assertIsOn()
            rule.onNodeWithContentDescription("Meanings · English")
                .performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(34f)) }
            rule.onNodeWithContentDescription("Reading")
                .performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(28f)) }
            assertSize("早上好。", 30)
            assertSize("Zǎoshang hǎo.", 28)
            assertSize("Good morning.", 34)
            rule.runOnIdle { session++ }
            assertSize("Zǎoshang hǎo.", 28)
            assertSize("Good morning.", 34)
        } finally {
            prefs.edit {
                remove(readingKey)
                remove(meaningKey)
                priorSizes.forEach { (key, value) -> if (value is Int) putInt(key, value) }
            }
        }
    }

    @Test fun theLineSliderJumpsToTheRequestedLineWithoutPlaying() {
        var current by mutableIntStateOf(0)
        var plays = 0
        rule.setContent {
            ShimaSanpoTheme {
                StudyTransport(current, 12, "Listen", false, { current += it }, null, false) { plays++ }
            }
        }
        rule.onNodeWithContentDescription("Line").performSemanticsAction(SemanticsActions.SetProgress) {
            assertTrue(it(8f))
        }
        rule.runOnIdle { assertEquals(7, current) }
        rule.onNodeWithContentDescription("Previous line").performClick()
        rule.runOnIdle { assertEquals(6, current) }
        rule.onNodeWithContentDescription("Next").performClick()
        rule.runOnIdle { assertEquals(7, current); assertEquals(0, plays) }
    }
}
