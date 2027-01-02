package com.elgansayer.shimasanpo.ui.course

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * `record` and `my-voice` for a spoken retelling (app.js:639). The take stays in app-private cache, is
 * replaced by the next one and is never uploaded or scored. It is held here, so it is still there after
 * scrolling, turning the phone or changing the text size, and it goes when the learner leaves the course.
 */
internal class RetellTake(app: Application) : AndroidViewModel(app) {
    private val file = File(app.cacheDir, "retell.m4a")
    private var recorder by mutableStateOf<MediaRecorder?>(null)
    private var player: MediaPlayer? = null
    /** The island whose retelling is or was recorded (`ui.recordFor`). */
    private var unit: String? = null
    private var kept by mutableStateOf<String?>(null)
    var seconds by mutableIntStateOf(0)
        private set

    val recording: Boolean get() = recorder != null
    fun has(unitId: String): Boolean = !recording && kept == unitId

    /** Starts a new take, which ends by itself after 60 seconds. False when the microphone cannot be used. */
    fun start(unitId: String): Boolean {
        quiet()
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(getApplication<Application>()) else @Suppress("DEPRECATION") MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(44_100)
            r.setOutputFile(file.path)
            r.prepare()
            r.start()
        } catch (_: Exception) {
            r.release()
            return false
        }
        seconds = 0
        kept = null
        unit = unitId
        recorder = r
        viewModelScope.launch {
            while (recorder === r) {
                delay(1000)
                if (recorder === r && ++seconds >= 60) finish()
            }
        }
        return true
    }

    /** Ends the take and keeps it. False when nothing usable was recorded. */
    fun finish(): Boolean {
        val r = recorder ?: return true
        val ok = runCatching { r.stop() }.isSuccess && file.length() > 0
        r.release()
        recorder = null
        kept = unit.takeIf { ok }
        return ok
    }

    fun play(): Boolean {
        quiet()
        player = runCatching { MediaPlayer().apply { setDataSource(file.path); prepare(); start() } }.getOrNull()
        return player != null
    }

    fun quiet() { player?.release(); player = null }

    override fun onCleared() { finish(); quiet(); file.delete() }
}

/** The buttons of [take] for [unitId]. Recording starts only after the learner grants the microphone. */
@Composable
internal fun RetellRecorder(ctl: CourseController, unitId: String, take: RetellTake = viewModel()) {
    val context = LocalContext.current
    var denied by remember { mutableStateOf(false) }

    fun start() {
        ctl.stopAudio()
        ctl.model.player.pause()
        if (!take.start(unitId)) ctl.model.toast("The microphone is unavailable. Check the app’s microphone permission.")
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        denied = !ok
        if (ok) start() else ctl.model.toast("Microphone access was not granted. You can still listen and practise without recording.")
    }

    if (denied) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.sm)) {
        Icon(Icons.Filled.MicOff, null, Modifier.size(20.dp), tint = Ri.c.danger)
        Text("Microphone access is off. You can allow it in Android settings for Shima Sanpo.", Modifier.weight(1f), color = Ri.c.textPrimary, style = MaterialTheme.typography.bodyMedium)
    }
    // Record (or Stop while recording) is the one filled action; playing the take back is secondary.
    ActionGrid { cell ->
        if (!take.recording) PrimaryButton("Record a reply", {
            if (granted(context)) start() else permission.launch(Manifest.permission.RECORD_AUDIO)
        }, cell, icon = Icons.Filled.Mic)
        else PrimaryButton("Stop · ${take.seconds}s", {
            if (!take.finish()) ctl.model.toast("The microphone could not finish the recording. Try again.")
        }, cell, icon = Icons.Filled.Stop)
        SecondaryButton("Play my reply", {
            ctl.stopAudio()
            if (!take.play()) ctl.model.toast("Your recording could not be played.")
        }, cell, icon = Icons.Filled.PlayArrow, enabled = take.has(unitId))
    }
}

/** Ends a take that is still being recorded when the retelling of [unitId] is no longer open, or the app is not in front. */
@Composable
internal fun EndRetellTake(unitId: String?, take: RetellTake = viewModel()) {
    LaunchedEffect(unitId) { if (unitId == null || !take.has(unitId)) { take.finish(); take.quiet() } }
    val activity = LocalActivity.current
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (activity?.isChangingConfigurations != true) take.finish() }
}

private fun granted(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
