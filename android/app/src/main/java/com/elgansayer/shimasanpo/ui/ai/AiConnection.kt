package com.elgansayer.shimasanpo.ui.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elgansayer.shimasanpo.ai.AiPrefs
import com.elgansayer.shimasanpo.ai.AiPrefsState
import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.ai.AiModel
import com.elgansayer.shimasanpo.core.ai.AiService
import com.elgansayer.shimasanpo.core.ai.AiTerms
import com.elgansayer.shimasanpo.core.ai.ConsentRecord
import com.elgansayer.shimasanpo.core.ai.ConsentTerms
import com.elgansayer.shimasanpo.core.ai.ServerAddress
import com.elgansayer.shimasanpo.data.SecretStore
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.ChipRow
import com.elgansayer.shimasanpo.ui.ConfirmDialog
import com.elgansayer.shimasanpo.ui.DangerButton
import com.elgansayer.shimasanpo.ui.Heading
import com.elgansayer.shimasanpo.ui.PrimaryButton
import com.elgansayer.shimasanpo.ui.QuietButton
import com.elgansayer.shimasanpo.ui.SecondaryButton
import com.elgansayer.shimasanpo.ui.Tag
import com.elgansayer.shimasanpo.ui.TonalButton
import com.elgansayer.shimasanpo.ui.WebPages
import com.elgansayer.shimasanpo.ui.theme.Radius
import com.elgansayer.shimasanpo.ui.theme.Ri
import com.elgansayer.shimasanpo.ui.theme.Space
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

/** The learner's AI connection: consent state, the chosen service and whether its key is saved. */
internal class AiConnectionState(val prefs: AiPrefs, val state: AiPrefsState, val keySaved: Boolean) {
    val service: AiService get() = state.service
    val ready: Boolean get() = state.accepts(state.terms) && (keySaved || !service.needsKey) && (service != AiService.SERVER || state.serverUrl != null)
}

@Composable
internal fun rememberAiConnection(model: AppModel): AiConnectionState {
    val prefs = model.graph.aiPrefs
    val state by prefs.state.collectAsStateWithLifecycle(initialValue = AiPrefsState())
    val secretsChanged by model.graph.secrets.changes.collectAsStateWithLifecycle()
    val keySaved by produceState(false, secretsChanged, state.service) {
        value = withContext(Dispatchers.IO) { model.graph.secrets.has(state.service.keyName) }
    }
    return AiConnectionState(prefs, state, keySaved)
}

/**
 * The optional AI helper. Until the learner opens it, it is one short card: its state and one
 * action. Opening it shows who can answer, then that service's full terms (what is sent, where,
 * cost and privacy) above the consent switch and the learner's own key, so every word of the terms
 * is in view before they can agree.
 */
@Composable
internal fun AiHelperSetup(model: AppModel, c: AiConnectionState) {
    val scope = rememberCoroutineScope()
    val service = c.service
    SetupCard(
        title = "AI helper", on = c.ready, onTag = "On · ${service.label}",
        summary = "Optional. Use your own key from a company you choose, or an AI on your own computer. Nothing is sent until you agree.",
        setUp = "Set up the AI helper", manage = "Manage the AI helper",
    ) {
        Muted("Choose who answers. A company charges your own account there; your own server is free. Only the text you send with a button leaves this phone.")
        ChipRow(model.graph.ai.services.map { it to it.label }, service, { scope.launch { c.prefs.setService(it) } })
        key(service) {
            if (service == AiService.SERVER) ServerEditor(model, c)
            // The agreement and the key are for one address, so the address comes first.
            if (service != AiService.SERVER || c.state.serverUrl != null) {
                ConsentBlock(c.prefs, c.state.terms, c.state.record(c.state.terms))
                if (service == AiService.PLUS) PlusPanel(model, c.keySaved, c.state.accepts(c.state.terms)) else KeyEditor(model, service, c.keySaved)
            }
            if (service.choosesModel && c.ready) ModelRow(model, c)
        }
    }
}

/** Google's translator on the phone: its terms, then the language file. */
@Composable
internal fun PhoneTranslatorSetup(model: AppModel, c: AiConnectionState, installed: Boolean?, onChanged: () -> Unit) {
    val terms = AiTerms.phoneTranslator
    val agreed = c.state.accepts(terms)
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    // The app's scope, so leaving the screen does not leave half a download without an owner.
    fun change(work: suspend () -> Unit) {
        busy = true
        problem = null
        scope.launch {
            try { model.graph.scope.async { work() }.await() } catch (e: AiFailure) { problem = e.message } finally { busy = false; onChanged() }
        }
    }
    SetupCard(
        title = terms.title, on = agreed && installed == true, onTag = "On · free",
        summary = "Free, and works offline after one download of about 30 MB.",
        setUp = "Set up the phone translator", manage = "Manage the phone translator",
    ) {
        ConsentBlock(c.prefs, terms, c.state.record(terms))
        if (agreed && installed == false) PrimaryButton(if (busy) "Downloading…" else "Download Japanese (about 30 MB)", { change { model.graph.phoneTranslator.download() } }, enabled = !busy)
        if (agreed && installed == true) DangerButton("Delete the language file", { change { model.graph.phoneTranslator.delete() } }, enabled = !busy)
        StatusLine(problem ?: if (busy) "Please keep the app open for a moment." else null, color = if (problem != null) Ri.c.warning else Ri.c.textSecondary)
    }
}

/** The address of the learner's own server. */
@Composable
private fun ServerEditor(model: AppModel, c: AiConnectionState) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val saved = c.state.serverUrl
    var entry by rememberSaveable(saved) { mutableStateOf(saved ?: ServerAddress.DEFAULT_AI) }
    var wrong by remember { mutableStateOf(false) }
    val save = {
        val url = ServerAddress.normalise(entry)
        wrong = url == null
        if (url != null) { focus.clearFocus(); scope.launch { model.graph.ai.setServer(url); model.toast("Server address saved.") } }
    }
    OutlinedTextField(
        entry, { entry = it; wrong = false }, Modifier.fillMaxWidth(),
        label = { Text("Server address") }, singleLine = true, isError = wrong,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { save() }),
        supportingText = {
            Text(
                if (wrong) "Use an address that starts with https://, or http://127.0.0.1 for a server on this phone."
                else "Ollama, LM Studio or any server with the OpenAI chat interface. For your own computer, give it an https:// address, for example with Tailscale Serve.",
            )
        },
    )
    if (entry.trim() != saved) {
        if (saved != null) Muted("A new address needs your agreement again, and forgets the key of the old one.")
        PrimaryButton("Save address", { save() })
    }
}

/** The model in use and a way to choose another. */
@Composable
private fun ModelRow(model: AppModel, c: AiConnectionState) {
    val chosen = c.state.models[c.service.id]
    var open by rememberSaveable { mutableStateOf(false) }
    AiNote("Model", chosen ?: "The suggested one, chosen at your first request")
    TonalButton("Choose a model", { open = true })
    if (open) ModelDialog(model, c, chosen) { open = false }
}

@Composable
private fun ModelDialog(model: AppModel, c: AiConnectionState, chosen: String?, onDismiss: () -> Unit) {
    val t = Ri.c
    val scope = rememberCoroutineScope()
    var problem by remember { mutableStateOf<String?>(null) }
    var filter by rememberSaveable { mutableStateOf("") }
    val models by produceState<List<AiModel>?>(null) {
        value = try { model.graph.ai.models() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            problem = (e as? AiFailure)?.message ?: "The list could not be loaded. Check the key and your connection."
            emptyList()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Models of ${c.service.label}", style = MaterialTheme.typography.titleLarge, color = t.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm)) {
                val all = models
                StatusLine(problem ?: when { all == null -> "Loading the list…"; all.isEmpty() -> "This service offers no models."; else -> "The first one is suggested for this app." })
                if (all != null && all.size > 8) OutlinedTextField(filter, { filter = it }, Modifier.fillMaxWidth(), label = { Text("Find a model") }, singleLine = true)
                val shown = all.orEmpty().filter { filter.isBlank() || it.id.contains(filter.trim(), true) || it.label.contains(filter.trim(), true) }
                LazyColumn(Modifier.heightIn(max = 420.dp).selectableGroup()) {
                    items(shown, key = { it.id }) { m ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(m.id == chosen, role = Role.RadioButton) {
                                scope.launch { c.prefs.setModel(c.service, m.id); onDismiss() }
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(m.id == chosen, onClick = null)
                            Text(m.label, Modifier.padding(start = Space.md), style = MaterialTheme.typography.bodyLarge, color = t.textPrimary)
                        }
                    }
                }
            }
        },
        confirmButton = { QuietButton("Close", onDismiss) },
        shape = Radius.lg,
    )
}

/** Consent for the phone's online speech recogniser, shown only when no on-device recogniser can be used. */
@Composable
internal fun OnlineSpeechConsent(c: AiConnectionState) {
    val terms = AiTerms.onlineSpeech
    val why = "When this phone cannot recognise the language you speak by itself, the microphone needs an online service. It stays off until you agree."
    SetupCard(
        title = terms.title, on = c.state.accepts(terms), onTag = "On",
        summary = why, setUp = "Review and turn on", manage = "Manage online speech recognition",
    ) {
        Muted(why)
        ConsentBlock(c.prefs, terms, c.state.record(terms))
    }
}

/**
 * A consent card that stays short until the learner opens it: the title and an On/Off tag, then
 * either one line and the action that opens it (off) or a Manage action (on). [details] hold the
 * full terms and controls, and close again with Hide details.
 */
@Composable
private fun SetupCard(
    title: String,
    on: Boolean,
    onTag: String,
    summary: String,
    setUp: String,
    manage: String,
    details: @Composable ColumnScope.() -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    AiPanel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FlowRow(
                Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Space.sm),
                verticalArrangement = Arrangement.spacedBy(Space.xs), itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Heading(title)
                Tag(if (on) onTag else "Off", accent = on)
            }
            if (on && !open) QuietButton("Manage", { open = true }, Modifier.semantics { contentDescription = manage })
        }
        when {
            open -> {
                details()
                QuietButton("Hide details", { open = false })
            }
            !on -> {
                Muted(summary)
                TonalButton(setUp, { open = true })
            }
        }
    }
}

@Composable
private fun ConsentBlock(prefs: AiPrefs, terms: ConsentTerms, record: ConsentRecord?) {
    val t = Ri.c
    val scope = rememberCoroutineScope()
    val consented = terms.accepts(record)
    AiNote("What is sent", terms.sends)
    AiNote("Where it goes", terms.where)
    AiNote("Cost", terms.cost)
    AiNote("Privacy", terms.privacy)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(value = consented, role = Role.Switch) { on -> scope.launch { prefs.setConsent(terms, on) } }
            .padding(vertical = Space.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(terms.agreement, Modifier.weight(1f), color = t.textPrimary, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(Space.md))
        Switch(checked = consented, onCheckedChange = null)
    }
    record?.let { r ->
        val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(r.atMs))
        terms.status(r, date)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (r.granted && !consented) t.warning else t.textSecondary) }
    }
}

@Composable
private fun KeyEditor(model: AppModel, service: AiService, saved: Boolean) {
    val context = LocalContext.current
    // The voices of the same company read the same saved key.
    val voices = if (service == AiService.GEMINI || service == AiService.OPENAI) " The ${service.label} voice in Online voices uses the same key." else ""
    val t = Ri.c
    val scope = rememberCoroutineScope()
    if (saved) {
        var confirming by rememberSaveable { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircle, null, Modifier.size(24.dp), tint = t.primary)
            Spacer(Modifier.width(Space.sm))
            Text("${service.label} key saved.$voices", color = t.textPrimary, style = MaterialTheme.typography.titleSmall)
        }
        DangerButton("Delete key", { confirming = true })
        if (confirming) ConfirmDialog(
            title = "Delete your ${service.label} key?",
            body = "Your key is removed from this phone. ${service.label} can't be used until you add a key again.",
            confirm = "Delete key",
            onConfirm = {
                scope.launch {
                    withContext(Dispatchers.IO) { model.graph.secrets.put(service.keyName, null) }
                    model.toast("${service.label} key deleted.")
                }
            },
            onDismiss = { confirming = false },
        )
    } else {
        // Plain remember (not rememberSaveable): a typed key never goes into saved instance state.
        var entry by remember { mutableStateOf("") }
        val focus = LocalFocusManager.current
        val value = entry.trim()
        val wrong = value.isNotEmpty() && !SecretStore.usable(value)
        val save = {
            if (value.isNotEmpty() && !wrong) {
                entry = ""
                focus.clearFocus()
                scope.launch {
                    withContext(Dispatchers.IO) { model.graph.secrets.put(service.keyName, value) }
                    model.toast("${service.label} key saved.")
                }
            }
        }
        OutlinedTextField(
            entry, { entry = it }, Modifier.fillMaxWidth(),
            label = { Text(if (service.needsKey) "${service.label} API key" else "Key (only if your server needs one)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { save() }),
            isError = wrong,
            supportingText = { Text(if (wrong) "A key has no spaces or line breaks. Copy it again and paste only the key." else "Stored encrypted on this phone and never shown again.$voices") },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.sm), verticalArrangement = Arrangement.spacedBy(Space.sm)) {
            PrimaryButton("Save key", { save() }, enabled = value.isNotEmpty() && !wrong)
            service.keyUrl?.let { url -> SecondaryButton("Get a key", { if (!WebPages.open(context, url)) model.toast("No browser was found. Keys are made at $url") }) }
        }
    }
}
