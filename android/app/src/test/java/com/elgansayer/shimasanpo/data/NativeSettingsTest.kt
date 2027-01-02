package com.elgansayer.shimasanpo.data

import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.core.display.KanaReading
import com.elgansayer.shimasanpo.ui.theme.ThemeAccent
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import com.elgansayer.shimasanpo.ui.theme.UiDensity
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

class NativeSettingsTest {
    @Test fun appTextSizeRoundTripsAndRejectsUnknownSizes() {
        val base = NativeSettings()
        assertEquals(100, base.textScale)
        for (size in NativeSettings.TEXT_SCALE step 5) {
            assertEquals(size, NativeSettings.fromJson(base.copy(textScale = size).toJson(), base).textScale)
        }
        assertEquals(100, NativeSettings.fromJson(buildJsonObject { put("textScale", 400) }, base).textScale)
        assertEquals(100, NativeSettings.fromJson(buildJsonObject { put("textScale", JsonPrimitive("big")) }, base).textScale)
        assertEquals(130, NativeSettings.fromJson(buildJsonObject { }, base.copy(textScale = 130)).textScale)
    }

    @Test fun displaySizeAndAccentRoundTripWithSafeFallbacks() {
        val defaults = NativeSettings()
        assertEquals(UiDensity.STANDARD, defaults.uiDensity)
        assertEquals(ThemeAccent.TEAL, defaults.accent)
        for (density in UiDensity.entries) for (accent in ThemeAccent.entries) {
            val chosen = defaults.copy(uiDensity = density, accent = accent)
            assertEquals(chosen, NativeSettings.fromJson(chosen.toJson(), defaults))
            val olderBackup = buildJsonObject { put("textScale", 115) }
            assertEquals(chosen.copy(textScale = 115), NativeSettings.fromJson(olderBackup, chosen))
        }
        val invalid = buildJsonObject { put("uiDensity", "huge"); put("accent", "neon") }
        assertEquals(defaults, NativeSettings.fromJson(invalid, defaults))
    }

    @Test fun examTimeRoundTripsAndRejectsUnknownTimes() {
        val base = NativeSettings()
        assertEquals(150, NativeSettings.fromJson(base.copy(examTime = 150).toJson(), base).examTime)
        assertEquals(100, NativeSettings.fromJson(buildJsonObject { put("examTime", 900) }, base).examTime)
        assertEquals(125, NativeSettings.fromJson(buildJsonObject { }, base.copy(examTime = 125)).examTime)
    }

    @Test fun displayOptionsAndEveryThemeRoundTrip() {
        val base = NativeSettings()
        val mine = base.copy(display = DisplaySettings.largeAndClear(base.display).copy(playerRomaji = true, colourWords = true, kanaReading = KanaReading.ABOVE))
        assertEquals(mine.display, NativeSettings.fromJson(mine.toJson(), base).display)
        // A backup from a version without these options keeps what the learner has.
        assertEquals(mine.display, NativeSettings.fromJson(buildJsonObject { put("textScale", 115) }, mine).display)
        for (mode in ThemeMode.entries) assertEquals(mode.key, NativeSettings.fromJson(base.copy(themeMode = mode.key).toJson(), base).themeMode)
        assertEquals("", NativeSettings.fromJson(buildJsonObject { put("themeMode", "neon") }, base).themeMode)
    }
}
