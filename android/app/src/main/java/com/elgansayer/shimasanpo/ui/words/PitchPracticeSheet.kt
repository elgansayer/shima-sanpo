package com.elgansayer.shimasanpo.ui.words

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.elgansayer.shimasanpo.core.words.PitchAnalysis
import com.elgansayer.shimasanpo.core.words.PitchPattern
import com.elgansayer.shimasanpo.core.words.PitchPractice
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Opt-in, local-only pronunciation comparison against a verified Tokyo pitch pattern.
 * Keeps audio solely in memory for the open session, discards it on close or delete,
 * leaves unvoiced/uncertain segments blank, and never modifies review scores.
 */
@Composable
internal fun PitchPracticeSection(pattern: PitchPattern) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var pcm by remember { mutableStateOf<ShortArray?>(null) }
    var analysis by remember { mutableStateOf<PitchAnalysis?>(null) }
    var recordJob by remember { mutableStateOf<Job?>(null) }
    var playJob by remember { mutableStateOf<Job?>(null) }

    fun stopPlayback() {
        playJob?.cancel()
        playJob = null
        playing = false
    }

    fun stopRecording() {
        recordJob?.cancel()
        recordJob = null
        recording = false
    }

    fun discard() {
        stopPlayback()
        stopRecording()
        pcm = null
        analysis = null
        status = "Recording discarded."
    }

    @SuppressLint("MissingPermission")
    fun startRecording() {
        stopPlayback()
        pcm = null
        analysis = null
        status = "Recording locally (up to ${PitchPractice.MAX_RECORDING_SECONDS} seconds)…"
        recording = true
        recordJob = scope.launch {
            val captured = withContext(Dispatchers.IO) {
                val sr = PitchPractice.SAMPLE_RATE_HZ
                val minBuf = AudioRecord.getMinBufferSize(
                    sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                )
                if (minBuf <= 0) return@withContext null
                val maxSamples = sr * PitchPractice.MAX_RECORDING_SECONDS
                val buffer = ShortArray(maxSamples)
                var count = 0
                val recorder = try {
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sr,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf.coerceAtLeast(4096),
                    )
                } catch (_: SecurityException) {
                    return@withContext null
                } catch (_: IllegalArgumentException) {
                    return@withContext null
                }
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    recorder.release()
                    return@withContext null
                }
                val chunk = ShortArray(1024)
                try {
                    recorder.startRecording()
                    while (isActive && count < maxSamples) {
                        val read = recorder.read(chunk, 0, chunk.size.coerceAtMost(maxSamples - count))
                        if (read > 0) {
                            chunk.copyInto(buffer, count, 0, read)
                            count += read
                        } else if (read < 0) {
                            break
                        }
                    }
                } finally {
                    runCatching { recorder.stop() }
                    recorder.release()
                }
                buffer.copyOf(count)
            }
            recording = false
            if (captured == null || captured.isEmpty()) {
                status = "Microphone unavailable or interrupted. Check permission and try again."
                return@launch
            }
            pcm = captured
            val result = withContext(Dispatchers.Default) { PitchPractice.analyzeContour(captured) }
            analysis = result
            status = result.confidenceNote
        }
    }

    fun replay() {
        val data = pcm ?: return
        stopPlayback()
        playing = true
        status = "Playing your recording…"
        playJob = scope.launch {
            withContext(Dispatchers.IO) {
                val sr = PitchPractice.SAMPLE_RATE_HZ
                val minBuf = AudioTrack.getMinBufferSize(
                    sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT,
                )
                if (minBuf <= 0) return@withContext
                val track = runCatching {
                    AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                .build(),
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sr)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build(),
                        )
                        .setBufferSizeInBytes(minBuf.coerceAtLeast(data.size * 2))
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .build()
                }.getOrNull() ?: return@withContext
                try {
                    track.write(data, 0, data.size)
                    track.play()
                    val durationMs = (data.size * 1000L) / sr
                    val end = System.currentTimeMillis() + durationMs + 150L
                    while (isActive && System.currentTimeMillis() < end) {
                        kotlinx.coroutines.delay(50)
                    }
                } finally {
                    runCatching { track.stop() }
                    track.release()
                }
            }
            playing = false
            status = analysis?.confidenceNote
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        if (granted) startRecording()
        else status = "Microphone access was denied. You can continue listening or return to your walk."
    }

    DisposableEffect(Unit) {
        onDispose {
            playJob?.cancel()
            recordJob?.cancel()
            pcm = null
            analysis = null
        }
    }

    if (!open) {
        SecondaryButton("Practice pronunciation", { open = true }, icon = Icons.Filled.Mic)
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
        Text(
            "Local only: your recording stays in memory for this screen, is discarded when you leave, and never affects review scores. Unvoiced sounds and uncertain pitch stay blank.",
            style = MaterialTheme.typography.bodySmall,
            color = Ri.c.textSecondary,
        )
        if (denied) {
            Text(
                "Microphone access is off. Allow it in Android settings to compare your pitch, or keep listening without recording.",
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = Ri.c.danger,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            if (!recording) {
                PrimaryButton(
                    "Record word",
                    {
                        if (hasMicPermission(context)) startRecording()
                        else permission.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    icon = Icons.Filled.Mic,
                )
            } else {
                PrimaryButton("Stop", { stopRecording() }, icon = Icons.Filled.Stop)
            }
            SecondaryButton(
                if (playing) "Stop replay" else "Replay",
                { if (playing) stopPlayback() else replay() },
                enabled = pcm != null && !recording,
                icon = if (playing) Icons.Filled.Stop else Icons.Filled.PlayArrow,
            )
            if (pcm != null) {
                QuietButton("Delete recording", { discard() }, icon = Icons.Filled.Delete, color = Ri.c.danger)
            }
            QuietButton("Hide practice", {
                discard()
                open = false
            })
        }
        status?.let {
            Text(
                it,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodySmall,
                color = Ri.c.textSecondary,
            )
        }
        analysis?.let { result ->
            val aligned = remember(pattern, result) { PitchPractice.alignToMoras(result, pattern.moras.size) }
            val description = remember(pattern, aligned) { PitchPractice.describeComparison(pattern, aligned) }
            val refInk = Ri.c.primary
            val userInk = Ri.c.textPrimary
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .semantics { contentDescription = "Pitch comparison: $description" },
            ) {
                val n = pattern.moras.size
                if (n <= 0) return@Canvas
                val refPts = pattern.moras.indices.map { i ->
                    Offset(size.width * (i + 0.5f) / n, if (pattern.high[i]) 12.dp.toPx() else size.height - 12.dp.toPx())
                }
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                refPts.zipWithNext().forEach { (a, b) ->
                    drawLine(refInk, a, b, strokeWidth = 2.dp.toPx(), pathEffect = dash)
                }
                refPts.forEach { drawCircle(refInk, 3.dp.toPx(), it) }
                // Draw only adjacent voiced bins; unvoiced/null segments remain blank.
                for (i in 0 until n) {
                    val v = aligned.getOrNull(i) ?: continue
                    val pt = Offset(size.width * (i + 0.5f) / n, size.height - 12.dp.toPx() - (size.height - 24.dp.toPx()) * v.toFloat())
                    drawCircle(userInk, 4.dp.toPx(), pt)
                    val prev = aligned.getOrNull(i - 1)
                    if (prev != null) {
                        val prevPt = Offset(
                            size.width * (i - 0.5f) / n,
                            size.height - 12.dp.toPx() - (size.height - 24.dp.toPx()) * prev.toFloat(),
                        )
                        drawLine(userInk, prevPt, pt, strokeWidth = 2.5.dp.toPx())
                    }
                }
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = Ri.c.textSecondary)
        }
    }
}

private fun hasMicPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
