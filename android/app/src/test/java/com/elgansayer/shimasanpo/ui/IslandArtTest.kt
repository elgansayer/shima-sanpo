package com.elgansayer.shimasanpo.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class IslandArtTest {
    @Test
    fun coloursFromPersonalIslandsMustBeSixHexDigits() {
        val fallback = 0xFF123456L
        for (invalid in listOf(null, "", "#abcd", "#-00001", "+00001", " 00001", "#ffgg88", "00112233")) {
            assertEquals(invalid, fallback, IslandArt.parseColor(invalid, fallback))
        }
        assertEquals(0xFFAABBCCL, IslandArt.parseColor("#AaBbCc"))
        assertEquals(0xFF000001L, IslandArt.parseColor("000001"))
    }
}
