package com.elgansayer.shimasanpo.ui.screens

import com.elgansayer.shimasanpo.core.playback.SpeechFailure
import com.elgansayer.shimasanpo.core.walk.Lang
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IslandExportJobsTest {
    @Test fun workSurvivesTheCallingScreenAndOnlyOneExportRuns(): Unit = runBlocking {
        withTimeout(5_000) {
            val jobs = IslandExportJobs(this) { }
            val started = CompletableDeferred<Unit>()
            val finish = CompletableDeferred<Unit>()
            val cleaned = CompletableDeferred<Unit>()
            val screen = launch {
                assertTrue(jobs.start(cleanup = { cleaned.complete(Unit) }) { progress ->
                    progress("Speaking line 1 of 2…")
                    started.complete(Unit)
                    finish.await()
                    null
                })
                awaitCancellation()
            }
            started.await()
            screen.cancelAndJoin()
            assertEquals("Speaking line 1 of 2…", jobs.progress.value)
            assertFalse(jobs.start { error("Only one export should write at a time") })
            finish.complete(Unit)
            jobs.progress.first { it == null }
            assertFalse(cleaned.isCompleted)
        }
    }

    @Test fun explicitCancellationCleansUpPartialOutput(): Unit = runBlocking {
        withTimeout(5_000) {
            val messages = mutableListOf<String>()
            val jobs = IslandExportJobs(this) { messages += it }
            val cleaned = CompletableDeferred<Unit>()
            assertTrue(jobs.start(cleanup = { cleaned.complete(Unit) }) { awaitCancellation() })
            jobs.cancel()
            cleaned.await()
            jobs.progress.first { it == null }
            assertTrue(messages.isEmpty())
        }
    }

    @Test fun aFailedWriteCleansUpAndAnotherExportCanStart(): Unit = runBlocking {
        withTimeout(5_000) {
            val messages = mutableListOf<String>()
            val jobs = IslandExportJobs(this) { messages += it }
            val cleaned = CompletableDeferred<Unit>()
            assertTrue(jobs.start(cleanup = { cleaned.complete(Unit) }) { error("Write failed") })
            cleaned.await()
            jobs.progress.first { it == null }
            assertEquals(listOf("Couldn't complete the export."), messages)
            assertTrue(jobs.start { null })
            jobs.progress.first { it == null }
        }
    }

    @Test fun aMissingVoiceKeepsItsInstructionsWhenAProviderRefusesDeletion(): Unit = runBlocking {
        withTimeout(5_000) {
            val messages = mutableListOf<String>()
            val jobs = IslandExportJobs(this) { messages += it }
            assertTrue(jobs.start(cleanup = { false }) {
                throw SpeechFailure.VoiceMissing(Lang.JA, "Install a Japanese voice in Voices.")
            })
            jobs.progress.first { it == null }
            assertEquals(
                listOf("Install a Japanese voice in Voices. Couldn't remove the unfinished export file."),
                messages,
            )
        }
    }

    @Test fun cancellationReportsAProviderRefusingDeletion(): Unit = runBlocking {
        withTimeout(5_000) {
            val messages = mutableListOf<String>()
            val jobs = IslandExportJobs(this) { messages += it }
            assertTrue(jobs.start(cleanup = { false }) { awaitCancellation() })
            jobs.cancel()
            jobs.progress.first { it == null }
            assertEquals(listOf("Couldn't remove the unfinished export file."), messages)
        }
    }

    @Test fun aRejectedExportReportsAnExceptionDeletingItsDocument(): Unit = runBlocking {
        withTimeout(5_000) {
            val message = CompletableDeferred<String>()
            val jobs = IslandExportJobs(this) { message.complete(it) }
            assertTrue(jobs.start { awaitCancellation() })
            assertFalse(jobs.start { error("Only one export should run") })
            jobs.discardUnstarted { throw SecurityException("Cannot delete this document") }
            assertEquals(
                "An island export is already running. Couldn't remove the unfinished export file.",
                message.await(),
            )
            jobs.cancel()
        }
    }
}
