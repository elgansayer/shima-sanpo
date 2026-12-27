package com.elgansayer.shimasanpo.ui.ai

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.ai.AiIslands
import com.elgansayer.shimasanpo.core.translate.Gloss
import com.elgansayer.shimasanpo.core.translate.Translation
import com.elgansayer.shimasanpo.core.translate.TranslationInput
import com.elgansayer.shimasanpo.core.walk.Lang
import com.elgansayer.shimasanpo.ui.AppModel
import com.elgansayer.shimasanpo.ui.PreviewPlayer
import com.elgansayer.shimasanpo.ui.islandOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One translation on the Talk screen, with the words of its Japanese side. */
class TalkTurn(val id: Int, val translation: Translation, val to: Lang, val fromAi: Boolean, val words: List<Gloss>) {
    /** Meanings looked up on request, for words the course does not have, by their dictionary form. */
    val looked = mutableStateMapOf<String, String>()
}

/** The Talk screen's state for one visit: it survives rotation and is not saved anywhere. */
class TalkSession(app: Application) : AndroidViewModel(app) {
    private var job: Job? = null

    var text by mutableStateOf("")
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null)
    /** The newest first. */
    val turns = mutableStateListOf<TalkTurn>()
    private var nextId = 0

    /** Reset drops what is on the screen as well. */
    fun forgetOn(round: Int) {
        if (round == seen) return
        seen = round
        turns.clear()
        text = ""
        error = null
    }
    private var seen = 0

    private fun ask(work: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        job = viewModelScope.launch {
            try { work() } catch (e: CancellationException) { throw e } catch (e: AiFailure) { error = e.message } catch (_: Exception) {
                error = "The translation did not work. Check your connection and the translator settings."
            } finally { busy = false }
        }
    }

    /** Translates [text] and, when the learner wants it, says the answer. */
    fun translate(model: AppModel) {
        val input = text
        ask {
            val answer = model.graph.translator.translate(input)
            val made = answer.translation
            val words = model.graph.translator.glosses().split(made.japanese)
            val turn = TalkTurn(nextId++, made, TranslationInput.target(input), answer.fromAi, words)
            turns.add(0, turn)
            if (turns.size > MAX_TURNS) turns.removeAt(turns.lastIndex)
            if (text == input) text = ""
            if (model.graph.aiPrefs.current().sayAloud && !SpeechCapture.micOn) play(model, turn, turn.to)
        }
    }

    fun play(model: AppModel, turn: TalkTurn, lang: Lang) = model.preview.play(
        key(turn, lang), listOf(PreviewPlayer.Part(if (lang == Lang.JA) turn.translation.japanese else turn.translation.english, lang, null)),
    )

    fun key(turn: TalkTurn, lang: Lang) = "talk/${turn.id}/${lang.tag}"

    fun lookUp(model: AppModel, turn: TalkTurn, word: Gloss) = ask {
        turn.looked[word.base] = model.graph.translator.word(word.text, turn.translation.japanese, word.base).english
    }

    fun remove(model: AppModel, turn: TalkTurn) {
        if (model.preview.playing.value?.startsWith("talk/${turn.id}/") == true) model.preview.stop()
        turns.remove(turn)
    }

    /** The translation becomes a sentence on the active personal island, or in "My own words". */
    fun save(model: AppModel, turn: TalkTurn) {
        val ready = model.ready.value ?: return
        val t = turn.translation
        val now = model.learner.value
        val level = ready.content.islandOf(now, now.activeIslandId)?.level
        val seed = AiIslands.idSeed(System.currentTimeMillis())
        val added = try { AiIslands.addManual(now, t.english, t.kana.orEmpty(), "", "", t.japanese, level, seed) } catch (e: AiFailure) {
            model.toast(e.message ?: "This sentence could not be added.")
            return
        }
        model.update { s -> runCatching { AiIslands.addManual(s, t.english, t.kana.orEmpty(), "", "", t.japanese, level, seed).state }.getOrDefault(s) }
        model.toast("Added to ${if (added.islandId == "my-words") "My own words" else ready.content.islandOf(now, added.islandId)?.name ?: "your island"}.")
    }

    override fun onCleared() { job?.cancel() }

    private companion object { const val MAX_TURNS = 30 }
}
