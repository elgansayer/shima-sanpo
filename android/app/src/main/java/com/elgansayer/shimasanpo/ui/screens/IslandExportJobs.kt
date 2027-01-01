package com.elgansayer.shimasanpo.ui.screens

import android.content.Intent
import com.elgansayer.shimasanpo.core.playback.SpeechFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Owns export work across screens in the activity's ViewModel scope. */
internal class IslandExportJobs(private val scope: CoroutineScope, private val toast: (String) -> Unit) {
    private var job: Job? = null
    private val _progress = MutableStateFlow<String?>(null)
    private val _share = MutableStateFlow<Intent?>(null)
    val progress = _progress.asStateFlow()
    val share = _share.asStateFlow()

    fun start(cleanup: () -> Boolean = { true }, work: suspend ((String) -> Unit) -> Intent?): Boolean {
        if (job != null || _share.value != null) return false
        _progress.value = "Preparing export…"
        val newJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var finished = false
            var failure: String? = null
            try {
                ensureActive()
                val share = work { _progress.value = it }
                ensureActive()
                finished = true
                _share.value = share
            } catch (e: CancellationException) {
                throw e
            } catch (e: SpeechFailure) {
                failure = e.message ?: "The voice is not available."
            } catch (_: Exception) {
                failure = "Couldn't complete the export."
            } finally {
                if (!finished) removeUnfinishedOutput(cleanup, failure)
            }
        }
        job = newJob
        newJob.invokeOnCompletion {
            job = null
            _progress.value = null
        }
        return true
    }

    fun cancel() {
        job?.cancel()
    }

    fun discardUnstarted(cleanup: () -> Boolean) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            removeUnfinishedOutput(cleanup, "An island export is already running.")
        }
    }

    private suspend fun removeUnfinishedOutput(cleanup: () -> Boolean, message: String?) {
        withContext(NonCancellable) {
            val removed = withContext(Dispatchers.IO) {
                try { cleanup() } catch (_: Exception) { false }
            }
            val cleanupWarning = if (removed) null else "Couldn't remove the unfinished export file."
            listOfNotNull(message, cleanupWarning).joinToString(" ").takeIf { it.isNotEmpty() }?.let(toast)
        }
    }

    fun shareOpened() {
        _share.value = null
    }
}
