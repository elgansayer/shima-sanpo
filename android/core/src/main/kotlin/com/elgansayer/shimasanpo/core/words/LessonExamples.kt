package com.elgansayer.shimasanpo.core.words

import com.elgansayer.shimasanpo.core.content.Sentence

/** A word at its actual boundaries in an installed lesson. */
data class LessonExample(val line: Sentence, val at: Int, val inflected: Boolean) {
    fun sentenceKey() = key(line.ttsText, line.kana)
}

/** Index course cuts once. Both the spelling and its reading must match at the same word. */
class LessonExamples(lines: Sequence<Pair<Sentence, CutLine>>) {
    private val occurrences = mutableMapOf<Pair<String, String>, MutableList<LessonExample>>()

    init {
        for ((line, cutLine) in lines) {
            val written = line.ttsText.filterNot(JapaneseText::isSpace)
            val reading = line.kana
            for (cut in cutLine.cuts) {
                if (cut.to !in cut.from..written.length || cut.end !in cut.start..reading.length) continue
                val surface = key(written.substring(cut.from, cut.to), reading.substring(cut.start, cut.end))
                if (surface.first.isBlank() || surface.second.isBlank()) continue
                add(surface, LessonExample(line, cut.start, inflected = false))

                val gloss = cut.gloss?.let(cutLine.glosses::get) ?: continue
                // The gloss table can pick the first reading of a homograph. Only offer an
                // inflected example when the written and spoken stems both support that reading.
                if (gloss.matchesInflection(surface.first, surface.second)) {
                    add(key(gloss.base, gloss.kana), LessonExample(line, cut.start, inflected = true))
                }
            }
        }
    }

    private fun add(word: Pair<String, String>, occurrence: LessonExample) {
        val entries = occurrences.getOrPut(word) { mutableListOf() }
        val existing = entries.indexOfFirst { it.line.id == occurrence.line.id }
        if (existing >= 0) {
            if (entries[existing].inflected && !occurrence.inflected) entries[existing] = occurrence
        } else entries += occurrence
    }

    fun matching(written: String, reading: String): List<LessonExample> =
        occurrences[key(written, reading)].orEmpty()

    companion object {
        /** Prefer the exact form, and show a sentence just once even when reused by another lesson. */
        fun select(matches: Sequence<LessonExample>, original: String?, limit: Int = 3): List<LessonExample> {
            val eligible = matches.filter { it.line.id != original }.toList()
            return eligible.sortedBy { it.inflected }.distinctBy { it.sentenceKey() }.take(limit)
        }
    }
}

fun WordGloss.matchesInflection(written: String, reading: String): Boolean {
    val surface = key(written, reading)
    val base = key(base, kana)
    return base.first.length >= 2 && base.second.length >= 2 && base.first != surface.first &&
        surface.first.startsWith(base.first.dropLast(1)) && surface.second.startsWith(base.second.dropLast(1))
}

private fun key(written: String, reading: String): Pair<String, String> =
    JapaneseText.fold(LineWords.bare(written)) to JapaneseText.fold(LineWords.bare(reading))
