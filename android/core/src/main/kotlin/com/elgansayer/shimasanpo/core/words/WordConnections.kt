package com.elgansayer.shimasanpo.core.words

import com.elgansayer.shimasanpo.core.words.JapaneseText.fold

data class WordConnections(val sameReading: List<VocabWord>, val sharedKanji: List<VocabWord>)

/** Other course words to compare with a lookup, grouped by what they actually have in common. */
fun Vocabulary.connections(written: String, kana: String, alreadyShown: List<VocabWord> = emptyList()): WordConnections {
    val spelling = fold(LineWords.bare(written))
    val reading = fold(LineWords.bare(kana))
    val kanji = kanjiIn(spelling)
    // An isolated kana without kanji is often a particle.
    if (reading.length < 2 && kanji.isEmpty()) return WordConnections(emptyList(), emptyList())

    fun key(word: VocabWord) = fold(word.jp) to fold(word.k)
    val shown = alreadyShown.mapTo(hashSetOf(), ::key)
    val others = entries.asSequence()
        .filter { it.meaning.isNotBlank() }
        .map { it to key(it) }
        .filter { (_, key) -> key.first != spelling && key !in shown }
        .distinctBy { it.second }
        .toList()

    val (sameReading, differentReading) = others.partition { (_, key) -> reading.isNotEmpty() && key.second == reading }
    val sharedKanji = if (kanji.isEmpty()) emptyList() else differentReading.asSequence()
        .map { (word, key) -> word to kanjiIn(key.first).count { it in kanji } }
        .filter { (_, common) -> common > 0 }
        .sortedByDescending { (_, common) -> common }
        .take(3)
        .map { it.first }
        .toList()
    return WordConnections(sameReading.take(3).map { it.first }, sharedKanji)
}

private fun kanjiIn(text: String): List<String> =
    JapaneseText.codePoints(text).filter { it != "々" && JapaneseText.isHan(it.codePointAt(0)) }.distinct()
