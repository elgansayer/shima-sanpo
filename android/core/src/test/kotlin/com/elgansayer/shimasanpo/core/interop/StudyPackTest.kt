package com.elgansayer.shimasanpo.core.interop

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class StudyPackTest {
    @Test fun frenchAndSpanishHaveDifferentWordOrder() {
        val raw = File(System.getProperty("ri.specDir"), "courses/hola.json").readText()
        val lines = StudyPack.read(raw).islands.single().items
        assertEquals(6..13, lines[1].highlight("text", 0, "@fr"))
        assertEquals(7..13, lines[1].highlight("@fr", 0, "text"))
        assertEquals("¡Hasta mañana!".indices, lines.last().highlight("text", null, "text"))
        assertNull(lines.first().token("text", 5))
    }

    @Test fun personalRoundTrip() {
        val pack = StudyPack.create("ar-EG", "zh-Hant", "درس", "أهلاً!|你好！\né")
        val copy = StudyPack.read(pack.source.toString())
        assertEquals(pack, copy)
        assertEquals("你好！", copy.islands.single().items.first().forms["@zh-hant"]?.text)
        assertFalse(copy.islands.single().items.last().forms.containsKey("@zh-hant"))
    }
}
