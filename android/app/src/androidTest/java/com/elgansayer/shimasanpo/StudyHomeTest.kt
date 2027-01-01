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
            activityRule.scenario.recreate()
            runOnIdle { activity.onBackPressedDispatcher.onBackPressed() }
            waitFor("Shima Sanpo")
            onNodeWithContentDescription("App language").performClick()
            onNodeWithText("Français").performClick()
            waitFor("Shima Sanpo")
            onNodeWithText(if (shows("Choisir une langue")) "Choisir une langue" else "Langue étudiée").performClick()
            onNode(hasSetTextAction()).performTextReplacement("es")
            onNodeWithText("Espagnol").performClick()
            waitFor("Shima Sanpo")
            onNodeWithText("Traductions").performClick()
            onNode(hasSetTextAction()).performTextReplacement("fr")
            onNodeWithText("Français").performClick()
            waitFor("Shima Sanpo")
            onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasTestTag("library-create"))
            waitUntil(15_000) { onAllNodes(hasTestTag("library-create") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithTag("library-create").performClick()
            if (shows("New island")) onNodeWithText("New island").performClick()
            if (shows("Modifier par paires")) onNodeWithText("Modifier par paires").performScrollTo().performClick()
            onNodeWithText("Nom de l’île").performTextReplacement("Prueba")
            val pairFields = onAllNodes(hasSetTextAction())
            pairFields[0].performTextReplacement("¡Hola!")
            pairFields[1].performTextReplacement("Bonjour !")
            // Recreate immediately after typing, before waiting for a frame or clearing the keyboard.
            activityRule.scenario.recreate()
            waitFor("Enregistrer")
            onAllNodes(hasSetTextAction() and hasText("Prueba")).assertCountEquals(1)
            onAllNodes(hasSetTextAction() and hasText("¡Hola!")).assertCountEquals(1)
            onAllNodes(hasSetTextAction() and hasText("Bonjour !")).assertCountEquals(1)
            onNodeWithText("Enregistrer").performClick()
            waitFor("Écouter")
            onNodeWithText("Prueba").assertExists()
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
