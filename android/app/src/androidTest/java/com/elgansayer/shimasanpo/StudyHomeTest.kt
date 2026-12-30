package com.elgansayer.shimasanpo

import android.content.Context
import androidx.core.content.edit
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Rule
import org.junit.Test

class StudyHomeTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val library = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("library", Context.MODE_PRIVATE)
    private val previous = listOf("ui", "learn", "meaning", "recent").associateWith { library.getString(it, null) }

    @After fun restoreLibraryChoices() {
        library.edit { previous.forEach { (key, value) -> putString(key, value) } }
    }

    @Test fun personalIslandKeepsStudyPairAcrossMenuChange() {
        library.edit { putString("ui", "en") }
        with(rule) {
            runOnIdle { activity.onBackPressedDispatcher.onBackPressed() }
            waitFor("Shima Sanpo")
            onNodeWithContentDescription("App language").performClick()
            onNodeWithText("Français").performClick()
            waitFor("Créer")
            onNodeWithText(if (shows("Choisir une langue")) "Choisir une langue" else "Langue étudiée").performClick()
            onNode(hasSetTextAction()).performTextReplacement("es")
            onNodeWithText("Espagnol").performClick()
            onNodeWithText("Traductions").performClick()
            onNode(hasSetTextAction()).performTextReplacement("fr")
            onNodeWithText("Français").performClick()
            onNodeWithText("Créer").performClick()
            onAllNodes(hasSetTextAction())[0].performTextReplacement("Prueba")
            onAllNodes(hasSetTextAction())[1].performTextReplacement("¡Hola!")
            onAllNodes(hasSetTextAction())[2].performTextReplacement("Bonjour !")
            // Recreate immediately after typing, before waiting for a frame or clearing the keyboard.
            activityRule.scenario.recreate()
            waitFor("Enregistrer")
            onNodeWithText("Prueba").assertExists()
            onNodeWithText("¡Hola!").assertExists()
            onNodeWithText("Bonjour !").assertExists()
            onNodeWithText("Enregistrer").performClick()
            waitFor("Shima Sanpo")
            waitFor("Prueba")
            onNodeWithText("Prueba").performClick()
            onNodeWithText("Bonjour !").assertExists()
            onNodeWithText("Vitesse de lecture", substring = true).performScrollTo().performClick()
            onNodeWithContentDescription("Augmenter · Vitesse de lecture").assertExists()
            onNodeWithContentDescription("Fermer · Vitesse de lecture").performScrollTo().performClick()
            onNodeWithContentDescription("Langue de l’application").performClick()
            onNodeWithText("English").performClick()
            onNodeWithText("¡Hola!").assertExists()
            onNodeWithText("Bonjour !").assertExists()
            waitFor("Review")
            onNodeWithText("Review").performScrollTo().performClick()
            onNodeWithText("¡Hola!").assertDoesNotExist()
            onNodeWithText("Reveal").performClick()
            onNodeWithText("¡Hola!").assertExists()
            activityRule.scenario.recreate()
            waitFor("Remembered")
            onNodeWithText("Bonjour !").assertExists()
            onNodeWithText("¡Hola!").assertExists()
            onNodeWithText("Remembered").assertIsEnabled().performClick()
            waitFor("Reveal")
        }
    }
}
