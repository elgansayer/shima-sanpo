package com.elgansayer.shimasanpo

import android.content.Context
import androidx.core.content.edit
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

class StudyHomeTest {
    private val rule = createAndroidComposeRule<MainActivity>()

    private val library = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("library", Context.MODE_PRIVATE)

    @get:Rule val fixture: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        private lateinit var previous: Map<String, String?>

        override fun before() {
            previous = listOf("ui", "learn", "meaning", "recent").associateWith { library.getString(it, null) }
            library.edit(commit = true) { putString("ui", "en"); putString("learn", "es"); putString("meaning", "en") }
        }

        override fun after() {
            library.edit(commit = true) { previous.forEach { (key, value) -> putString(key, value) } }
        }
    }).around(rule)

    @Test fun personalIslandKeepsStudyPairAcrossMenuChange() {
        with(rule) {
            waitFor("Islands")
            onNodeWithText("Settings").performClick()
            onNodeWithText("App language").performClick()
            onNodeWithText("Français").performClick()
            waitFor("Paramètres")
            onNodeWithText("Traductions").performClick()
            onNode(hasSetTextAction()).performTextReplacement("fr")
            onNodeWithText("Français").performClick()
            waitFor("Paramètres")
            onNodeWithText("Créer").performClick()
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
            waitFor("Review · Prueba")
            onNodeWithText("Review · Prueba").performScrollTo().performClick()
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
