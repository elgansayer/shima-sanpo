package com.elgansayer.shimasanpo.ui.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.elgansayer.shimasanpo.ai.RecognizerAvailability
import com.elgansayer.shimasanpo.ai.TranslatorChoice
import com.elgansayer.shimasanpo.core.ai.AiReport
import com.elgansayer.shimasanpo.core.ai.AiTerms
import com.elgansayer.shimasanpo.core.ai.RecognizerChoice
import com.elgansayer.shimasanpo.core.translate.TranslationInput
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.Choices
import com.elgansayer.shimasanpo.ui.LinkRow
import com.elgansayer.shimasanpo.ui.Page
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.screens.LinkCard
import com.elgansayer.shimasanpo.ui.screens.Section
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.font.FontWeight
import com.elgansayer.shimasanpo.ui.words.LineShown
import com.elgansayer.shimasanpo.ui.words.LineText
import com.elgansayer.shimasanpo.ui.words.WordTitle
import com.elgansayer.shimasanpo.ui.words.tagged
import com.elgansayer.shimasanpo.ui.screens.kanaOnly

/** The learner's translator: which one it is and whether it could answer now. */
private class TranslatorState(val choice: TranslatorChoice, val phoneInstalled: Boolean?, val ready: Boolean, val refresh: () -> Unit)

@Composable
private fun rememberTranslator(model: AppModel, c: AiConnectionState): TranslatorState {
    var changes by remember { mutableIntStateOf(0) }
    val agreed = c.state.accepts(AiTerms.phoneTranslator)
    // Asking starts ML Kit, so it is asked only after the learner agreed.
    val installed by produceState<Boolean?>(null, agreed, changes) {
        value = if (agreed) withContext(Dispatchers.Default) { model.graph.phoneTranslator.installed() } else false
    }
    val choice = c.state.translator
    return TranslatorState(choice, installed, if (choice == TranslatorChoice.AI) c.ready else installed == true) { changes++ }
}

/** Who translates, with the setup of that choice. */
@Composable
private fun TranslatorSetup(model: AppModel, c: AiConnectionState, translator: TranslatorState) {
    val scope = rememberCoroutineScope()
    Choices(listOf(TranslatorChoice.PHONE to "Phone (free)", TranslatorChoice.AI to "AI helper"), translator.choice, { scope.launch { c.prefs.setTranslator(it) } })
    if (translator.choice == TranslatorChoice.PHONE) PhoneTranslatorSetup(model, c, translator.phoneInstalled, translator.refresh)
    else AiHelperSetup(model, c)
}

/**
 * Speak or type in English or Japanese and hear it in the other language. The Japanese shows its
 * kana and its words with their meanings, and the learner can say it back or keep it.
 */
@Composable
fun TalkScreen(model: AppModel, onBack: () -> Unit, open: (String) -> Unit) {
    val session: TalkSession = viewModel()
    val conn = rememberAiConnection(model)
    val translator = rememberTranslator(model, conn)
    val playing by model.preview.playing.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val english = rememberTalkCapture(model, session, Lang.EN)
    val japanese = rememberTalkCapture(model, session, Lang.JA)
    val round by model.graph.translator.cleared.collectAsStateWithLifecycle()
    LaunchedEffect(round) { session.forgetOn(round) }
    val t = Ri.c

    Page("Translate and talk", onBack, context = "English and Japanese") {
        if (!translator.ready) TranslatorSetup(model, conn, translator)
        if (listOf(english, japanese).any { it.probed && (it.choice == RecognizerChoice.NEEDS_CONSENT || it.choice == RecognizerChoice.ONLINE) }) OnlineSpeechConsent(conn)

        AiPanel {
            OutlinedTextField(
                session.text, { session.text = it.take(TranslationInput.MAX) }, Modifier.fillMaxWidth(),
                label = { Text("English or Japanese") }, minLines = 2, enabled = !session.busy, textStyle = MaterialTheme.typography.bodyLarge,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                for (c in listOf(english, japanese)) MicButton(c, enabled = !session.busy) {
                    session.error = null
                    english.status = null
                    japanese.status = null
                    c.toggle()
                }
                for (c in listOf(english, japanese)) if (c.canDownloadLanguage) SecondaryButton("Get ${c.language} recognition", { c.downloadLanguage() })
            }
            PrimaryButton(
                if (session.busy) "Translating…" else "Translate", { session.translate(model) }, Modifier.fillMaxWidth(),
                icon = Icons.Filled.Translate, enabled = !session.busy && !english.busy && !japanese.busy && session.text.isNotBlank() && translator.ready,
            )
            StatusLine(session.error ?: english.status ?: japanese.status, color = if (session.error != null) t.warning else t.textSecondary)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .toggleable(conn.state.sayAloud, role = Role.Switch) { on -> scope.launch { conn.prefs.setSayAloud(on) } },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Say translations aloud", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                Spacer(Modifier.width(Space.md))
                Switch(conn.state.sayAloud, onCheckedChange = null)
            }
        }

        session.turns.forEach { turn -> key(turn.id) { TurnCard(model, session, turn, playing) } }

        LinkCard { LinkRow("Translator and voices", "Phone, your own key or your own computer", Icons.AutoMirrored.Filled.VolumeUp, t.blue) { open("ai") } }
    }
}

/** A microphone for one language: the words are translated at the first pause. */
@Composable
private fun rememberTalkCapture(model: AppModel, session: TalkSession, lang: Lang): SpeechCapture {
    val capture = rememberSpeechCapture(model, CaptureMode.TRANSCRIBE, lang) { text -> session.text = text; "" }
    SideEffect {
        capture.singleTurn = true
        capture.onTurnEnd = { said -> if (said != null) { capture.status = null; session.translate(model) } }
    }
    return capture
}

@Composable
private fun MicButton(capture: SpeechCapture, enabled: Boolean, onClick: () -> Unit) = SecondaryButton(
    if (capture.busy) "Stop" else "Speak ${capture.language}", onClick,
    Modifier.semantics { if (capture.busy) contentDescription = "Stop listening to ${capture.language}" },
    icon = if (capture.busy) Icons.Filled.Stop else Icons.Filled.Mic, enabled = enabled, selected = capture.busy, state = if (capture.busy) "Listening" else null,
)

@Composable
private fun TurnCard(model: AppModel, session: TalkSession, turn: TalkTurn, playing: String?) {
    val s by model.learner.collectAsStateWithLifecycle()
    val t = Ri.c
    val made = turn.translation
    var words by rememberSaveable { mutableStateOf(false) }
    var sayBack by rememberSaveable { mutableStateOf(false) }

    // Every card has the same buttons, so what they are called says whose they are.
    val which = "translation ${turn.id + 1}"

    @Composable
    fun Listen(lang: Lang) {
        val on = playing == session.key(turn, lang)
        val name = if (lang == Lang.JA) "Japanese" else "English"
        SecondaryButton(
            if (on) "Stop" else name, { if (on) model.preview.stop() else session.play(model, turn, lang) },
            spoken = if (on) "Stop $which" else "Hear the $name of $which",
            icon = if (on) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp, selected = on,
        )
    }

    AiPanel {
        Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
            LineText(
                model, s, LineShown(made.japanese, made.kana ?: made.japanese, made.english),
                style = Ri.jp.hero, spokenPrefix = "Translation ${turn.id + 1}",
            )
            // The learner reads kana, and whoever they show the phone to reads this.
            if (s.kanaOnly() && made.kana != null && made.kana != made.japanese) JaText(made.japanese, style = Ri.jp.body, color = t.textSecondary)
        }
        Text(made.english, style = Ri.english.copy(fontWeight = FontWeight.Medium), color = t.textPrimary)
        if (made.note.isNotBlank()) Text(made.note, style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            Listen(Lang.JA)
            Listen(Lang.EN)
            SecondaryButton("Say it back", { sayBack = !sayBack }, icon = Icons.Filled.RecordVoiceOver, selected = sayBack, expanded = sayBack, spoken = "Say it back: $which")
            if (turn.words.isNotEmpty()) SecondaryButton("Words", { words = !words }, icon = Icons.Filled.Translate, selected = words, expanded = words, spoken = "Words of $which")
            if (made.kana != null) SecondaryButton("Save", { session.save(model, turn) }, icon = Icons.Filled.Add, spoken = "Save $which to my island")
            if (turn.fromAi) ReportAiButton(model, AiReport.Feature.TRANSLATION, { "${made.japanese}\n${made.english}\n${made.note}" }, which, { session.remove(model, turn) })
        }
        if (sayBack) SpeakingCheck(model, made.japanese)
        if (words) turn.words.distinctBy { it.text }.forEachIndexed { i, w ->
            if (i > 0) HorizontalDivider(color = t.borderSubtle)
            Column(Modifier.fillMaxWidth().padding(vertical = Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
                val meaning = w.meaning ?: turn.looked[w.base]
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    WordTitle(w.text, w.kana ?: w.text)
                    if (w.base != w.text) Text(tagged("From ${w.base}"), style = MaterialTheme.typography.bodyMedium, color = t.textSecondary)
                    if (meaning != null) Text(meaning, style = Ri.english, color = t.textSecondary)
                }
                if (meaning == null) QuietButton("Look it up", { session.lookUp(model, turn, w) }, spoken = "Look it up: ${w.text} in $which")
            }
        }
    }
}

/** Who translates, who answers the Coach and the Lab, and where the voices are. Opened from Talk and Settings. */
@Composable
fun AiSettingsScreen(model: AppModel, onBack: () -> Unit, open: (String) -> Unit) {
    val conn = rememberAiConnection(model)
    val translator = rememberTranslator(model, conn)
    val context = LocalContext.current
    var licence by rememberSaveable { mutableStateOf(false) }
    Page("AI and translation", onBack) {
        Section("Translator") { TranslatorSetup(model, conn, translator) }
        if (translator.choice != TranslatorChoice.AI) Section("Coach and Lab") { AiHelperSetup(model, conn) }
        // Always here when the phone has an online recogniser, so an agreement can also be withdrawn.
        if (remember { RecognizerAvailability.of(context) }.online) Section("Microphone") { OnlineSpeechConsent(conn) }
        Section("Voices") {
            LinkCard { LinkRow("Online voices", "Nicer voices with your own key, or from your own computer", Icons.Filled.RecordVoiceOver, Ri.c.pink) { open("providers") } }
        }
        Section("Dictionary") {
            Muted("Words and readings come from the Kuromoji analyser by Atilika and the IPADIC dictionary by the Nara Institute of Science and Technology. They work on this phone.")
            QuietButton(if (licence) "Hide the licence" else "Show the licence", { licence = !licence })
            if (licence) Muted(remember { context.assets.open("licences/kuromoji.txt").bufferedReader().use { it.readText() } })
        }
    }
}
