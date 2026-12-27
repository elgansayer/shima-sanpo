package com.elgansayer.shimasanpo.translate

import com.elgansayer.shimasanpo.ai.AiHelper
import com.elgansayer.shimasanpo.ai.AiPrefs
import com.elgansayer.shimasanpo.ai.AiPrefsState
import com.elgansayer.shimasanpo.ai.TranslatorChoice
import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.ai.AiService
import com.elgansayer.shimasanpo.core.ai.AiTerms
import com.elgansayer.shimasanpo.core.translate.GlossEntry
import com.elgansayer.shimasanpo.core.translate.Translation
import com.elgansayer.shimasanpo.core.translate.TranslationCache
import com.elgansayer.shimasanpo.core.translate.TranslationInput
import com.elgansayer.shimasanpo.core.translate.WordGlosses
import com.elgansayer.shimasanpo.core.walk.Lang
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/**
 * Translates between English and Japanese with whichever translator the learner chose, and explains
 * single words. A text this phone already translated costs nothing again. Problems arrive as
 * [AiFailure] with a message that can be shown.
 */
class Translator(
    scope: CoroutineScope,
    private val prefs: AiPrefs,
    private val ai: AiHelper,
    private val phone: PhoneTranslator,
    private val cache: TranslationCache,
    words: suspend () -> List<GlossEntry>,
) {
    private val dictionary = scope.async(Dispatchers.Default, CoroutineStart.LAZY) { WordGlosses(words()) }

    /** Splits Japanese into words with readings and meanings, on the phone. The first call takes a moment. */
    suspend fun glosses(): WordGlosses = dictionary.await()

    /** A translation and whether an AI made it, which decides if it can be reported. */
    data class Answer(val translation: Translation, val fromAi: Boolean)

    private val _cleared = MutableStateFlow(0)
    /** Goes up at every Reset, so screens can drop what they still show. */
    val cleared: StateFlow<Int> = _cleared

    /** Forgets every saved translation, and those still on their way. */
    fun clear() = synchronized(cache) { _cleared.value++; cache.clear() }

    /** [input] in the other language: Japanese becomes English, anything else Japanese. */
    suspend fun translate(input: String): Answer {
        val text = TranslationInput.check(input)
        val to = TranslationInput.target(text)
        return answer("text", text, to) { by ->
            if (by == TranslatorChoice.AI) ai.ask { client, access -> client.translate(text, to, access) }
            else phone.translate(text, to).let { if (to == Lang.JA) Translation(it, null, text) else Translation(text, null, it) }
        }
    }

    /** What a Japanese [word] means in [sentence]. [base] is its dictionary form. */
    suspend fun word(word: String, sentence: String, base: String = word): Translation = answer("word", "$word\n$sentence", Lang.EN) { by ->
        if (by == TranslatorChoice.AI) ai.ask { client, access -> client.word(word, sentence, access) }
        else Translation(word, null, phone.translate(base, Lang.EN))
    }.translation

    private suspend fun answer(kind: String, text: String, to: Lang, ask: suspend (TranslatorChoice) -> Translation): Answer {
        val round = cleared.value
        val state = prefs.current()
        val by = state.translator
        val fromAi = by == TranslatorChoice.AI
        if (!fromAi && !state.accepts(AiTerms.phoneTranslator)) {
            throw AiFailure("Turn on the phone translator or choose the AI helper first.", AiFailure.Kind.NOT_ALLOWED)
        }
        // Answers of one service, model or server never stand in for another's.
        fun key(s: AiPrefsState): String {
            val who = if (fromAi) listOf(state.service.id, s.models[state.service.id], state.serverUrl.takeIf { state.service == AiService.SERVER }) else listOf(by.id)
            return (listOf(kind, to.tag) + who + text).joinToString("|")
        }
        withContext(Dispatchers.IO) { cache.get(key(state)) }?.let { return Answer(it, fromAi) }
        val made = ask(by)
        // Neither the phone nor every AI answer comes with a reading; the dictionary has one.
        val whole = if (made.kana != null) made else made.copy(kana = withContext(Dispatchers.Default) { glosses().reading(made.japanese) })
        // The first request of a service chooses its model, so the settings are read again.
        val now = prefs.current()
        withContext(Dispatchers.IO) {
            synchronized(cache) {
                if (cleared.value != round) throw AiFailure("The app was reset, so this was dropped.", AiFailure.Kind.NOT_ALLOWED)
                cache.put(key(now), whole)
            }
        }
        return Answer(whole, fromAi)
    }
}
