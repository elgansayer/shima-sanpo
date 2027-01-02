package com.elgansayer.shimasanpo.data

import com.elgansayer.shimasanpo.core.exams.ExamCentre
import android.content.Context
import com.elgansayer.shimasanpo.core.content.parseObject
import com.elgansayer.shimasanpo.core.display.DisplaySettings
import com.elgansayer.shimasanpo.core.progress.ListeningLog
import com.elgansayer.shimasanpo.core.time.ReminderTime
import com.elgansayer.shimasanpo.ui.theme.ThemeAccent
import com.elgansayer.shimasanpo.ui.theme.ThemeMode
import com.elgansayer.shimasanpo.ui.theme.UiDensity
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put

private val Context.nativeStore: DataStore<Preferences> by preferencesDataStore(name = "native_prefs")

/** Android-only preferences (voices, privacy, storage). Exported in the native backup only. */
data class NativeSettings(
    val onboardingDone: Boolean = false,
    val jaEngine: String = "",
    val jaVoice: String = "",
    val enEngine: String = "",
    val enVoice: String = "",
    /** "full": show the line once spoken; "private": island, line number and phase only. */
    val lockScreenText: String = "full",
    val cacheCapMb: Int = 300,
    /** Adds speaking time after long sentences in answer gaps. */
    val longSentenceTime: Boolean = false,
    /** Announce the countdown in TalkBack at most at phase changes. */
    val announcePhases: Boolean = true,
    /** "system", "light" or "dark"; empty until the learner chooses (see ThemeMode.of). */
    val themeMode: String = "",
    /** App text size in percent within [TEXT_SCALE], applied on top of Android's font size. */
    val textScale: Int = 100,
    /** Daily practice reminder (a notification) at [reminderMinute] minutes after midnight. */
    val reminderOn: Boolean = false,
    val reminderMinute: Int = ReminderTime.DEFAULT,
    /** Outside-listening timer: when it ends (wall clock ms, 0 when none) and its length. */
    val listeningEndsAt: Long = 0L,
    val listeningMinutes: Int = 5,
    /** Text, spacing, fonts and what each line shows. */
    val display: DisplaySettings = DisplaySettings(),
    val uiDensity: UiDensity = UiDensity.DEFAULT,
    val accent: ThemeAccent = ThemeAccent.TEAL,
    val tuning: AppearanceTuning = AppearanceTuning(),
    val practice: PracticeProfile = PracticeProfile(),
    /** Time for a section of a timed mock, in percent of the published time. */
    val examTime: Int = 100,
) {
    fun toJson(): JsonObject = buildJsonObject {
        put("onboardingDone", onboardingDone); put("jaEngine", jaEngine); put("jaVoice", jaVoice)
        put("enEngine", enEngine); put("enVoice", enVoice); put("lockScreenText", lockScreenText)
        put("cacheCapMb", cacheCapMb); put("longSentenceTime", longSentenceTime); put("announcePhases", announcePhases)
        put("reminderOn", reminderOn); put("reminderMinute", reminderMinute); put("listeningMinutes", listeningMinutes)
        put("themeMode", themeMode); put("textScale", textScale); put("display", display.toJson())
        put("uiDensity", uiDensity.key); put("accent", accent.key)
        put("appearanceTuning", tuning.toJson()); put("practiceProfile", practice.toJson())
        put("examTime", examTime)
    }

    companion object {
        val THEME_MODES = ThemeMode.entries.map { it.key }.toSet()
        val TEXT_SCALE = 85..200

        fun fromJson(o: JsonObject?, base: NativeSettings): NativeSettings {
            if (o == null) return base
            fun s(k: String) = (o[k] as? JsonPrimitive)?.takeIf { it.isString }?.content
            fun b(k: String) = (o[k] as? JsonPrimitive)?.booleanOrNull
            return base.copy(
                jaEngine = s("jaEngine") ?: base.jaEngine, jaVoice = s("jaVoice") ?: base.jaVoice,
                enEngine = s("enEngine") ?: base.enEngine, enVoice = s("enVoice") ?: base.enVoice,
                lockScreenText = s("lockScreenText")?.takeIf { it in setOf("full", "private") } ?: base.lockScreenText,
                cacheCapMb = (o["cacheCapMb"] as? JsonPrimitive)?.intOrNull?.coerceIn(50, 4000) ?: base.cacheCapMb,
                longSentenceTime = b("longSentenceTime") ?: base.longSentenceTime,
                announcePhases = b("announcePhases") ?: base.announcePhases,
                reminderOn = b("reminderOn") ?: base.reminderOn,
                reminderMinute = (o["reminderMinute"] as? JsonPrimitive)?.intOrNull?.takeIf(ReminderTime::valid) ?: base.reminderMinute,
                listeningMinutes = (o["listeningMinutes"] as? JsonPrimitive)?.intOrNull?.takeIf { it in 1..ListeningLog.MAX_MINUTES } ?: base.listeningMinutes,
                themeMode = s("themeMode")?.takeIf { it in THEME_MODES } ?: base.themeMode,
                textScale = (o["textScale"] as? JsonPrimitive)?.intOrNull?.takeIf { it in TEXT_SCALE } ?: base.textScale,
                display = DisplaySettings.from(o["display"] as? JsonObject, base.display),
                uiDensity = UiDensity.fromKey(s("uiDensity")) ?: base.uiDensity,
                accent = ThemeAccent.fromKey(s("accent")) ?: base.accent,
                tuning = AppearanceTuning.fromJson(o["appearanceTuning"] as? JsonObject, base.tuning),
                practice = PracticeProfile.fromJson(o["practiceProfile"] as? JsonObject, base.practice),
                examTime = (o["examTime"] as? JsonPrimitive)?.intOrNull?.takeIf { it in ExamCentre.TIME_PERCENT } ?: base.examTime,
            )
        }
    }
}

class NativePrefs(private val context: Context) {
    private object K {
        val onboarding = booleanPreferencesKey("onboarding_done")
        val jaEngine = stringPreferencesKey("ja_engine")
        val jaVoice = stringPreferencesKey("ja_voice")
        val enEngine = stringPreferencesKey("en_engine")
        val enVoice = stringPreferencesKey("en_voice")
        val lock = stringPreferencesKey("lock_screen_text")
        val cache = intPreferencesKey("cache_cap_mb")
        val longTime = booleanPreferencesKey("long_sentence_time")
        val announce = booleanPreferencesKey("announce_phases")
        val checkpoint = stringPreferencesKey("checkpoint")
        val reminderOn = booleanPreferencesKey("reminder_on")
        val reminderMinute = intPreferencesKey("reminder_minute")
        val listeningEndsAt = longPreferencesKey("listening_ends_at")
        val listeningMinutes = intPreferencesKey("listening_minutes")
        val themeMode = stringPreferencesKey("theme_mode")
        val textScale = intPreferencesKey("text_scale")
        val display = stringPreferencesKey("display")
        val uiDensity = stringPreferencesKey("ui_density")
        val accent = stringPreferencesKey("accent")
        val tuning = stringPreferencesKey("appearance_tuning")
        val practice = stringPreferencesKey("practice_profile")
        val examTime = intPreferencesKey("exam_time")
        val places = stringPreferencesKey("places")
    }

    private fun read(p: Preferences) = NativeSettings(
        onboardingDone = p[K.onboarding] ?: false,
        jaEngine = p[K.jaEngine] ?: "", jaVoice = p[K.jaVoice] ?: "",
        enEngine = p[K.enEngine] ?: "", enVoice = p[K.enVoice] ?: "",
        lockScreenText = p[K.lock] ?: "full",
        cacheCapMb = p[K.cache] ?: 300,
        longSentenceTime = p[K.longTime] ?: false,
        announcePhases = p[K.announce] ?: true,
        reminderOn = p[K.reminderOn] ?: false,
        reminderMinute = p[K.reminderMinute]?.takeIf(ReminderTime::valid) ?: ReminderTime.DEFAULT,
        listeningEndsAt = p[K.listeningEndsAt] ?: 0L,
        listeningMinutes = p[K.listeningMinutes] ?: 5,
        themeMode = p[K.themeMode]?.takeIf { it in NativeSettings.THEME_MODES } ?: "",
        textScale = p[K.textScale]?.takeIf { it in NativeSettings.TEXT_SCALE } ?: 100,
        display = DisplaySettings.from(p[K.display]?.let { runCatching { parseObject(it) }.getOrNull() }),
        uiDensity = UiDensity.fromKey(p[K.uiDensity]) ?: UiDensity.DEFAULT,
        accent = ThemeAccent.fromKey(p[K.accent]) ?: ThemeAccent.TEAL,
        tuning = AppearanceTuning.fromJson(p[K.tuning]?.let { runCatching { parseObject(it) }.getOrNull() }, AppearanceTuning()),
        practice = PracticeProfile.fromJson(p[K.practice]?.let { runCatching { parseObject(it) }.getOrNull() }, PracticeProfile()),
        examTime = p[K.examTime]?.takeIf { it in ExamCentre.TIME_PERCENT } ?: 100,
    )

    val settings: Flow<NativeSettings> = context.nativeStore.data.map(::read)

    suspend fun current(): NativeSettings = settings.first()

    suspend fun update(change: (NativeSettings) -> NativeSettings) {
        context.nativeStore.edit { p ->
            val cur = read(p)
            val n = change(cur)
            p[K.onboarding] = n.onboardingDone; p[K.jaEngine] = n.jaEngine; p[K.jaVoice] = n.jaVoice
            p[K.enEngine] = n.enEngine; p[K.enVoice] = n.enVoice; p[K.lock] = n.lockScreenText
            p[K.cache] = n.cacheCapMb; p[K.longTime] = n.longSentenceTime; p[K.announce] = n.announcePhases
            p[K.reminderOn] = n.reminderOn; p[K.reminderMinute] = n.reminderMinute
            p[K.listeningEndsAt] = n.listeningEndsAt; p[K.listeningMinutes] = n.listeningMinutes
            when (n.themeMode) {
                "" -> p.remove(K.themeMode)
                in NativeSettings.THEME_MODES -> p[K.themeMode] = n.themeMode
            }
            if (n.textScale in NativeSettings.TEXT_SCALE) p[K.textScale] = n.textScale
            p[K.display] = n.display.toJson().toString()
            p[K.uiDensity] = n.uiDensity.key
            p[K.accent] = n.accent.key
            p[K.tuning] = n.tuning.toJson().toString()
            p[K.practice] = n.practice.toJson().toString()
            p[K.examTime] = n.examTime
        }
    }

    val checkpoint: Flow<String?> = context.nativeStore.data.map { it[K.checkpoint] }
    suspend fun saveCheckpoint(json: String?) {
        context.nativeStore.edit { if (json == null) it.remove(K.checkpoint) else it[K.checkpoint] = json }
    }

    private fun places(p: Preferences) = p[K.places]?.let { runCatching { parseObject(it) }.getOrNull() } ?: JsonObject(emptyMap())

    /** Where the learner was in [screen], such as an island's Listen tab, the last time it was open. */
    suspend fun place(screen: String): String? = (places(context.nativeStore.data.first())[screen] as? JsonPrimitive)?.content

    /** Keeps the place of the [MAX_PLACES] screens used last, on this phone only. */
    suspend fun savePlace(screen: String, at: String) {
        context.nativeStore.edit { p ->
            val kept = places(p).filterKeys { it != screen }.entries.toList().takeLast(MAX_PLACES - 1).associate { it.toPair() }
            p[K.places] = JsonObject(kept + (screen to JsonPrimitive(at))).toString()
        }
    }

    private companion object { const val MAX_PLACES = 100 }
}
