package com.elgansayer.shimasanpo.core.words

import java.text.Normalizer

/** A Tokyo pitch pattern. Zero denotes no drop, otherwise the drop follows that mora. */
@ConsistentCopyVisibility
data class PitchPattern internal constructor(val drop: Int, val moras: List<String>) {
    val high: List<Boolean> = moras.indices.map { index ->
        if (index == 0) drop == 1 else drop == 0 || index < drop
    }
    val particleHigh: Boolean get() = drop == 0
}

/** The bundled word accent index, keyed by both spelling and reading. */
class PitchAccent private constructor(private val entries: Map<Pair<String, String>, List<PitchPattern>>) {
    fun lookup(spelling: String, reading: String): List<PitchPattern> =
        entries[spellingKey(spelling) to JapaneseText.fold(reading)].orEmpty()

    companion object {
        private const val COMBINING_KANA = "ぁぃぅぇぉゃゅょゎ"

        /** Read tab-separated spelling, reading and comma-separated drop positions. */
        fun parse(tsv: String): PitchAccent {
            val entries = mutableMapOf<Pair<String, String>, List<PitchPattern>>()
            val ambiguous = mutableSetOf<Pair<String, String>>()
            for (line in tsv.lineSequence()) {
                if (line.isBlank() || line.startsWith('#')) continue
                val fields = line.split('\t')
                if (fields.size != 3) continue
                val spelling = spellingKey(fields[0])
                val reading = JapaneseText.fold(fields[1])
                val moras = splitMoras(reading)
                if (spelling.isEmpty() || moras.isEmpty()) continue
                val drops = fields[2].split(',').map { it.toIntOrNull() }
                if (drops.any { it == null || it !in 0..moras.size }) continue

                val key = spelling to reading
                if (key in ambiguous) continue
                val patterns = drops.filterNotNull().distinct().sorted().map { PitchPattern(it, moras) }
                val previous = entries[key]
                if (previous == null) {
                    entries[key] = patterns
                } else if (previous != patterns) {
                    entries.remove(key)
                    ambiguous += key
                }
            }
            return PitchAccent(entries)
        }

        private fun spellingKey(spelling: String): String =
            Normalizer.normalize(spelling, Normalizer.Form.NFKC).trim()

        private fun splitMoras(reading: String): List<String> {
            if (reading.any { it !in 'ぁ'..'ゖ' && it != 'ー' }) return emptyList()
            val moras = mutableListOf<String>()
            for (kana in reading) {
                if (kana in COMBINING_KANA && moras.isNotEmpty()) {
                    moras[moras.lastIndex] += kana
                } else {
                    moras += kana.toString()
                }
            }
            return moras
        }
    }
}
