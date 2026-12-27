package com.elgansayer.shimasanpo.ai

import com.elgansayer.shimasanpo.core.ai.AiAccess
import com.elgansayer.shimasanpo.core.ai.AiClient
import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.ai.AiModel
import com.elgansayer.shimasanpo.core.ai.AiService
import com.elgansayer.shimasanpo.core.ai.ChatText
import com.elgansayer.shimasanpo.core.ai.ClaudeText
import com.elgansayer.shimasanpo.core.ai.GeminiText
import com.elgansayer.shimasanpo.data.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The AI service the learner chose, with their consent and their own key. Every request of the
 * Coach, the Lab and the translator goes through [ask]; the client itself refuses to send anything
 * without agreement to that service's terms.
 */
class AiHelper(private val prefs: AiPrefs, private val secrets: SecretStore, private val plusUrl: String = "") {
    /** The services this build can use. */
    val services: List<AiService> = if (plusUrl.isEmpty()) AiService.entries - AiService.PLUS else listOf(AiService.PLUS) + (AiService.entries - AiService.PLUS)

    /**
     * Instrumented tests point it at a loopback mock server; [GeminiText] refuses any non-HTTPS
     * endpoint that is not loopback.
     */
    @Volatile var gemini: GeminiText = GeminiText()

    private fun client(service: AiService, model: String, state: AiPrefsState): AiClient = when (service) {
        AiService.GEMINI -> gemini
        AiService.CLAUDE -> ClaudeText(model)
        AiService.SERVER -> ChatText(service, model, base = state.serverUrl ?: throw AiFailure("Save the address of your AI server first.", AiFailure.Kind.NOT_ALLOWED))
        AiService.PLUS -> ChatText(service, "plus", base = plusUrl.ifEmpty { throw AiFailure("${service.label} is not part of this version of the app. Choose who answers in the AI helper settings.", AiFailure.Kind.NOT_ALLOWED) })
        else -> ChatText(service, model)
    }

    private suspend fun access(state: AiPrefsState): AiAccess =
        AiAccess(state.record(state.terms), withContext(Dispatchers.IO) { secrets.get(state.service.keyName) })

    /**
     * Runs [work] with the chosen service. Without a chosen model, the service's suggested one is
     * used and kept. A job can take several requests, so it stops at once when the learner withdraws
     * their agreement, deletes a key, or changes the service or the server.
     */
    suspend fun <T> ask(work: suspend (AiClient, AiAccess) -> T): T = coroutineScope {
        val keys = secrets.changes.value
        val state = prefs.current()
        val watch = launch {
            combine(prefs.state, secrets.changes, ::Pair).first { (now, k) ->
                k != keys || now.service != state.service || now.serverUrl != state.serverUrl || now.record(state.terms) != state.record(state.terms)
            }
            throw AiFailure("The AI helper settings changed, so this was stopped.", AiFailure.Kind.NOT_ALLOWED)
        }
        try {
            val access = access(state)
            val service = state.service
            val model = state.models[service.id] ?: if (!service.choosesModel) "" else {
                val first = client(service, "", state).models(access).firstOrNull()
                    ?: throw AiFailure("${service.label} offers no model that can answer. Check the AI helper settings.", AiFailure.Kind.PROVIDER)
                first.id.also { prefs.setModel(service, it) }
            }
            work(client(service, model, state), access)
        } finally { watch.cancel() }
    }

    /** The models of the chosen service, the suggested one first. */
    suspend fun models(): List<AiModel> {
        val state = prefs.current()
        return client(state.service, "", state).models(access(state))
    }

    /** Moves to another server of the learner's own. The key goes first: it was for the old address. */
    suspend fun setServer(url: String) {
        withContext(Dispatchers.IO) { secrets.put(AiService.SERVER.keyName, null) }
        prefs.setServerUrl(url)
    }
}
