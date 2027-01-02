package com.elgansayer.shimasanpo

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.core.content.edit
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.interop.StudyPack
import com.elgansayer.shimasanpo.data.NativeSettings
import com.elgansayer.shimasanpo.data.PracticeProfile
import com.elgansayer.shimasanpo.ui.theme.ThemeAccent
import com.elgansayer.shimasanpo.ui.theme.UiDensity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

class LanguageOnboardingTest {
    private val rule = createAndroidComposeRule<MainActivity>()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefs get() = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private val store get() = Library(context)
    private val sample = StudyPack.read("""
            {"format":"island-pack","version":2,"language":"zh",
             "app":{"id":"language-test","name":"Language test"},
             "islands":[{"id":"greetings","name":"Chinese greetings fixture","items":[
                {"id":"hello","kind":"sentence","text":"你好！","translation":{"en":"Hello!"},
                 "forms":{
                   "pinyin":{"tag":"zh-Latn","system":"Pinyin","latin":true,"text":"Nǐ hǎo!"},
                   "zhuyin":{"tag":"zh-Bopo","system":"Zhuyin","text":"ㄋㄧˇ ㄏㄠˇ！"}
                 }}
             ]}]}
        """.trimIndent())

    // Prepare a cold start ahead of the activity rule. Recreation must keep a live course.
    @get:Rule val fixture: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        private lateinit var previous: Map<String, String?>
        private lateinit var previousNative: NativeSettings

        override fun before() {
            previous = listOf("ui", "learn", "meaning", "recent").associateWith { prefs.getString(it, null) }
            previousNative = runBlocking { context.graph.prefs.current() }
            store.save(sample)
            prefs.edit(commit = true) { remove("learn"); putString("ui", "en"); putString("meaning", "en") }
        }

        override fun after() {
            prefs.edit(commit = true) { previous.forEach { (key, value) -> putString(key, value) } }
            runBlocking { context.graph.prefs.update { previousNative } }
            store.packs().filter { it.second.source == sample.source }.forEach { it.first.delete() }
        }
    }).around(rule)

    @Test fun explicitChineseSelectionSurvivesRecreationAndSupportsSwitching() {
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Choose a language").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Continue").assertIsNotEnabled()
        rule.onNode(hasSetTextAction()).performTextReplacement("zh")
        rule.onNodeWithText("Chinese", substring = false).performClick()
        assertEquals(null, prefs.getString("learn", null))
        rule.onNodeWithText("Continue").performClick()
        rule.waitFor("Set up your display")
        assertEquals(null, prefs.getString("learn", null))
        rule.onNodeWithContentDescription("Text size").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(115f) }
        rule.onNodeWithContentDescription("Display size, Large").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Theme, Dark").performScrollTo().performClick()
        rule.onNodeWithText("Violet").performScrollTo().performClick()
        rule.onNodeWithText("Practice preferences (optional)").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Learning level, Beginner").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Main goal, Listening").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Daily practice").performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }
        rule.onNodeWithText("Finish setup").performScrollTo().performClick()
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Chinese greetings fixture").fetchSemanticsNodes().isNotEmpty() }
        assertEquals("zh", prefs.getString("learn", null))
        val saved = runBlocking { context.graph.prefs.current() }
        assertEquals(115, saved.textScale)
        assertEquals(UiDensity.LARGE, saved.uiDensity)
        assertEquals(ThemeAccent.VIOLET, saved.accent)
        assertEquals("dark", saved.themeMode)
        assertEquals(PracticeProfile("beginner", "listening", 10), saved.practice)
        rule.activityRule.scenario.recreate()
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Chinese greetings fixture").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Japanese course").assertDoesNotExist()

        rule.onNodeWithText("Continue lesson").performClick()
        rule.onNodeWithText("Nǐ hǎo!").assertExists()
        rule.onNodeWithText("ㄋㄧˇ ㄏㄠˇ！").assertExists()
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }

        rule.onNodeWithText("Settings").performClick()
        rule.onNodeWithText("Reading and appearance").performScrollTo().performClick()
        rule.onNodeWithText("Pinyin").performScrollTo().assertExists()
        rule.onNodeWithText("Zhuyin").performScrollTo().assertExists()
        rule.onNodeWithText("Japanese writing", substring = true).assertDoesNotExist()
        rule.runOnIdle { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.onNodeWithText("Learning language").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("ja")
        rule.onNodeWithText("Japanese", substring = false).performClick()
        assertEquals("ja", prefs.getString("learn", null))
        rule.onNodeWithText("Chinese greetings fixture").assertDoesNotExist()
        rule.waitFor("Change learning language")
        rule.onNodeWithText("Change learning language").performClick()
        rule.onNode(hasSetTextAction()).performTextReplacement("zh")
        rule.onNodeWithText("Chinese", substring = false).performClick()
        assertEquals("zh", prefs.getString("learn", null))
        rule.onNodeWithText("Islands").performClick()
        rule.waitUntil(15_000) { rule.onAllNodesWithText("Chinese greetings fixture").fetchSemanticsNodes().isNotEmpty() }
    }
}
