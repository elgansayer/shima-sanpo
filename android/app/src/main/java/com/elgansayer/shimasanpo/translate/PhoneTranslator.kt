package com.elgansayer.shimasanpo.translate

import android.content.Context
import com.elgansayer.shimasanpo.core.ai.AiFailure
import com.elgansayer.shimasanpo.core.walk.Lang
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.MlKit
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Google's ML Kit translator, which works on the phone and costs nothing. It sends Google technical
 * details about itself, so nothing here may run before the learner agrees: the manifest removes
 * ML Kit's automatic start, and the first call starts it.
 */
class PhoneTranslator(private val context: Context) {
    private val started by lazy { MlKit.initialize(context) }
    private val japanese by lazy { TranslateRemoteModel.Builder(TranslateLanguage.JAPANESE).build() }
    private val translators = HashMap<Lang, Translator>()

    /** Whether the Japanese language file is on this phone. */
    suspend fun installed(): Boolean {
        started
        return runCatchingTask { RemoteModelManager.getInstance().isModelDownloaded(japanese).await() } ?: false
    }

    /** Downloads the Japanese language file, about 30 MB, over any connection. */
    suspend fun download() {
        started
        runCatchingTask { RemoteModelManager.getInstance().download(japanese, DownloadConditions.Builder().build()).await(); true }
            ?: throw AiFailure("The Japanese language file could not be downloaded. Check your connection and free space, then try again.", AiFailure.Kind.PROVIDER)
    }

    suspend fun delete() {
        started
        synchronized(translators) { translators.values.forEach { it.close() }; translators.clear() }
        runCatchingTask { RemoteModelManager.getInstance().deleteDownloadedModel(japanese).await() }
    }

    suspend fun translate(text: String, to: Lang): String {
        started
        // Without the file ML Kit would wait for a download, so it is checked first.
        if (!installed()) throw AiFailure("Download the Japanese language file for the phone translator first.", AiFailure.Kind.NOT_ALLOWED)
        val translator = synchronized(translators) { translators.getOrPut(to) { Translation.getClient(options(to)) } }
        return runCatchingTask { translator.translate(text).await() }?.trim()?.ifEmpty { null }
            ?: throw AiFailure("The phone could not translate this. Try again, or change the words.", AiFailure.Kind.PROVIDER)
    }

    private fun options(to: Lang): TranslatorOptions {
        val (from, into) = if (to == Lang.JA) TranslateLanguage.ENGLISH to TranslateLanguage.JAPANESE else TranslateLanguage.JAPANESE to TranslateLanguage.ENGLISH
        return TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(into).build()
    }

    /** Null for an ML Kit failure; a cancelled caller stays cancelled. */
    private suspend fun <T> runCatchingTask(work: suspend () -> T): T? = try { work() } catch (e: CancellationException) { throw e } catch (_: Exception) { null }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
        addOnCompleteListener { t ->
            val e = t.exception
            when {
                e != null -> c.resumeWithException(e)
                t.isCanceled -> c.cancel()
                else -> c.resume(t.result)
            }
        }
    }
}
