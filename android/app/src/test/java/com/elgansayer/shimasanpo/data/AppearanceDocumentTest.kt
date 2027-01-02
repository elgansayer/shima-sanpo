package com.elgansayer.shimasanpo.data

import com.elgansayer.shimasanpo.DisplayPreset
import com.elgansayer.shimasanpo.core.content.parseObject
import com.elgansayer.shimasanpo.ui.theme.UiDensity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AppearanceDocumentTest {
    private val fixture = parseObject(
        """{"format":"language-apps-appearance","version":1,"theme":"ocean","accent":"#2563EB","density":"standard","uiScale":100,"menuScale":115,"studyScale":125,"translationScale":110,"furiganaScale":90,"lineSpacing":"normal","cardSpacing":"tight","icons":"small"}"""
    )

    @Test fun portableFixtureRoundTripsAndKeepsPracticeAndDeviceChoices() {
        val base = NativeSettings(
            practice = PracticeProfile("beginner", "reading", 15),
            tuning = AppearanceTuning(grid = true, sidebar = SidebarPlacement.TRAILING),
        )
        val applied = AppearanceDocument.decode(fixture, base)
        assertEquals(fixture, AppearanceDocument.encode(applied))
        assertEquals(base.practice, applied.practice)
        assertEquals(true, applied.tuning.grid)
        assertEquals(SidebarPlacement.TRAILING, applied.tuning.sidebar)
        assertEquals(applied, NativeSettings.fromJson(applied.toJson(), base))
    }

    @Test fun partialImportRetainsOmittedChoicesAndInvalidValuesFail() {
        val base = AppearanceDocument.decode(fixture, NativeSettings())
        val partial = parseObject("""{"format":"language-apps-appearance","version":1,"menuScale":120}""")
        assertEquals(base.copy(textScale = 120), AppearanceDocument.decode(partial, base))
        val invalid = listOf("""{"format":"other","version":1}""",
            """{"format":"language-apps-appearance","version":"1"}""",
            """{"format":"language-apps-appearance","version":1}""",
            """{"format":"language-apps-appearance","version":1,"other":true}""",
            """{"format":"language-apps-appearance","version":1,"uiScale":141}""",
            """{"format":"language-apps-appearance","version":1,"menuScale":"115"}""",
            """{"format":"language-apps-appearance","version":1,"accent":"blue"}""",
            """{"format":"language-apps-appearance","version":1,"lineSpacing":null}""")
        invalid.forEach { json ->
            assertThrows(IllegalArgumentException::class.java) { AppearanceDocument.decode(parseObject(json), base) }
        }
    }

    @Test fun standardPresetKeepsTheOriginalDefaultsAndNamedPresetsKeepTheTheme() {
        val original = NativeSettings()
        assertEquals(UiDensity.STANDARD, original.uiDensity)
        assertEquals(original, DisplayPreset.COMFORTABLE.apply(original))
        for (preset in DisplayPreset.entries) {
            val settings = original.copy(themeMode = "ocean", practice = PracticeProfile("n3", "listening", 15))
            val applied = preset.apply(settings)
            assertEquals(settings.themeMode, applied.themeMode)
            assertEquals(settings.practice, applied.practice)
        }
    }
}
