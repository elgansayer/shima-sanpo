package com.elgansayer.shimasanpo

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import com.elgansayer.shimasanpo.ui.words.PitchAccentDetails
import org.junit.Rule
import org.junit.Test

class PitchAccentDetailsTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun bundledWordExposesBothContoursAsTextAndRequiresItsReading() {
        var reading by mutableStateOf("はちがつ")
        rule.setContent {
            ShimaSanpoTheme { PitchAccentDetails("八月", reading) }
        }
        val title = "Tokyo pitch accent"
        rule.waitUntil(15_000) { rule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() }
        val text = "は low, ち high, が high, つ high, が (example particle)"
        rule.onNodeWithText("$text high").assertIsDisplayed()
        rule.onNodeWithText("$text low").assertIsDisplayed()

        rule.runOnIdle { reading = "はちげつ" }
        rule.onNodeWithText(title).assertDoesNotExist()
    }
}
