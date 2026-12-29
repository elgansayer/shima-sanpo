package com.elgansayer.shimasanpo.core.interop

/** Synthesis callbacks carry sample frame indices. Their arrival times are unrelated to playback. */
class SpeechTimeline(private val hz: Int, ranges: List<Pair<Int, Int>>, text: String) {
    private val boundaries = ranges.distinct().sortedBy { it.first }.takeIf { ordered ->
        hz > 0 && ordered.any { it.first > 0 } &&
            ordered.all { (frame, start) -> frame >= 0 && start in text.indices && !text[start].isLowSurrogate() } &&
            ordered.zipWithNext().all { (a, b) -> a.first < b.first }
    }.orEmpty()

    /** Binary search from the current media position also handles backwards seeks and rate changes. */
    fun offsetAt(ms: Int): Int? {
        val target = ms.toLong() * hz / 1000
        val match = boundaries.binarySearch { it.first.toLong().compareTo(target) }
        return boundaries.getOrNull(if (match >= 0) match else -match - 2)?.second
    }
}
