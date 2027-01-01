package com.elgansayer.shimasanpo.ui

import kotlinx.coroutines.CancellationException
import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.elgansayer.shimasanpo.playback.spokenFrame
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.source.SilenceMediaSource
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.elgansayer.shimasanpo.Ready
import com.elgansayer.shimasanpo.PlaybackHandoff
import com.elgansayer.shimasanpo.StudySpeech
import com.elgansayer.shimasanpo.core.ai.AiIslands
import com.elgansayer.shimasanpo.core.backup.BackupException
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.core.words.WordIslands
import com.elgansayer.shimasanpo.core.words.WordToSave
import com.elgansayer.shimasanpo.data.NativeSettings
import com.elgansayer.shimasanpo.ui.words.LineShown
import com.elgansayer.shimasanpo.ui.words.WordLookup
import com.elgansayer.shimasanpo.ui.screens.IslandExportJobs
import com.elgansayer.shimasanpo.core.content.Sentence
import com.elgansayer.shimasanpo.core.playback.RenderRequest
import com.elgansayer.shimasanpo.core.playback.SpeechFailure
import com.elgansayer.shimasanpo.core.session.WalkActions
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.core.walk.WalkScope
import com.elgansayer.shimasanpo.graph
import com.elgansayer.shimasanpo.playback.Cmd
import com.elgansayer.shimasanpo.playback.PlaybackService
import com.elgansayer.shimasanpo.playback.PlayerView
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Screen-wide state: content, learner data, player connection and the line preview player. */
@OptIn(UnstableApi::class)
class AppModel(app: Application) : AndroidViewModel(app) {
    val graph = app.graph
    val ready = MutableStateFlow<Ready?>(null)
    val loadError = MutableStateFlow<String?>(null)
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val player = PlayerConnection(app)
    val preview = PreviewPlayer(app, viewModelScope, this)
    internal val islandExports = IslandExportJobs(viewModelScope, ::toast)

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    val learner: StateFlow<UserState> = ready.flatMapLatest { it?.repo?.state ?: flowOf(UserState()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserState())

    val native = graph.native

    init {
        viewModelScope.launch {
            try { ready.value = graph.ready.await() } catch (e: Exception) { loadError.value = e.message ?: e.javaClass.simpleName }
        }
        viewModelScope.launch(Dispatchers.IO) {
            graph.nativeReady.first { it }
            // Onboarding already checks both languages before the first lesson.
            if (native.value.onboardingDone) {
                Lang.entries.forEach { lang -> launch { graph.deviceRenderer.prepare(lang) } }
            }
        }
    }

    fun toast(text: String) { messages.tryEmit(text) }

    /** The word window that is open, or null. */
    val lookup = MutableStateFlow<WordLookup?>(null)
    /** Whether the display options are open over the current screen. */
    val displayOpen = MutableStateFlow(false)
    /** An island pack another app sent, waiting for the learner to accept it. */
    val incomingPack = MutableStateFlow<android.net.Uri?>(null)

    /** Opens the word of [line] that starts at [at] in its kana. */
    fun openWord(line: LineShown, at: Int = 0) { lookup.value = WordLookup(listOf(line), 0, at) }

    /** Opens the word of the [index]th of [lines] that starts at [at]; the others follow it word by word. */
    fun openWords(lines: List<LineShown>, index: Int, at: Int) { lookup.value = WordLookup(lines, index, at) }

    /** The line whose islands are being chosen, or null. */
    val savingLine = MutableStateFlow<LineShown?>(null)

    /** Saves [word] to a personal island or takes it off again. Returns what went wrong, if anything. */
    fun toggleWord(word: WordToSave, islandId: String = WordIslands.ID): String? {
        val seed = AiIslands.idSeed(graph.clock.nowMs())
        return tryUpdate { s -> WordIslands.find(s, word, islandId)?.let { WordIslands.removeLine(s, it) } ?: WordIslands.save(s, word, seed, islandId).state }
    }

    /** Saves [word] to a new island called [name]. Returns why it could not. */
    fun saveWordToNew(word: WordToSave, name: String): String? {
        val seed = AiIslands.idSeed(graph.clock.nowMs())
        return tryUpdate { s -> WordIslands.saveToNew(s, word, name, seed).state }
    }

    /** Copies [line] to a personal island or takes that copy off again. Returns what went wrong, if anything. */
    fun toggleLine(line: Sentence, islandId: String): String? {
        val seed = AiIslands.idSeed(graph.clock.nowMs())
        return tryUpdate { s -> WordIslands.findLine(s, line, islandId)?.let { WordIslands.removeLine(s, it) } ?: WordIslands.saveLine(s, line, seed, islandId).state }
    }

    /** Copies [line] to a new island called [name]. Returns why it could not. */
    fun saveLineToNew(line: Sentence, name: String): String? {
        val seed = AiIslands.idSeed(graph.clock.nowMs())
        return tryUpdate { s -> WordIslands.saveLineToNew(s, line, name, seed).state }
    }

    /** Applies [change] to the latest state, or returns why it cannot be applied. */
    private fun tryUpdate(change: (UserState) -> UserState): String? {
        try { change(learner.value) } catch (e: BackupException) { return e.message }
        update { s -> runCatching { change(s) }.getOrDefault(s) }
        return null
    }

    /** Changes a preference of this phone. Runs in the app's scope, so leaving a screen cannot drop the save. */
    fun native(change: (NativeSettings) -> NativeSettings) {
        graph.scope.launch { graph.prefs.update(change) }
    }

    /** Changes how text looks. */
    fun display(change: (DisplaySettings) -> DisplaySettings) = native { it.copy(display = change(it.display)) }

    fun update(change: (UserState) -> UserState): Job = viewModelScope.launch {
        val r = ready.value ?: return@launch
        if (r.repo.recoveryRaw != null) { toast("Saved data needs attention in Backup before changes can be saved."); return@launch }
        r.repo.update(change)
    }

    fun today(): String = ready.value?.repo?.today() ?: ""

    /** Native: `SystemClock.elapsedRealtime()` of the last touch, for the study-time clock. */
    @Volatile var lastTouchMs: Long = 0L

    /** Native: adds practice time to today's activity. */
    fun addStudyTime(seconds: Double) = update { s ->
        val day = ready.value?.repo?.today() ?: return@update s
        com.elgansayer.shimasanpo.core.session.WalkActions.addStudyTime(s, day, seconds)
    }

    /** A completed Japanese line heard outside the island player (preview, study listening). */
    fun creditListen(lineId: String, kind: String) = update { s ->
        val day = ready.value?.repo?.today() ?: return@update s
        val p = com.elgansayer.shimasanpo.core.progress.Progress.recordListen(s.progress, lineId, day)
        WalkActions.touch(s.copy(progress = p, passes = s.passes + (lineId to ((s.passes[lineId] ?: 0) + 1))), kind, lineId, day)
    }

    /** Keep the already loaded scope, line and clip. Starting a new route would reset all three. */
    fun resumeAudio() {
        preview.stop()
        player.resume()
    }

    fun playFrom(lineId: String, scope: WalkScope? = null) {
        preview.stop()
        player.start(lineId, scope, play = true)
    }

    override fun onCleared() {
        preview.release()
        player.release()
    }
}

/** MediaController link to [PlaybackService]; the UI's only way to drive lesson playback. */
class PlayerConnection(private val context: Context) {
    private var future: ListenableFuture<MediaController>? = null
    var controller: MediaController? = null
        private set
    val view = MutableStateFlow(PlayerView())
    private val pending = ArrayList<(MediaController) -> Unit>()

    fun connect() {
        if (future != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val f = MediaController.Builder(context, token)
            .setListener(object : MediaController.Listener {
                override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
                    view.value = PlayerView.from(extras)
                }
            })
            .buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull() ?: return@addListener
            controller = c
            view.value = PlayerView.from(c.sessionExtras)
            pending.forEach { it(c) }
            pending.clear()
        }, ContextCompat.getMainExecutor(context))
    }

    fun release() {
        future?.let { MediaController.releaseFuture(it) }
        future = null
        controller = null
    }

    private fun with(action: (MediaController) -> Unit) {
        val c = controller
        if (c != null) action(c) else { pending += action; connect() }
    }

    fun send(cmd: String, args: Bundle = Bundle.EMPTY) = with { it.sendCustomCommand(SessionCommand(cmd, Bundle.EMPTY), args) }

    fun start(lineId: String?, scope: WalkScope?, play: Boolean) {
        if (play) PlaybackHandoff.toLessonPlayer({ StudySpeech.current?.finish() }) {
            send(Cmd.START, Bundle().apply {
                putString(Cmd.ARG_LINE, lineId); putString(Cmd.ARG_SCOPE, scope?.web); putBoolean(Cmd.ARG_PLAY, true)
            })
        } else send(Cmd.START, Bundle().apply {
            putString(Cmd.ARG_LINE, lineId); putString(Cmd.ARG_SCOPE, scope?.web); putBoolean(Cmd.ARG_PLAY, false)
        })
    }

    fun playPause() = with { c ->
        if (view.value.playWhenReady) c.pause() else resume()
    }

    fun resume() = with { c ->
        val v = view.value
        when {
            v.playWhenReady -> Unit
            v.done -> PlaybackHandoff.toLessonPlayer({ StudySpeech.current?.finish() }) { send(Cmd.RESTART_ROUTE) }
            v.status == "ERROR" -> PlaybackHandoff.toLessonPlayer({ StudySpeech.current?.finish() }) { send(Cmd.RETRY) }
            else -> PlaybackHandoff.toLessonPlayer({ StudySpeech.current?.finish() }) { c.prepare(); c.play() }
        }
    }

    fun pause() = with { it.pause() }
    fun seekInIsland(id: String, number: Int) = send(Cmd.SEEK_IN_ISLAND, Bundle().apply {
        putString(Cmd.ARG_ISLAND, id)
        putInt(Cmd.ARG_NUMBER, number)
    })
    fun nextLine() = with { it.seekToNextMediaItem() }
    fun previousLine() = with { it.seekToPrevious() }
    fun stop() = with { it.stop() }
    fun sleep(minutes: Int, endOfIsland: Boolean) = send(Cmd.SLEEP, Bundle().apply { putInt(Cmd.ARG_MINUTES, minutes); putBoolean(Cmd.ARG_END_OF_ISLAND, endOfIsland) })
}

/**
 * Short foreground previews (a line's Japanese or English, a pair or group of lines). The lesson
 * is paused first so only one thing speaks. Previews use the same voices and cache as lessons.
 */
@OptIn(UnstableApi::class)
class PreviewPlayer(context: Context, private val scope: CoroutineScope, private val model: AppModel) {
    private val exo = ExoPlayer.Builder(context)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
        .setHandleAudioBecomingNoisy(true)
        .build()
    private val factory = ProgressiveMediaSource.Factory(DefaultDataSource.Factory(context))
    /** Key of what is being previewed, or null. */
    val playing = MutableStateFlow<String?>(null)
    private var job: Job? = null
    private var parts: List<Part> = emptyList()
    /** Completion callback of the current play: true only when it played to the end. */
    private var done: ((Boolean) -> Unit)? = null

    private fun finish(completed: Boolean) {
        model.graph.previewFrame = null
        val d = done
        done = null
        d?.invoke(completed)
    }

    data class DeviceVoice(val engine: String, val name: String)
    data class Part(val text: String, val lang: Lang, val lineId: String?, val gapMs: Int = 0, val deviceVoice: DeviceVoice? = null)

    init {
        exo.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) credit(exo.previousMediaItemIndex.takeIf { it >= 0 } ?: (exo.currentMediaItemIndex - 1))
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) { credit(exo.currentMediaItemIndex); playing.value = null; finish(true) }
            }
            // The lesson player, another app or unplugged headphones took the sound: whoever waits for the end is told.
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS || reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)) stop()
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                playing.value = null
                model.toast("Audio could not be played.")
                finish(false)
            }
        })
    }

    private fun credit(index: Int) {
        val tag = exo.getMediaItemAt(index.coerceIn(0, (exo.mediaItemCount - 1).coerceAtLeast(0))).mediaId
        val part = parts.getOrNull(tag.substringBefore('/').toIntOrNull() ?: -1) ?: return
        if (tag.endsWith("/speech") && part.lang == Lang.JA && part.lineId != null) model.creditListen(part.lineId, "input")
    }

    /**
     * One-off play of a line. Like the website's single "speak" buttons it gives no listening
     * credit; only loops, the player and listening drills credit completed Japanese speech.
     */
    fun line(s: Sentence, lang: Lang) = play("${s.id}/${lang.tag}", listOf(Part(if (lang == Lang.JA) s.ttsText else s.english, lang, null)))

    fun play(key: String, list: List<Part>, onDone: ((completed: Boolean) -> Unit)? = null) {
        stop()
        if (list.isEmpty()) { onDone?.invoke(false); return }
        model.player.pause()
        playing.value = key
        done = onDone
        job = scope.launch {
            val speed = model.learner.value.speed
            val sources = ArrayList<MediaSource>()
            try {
                list.forEachIndexed { i, p ->
                    val request = RenderRequest(p.text, p.lang, speed)
                    val clip = p.deviceVoice?.let { model.graph.deviceRenderer.audition(request, it.engine, it.name) }
                        ?: model.graph.renderer.render(request)
                    sources += factory.createMediaSource(MediaItem.Builder().setUri(clip.uri).setMediaId("$i/speech").build())
                    if (p.gapMs > 0 && i < list.lastIndex) sources += SilenceMediaSource.Factory().setDurationUs(p.gapMs * 1000L).setTag("$i/gap").createMediaSource()
                }
            } catch (e: SpeechFailure) {
                playing.value = null
                model.toast(e.message ?: "The voice is not available.")
                finish(false)
                return@launch
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                playing.value = null
                model.toast("Audio could not be prepared.")
                finish(false)
                return@launch
            }
            parts = list
            model.graph.previewFrame = frame@{
                val tag = exo.currentMediaItem?.mediaId ?: return@frame null
                if (!tag.endsWith("/speech")) return@frame null
                val part = parts.getOrNull(tag.substringBefore('/').toIntOrNull() ?: -1) ?: return@frame null
                val id = part.lineId ?: key.removeSuffix("/${part.lang.tag}").takeIf { it != key }
                exo.spokenFrame(model.graph.deviceRenderer, id, part.text, part.lang)
            }
            exo.setMediaSources(sources)
            exo.prepare()
            exo.play()
        }
    }

    fun stop() {
        job?.cancel()
        exo.stop()
        exo.clearMediaItems()
        playing.value = null
        finish(false)
    }

    fun release() { stop(); exo.release() }
}

/**
 * Connecting preloads the first sentence, even before a learner requests audio.
 * A failed preload is not a reason to show a permanent player in reading screens.
 */
internal fun PlayerView.beforeFirstListen(s: UserState): Boolean =
    !playWhenReady && !done && pauseReason == "NONE" &&
        lineInIsland <= 1 && clipIndex <= 0 && s.passes.isEmpty()

/** Shared by the home postcard and the player, including filtered and one-line islands. */
internal val PlayerView.islandProgress: Float
    get() = if (done) 1f else ((lineInIsland - 1).toFloat() / (islandLineCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
