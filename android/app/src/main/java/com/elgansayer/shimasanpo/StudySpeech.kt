package com.elgansayer.shimasanpo

import android.app.*
import android.content.Intent
import android.media.MediaPlayer
import android.os.PowerManager
import java.io.File
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.elgansayer.shimasanpo.core.interop.StudyForm
import com.elgansayer.shimasanpo.core.interop.SpeechTimeline
import kotlinx.coroutines.flow.MutableStateFlow

data class Cue(val line: Int, val form: String, val speech: StudyForm)
data class Speaking(val cue: Cue? = null, val offset: Int? = null, val paused: Boolean = false, val missing: String? = null, val position: Int = 0, val duration: Int = 0)

/** The queue survives a hidden activity. Only callbacks from the current utterance can advance it. */
class StudySpeech : Service() {
    companion object {
        val state = MutableStateFlow(Speaking())
        var current: StudySpeech? = null
            private set
        var pending = listOf<Cue>()
        var speed = 1f
    }
    private val main = Handler(Looper.getMainLooper())
    private lateinit var engine: TextToSpeech
    private var ready = false
    private var serial = 0
    private var queue = listOf<Cue>()
    private var player: MediaPlayer? = null
    private var preview: MediaPlayer? = null
    private var initialized = false
    private var unavailable: String? = null
    private var wav: File? = null
    private var sampleRate = 0
    private val boundaries = mutableListOf<Pair<Int, Int>>()
    private var inspecting = false
    private var timeline: SpeechTimeline? = null
    private val poll = Runnable { player?.let(::tick) }
    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        current = this
        engine = TextToSpeech(this) { status ->
            main.post {
                if (current === this) {
                    ready = status == TextToSpeech.SUCCESS
                    initialized = true
                    if (queue.isNotEmpty()) play()
                }
            }
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            private fun update(id: String, action: () -> Unit) {
                main.post { if (id == serial.toString() && current === this@StudySpeech) action() }
            }
            override fun onStart(id: String) {}
            override fun onBeginSynthesis(id: String, sampleRateInHz: Int, audioFormat: Int, channelCount: Int) = update(id) {
                if (!inspecting) sampleRate = sampleRateInHz
            }
            override fun onRangeStart(id: String, start: Int, end: Int, frame: Int) = update(id) {
                if (!inspecting && frame >= 0) boundaries.add(frame to start)
            }
            override fun onError(id: String) = update(id) {
                if (inspecting && queue.isNotEmpty()) state.value = state.value.copy(missing = engine.voice?.locale?.toLanguageTag())
                else fail()
            }
            override fun onDone(id: String) = update(id) {
                if (inspecting) {
                    if (queue.isEmpty()) finish()
                } else startAudio()
            }
        })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val label = getString(R.string.playback_channel)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("study", label, NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 0, Intent(this, StudySpeech::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        startForeground(403, Notification.Builder(this, "study").setContentTitle(getString(R.string.app_name))
            .setContentText(label).setSmallIcon(android.R.drawable.ic_media_play)
            .addAction(Notification.Action.Builder(null, getString(android.R.string.cancel), stop).build()).build())
        if (intent?.action == "stop") finish() else {
            queue = pending
            pending = emptyList()
            releaseAudio()
            unavailable = null
            if (initialized) play()
        }
        return START_NOT_STICKY
    }

    private fun releaseAudio() {
        main.removeCallbacks(poll)
        timeline = null
        preview?.release()
        preview = null
        player?.release()
        player = null
        wav?.delete()
        wav = null
        boundaries.clear()
        sampleRate = 0
    }

    private fun startAudio() {
        try {
            val audio = MediaPlayer()
            player = audio
            audio.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
            audio.setDataSource(requireNotNull(wav).path)
            audio.setOnErrorListener { source, _, _ ->
                if (player === source) fail()
                true
            }
            audio.setOnSeekCompleteListener { source -> if (player === source) tick(source) }
            audio.setOnCompletionListener {
                if (player === it) {
                    queue = queue.drop(1)
                    releaseAudio()
                    play()
                }
            }
            timeline = SpeechTimeline(sampleRate, boundaries, queue.first().speech.text)
            audio.prepare()
            wav?.delete()
            if (!state.value.paused) {
                audio.playbackParams = audio.playbackParams.setSpeed(speed)
                audio.start()
            }
            tick(audio)
        } catch (_: Exception) { fail() }
    }

    private fun tick(audio: MediaPlayer) {
        if (player !== audio) return
        val ms = audio.currentPosition
        state.value = state.value.copy(position = ms, duration = audio.duration, offset = timeline?.offsetAt(ms))
        main.removeCallbacks(poll)
        if (!state.value.paused) main.postDelayed(poll, 50)
    }

    fun seek(ms: Int) {
        player?.seekTo(ms.toLong(), MediaPlayer.SEEK_CLOSEST)
    }

    fun rate(value: Float) {
        speed = value
        if (!state.value.paused) player?.let { it.playbackParams = it.playbackParams.setSpeed(value) }
    }

    fun pause() {
        val audio = player
        if (audio?.isPlaying == true) audio.pause()
        state.value = state.value.copy(paused = true)
        if (audio != null) tick(audio)
    }

    private fun recorded(speech: StudyForm) {
        val source = requireNotNull(speech.audio)
        try {
            val file = File.createTempFile("course", ".mp3", cacheDir)
            try {
                file.writeBytes(android.util.Base64.decode(source.data, android.util.Base64.NO_WRAP))
                if (inspecting) {
                    val audio = MediaPlayer()
                    preview = audio
                    audio.setDataSource(file.path)
                    audio.setOnCompletionListener { if (preview === it) { preview = null; it.release() } }
                    audio.setOnErrorListener { _, _, _ -> fail(speech.language); true }
                    audio.prepare()
                    audio.start()
                } else {
                    wav = file
                    sampleRate = 1000
                    boundaries.addAll(source.marks)
                    startAudio()
                }
            } finally { file.delete() }
        } catch (_: Exception) { fail(speech.language) }
    }

    fun play(sample: StudyForm? = null) {
        preview?.release()
        preview = null
        if (sample == null && state.value.paused && player != null) {
            serial++
            engine.stop()
            inspecting = false
            state.value = state.value.copy(paused = false, missing = null)
            val audio = requireNotNull(player)
            audio.playbackParams = audio.playbackParams.setSpeed(speed)
            audio.start()
            tick(audio)
            return
        }
        val cue = queue.firstOrNull()
        val speech = sample ?: cue?.speech ?: return finish(unavailable)
        inspecting = sample != null
        if (!inspecting) {
            releaseAudio()
            state.value = Speaking(cue, missing = unavailable)
        }
        serial++
        engine.stop()
        val preferred = getSharedPreferences("study", MODE_PRIVATE).getString("voice/${speech.language}", null)
        if (speech.audio != null && preferred.isNullOrEmpty()) return recorded(speech)
        val options = if (ready) engine.localVoices(speech.language) else emptyList()
        val voice = options.firstOrNull { it.name == preferred } ?: options.firstOrNull()
        if (voice == null || engine.setVoice(voice) != TextToSpeech.SUCCESS) {
            if (speech.audio != null) return recorded(speech)
            fail(speech.language)
            return
        }
        engine.setSpeechRate(if (inspecting) speed else 1f)
        val result = if (inspecting) engine.speak(speech.text, TextToSpeech.QUEUE_FLUSH, null, serial.toString())
        else {
            val file = try { File.createTempFile("walk", ".wav", cacheDir) } catch (_: Exception) { return fail() }
            wav = file
            engine.synthesizeToFile(speech.text, android.os.Bundle(), file, serial.toString())
        }
        if (result == TextToSpeech.ERROR) fail(speech.language)
    }

    private fun fail(language: String = queue.firstOrNull()?.speech?.language ?: "?") {
        if (inspecting && queue.isNotEmpty()) {
            state.value = state.value.copy(missing = language)
        } else if (queue.firstOrNull()?.form?.startsWith("@") == true && queue.size > 1) {
            unavailable = language
            queue = queue.drop(1)
            play()
        } else finish(language)
    }
    fun finish(missing: String? = null) {
        serial++
        engine.stop()
        releaseAudio()
        state.value = Speaking(missing = missing)
        queue = emptyList()
        stopSelf()
    }
    override fun onDestroy() {
        if (current === this) {
            current = null
            if (state.value.cue != null) state.value = Speaking()
        }
        releaseAudio()
        engine.shutdown()
        super.onDestroy()
    }
}
