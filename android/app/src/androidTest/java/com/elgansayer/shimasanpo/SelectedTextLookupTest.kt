package com.elgansayer.shimasanpo

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SelectedTextLookupTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun selectionMenuShowsDictionaryAndReturnsWithoutReplacingText() {
        val intent = selection("猫")
        val resolved = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        assertEquals(SelectedTextLookupActivity::class.java.name, resolved?.activityInfo?.name)

        ActivityScenario.launchActivityForResult<SelectedTextLookupActivity>(intent).use { scenario ->
            waitForCat()
            scenario.recreate()
            waitForCat()
            rule.onNodeWithContentDescription("Close lookup").performClick()
            assertEquals(Activity.RESULT_CANCELED, scenario.result.resultCode)
            assertEquals(null, scenario.result.resultData)
        }
    }

    @Test fun sentenceSelectionShowsRecognizedWords() {
        ActivityScenario.launch<SelectedTextLookupActivity>(selection("駅へ行く。")).use {
            rule.waitUntil(15_000) {
                rule.onAllNodesWithText("Words in this selection").fetchSemanticsNodes().isNotEmpty()
            }
            rule.onNodeWithText("駅").assertExists()
        }
    }

    @Test fun lookupExplainsUnsupportedAndOversizedSelections() {
        ActivityScenario.launch<SelectedTextLookupActivity>(selection("plain English")).use {
            rule.onNodeWithText("Select a Japanese word or sentence to look it up.").assertExists()
        }
        ActivityScenario.launch<SelectedTextLookupActivity>(selection("猫".repeat(241))).use {
            rule.onNodeWithText("Select a shorter passage to look up.").assertExists()
        }
    }

    private fun selection(text: String): Intent = Intent(Intent.ACTION_PROCESS_TEXT)
        .setType("text/plain").setPackage(context.packageName)
        .putExtra(Intent.EXTRA_PROCESS_TEXT, text)
        .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)

    private fun waitForCat() {
        rule.waitUntil(15_000) {
            rule.onAllNodesWithText("domestic cat", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("ねこ").assertExists()
    }
}
