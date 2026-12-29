package com.elgansayer.shimasanpo

import android.app.*
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.elgansayer.shimasanpo.core.interop.StudyForm
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

data class Cue(val line: Int, val form: String, val speech: StudyForm)
data class Speaking(val cue: Cue? = null, val offset: Int? = null, val paused: Boolean = false, val missing: String? = null)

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
    private var base = 0
    private var inspecting = false
    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        current = this
        engine = TextToSpeech(this) { status ->
            main.post {
                if (current === this) {
                    ready = status == TextToSpeech.SUCCESS
                    if (ready) play() else fail()
                }
            }
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            private fun update(id: String, action: () -> Unit) {
                main.post { if (id == serial.toString() && current === this@StudySpeech) action() }
            }
            override fun onStart(id: String) {}
            override fun onRangeStart(id: String, start: Int, end: Int, frame: Int) = update(id) {
                if (!inspecting) state.value = state.value.copy(offset = base + start)
            }
            override fun onError(id: String) = update(id) { fail() }
            override fun onDone(id: String) = update(id) {
                if (!inspecting) {
                    queue = queue.drop(1)
                    base = 0
                    play()
                } else if (queue.isEmpty()) finish()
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
            base = 0
            if (ready) play()
        }
        return START_NOT_STICKY
    }

    fun pause() {
        serial++
        engine.stop()
        base = state.value.offset ?: base
        state.value = state.value.copy(paused = true)
    }

    fun play(sample: StudyForm? = null) {
        val cue = queue.firstOrNull()
        val speech = sample ?: cue?.speech ?: return finish()
        inspecting = sample != null
        if (!inspecting) state.value = Speaking(cue)
        serial++
        engine.stop()
        val locale = Locale.forLanguageTag(speech.language)
        val voice = engine.voices.orEmpty().filter { !it.isNetworkConnectionRequired && it.locale.language == locale.language &&
            TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
            .maxByOrNull { if (it.locale == locale) 1 else 0 }
        if (voice == null || engine.setVoice(voice) != TextToSpeech.SUCCESS) return fail(speech.language)
        engine.setSpeechRate(speed)
        val text = speech.text.drop(if (inspecting) 0 else base)
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, serial.toString()) == TextToSpeech.ERROR) fail(speech.language)
    }

    private fun fail(language: String = queue.firstOrNull()?.speech?.language ?: "?") = finish(language)
    fun finish(missing: String? = null) {
        serial++
        engine.stop()
        state.value = Speaking(missing = missing)
        queue = emptyList()
        stopSelf()
    }
    override fun onDestroy() {
        if (current === this) current = null
        engine.shutdown()
        super.onDestroy()
    }
}
