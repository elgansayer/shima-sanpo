package com.elgansayer.shimasanpo.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.playback.Cmd
import com.elgansayer.shimasanpo.tts.VoiceRules
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.IslandPostcard
import com.elgansayer.shimasanpo.ui.LinkRow
import com.elgansayer.shimasanpo.ui.Page
import com.elgansayer.shimasanpo.ui.PreviewPlayer
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.RiCard
import com.elgansayer.shimasanpo.ui.RiMenu
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.TonalButton
import com.elgansayer.shimasanpo.ui.showActionFirst
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import com.elgansayer.shimasanpo.ui.words.Expandable
import com.elgansayer.shimasanpo.ui.words.Jp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** What the device offers for one language. */
data class VoiceStatus(val engine: String, val engineLabel: String, val voices: List<Voice>, val chosen: Voice?)

/** Lists offline voices per language on the default (or chosen) engine. */
suspend fun checkVoices(context: Context, engine: String, lang: Lang, preferred: String): Pair<VoiceStatus?, String?> {
    val done = CompletableDeferred<Int>()
    val tts = if (engine.isNotEmpty()) TextToSpeech(context, { done.complete(it) }, engine) else TextToSpeech(context) { done.complete(it) }
    try {
        val status = withTimeoutOrNull(12_000) { done.await() }
        if (status != TextToSpeech.SUCCESS) return null to "Your phone’s speech engine didn’t respond. You can read now. For audio, check that a speech engine is installed and enabled."
        val voices = runCatching { tts.voices?.toList() }.getOrNull().orEmpty()
        val name = engine.ifEmpty { tts.defaultEngine.orEmpty() }
        val label = tts.engines.firstOrNull { it.name == name }?.label ?: name
        val chosen = withContext(Dispatchers.IO) {
            VoiceRules.choose(voices, lang, preferred) { tts.setVoice(it) == TextToSpeech.SUCCESS }
        }
        return VoiceStatus(name, label, voices, chosen) to null
    } finally {
        tts.shutdown()
    }
}

@Composable
fun VoicesScreen(model: AppModel, onboarding: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val native by model.native.collectAsStateWithLifecycle()
    val t = Ri.c
    val preview by model.preview.playing.collectAsStateWithLifecycle()
    var english by remember { mutableStateOf<VoiceStatus?>(null) }
    var status by remember { mutableStateOf<VoiceStatus?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(true) }
    var tick by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Re-check when the learner comes back from installing a voice.
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(tick, native.jaEngine, native.enEngine, native.jaVoice, native.enVoice) {
        checking = true
        val japanese = async { checkVoices(context, native.jaEngine, Lang.JA, native.jaVoice) }
        val (enStatus, enError) = checkVoices(context, native.enEngine, Lang.EN, native.enVoice)
        val (st, err) = japanese.await()
        status = st
        english = enStatus
        error = err ?: enError
        checking = false
        model.graph.renderer.reset()
    }
    val ja = status?.chosen
    val en = english?.chosen
    val bothReady = ja != null && en != null
    val needsVoices = !checking && !bothReady
    val samplePlaying = preview == "sample"

    val check = { tick++; Unit }
    val finish = {
        model.preview.stop()
        model.native { it.copy(onboardingDone = true) }
    }
    val height = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }
    val short = height < 490.dp
    val startFirst = onboarding && showActionFirst()
    val start: @Composable () -> Unit = { PrimaryButton("Start learning", finish, Modifier.fillMaxWidth()) }
    Page(if (onboarding) "Welcome to Shima Sanpo" else "Offline voices", if (onboarding) null else onBack) {
        if (startFirst) start()
        val progress = when {
            !onboarding -> null
            samplePlaying -> .2f
            else -> 0f
        }
        IslandPostcard(progress) {
            Column(
                Modifier.padding(horizontal = Space.card, vertical = if (short) Space.sm else Space.card),
                verticalArrangement = Arrangement.spacedBy(if (short) Space.xs else Space.sm),
            ) {
                if (!onboarding || !short) {
                    Heading(if (needsVoices) "Read a greeting" else "Hear a bilingual sample", style = MaterialTheme.typography.titleMedium)
                }
                Jp("おはようございます。", style = Ri.jp.inline)
                Text("Good morning.", style = Ri.english, color = t.textSecondary)
                when {
                    checking -> TonalButton(
                        "Checking voices…", {}, Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Filled.VolumeUp, enabled = false,
                    )
                    bothReady -> {
                        TonalButton(
                            if (samplePlaying) "Stop sample" else "Play sample",
                            {
                                if (samplePlaying) model.preview.stop()
                                else model.preview.play(
                                    "sample",
                                    listOf(
                                        PreviewPlayer.Part("おはようございます。", Lang.JA, null, 700, PreviewPlayer.DeviceVoice(native.jaEngine, requireNotNull(ja).name)),
                                        PreviewPlayer.Part("Good morning.", Lang.EN, null, deviceVoice = PreviewPlayer.DeviceVoice(native.enEngine, requireNotNull(en).name)),
                                    ),
                                )
                            },
                            Modifier.fillMaxWidth(), icon = if (samplePlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                        )
                    }
                    error != null -> {
                        Text(error.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                        if (onboarding) TonalButton("Check again", check, Modifier.fillMaxWidth())
                    }
                    else -> {
                        val missing = listOfNotNull(if (ja == null) "Japanese" else null, if (en == null) "English" else null)
                        Text("Read now, or download ${missing.joinToString(" and ")} for audio.", style = MaterialTheme.typography.bodyMedium)
                        TonalButton(
                            "Install voice data", { open(context, Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }, Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
        if (onboarding) {
            // Keep the way in steady while Android checks the voices in the background.
            if (!startFirst) start()
            Text("Offline voices · No account needed", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
            RiCard(padding = 0.dp) {
                LinkRow("Text and display", "Make it comfortable to read", Icons.Filled.FormatSize, t.blue) { model.displayOpen.value = true }
            }
            Expandable("Check your voices", initiallyOpen = false) {
                VoiceDetails(model, status, english, check.takeUnless { needsVoices && error != null })
            }
        } else {
            val player by model.player.view.collectAsStateWithLifecycle()
            if (player.error != null && !checking && (ja != null || en != null)) {
                PrimaryButton("Retry playback with these voices", {
                    model.preview.stop()
                    model.player.send(Cmd.RETRY)
                    onBack()
                }, Modifier.fillMaxWidth())
            }
            VoiceDetails(model, status, english, check)
        }
    }
}

@Composable
private fun VoiceDetails(model: AppModel, ja: VoiceStatus?, en: VoiceStatus?, check: (() -> Unit)?) {
    val context = LocalContext.current
    val t = Ri.c
    Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
        if ((ja != null && ja.chosen == null) || (en != null && en.chosen == null)) {
            Text(
                "In your speech engine, download the missing voices. They’re checked again when you return.",
                style = MaterialTheme.typography.bodyMedium, color = t.textSecondary,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            if (check != null) SecondaryButton("Check again", check)
            SecondaryButton("Text-to-speech settings", { open(context, Intent("com.android.settings.TTS_SETTINGS")) })
        }
        Text("At startup, the app picks the highest-rated offline voice unless you’ve saved a choice. Tap a voice to preview it.", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
        ja?.let { LanguageCard(model, "Japanese", Lang.JA, it) }
        en?.let { LanguageCard(model, "English", Lang.EN, it) }
    }
}

private fun Voice.description(): String {
    val rating = when {
        quality >= Voice.QUALITY_VERY_HIGH -> "Very high"
        quality >= Voice.QUALITY_HIGH -> "High"
        quality >= Voice.QUALITY_NORMAL -> "Normal"
        quality >= Voice.QUALITY_LOW -> "Low"
        else -> "Very low"
    }
    return "${locale.displayName} · $rating quality · $name"
}

@Composable
private fun LanguageCard(model: AppModel, title: String, lang: Lang, st: VoiceStatus) {
    val t = Ri.c
    var menu by remember { mutableStateOf(false) }
    val options = VoiceRules.ranked(st.voices, lang)
    val prefs by model.native.collectAsStateWithLifecycle()
    val automatic = if (lang == Lang.JA) prefs.jaVoice.isEmpty() else prefs.enVoice.isEmpty()
    var candidate by remember(st, automatic) { mutableStateOf(st.chosen) }
    val voice = candidate
    val key = "voice-${lang.tag}"
    val playing by model.preview.playing.collectAsStateWithLifecycle()
    fun hear(v: Voice) {
        val sample = if (lang == Lang.JA) "今日はいい天気ですね。少し散歩しませんか。" else "It’s a lovely day. Shall we go for a walk?"
        model.preview.play(key, listOf(PreviewPlayer.Part(sample, lang, null, deviceVoice = PreviewPlayer.DeviceVoice(st.engine, v.name))))
    }
    RiCard {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                if (voice != null) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline, null,
                Modifier.padding(top = Space.xs).size(24.dp), tint = if (voice != null) t.primary else t.danger,
            )
            Column(Modifier.weight(1f).padding(start = Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text("$title · ${st.engineLabel}", style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                Text(
                    voice?.let { if (it == st.chosen) "Offline voice ready · ${it.description()}" else "Preview · ${it.description()}" } ?: "No offline voice installed",
                    style = MaterialTheme.typography.bodyMedium, color = if (voice != null) t.textSecondary else t.danger,
                )
                if (options.size == 1) Text(
                    "Only one offline voice is installed. Check text-to-speech settings for more voices.",
                    style = MaterialTheme.typography.bodyMedium, color = t.textSecondary,
                )
            }
        }
        if (!automatic) QuietButton("Use automatic selection", {
            model.preview.stop()
            model.native {
                if (lang == Lang.JA) it.copy(jaVoice = "", jaEngine = "")
                else it.copy(enVoice = "", enEngine = "")
            }
        }, Modifier.semantics { contentDescription = "Use automatic $title voice" })
        if (voice != null) {
            Spacer(Modifier.height(Space.md))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                SecondaryButton(if (playing == key) "Stop sample" else "Hear this voice", {
                    if (playing == key) model.preview.stop() else hear(voice)
                }, Modifier.semantics { contentDescription = if (playing == key) "Stop $title voice sample" else "Hear $title voice" }, icon = if (playing == key) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp)
                if (options.size > 1) Box {
                    QuietButton("Choose a different voice", { menu = true }, Modifier.semantics { contentDescription = "Choose a different $title voice" })
                    RiMenu(menu, { menu = false }) {
                        options.forEach { v ->
                            DropdownMenuItem({ Text(v.description(), style = MaterialTheme.typography.bodyLarge) }, {
                                menu = false
                                candidate = v
                                hear(v)
                            })
                        }
                    }
                }
                if (voice != st.chosen) {
                    PrimaryButton("Use this voice", {
                        model.native {
                            if (lang == Lang.JA) it.copy(jaVoice = voice.name, jaEngine = st.engine)
                            else it.copy(enVoice = voice.name, enEngine = st.engine)
                        }
                    }, Modifier.semantics { contentDescription = "Use this $title voice" })
                    QuietButton("Cancel", {
                        model.preview.stop()
                        candidate = st.chosen
                    }, Modifier.semantics { contentDescription = "Cancel $title voice selection" })
                }
            }
        }
    }
}

private fun open(context: Context, intent: Intent) {
    try { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: ActivityNotFoundException) {
        runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
