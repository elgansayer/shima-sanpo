package com.elgansayer.shimasanpo

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedStudyTest {
    @get:Rule val rule = createEmptyComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun cancelDiscardsSelectionAndReturnsToCaller() {
        val intent = share("猫がいます。駅へ行く。")
        val resolved = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        assertEquals(SharedStudyActivity::class.java.name, resolved?.activityInfo?.name)

        ActivityScenario.launchActivityForResult<SharedStudyActivity>(intent).use { scenario ->
            val sentence = hasText("Save sentence") and hasText("猫がいます。")
            rule.waitUntil(15_000) { rule.onAllNodes(sentence).fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText("Study shared text").assertExists()
            rule.onNodeWithText("Save selected").assertIsNotEnabled()
            rule.onNode(sentence).performClick()
            rule.onNodeWithText("Save selected").assertIsEnabled()
            scenario.recreate()
            rule.onNodeWithText("Save selected").assertIsEnabled()
            rule.onNodeWithText("Cancel").performClick()
            assertEquals(Activity.RESULT_CANCELED, scenario.result.resultCode)
            assertNull(scenario.result.resultData)
        }

        ActivityScenario.launchActivityForResult<SharedStudyActivity>(intent).use { scenario ->
            rule.waitUntil(15_000) {
                rule.onAllNodes(hasText("Save selected")).fetchSemanticsNodes().isNotEmpty()
            }
            rule.onNodeWithText("Save selected").assertIsNotEnabled()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            assertEquals(Activity.RESULT_CANCELED, scenario.result.resultCode)
            assertNull(scenario.result.resultData)
        }
    }

    @Test fun unsupportedShareCannotBeSaved() {
        ActivityScenario.launchActivityForResult<SharedStudyActivity>(share("https://example.com/article")).use { scenario ->
            rule.onNodeWithText("Share plain Japanese text to study it offline.").assertExists()
            rule.onNodeWithText("Save selected").assertDoesNotExist()
            rule.onNodeWithText("Cancel").performClick()
            assertEquals(Activity.RESULT_CANCELED, scenario.result.resultCode)
            assertNull(scenario.result.resultData)
        }
    }

    private fun share(text: String): Intent = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .setPackage(context.packageName)
        .putExtra(Intent.EXTRA_TEXT, text)
}
