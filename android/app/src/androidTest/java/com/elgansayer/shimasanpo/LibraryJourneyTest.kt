package com.elgansayer.shimasanpo

import android.content.Context
import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.core.content.edit
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.core.interop.StudyPack
import com.elgansayer.shimasanpo.data.ContentStore
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class LibraryJourneyTest {
    @get:Rule val rule = createEmptyComposeRule()

    @Test fun keyboardSelectionAndReopeningAnInstalledCourseKeepTheBookmark() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val args = InstrumentationRegistry.getArguments()
        val context = instrumentation.targetContext
        val bytes = instrumentation.context.assets.open("hola.json").use { it.readBytes() }
        val course = Course("library-journey", "es", "Saludos", bytes.size.toLong(), ContentStore.sha256(bytes), "hola.json", 2, "")
        val island = StudyPack.read(bytes.decodeToString()).islands.single()
        val library = Library(context) { path ->
            check(path == course.path)
            bytes.inputStream()
        }
        val installed = library.courses.resolve("${course.id}.json")
        val cache = library.courses.resolve("catalog")
        val filesBefore = listOf(installed, cache).associateWith { if (it.isFile) it.readBytes() else null }
        val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
        val choiceKeys = listOf("learn", "meaning", "ui", "recent")
        val choicesBefore = choiceKeys.associateWith { prefs.getString(it, null) }
        val study = context.getSharedPreferences("study", Context.MODE_PRIVATE)
        val bookmarkBefore = if (study.contains(island.key)) study.getInt(island.key, 0) else null
        val nativePrefs = context.graph.prefs
        val nativeBefore = runBlocking { nativePrefs.current() }

        try {
            library.install(course)
            // Serve a cached catalog so opening the installed course stays offline.
            cache.writeText("""{"version":1,"courses":[{"id":"${course.id}","language":"es","title":"Saludos",
                "size":${course.size},"sha256":"${course.sha}","path":"hola.json","schema":2,"meanings":["fr"],"capabilities":[]}]}""")
            prefs.edit(commit = true) {
                putString("learn", "fr")
                putString("ui", "en")
                putString("meaning", "fr")
                putString("recent", island.key)
            }
            study.edit(commit = true) { putInt(island.key, 0) }
            runBlocking {
                nativePrefs.update {
                    it.copy(themeMode = args.getString("uiTheme") ?: "light", textScale = args.getString("uiTextScale")?.toInt() ?: 100)
                }
            }

            ActivityScenario.launch(MainActivity::class.java).use {
                rule.waitFor("Islands")
                rule.openTab("Settings")
                rule.openSettingsLink("Learning language")
                val french = rule.onNode(hasText("French") and hasClickAction())
                val spanish = rule.onNode(hasText("Spanish") and hasClickAction())
                french.assertIsDisplayed().assertIsSelected()
                spanish.assertIsDisplayed().assertIsNotSelected()
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_TAB)
                french.performSemanticsAction(SemanticsActions.RequestFocus)
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_TAB)
                spanish.assertIsFocused()
                capture("focus")
                instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
                rule.waitFor("Reading and appearance")
                rule.waitUntil(15_000) { prefs.getString("learn", null) == "es" }
                rule.openSettingsLink("Learning language")
                spanish.assertIsDisplayed().assertIsSelected()
                capture("selection")

                rule.openTab("Islands")
                rule.waitFor("Continue lesson")
                capture("landing")
                rule.onNodeWithText("Continue lesson").performClick()
                rule.waitFor("Bonjour, María !")
                rule.onNodeWithContentDescription("Next").performScrollTo().performClick()
                rule.waitFor("Merci beaucoup.")
                rule.waitUntil(15_000) { study.getInt(island.key, 0) == 1 }
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                rule.waitFor("Line 2 / 3")
                rule.onNodeWithText("Continue lesson").performClick()
                rule.waitFor("Merci beaucoup.")
                capture("reopened")
            }
        } finally {
            filesBefore.forEach { (file, data) -> if (data == null) file.delete() else file.writeBytes(data) }
            prefs.edit(commit = true) { choicesBefore.forEach { (key, value) -> putString(key, value) } }
            study.edit(commit = true) {
                if (bookmarkBefore == null) remove(island.key) else putInt(island.key, bookmarkBefore)
            }
            runBlocking { nativePrefs.update { it.copy(themeMode = nativeBefore.themeMode, textScale = nativeBefore.textScale) } }
        }
    }

    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("uiCapture") != "true") return
        rule.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            File(instrumentation.targetContext.cacheDir, "ui-library-$name.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            bitmap.recycle()
        }
    }
}
