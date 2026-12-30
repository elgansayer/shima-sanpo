package com.elgansayer.shimasanpo

import com.elgansayer.shimasanpo.core.interop.StudyPack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandDraftTest {
    @Test fun pairsRoundTripThroughTheExistingMultilineFormat() {
        val draft = IslandDraft()
        draft.title = "En voyage"
        draft.phrases[0].apply { source = "¡Hola!"; translation = "Bonjour !" }
        draft.phrases.add(Phrase("¿Dónde?", "Où ? | à Paris"))
        draft.toggleList()
        assertEquals("¡Hola!|Bonjour !\n¿Dónde?|Où ? | à Paris", draft.list)
        draft.list += "\nAdiós"
        draft.toggleList()
        assertEquals("Où ? | à Paris", draft.phrases[1].translation)
        assertEquals("", draft.phrases[2].translation)
        assertTrue(draft.canSave())
        val saved = StudyPack.create("es-MX", "fr", draft.title, draft.text()).islands.single()
        assertEquals(listOf("¡Hola!", "¿Dónde?", "Adiós"), saved.items.map { it.forms.getValue("text").text })
        assertEquals("Bonjour !", saved.items.first().forms.getValue("@fr").text)
    }

    @Test fun pastingAListMakesEverySeparatorVisibleBeforeSaving() {
        val draft = IslandDraft().apply { title = "Viaje" }
        val raw = "¡Hola!|Bonjour !\r\nGracias|Merci"
        draft.update(draft.phrases.first(), true, raw)
        assertEquals(raw, draft.list)
        assertTrue(draft.canSave())
        draft.toggleList()
        assertEquals("Gracias", draft.phrases.last().source)
        assertEquals("Merci", draft.phrases.last().translation)
        draft.update(draft.phrases.last(), false, "Merci | à toi")
        assertEquals(null, draft.list)
        draft.update(draft.phrases.last(), false, "Merci\nAdiós|Au revoir")
        assertEquals("¡Hola!|Bonjour !\nGracias|Merci\nAdiós|Au revoir", draft.list)
    }

    @Test fun oversizedPasteStaysEditableWithoutExpandingThousandsOfRows() {
        val draft = IslandDraft().apply { title = "Viaje" }
        draft.list = "Hola\n".repeat(StudyPack.MAX_LINES)
        assertTrue(draft.canSave())
        draft.list += "Adiós"
        assertFalse(draft.canSave())
        draft.toggleList()
        assertEquals(StudyPack.MAX_LINES + 1, draft.lineCount)
        assertEquals(1, draft.phrases.size)
    }

    @Test fun blankExtraRowsAreFineButOrphanedMeaningsAreNotSaved() {
        val draft = IslandDraft()
        assertFalse(draft.canSave())
        draft.title = "Example"
        assertFalse(draft.canSave())
        draft.phrases[0].source = "ありがとう"
        draft.phrases.add(Phrase())
        assertTrue(draft.canSave())
        draft.phrases[1].translation = "Meaning only"
        assertFalse(draft.canSave())
        draft.toggleList()
        assertFalse(draft.canSave())
        draft.clear()
        assertEquals("", draft.title)
        assertEquals("", draft.text())
        assertEquals(1, draft.phrases.size)
    }
}
