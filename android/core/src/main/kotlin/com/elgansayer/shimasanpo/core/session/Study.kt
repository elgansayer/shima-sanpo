package com.elgansayer.shimasanpo.core.session

import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.progress.Progress
import kotlin.random.Random

/** Ports of the study tabs' scoring rules (app.js `gradeRecall`, `answerPractice`, `prepareQuestion`). */
object Study {

    enum class Mode(val web: String, val label: String) {
        BLANK("blank", "Fill the blank"), BUILDER("builder", "Builder"), MEANING("meaning", "Meaning"), LISTENING("listening", "Listening")
    }

    data class Question(val sentence: Sentence, val options: List<String>, val correct: String, val tokenOrder: List<Int>)

    /**
     * Options for a question. Blank: the blank kana and three distractors that differ from it and from each other in sound,
     * filled up from other lines of [pool] when the course has fewer.
     * Meaning and listening: the English plus three other English lines (same island, then level, then any).
     */
    fun question(s: Sentence, mode: Mode, pool: List<Sentence>, rng: Random): Question {
        val tokenOrder = s.tokens.indices.shuffled(rng)
        return when (mode) {
            Mode.BLANK -> {
                // The data gives some lines the answer twice, once with "。", and marks at the end give others away.
                val right = option(s.tokens.getOrNull(s.blankIndex ?: -1)?.kana ?: s.kana)
                val wrong = LinkedHashMap<String, String>()
                fun add(text: String) { option(text).let { if (key(it).isNotEmpty() && key(it) != key(right)) wrong.putIfAbsent(key(it), it) } }
                s.distractors.shuffled(rng).forEach(::add)
                if (wrong.size < 3) {
                    // Words of the same line would fit too well, or be in view already.
                    val own = s.tokens.map { key(it.kana) }.toSet()
                    for (l in groups(s, pool).flatMap { it.shuffled(rng) }) {
                        if (wrong.size >= 3) break
                        l.tokens.getOrNull(l.blankIndex ?: -1)?.kana?.takeIf { l.id != s.id && key(it) !in own }?.let(::add)
                    }
                }
                Question(s, (wrong.values.take(3) + right).shuffled(rng), right, tokenOrder)
            }
            Mode.BUILDER -> Question(s, emptyList(), s.tokens.joinToString(" ") { it.kana }, tokenOrder)
            Mode.MEANING, Mode.LISTENING -> {
                val others = meaningOptions(s, pool, rng)
                Question(s, (listOf(s.english) + others).shuffled(rng), s.english, tokenOrder)
            }
        }
    }

    /** An answer as shown on its button, without the marks around it. */
    private fun option(kana: String) = kana.trim { !it.isLetterOrDigit() }

    /** What makes two answers the same to a learner: their sounds, not their spaces or marks. */
    private fun key(kana: String) = kana.filter { it.isLetterOrDigit() }

    /** Where wrong answers come from: the same island first, then the level, then anywhere. */
    private fun groups(s: Sentence, pool: List<Sentence>) = sequenceOf<(Sentence) -> Boolean>({ it.islandId == s.islandId }, { it.level == s.level }, { true }).map { fits -> pool.filter(fits) }

    private fun meaningOptions(s: Sentence, pool: List<Sentence>, rng: Random): List<String> {
        val out = LinkedHashSet<String>()
        for (group in groups(s, pool)) {
            for (c in group.shuffled(rng)) {
                if (out.size >= 3) break
                if (c.id != s.id && c.english != s.english && c.english.isNotBlank()) out += c.english
            }
            if (out.size >= 3) break
        }
        return out.toList()
    }

    /** `answerPractice`: comprehension ±1 (0..3), a progress check and a practice touch. */
    fun answer(st: UserState, id: String, correct: Boolean, mode: Mode, hinted: Boolean, day: String): UserState {
        val c = st.comprehension[id] ?: 0
        val next = if (correct) minOf(3, c + 1) else maxOf(0, c - 1)
        val p = Progress.recordCheck(st.progress, id, correct, day, mode.web, hinted)
        return WalkActions.touch(st.copy(comprehension = st.comprehension + (id to next), progress = p), "practice", id, day)
    }

    enum class Grade { MISSED, HARD, EASY }

    /**
     * `gradeRecall`: self-rated speaking (0..3) and a recall touch. Never a listening credit.
     * Native addition: [elapsedMs], the time from the prompt to the reveal, is kept on the progress
     * record ([Progress.recordRecallTime]).
     */
    fun gradeRecall(st: UserState, id: String, grade: Grade, hinted: Boolean, day: String, elapsedMs: Long? = null): UserState {
        val cur = st.speaking[id] ?: 0
        val next = when (grade) {
            Grade.MISSED -> 0
            Grade.HARD -> maxOf(1, cur - 1)
            Grade.EASY -> if (hinted) cur else minOf(3, cur + 1)
        }
        val progress = Progress.recordRecallTime(st.progress, id, grade == Grade.MISSED, grade == Grade.EASY, hinted, elapsedMs, day)
        return WalkActions.touch(st.copy(speaking = st.speaking + (id to next), progress = progress), "recall", id, day)
    }

    /** Builder check: the placed kana sequence equals the sentence's token sequence. */
    fun builderCorrect(s: Sentence, placed: List<Int>): Boolean = placed.map { s.tokens[it].kana } == s.tokens.map { it.kana }
}
