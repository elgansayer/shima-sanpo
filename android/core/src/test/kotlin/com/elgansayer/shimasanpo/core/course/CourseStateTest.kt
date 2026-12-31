package com.elgansayer.shimasanpo.core.course

import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.support.TestData
import com.elgansayer.shimasanpo.core.time.Days
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pins the state-shape and completion invariants of [Course] and [Journey.handle]. */
class CourseStateTest {
    private val journey = Shared.journey

    /** Drives one check to completion with every answer correct and listening unlocked. */
    private fun pass(s0: UserState, type: String, id: String, day: String): UserState {
        var s = journey.handle(s0, type, id, day)!!.state
        while (!journey.finished(journey.course(s).quiz)) {
            val q = journey.course(s).quiz!!
            val step = if (q.feedback) {
                journey.handle(s, "advance", "", day, CourseUi(heard = true))
            } else {
                journey.handle(s, "answer", "0", day, CourseUi(heard = true))
            }
            assertNotNull("no progress on $type $id", step)
            s = step!!.state
        }
        return s
    }

    @Test fun `fresh course has documented defaults and round trips`() {
        val c = Course()
        assertEquals("N5", c.level)
        assertNull(c.unit)
        assertNull(c.line)
        assertEquals("map", c.view)
        assertEquals(0, c.part)
        assertNull(c.quiz)
        assertFalse(c.kanji)
        assertEquals(0, c.kanaRow)
        assertTrue(c.grammar.isEmpty())
        assertTrue(c.memory.isEmpty())
        assertTrue(c.links.isEmpty())
        assertTrue(c.seen.isEmpty())
        assertTrue(c.retired.isEmpty())
        assertTrue(c.spoken.isEmpty())
        assertTrue(c.first.isEmpty())
        assertTrue(c.passed.isEmpty())
        assertTrue(c.scores.isEmpty())
        assertTrue(c.kanaRows.isEmpty())
        assertEquals(c, Course.from(c.toJson()))
    }

    @Test fun `fully populated course survives json round trip`() {
        val c = Course(
            level = "N4",
            unit = "n5-hello",
            line = "n5-hello-1",
            view = "lesson",
            part = 2,
            grammar = listOf("n5-hello"),
            memory = mapOf(
                "n5-hello" to Memory(
                    kept = true, active = true, needs = true, responded = true, said = true, spoken = true,
                    due = "2026-12-20", date = "2026-12-18", last = "2026-12-19", retold = "2026-12-17",
                    prompted = "2026-12-16", grammarDate = "2026-12-15", retells = 2, streak = 3,
                ),
            ),
            links = mapOf("n5-hello" to "n4-rail"),
            seen = listOf("n5-hello-1", "n5-hello-2"),
            retired = listOf("n5-rail"),
            spoken = listOf("n5-hello"),
            first = mapOf("n5-hello-check-0" to FirstAnswer(true, "Listening", "2026-12-20")),
            passed = mapOf("n5-hello" to Passed("2026-12-20", true)),
            scores = mapOf("N5" to LevelScore("2026-12-20", 5, true)),
            quiz = Quiz(
                "unit", "n5-hello",
                listOf(Answer(0, false), Answer(1, true)),
                hint = true, feedback = true,
            ),
            kanji = true,
            kanaRows = listOf(1, 2),
            kanaRow = 2,
        )
        assertEquals(c, Course.from(c.toJson()))
    }

    @Test fun `saved values normalise as documented`() {
        assertEquals(JsonPrimitive("map"), Course(view = "retell").toJson()["view"])
        assertEquals(1000, Memory.from(Memory(retells = 5000).toJson()).retells)
        assertNull(Memory.from(Memory(due = "not-a-date").toJson()).due)
        assertEquals(Course(), Course.from(JsonObject(emptyMap())))
    }

    @Test fun `repeated completion on the same day keeps one pass record`() {
        val id = "n5-hello"
        val day = "2026-12-20"
        var s = pass(UserState(), "unit", id, day)
        val firstDate = journey.course(s).memory[id]!!.date
        s = pass(s, "unit", id, day)
        val c = journey.course(s)
        assertEquals(setOf(id), c.passed.keys)
        assertEquals(day, c.passed[id]!!.date)
        assertEquals(day, firstDate)
        assertEquals(firstDate, c.memory[id]!!.date)
        val other = pass(pass(UserState(), "unit", id, day), "unit", id, day)
        assertEquals(s.course, other.course)
    }

    @Test fun `later completion needs a second day to record retention`() {
        val id = "n5-hello"
        val day = "2026-12-20"
        var s = pass(UserState(), "unit", id, day)
        s = pass(s, "later", id, day)
        assertFalse(journey.course(s).memory[id]!!.kept)
        s = pass(s, "later", id, Days.add(day, 1))
        assertTrue(journey.course(s).memory[id]!!.kept)
    }

    @Test fun `following the lesson never records a duplicate seen line`() {
        val day = "2026-12-20"
        var s = journey.handle(UserState(), "open", "n5-hello", day)!!.state
        while (true) {
            val next = journey.handle(s, "follow", "", day) ?: break
            s = next.state
        }
        val c = journey.course(s)
        assertTrue(c.seen.isNotEmpty())
        assertEquals(c.seen.size, c.seen.toSet().size)
        assertEquals(c.seen.toSet(), c.seenSet)
    }

    @Test fun `unknown lesson id is ignored or leaves the course unchanged`() {
        val day = "2026-12-20"
        val s = UserState()
        for (name in listOf("open", "unit", "later", "skip", "retell")) {
            assertNull(name, journey.handle(s, name, "no-such-unit", day))
        }
        assertNull(journey.handle(s, "answer", "9", day))
        val step = journey.handle(s, "grammar-known", "no-such-unit", day)
        assertNotNull(step)
        assertEquals(Course.from(s.course), Course.from(step!!.state.course))
    }

    private object Shared {
        val journey: Journey by lazy {
            val bookJson = TestData.json("book").jsonObject
            Journey(CourseBook.from(TestData.catalog, bookJson["exams"]!!.jsonObject, bookJson["syllabary"]!!.jsonArray))
        }
    }
}
