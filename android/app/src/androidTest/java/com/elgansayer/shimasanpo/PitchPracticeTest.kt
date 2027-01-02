package com.elgansayer.shimasanpo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.words.PitchAccentDetails
import org.junit.Rule
import org.junit.Test

class PitchPracticeTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun practiceIsOfferedOnlyForVerifiedPitchEntry() {
        var reading by mutableStateOf("はちがつ")
        rule.setContent {
            ShimaSanpoTheme { PitchAccentDetails("八月", reading) }
        }
        rule.waitUntil(15_000) {
            rule.onAllNodesWithText("Practice pronunciation").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Practice pronunciation").performClick()
        rule.onNodeWithText("Record word").assertIsDisplayed()
        rule.onNodeWithText("Replay").assertIsDisplayed()
        rule.onNodeWithText(
            "Local only: your recording stays in memory for this screen, is discarded when you leave, and never affects review scores. Unvoiced sounds and uncertain pitch stay blank.",
        ).assertIsDisplayed()

        rule.runOnIdle { reading = "はちげつ" }
        rule.onNodeWithText("Practice pronunciation").assertDoesNotExist()
    }
}
