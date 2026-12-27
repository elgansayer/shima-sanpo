package com.elgansayer.shimasanpo.ai

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.elgansayer.shimasanpo.core.ai.AiService
import com.elgansayer.shimasanpo.core.ai.AiTerms
import com.elgansayer.shimasanpo.core.ai.ConsentRecord
import com.elgansayer.shimasanpo.core.ai.ConsentTerms
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.aiStore: DataStore<Preferences> by preferencesDataStore(name = "ai_prefs")

/** Who translates: Google's translator on the phone, or the AI helper. */
enum class TranslatorChoice(val id: String) { PHONE("phone"), AI("ai") }

/** Consent decisions and choices for the optional online helpers. Everything starts off. */
data class AiPrefsState(
    val records: Map<String, ConsentRecord> = emptyMap(),
    /** Who answers the Coach, the Lab and the AI translator. */
    val service: AiService = AiService.GEMINI,
    /** The chosen model of each service, by [AiService.id]. */
    val models: Map<String, String> = emptyMap(),
    /** The learner's own server, or null until they save its address. */
    val serverUrl: String? = null,
    val translator: TranslatorChoice = TranslatorChoice.PHONE,
    /** Reads each translation out as soon as it arrives. */
    val sayAloud: Boolean = true,
) {
    /** The terms of the service in use. */
    val terms: ConsentTerms get() = AiTerms.of(service)
    fun record(terms: ConsentTerms): ConsentRecord? = records[terms.id]
    fun accepts(terms: ConsentTerms): Boolean = terms.accepts(records[terms.id])
}

/**
 * DataStore file "ai_prefs" (native only, never in backups). Nothing here is a secret: keys live in
 * SecretStore under [AiService.keyName], shared with the voices of the same company.
 */
class AiPrefs(context: Context) {
    private val store = context.applicationContext.aiStore

    private fun granted(t: ConsentTerms) = booleanPreferencesKey("consent_${t.id}")
    private fun at(t: ConsentTerms) = longPreferencesKey("consent_${t.id}_at")
    private fun version(t: ConsentTerms) = stringPreferencesKey("consent_${t.id}_version")

    val state: Flow<AiPrefsState> = store.data.map { p ->
        AiPrefsState(
            records = AiTerms.all.mapNotNull { t ->
                val g = p[granted(t)] ?: return@mapNotNull null
                t.id to ConsentRecord(g, p[version(t)] ?: "", p[at(t)] ?: 0L)
            }.toMap(),
            service = AiService.of(p[SERVICE]),
            models = AiService.entries.mapNotNull { s -> p[modelOf(s)]?.let { s.id to it } }.toMap(),
            serverUrl = p[SERVER_URL],
            translator = TranslatorChoice.entries.firstOrNull { it.id == p[TRANSLATOR] } ?: TranslatorChoice.PHONE,
            sayAloud = p[SAY_ALOUD] ?: true,
        )
    }

    private fun modelOf(s: AiService) = stringPreferencesKey("model_${s.id}")

    suspend fun setService(value: AiService) { store.edit { it[SERVICE] = value.id } }
    /** Kept only while the learner agrees to [service], so an answer that arrives after Reset leaves nothing behind. */
    suspend fun setModel(service: AiService, value: String) { store.edit { if (it[granted(AiTerms.of(service))] == true) it[modelOf(service)] = value } }

    /**
     * [value] must come from `ServerAddress.normalise`. The agreement and the model were for the old
     * address, so both go. Call it through [AiHelper.setServer], which forgets the key as well.
     */
    suspend fun setServerUrl(value: String) {
        val terms = AiTerms.of(AiService.SERVER)
        store.edit { p ->
            p[SERVER_URL] = value
            p.remove(modelOf(AiService.SERVER)); p.remove(granted(terms)); p.remove(at(terms)); p.remove(version(terms))
        }
    }
    suspend fun setTranslator(value: TranslatorChoice) { store.edit { it[TRANSLATOR] = value.id } }
    suspend fun setSayAloud(value: Boolean) { store.edit { it[SAY_ALOUD] = value } }

    suspend fun current(): AiPrefsState = state.first()

    /** Records consent (or its withdrawal) with the time and the version of the terms shown. */
    suspend fun setConsent(terms: ConsentTerms, granted: Boolean, nowMs: Long = System.currentTimeMillis()) {
        store.edit { p ->
            p[granted(terms)] = granted
            p[at(terms)] = nowMs
            p[version(terms)] = terms.version
        }
    }

    /** Forgets every decision and choice (for example on Reset). Keys are cleared separately. */
    suspend fun clear() { store.edit { it.clear() } }

    private companion object {
        val SERVICE = stringPreferencesKey("service")
        val SERVER_URL = stringPreferencesKey("server_url")
        val TRANSLATOR = stringPreferencesKey("translator")
        val SAY_ALOUD = booleanPreferencesKey("say_aloud")
    }
}
