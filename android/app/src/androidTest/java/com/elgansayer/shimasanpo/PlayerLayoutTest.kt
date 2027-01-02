package com.elgansayer.shimasanpo

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.elgansayer.shimasanpo.playback.PlayerView
import com.elgansayer.shimasanpo.ui.screens.PhaseLine
import com.elgansayer.shimasanpo.ui.theme.DarkTokens
import com.elgansayer.shimasanpo.ui.theme.ShimaSanpoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class PlayerLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test fun theNarrowPromptKeepsJapaneseWholeAndAnnouncesOneDuration() {
        val prompt = "Say it in Japanese"
        rule.setContent {
            ShimaSanpoTheme(DarkTokens, textScale = 2f) {
                Box(Modifier.width(172.dp)) {
                    PhaseLine(PlayerView(inGap = true, gapMs = 5_000, clipLabel = prompt), announce = true)
                }
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText(prompt).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertFalse(layout.hasVisualOverflow)
        assertEquals(layout.getLineForOffset(prompt.indexOf("Japanese")), layout.getLineForOffset(prompt.lastIndex))
        rule.onNodeWithContentDescription("5 s pause").assertIsDisplayed()
    }
}
