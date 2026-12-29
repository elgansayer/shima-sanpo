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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What the device offers for one language. */
data class VoiceStatus(val engine: String, val engineLabel: String, val voices: List<Voice>, val chosen: Voice?)

/** Lists offline voices per language on the default (or chosen) engine. */
suspend fun checkVoices(context: Context, engine: String): Pair<VoiceStatus?, String?> {
    val done = CompletableDeferred<Int>()
    val tts = if (engine.isNotEmpty()) TextToSpeech(context, { done.complete(it) }, engine) else TextToSpeech(context) { done.complete(it) }
    try {
        val status = withTimeoutOrNull(12_000) { done.await() }
        if (status != TextToSpeech.SUCCESS) return null to "Your phone’s speech engine didn’t respond. You can read now. For audio, check that a speech engine is installed and enabled."
        val voices = runCatching { tts.voices?.toList() }.getOrNull().orEmpty()
        val name = tts.defaultEngine ?: engine
        val label = tts.engines.firstOrNull { it.name == name }?.label ?: name
        return VoiceStatus(name, label, voices, null) to null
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
    LaunchedEffect(tick, native.jaEngine) {
        checking = true
        val (st, err) = checkVoices(context, native.jaEngine)
        status = st; error = err; checking = false
        model.graph.renderer.reset()
    }
    val ja = status?.let { VoiceRules.choose(it.voices, Lang.JA, native.jaVoice) }
    val en = status?.let { VoiceRules.choose(it.voices, Lang.EN, native.enVoice) }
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
                                    listOf(PreviewPlayer.Part("おはようございます。", Lang.JA, null, 700), PreviewPlayer.Part("Good morning.", Lang.EN, null)),
                                )
                            },
                            Modifier.fillMaxWidth(), icon = if (samplePlaying) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                        )
                    }
                    status == null -> {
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
            Text("Lessons use offline voices on this phone. No account needed.", style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
            RiCard(padding = 0.dp) {
                LinkRow("Text and display", "Make it comfortable to read", Icons.Filled.FormatSize, t.blue) { model.displayOpen.value = true }
            }
            Expandable("Check your voices", initiallyOpen = false) {
                VoiceDetails(model, status, ja, en, check.takeUnless { needsVoices && status == null })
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
            VoiceDetails(model, status, ja, en, check)
        }
    }
}

@Composable
private fun VoiceDetails(model: AppModel, status: VoiceStatus?, ja: Voice?, en: Voice?, check: (() -> Unit)?) {
    val context = LocalContext.current
    val t = Ri.c
    Column(verticalArrangement = Arrangement.spacedBy(Space.md)) {
        if (status != null && (ja == null || en == null)) {
            Text(
                "In your speech engine, download the missing voices. They’re checked again when you return.",
                style = MaterialTheme.typography.bodyMedium, color = t.textSecondary,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            if (check != null) SecondaryButton("Check again", check)
            SecondaryButton("Text-to-speech settings", { open(context, Intent("com.android.settings.TTS_SETTINGS")) })
        }
        status?.let { st ->
            Text("Speech engine · ${st.engineLabel}", color = t.textSecondary, style = MaterialTheme.typography.bodyMedium)
            LanguageCard(model, "Japanese (ja-JP)", Lang.JA, st, ja)
            LanguageCard(model, "English (en-GB)", Lang.EN, st, en)
        }
    }
}

@Composable
private fun LanguageCard(model: AppModel, title: String, lang: Lang, st: VoiceStatus, chosen: Voice?) {
    val t = Ri.c
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    val options = st.voices.filter { VoiceRules.matches(it, lang) && VoiceRules.isLocal(it) }.sortedBy { it.name }
    RiCard {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                if (chosen != null) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline, null,
                Modifier.padding(top = Space.xs).size(24.dp), tint = if (chosen != null) t.primary else t.danger,
            )
            Column(Modifier.weight(1f).padding(start = Space.md), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = t.textPrimary)
                Text(
                    chosen?.let { "Offline voice ready · ${it.name}" } ?: "No offline voice installed",
                    style = MaterialTheme.typography.bodyMedium, color = if (chosen != null) t.textSecondary else t.danger,
                )
                // The course is written for British English; another English accent still works, so say so plainly.
                if (lang == Lang.EN && chosen != null && chosen.locale.country != "GB") Text(
                    "No British English voice installed, so ${chosen.locale.displayName} is used. Install English (United Kingdom) voice data for en-GB.",
                    style = MaterialTheme.typography.bodyMedium, color = t.textSecondary,
                )
            }
        }
        if (chosen != null || options.size > 1) {
            Spacer(Modifier.height(Space.md))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                if (chosen != null) SecondaryButton("Hear this voice", {
                    model.preview.play("voice-${lang.tag}", listOf(PreviewPlayer.Part(if (lang == Lang.JA) "これは日本語の声です。" else "This is the English voice.", lang, null)))
                }, icon = Icons.AutoMirrored.Filled.VolumeUp)
                if (options.size > 1) Box {
                    QuietButton("Choose a different voice", { menu = true })
                    RiMenu(menu, { menu = false }) {
                        options.forEach { v ->
                            DropdownMenuItem({ Text(v.name + " · " + v.locale.displayName, style = MaterialTheme.typography.bodyLarge) }, {
                                menu = false
                                scope.launch {
                                    model.graph.prefs.update { if (lang == Lang.JA) it.copy(jaVoice = v.name, jaEngine = st.engine) else it.copy(enVoice = v.name, enEngine = st.engine) }
                                    model.graph.renderer.reset()
                                }
                            })
                        }
                    }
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
