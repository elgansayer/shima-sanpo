package com.elgansayer.shimasanpo

import com.elgansayer.shimasanpo.core.interop.StudyPack
import com.elgansayer.shimasanpo.core.interop.StudyReviews
import com.elgansayer.shimasanpo.core.progress.ProgressRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageSelectionTest {
    @Test fun selectionMatchesTheChosenLanguageWithoutConflatingVariants() {
        assertFalse(studyLanguageMatches("", "ja"))
        assertFalse(studyLanguageMatches("zh", "ja"))
        assertTrue(studyLanguageMatches("zh-Hant", "zh"))
        assertTrue(studyLanguageMatches("es", "es-MX"))
        assertFalse(studyLanguageMatches("zh-Hant", "zh-Hans"))
    }

    @Test fun progressOnlyCountsTheSelectedStudyAndMeaningLanguages() {
        val packs = listOf(
            StudyPack.createLines("zh", "en", "Greetings", listOf("你好" to "Hello")),
            StudyPack.createLines("ja", "en", "Greetings", listOf("こんにちは" to "Hello")),
        )
        val records = buildMap {
            for (pack in packs) {
                val island = pack.islands.single()
                for (meaning in listOf("en", "fr")) {
                    put(StudyReviews(island, meaning).key(0), ProgressRecord(attempts = 1, nextReview = "2026-12-30"))
                }
            }
        }
        assertEquals(LibraryProgressTotals(1, 1), libraryProgressTotals(packs, "zh", "en", records, "2027-01-01"))
        assertEquals(LibraryProgressTotals(0, 0), libraryProgressTotals(packs, "zh", "de", records, "2027-01-01"))
        assertEquals(LibraryProgressTotals(0, 0), libraryProgressTotals(packs, "es", "en", records, "2027-01-01"))
    }
}
