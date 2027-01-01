package com.elgansayer.shimasanpo

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.elgansayer.shimasanpo.core.interop.StudyPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandDraftTest {
    @Test fun durableSnapshotRestoresEveryPastedPairForEditing() {
        val original = IslandDraft().apply { restore("Viaje", "Hola|Bonjour\nGracias|") }
        assertEquals("Viaje", original.title.text.toString())
        assertEquals("Hola|Bonjour\nGracias|", original.text())
        assertTrue(original.canSave())
        original.toggleList()
        assertEquals("Bonjour", original.phrases[0].translation.text.toString())
        assertEquals("", original.phrases[1].translation.text.toString())
    }

    @Test fun pairsRoundTripThroughTheExistingMultilineFormat() {
        val draft = IslandDraft()
        draft.title.setTextAndPlaceCursorAtEnd("En voyage")
        draft.phrases[0] = Phrase("¡Hola!", "Bonjour !")
        draft.phrases.add(Phrase("¿Dónde?", "Où ? | à Paris"))
        draft.toggleList()
        assertEquals("¡Hola!|Bonjour !\n¿Dónde?|Où ? | à Paris", draft.text())
        draft.list!!.setTextAndPlaceCursorAtEnd(draft.text() + "\nAdiós")
        draft.toggleList()
        assertEquals("Où ? | à Paris", draft.phrases[1].translation.text.toString())
        assertEquals("", draft.phrases[2].translation.text.toString())
        assertTrue(draft.canSave())
        val saved = StudyPack.create("es-MX", "fr", draft.title.text.toString(), draft.text()).islands.single()
        assertEquals(listOf("¡Hola!", "¿Dónde?", "Adiós"), saved.items.map { it.forms.getValue("text").text })
        assertEquals("Bonjour !", saved.items.first().forms.getValue("@fr").text)
    }

    @Test fun pastingAListMakesEverySeparatorVisibleBeforeSaving() {
        val draft = IslandDraft().apply { title.setTextAndPlaceCursorAtEnd("Viaje") }
        val raw = "¡Hola!|Bonjour !\r\nGracias|Merci"
        draft.phrases.first().source.setTextAndPlaceCursorAtEnd(raw)
        assertTrue(draft.pastedList)
        assertFalse(draft.canSave())
        draft.toggleList()
        assertEquals(raw, draft.text())
        assertTrue(draft.canSave())
        draft.toggleList()
        assertEquals("Gracias", draft.phrases.last().source.text.toString())
        assertEquals("Merci", draft.phrases.last().translation.text.toString())
        draft.phrases.last().translation.setTextAndPlaceCursorAtEnd("Merci | à toi")
        assertFalse(draft.pastedList)
        draft.phrases.last().translation.setTextAndPlaceCursorAtEnd("Merci\nAdiós|Au revoir")
        assertTrue(draft.pastedList)
        draft.toggleList()
        assertEquals("¡Hola!|Bonjour !\nGracias|Merci\nAdiós|Au revoir", draft.text())
    }

    @Test fun oversizedPasteStaysEditableWithoutExpandingThousandsOfRows() {
        val draft = IslandDraft().apply { title.setTextAndPlaceCursorAtEnd("Viaje") }
        draft.toggleList()
        draft.list!!.setTextAndPlaceCursorAtEnd("Hola\n".repeat(StudyPack.MAX_LINES))
        assertTrue(draft.canSave())
        draft.list!!.setTextAndPlaceCursorAtEnd(draft.text() + "Adiós")
        assertFalse(draft.canSave())
        draft.toggleList()
        assertEquals(StudyPack.MAX_LINES + 1, draft.lineCount)
        assertEquals(1, draft.phrases.size)
    }

    @Test fun blankExtraRowsAreFineButOrphanedMeaningsAreNotSaved() {
        val draft = IslandDraft()
        assertFalse(draft.canSave())
        draft.title.setTextAndPlaceCursorAtEnd("Example")
        assertFalse(draft.canSave())
        draft.phrases[0].source.setTextAndPlaceCursorAtEnd("ありがとう")
        draft.phrases.add(Phrase())
        assertTrue(draft.canSave())
        draft.phrases[1].translation.setTextAndPlaceCursorAtEnd("Meaning only")
        assertFalse(draft.canSave())
        draft.toggleList()
        assertFalse(draft.canSave())
        draft.clear()
        assertEquals("", draft.title.text.toString())
        assertEquals("", draft.text())
        assertEquals(1, draft.phrases.size)
    }
}
