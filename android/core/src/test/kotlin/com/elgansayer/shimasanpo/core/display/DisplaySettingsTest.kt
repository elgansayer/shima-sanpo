package com.elgansayer.shimasanpo.core.display

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplaySettingsTest {
    private val changed = DisplaySettings(
        japaneseSp = 60, readingScale = 180, romajiScale = 90, englishScale = 200, letterGap = LetterGap.WIDEST, wordGap = WordGap.NONE,
        lineGap = LineGap.EXTRA, kanaReading = KanaReading.ABOVE, playerRomaji = false, wordRomaji = false, englishShown = false,
        colourWords = true, underlineWords = true, japaneseFont = JapaneseFont.CLEAR, appFont = AppFont.CLEAR, bold = true, reduceMotion = true,
    )

    @Test fun `every setting survives saving and loading`() {
        assertEquals(changed, DisplaySettings.from(changed.toJson()))
        assertEquals(DisplaySettings(), DisplaySettings.from(DisplaySettings().toJson()))
        assertEquals(changed, DisplaySettings.from(JsonObject(emptyMap()), changed))
        assertEquals(changed, DisplaySettings.from(null, changed))
    }

    @Test fun `unknown values keep the current choice and sizes stay in range`() {
        val d = DisplaySettings.from(buildJsonObject {
            put("letterGap", "huge"); put("wordGap", 3); put("japaneseSp", 900); put("englishScale", 1); put("bold", "yes"); put("reduceMotion", "never"); put("kanaReading", "sideways")
        }, changed)
        assertEquals(LetterGap.WIDEST, d.letterGap)
        assertEquals(WordGap.NONE, d.wordGap)
        assertEquals(KanaReading.ABOVE, d.kanaReading)
        assertEquals(DisplaySettings.JAPANESE_SP.last, d.japaneseSp)
        assertEquals(DisplaySettings.PART_SCALE.first, d.englishScale)
        assertTrue(d.bold)
        assertTrue(d.reduceMotion)
        assertEquals(0, DisplaySettings.from(buildJsonObject { put("japaneseSp", 0) }, changed).japaneseSp)
    }

    @Test fun `gaps grow from none to extra wide`() {
        assertEquals(0f, LetterGap.NONE.em)
        assertEquals(0f, WordGap.NONE.em)
        assertEquals(LetterGap.entries.map { it.em }, LetterGap.entries.map { it.em }.sorted().distinct())
        assertEquals(WordGap.entries.map { it.em }, WordGap.entries.map { it.em }.sorted().distinct())
        // A word gap is always easier to see than the letter gap of the same name.
        for ((l, w) in LetterGap.entries.zip(WordGap.entries).drop(1)) assertTrue(w.em >= l.em * 3)
    }
}
