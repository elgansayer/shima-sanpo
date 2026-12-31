package com.elgansayer.shimasanpo

import com.elgansayer.shimasanpo.core.analysis.AnalysisSpan
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OccurrenceSearchTest {
    @Test fun differentInflectionsMatchTheSelectedDictionaryBase() {
        val selected = occurrenceSearchTerms(listOf("帰る", "帰った"))
        val politeInflection = listOf(AnalysisSpan(0, 4, "帰ります", base = "帰る"))
        assertTrue(matchesOccurrence(politeInflection, selected))
    }

    @Test fun exactTokenMatchingDoesNotFindASubstringInsideAnotherWord() {
        val selected = occurrenceSearchTerms(listOf("he"))
        assertFalse(matchesOccurrence(listOf(AnalysisSpan(0, 5, "other", base = "other")), selected))
    }

    @Test fun grammarPhraseIsFindableAsItsOwnSpan() {
        val selected = occurrenceSearchTerms(listOf("〜てから"))
        val spans = listOf(
            AnalysisSpan(2, 3, "て", base = "て"),
            AnalysisSpan(2, 5, "てから", base = "てから", grammarPhrase = true),
        )
        assertTrue(matchesOccurrence(spans, selected))
    }
}
