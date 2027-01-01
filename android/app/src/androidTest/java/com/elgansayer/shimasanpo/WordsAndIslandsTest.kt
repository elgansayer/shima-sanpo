package com.elgansayer.shimasanpo

import android.content.Intent
import android.net.Uri
import android.text.Spanned
import android.text.style.LocaleSpan
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.core.interop.IslandPack
import com.elgansayer.shimasanpo.core.session.Study
import com.elgansayer.shimasanpo.core.words.WordIslands
import androidx.lifecycle.ViewModelProvider
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.words.asShown
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Tapping a word, saving it to the Words island, and islands going out and coming back in. */
@RunWith(AndroidJUnit4::class)
class WordsAndIslandsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val graph = (context.applicationContext as ShimaSanpoApp).graph
    private fun state(): UserState = runBlocking { graph.ready.await().repo.state.value }

    @Before fun start(): Unit = runBlocking {
        graph.ready.await().repo.replaceAll(UserState(), "test")
        graph.prefs.update { it.copy(onboardingDone = false, display = DisplaySettings()) }
    }

    private fun openFirstIsland() {
        rule.finishOnboarding()
        rule.onAllNodesWithText("Island 1").onFirst().performClick()
        rule.waitFor("Play from line 1")
    }

    private val line = hasText("はじめまして ミナです。") and SemanticsMatcher("has a look-up action") { n ->
        n.config.getOrElseNullable(SemanticsActions.OnClick) { null }?.label == "Look up its words"
    }

    @Test fun aWordOpensFromItsLineAndIsSavedAndRemoved() {
        openFirstIsland()
        rule.onAllNodes(line).onFirst().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        rule.waitFor("Word 1 of 3")
        rule.onNodeWithText("Save to Words island").performClick()
        rule.waitFor("Saved to Words island")
        rule.waitUntil(5_000) { state().sentences.any { it.islandId == WordIslands.ID } }
        assertEquals("初めまして", state().sentences.single { it.islandId == WordIslands.ID }.ttsText)
        rule.onNodeWithContentDescription("Next word").performClick()
        rule.waitFor("Word 2 of 3")
        rule.onNodeWithContentDescription("Previous word").performClick()
        rule.onNodeWithText("Saved to Words island").performClick()
        rule.waitFor("Save to Words island")
        rule.waitUntil(5_000) { state().sentences.none { it.islandId == WordIslands.ID } }
    }

    @Test fun aWordCanStartANewIsland() {
        openFirstIsland()
        rule.onAllNodes(line).onFirst().performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
        rule.waitFor("Choose islands")
        rule.onNodeWithText("Choose islands").performScrollTo().performClick()
        rule.waitFor("Islands for this word")
        rule.onNodeWithText("New island").performClick()
        rule.waitFor("Make and save")
        rule.onNodeWithText("Island name").performTextInput("Greetings")
        rule.onNodeWithText("Make and save").performClick()
        rule.waitUntil(5_000) { state().sentences.isNotEmpty() }
        assertEquals(listOf("Greetings"), state().islands.map { it.name })
        assertEquals("初めまして", state().sentences.single().ttsText)
    }

    /** The course explains this line in phrases; a tap still opens one word, in the form a dictionary has. */
    @Test fun aPhraseOpensWordByWord() {
        rule.finishOnboarding()
        val content = runBlocking { graph.ready.await() }.content
        val phrase = content.courseIslands.flatMap { content.builtinLines(it.id) }.first { it.ttsText == "この自転車が乗りやすいからといって、丈夫だとは限らない。" }
        rule.runOnUiThread { ViewModelProvider(rule.activity)[AppModel::class.java].openWord(phrase.asShown(), phrase.kana.indexOf("のりやすい")) }
        rule.waitFor("to board or ride")
        rule.waitFor("In this phrase")
        rule.onNodeWithText("Save to Words island").performClick()
        rule.waitUntil(5_000) { state().sentences.any { it.islandId == WordIslands.ID } }
        assertEquals("乗る", state().sentences.single { it.islandId == WordIslands.ID }.ttsText)
    }

    /** TalkBack picks its voice from the text's own language tag, so every line must carry one. */
    @Test fun japaneseIsTaggedAsJapaneseForScreenReaders() {
        openFirstIsland()
        rule.onAllNodes(line).onFirst().performScrollTo()
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        var info: AccessibilityNodeInfo? = null
        rule.waitUntil(15_000) {
            info = automation.windows.firstNotNullOfOrNull { w -> find(w.root) { it.text?.startsWith("はじめまして ミナ") == true } } ?: find(automation.rootInActiveWindow) { it.text?.startsWith("はじめまして ミナ") == true }
            info != null
        }
        val found = checkNotNull(info)
        val text = found.text as? Spanned
        val tags = text?.getSpans(0, text.length, LocaleSpan::class.java)?.map { it.locales.toLanguageTags() }
        assertEquals(listOf("ja-JP"), tags)
        assertTrue("it can be activated", found.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK && it.label?.toString() == "Look up its words" })
    }

    private fun find(n: AccessibilityNodeInfo?, match: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (n == null) return null
        if (match(n)) return n
        for (i in 0 until n.childCount) find(n.getChild(i), match)?.let { return it }
        return null
    }

    @Test fun aPackFromAnotherAppIsShownBeforeItIsAdded() {
        rule.finishOnboarding()
        open("""{"format":"island-pack","version":1,"language":"ja","app":{"id":"kanapanel","name":"KanaPanel"},"islands":[{"id":"night","name":"Night sky","items":[
            {"id":"a","kind":"sentence","text":"星がきれいです。","kana":"ほしが きれいです。","translation":{"en":"The stars are beautiful."}}]}]}""")
        rule.waitFor("Import 1 island?")
        assertTrue("nothing is added before the learner agrees", state().customIslands.isEmpty())
        rule.onNodeWithText("Import").performClick()
        rule.waitFor("Imported")
        assertEquals("Night sky", state().islands.single().name)
        rule.onNodeWithText("Open island").performClick()
        rule.waitFor("The stars are beautiful.")
    }

    @Test fun realKanapanelV1ExportsPreviewImportReplayUpdateAndRejectByLanguage() {
        rule.finishOnboarding()
        openExport("kanapanel-ja-v1.json")
        rule.waitFor("Import 1 island?")
        assertTrue(state().customIslands.isEmpty())
        rule.onNodeWithText("Import").performClick()
        rule.waitFor("Imported")
        val firstId = state().sentences.first().id
        runBlocking {
            graph.ready.await().repo.updateStored {
                Study.answer(it, firstId, true, Study.Mode.MEANING, false, "2027-01-01")
            }
        }
        val installed = state()
        assertTrue(firstId in installed.progress.records)
        assertEquals(listOf("灯台のノート"), installed.islands.map { it.name })
        assertEquals(listOf("灯台でひと休みしましょう。", "灯台"), installed.sentences.map { it.ttsText })
        rule.onNodeWithText("Open island").performClick()
        rule.waitFor("Let’s rest at the lighthouse.")

        openExport("kanapanel-ja-replay-v1.json")
        rule.waitFor("Nothing new")
        rule.onNodeWithText("Close").performClick()
        assertEquals(installed.customSentences, state().customSentences)
        openExport("kanapanel-th-v1.json")
        rule.waitFor("Not imported")
        rule.onNodeWithText(IslandPack.NOT_JAPANESE).assertExists()
        rule.onNodeWithText("Close").performClick()
        assertEquals(installed.customIslands, state().customIslands)
        assertEquals(installed.customSentences, state().customSentences)

        openExport("kanapanel-ja-amended-v1.json")
        rule.waitFor("Import 1 island?")
        assertEquals(installed.customSentences, state().customSentences)
        rule.onNodeWithText("Import").performClick()
        rule.waitFor("Imported")
        assertEquals(installed.islands.map { it.id }, state().islands.map { it.id })
        assertEquals(installed.sentences.map { it.id }, state().sentences.map { it.id })
        assertEquals(listOf("Let’s take a break at the lighthouse.", "lighthouse"), state().sentences.map { it.english })
        assertEquals(installed.progress, state().progress)
        rule.onNodeWithText("Open island").performClick()
        rule.waitFor("Let’s take a break at the lighthouse.")
    }

    @Test fun realKanapanelThaiV2ImportsAndReadsThroughTheMultilingualLibrary() {
        rule.finishOnboarding()
        openExport("kanapanel-th-v2.json")
        rule.waitFor("Import island into Shima Sanpo")
        val library = Library(context)
        fun imported() = library.packs().firstOrNull { (_, pack) ->
            pack.islands.any { it.key == "kanapanel/series_9d65a5a612f61173" }
        }
        assertEquals(null, imported())
        rule.onNode(hasText("Import") and hasAnyAncestor(isDialog()) and hasClickAction()).performClick()
        rule.waitFor("Imported into your library.")
        val (file, pack) = requireNotNull(imported())
        try {
            val line = pack.islands.single().items.single()
            assertEquals("th", line.forms.getValue("text").language)
            assertEquals("th-latn", line.forms.getValue("latin").language)
            assertEquals("en", line.forms.getValue("@en").language)
            assertEquals("เรา พัก ที่ ท่าเรือ กัน เถอะ", line.forms.getValue("spaced").text)
            assertEquals("th", line.forms.getValue("spaced").language)
            val original = InstrumentationRegistry.getInstrumentation().context.assets
                .open("island-pack/examples/interop/kanapanel-th-v2.json").bufferedReader().use { it.readText() }
            assertEquals(kotlinx.serialization.json.Json.parseToJsonElement(original), pack.source)
            assertTrue(line.forms.values.all { it.audio == null })
            assertTrue(state().customIslands.isEmpty())
            rule.onNodeWithText("Open lesson").performClick()
            rule.waitFor("เราพักที่ท่าเรือกันเถอะ")
            rule.waitFor("Let’s rest at the pier.")
            rule.onNode(hasText("Review · สมุดริมทะเล") and hasClickAction()).performScrollTo().performClick()
            rule.waitFor("Reveal")
            rule.onNodeWithText("เราพักที่ท่าเรือกันเถอะ").assertDoesNotExist()
            rule.onNodeWithText("Reveal").performClick()
            rule.waitFor("เราพักที่ท่าเรือกันเถอะ")
            assertEquals("ja", context.getSharedPreferences("library", android.content.Context.MODE_PRIVATE).getString("learn", ""))
            openExport("kanapanel-th-v2.json")
            rule.waitFor("Import island into Shima Sanpo")
            rule.onNode(hasText("Import") and hasAnyAncestor(isDialog()) and hasClickAction()).performClick()
            rule.waitFor("This pack is already in your library.")
            rule.onNodeWithText("Close").performClick()
            assertEquals(file, imported()?.first)
        } finally {
            if (file.parentFile == library.personal) file.delete()
        }
    }

    @Test fun aSharedV2PackOpensTheLibraryEvenFromJapaneseStudy() {
        rule.finishOnboarding()
        open("""{"format":"island-pack","version":2,"language":"fi","app":{"id":"example"},"islands":[
            {"id":"night","name":"Night","items":[{"id":"a","text":"Hyvää yötä!","translation":{"et":"Head ööd!"}}]}]}""")
        rule.waitFor("Import island into Shima Sanpo")
        rule.onNodeWithText("Cancel").performClick()
        rule.waitFor("Japanese · JLPT and kanji")
        rule.waitFor("Continue lesson")
        assertTrue(state().customIslands.isEmpty())
    }

    @Test fun aNewerSharedPackExplainsTheVersionWithoutSaving() {
        rule.finishOnboarding()
        val library = Library(context)
        val before = library.archive()
        open("""{"format":"island-pack","version":3,"language":"fi","islands":[]}""")
        rule.waitFor("Import island into Shima Sanpo")
        rule.onNode(hasText("Import") and hasAnyAncestor(isDialog()) and hasClickAction()).performClick()
        rule.waitFor(IslandPack.NEWER)
        assertEquals(before, library.archive())
        assertTrue(state().customIslands.isEmpty())
        rule.onNodeWithText("Close").performClick()
        rule.waitFor("Japanese · JLPT and kanji")
    }

    @Test fun aFileThatIsNotAPackChangesNothing() {
        rule.finishOnboarding()
        open("""{"hello":"world"}""")
        rule.waitFor("Not imported")
        rule.onNodeWithText("Close").performClick()
        rule.waitUntil(15_000) { !rule.shows("Not imported") }
        assertTrue(state().customIslands.isEmpty())
    }

    private fun openExport(name: String) {
        val assets = InstrumentationRegistry.getInstrumentation().context.assets
        open(assets.open("island-pack/examples/interop/$name").bufferedReader().use { it.readText() })
    }

    /** Reuses a content URI the way a document provider does when the same file is revised. */
    private fun open(text: String) {
        val file = File(File(context.cacheDir, "shared").apply { mkdirs() }, "test.island-pack.json").apply { writeText(text) }
        val uri: Uri = FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".files", file)
        rule.runOnUiThread {
            rule.activity.startActivity(Intent(rule.activity, MainActivity::class.java).setAction(Intent.ACTION_VIEW).setDataAndType(uri, "application/json").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
    }
}
