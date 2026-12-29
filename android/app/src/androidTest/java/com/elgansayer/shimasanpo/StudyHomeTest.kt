package com.elgansayer.shimasanpo

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class StudyHomeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun personalIslandKeepsStudyPairAcrossMenuChange() {
        with(rule) {
            runOnIdle { activity.onBackPressedDispatcher.onBackPressed() }
            waitFor("Français")
            onNodeWithText("Français").performClick()
            onAllNodes(hasSetTextAction())[0].performTextReplacement("es")
            onAllNodes(hasSetTextAction())[1].performTextReplacement("fr")
            onNodeWithText("Créer").performClick()
            onAllNodes(hasSetTextAction())[2].performTextReplacement("Prueba")
            onAllNodes(hasSetTextAction())[3].performTextReplacement("¡Hola!|Bonjour !")
            onNodeWithText("Enregistrer").performScrollTo().performClick()
            waitFor("Prueba · es")
            onNodeWithText("Prueba · es").performClick()
            onNodeWithText("Bonjour !").assertExists()
            onNodeWithText("English").performClick()
            onNodeWithText("¡Hola!").assertExists()
            onNodeWithText("Bonjour !").assertExists()
            onNodeWithText("Review").performScrollTo().performClick()
            onNodeWithText("¡Hola!").assertDoesNotExist()
            onNodeWithText("Reveal").performClick()
            onNodeWithText("¡Hola!").assertExists()
        }
    }
}
