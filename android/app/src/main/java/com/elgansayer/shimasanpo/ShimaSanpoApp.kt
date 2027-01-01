package com.elgansayer.shimasanpo

import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Process
import com.elgansayer.shimasanpo.ai.AiHelper
import com.elgansayer.shimasanpo.ai.AiPrefs
import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.playback.Clock
import com.elgansayer.shimasanpo.core.translate.GlossEntry
import com.elgansayer.shimasanpo.core.translate.TranslationCache
import com.elgansayer.shimasanpo.data.ContentStore
import com.elgansayer.shimasanpo.data.NativePrefs
import com.elgansayer.shimasanpo.data.NativeSettings
import com.elgansayer.shimasanpo.data.SecretStore
import com.elgansayer.shimasanpo.data.StateRepository
import com.elgansayer.shimasanpo.data.UserDatabase
import com.elgansayer.shimasanpo.translate.PhoneTranslator
import com.elgansayer.shimasanpo.translate.Translator
import com.elgansayer.shimasanpo.core.providers.ProviderEndpoints
import com.elgansayer.shimasanpo.core.providers.SpeechProviders
import com.elgansayer.shimasanpo.packs.VoicePacks
import com.elgansayer.shimasanpo.plus.PlusStore
import com.elgansayer.shimasanpo.plus.createPlusStore
import com.elgansayer.shimasanpo.tts.ClipCache
import com.elgansayer.shimasanpo.core.backup.UserState
import com.elgansayer.shimasanpo.core.packs.VoicePack
import com.elgansayer.shimasanpo.tts.DeviceSpeechRenderer
import com.elgansayer.shimasanpo.tts.providers.ProviderPrefs
import com.elgansayer.shimasanpo.tts.providers.ProviderSpeechRenderer
import com.elgansayer.shimasanpo.tts.providers.RoutedSpeechRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

class ShimaSanpoApp : Application() {
    val graph: AppGraph by lazy { AppGraph(this) }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG && currentProcessName() == "$packageName:ui_gallery") return
        // Re-arms the optional daily reminder (after a restore, or if Android dropped the alarm).
        graph.scope.launch { com.elgansayer.shimasanpo.notify.Reminders.scheduleDaily(this@ShimaSanpoApp, graph.prefs.current()) }
    }

    private fun currentProcessName(): String? =
        if (Build.VERSION.SDK_INT >= 28) getProcessName()
        else getSystemService(ActivityManager::class.java)?.runningAppProcesses
            ?.firstOrNull { it.pid == Process.myPid() }?.processName
}

val Context.graph: AppGraph get() = (applicationContext as ShimaSanpoApp).graph

/** Loaded content and learner state. Available once [AppGraph.ready] completes. */
class Ready(val content: ContentStore, val repo: StateRepository)

/**
 * Process-wide objects. Content (read-only, bundled) and learner data (Room) are separate stores.
 * Nothing here talks to the network unless the learner consents to an optional voice provider, AI
 * helper or translator first; device voices are the default.
 */
class AppGraph(private val app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val clock = Clock { System.currentTimeMillis() }
    val prefs = NativePrefs(app)
    val secrets by lazy { SecretStore(app) }
    val db: UserDatabase by lazy { UserDatabase.build(app) }

    private val _native = MutableStateFlow(NativeSettings())
    /** Native-only settings; starts with defaults and follows DataStore. */
    val native: StateFlow<NativeSettings> = _native
    @Volatile private var nativeLoaded = false
    /** True once DataStore has delivered the stored native settings (avoids an onboarding flash). */
    val nativeReady = MutableStateFlow(false)

    val cache = ClipCache(File(app.noBackupFilesDir, "speech")) { _native.value.cacheCapMb.toLong() * 1024 * 1024 }
    val providerPrefs = ProviderPrefs(app)
    internal val deviceRenderer = DeviceSpeechRenderer(app, cache) { _native.value }
    private val providerRenderer = ProviderSpeechRenderer(cache, providerPrefs, secrets,
        learner = { runCatching { ready.getCompleted().repo.state.value }.getOrDefault(UserState()) },
        providers = SpeechProviders(endpoints = ProviderEndpoints(plus = BuildConfig.PLUS_URL)))
    /** Recorded voices. The bundled list is empty until packs are published; then nothing about them is shown. */
    val packs = VoicePacks(File(app.noBackupFilesDir, "voice-packs"), VoicePack.catalog(app.assets.open("voice-packs.json").use { it.readBytes().decodeToString() }), cache)
    /** Device voices unless the learner chose a recorded voice or a consented provider; never falls back silently. */
    internal var lessonFrame: (() -> com.elgansayer.shimasanpo.playback.SpokenFrame?)? = null
    internal var previewFrame: (() -> com.elgansayer.shimasanpo.playback.SpokenFrame?)? = null
    internal val spoken = kotlinx.coroutines.flow.flow {
        while (true) {
            emit((previewFrame ?: lessonFrame)?.invoke())
            kotlinx.coroutines.delay(45)
        }
    }.flowOn(kotlinx.coroutines.Dispatchers.Main.immediate)
        .stateIn(scope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(0, 0), null)
    val renderer = RoutedSpeechRenderer(deviceRenderer, providerRenderer, packs, { providerPrefs.current().packVoice })
    /** Audio downloaded ahead for offline use (Settings, Offline downloads). */
    val offline by lazy { com.elgansayer.shimasanpo.offline.OfflineDownloads(this) }

    val aiPrefs = AiPrefs(app)
    /** The AI service the learner set up, for the Coach, the Lab and the AI translator. */
    val ai by lazy { AiHelper(aiPrefs, secrets, BuildConfig.PLUS_URL) }
    /** The subscription in Google Play, or null in a build that does not offer it. */
    val plus: PlusStore? by lazy { createPlusStore(app, secrets, scope) }
    /** For each time the app opens: see [PlusStore.refresh]. */
    fun checkPlus() { plus?.let { scope.launch { try { it.refresh() } catch (_: AiFailure) {} } } }
    val phoneTranslator by lazy { PhoneTranslator(app) }
    val translator by lazy {
        Translator(scope, aiPrefs, ai, phoneTranslator, TranslationCache(File(app.noBackupFilesDir, "translations.json"))) { ready.await().content.words.map { GlossEntry(it.written, it.reading, it.meaning) } }
    }

    /** Opens the content database (copied and verified on first run) and loads learner state. */
    val ready: Deferred<Ready> = scope.async(Dispatchers.IO, start = kotlinx.coroutines.CoroutineStart.LAZY) {
        val content = ContentStore.open(app)
        val repo = StateRepository(db, { content.contentIds }, clock)
        repo.load()
        launch { runCatching { repo.pruneHeard() } }
        Ready(content, repo)
    }

    init {
        scope.launch { prefs.settings.collect { _native.value = it; nativeLoaded = true; nativeReady.value = true } }
    }

    suspend fun nativeSettings(): NativeSettings = if (nativeLoaded) _native.value else prefs.current()
}
