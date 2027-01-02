package com.elgansayer.shimasanpo.core.words

import com.elgansayer.shimasanpo.core.words.WordsFixture.vocab
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class VocabularyTest {
    private val today = "2026-12-20"
    private val empty = WordBank.from(JsonObject(emptyMap()))
    private fun word(jp: String) = vocab.entries.first { it.jp == jp }

    @Test
    fun `the full dictionary covers every level with valid kana and single identifiers`() {
        val words = WordsFixture.words
        assertEquals(5602, words.size)
        assertEquals(words.size, words.map { it.jp + "|" + it.k }.toSet().size)
        assertEquals(words.size, vocab.byId.size)
        val kana = Regex("^[ぁ-ゖァ-ヾー・、\\s]+$")
        for (w in words) {
            assertTrue(w.jp.isNotEmpty() && w.meaning.isNotEmpty() && w.level in WordsFixture.levels)
            assertTrue(w.jp + " " + w.k, kana.matches(w.k))
        }
        assertEquals(mapOf("N5" to 1001, "N4" to 1046, "N3" to 1900, "N2" to 1655), words.groupingBy { it.level }.eachCount())
    }

    @Test
    fun `reading needs a unique spelling with kanji and listening a unique reading`() {
        val spellings = vocab.entries.groupingBy { it.jp }.eachCount()
        val sounds = vocab.entries.groupingBy { JapaneseText.fold(it.k) }.eachCount()
        for (w in vocab.entries) {
            assertEquals(spellings[w.jp] == 1 && JapaneseText.hasHan(w.jp), vocab.eligible(w, Skill.READING))
            assertEquals(sounds[JapaneseText.fold(w.k)] == 1, vocab.eligible(w, Skill.LISTENING))
            assertTrue(vocab.eligible(w, Skill.MEANING))
        }
        assertFalse(vocab.eligible(word("あなた"), Skill.READING))
        assertTrue(vocab.eligible(word("私"), Skill.READING))
        val shared = vocab.entries.first { sounds.getValue(JapaneseText.fold(it.k)) > 1 }
        assertFalse(vocab.eligible(shared, Skill.LISTENING))
        assertTrue(vocab.ambiguous(shared))
    }

    @Test
    fun `answers step through 1 3 7 14 30 and 60 days and never inflate on the same day`() {
        var day = "2026-01-01"
        var prev: Review? = null
        val seen = ArrayList<Int>()
        repeat(8) {
            val r = WordBank.nextReview(prev, true, day)
            seen += java.time.LocalDate.parse(r.due).toEpochDay().minus(java.time.LocalDate.parse(day).toEpochDay()).toInt()
            assertEquals(day, r.last)
            // A second right answer the same day keeps the step it earned.
            assertEquals(r, WordBank.nextReview(r, true, day))
            prev = r
            day = r.due
        }
        assertEquals(listOf(1, 3, 7, 14, 30, 60, 60, 60), seen)
        val miss = WordBank.nextReview(prev, false, day)
        assertEquals(Review(day, 0, day), miss)
        // After a miss, a right answer on the same day starts again at step 1.
        assertEquals(Review("2026-01-02", 1, "2026-01-01"), WordBank.nextReview(Review("2026-01-01", 0, "2026-01-01"), true, "2026-01-01"))
    }

    @Test
    fun `listening waits for the word to be heard and skills keep separate schedules`() {
        val w = vocab.entries.first { vocab.eligible(it, Skill.LISTENING) }
        val d = vocab.assemble(WordDrill(Skill.LISTENING, listOf(w)), Random(1))
        assertNull(vocab.answer(d, d.options.indexOf(d.answer), empty, today))
        val heard = d.copy(heard = true)
        val answered = vocab.answer(heard, heard.options.indexOf(heard.answer), empty, today)!!
        assertEquals(Review("2026-12-21", 1, today), answered.review)
        assertNull("one answer per word", vocab.answer(answered, 0, empty, today))
        var dict = WordBank.answer(JsonObject(emptyMap()), w.id, Skill.LISTENING, true, today)
        dict = WordBank.togglePark(dict, w.id)
        val bank = WordBank.from(dict)
        assertTrue(bank.parked(w.id))
        assertEquals(1, bank.review(w.id, Skill.LISTENING)!!.step)
        assertNull(bank.review(w.id, Skill.READING))
        // Same-day repetition keeps step 1.
        dict = WordBank.answer(dict, w.id, Skill.LISTENING, true, today)
        assertEquals(1, WordBank.from(dict).review(w.id, Skill.LISTENING)!!.step)
        // Bring back with no schedule leaves no empty row.
        val parkedOnly = WordBank.togglePark(JsonObject(emptyMap()), w.id)
        assertEquals(JsonObject(emptyMap()), WordBank.togglePark(parkedOnly, w.id))
    }

    @Test
    fun `search folds katakana and case and filters by level and status`() {
        val all = vocab.matches(empty, "", "all", WordFilter.ACTIVE, today)
        assertEquals(5602, all.size)
        assertTrue(vocab.matches(empty, "ワタシ", "N5", WordFilter.ACTIVE, today).any { it.jp == "私" })
        assertTrue(vocab.matches(empty, "RAIN", "N5", WordFilter.ACTIVE, today).any { it.jp == "雨" })
        assertTrue(vocab.matches(empty, "rain", "N4", WordFilter.ACTIVE, today).none { it.level != "N4" })
        assertEquals(1001, vocab.matches(empty, "", "N5", WordFilter.NEW, today).size)

        val rain = word("雨")
        val eat = word("食べる")
        var dict = WordBank.answer(JsonObject(emptyMap()), rain.id, Skill.MEANING, false, today)
        dict = WordBank.answer(dict, eat.id, Skill.MEANING, true, today)
        val parked = word("私")
        dict = WordBank.togglePark(dict, parked.id)
        val bank = WordBank.from(dict)
        assertEquals(listOf(rain), vocab.matches(bank, "", "N5", WordFilter.DUE, today))
        assertEquals(listOf(Skill.MEANING), vocab.skillsFor(listOf(rain), bank, dueOn = today))
        assertTrue(vocab.skillsFor(listOf(eat), bank, dueOn = today).isEmpty())
        assertEquals(listOf(rain, eat).sortedBy { vocab.entries.indexOf(it) }, vocab.matches(bank, "", "N5", WordFilter.DUE, "2026-12-21"))
        assertEquals(listOf(parked), vocab.matches(bank, "", "N5", WordFilter.KNOWN, today))
        assertFalse(vocab.matches(bank, "", "N5", WordFilter.ACTIVE, today).contains(parked))
        assertTrue(vocab.matches(bank, "", "N5", WordFilter.ALL, today).contains(parked))
        assertEquals(998, vocab.matches(bank, "", "N5", WordFilter.NEW, today).size)
        assertEquals(1, vocab.dueCount(bank, "N5", today))
        assertEquals(VocabSummary(5602, 1, mapOf(Skill.MEANING to 0, Skill.READING to 0, Skill.LISTENING to 0)), vocab.summary(bank))
    }

    @Test
    fun exactSearchComesFirstWithoutJoiningFields() {
        val train = VocabWord("N5", "電車", "でんしゃ", "train")
        val rain = VocabWord("N5", "雨", "あめ", "rain")
        val sample = Vocabulary(listOf(train, rain), emptyList())
        assertEquals(listOf(rain, train), sample.matches(empty, "ＲＡＩＮ", "N5", WordFilter.ALL, today))
        assertEquals(emptyList<VocabWord>(), sample.matches(empty, "車で", "all", WordFilter.ALL, today))
    }

    @Test
    fun `daily quiz puts missed due skills first and keeps the skill when retrying`() {
        val rain = word("雨")
        val me = word("私")
        val parked = word("あなた")
        var rows = WordBank.answer(JsonObject(emptyMap()), rain.id, Skill.READING, false, today)
        rows = WordBank.answer(rows, rain.id, Skill.READING, false, today)
        rows = WordBank.answer(rows, me.id, Skill.MEANING, false, today)
        rows = WordBank.togglePark(rows, parked.id)
        val bank = WordBank.from(rows)
        val random = Random(17)
        val drill = vocab.startDailyQuiz("N5", bank, today, random)!!

        assertEquals(Vocabulary.DAILY_QUESTIONS, drill.words.distinct().size)
        assertTrue(drill.words.all { it.level == "N5" && it != parked })
        assertEquals(listOf(rain, me), drill.words.take(2))
        assertEquals(rain.k, drill.answer)
        val missed = vocab.answer(drill, drill.options.indexOfFirst { it != drill.answer }, bank, today)!!
        assertEquals(listOf(rain), missed.misses)
        val next = vocab.next(missed, random)
        assertEquals(me.meaning, next.answer)
        val retry = vocab.retry(next, bank, today, random)!!
        assertEquals(listOf(rain), retry.words)
        assertEquals(Skill.READING, retry.skillFor(rain))
        assertEquals(rain.k, retry.answer)
    }

    @Test
    fun `daily quiz skips future skills and words outside the selected level`() {
        val rain = word("雨")
        val sample = Vocabulary(listOf(rain), emptyList())
        var rows = WordBank.answer(JsonObject(emptyMap()), rain.id, Skill.READING, true, today)
        val random = Random(17)

        val drill = sample.startDailyQuiz("N5", WordBank.from(rows), today, random)!!
        assertEquals(Skill.MEANING, drill.skillFor(rain))
        assertEquals(rain.meaning, drill.answer)
        rows = WordBank.answer(rows, rain.id, Skill.MEANING, true, today)
        assertNull(sample.startDailyQuiz("N5", WordBank.from(rows), today, random))
        assertNull(sample.startDailyQuiz("N4", empty, today, random))
        val audioOnly = sample.startDailyQuiz("N5", WordBank.from(rows), today, random) { true }!!
        assertEquals(Skill.LISTENING, audioOnly.skillFor(rain))
        val skipped = sample.skipListening(audioOnly, random)
        assertTrue(skipped.finished)
        assertEquals(DailyQuizOutcome.SKIPPED, sample.dailySummary(skipped, today)?.items?.single()?.outcome)
    }

    @Test
    fun `daily quiz offers eligible audio and can finish when playback stops`() {
        val snow = VocabWord("N5", "雪", "ゆき", "snow")
        val tomorrow = VocabWord("N5", "明日", "あした", "tomorrow")
        val dayAfter = VocabWord("N5", "翌日", "あした", "the following day")
        val sample = Vocabulary(listOf(snow, tomorrow, dayAfter), emptyList())
        val random = Random(4)
        val noAudio = sample.startDailyQuiz("N5", empty, today, random)!!
        assertFalse(noAudio.dailySkills.containsValue(Skill.LISTENING))
        val withAudio = sample.startDailyQuiz("N5", empty, today, random) { true }!!
        assertEquals(Skill.LISTENING, withAudio.skillFor(snow))
        assertEquals(setOf(snow.id), withAudio.dailySkills.filterValues { it == Skill.LISTENING }.keys)
        val audio = sample.assemble(withAudio.copy(at = withAudio.words.indexOf(snow)), random)
        assertFalse(audio.canAnswer)
        assertNull(sample.answer(audio, audio.options.indexOf(audio.answer), empty, today))
        val skipped = sample.skipListening(audio, random)
        assertEquals(audio.at + 1, skipped.at)
        assertEquals(setOf(snow.id), skipped.skipped)
        assertTrue(skipped.misses.isEmpty())
    }

    @Test
    fun `retrying an individual miss uses its original listening schedule`() {
        val snow = VocabWord("N5", "雪", "ゆき", "snow")
        val rain = VocabWord("N5", "雨", "あめ", "rain")
        val sample = Vocabulary(listOf(snow, rain), emptyList())
        val random = Random(8)
        val original = DailyQuizItem(snow.id, Skill.LISTENING, DailyQuizOutcome.MISSED)
        val summary = DailyQuizSummary(today, "N5", listOf(original, DailyQuizItem(rain.id, Skill.MEANING, DailyQuizOutcome.MISSED)))
        var rows = WordBank.answer(JsonObject(emptyMap()), snow.id, Skill.MEANING, true, today)
        rows = WordBank.answer(rows, snow.id, Skill.LISTENING, false, today)
        val bank = WordBank.from(rows)
        val bulk = sample.retryDailyMisses(summary, bank, random)!!
        assertEquals(listOf(snow, rain), bulk.words)
        assertEquals(listOf(Skill.LISTENING, Skill.MEANING), bulk.words.map(bulk::skillFor))
        val retry = sample.retryDailyItem(summary, original, bank, random)!!
        assertEquals(listOf(snow), retry.words)
        assertEquals(Skill.LISTENING, retry.skillFor(snow))
        val history = DailyQuizHistory().record(summary)
        val skipped = sample.dailySummary(sample.skipListening(retry, random), today)!!
        assertEquals(history, history.recordRetry(skipped))

        val answered = sample.answer(retry.copy(heard = true), retry.options.indexOf(retry.answer), bank, today)!!
        rows = WordBank.answer(rows, snow.id, retry.skillFor(snow), answered.correct, today)
        val reviews = WordBank.from(rows)
        assertEquals(bank.review(snow.id, Skill.MEANING), reviews.review(snow.id, Skill.MEANING))
        assertEquals("2026-12-21", reviews.review(snow.id, Skill.LISTENING)?.due)
        assertNull(reviews.review(rain.id, Skill.MEANING))
        val done = sample.next(answered, random)
        val result = history.recordRetry(sample.dailySummary(done, today)!!).summary(today)!!
        assertEquals(listOf(original.copy(outcome = DailyQuizOutcome.CORRECT), summary.items.last()), result.items)
        assertNull(sample.dailySummary(done, "2026-12-21"))
    }

    @Test
    fun `daily summaries and streaks count calendar days across repeated rounds and rollover`() {
        val rain = VocabWord("N5", "雨", "あめ", "rain")
        val sample = Vocabulary(listOf(rain), emptyList())
        val random = Random(17)
        val tomorrow = "2026-12-21"
        val quiz = sample.startDailyQuiz("N5", empty, today, random)!!
        assertNull(sample.dailySummary(quiz, today))
        val answer = sample.answer(quiz, quiz.options.indexOf(quiz.answer), empty, today)!!
        val done = sample.next(answer, random)
        val first = sample.dailySummary(done, today)!!
        val firstHistory = DailyQuizHistory().record(first)
        assertNull(firstHistory.summary(tomorrow))
        assertEquals(1, firstHistory.streak(tomorrow))
        val second = first.copy(items = first.items.map { it.copy(outcome = DailyQuizOutcome.SKIPPED) })
        assertEquals(0, DailyQuizHistory().record(second).streak(today))
        val repeated = firstHistory.record(second)
        assertEquals(second, repeated.summary(today))
        assertEquals(1, repeated.streak(today))
        val nextDay = sample.dailySummary(done, tomorrow)!!
        val history = DailyQuizHistory.from(repeated.record(nextDay).toJson())
        assertEquals(nextDay, history.summary(tomorrow))
        assertEquals(2, history.streak(tomorrow))
        assertEquals(0, history.streak("2026-12-23"))
    }

    @Test
    fun `word of the day comes from a matching course example`() {
        val rain = VocabWord("N5", "雨", "あめ", "rain")
        val train = VocabWord("N5", "電車", "でんしゃ", "train")
        val example = LineRef("line", "island", "N5", "雨が降る", "あめがふる", "It rains.")
        val sample = Vocabulary(listOf(rain, train), listOf(example))
        assertEquals(rain to example, sample.wordOfDay("N5", empty, today))
        assertNull(sample.wordOfDay("N4", empty, today))
        val parked = WordBank.from(WordBank.togglePark(JsonObject(emptyMap()), rain.id))
        assertNull(sample.wordOfDay("N5", parked, today))
    }

    @Test
    fun `drills take ten words with reviews first and four distinct options from the same level`() {
        val n5 = vocab.matches(empty, "", "N5", WordFilter.ACTIVE, today)
        val due = n5.filter { vocab.eligible(it, Skill.READING) }.take(3)
        val studied = n5.filter { vocab.eligible(it, Skill.READING) }.drop(3).take(20)
        var dict = JsonObject(emptyMap())
        for (w in due) dict = WordBank.answer(dict, w.id, Skill.READING, false, today)
        for (w in studied) dict = WordBank.answer(dict, w.id, Skill.READING, true, today)
        val bank = WordBank.from(dict)
        val d = vocab.startDrill(Skill.READING, n5, bank, WordFilter.ACTIVE, today, Random(7))!!
        assertEquals(10, d.words.size)
        assertEquals(due.toSet(), d.words.take(3).toSet())
        assertTrue("new words before studied ones", d.words.drop(3).none { it in studied })
        for (seed in 0 until 40) {
            val x = vocab.assemble(d.copy(at = seed % 10), Random(seed))
            val w = x.word!!
            assertEquals(4, x.options.toSet().size)
            assertEquals(w.k, x.answer)
            assertTrue(x.answer in x.options)
            val others = vocab.entries.filter { it.level == w.level && it.jp != w.jp && it.k != w.k && vocab.eligible(it, Skill.READING) }.map { it.k }.toSet()
            assertTrue((x.options - x.answer).all { it in others })
        }
        val dueOnly = vocab.startDrill(Skill.READING, n5, bank, WordFilter.DUE, today, Random(1))!!
        assertEquals(due.toSet(), dueOnly.words.toSet())
        assertNull(vocab.startDrill(Skill.LISTENING, n5, bank, WordFilter.DUE, today, Random(1)))
    }

    @Test
    fun `missed words are retried in the same skill and keep the island`() {
        val words = vocab.related("n5-hello", empty)
        assertTrue(words.isNotEmpty())
        var d = vocab.relatedDrill("n5-hello", empty, Random(3))!!
        assertEquals("n5-hello", d.unit)
        assertEquals(Skill.MEANING, d.skill)
        val first = d.word!!
        d = vocab.answer(d, d.options.indexOfFirst { it != d.answer }, empty, today)!!
        assertFalse(d.correct)
        assertEquals(Review(today, 0, today), d.review)
        while (!d.finished) {
            if (!d.answered) d = vocab.answer(d, d.options.indexOf(d.answer), empty, today)!!
            d = vocab.next(d, Random(4))
        }
        assertEquals(listOf(first), d.misses)
        val again = vocab.retry(d, empty, today, Random(5))!!
        assertEquals(listOf(first), again.words)
        assertEquals("n5-hello", again.unit)
    }

    @Test
    fun `island words occur with their reading in the same line, longest spelling first`() {
        val lines = WordsFixture.lines.filter { it.islandId == "n5-hello" }
        val words = vocab.related("n5-hello", empty)
        assertTrue(words.size <= 10)
        for (w in words) {
            assertTrue(w.k.length >= 2)
            assertTrue(lines.any { it.ttsText.contains(w.jp) && JapaneseText.fold(it.kana).contains(JapaneseText.fold(w.k)) })
        }
        assertEquals(words.sortedByDescending { it.jp.length }, words)
        val parked = WordBank.from(WordBank.togglePark(JsonObject(emptyMap()), words[0].id))
        assertFalse(vocab.related("n5-hello", parked).contains(words[0]))
    }

    @Test
    fun `examples prefer exact lines and fall back to the stem of a verb`() {
        val rain = vocab.examples(word("雨"))
        assertTrue(rain.exact)
        assertTrue(rain.lines.size in 1..3)
        assertTrue(rain.lines.all { it.ttsText.contains("雨") })
        val stem = vocab.entries.first { w ->
            Regex("[一-龯][うくぐすつぬぶむるい]$").containsMatchIn(w.jp) && !vocab.examples(w).exact && vocab.examples(w).lines.isNotEmpty()
        }
        val e = vocab.examples(stem)
        assertFalse(e.exact)
        assertTrue(e.lines.all { it.ttsText.contains(stem.jp.dropLast(1)) })
        assertNotNull(e)
    }
}
