package com.elgansayer.shimasanpo

import android.graphics.Bitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.elgansayer.shimasanpo.ui.withSetting
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class IslandsComponentsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun choosingALevelPersistsAndThePersonalIslandActionOpensTheBuilder() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val graph = instrumentation.targetContext.graph
        val args = InstrumentationRegistry.getArguments()
        val theme = args.getString("uiTheme") ?: "light"
        val textScale = args.getString("uiTextScale")?.toInt() ?: 100
        val nativeBefore = runBlocking { graph.prefs.current() }

        runBlocking { graph.prefs.update { it.copy(themeMode = theme, textScale = textScale) } }
        try {
            rule.finishOnboarding()
            rule.waitUntil(15_000) { graph.native.value.themeMode == theme && graph.native.value.textScale == textScale }
            val repo = runBlocking { graph.ready.await().repo }
            val filterBefore = repo.state.value.settingString("levelFilter")
            try {
                val scroll = rule.onAllNodes(hasScrollToNodeAction()).onFirst()
                val radio = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
                val n4 = hasText("N4") and radio
                val n5 = hasText("N5") and radio
                val mine = hasText("My islands") and radio

                capture("top")
                scroll.performScrollToNode(n5)
                rule.onNode(n5).performClick().assertIsSelected()
                rule.onNode(n4).assertIsNotSelected().performClick().assertIsSelected()
                rule.waitFor("Everyday plans")
                rule.waitUntil(15_000) { repo.state.value.settingString("levelFilter") == "N4" }
                capture("levels")

                scroll.performScrollToNode(mine)
                rule.onNode(mine).performClick().assertIsSelected()
                rule.onNodeWithText("New island").performScrollTo()
                capture("personal")
                rule.onNodeWithText("New island").performClick()
                rule.waitFor("New personal island")
                rule.waitUntil(15_000) { repo.state.value.settingString("levelFilter") == "N4" }
            } finally {
                runBlocking { repo.update { it.withSetting("levelFilter", filterBefore) } }
            }
        } finally {
            runBlocking { graph.prefs.update { it.copy(themeMode = nativeBefore.themeMode, textScale = nativeBefore.textScale) } }
        }
    }

    /** The evidence run optionally keeps full device captures in the debug app's cache directory. */
    private fun capture(name: String) {
        if (InstrumentationRegistry.getArguments().getString("uiCapture") != "true") return
        rule.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val bitmap = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        try {
            File(instrumentation.targetContext.cacheDir, "ui-pilot-$name.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
        } finally {
            bitmap.recycle()
        }
    }
}
